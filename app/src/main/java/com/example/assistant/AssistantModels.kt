package com.example.assistant

import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessCategoryEntity
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.CustomerEntity
import com.example.business.db.CustomerPaymentEntity
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SupplierEntity
import com.example.business.db.SupplierPaymentEntity
import com.example.business.repo.CustomerSummary
import com.example.business.repo.SupplierSummary
import com.example.data.db.AccountEntity
import com.example.data.db.AccountType
import com.example.data.db.BillEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.LoanEntity
import com.example.data.db.LoanRepaymentEntity
import com.example.data.db.SavingsGoalEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSplitEntity

enum class AssistantTone {
    INCOME, EXPENSE, TRANSFER, BALANCE, WARNING, NEUTRAL
}

enum class AssistantLanguage {
    ENGLISH,
    ROMAN_URDU,
    URDU_SCRIPT,
}

enum class AssistantProfileType {
    PERSONAL,
    BUSINESS,
}

data class AssistantSummaryLine(
    val label: String,
    val valueText: String,
    val tone: AssistantTone = AssistantTone.NEUTRAL,
)

data class AssistantRelatedTx(
    val transaction: TransactionEntity?,
    val dateLabel: String,
    val description: String,
    val accountName: String,
    val categoryName: String,
    val amountFormatted: String,
    val isIncome: Boolean,
    val isTransfer: Boolean,
    val referenceTag: String = "",
)

data class AssistantChartBar(
    val label: String,
    val valueText: String,
    val fraction: Float, // 0f..1f
    val tone: AssistantTone = AssistantTone.EXPENSE,
)

enum class AssistantActionStatus {
    PENDING, CONFIRMED, CANCELLED
}

sealed interface AssistantPendingAction {
    data class AddTransaction(
        val typeName: String, // "EXPENSE" or "INCOME"
        val amountMinor: Long,
        val accountId: Long,
        val accountName: String,
        val categoryId: Long?,
        val categoryName: String,
        val note: String,
        val currencyCode: String,
    ) : AssistantPendingAction

    data class SetBudget(
        val isOverall: Boolean,
        val targetId: Long?,
        val targetName: String,
        val limitMinor: Long,
        val monthKey: String,
        val currencyCode: String,
    ) : AssistantPendingAction

    data class AddBillReminder(
        val title: String,
        val billType: String,
        val amountMinor: Long,
        val dueDateMillis: Long,
        val currencyCode: String,
    ) : AssistantPendingAction
}

data class AssistantMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val title: String = "",
    val summaryLines: List<AssistantSummaryLine> = emptyList(),
    val chartBars: List<AssistantChartBar> = emptyList(),
    val relatedTransactions: List<AssistantRelatedTx> = emptyList(),
    val clarificationOptions: List<String> = emptyList(),
    val followUpSuggestions: List<String> = emptyList(),
    val noDataFound: Boolean = false,
    val showViewAllAction: Boolean = false,
    val note: String = "",
    val profileBadge: String = "",
    val responseLanguage: AssistantLanguage = AssistantLanguage.ROMAN_URDU,
    val isBookmarked: Boolean = false,
    val isCloudAi: Boolean = false,
    val offerCloudAiPrompt: String? = null,
    val pendingAction: AssistantPendingAction? = null,
    val actionStatus: AssistantActionStatus = AssistantActionStatus.PENDING,
)

data class AssistantBusinessSnapshot(
    val businessId: Long,
    val businessName: String,
    val currencyCode: String,
    val accounts: List<BusinessAccountEntity>,
    val accountBalances: Map<Long, Long>,
    val customers: List<CustomerEntity>,
    val customerSummaries: List<CustomerSummary>,
    val suppliers: List<SupplierEntity>,
    val supplierSummaries: List<SupplierSummary>,
    val categories: List<BusinessCategoryEntity>,
    val sales: List<SaleEntity>,
    val purchases: List<PurchaseEntity>,
    val customerPayments: List<CustomerPaymentEntity>,
    val supplierPayments: List<SupplierPaymentEntity>,
    val ledgerEntries: List<BusinessLedgerEntryEntity>,
    val nowMillis: Long = System.currentTimeMillis(),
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
    val budgets: List<BudgetEntity> = emptyList(),
    val currentMonthKey: String = "",
    val goals: List<SavingsGoalEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val profileName: String = "Personal Finance",
    val businessSnapshot: AssistantBusinessSnapshot? = null,
)

