package com.example.assistant

import com.example.data.db.AccountEntity
import com.example.data.db.AccountType
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.LoanDirection
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceRepository
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.concurrent.atomic.AtomicLong

/**
 * 100% offline, read-only, context-aware financial assistant engine for BATVIO.
 * Reuses FinanceRepository.computeAccountBalances(...) as the single source of truth.
 * Keeps Personal Finance and Business profiles strictly separated.
 * Answers in Roman English by default (or Urdu script only when user types Urdu script).
 */
object BatvioSmartAssistantEngine {
    private val nextId = AtomicLong(1L)

    /**
     * Backward-compatible entry point (single-turn).
     */
    fun answer(
        rawQuery: String,
        snapshot: AssistantLedgerSnapshot,
        isUrdu: Boolean,
    ): AssistantMessage = answerWithContext(
        rawQuery = rawQuery,
        snapshot = snapshot,
        isUrdu = isUrdu,
        context = AssistantConversationContext(),
        activeProfile = if (snapshot.businessSnapshot != null) AssistantProfileType.BUSINESS else AssistantProfileType.PERSONAL,
    ).message

    /**
     * Multi-turn context-aware entry point preserving follow-up memory across messages.
     */
    fun answerWithContext(
        rawQuery: String,
        snapshot: AssistantLedgerSnapshot,
        isUrdu: Boolean,
        context: AssistantConversationContext,
        activeProfile: AssistantProfileType = AssistantProfileType.PERSONAL,
    ): AssistantTurnResult {
        val lang = SmartQueryParser.detectLanguage(rawQuery, isUrdu)
        val parsed = SmartQueryParser.parse(
            rawQuery = rawQuery,
            snapshot = snapshot,
            isUrduPreferred = isUrdu,
            context = context,
            activeProfile = activeProfile,
        )

        // Strictly isolate Business queries to Business snapshot only
        if (activeProfile == AssistantProfileType.BUSINESS && snapshot.businessSnapshot != null) {
            return BatvioBusinessAssistantHandler.handle(
                parsed = parsed,
                biz = snapshot.businessSnapshot,
                lang = lang,
                context = context,
                nextId = nextId,
            )
        }

        val activeTxs = snapshot.transactions.filter { !it.isDeleted }
        val accountMap = snapshot.accounts.associateBy { it.id }
        val categoryMap = snapshot.categories.associateBy { it.id }
        val balancesByAccId = FinanceRepository.computeAccountBalances(
            accounts = snapshot.accounts,
            transactions = activeTxs,
            loans = snapshot.loans,
        )
        val badge = snapshot.profileName.ifBlank { "Personal Finance" }

        return when (parsed) {
            is ParsedAssistantQuery.ClarificationNeeded -> {
                val prompt = when (lang) {
                    AssistantLanguage.URDU_SCRIPT -> parsed.promptUr
                    AssistantLanguage.ENGLISH -> parsed.promptEn
                    AssistantLanguage.ROMAN_URDU -> parsed.promptRoman
                }
                val opts = when (lang) {
                    AssistantLanguage.URDU_SCRIPT -> parsed.optionsUr
                    AssistantLanguage.ENGLISH -> parsed.optionsEn
                    AssistantLanguage.ROMAN_URDU -> parsed.optionsRoman
                }
                AssistantTurnResult(
                    message = AssistantMessage(
                        id = nextId.incrementAndGet(),
                        isUser = false,
                        title = if (lang == AssistantLanguage.URDU_SCRIPT) "وضاحت درکار ہے" else "Thori Clarity Chahiye",
                        text = prompt,
                        clarificationOptions = opts,
                        profileBadge = badge,
                        responseLanguage = lang,
                    ),
                    updatedContext = context.copy(lastLanguage = lang, turnCount = context.turnCount + 1)
                )
            }

            is ParsedAssistantQuery.FollowUpDifference -> {
                val range = parsed.range ?: context.lastRange ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0)
                buildIncomeExpenseDifference(range, activeTxs, accountMap, snapshot.defaultCurrencyCode, lang, badge, context)
            }

            is ParsedAssistantQuery.FollowUpDetailExpand -> buildDetailedExpansion(
                snapshot = snapshot,
                activeTxs = activeTxs,
                balancesByAccId = balancesByAccId,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.ExpenseBreakdown -> buildExpenseBreakdown(
                range = parsed.range ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0),
                detailed = parsed.detailed,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.TopExpenseCategory -> buildTopExpenseCategory(
                range = parsed.range ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0),
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.BudgetSummary -> buildBudgetSummary(
                snapshot = snapshot,
                activeTxs = activeTxs,
                categoryMap = categoryMap,
                filterCategoryId = parsed.categoryId,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.FamilyMembersOverview -> buildFamilyMembersOverview(
                range = parsed.range ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0),
                snapshot = snapshot,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.PeriodSummary -> buildPeriodSummary(
                range = parsed.range,
                focus = parsed.focus,
                detailed = parsed.detailed,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.AllTimeSummary -> buildAllTimeSummary(
                focus = parsed.focus,
                detailed = parsed.detailed,
                snapshot = snapshot,
                activeTxs = activeTxs,
                balancesByAccId = balancesByAccId,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.AccountBalance -> buildAccountBalanceAnswer(
                accountId = parsed.accountId,
                accountTypes = parsed.accountTypes,
                snapshot = snapshot,
                balancesByAccId = balancesByAccId,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.AccountTransactions -> buildAccountTransactionsAnswer(
                accountId = parsed.accountId,
                range = parsed.range,
                snapshot = snapshot,
                balancesByAccId = balancesByAccId,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.PersonLedger -> buildPersonLedgerAnswer(
                personName = parsed.personName,
                memberId = parsed.memberId,
                range = parsed.range,
                snapshot = snapshot,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.CategorySummary -> buildCategoryAnswer(
                categoryId = parsed.categoryId,
                categoryName = parsed.categoryName,
                range = parsed.range,
                detailed = parsed.detailed,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.PeriodComparison -> buildComparisonAnswer(
                cur = parsed.currentRange,
                prev = parsed.previousRange,
                focus = parsed.focus,
                detailed = parsed.detailed,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.ReceivablesPayables -> buildLoansSummary(
                receivablesOnly = parsed.receivablesOnly,
                snapshot = snapshot,
                accountMap = accountMap,
                lang = lang,
                badge = badge,
                context = context,
            )

            is ParsedAssistantQuery.Unknown -> buildHelpfulClarification(
                rawQuery = parsed.rawQuery,
                lang = lang,
                badge = badge,
                context = context,
            )

            // Business intents encountered while in Personal Finance -> politely guide user to Business profile
            else -> AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = "Business Profile Required",
                    text = "Aap abhi Personal Finance profile mein hain. Business sales, purchases, customers, ya suppliers ka data dekhne ke liye upar three-dot menu (⋮) se apna Business profile open karein.",
                    followUpSuggestions = listOf("Is month mere total expenses kitne hain?", "Mere cash aur bank account mein kitne paise hain?"),
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastLanguage = lang, turnCount = context.turnCount + 1),
            )
        }
    }

    private fun buildHelpfulClarification(
        rawQuery: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val text = when (lang) {
            AssistantLanguage.URDU_SCRIPT ->
                "آپ کا سوال تھوڑا واضح کر دیں تاکہ میں درست حساب نکال سکوں۔ مثلاً کیا آپ آمدنی، اخراجات، بیلنس، بجٹ یا کسی مہینے کا موازنہ دیکھنا چاہتے ہیں؟"
            AssistantLanguage.ENGLISH ->
                "I want to give you an accurate answer from your saved records—could you clarify whether you mean income, expenses, account balances, monthly budget, or a period comparison?"
            AssistantLanguage.ROMAN_URDU ->
                "Main aapke actual records se sahi jawab dena chahta hoon—kya aap income, expenses, account balance, monthly budget, ya pichle month se comparison dekhna chahte hain?"
        }
        val opts = when (lang) {
            AssistantLanguage.URDU_SCRIPT -> listOf("آج کتنی جمع رقم ہوئی؟", "اس مہینے کل کتنا خرچ ہوا؟", "میرے پاس کتنا بیلنس بچا ہے؟")
            AssistantLanguage.ENGLISH -> listOf("How much income today?", "Total expenses this month?", "Balance in each account?", "What is my remaining monthly budget?")
            AssistantLanguage.ROMAN_URDU -> listOf("Aj meri kitni income hui?", "Is month mere total expenses kitne hain?", "Mere cash aur bank account mein kitne paise hain?", "Meri monthly budget ki remaining amount kitni hai?")
        }
        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (lang == AssistantLanguage.URDU_SCRIPT) "تھوڑی وضاحت درکار ہے" else "Thori Clarity Chahiye",
                text = text,
                clarificationOptions = opts,
                noDataFound = true,
                profileBadge = badge,
                responseLanguage = lang,
            ),
            // Preserve previous context so user never loses conversation flow!
            updatedContext = context.copy(lastLanguage = lang, turnCount = context.turnCount + 1),
        )
    }

    private fun buildPeriodSummary(
        range: AssistantDateRange,
        focus: AssistantQueryFocus,
        detailed: Boolean,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val periodTxs = activeTxs.filter { it.timestamp in range.startMillis..range.endMillis }
        val incomeTxs = periodTxs.filter { it.type == TransactionType.INCOME }
        val expenseTxs = periodTxs.filter { it.type == TransactionType.EXPENSE }
        val lbl = labelFor(range, lang)

        if (periodTxs.isEmpty() || (focus == AssistantQueryFocus.INCOME && incomeTxs.isEmpty()) || (focus == AssistantQueryFocus.EXPENSE && expenseTxs.isEmpty())) {
            val futureHint = if (range.isFuture) {
                when (lang) {
                    AssistantLanguage.URDU_SCRIPT -> " یہ مستقبل کی تاریخ ہے اور اس دن کا کوئی اندراج محفوظ نہیں ہے۔"
                    AssistantLanguage.ENGLISH -> " That is a future date with no recorded transactions."
                    AssistantLanguage.ROMAN_URDU -> " Ye future date hai aur abhi tak is din ka koi record save nahi hua."
                }
            } else ""
            val msg = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (lang == AssistantLanguage.URDU_SCRIPT) "$lbl کا حساب" else "$lbl Summary",
                text = when (lang) {
                    AssistantLanguage.URDU_SCRIPT -> "$lbl کے لیے کوئی matching ریکارڈ موجود نہیں ہے۔$futureHint"
                    AssistantLanguage.ENGLISH -> "No matching transactions found for $lbl.$futureHint"
                    AssistantLanguage.ROMAN_URDU -> "$lbl ke liye abhi koi matching transaction record mojood nahi hai.$futureHint"
                },
                followUpSuggestions = listOf("Is month mere total expenses kitne hain?", "Mere cash aur bank account mein kitne paise hain?"),
                noDataFound = true,
                profileBadge = badge,
                responseLanguage = lang,
            )
            return AssistantTurnResult(
                msg,
                context.copy(
                    lastProfile = AssistantProfileType.PERSONAL,
                    lastIntentKey = "period_summary",
                    lastFocus = focus,
                    lastRange = range,
                    lastLanguage = lang,
                    turnCount = context.turnCount + 1,
                )
            )
        }

        val currencies = (incomeTxs + expenseTxs).map { currencyOf(it, accountMap, defaultCurrency) }.distinct()
        if (currencies.isEmpty()) {
            val txCount = periodTxs.size
            val msg = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (lang == AssistantLanguage.URDU_SCRIPT) "$lbl کا خلاصہ" else "$lbl Summary",
                text = when (lang) {
                    AssistantLanguage.URDU_SCRIPT -> "اس مدت میں صرف $txCount منتقلی/ایڈجسٹمنٹ ٹرانزیکشنز ہیں۔ منتقلی آمدنی یا خرچ میں شمار نہیں ہوتی۔"
                    AssistantLanguage.ENGLISH -> "Only $txCount transfer/adjustment entries exist in $lbl. Transfers are excluded from income and expenses."
                    AssistantLanguage.ROMAN_URDU -> "$lbl mein sirf $txCount transfer/adjustment entries hain. Internal transfers income ya expense mein count nahi hote."
                },
                relatedTransactions = toRelated(periodTxs.take(6), accountMap, categoryMap, defaultCurrency, lang),
                showViewAllAction = true,
                profileBadge = badge,
                responseLanguage = lang,
            )
            return AssistantTurnResult(msg, context.copy(lastIntentKey = "period_summary", lastRange = range, lastFocus = focus, lastLanguage = lang))
        }

        val lines = mutableListOf<AssistantSummaryLine>()
        val isMultiCurrency = currencies.size > 1
        val narrative = StringBuilder()
        var topCatId: Long? = null
        var topCatName: String? = null

        currencies.forEach { cur ->
            val curInc = incomeTxs.filter { currencyOf(it, accountMap, defaultCurrency) == cur }.sumOf { it.amountMinor }
            val curExp = expenseTxs.filter { currencyOf(it, accountMap, defaultCurrency) == cur }.sumOf { it.amountMinor }
            val curNet = curInc - curExp
            val prefix = if (isMultiCurrency) "[$cur] " else ""
            lines.add(AssistantSummaryLine("${prefix}${if (lang == AssistantLanguage.URDU_SCRIPT) "کل جمع" else "Total Income"}", MoneyFormat.format(curInc, cur), AssistantTone.INCOME))
            lines.add(AssistantSummaryLine("${prefix}${if (lang == AssistantLanguage.URDU_SCRIPT) "کل مائنس" else "Total Expense"}", MoneyFormat.format(curExp, cur), AssistantTone.EXPENSE))
            lines.add(AssistantSummaryLine("${prefix}${if (lang == AssistantLanguage.URDU_SCRIPT) "نیٹ فرق" else "Net Difference"}", MoneyFormat.format(curNet, cur), if (curNet >= 0) AssistantTone.INCOME else AssistantTone.EXPENSE))
        }

        if (!isMultiCurrency) {
            val cur = currencies.first()
            val curInc = incomeTxs.sumOf { it.amountMinor }
            val curExp = expenseTxs.sumOf { it.amountMinor }
            val curNet = curInc - curExp
            when (lang) {
                AssistantLanguage.URDU_SCRIPT -> {
                    narrative.append("یہ اعداد صرف $lbl کے اصل محفوظ شدہ ریکارڈ سے حاصل کیے گئے ہیں۔")
                }
                AssistantLanguage.ENGLISH -> {
                    when (focus) {
                        AssistantQueryFocus.INCOME -> narrative.append("For $lbl, your total income is ${MoneyFormat.format(curInc, cur)} across ${incomeTxs.size} transaction(s).")
                        AssistantQueryFocus.EXPENSE -> narrative.append("For $lbl, your total expenses are ${MoneyFormat.format(curExp, cur)} across ${expenseTxs.size} transaction(s).")
                        else -> narrative.append("For $lbl, total income is ${MoneyFormat.format(curInc, cur)}, total expenses are ${MoneyFormat.format(curExp, cur)}, leaving a net difference of ${MoneyFormat.format(curNet, cur)}.")
                    }
                }
                AssistantLanguage.ROMAN_URDU -> {
                    when (focus) {
                        AssistantQueryFocus.INCOME -> narrative.append("$lbl aapki total income ${MoneyFormat.format(curInc, cur)} hai (${incomeTxs.size} entries).")
                        AssistantQueryFocus.EXPENSE -> narrative.append("$lbl aapke total expenses ${MoneyFormat.format(curExp, cur)} hain (${expenseTxs.size} entries).")
                        else -> narrative.append("$lbl aapki total income ${MoneyFormat.format(curInc, cur)} aur total expenses ${MoneyFormat.format(curExp, cur)} hain. Dono ka difference ${MoneyFormat.format(curNet, cur)} hai.")
                    }
                }
            }
        } else {
            narrative.append(if (lang == AssistantLanguage.URDU_SCRIPT) "مختلف کرنسیوں کو الگ الگ دکھایا گیا ہے۔" else "Multiple currencies are shown separately (never added together).")
        }

        // Category breakdown when focused on expense or detailed
        if (!isMultiCurrency && expenseTxs.isNotEmpty() && focus != AssistantQueryFocus.INCOME) {
            val grouped = expenseTxs.groupBy { it.categoryId }
                .map { (catId, list) ->
                    val name = catId?.let { categoryMap[it] }?.let {
                        if (lang == AssistantLanguage.URDU_SCRIPT && it.nameUrdu.isNotBlank()) it.nameUrdu else it.name
                    } ?: "Other Expenses"
                    Triple(catId, name, list.sumOf { it.amountMinor })
                }
                .sortedByDescending { it.third }
            val top = grouped.firstOrNull()
            if (top != null) {
                topCatId = top.first
                topCatName = top.second
                lines.add(
                    AssistantSummaryLine(
                        if (lang == AssistantLanguage.URDU_SCRIPT) "سب سے زیادہ خرچ" else "Top Expense Category",
                        "${top.second} (${MoneyFormat.format(top.third, currencies.first())})",
                        AssistantTone.EXPENSE
                    )
                )
                if ((detailed || focus == AssistantQueryFocus.EXPENSE) && lang != AssistantLanguage.URDU_SCRIPT) {
                    narrative.append("\n\nCategory breakdown:")
                    grouped.forEach { (_, name, sum) ->
                        narrative.append("\n- $name: ${MoneyFormat.format(sum, currencies.first())}")
                    }
                    narrative.append("\n\nSab se zyada expense ${top.second} category mein hua hai.")
                    narrative.append("\nAgar aap chahein to main ${top.second} category ki individual transactions aur unki dates bhi bata sakta hoon.")
                }
            }
        }

        val relevantTxs = when (focus) {
            AssistantQueryFocus.INCOME -> incomeTxs
            AssistantQueryFocus.EXPENSE -> expenseTxs
            else -> incomeTxs + expenseTxs
        }.sortedByDescending { it.timestamp }

        lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "ٹرانزیکشنز" else "Transactions", relevantTxs.size.toString(), AssistantTone.NEUTRAL))

        val transferCount = periodTxs.count { it.type == TransactionType.TRANSFER }
        val note = buildString {
            if (isMultiCurrency) {
                append(if (lang == AssistantLanguage.URDU_SCRIPT) "مختلف کرنسیوں کو الگ الگ دکھایا گیا ہے۔ " else "Different currencies are shown separately (never combined). ")
            }
            if (transferCount > 0) {
                append(if (lang == AssistantLanguage.URDU_SCRIPT) "$transferCount اکاؤنٹ منتقلی آمدنی/خرچ سے خارج رکھی گئیں۔" else "$transferCount internal transfer(s) excluded from income/expense.")
            }
        }.trim()

        val followUps = when (lang) {
            AssistantLanguage.URDU_SCRIPT -> listOf("گزشتہ مہینے کے مقابلے میں فرق بتائیں")
            AssistantLanguage.ENGLISH -> listOf(
                if (focus == AssistantQueryFocus.INCOME) "And expenses?" else "Which category was highest?",
                "What is the difference between both?",
                "Compare with last month",
            )
            AssistantLanguage.ROMAN_URDU -> listOf(
                if (focus == AssistantQueryFocus.INCOME) "Aur expenses?" else "Sab se zyada kis cheez par hua?",
                "Dono ka difference batao",
                "Ab pichle month se compare karo",
            )
        }

        val msg = AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (lang == AssistantLanguage.URDU_SCRIPT) "$lbl کی مالی تفصیل" else "$lbl Financial Summary",
            text = narrative.toString(),
            summaryLines = lines,
            relatedTransactions = toRelated(relevantTxs.take(if (detailed) 15 else 6), accountMap, categoryMap, defaultCurrency, lang),
            followUpSuggestions = followUps,
            showViewAllAction = relevantTxs.isNotEmpty(),
            note = note,
            profileBadge = badge,
            responseLanguage = lang,
        )

