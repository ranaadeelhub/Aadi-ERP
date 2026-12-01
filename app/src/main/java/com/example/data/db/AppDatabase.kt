package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class FinanceConverters {
    @TypeConverter fun fromAccountType(v: AccountType): String = v.name
    @TypeConverter fun toAccountType(v: String): AccountType = runCatching { AccountType.valueOf(v) }.getOrDefault(AccountType.OTHER)

    @TypeConverter fun fromAccountScope(v: AccountScope): String = v.name
    @TypeConverter fun toAccountScope(v: String): AccountScope = runCatching { AccountScope.valueOf(v) }.getOrDefault(AccountScope.PERSONAL)

    @TypeConverter fun fromCategoryType(v: CategoryType): String = v.name
    @TypeConverter fun toCategoryType(v: String): CategoryType = runCatching { CategoryType.valueOf(v) }.getOrDefault(CategoryType.EXPENSE)

    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = runCatching { TransactionType.valueOf(v) }.getOrDefault(TransactionType.EXPENSE)

    @TypeConverter fun fromBudgetScope(v: BudgetScope): String = v.name
    @TypeConverter fun toBudgetScope(v: String): BudgetScope = runCatching { BudgetScope.valueOf(v) }.getOrDefault(BudgetScope.OVERALL)

    @TypeConverter fun fromLoanDirection(v: LoanDirection): String = v.name
    @TypeConverter fun toLoanDirection(v: String): LoanDirection = runCatching { LoanDirection.valueOf(v) }.getOrDefault(LoanDirection.LENT)

    @TypeConverter fun fromRecurrence(v: RecurrenceFrequency): String = v.name
    @TypeConverter fun toRecurrence(v: String): RecurrenceFrequency = runCatching { RecurrenceFrequency.valueOf(v) }.getOrDefault(RecurrenceFrequency.MONTHLY)

    @TypeConverter fun fromAssetKind(v: AssetLiabilityKind): String = v.name
    @TypeConverter fun toAssetKind(v: String): AssetLiabilityKind = runCatching { AssetLiabilityKind.valueOf(v) }.getOrDefault(AssetLiabilityKind.ASSET)
}

@Database(
    entities = [
        AccountEntity::class,
        FamilyMemberEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        TransactionSplitEntity::class,
        TransactionAuditEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        LoanEntity::class,
        LoanRepaymentEntity::class,
        BillEntity::class,
        InstallmentEntity::class,
        CommitteeEntity::class,
        CommitteePaymentEntity::class,
        RecurringRuleEntity::class,
        AttachmentEntity::class,
        AssetLiabilityEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(FinanceConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun familyMemberDao(): FamilyMemberDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetGoalDao(): BudgetGoalDao
    abstract fun phase2Dao(): Phase2Dao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN bankName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE family_members ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE family_members ADD COLUMN deletedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE family_members ADD COLUMN deletionReason TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN reference TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE transactions ADD COLUMN transferReference TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "family_finance_ledger.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object DefaultSeedData {
    val incomeCategories = listOf(
        CategoryEntity(id = 1, name = "Salary", nameUrdu = "تنخواہ", type = CategoryType.INCOME, iconKey = "work"),
        CategoryEntity(id = 2, name = "Business", nameUrdu = "کاروبار", type = CategoryType.INCOME, iconKey = "store"),
        CategoryEntity(id = 3, name = "Freelancing", nameUrdu = "فری لانسنگ", type = CategoryType.INCOME, iconKey = "laptop"),
        CategoryEntity(id = 4, name = "Commission", nameUrdu = "کمیشن", type = CategoryType.INCOME, iconKey = "percent"),
        CategoryEntity(id = 5, name = "Rental Income", nameUrdu = "کرایہ آمدنی", type = CategoryType.INCOME, iconKey = "home"),
        CategoryEntity(id = 6, name = "Gifts", nameUrdu = "تحائف / عیدی", type = CategoryType.INCOME, iconKey = "gift"),
        CategoryEntity(id = 7, name = "Other Income", nameUrdu = "دیگر آمدنی", type = CategoryType.INCOME, iconKey = "cash"),
    )

    val expenseCategories = listOf(
        CategoryEntity(id = 101, name = "Grocery", nameUrdu = "راشن / کریانہ", type = CategoryType.EXPENSE, iconKey = "cart"),
        CategoryEntity(id = 102, name = "Electricity", nameUrdu = "بجلی کا بل", type = CategoryType.EXPENSE, iconKey = "bolt"),
        CategoryEntity(id = 103, name = "Gas", nameUrdu = "گیس کا بل", type = CategoryType.EXPENSE, iconKey = "fire"),
        CategoryEntity(id = 104, name = "Water", nameUrdu = "پانی کا بل", type = CategoryType.EXPENSE, iconKey = "water"),
        CategoryEntity(id = 105, name = "Rent", nameUrdu = "گھر کا کرایہ", type = CategoryType.EXPENSE, iconKey = "home"),
        CategoryEntity(id = 106, name = "Fuel", nameUrdu = "پیٹرول / ایندھن", type = CategoryType.EXPENSE, iconKey = "gas"),
        CategoryEntity(id = 107, name = "Transportation", nameUrdu = "سفر / ٹرانسپورٹ", type = CategoryType.EXPENSE, iconKey = "bus"),
        CategoryEntity(id = 108, name = "Education", nameUrdu = "تعلیم / فیس", type = CategoryType.EXPENSE, iconKey = "school"),
        CategoryEntity(id = 109, name = "Medical", nameUrdu = "علاج / دوائی", type = CategoryType.EXPENSE, iconKey = "medical"),
        CategoryEntity(id = 110, name = "Shopping", nameUrdu = "خریداری", type = CategoryType.EXPENSE, iconKey = "bag"),
        CategoryEntity(id = 111, name = "Mobile Balance", nameUrdu = "موبائل بیلنس", type = CategoryType.EXPENSE, iconKey = "phone"),
        CategoryEntity(id = 112, name = "Food", nameUrdu = "کھانا پینا", type = CategoryType.EXPENSE, iconKey = "food"),
        CategoryEntity(id = 113, name = "Household", nameUrdu = "گھریلو سامان", type = CategoryType.EXPENSE, iconKey = "chair"),
        CategoryEntity(id = 114, name = "Entertainment", nameUrdu = "تفریح", type = CategoryType.EXPENSE, iconKey = "movie"),
        CategoryEntity(id = 115, name = "Other", nameUrdu = "دیگر اخراجات", type = CategoryType.EXPENSE, iconKey = "other"),
    )

    val allDefaultCategories = incomeCategories + expenseCategories
}
