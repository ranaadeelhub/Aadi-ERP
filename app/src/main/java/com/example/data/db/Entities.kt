package com.example.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class AccountType(val labelEn: String, val labelUr: String) {
    CASH("Cash", "نقد (کیش)"),
    BANK("Bank", "بینک"),
    JAZZCASH("JazzCash", "جاز کیش"),
    EASYPAISA("Easypaisa", "ایزی پیسہ"),
    OTHER("Other", "دیگر")
}

enum class AccountScope(val labelEn: String, val labelUr: String) {
    PERSONAL("Personal", "ذاتی / گھریلو"),
    BUSINESS("Business", "کاروباری")
}

enum class CategoryType {
    INCOME, EXPENSE
}

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER,
    BALANCE_ADJUSTMENT,
    LOAN_GIVEN,
    LOAN_RECEIVED,
    LOAN_REPAYMENT,
    SAVINGS_CONTRIBUTION,
    COMMITTEE_CONTRIBUTION,
    COMMITTEE_PAYOUT
}

enum class BudgetScope {
    OVERALL, CATEGORY, MEMBER
}

enum class LoanDirection {
    LENT, BORROWED
}

enum class RecurrenceFrequency(val labelEn: String, val labelUr: String) {
    DAILY("Daily", "روزانہ"),
    WEEKLY("Weekly", "ہفتہ وار"),
    MONTHLY("Monthly", "ماہانہ"),
    YEARLY("Yearly", "سالانہ")
}

enum class AssetLiabilityKind {
    ASSET, LIABILITY
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType = AccountType.CASH,
    val scope: AccountScope = AccountScope.PERSONAL,
    val currency: String = "PKR",
    val openingBalanceMinor: Long = 0L,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val bankName: String = "",
)

@Entity(tableName = "family_members")
data class FamilyMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val relationship: String,
    val photoUri: String? = null,
    val monthlyBudgetMinor: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val deletionReason: String? = null,
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val nameUrdu: String,
    val type: CategoryType,
    val iconKey: String = "category",
    val isCustom: Boolean = false,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = FamilyMemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.SET_NULL
        ),
    ],
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("memberId"),
        Index("timestamp"),
        Index(value = ["dedupeKey"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val amountMinor: Long,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val memberId: Long? = null,
    val note: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val transferFeeMinor: Long = 0L,
    val linkedEntityId: Long? = null,
    val dedupeKey: String? = null,
    val reference: String = "",
    val paymentMethod: String = "",
    val transferReference: String = "",
)

@Entity(
    tableName = "transaction_splits",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FamilyMemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId"), Index("memberId")]
)
data class TransactionSplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val memberId: Long,
    val amountMinor: Long,
)

@Entity(
    tableName = "transaction_audit",
    indices = [Index("transactionId"), Index("timestamp")]
)
data class TransactionAuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val action: String, // CREATE, UPDATE, SOFT_DELETE, RESTORE, PURGE
    val summary: String,
    val previousAmountMinor: Long? = null,
    val newAmountMinor: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["monthKey", "scope", "targetId"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val monthKey: String, // YYYY-MM
    val scope: BudgetScope,
    val targetId: Long? = null, // null for OVERALL, categoryId or memberId otherwise
    val limitMinor: Long,
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val currentMinor: Long = 0L,
    val targetDateMillis: Long? = null,
    val isEmergencyFund: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personName: String,
    val direction: LoanDirection,
    val principalMinor: Long,
    val paidMinor: Long = 0L,
    val accountId: Long,
    val dueDateMillis: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "loan_repayments",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("loanId")]
)
data class LoanRepaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val loanId: Long,
    val amountMinor: Long,
    val accountId: Long,
    val transactionId: Long,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
)

@Entity(tableName = "bills")
data class BillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val billType: String, // ELECTRICITY, GAS, WATER, INTERNET, MOBILE, RENT, SCHOOL, OTHER
    val amountMinor: Long,
    val dueDateMillis: Long,
    val isPaid: Boolean = false,
    val paidAtMillis: Long? = null,
    val accountId: Long? = null,
    val reminderEnabled: Boolean = true,
)

@Entity(tableName = "installments")
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val totalPurchaseMinor: Long,
    val downPaymentMinor: Long,
    val monthlyInstallmentMinor: Long,
    val totalInstallments: Int,
    val paidInstallments: Int = 0,
    val nextPaymentDateMillis: Long,
    val accountId: Long,
)

@Entity(tableName = "committees")
data class CommitteeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val totalAmountMinor: Long,
    val monthlyContributionMinor: Long,
    val totalMembers: Int,
    val receivingTurn: Int,
    val paidMonths: Int = 0,
    val hasReceivedPayout: Boolean = false,
    val startDateMillis: Long = System.currentTimeMillis(),
    val membersSummary: String = "",
)

@Entity(
    tableName = "committee_payments",
    foreignKeys = [
        ForeignKey(
            entity = CommitteeEntity::class,
            parentColumns = ["id"],
            childColumns = ["committeeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("committeeId")]
)
data class CommitteePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val committeeId: Long,
    val monthNumber: Int,
    val amountMinor: Long,
    val accountId: Long,
    val transactionId: Long,
    val timestamp: Long = System.currentTimeMillis(),
)

@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: TransactionType,
    val amountMinor: Long,
    val accountId: Long,
    val categoryId: Long,
    val memberId: Long? = null,
    val frequency: RecurrenceFrequency,
    val nextRunMillis: Long,
    val lastRunMillis: Long? = null,
    val isActive: Boolean = true,
)

@Entity(
    tableName = "attachments",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("transactionId")]
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val uri: String,
    val caption: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "assets_liabilities")
data class AssetLiabilityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: AssetLiabilityKind,
    val categoryLabel: String,
    val valueMinor: Long,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
)
