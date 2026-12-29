package com.example.business.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class BusinessConverters {
    @TypeConverter fun fromAccountType(v: BusinessAccountType): String = v.name
    @TypeConverter fun toAccountType(v: String): BusinessAccountType =
        runCatching { BusinessAccountType.valueOf(v) }.getOrDefault(BusinessAccountType.OTHER)

    @TypeConverter fun fromCategoryType(v: BusinessCategoryType): String = v.name
    @TypeConverter fun toCategoryType(v: String): BusinessCategoryType =
        runCatching { BusinessCategoryType.valueOf(v) }.getOrDefault(BusinessCategoryType.EXPENSE)

    @TypeConverter fun fromInvoiceStatus(v: InvoiceStatus): String = v.name
    @TypeConverter fun toInvoiceStatus(v: String): InvoiceStatus =
        runCatching { InvoiceStatus.valueOf(v) }.getOrDefault(InvoiceStatus.UNPAID)

    @TypeConverter fun fromPartyType(v: BusinessPartyType?): String? = v?.name
    @TypeConverter fun toPartyType(v: String?): BusinessPartyType? =
        v?.let { runCatching { BusinessPartyType.valueOf(it) }.getOrNull() }

    @TypeConverter fun fromLedgerType(v: BusinessLedgerType): String = v.name
    @TypeConverter fun toLedgerType(v: String): BusinessLedgerType =
        runCatching { BusinessLedgerType.valueOf(v) }.getOrDefault(BusinessLedgerType.BUSINESS_EXPENSE)
}

/**
 * Completely isolated Room database for the Business Management module (`business_management.db`).
 * Keeping this physically separate from `family_finance_ledger.db` guarantees existing Personal
 * Finance records can never be overwritten, migrated destructively, or mixed with Business data.
 */
@Database(
    entities = [
        BusinessProfileEntity::class,
        BusinessAccountEntity::class,
        CustomerEntity::class,
        SupplierEntity::class,
        BusinessCategoryEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        SaleReturnEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        CustomerPaymentEntity::class,
        SupplierPaymentEntity::class,
        BusinessLedgerEntryEntity::class,
        BusinessAuditLogEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
@TypeConverters(BusinessConverters::class)
abstract class BusinessDatabase : RoomDatabase() {
    abstract fun profileDao(): BusinessProfileDao
    abstract fun accountDao(): BusinessAccountDao
    abstract fun customerDao(): CustomerDao
    abstract fun supplierDao(): SupplierDao
    abstract fun categoryDao(): BusinessCategoryDao
    abstract fun saleDao(): SaleDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun partyPaymentDao(): PartyPaymentDao
    abstract fun ledgerDao(): BusinessLedgerDao

    companion object {
        @Volatile
        private var INSTANCE: BusinessDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE business_categories ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'category'")
                db.execSQL("ALTER TABLE purchases ADD COLUMN receiptUri TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE business_audit_log ADD COLUMN reason TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE business_audit_log ADD COLUMN previousValues TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE business_audit_log ADD COLUMN updatedValues TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `purchase_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`businessId` INTEGER NOT NULL, " +
                        "`purchaseId` INTEGER NOT NULL, " +
                        "`productName` TEXT NOT NULL, " +
                        "`quantity` REAL NOT NULL, " +
                        "`unit` TEXT NOT NULL, " +
                        "`unitPriceMinor` INTEGER NOT NULL, " +
                        "`lineTotalMinor` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_businessId` ON `purchase_items` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchase_items_purchaseId` ON `purchase_items` (`purchaseId`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sales ADD COLUMN receiptUri TEXT DEFAULT NULL")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `sale_items` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`businessId` INTEGER NOT NULL, " +
                        "`saleId` INTEGER NOT NULL, " +
                        "`productName` TEXT NOT NULL, " +
                        "`quantity` REAL NOT NULL, " +
                        "`unit` TEXT NOT NULL, " +
                        "`unitPriceMinor` INTEGER NOT NULL, " +
                        "`lineTotalMinor` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_businessId` ON `sale_items` (`businessId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sale_items_saleId` ON `sale_items` (`saleId`)")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sales ADD COLUMN dueDateMillis INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE purchases ADD COLUMN dueDateMillis INTEGER DEFAULT NULL")
            }
        }

        fun getInstance(context: Context): BusinessDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BusinessDatabase::class.java,
                    "business_management.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
