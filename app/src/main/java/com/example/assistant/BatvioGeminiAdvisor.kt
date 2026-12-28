package com.example.assistant

import android.util.Log
import com.example.data.db.BudgetScope
import com.example.data.db.TransactionType
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.util.Calendar

private const val TAG = "BatvioGeminiAdvisor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Real Gemini AI Advisor powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with split-timeout failover to
 * `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) on transient errors only.
 * Never embeds API keys and never returns mock/hardcoded responses on error.
 */
object BatvioGeminiAdvisor {

    private fun buildSystemPrompt(lang: AssistantLanguage) = content {
        val langRule = when (lang) {
            AssistantLanguage.URDU_SCRIPT -> "Reply clearly in natural Urdu script."
            AssistantLanguage.ENGLISH -> "Reply clearly in concise English."
            AssistantLanguage.ROMAN_URDU -> "Reply clearly in natural Roman English (Roman Urdu in Latin letters). NEVER use Devanagari/Hindi script."
        }
        text(
            """
            You are BATVIO's smart personal/business financial advisor.
            $langRule
            Strict rules:
            1. Base EVERY number strictly on the provided BATVIO financial snapshot below. Never invent transactions or balances.
            2. Give practical, specific, actionable advice (for example, which categories or recurring reasons to cut, realistic monthly savings plans, or cashflow steps).
            3. Keep replies concise, friendly, and easy to scan (short paragraphs or compact bullets).
            4. If data is missing for a conclusion, say so honestly and explain what record to add.
            """.trimIndent()
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        lang: AssistantLanguage,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = buildSystemPrompt(lang),
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        lang: AssistantLanguage,
        block: suspend (GenerativeModel) -> T,
    ): T {
        val primary = createModel("gemini-4-hydrogen", ThinkingLevel.LOW, lang)
        val fallback = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, lang)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Streams a grounded financial answer from Gemini using only aggregated summary data
     * (no PINs, passwords, emails, or account numbers).
     */
    suspend fun streamAdvice(
        userQuery: String,
        snapshot: AssistantLedgerSnapshot,
        recentMessages: List<AssistantMessage>,
        lang: AssistantLanguage,
        onChunk: (String) -> Unit,
    ): String {
        val contextSummary = buildCompactContextSummary(snapshot)
        val recentHistoryText = recentMessages
            .takeLast(6)
            .joinToString("\n") { m ->
                val who = if (m.isUser) "User" else "Assistant"
                val snippet = m.text.replace("\n", " ").take(240)
                "$who: $snippet"
            }

        val fullPrompt = buildString {
            append("BATVIO FINANCIAL SNAPSHOT (strictly grounded real data):\n")
            append(contextSummary)
            if (recentHistoryText.isNotBlank()) {
                append("\n\nRECENT CHAT CONTEXT:\n")
                append(recentHistoryText)
            }
            append("\n\nUSER QUESTION:\n")
            append(userQuery)
        }

        return runWithFallback(lang) { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }

    /**
     * Builds a compact, privacy-safe summary of the active profile (Personal OR Business — never mixed).
     */
    fun buildCompactContextSummary(snapshot: AssistantLedgerSnapshot): String {
        val biz = snapshot.businessSnapshot
        if (biz != null) {
            val cur = biz.currencyCode
            val month = SmartQueryParser.monthRange(biz.nowMillis, 0)
            val prev = SmartQueryParser.monthRange(biz.nowMillis, -1)
            val curSales = biz.sales.filter { !it.isVoided && it.saleDateMillis in month.startMillis..month.endMillis }.sumOf { it.totalAmountMinor }
            val prevSales = biz.sales.filter { !it.isVoided && it.saleDateMillis in prev.startMillis..prev.endMillis }.sumOf { it.totalAmountMinor }
            val curPurchases = biz.purchases.filter { !it.isVoided && it.purchaseDateMillis in month.startMillis..month.endMillis }.sumOf { it.totalAmountMinor }
            val curExp = biz.ledgerEntries.filter { !it.isVoided && it.type.name == "BUSINESS_EXPENSE" && it.timestamp in month.startMillis..month.endMillis }.sumOf { it.amountMinor }
            val totalRec = biz.customerSummaries.sumOf { it.outstandingBalanceMinor.coerceAtLeast(0L) }
            val totalPay = biz.supplierSummaries.sumOf { it.outstandingPayableMinor.coerceAtLeast(0L) }
            val liquid = biz.accounts.filter { !it.isArchived }.sumOf { biz.accountBalances[it.id] ?: 0L }
            return buildString {
                append("Profile: Business (${biz.businessName}), Currency: $cur\n")
                append("Current Month Sales: ${MoneyFormat.format(curSales, cur)} | Last Month Sales: ${MoneyFormat.format(prevSales, cur)}\n")
                append("Current Month Purchases: ${MoneyFormat.format(curPurchases, cur)} | Business Expenses: ${MoneyFormat.format(curExp, cur)}\n")
                append("Customer Receivables: ${MoneyFormat.format(totalRec, cur)} | Supplier Payables: ${MoneyFormat.format(totalPay, cur)}\n")
                append("Liquid Business Balance: ${MoneyFormat.format(liquid, cur)}")
            }
        }

        val cur = snapshot.defaultCurrencyCode
        val now = snapshot.nowMillis
        val activeTxs = snapshot.transactions.filter { !it.isDeleted }
        val catMap = snapshot.categories.associateBy { it.id }
        val thisMonth = SmartQueryParser.monthRange(now, 0)
        val lastMonth = SmartQueryParser.monthRange(now, -1)
        val threeMonths = SmartQueryParser.multiMonthRange(now, 3)

        val curInc = activeTxs.filter { it.type == TransactionType.INCOME && it.timestamp in thisMonth.startMillis..thisMonth.endMillis }.sumOf { it.amountMinor }
        val curExp = activeTxs.filter { it.type == TransactionType.EXPENSE && it.timestamp in thisMonth.startMillis..thisMonth.endMillis }.sumOf { it.amountMinor }
        val prevInc = activeTxs.filter { it.type == TransactionType.INCOME && it.timestamp in lastMonth.startMillis..lastMonth.endMillis }.sumOf { it.amountMinor }
        val prevExp = activeTxs.filter { it.type == TransactionType.EXPENSE && it.timestamp in lastMonth.startMillis..lastMonth.endMillis }.sumOf { it.amountMinor }
        val threeMoExp = activeTxs.filter { it.type == TransactionType.EXPENSE && it.timestamp in threeMonths.startMillis..threeMonths.endMillis }.sumOf { it.amountMinor }

        val topCats = activeTxs
            .filter { it.type == TransactionType.EXPENSE && it.timestamp in thisMonth.startMillis..thisMonth.endMillis }
            .groupBy { it.categoryId }
            .map { (id, list) -> (id?.let { catMap[it]?.name } ?: "Other") to list.sumOf { it.amountMinor } }
            .sortedByDescending { it.second }
            .take(6)

        val topKeywords = activeTxs
            .filter { it.type == TransactionType.EXPENSE && it.timestamp in threeMonths.startMillis..threeMonths.endMillis && it.note.isNotBlank() }
            .groupBy { SmartQueryParser.normalize(it.note) }
            .map { (k, list) -> k to (list.size to list.sumOf { it.amountMinor }) }
            .sortedByDescending { it.second.second }
            .take(8)

        val monthKey = snapshot.currentMonthKey.ifBlank { DateFormatUtil.monthKey(now) }
        val overallBudget = snapshot.budgets.firstOrNull { it.monthKey == monthKey && it.scope == BudgetScope.OVERALL }
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val totalDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val unpaidBills = snapshot.bills.filter { !it.isPaid }

        return buildString {
            append("Profile: Personal Finance, Currency: $cur, Date progress: day $dayOfMonth/$totalDays\n")
            append("This Month: Income=${MoneyFormat.format(curInc, cur)}, Expense=${MoneyFormat.format(curExp, cur)}, Net=${MoneyFormat.format(curInc - curExp, cur)}\n")
            append("Last Month: Income=${MoneyFormat.format(prevInc, cur)}, Expense=${MoneyFormat.format(prevExp, cur)}\n")
            append("Last 3 Months Total Expense: ${MoneyFormat.format(threeMoExp, cur)}\n")
            if (overallBudget != null) {
                append("Monthly Budget Limit: ${MoneyFormat.format(overallBudget.limitMinor, cur)} (Remaining: ${MoneyFormat.format(overallBudget.limitMinor - curExp, cur)})\n")
            }
            if (topCats.isNotEmpty()) {
                append("Top Categories (This Month): ")
                append(topCats.joinToString(", ") { "${it.first}: ${MoneyFormat.format(it.second, cur)}" })
                append("\n")
            }
            if (topKeywords.isNotEmpty()) {
                append("Top Recurring Reason Keywords (3M): ")
                append(topKeywords.joinToString(", ") { "${it.first} (${it.second.first}x, ${MoneyFormat.format(it.second.second, cur)})" })
                append("\n")
            }
            if (snapshot.goals.isNotEmpty()) {
                append("Savings Goals: ")
                append(snapshot.goals.joinToString(", ") { "${it.name} ${MoneyFormat.format(it.currentMinor, cur)}/${MoneyFormat.format(it.targetMinor, cur)}" })
                append("\n")
            }
            if (unpaidBills.isNotEmpty()) {
                append("Unpaid Bills (${unpaidBills.size}): ")
                append(unpaidBills.take(5).joinToString(", ") { "${it.title} ${MoneyFormat.format(it.amountMinor, cur)}" })
                append("\n")
            }
            val accNames = snapshot.accounts.filter { !it.isArchived }.joinToString(", ") { "${it.name} (${it.type.name})" }
            if (accNames.isNotBlank()) {
                append("Accounts: $accNames")
            }
        }
    }
}
