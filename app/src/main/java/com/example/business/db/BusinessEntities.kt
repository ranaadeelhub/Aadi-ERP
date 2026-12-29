package com.example.business.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class BusinessAccountType(val labelEn: String, val labelUr: String) {
    CASH("Business Cash", "کاروباری کیش"),
    BANK("Business Bank", "کاروباری بینک"),
    JAZZCASH("Business JazzCash", "کاروباری جاز کیش"),
    EASYPAISA("Business Easypaisa", "کاروباری ایزی پیسہ"),
    OTHER("Custom Account", "دیگر کاروباری کھاتہ")
}

enum class BusinessCategoryType {
    INCOME, EXPENSE
}

enum class InvoiceStatus(val labelEn: String, val labelUr: String) {
    PAID("Paid", "مکمل ادا"),
    PARTIAL("Partial", "جزوی ادا"),
    UNPAID("Unpaid", "باقی / ادھار")
}

enum class BusinessPartyType {
    CUSTOMER, SUPPLIER
}

enum class PurchaseUnit(val labelEn: String, val labelUr: String) {
    PIECE("Piece", "پیس"),
    BOX("Box", "ڈبہ"),
    DOZEN("Dozen", "درجن"),
    KG("Kg", "کلو"),
    LITER("Liter", "لیٹر"),
    METER("Meter", "میٹر"),
    PACK("Pack", "پیک")
}

enum class BusinessLedgerType(val labelEn: String, val labelUr: String) {
    SALE_INVOICE("Sale Invoice", "فروخت بل"),
    SALE_RETURN("Sale Return", "فروخت واپسی"),
    CUSTOMER_PAYMENT("Customer Payment", "کسٹمر ادائیگی"),
    PURCHASE_INVOICE("Purchase Invoice", "خریداری بل"),
    SUPPLIER_PAYMENT("Supplier Payment", "سپلائر ادائیگی"),
    BUSINESS_EXPENSE("Business Expense", "کاروباری خرچ"),
    OTHER_INCOME("Other Business Income", "دیگر کاروباری آمدنی"),
    ACCOUNT_TRANSFER("Account Transfer", "کھاتہ منتقلی"),
    BALANCE_ADJUSTMENT("Balance Adjustment", "بیلنس ایڈجسٹمنٹ")
}

@Entity(tableName = "business_profiles")
data class BusinessProfileEntity(
    @PrimaryKey val id: Long = 1L,
    val businessName: String = "My Business",
    val currency: String = "PKR",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "business_accounts",
    indices = [Index("businessId")]
)
data class BusinessAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val name: String,
    val type: BusinessAccountType = BusinessAccountType.CASH,
    val bankName: String = "",
    val openingBalanceMinor: Long = 0L,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "customers",
    indices = [Index("businessId")]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val openingBalanceMinor: Long = 0L, // Positive = customer owes business
    val note: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "suppliers",
    indices = [Index("businessId")]
)
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val openingPayableMinor: Long = 0L, // Positive = business owes supplier
    val note: String = "",
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "business_categories",
    indices = [Index("businessId")]
)
data class BusinessCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val name: String,
    val nameUrdu: String,
    val type: BusinessCategoryType,
    val iconKey: String = "category",
    val isCustom: Boolean = false,
)

@Entity(
    tableName = "sales",
    indices = [Index("businessId"), Index("customerId"), Index("saleDateMillis"), Index("invoiceNumber")]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val invoiceNumber: String,
    val customerId: Long? = null, // null = Walk-in customer
    val customerNameSnapshot: String,
    val saleDateMillis: Long,
    val description: String,
    val quantity: Double = 1.0,
    val unitPriceMinor: Long,
    val discountMinor: Long = 0L,
    val totalAmountMinor: Long,
    val cogsMinor: Long = 0L, // Kept in schema for non-destructive backward compatibility; unused in UI
    val paidMinor: Long = 0L,
    val status: InvoiceStatus = InvoiceStatus.UNPAID,
    val paymentMethod: String = "Cash",
    val receiptUri: String? = null,
    val note: String = "",
    val dueDateMillis: Long? = null,
    val isVoided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "sale_items",
    indices = [Index("businessId"), Index("saleId")]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val saleId: Long,
    val productName: String,
    val quantity: Double = 1.0,
    val unit: String = PurchaseUnit.PIECE.labelEn,
    val unitPriceMinor: Long = 0L,
    val lineTotalMinor: Long = 0L,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "sale_returns",
    indices = [Index("businessId"), Index("saleId"), Index("customerId"), Index("returnDateMillis")]
)
data class SaleReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val saleId: Long,
    val customerId: Long? = null,
    val returnDateMillis: Long,
    val amountMinor: Long, // Total invoice return / credit note value
    val refundMinor: Long = 0L, // Cash/bank refunded immediately (<= amountMinor)
    val accountId: Long? = null,
    val reason: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "purchases",
    indices = [Index("businessId"), Index("supplierId"), Index("purchaseDateMillis"), Index("invoiceNumber")]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val invoiceNumber: String,
    val supplierId: Long,
    val supplierNameSnapshot: String,
    val purchaseDateMillis: Long,
    val description: String,
    val quantity: Double = 1.0,
    val unitCostMinor: Long,
    val additionalExpenseMinor: Long = 0L,
    val totalAmountMinor: Long,
    val paidMinor: Long = 0L,
    val status: InvoiceStatus = InvoiceStatus.UNPAID,
    val paymentMethod: String = "Cash",
    val receiptUri: String? = null,
    val note: String = "",
    val dueDateMillis: Long? = null,
    val isVoided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "purchase_items",
    indices = [Index("businessId"), Index("purchaseId")]
)
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val purchaseId: Long,
    val productName: String,
    val quantity: Double = 1.0,
    val unit: String = PurchaseUnit.PIECE.labelEn,
    val unitPriceMinor: Long = 0L,
    val lineTotalMinor: Long = 0L,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "customer_payments",
    indices = [Index("businessId"), Index("customerId"), Index("saleId"), Index("paymentDateMillis")]
)
data class CustomerPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val customerId: Long,
    val saleId: Long? = null,
    val accountId: Long,
    val amountMinor: Long,
    val paymentDateMillis: Long,
    val paymentMethod: String = "Cash",
    val reference: String = "",
    val note: String = "",
    val ledgerEntryId: Long = 0L,
    val isVoided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "supplier_payments",
    indices = [Index("businessId"), Index("supplierId"), Index("purchaseId"), Index("paymentDateMillis")]
)
data class SupplierPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val supplierId: Long,
    val purchaseId: Long? = null,
    val accountId: Long,
    val amountMinor: Long,
    val paymentDateMillis: Long,
    val paymentMethod: String = "Cash",
    val reference: String = "",
    val note: String = "",
    val ledgerEntryId: Long = 0L,
    val isVoided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "business_ledger_entries",
    indices = [
        Index("businessId"),
        Index("timestamp"),
        Index("accountId"),
        Index("toAccountId"),
        Index("partyId"),
        Index("linkedSaleId"),
        Index("linkedPurchaseId")
    ]
)
data class BusinessLedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val timestamp: Long,
    val type: BusinessLedgerType,
    val description: String,
    val partyType: BusinessPartyType? = null,
    val partyId: Long? = null,
    val partyName: String = "",
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val linkedSaleId: Long? = null,
    val linkedPurchaseId: Long? = null,
    val amountMinor: Long,
    val debitMinor: Long = 0L,
    val creditMinor: Long = 0L,
    val cogsMinor: Long = 0L,
    val receiptUri: String? = null,
    val reference: String = "",
    val paymentMethod: String = "",
    val isVoided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "business_audit_log",
    indices = [Index("businessId"), Index("entityId"), Index("timestamp")]
)
data class BusinessAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: Long = 1L,
    val entityType: String,
    val entityId: Long,
    val action: String, // CREATE, EDIT, UPDATE, DELETE, VOID, RESTORE, ADJUST
    val summary: String,
    val reason: String = "",
    val previousValues: String = "",
    val updatedValues: String = "",
    val previousAmountMinor: Long? = null,
    val newAmountMinor: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
)