data class AssistantDateRange(
    val startMillis: Long,
    val endMillis: Long, // inclusive upper bound
    val labelEn: String,
    val labelUr: String,
    val labelRoman: String = labelEn,
    val isFuture: Boolean = false,
)

enum class AssistantQueryFocus {
    ALL, INCOME, EXPENSE, BALANCE
}

/**
 * In-memory conversation context enabling natural follow-up questions
 * ("Aur expenses?", "Dono ka difference batao", "Sab se zyada kis cheez par hua?",
 * "Uski detail batao", "Ab pichle month se compare karo", "Aur detail se samjhao").
 */
data class AssistantConversationContext(
    val lastProfile: AssistantProfileType = AssistantProfileType.PERSONAL,
    val lastBusinessId: Long? = null,
    val lastIntentKey: String? = null,
    val lastFocus: AssistantQueryFocus = AssistantQueryFocus.ALL,
    val lastRange: AssistantDateRange? = null,
    val lastPreviousRange: AssistantDateRange? = null,
    val lastCategoryId: Long? = null,
    val lastCategoryName: String? = null,
    val lastAccountId: Long? = null,
    val lastAccountTypes: Set<AccountType> = emptySet(),
    val lastPersonName: String? = null,
    val lastMemberId: Long? = null,
    val lastLanguage: AssistantLanguage = AssistantLanguage.ROMAN_URDU,
    val lastTopCategoryId: Long? = null,
    val lastTopCategoryName: String? = null,
    val lastCustomerName: String? = null,
    val lastSupplierName: String? = null,
    val lastDetailed: Boolean = false,
    val lastWithReceiptsOnly: Boolean = false,
    val lastKeywords: List<String> = emptyList(),
    val lastKeywordLabel: String? = null,
    val turnCount: Int = 0,
)

data class AssistantTurnResult(
    val message: AssistantMessage,
    val updatedContext: AssistantConversationContext,
)

