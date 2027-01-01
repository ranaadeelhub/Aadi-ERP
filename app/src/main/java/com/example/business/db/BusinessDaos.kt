package com.example.business.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BusinessProfileDao {
    @Query("SELECT * FROM business_profiles WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profiles WHERE id = 1 LIMIT 1")
    suspend fun getProfileOnce(): BusinessProfileEntity?

    @Query("SELECT * FROM business_profiles WHERE id = :id LIMIT 1")
    fun observeProfileById(id: Long): Flow<BusinessProfileEntity?>

    @Query("SELECT * FROM business_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileByIdOnce(id: Long): BusinessProfileEntity?

    @Query("SELECT * FROM business_profiles ORDER BY id ASC")
    fun observeAllProfiles(): Flow<List<BusinessProfileEntity>>

    @Query("SELECT * FROM business_profiles ORDER BY id ASC")
    suspend fun getAllProfilesOnce(): List<BusinessProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: BusinessProfileEntity)
}

@Dao
interface BusinessAccountDao {
    @Query("SELECT * FROM business_accounts WHERE businessId = :businessId ORDER BY isArchived ASC, id ASC")
    fun observeAll(businessId: Long = 1L): Flow<List<BusinessAccountEntity>>

    @Query("SELECT * FROM business_accounts WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllOnce(businessId: Long = 1L): List<BusinessAccountEntity>

    @Query("SELECT * FROM business_accounts WHERE id = :id")
    suspend fun getById(id: Long): BusinessAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: BusinessAccountEntity): Long

    @Update
    suspend fun update(account: BusinessAccountEntity)

    @Query("UPDATE business_accounts SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers WHERE businessId = :businessId ORDER BY isArchived ASC, name COLLATE NOCASE ASC")
    fun observeAll(businessId: Long = 1L): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllOnce(businessId: Long = 1L): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Query("UPDATE customers SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers WHERE businessId = :businessId ORDER BY isArchived ASC, name COLLATE NOCASE ASC")
    fun observeAll(businessId: Long = 1L): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllOnce(businessId: Long = 1L): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    suspend fun getById(id: Long): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(supplier: SupplierEntity): Long

    @Update
    suspend fun update(supplier: SupplierEntity)

    @Query("UPDATE suppliers SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)
}

@Dao
interface BusinessCategoryDao {
    @Query("SELECT * FROM business_categories WHERE businessId = :businessId ORDER BY isCustom ASC, id ASC")
    fun observeAll(businessId: Long = 1L): Flow<List<BusinessCategoryEntity>>

    @Query("SELECT * FROM business_categories WHERE businessId = :businessId ORDER BY id ASC")
    suspend fun getAllOnce(businessId: Long = 1L): List<BusinessCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: BusinessCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<BusinessCategoryEntity>)

    @Update
    suspend fun update(category: BusinessCategoryEntity)
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales WHERE businessId = :businessId ORDER BY saleDateMillis DESC, id DESC")
    fun observeAll(businessId: Long = 1L): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE businessId = :businessId ORDER BY saleDateMillis DESC, id DESC")
    suspend fun getAllOnce(businessId: Long = 1L): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :id")
    suspend fun getById(id: Long): SaleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sale: SaleEntity): Long

    @Update
    suspend fun update(sale: SaleEntity)

    @Query("DELETE FROM sales WHERE id = :id AND isVoided = 1")
    suspend fun deleteVoidedById(id: Long)

    @Query("DELETE FROM sale_returns WHERE saleId = :saleId")
    suspend fun deleteReturnsBySale(saleId: Long)

    @Query("SELECT * FROM sale_returns WHERE businessId = :businessId ORDER BY returnDateMillis DESC, id DESC")
    fun observeReturns(businessId: Long = 1L): Flow<List<SaleReturnEntity>>

    @Query("SELECT * FROM sale_returns WHERE businessId = :businessId ORDER BY returnDateMillis DESC, id DESC")
    suspend fun getAllReturnsOnce(businessId: Long = 1L): List<SaleReturnEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReturn(ret: SaleReturnEntity): Long

    @Query("SELECT * FROM sale_items WHERE businessId = :businessId ORDER BY saleId DESC, sortOrder ASC, id ASC")
    fun observeAllItems(businessId: Long = 1L): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE businessId = :businessId ORDER BY saleId ASC, sortOrder ASC, id ASC")
    suspend fun getAllItemsOnce(businessId: Long = 1L): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId ORDER BY sortOrder ASC, id ASC")
    suspend fun getItemsBySaleOnce(saleId: Long): List<SaleItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<SaleItemEntity>)

    @Query("DELETE FROM sale_items WHERE saleId = :saleId")
    suspend fun deleteItemsBySale(saleId: Long)
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases WHERE businessId = :businessId ORDER BY purchaseDateMillis DESC, id DESC")
    fun observeAll(businessId: Long = 1L): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE businessId = :businessId ORDER BY purchaseDateMillis DESC, id DESC")
    suspend fun getAllOnce(businessId: Long = 1L): List<PurchaseEntity>

    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getById(id: Long): PurchaseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(purchase: PurchaseEntity): Long

    @Update
    suspend fun update(purchase: PurchaseEntity)

    @Query("DELETE FROM purchases WHERE id = :id AND isVoided = 1")
    suspend fun deleteVoidedById(id: Long)

    @Query("SELECT * FROM purchase_items WHERE businessId = :businessId ORDER BY purchaseId DESC, sortOrder ASC, id ASC")
    fun observeAllItems(businessId: Long = 1L): Flow<List<PurchaseItemEntity>>

    @Query("SELECT * FROM purchase_items WHERE businessId = :businessId ORDER BY purchaseId ASC, sortOrder ASC, id ASC")
    suspend fun getAllItemsOnce(businessId: Long = 1L): List<PurchaseItemEntity>

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId ORDER BY sortOrder ASC, id ASC")
    suspend fun getItemsByPurchaseOnce(purchaseId: Long): List<PurchaseItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<PurchaseItemEntity>)

    @Query("DELETE FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun deleteItemsByPurchase(purchaseId: Long)
}