object BusinessDefaultSeedData {
    val expenseCategories = listOf(
        BusinessCategoryEntity(id = 1, name = "Rent", nameUrdu = "کرایہ", type = BusinessCategoryType.EXPENSE, iconKey = "home"),
        BusinessCategoryEntity(id = 2, name = "Electricity", nameUrdu = "بجلی کا بل", type = BusinessCategoryType.EXPENSE, iconKey = "bolt"),
        BusinessCategoryEntity(id = 3, name = "Salaries", nameUrdu = "تنخواہیں", type = BusinessCategoryType.EXPENSE, iconKey = "salaries"),
        BusinessCategoryEntity(id = 4, name = "Transportation", nameUrdu = "ٹرانسپورٹ / کرایہ", type = BusinessCategoryType.EXPENSE, iconKey = "transport"),
        BusinessCategoryEntity(id = 5, name = "Utilities", nameUrdu = "یوٹیلٹیز", type = BusinessCategoryType.EXPENSE, iconKey = "utilities"),
        BusinessCategoryEntity(id = 6, name = "Maintenance", nameUrdu = "مرمت و دیکھ بھال", type = BusinessCategoryType.EXPENSE, iconKey = "maintenance"),
        BusinessCategoryEntity(id = 7, name = "Packaging", nameUrdu = "پیکجنگ", type = BusinessCategoryType.EXPENSE, iconKey = "packaging"),
        BusinessCategoryEntity(id = 8, name = "Other Expenses", nameUrdu = "دیگر اخراجات", type = BusinessCategoryType.EXPENSE, iconKey = "other"),
        BusinessCategoryEntity(id = 9, name = "Food", nameUrdu = "کھانا پینا", type = BusinessCategoryType.EXPENSE, iconKey = "food"),
        BusinessCategoryEntity(id = 10, name = "Shopping", nameUrdu = "خریداری", type = BusinessCategoryType.EXPENSE, iconKey = "shopping"),
        BusinessCategoryEntity(id = 11, name = "Fuel", nameUrdu = "ایندھن / پیٹرول", type = BusinessCategoryType.EXPENSE, iconKey = "transport"),
        BusinessCategoryEntity(id = 12, name = "Purchases", nameUrdu = "مال خریداری", type = BusinessCategoryType.EXPENSE, iconKey = "shopping"),
    )

    val incomeCategories = listOf(
        BusinessCategoryEntity(id = 101, name = "Commission", nameUrdu = "کمیشن", type = BusinessCategoryType.INCOME, iconKey = "commission"),
        BusinessCategoryEntity(id = 102, name = "Service Fee", nameUrdu = "سروس فیس", type = BusinessCategoryType.INCOME, iconKey = "service"),
        BusinessCategoryEntity(id = 103, name = "Scrap / Byproduct", nameUrdu = "اسکریپ / اضافی آمدنی", type = BusinessCategoryType.INCOME, iconKey = "scrap"),
        BusinessCategoryEntity(id = 104, name = "Rental Income", nameUrdu = "کرایہ آمدنی", type = BusinessCategoryType.INCOME, iconKey = "home"),
        BusinessCategoryEntity(id = 105, name = "Other Business Income", nameUrdu = "دیگر کاروباری آمدنی", type = BusinessCategoryType.INCOME, iconKey = "other"),
    )

    val allDefaultCategories = expenseCategories + incomeCategories
}