sealed interface ParsedAssistantQuery {
    data class PeriodSummary(
        val range: AssistantDateRange,
        val focus: AssistantQueryFocus,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    data class AllTimeSummary(
        val focus: AssistantQueryFocus,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    data class ExpenseBreakdown(
        val range: AssistantDateRange?,
        val detailed: Boolean = true,
    ) : ParsedAssistantQuery

    data class TopExpenseCategory(
        val range: AssistantDateRange?,
        val focus: AssistantQueryFocus = AssistantQueryFocus.EXPENSE,
    ) : ParsedAssistantQuery

    data class AccountBalance(
        val accountId: Long?, // null => all accounts or filtered by accountTypes
        val accountTypes: Set<AccountType> = emptySet(),
    ) : ParsedAssistantQuery

    data class AccountTransactions(
        val accountId: Long,
        val range: AssistantDateRange?,
    ) : ParsedAssistantQuery

    data class PersonLedger(
        val personName: String,
        val memberId: Long?,
        val focus: AssistantQueryFocus,
        val range: AssistantDateRange?,
    ) : ParsedAssistantQuery

    data class FamilyMembersOverview(
        val range: AssistantDateRange?,
    ) : ParsedAssistantQuery

    data class CategorySummary(
        val categoryId: Long,
        val categoryName: String,
        val range: AssistantDateRange?,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    /**
     * Sub-type / reason keyword search across transaction notes, references, and
     * Business descriptions (e.g. "chai", "biryani", "bike petrol", "wifi").
     */
    data class KeywordSummary(
        val keywords: List<String>,
        val displayLabel: String,
        val range: AssistantDateRange?,
        val focus: AssistantQueryFocus = AssistantQueryFocus.ALL,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    data class FinancialInsights(
        val range: AssistantDateRange? = null,
    ) : ParsedAssistantQuery

    data class GoalsAndBillsSummary(
        val focusBillsOnly: Boolean = false,
        val focusGoalsOnly: Boolean = false,
        val targetAmountMinor: Long? = null,
    ) : ParsedAssistantQuery

    /**
     * Multi-account + multi-period + multi-category + optional keyword deep query
     * (e.g. "pichle 3 mahine mein sirf Cash account se Food aur Fuel ka total").
     */
    data class DeepFilterSummary(
        val range: AssistantDateRange,
        val accountIds: Set<Long>,
        val accountLabels: List<String>,
        val categoryIds: Set<Long>,
        val categoryLabels: List<String>,
        val keywords: List<String> = emptyList(),
        val focus: AssistantQueryFocus = AssistantQueryFocus.EXPENSE,
    ) : ParsedAssistantQuery

    data class ActionAddTransaction(
        val isIncome: Boolean,
        val amountMinor: Long,
        val accountId: Long?,
        val categoryId: Long?,
        val note: String,
    ) : ParsedAssistantQuery

    data class ActionSetBudget(
        val categoryId: Long?,
        val limitMinor: Long,
    ) : ParsedAssistantQuery

    data class ActionAddBillReminder(
        val title: String,
        val billType: String,
        val amountMinor: Long,
        val dueDateMillis: Long,
    ) : ParsedAssistantQuery

    data class OpenEndedAdvisor(
        val rawQuery: String,
    ) : ParsedAssistantQuery

    data class BudgetSummary(
        val categoryId: Long? = null,
        val detailed: Boolean = true,
    ) : ParsedAssistantQuery

    data class PeriodComparison(
        val currentRange: AssistantDateRange,
        val previousRange: AssistantDateRange,
        val focus: AssistantQueryFocus,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    data class FollowUpDifference(
        val range: AssistantDateRange?,
    ) : ParsedAssistantQuery

    data class FollowUpDetailExpand(
        val rawQuery: String,
    ) : ParsedAssistantQuery

    data class ReceivablesPayables(
        val receivablesOnly: Boolean?,
    ) : ParsedAssistantQuery

    data class BusinessSalesSummary(
        val range: AssistantDateRange?,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    data class BusinessPurchasesSummary(
        val range: AssistantDateRange?,
        val withReceiptsOnly: Boolean = false,
        val detailed: Boolean = false,
    ) : ParsedAssistantQuery

    data class BusinessCustomerDues(
        val customerName: String? = null,
        val detailed: Boolean = true,
    ) : ParsedAssistantQuery

    data class BusinessSupplierPayables(
        val supplierName: String? = null,
        val detailed: Boolean = true,
    ) : ParsedAssistantQuery

    data class BusinessReport(
        val range: AssistantDateRange?,
        val focus: AssistantQueryFocus = AssistantQueryFocus.ALL,
        val detailed: Boolean = true,
    ) : ParsedAssistantQuery

    data class BusinessCategoryBreakdown(
        val range: AssistantDateRange?,
        val focus: AssistantQueryFocus = AssistantQueryFocus.EXPENSE,
        val categoryId: Long? = null,
        val categoryName: String? = null,
        val detailed: Boolean = true,
    ) : ParsedAssistantQuery

    data class ClarificationNeeded(
        val promptEn: String,
        val promptUr: String,
        val promptRoman: String,
        val optionsEn: List<String>,
        val optionsUr: List<String>,
        val optionsRoman: List<String>,
    ) : ParsedAssistantQuery

    data class Unknown(val rawQuery: String) : ParsedAssistantQuery
}

object AssistantSuggestedQuestions {
    val romanUrdu = listOf(
        "Aj meri kitni income hui?",
        "Is month mere total expenses kitne hain?",
        "Is month mera trend aur forecast kya hai?",
        "Sab se zyada expense kis category mein hua?",
        "Mere goals aur upcoming bills ka status batao",
        "Pichle month aur is month ki income compare karo",
        "Meri monthly budget ki remaining amount kitni hai?",
        "Mere cash aur bank account mein kitne paise hain?",
        "Mujhe kis se kitne paise lene hain?",
    )

    val businessRomanUrdu = listOf(
        "Is month total sales aur purchases kitni hain?",
        "Mere customers ke total kitne paise lene hain?",
        "Suppliers ko kitni payment deni baqi hai?",
        "Mere cash aur bank account mein kitne paise hain?",
        "Is month business expenses ki detail batao",
        "Pichle month aur is month ki sales compare karo",
        "Purchases aur attached receipts ka status batao",
    )

    val businessEnglish = listOf(
        "Total sales and purchases this month?",
        "How much do customers owe me?",
        "How much is payable to suppliers?",
        "Business cash and bank balances?",
        "Business expense breakdown this month",
        "Compare this month vs last month sales",
        "Purchases with attached receipts?",
    )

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
        "Total expenses this month?",
        "My spending trend and forecast?",
        "Upcoming bills and savings goals?",
        "What is my remaining balance?",
        "What is my remaining monthly budget?",
        "Compare this month vs last month spending",
        "Who owes me money?",
    )
}
