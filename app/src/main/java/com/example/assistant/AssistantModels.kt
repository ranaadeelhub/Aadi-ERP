package com.example.assistant

import com.example.data.db.AccountEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.LoanEntity
import com.example.data.db.LoanRepaymentEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSplitEntity

enum class AssistantTone {
    INCOME, EXPENSE, TRANSFER, BALANCE, WARNING, NEUTRAL
}

data class AssistantSummaryLine(
    val label: String,
    val valueText: String,
    val tone: AssistantTone = AssistantTone.NEUTRAL,
)

data class AssistantRelatedTx(
    val transaction: TransactionEntity,
    val dateLabel: String,
    val description: String,
    val accountName: String,
    val categoryName: String,
    val amountFormatted: String,
    val isIncome: Boolean,
    val isTransfer: Boolean,
)

data class AssistantMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val title: String = "",
    val summaryLines: List<AssistantSummaryLine> = emptyList(),
    val relatedTransactions: List<AssistantRelatedTx> = emptyList(),
    val clarificationOptions: List<String> = emptyList(),
    val noDataFound: Boolean = false,
    val showViewAllAction: Boolean = false,
    val note: String = "",
)

data class AssistantLedgerSnapshot(
    val accounts: List<AccountEntity>,
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val members: List<FamilyMemberEntity>,
    val splits: List<TransactionSplitEntity>,
    val loans: List<LoanEntity>,
    val repayments: List<LoanRepaymentEntity>,
    val defaultCurrencyCode: String,
    val nowMillis: Long = System.currentTimeMillis(),
)

data class AssistantDateRange(
    val startMillis: Long,
    val endMillis: Long, // inclusive upper bound
    val labelEn: String,
    val labelUr: String,
    val isFuture: Boolean = false,
)

enum class AssistantQueryFocus {
    ALL, INCOME, EXPENSE, BALANCE
}

sealed interface ParsedAssistantQuery {
    data class PeriodSummary(
        val range: AssistantDateRange,
        val focus: AssistantQueryFocus,
    ) : ParsedAssistantQuery

    data class AllTimeSummary(
        val focus: AssistantQueryFocus,
    ) : ParsedAssistantQuery

    data class AccountBalance(
        val accountId: Long?, // null => all accounts breakdown
    ) : ParsedAssistantQuery

    data class PersonLedger(
        val personName: String,
        val memberId: Long?,
        val focus: AssistantQueryFocus,
        val range: AssistantDateRange?,
    ) : ParsedAssistantQuery

    data class CategorySummary(
        val categoryId: Long,
        val categoryName: String,
        val range: AssistantDateRange?,
    ) : ParsedAssistantQuery

    data class PeriodComparison(
        val currentRange: AssistantDateRange,
        val previousRange: AssistantDateRange,
        val focus: AssistantQueryFocus,
    ) : ParsedAssistantQuery

    data class ReceivablesPayables(
        val receivablesOnly: Boolean?,
    ) : ParsedAssistantQuery

    data class ClarificationNeeded(
        val promptEn: String,
        val promptUr: String,
        val optionsEn: List<String>,
        val optionsUr: List<String>,
    ) : ParsedAssistantQuery

    data class Unknown(val rawQuery: String) : ParsedAssistantQuery
}

object AssistantSuggestedQuestions {
    val urdu = listOf(
        "آج کتنی جمع رقم ہوئی؟",
        "آج کتنا خرچ ہوا؟",
        "اس مہینے کل کتنی آمدنی ہوئی؟",
        "اس مہینے کل کتنا خرچ ہوا؟",
        "میری کل جمع کتنی ہے؟",
        "میری کل مائنس کتنی ہے؟",
        "میرے پاس کتنا بیلنس بچا ہے؟",
        "گزشتہ ہفتے کتنے پیسے خرچ ہوئے؟",
        "کس اکاؤنٹ میں کتنی رقم ہے؟",
        "گزشتہ مہینے کے مقابلے میں اس مہینے کتنا خرچ ہوا؟",
        "مجھے کس سے کتنے پیسے واپس ملنے ہیں؟",
    )

    val english = listOf(
        "How much income today?",
        "How much spent today?",
        "Total income this month?",
        "Total expenses this month?",
        "What is my remaining balance?",
        "How much spent last week?",
        "Balance in each account?",
        "Compare this month vs last month spending",
        "Who owes me money?",
    )
}