@Dao
interface PartyPaymentDao {
    @Query("SELECT * FROM customer_payments WHERE businessId = :businessId ORDER BY paymentDateMillis DESC, id DESC")
    fun observeCustomerPayments(businessId: Long = 1L): Flow<List<CustomerPaymentEntity>>

    @Query("SELECT * FROM customer_payments WHERE businessId = :businessId ORDER BY paymentDateMillis DESC, id DESC")
    suspend fun getAllCustomerPaymentsOnce(businessId: Long = 1L): List<CustomerPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomerPayment(payment: CustomerPaymentEntity): Long

    @Query("UPDATE customer_payments SET isVoided = 1 WHERE id = :id")
    suspend fun voidCustomerPayment(id: Long)

    @Query("SELECT * FROM supplier_payments WHERE businessId = :businessId ORDER BY paymentDateMillis DESC, id DESC")
    fun observeSupplierPayments(businessId: Long = 1L): Flow<List<SupplierPaymentEntity>>

    @Query("SELECT * FROM supplier_payments WHERE businessId = :businessId ORDER BY paymentDateMillis DESC, id DESC")
    suspend fun getAllSupplierPaymentsOnce(businessId: Long = 1L): List<SupplierPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierPayment(payment: SupplierPaymentEntity): Long

    @Query("UPDATE supplier_payments SET isVoided = 1 WHERE id = :id")
    suspend fun voidSupplierPayment(id: Long)

    @Query("DELETE FROM customer_payments WHERE saleId = :saleId")
    suspend fun deleteCustomerPaymentsBySale(saleId: Long)

    @Query("DELETE FROM supplier_payments WHERE purchaseId = :purchaseId")
    suspend fun deleteSupplierPaymentsByPurchase(purchaseId: Long)

    @Query("DELETE FROM customer_payments WHERE ledgerEntryId = :ledgerEntryId")
    suspend fun deleteCustomerPaymentsByLedgerEntry(ledgerEntryId: Long)

    @Query("DELETE FROM supplier_payments WHERE ledgerEntryId = :ledgerEntryId")
    suspend fun deleteSupplierPaymentsByLedgerEntry(ledgerEntryId: Long)
}

@Dao
interface BusinessLedgerDao {
    @Query("SELECT * FROM business_ledger_entries WHERE businessId = :businessId ORDER BY timestamp DESC, id DESC")
    fun observeAll(businessId: Long = 1L): Flow<List<BusinessLedgerEntryEntity>>

    @Query("SELECT * FROM business_ledger_entries WHERE businessId = :businessId ORDER BY timestamp DESC, id DESC")
    suspend fun getAllOnce(businessId: Long = 1L): List<BusinessLedgerEntryEntity>

    @Query("SELECT * FROM business_ledger_entries WHERE id = :id")
    suspend fun getById(id: Long): BusinessLedgerEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: BusinessLedgerEntryEntity): Long

    @Update
    suspend fun update(entry: BusinessLedgerEntryEntity)

    @Query("DELETE FROM business_ledger_entries WHERE id = :id AND isVoided = 1")
    suspend fun deleteVoidedById(id: Long)

    @Query("DELETE FROM business_ledger_entries WHERE linkedSaleId = :saleId AND isVoided = 1")
    suspend fun deleteVoidedBySaleId(saleId: Long)

    @Query("DELETE FROM business_ledger_entries WHERE linkedPurchaseId = :purchaseId AND isVoided = 1")
    suspend fun deleteVoidedByPurchaseId(purchaseId: Long)

    @Query("SELECT * FROM business_audit_log WHERE businessId = :businessId ORDER BY timestamp DESC, id DESC LIMIT 300")
    fun observeAuditLog(businessId: Long = 1L): Flow<List<BusinessAuditLogEntity>>

    @Query("SELECT * FROM business_audit_log WHERE businessId = :businessId ORDER BY timestamp DESC, id DESC")
    suspend fun getAllAuditOnce(businessId: Long = 1L): List<BusinessAuditLogEntity>

    @Insert
    suspend fun insertAudit(audit: BusinessAuditLogEntity): Long
}