        return AssistantTurnResult(
            msg,
            context.copy(
                lastProfile = AssistantProfileType.PERSONAL,
                lastIntentKey = "period_summary",
                lastFocus = focus,
                lastRange = range,
                lastTopCategoryId = topCatId ?: context.lastTopCategoryId,
                lastTopCategoryName = topCatName ?: context.lastTopCategoryName,
                lastLanguage = lang,
                lastDetailed = detailed,
                turnCount = context.turnCount + 1,
            )
        )
    }

    private fun buildExpenseBreakdown(
        range: AssistantDateRange,
        detailed: Boolean,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val expenseTxs = activeTxs.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in range.startMillis..range.endMillis
        }.sortedByDescending { it.timestamp }
        val lbl = labelFor(range, lang)

        if (expenseTxs.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = "$lbl Expenses Breakdown",
                    text = "$lbl mein abhi koi expense transaction record nahi hai.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "expense_breakdown", lastFocus = AssistantQueryFocus.EXPENSE, lastRange = range, lastLanguage = lang),
            )
        }

        val cur = currencyOf(expenseTxs.first(), accountMap, defaultCurrency)
        val totalExp = expenseTxs.sumOf { it.amountMinor }
        val grouped = expenseTxs.groupBy { it.categoryId }
            .map { (catId, list) ->
                val name = catId?.let { categoryMap[it] }?.name ?: "Other Expenses"
                Triple(catId, name, list)
            }
            .sortedByDescending { it.third.sumOf { tx -> tx.amountMinor } }

        val top = grouped.first()
        val topAmt = top.third.sumOf { it.amountMinor }

        val lines = grouped.map { (_, name, list) ->
            val sum = list.sumOf { it.amountMinor }
            val pct = if (totalExp > 0L) BigDecimal(sum).multiply(BigDecimal(100)).divide(BigDecimal(totalExp), 1, RoundingMode.HALF_UP) else BigDecimal.ZERO
            AssistantSummaryLine("$name (${list.size} tx • $pct%)", MoneyFormat.format(sum, cur), AssistantTone.EXPENSE)
        } + AssistantSummaryLine("Total Expenses", MoneyFormat.format(totalExp, cur), AssistantTone.NEUTRAL)

        val text = buildString {
            if (lang == AssistantLanguage.ENGLISH) {
                append("For $lbl, your total expenses are ${MoneyFormat.format(totalExp, cur)} across ${expenseTxs.size} transactions.")
                append("\n\nCategory breakdown:")
                grouped.forEach { (_, name, list) ->
                    append("\n- $name: ${MoneyFormat.format(list.sumOf { it.amountMinor }, cur)} (${list.size} tx)")
                }
                append("\n\nHighest spending category: ${top.second} (${MoneyFormat.format(topAmt, cur)}).")
                append("\nAsk \"show ${top.second} details\" if you'd like its individual transactions and dates.")
            } else {
                append("$lbl aapke total expenses ${MoneyFormat.format(totalExp, cur)} hain (${expenseTxs.size} transactions).")
                append("\n\nCategory breakdown:")
                grouped.forEach { (_, name, list) ->
                    append("\n- $name: ${MoneyFormat.format(list.sumOf { it.amountMinor }, cur)}")
                }
                append("\n\nSab se zyada expense ${top.second} category mein hua hai (${MoneyFormat.format(topAmt, cur)}).")
                append("\nAgar aap chahein to main ${top.second} category ki individual transactions aur unki dates bhi bata sakta hoon.")
            }
        }

        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = "$lbl Expense Breakdown",
                text = text,
                summaryLines = lines,
                relatedTransactions = toRelated(expenseTxs.take(if (detailed) 15 else 8), accountMap, categoryMap, defaultCurrency, lang),
                followUpSuggestions = listOf("Uski detail batao", "Ab pichle month se compare karo", "Aur income?"),
                showViewAllAction = true,
                note = "Transfers aur opening balances expenses mein shamil nahi hain.",
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastProfile = AssistantProfileType.PERSONAL,
                lastIntentKey = "expense_breakdown",
                lastFocus = AssistantQueryFocus.EXPENSE,
                lastRange = range,
                lastTopCategoryId = top.first,
                lastTopCategoryName = top.second,
                lastCategoryId = top.first,
                lastCategoryName = top.second,
                lastLanguage = lang,
                lastDetailed = true,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildTopExpenseCategory(
        range: AssistantDateRange,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val expenseTxs = activeTxs.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in range.startMillis..range.endMillis
        }
        val lbl = labelFor(range, lang)
        if (expenseTxs.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = "Top Expense Category • $lbl",
                    text = "$lbl mein koi expense record mojood nahi hai.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "top_expense", lastRange = range, lastFocus = AssistantQueryFocus.EXPENSE, lastLanguage = lang),
            )
        }
        val cur = currencyOf(expenseTxs.first(), accountMap, defaultCurrency)
        val totalExp = expenseTxs.sumOf { it.amountMinor }
        val grouped = expenseTxs.groupBy { it.categoryId }
            .map { (catId, list) ->
                val name = catId?.let { categoryMap[it] }?.name ?: "Other Expenses"
                Triple(catId, name, list)
            }
            .sortedByDescending { it.third.sumOf { tx -> tx.amountMinor } }
        val top = grouped.first()
        val topAmt = top.third.sumOf { it.amountMinor }
        val pct = if (totalExp > 0L) BigDecimal(topAmt).multiply(BigDecimal(100)).divide(BigDecimal(totalExp), 1, RoundingMode.HALF_UP) else BigDecimal.ZERO

        val lines = grouped.take(5).map { (_, name, list) ->
            AssistantSummaryLine(name, MoneyFormat.format(list.sumOf { it.amountMinor }, cur), AssistantTone.EXPENSE)
        }
        val text = if (lang == AssistantLanguage.ENGLISH) {
            "In $lbl, your highest spending category is ${top.second} with ${MoneyFormat.format(topAmt, cur)} ($pct% of total ${MoneyFormat.format(totalExp, cur)} across ${top.third.size} transaction(s)).\n\nAsk \"give me details\" to view every transaction in ${top.second}."
        } else {
            "$lbl sab se zyada kharch ${top.second} category mein hua hai: ${MoneyFormat.format(topAmt, cur)} (total ${MoneyFormat.format(totalExp, cur)} ka $pct%, ${top.third.size} entries).\n\nAgar aap chahein to \"uski detail batao\" likhein, main ${top.second} ki sari transactions aur dates dikha dunga."
        }
        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = "Top Expense • ${top.second}",
                text = text,
                summaryLines = lines,
                relatedTransactions = toRelated(top.third.sortedByDescending { it.timestamp }.take(5), accountMap, categoryMap, defaultCurrency, lang),
                followUpSuggestions = listOf("Uski detail batao", "Is report ko aur detail se samjhao", "Ab pichle month se compare karo"),
                showViewAllAction = true,
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastProfile = AssistantProfileType.PERSONAL,
                lastIntentKey = "top_expense",
                lastFocus = AssistantQueryFocus.EXPENSE,
                lastRange = range,
                lastTopCategoryId = top.first,
                lastTopCategoryName = top.second,
                lastCategoryId = top.first,
                lastCategoryName = top.second,
                lastLanguage = lang,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildIncomeExpenseDifference(
        range: AssistantDateRange,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val txs = activeTxs.filter { it.timestamp in range.startMillis..range.endMillis }
        val inc = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val exp = txs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        val diff = inc - exp
        val lbl = labelFor(range, lang)
        val cur = txs.firstOrNull()?.let { currencyOf(it, accountMap, defaultCurrency) } ?: defaultCurrency
        val statusText = when {
            diff > 0L -> "Surplus (Bachat)"
            diff < 0L -> "Deficit (Zyada Kharch)"
            else -> "Balanced"
        }
        val lines = listOf(
            AssistantSummaryLine("Total Income ($lbl)", MoneyFormat.format(inc, cur), AssistantTone.INCOME),
            AssistantSummaryLine("Total Expenses ($lbl)", MoneyFormat.format(exp, cur), AssistantTone.EXPENSE),
            AssistantSummaryLine("Difference ($statusText)", (if (diff > 0) "+" else "") + MoneyFormat.format(diff, cur), if (diff >= 0) AssistantTone.INCOME else AssistantTone.EXPENSE),
        )
        val text = if (lang == AssistantLanguage.ENGLISH) {
            "For $lbl:\nIncome (${MoneyFormat.format(inc, cur)}) − Expenses (${MoneyFormat.format(exp, cur)}) = ${(if (diff > 0) "+" else "")}${MoneyFormat.format(diff, cur)} ($statusText)."
        } else {
            "$lbl ka hisab:\nIncome (${MoneyFormat.format(inc, cur)}) − Expenses (${MoneyFormat.format(exp, cur)}) = ${(if (diff > 0) "+" else "")}${MoneyFormat.format(diff, cur)} ($statusText)."
        }
        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = "Income vs Expense Difference • $lbl",
                text = text,
                summaryLines = lines,
                followUpSuggestions = listOf("Ab pichle month se compare karo", "Is report ko aur detail se samjhao", "Sab se zyada kis cheez par hua?"),
                note = "Transfers aur opening balance calculation se bahar rakhe gaye hain.",
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastIntentKey = "difference",
                lastRange = range,
                lastFocus = AssistantQueryFocus.ALL,
                lastLanguage = lang,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildBudgetSummary(
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        filterCategoryId: Long?,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val monthKey = snapshot.currentMonthKey.ifBlank { DateFormatUtil.monthKey(snapshot.nowMillis) }
        val monthBudgets = snapshot.budgets.filter {
            it.monthKey == monthKey && (filterCategoryId == null || it.targetId == filterCategoryId)
        }
        val monthRange = SmartQueryParser.monthRange(snapshot.nowMillis, 0)
        val monthExpenses = activeTxs.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in monthRange.startMillis..monthRange.endMillis
        }
        val totalSpentMonth = monthExpenses.sumOf { it.amountMinor }
        val cur = snapshot.defaultCurrencyCode

        if (monthBudgets.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = "Monthly Budget Status",
                    text = if (lang == AssistantLanguage.ENGLISH) {
                        "No monthly budget is set yet for this month ($monthKey). Current month spending is ${MoneyFormat.format(totalSpentMonth, cur)}. You can set a budget inside Analytics → Monthly Budget."
                    } else {
                        "Is month ($monthKey) ke liye abhi koi monthly budget set nahi hua. Mojooda kharch ${MoneyFormat.format(totalSpentMonth, cur)} hai. Aap Analytics → Monthly Budget mein limit set kar sakte hain."
                    },
                    summaryLines = listOf(AssistantSummaryLine("Spent This Month", MoneyFormat.format(totalSpentMonth, cur), AssistantTone.EXPENSE)),
                    noDataFound = true,
                    followUpSuggestions = listOf("Is month mere total expenses kitne hain?", "Sab se zyada kis cheez par hua?"),
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "budget_summary", lastRange = monthRange, lastLanguage = lang),
            )
        }

        val overall = monthBudgets.firstOrNull { it.scope == BudgetScope.OVERALL }
        val catBudgets = monthBudgets.filter { it.scope == BudgetScope.CATEGORY }
        val totalLimit = overall?.limitMinor ?: catBudgets.sumOf { it.limitMinor }
        val effectiveSpent = if (overall != null) {
            totalSpentMonth
        } else {
            catBudgets.sumOf { b ->
                monthExpenses.filter { it.categoryId == b.targetId }.sumOf { it.amountMinor }
            }
        }
        val remaining = totalLimit - effectiveSpent
        val pct = if (totalLimit > 0L) BigDecimal(effectiveSpent).multiply(BigDecimal(100)).divide(BigDecimal(totalLimit), 1, RoundingMode.HALF_UP) else BigDecimal.ZERO

        val lines = mutableListOf<AssistantSummaryLine>()
        lines.add(AssistantSummaryLine("Total Monthly Budget", MoneyFormat.format(totalLimit, cur), AssistantTone.BALANCE))
        lines.add(AssistantSummaryLine("Spent", MoneyFormat.format(effectiveSpent, cur), AssistantTone.EXPENSE))
        lines.add(AssistantSummaryLine("Remaining Budget", MoneyFormat.format(remaining, cur), if (remaining >= 0) AssistantTone.INCOME else AssistantTone.EXPENSE))
        lines.add(AssistantSummaryLine("Used", "$pct%", if (remaining >= 0) AssistantTone.NEUTRAL else AssistantTone.WARNING))

        val narrative = StringBuilder()
        narrative.append("Is month ($monthKey) aapka total budget ${MoneyFormat.format(totalLimit, cur)} hai. ")
        narrative.append("Ab tak ${MoneyFormat.format(effectiveSpent, cur)} ($pct%) kharch ho chuka hai aur remaining amount ${MoneyFormat.format(remaining, cur)} hai.")
        if (catBudgets.isNotEmpty()) {
            narrative.append("\n\nCategory budgets:")
            catBudgets.forEach { b ->
                val catName = b.targetId?.let { categoryMap[it]?.name } ?: "Category"
                val spent = monthExpenses.filter { it.categoryId == b.targetId }.sumOf { it.amountMinor }
                val rem = b.limitMinor - spent
                lines.add(AssistantSummaryLine("$catName (${MoneyFormat.format(spent, cur)} / ${MoneyFormat.format(b.limitMinor, cur)})", "Rem: ${MoneyFormat.format(rem, cur)}", if (rem >= 0) AssistantTone.INCOME else AssistantTone.EXPENSE))
                narrative.append("\n- $catName: Limit ${MoneyFormat.format(b.limitMinor, cur)}, Spent ${MoneyFormat.format(spent, cur)}, Remaining ${MoneyFormat.format(rem, cur)}")
            }
        }
        if (remaining < 0L) {
            narrative.append("\n\nAlert: Aap apne monthly budget se ${MoneyFormat.format(-remaining, cur)} upar ja chuke hain.")
        }

        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = "Monthly Budget • $monthKey",
                text = narrative.toString(),
                summaryLines = lines,
                followUpSuggestions = listOf("Is month mere total expenses kitne hain?", "Sab se zyada kis cheez par hua?", "Ab pichle month se compare karo"),
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastIntentKey = "budget_summary",
                lastRange = monthRange,
                lastFocus = AssistantQueryFocus.EXPENSE,
                lastLanguage = lang,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildDetailedExpansion(
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        balancesByAccId: Map<Long, Long>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        return when (context.lastIntentKey) {
            "comparison" -> buildComparisonAnswer(
                cur = context.lastRange ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0),
                prev = context.lastPreviousRange ?: SmartQueryParser.monthRange(snapshot.nowMillis, -1),
                focus = context.lastFocus,
                detailed = true,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )
            "top_expense", "category_summary" -> {
                val catId = context.lastTopCategoryId ?: context.lastCategoryId
                if (catId != null) {
                    buildCategoryAnswer(
                        categoryId = catId,
                        categoryName = context.lastTopCategoryName ?: context.lastCategoryName ?: "Category",
                        range = context.lastRange,
                        detailed = true,
                        activeTxs = activeTxs,
                        accountMap = accountMap,
                        categoryMap = categoryMap,
                        defaultCurrency = snapshot.defaultCurrencyCode,
                        lang = lang,
                        badge = badge,
                        context = context,
                    )
                } else {
                    buildExpenseBreakdown(
                        range = context.lastRange ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0),
                        detailed = true,
                        activeTxs = activeTxs,
                        accountMap = accountMap,
                        categoryMap = categoryMap,
                        defaultCurrency = snapshot.defaultCurrencyCode,
                        lang = lang,
                        badge = badge,
                        context = context,
                    )
                }
            }
            "budget_summary" -> buildBudgetSummary(snapshot, activeTxs, categoryMap, null, lang, badge, context)
            "account_balance" -> buildAccountBalanceAnswer(
                accountId = context.lastAccountId,
                accountTypes = context.lastAccountTypes,
                snapshot = snapshot,
                balancesByAccId = balancesByAccId,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                lang = lang,
                badge = badge,
                context = context,
            )
            else -> buildExpenseBreakdown(
                range = context.lastRange ?: SmartQueryParser.monthRange(snapshot.nowMillis, 0),
                detailed = true,
                activeTxs = activeTxs,
                accountMap = accountMap,
                categoryMap = categoryMap,
                defaultCurrency = snapshot.defaultCurrencyCode,
                lang = lang,
                badge = badge,
                context = context,
            )
        }
    }

    private fun buildFamilyMembersOverview(
        range: AssistantDateRange,
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val activeMembers = snapshot.members.filter { !it.isDeleted }
        if (activeMembers.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = "Family Members",
                    text = "Abhi koi family member add nahi hua hai.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "family_overview", lastRange = range, lastLanguage = lang),
            )
        }
        val splitsByTx = snapshot.splits.groupBy { it.transactionId }
        val periodExp = activeTxs.filter { it.type == TransactionType.EXPENSE && it.timestamp in range.startMillis..range.endMillis }
        val cur = snapshot.defaultCurrencyCode
        val totals = mutableMapOf<Long, Long>()
        periodExp.forEach { tx ->
            val sp = splitsByTx[tx.id].orEmpty()
            if (sp.isNotEmpty()) sp.forEach { totals[it.memberId] = (totals[it.memberId] ?: 0L) + it.amountMinor }
            else if (tx.memberId != null) totals[tx.memberId] = (totals[tx.memberId] ?: 0L) + tx.amountMinor
        }
        val lines = activeMembers.map { m ->
            AssistantSummaryLine("${m.name} (${m.relationship})", MoneyFormat.format(totals[m.id] ?: 0L, cur), AssistantTone.EXPENSE)
        }
        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = "Family Spending • ${labelFor(range, lang)}",
                text = "${labelFor(range, lang)} mein har family member ka actual kharch:",
                summaryLines = lines,
                relatedTransactions = toRelated(periodExp.filter { it.memberId != null }.take(6), accountMap, categoryMap, cur, lang),
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(lastIntentKey = "family_overview", lastRange = range, lastLanguage = lang, turnCount = context.turnCount + 1),
        )
    }

    private fun buildAllTimeSummary(
        focus: AssistantQueryFocus,
        detailed: Boolean,
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        balancesByAccId: Map<Long, Long>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val defaultCur = snapshot.defaultCurrencyCode
        val activeAccounts = snapshot.accounts.filter { !it.isArchived }
        val currencies = (activeAccounts.map { it.currency } +
            activeTxs.map { currencyOf(it, accountMap, defaultCur) }).distinct()

        if (activeAccounts.isEmpty() && activeTxs.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = if (lang == AssistantLanguage.URDU_SCRIPT) "مجموعی مالی خلاصہ" else "Overall Financial Summary",
                    text = if (lang == AssistantLanguage.URDU_SCRIPT) "ابھی تک کوئی اکاؤنٹ یا ٹرانزیکشن محفوظ نہیں ہے۔" else "No accounts or transactions are saved yet.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "all_time_summary", lastFocus = focus, lastLanguage = lang),
            )
        }

        val isMultiCurrency = currencies.size > 1
        val lines = mutableListOf<AssistantSummaryLine>()
        currencies.forEach { cur ->
            val prefix = if (isMultiCurrency) "[$cur] " else ""
            val curBal = activeAccounts.filter { it.currency == cur }.sumOf { balancesByAccId[it.id] ?: 0L }
            val curInc = activeTxs.filter { it.type == TransactionType.INCOME && currencyOf(it, accountMap, defaultCur) == cur }.sumOf { it.amountMinor }
            val curExp = activeTxs.filter { it.type == TransactionType.EXPENSE && currencyOf(it, accountMap, defaultCur) == cur }.sumOf { it.amountMinor }

            if (focus == AssistantQueryFocus.ALL || focus == AssistantQueryFocus.INCOME) {
                lines.add(AssistantSummaryLine("${prefix}${if (lang == AssistantLanguage.URDU_SCRIPT) "کل جمع (آمدنی)" else "Total Income"}", MoneyFormat.format(curInc, cur), AssistantTone.INCOME))
            }
            if (focus == AssistantQueryFocus.ALL || focus == AssistantQueryFocus.EXPENSE) {
                lines.add(AssistantSummaryLine("${prefix}${if (lang == AssistantLanguage.URDU_SCRIPT) "کل مائنس (اخراجات)" else "Total Expenses"}", MoneyFormat.format(curExp, cur), AssistantTone.EXPENSE))
            }
            if (focus == AssistantQueryFocus.ALL || focus == AssistantQueryFocus.BALANCE) {
                lines.add(AssistantSummaryLine("${prefix}${if (lang == AssistantLanguage.URDU_SCRIPT) "موجودہ بیلنس" else "Remaining Balance"}", MoneyFormat.format(curBal, cur), if (curBal >= 0) AssistantTone.BALANCE else AssistantTone.EXPENSE))
            }
        }

        val related = when (focus) {
            AssistantQueryFocus.INCOME -> activeTxs.filter { it.type == TransactionType.INCOME }
            AssistantQueryFocus.EXPENSE -> activeTxs.filter { it.type == TransactionType.EXPENSE }
            else -> activeTxs.filter { it.type == TransactionType.INCOME || it.type == TransactionType.EXPENSE }
        }.sortedByDescending { it.timestamp }.take(if (detailed) 12 else 6)

        val note = if (isMultiCurrency) {
            if (lang == AssistantLanguage.URDU_SCRIPT) "مختلف کرنسیوں کو الگ الگ دکھایا گیا ہے اور جمع نہیں کیا گیا۔" else "Different currencies are never added together."
        } else {
            if (lang == AssistantLanguage.URDU_SCRIPT) "ابتدائی بیلنس اور اکاؤنٹ منتقلی آمدنی یا خرچ میں شامل نہیں۔" else "Opening balances and internal transfers are excluded from income/expense."
        }

        val msg = AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = if (lang == AssistantLanguage.URDU_SCRIPT) "مجموعی مالی تفصیل" else "Overall Financial Summary",
            text = if (lang == AssistantLanguage.URDU_SCRIPT) "تمام فعال اکاؤنٹس اور اصل لیجر ریکارڈ کے مطابق:" else "Calculated from all active accounts and saved ledger records:",
            summaryLines = lines,
            relatedTransactions = toRelated(related, accountMap, categoryMap, defaultCur, lang),
            followUpSuggestions = listOf("Aur expenses?", "Dono ka difference batao", "Ab pichle month se compare karo"),
            showViewAllAction = related.isNotEmpty(),
            note = note,
            profileBadge = badge,
            responseLanguage = lang,
        )
        return AssistantTurnResult(
            msg,
            context.copy(
                lastIntentKey = "all_time_summary",
                lastFocus = focus,
                lastLanguage = lang,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildAccountBalanceAnswer(
        accountId: Long?,
        accountTypes: Set<AccountType>,
        snapshot: AssistantLedgerSnapshot,
        balancesByAccId: Map<Long, Long>,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val targetAccounts = when {
            accountId != null -> snapshot.accounts.filter { it.id == accountId }
            accountTypes.isNotEmpty() -> snapshot.accounts.filter { !it.isArchived && it.type in accountTypes }
            else -> snapshot.accounts.filter { !it.isArchived }
        }
        if (targetAccounts.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = if (lang == AssistantLanguage.URDU_SCRIPT) "اکاؤنٹ بیلنس" else "Account Balance",
                    text = if (lang == AssistantLanguage.URDU_SCRIPT) "کوئی فعال اکاؤنٹ نہیں ملا۔" else "Is type ka koi active account abhi save nahi hai.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "account_balance", lastAccountTypes = accountTypes, lastLanguage = lang),
            )
        }

        val lines = mutableListOf<AssistantSummaryLine>()
        targetAccounts.forEach { acc ->
            val bal = balancesByAccId[acc.id] ?: 0L
            lines.add(
                AssistantSummaryLine(
                    label = "${acc.name} (${acc.currency})",
                    valueText = MoneyFormat.format(bal, acc.currency),
                    tone = if (bal >= 0) AssistantTone.BALANCE else AssistantTone.EXPENSE,
                )
            )
        }

        val byCur = targetAccounts.groupBy { it.currency }
        if (targetAccounts.size > 1) {
            byCur.forEach { (cur, accs) ->
                val sum = accs.sumOf { balancesByAccId[it.id] ?: 0L }
                lines.add(AssistantSummaryLine("Total ($cur)", MoneyFormat.format(sum, cur), AssistantTone.BALANCE))
            }
        }

        val related = if (accountId != null) {
            activeTxs.filter { it.accountId == accountId || it.toAccountId == accountId }
                .sortedByDescending { it.timestamp }
                .take(6)
        } else emptyList()

        val title = when {
            accountId != null -> targetAccounts.first().name
            accountTypes.isNotEmpty() -> accountTypes.joinToString(" & ") { it.name.lowercase().replaceFirstChar { c -> c.uppercase() } } + " Balance"
            lang == AssistantLanguage.URDU_SCRIPT -> "تمام اکاؤنٹس کا بیلنس"
            else -> "Account Balances Breakdown"
        }

        val narrative = if (lang == AssistantLanguage.URDU_SCRIPT) {
            "ہر اکاؤنٹ کا موجودہ اصل بیلنس:"
        } else if (byCur.size == 1 && targetAccounts.size > 1) {
            val cur = byCur.keys.first()
            val sum = targetAccounts.sumOf { balancesByAccId[it.id] ?: 0L }
            "In selected accounts ka combined balance ${MoneyFormat.format(sum, cur)} hai (neeche har account alag se diya gaya hai):"
        } else {
            "Har active account ka exact mojooda balance:"
        }

        val msg = AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = title,
            text = narrative,
            summaryLines = lines,
            relatedTransactions = toRelated(related, accountMap, categoryMap, snapshot.defaultCurrencyCode, lang),
            followUpSuggestions = listOf("Is month mere total expenses kitne hain?", "Aj meri kitni income hui?"),
            showViewAllAction = accountId != null && related.isNotEmpty(),
            profileBadge = badge,
            responseLanguage = lang,
        )
        return AssistantTurnResult(
            msg,
            context.copy(
                lastIntentKey = "account_balance",
                lastAccountId = accountId,
                lastAccountTypes = accountTypes,
                lastLanguage = lang,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildAccountTransactionsAnswer(
        accountId: Long,
        range: AssistantDateRange?,
        snapshot: AssistantLedgerSnapshot,
        balancesByAccId: Map<Long, Long>,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val acc = accountMap[accountId]
        val txs = activeTxs.filter {
            (it.accountId == accountId || it.toAccountId == accountId) &&
                (range == null || it.timestamp in range.startMillis..range.endMillis)
        }.sortedByDescending { it.timestamp }
        val bal = balancesByAccId[accountId] ?: 0L
        val cur = acc?.currency ?: snapshot.defaultCurrencyCode
        val msg = AssistantMessage(
            id = nextId.incrementAndGet(),
            isUser = false,
            title = "${acc?.name ?: "Account"} Transactions",
            text = "${acc?.name ?: "Account"} ka current balance ${MoneyFormat.format(bal, cur)} hai (${txs.size} transactions milin).",
            summaryLines = listOf(AssistantSummaryLine("Current Balance", MoneyFormat.format(bal, cur), AssistantTone.BALANCE)),
            relatedTransactions = toRelated(txs.take(15), accountMap, categoryMap, cur, lang),
            showViewAllAction = txs.isNotEmpty(),
            noDataFound = txs.isEmpty(),
            profileBadge = badge,
            responseLanguage = lang,
        )
        return AssistantTurnResult(msg, context.copy(lastIntentKey = "account_transactions", lastAccountId = accountId, lastRange = range, lastLanguage = lang))
    }

    private fun buildPersonLedgerAnswer(
        personName: String,
        memberId: Long?,
        range: AssistantDateRange?,
        snapshot: AssistantLedgerSnapshot,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val normTarget = SmartQueryParser.normalize(personName)
        val matchingLoans = snapshot.loans.filter {
            SmartQueryParser.normalize(it.personName).contains(normTarget) || normTarget.contains(SmartQueryParser.normalize(it.personName))
        }

        val splitsByTx = snapshot.splits.groupBy { it.transactionId }
        val matchingTxs = activeTxs.filter { tx ->
            val inRange = range == null || tx.timestamp in range.startMillis..range.endMillis
            if (!inRange) return@filter false
            val matchesMember = memberId != null && (tx.memberId == memberId || splitsByTx[tx.id].orEmpty().any { it.memberId == memberId })
            val matchesNote = SmartQueryParser.normalize(tx.note).contains(normTarget)
            val matchesLoan = matchingLoans.any { it.id == tx.linkedEntityId && (tx.type == TransactionType.LOAN_GIVEN || tx.type == TransactionType.LOAN_RECEIVED || tx.type == TransactionType.LOAN_REPAYMENT) }
            matchesMember || matchesNote || matchesLoan
        }.sortedByDescending { it.timestamp }

        if (matchingLoans.isEmpty() && matchingTxs.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = if (lang == AssistantLanguage.URDU_SCRIPT) "$personName کا حساب" else "$personName Ledger",
                    text = if (lang == AssistantLanguage.URDU_SCRIPT) {
                        "$personName کے نام پر کوئی ٹرانزیکشن یا قرض کا ریکارڈ محفوظ نہیں ہے۔"
                    } else {
                        "No transactions or loan records were found for $personName."
                    },
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastPersonName = personName, lastLanguage = lang),
            )
        }

        val lines = mutableListOf<AssistantSummaryLine>()
        val cur = snapshot.defaultCurrencyCode

        val lentLoans = matchingLoans.filter { it.direction == LoanDirection.LENT }
        val borrowedLoans = matchingLoans.filter { it.direction == LoanDirection.BORROWED }
        if (lentLoans.isNotEmpty()) {
            val totalLent = lentLoans.sumOf { it.principalMinor }
            val totalRepaid = lentLoans.sumOf { loan ->
                val repFromTable = snapshot.repayments.filter { it.loanId == loan.id }.sumOf { it.amountMinor }
                maxOf(loan.paidMinor, repFromTable)
            }
            val remaining = (totalLent - totalRepaid).coerceAtLeast(0L)
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "کل دی گئی رقم" else "Total Given / Lent", MoneyFormat.format(totalLent, cur), AssistantTone.EXPENSE))
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "واپس موصول" else "Repaid / Received Back", MoneyFormat.format(totalRepaid, cur), AssistantTone.INCOME))
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "باقی وصول ہونے ہیں" else "Remaining Receivable", MoneyFormat.format(remaining, cur), if (remaining > 0) AssistantTone.WARNING else AssistantTone.INCOME))
        }
        if (borrowedLoans.isNotEmpty()) {
            val totalBorrowed = borrowedLoans.sumOf { it.principalMinor }
            val totalPaid = borrowedLoans.sumOf { loan ->
                val repFromTable = snapshot.repayments.filter { it.loanId == loan.id }.sumOf { it.amountMinor }
                maxOf(loan.paidMinor, repFromTable)
            }
            val remaining = (totalBorrowed - totalPaid).coerceAtLeast(0L)
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "کل لیا گیا قرض" else "Total Borrowed", MoneyFormat.format(totalBorrowed, cur), AssistantTone.INCOME))
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "واپس ادا کیا" else "Paid Back", MoneyFormat.format(totalPaid, cur), AssistantTone.TRANSFER))
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "باقی ادا کرنے ہیں" else "Remaining Payable", MoneyFormat.format(remaining, cur), if (remaining > 0) AssistantTone.EXPENSE else AssistantTone.INCOME))
        }

        val nonLoanIncome = matchingTxs.filter { it.type == TransactionType.INCOME }.sumOf { tx ->
            if (memberId != null) splitsByTx[tx.id]?.firstOrNull { it.memberId == memberId }?.amountMinor ?: tx.amountMinor else tx.amountMinor
        }
        val nonLoanExpense = matchingTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { tx ->
            if (memberId != null) splitsByTx[tx.id]?.firstOrNull { it.memberId == memberId }?.amountMinor ?: tx.amountMinor else tx.amountMinor
        }
        if (nonLoanIncome > 0L) {
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "دیگر موصول رقم" else "Direct Income", MoneyFormat.format(nonLoanIncome, cur), AssistantTone.INCOME))
        }
        if (nonLoanExpense > 0L) {
            lines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "دیگر ادائیگی / خرچ" else "Direct Expense / Paid", MoneyFormat.format(nonLoanExpense, cur), AssistantTone.EXPENSE))
        }

        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (lang == AssistantLanguage.URDU_SCRIPT) "$personName کا حساب" else "$personName Account Summary",
                text = if (lang == AssistantLanguage.URDU_SCRIPT) "$personName سے متعلق محفوظ شدہ لین دین اور قرض کا اصل حساب:" else "Calculated from saved loans, repayments, and ledger entries for $personName:",
                summaryLines = lines,
                relatedTransactions = toRelated(matchingTxs.take(10), accountMap, categoryMap, cur, lang),
                showViewAllAction = matchingTxs.isNotEmpty(),
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastIntentKey = "person_ledger",
                lastPersonName = personName,
                lastMemberId = memberId,
                lastRange = range,
                lastLanguage = lang,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildCategoryAnswer(
        categoryId: Long,
        categoryName: String,
        range: AssistantDateRange?,
        detailed: Boolean,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val catTxs = activeTxs.filter {
            it.categoryId == categoryId &&
                (it.type == TransactionType.INCOME || it.type == TransactionType.EXPENSE) &&
                (range == null || it.timestamp in range.startMillis..range.endMillis)
        }.sortedByDescending { it.timestamp }
        val rangeLbl = range?.let { labelFor(it, lang) } ?: "All Time"

        if (catTxs.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = categoryName,
                    text = if (lang == AssistantLanguage.URDU_SCRIPT) "$categoryName میں کوئی ٹرانزیکشن نہیں ملی۔" else "$categoryName category ($rangeLbl) mein koi transaction nahi mili.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastCategoryId = categoryId, lastCategoryName = categoryName, lastRange = range, lastLanguage = lang),
            )
        }

        val currencies = catTxs.map { currencyOf(it, accountMap, defaultCurrency) }.distinct()
        val lines = currencies.map { cur ->
            val sum = catTxs.filter { currencyOf(it, accountMap, defaultCurrency) == cur }.sumOf { it.amountMinor }
            val count = catTxs.count { currencyOf(it, accountMap, defaultCurrency) == cur }
            val avg = if (count > 0) sum / count else 0L
            AssistantSummaryLine(
                label = if (currencies.size > 1) "$categoryName [$cur]" else (if (lang == AssistantLanguage.URDU_SCRIPT) "کل رقم" else "Total ($rangeLbl)"),
                valueText = MoneyFormat.format(sum, cur),
                tone = if (catTxs.first().type == TransactionType.INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE,
            ) to avg
        }
        val summaryLines = lines.map { it.first }.toMutableList()
        summaryLines.add(AssistantSummaryLine(if (lang == AssistantLanguage.URDU_SCRIPT) "ٹرانزیکشنز" else "Transactions", catTxs.size.toString(), AssistantTone.NEUTRAL))
        if (currencies.size == 1) {
            val cur = currencies.first()
            val maxTx = catTxs.maxByOrNull { it.amountMinor }
            summaryLines.add(AssistantSummaryLine("Average per Transaction", MoneyFormat.format(lines.first().second, cur), AssistantTone.NEUTRAL))
            if (maxTx != null) {
                summaryLines.add(AssistantSummaryLine("Highest Single Entry", "${MoneyFormat.format(maxTx.amountMinor, cur)} (${DateFormatUtil.formatDate(maxTx.timestamp, false)})", AssistantTone.EXPENSE))
            }
        }

        val detailText = if (lang == AssistantLanguage.URDU_SCRIPT) {
            "$categoryName کا اصل ریکارڈ:"
        } else {
            "$categoryName ($rangeLbl) mein total ${catTxs.size} transactions mojood hain. Neeche har transaction ki date, description, account aur amount di gayi hai."
        }

        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = "$categoryName • $rangeLbl",
                text = detailText,
                summaryLines = summaryLines,
                relatedTransactions = toRelated(catTxs.take(if (detailed) 25 else 8), accountMap, categoryMap, defaultCurrency, lang),
                followUpSuggestions = listOf("Is month mere total expenses kitne hain?", "Ab pichle month se compare karo"),
                showViewAllAction = true,
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastIntentKey = "category_summary",
                lastCategoryId = categoryId,
                lastCategoryName = categoryName,
                lastTopCategoryId = categoryId,
                lastTopCategoryName = categoryName,
                lastRange = range,
                lastLanguage = lang,
                lastDetailed = detailed,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildComparisonAnswer(
        cur: AssistantDateRange,
        prev: AssistantDateRange,
        focus: AssistantQueryFocus,
        detailed: Boolean,
        activeTxs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val targetType = if (focus == AssistantQueryFocus.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
        val curTxs = activeTxs.filter { it.type == targetType && it.timestamp in cur.startMillis..cur.endMillis }
        val prevTxs = activeTxs.filter { it.type == targetType && it.timestamp in prev.startMillis..prev.endMillis }

        val currencies = (curTxs + prevTxs).map { currencyOf(it, accountMap, defaultCurrency) }.distinct()
            .ifEmpty { listOf(defaultCurrency) }

        val lines = mutableListOf<AssistantSummaryLine>()
        val explanation = StringBuilder()
        val curLbl = labelFor(cur, lang)
        val prevLbl = labelFor(prev, lang)

        currencies.forEach { c ->
            val curVal = curTxs.filter { currencyOf(it, accountMap, defaultCurrency) == c }.sumOf { it.amountMinor }
            val prevVal = prevTxs.filter { currencyOf(it, accountMap, defaultCurrency) == c }.sumOf { it.amountMinor }
            val diff = curVal - prevVal
            val prefix = if (currencies.size > 1) "[$c] " else ""
            lines.add(AssistantSummaryLine("$prefix$curLbl", MoneyFormat.format(curVal, c), if (targetType == TransactionType.INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE))
            lines.add(AssistantSummaryLine("$prefix$prevLbl", MoneyFormat.format(prevVal, c), AssistantTone.NEUTRAL))
            val pctText = if (prevVal > 0L) {
                val pct = BigDecimal(diff).multiply(BigDecimal(100))
                    .divide(BigDecimal(prevVal), 1, RoundingMode.HALF_UP)
                " (${if (diff > 0) "+" else ""}${pct}%)"
            } else ""
            lines.add(
                AssistantSummaryLine(
                    "$prefix${if (lang == AssistantLanguage.URDU_SCRIPT) "فرق" else "Difference"}",
                    (if (diff > 0) "+" else "") + MoneyFormat.format(diff, c) + pctText,
                    if (diff <= 0 && targetType == TransactionType.EXPENSE) AssistantTone.INCOME else if (diff >= 0 && targetType == TransactionType.INCOME) AssistantTone.INCOME else AssistantTone.EXPENSE,
                )
            )
            if (currencies.size == 1 && lang != AssistantLanguage.URDU_SCRIPT) {
                val kind = if (targetType == TransactionType.INCOME) "income" else "expenses"
                explanation.append("$prevLbl ke muqable mein $curLbl $kind ")
                explanation.append(
                    when {
                        diff > 0L -> "${MoneyFormat.format(diff, c)}$pctText zyada hain."
                        diff < 0L -> "${MoneyFormat.format(-diff, c)}$pctText kam hain."
                        else -> "bilkul barabar hain."
                    }
                )
                if (detailed) {
                    explanation.append("\n\nCalculation breakdown:\n- $curLbl: ${MoneyFormat.format(curVal, c)} (${curTxs.size} entries)\n- $prevLbl: ${MoneyFormat.format(prevVal, c)} (${prevTxs.size} entries)")
                    val topCur = curTxs.groupBy { it.categoryId }.maxByOrNull { (_, l) -> l.sumOf { it.amountMinor } }
                    if (topCur != null) {
                        val name = topCur.key?.let { categoryMap[it]?.name } ?: "Other"
                        explanation.append("\n- $curLbl top category: $name (${MoneyFormat.format(topCur.value.sumOf { it.amountMinor }, c)})")
                    }
                    val topPrev = prevTxs.groupBy { it.categoryId }.maxByOrNull { (_, l) -> l.sumOf { it.amountMinor } }
                    if (topPrev != null) {
                        val name = topPrev.key?.let { categoryMap[it]?.name } ?: "Other"
                        explanation.append("\n- $prevLbl top category: $name (${MoneyFormat.format(topPrev.value.sumOf { it.amountMinor }, c)})")
                    }
                }
            }
        }

        val kindUr = if (targetType == TransactionType.INCOME) "آمدنی" else "خرچ"
        val finalText = if (lang == AssistantLanguage.URDU_SCRIPT) "$kindUr کا اصل موازنہ:" else explanation.toString().ifBlank { "Direct comparison of saved records:" }

        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (lang == AssistantLanguage.URDU_SCRIPT) "$prevLbl بمقابلہ $curLbl" else "$curLbl vs $prevLbl",
                text = finalText,
                summaryLines = lines,
                followUpSuggestions = listOf("Aur detail se samjhao", "Sab se zyada kis cheez par hua?", "Dono ka difference batao"),
                noDataFound = curTxs.isEmpty() && prevTxs.isEmpty(),
                showViewAllAction = curTxs.isNotEmpty() || prevTxs.isNotEmpty(),
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(
                lastIntentKey = "comparison",
                lastFocus = focus,
                lastRange = cur,
                lastPreviousRange = prev,
                lastLanguage = lang,
                lastDetailed = detailed,
                turnCount = context.turnCount + 1,
            ),
        )
    }

    private fun buildLoansSummary(
        receivablesOnly: Boolean?,
        snapshot: AssistantLedgerSnapshot,
        accountMap: Map<Long, AccountEntity>,
        lang: AssistantLanguage,
        badge: String,
        context: AssistantConversationContext,
    ): AssistantTurnResult {
        val relevant = snapshot.loans.filter { loan ->
            when (receivablesOnly) {
                true -> loan.direction == LoanDirection.LENT
                false -> loan.direction == LoanDirection.BORROWED
                null -> true
            }
        }
        if (relevant.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = if (lang == AssistantLanguage.URDU_SCRIPT) "قرض / لین دین" else "Receivables & Payables",
                    text = if (lang == AssistantLanguage.URDU_SCRIPT) "کوئی قرض کا ریکارڈ محفوظ نہیں ہے۔" else "Abhi koi active loan ya udhar record saved nahi hai.",
                    noDataFound = true,
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "loans", lastLanguage = lang),
            )
        }

        val lines = mutableListOf<AssistantSummaryLine>()
        relevant.forEach { loan ->
            val cur = accountMap[loan.accountId]?.currency ?: snapshot.defaultCurrencyCode
            val repaid = maxOf(
                loan.paidMinor,
                snapshot.repayments.filter { it.loanId == loan.id }.sumOf { it.amountMinor }
            )
            val remaining = (loan.principalMinor - repaid).coerceAtLeast(0L)
            if (remaining > 0L) {
                val role = if (loan.direction == LoanDirection.LENT) {
                    if (lang == AssistantLanguage.URDU_SCRIPT) "وصول ہونے ہیں" else "owes you"
                } else {
                    if (lang == AssistantLanguage.URDU_SCRIPT) "ادا کرنے ہیں" else "you owe"
                }
                lines.add(
                    AssistantSummaryLine(
                        "${loan.personName} ($role)",
                        MoneyFormat.format(remaining, cur),
                        if (loan.direction == LoanDirection.LENT) AssistantTone.INCOME else AssistantTone.EXPENSE,
                    )
                )
            }
        }

        if (lines.isEmpty()) {
            return AssistantTurnResult(
                message = AssistantMessage(
                    id = nextId.incrementAndGet(),
                    isUser = false,
                    title = if (lang == AssistantLanguage.URDU_SCRIPT) "قرض مکمل ادا ہو چکا" else "All Settled",
                    text = if (lang == AssistantLanguage.URDU_SCRIPT) "تمام قرضے مکمل طور پر واپس/ادا ہو چکے ہیں۔" else "Tamam recorded loans clear ho chuke hain.",
                    profileBadge = badge,
                    responseLanguage = lang,
                ),
                updatedContext = context.copy(lastIntentKey = "loans", lastLanguage = lang),
            )
        }

        return AssistantTurnResult(
            message = AssistantMessage(
                id = nextId.incrementAndGet(),
                isUser = false,
                title = if (lang == AssistantLanguage.URDU_SCRIPT) "باقی وصولی اور ادائیگی" else "Outstanding Receivables & Payables",
                text = if (lang == AssistantLanguage.URDU_SCRIPT) "قرض اور جزوی ادائیگیوں کا اصل باقی حساب:" else "Partial repayments nikalne ke baad baqi hisab:",
                summaryLines = lines,
                profileBadge = badge,
                responseLanguage = lang,
            ),
            updatedContext = context.copy(lastIntentKey = "loans", lastLanguage = lang, turnCount = context.turnCount + 1),
        )
    }

    private fun labelFor(range: AssistantDateRange, lang: AssistantLanguage): String = when (lang) {
        AssistantLanguage.URDU_SCRIPT -> range.labelUr
        AssistantLanguage.ENGLISH -> range.labelEn
        AssistantLanguage.ROMAN_URDU -> range.labelRoman
    }

    private fun currencyOf(
        tx: TransactionEntity,
        accountMap: Map<Long, AccountEntity>,
        defaultCurrency: String,
    ): String = accountMap[tx.accountId]?.currency ?: defaultCurrency

    private fun toRelated(
        txs: List<TransactionEntity>,
        accountMap: Map<Long, AccountEntity>,
        categoryMap: Map<Long, CategoryEntity>,
        defaultCurrency: String,
        lang: AssistantLanguage,
    ): List<AssistantRelatedTx> = txs.map { tx ->
        val cur = currencyOf(tx, accountMap, defaultCurrency)
        val cat = tx.categoryId?.let { categoryMap[it] }
        val catLabel = cat?.let { if (lang == AssistantLanguage.URDU_SCRIPT && it.nameUrdu.isNotBlank()) it.nameUrdu else it.name } ?: ""
        val accLabel = accountMap[tx.accountId]?.name ?: ""
        AssistantRelatedTx(
            transaction = tx,
            dateLabel = DateFormatUtil.formatDate(tx.timestamp, lang == AssistantLanguage.URDU_SCRIPT),
            description = tx.note.ifBlank { catLabel.ifBlank { tx.type.name } },
            accountName = accLabel,
            categoryName = catLabel,
            amountFormatted = MoneyFormat.format(tx.amountMinor, cur),
            isIncome = tx.type == TransactionType.INCOME || tx.type == TransactionType.LOAN_RECEIVED || tx.type == TransactionType.COMMITTEE_PAYOUT,
            isTransfer = tx.type == TransactionType.TRANSFER,
        )
    }
}
