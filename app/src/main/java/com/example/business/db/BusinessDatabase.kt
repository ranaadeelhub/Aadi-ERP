package com.example.business.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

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
        SaleReturnEntity::class,
        PurchaseEntity::class,
        CustomerPaymentEntity::class,
        SupplierPaymentEntity::class,
        BusinessLedgerEntryEntity::class,
        BusinessAuditLogEntity::class,
    ],
    version = 1,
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

        fun getInstance(context: Context): BusinessDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BusinessDatabase::class.java,
                    "business_management.db"
                )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
