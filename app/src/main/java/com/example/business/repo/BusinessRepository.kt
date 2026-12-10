package com.example.business.repo

import androidx.room.withTransaction
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessAuditLogEntity
import com.example.business.db.BusinessCategoryEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessDatabase
import com.example.business.db.BusinessDefaultSeedData
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.BusinessPartyType
import com.example.business.db.BusinessProfileEntity
import com.example.business.db.CustomerEntity
import com.example.business.db.CustomerPaymentEntity
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SaleReturnEntity
import com.example.business.db.SupplierEntity
import com.example.business.db.SupplierPaymentEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

class BusinessRepository(private val db: BusinessDatabase) {
    private val seedMutex = Mutex()

    suspend fun ensureSeeded(currencyCode: String = "PKR") = seedMutex.withLock {
        db.withTransaction {
            if (db.profileDao().getProfileOnce() == null) {
                db.profileDao().upsert(BusinessProfileEntity(id = 1L, businessName = "My Business", currency = currencyCode))
            }
            if (db.categoryDao().getAllOnce().isEmpty()) {
                db.categoryDao().insertAll(BusinessDefaultSeedData.allDefaultCategories)
            }
            if (db.accountDao().getAllOnce().isEmpty()) {
                listOf(
                    BusinessAccountEntity(name = "Business Cash", type = BusinessAccountType.CASH),
                    BusinessAccountEntity(name = "Business Bank", type = BusinessAccountType.BANK),
                    BusinessAccountEntity(name = "Business JazzCash", type = BusinessAccountType.JAZZCASH),
                    BusinessAccountEntity(name = "Business Easypaisa", type = BusinessAccountType.EASYPAISA),
                ).forEach { db.accountDao().insert(it) }
            }
        }
    }

    suspend fun updateBusinessProfileName(name: String, currency: String) {
        val current = db.profileDao().getProfileOnce() ?: BusinessProfileEntity()
        db.profileDao().upsert(
            current.copy(
                businessName = name.trim().ifBlank { "My Business" },
                currency = currency
            )
        )
    }

    suspend fun saveAccount(account: BusinessAccountEntity): Long = db.withTransaction {
        val id = if (account.id == 0L) {
            db.accountDao().insert(account.copy(name = account.name.trim()))
        } else {
            val existing = db.accountDao().getById(account.id)
            val preservedOpening = existing?.openingBalanceMinor ?: account.openingBalanceMinor
            db.accountDao().update(account.copy(name = account.name.trim(), openingBalanceMinor = preservedOpening))
            account.id
        }
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "ACCOUNT",
                entityId = id,
                action = if (account.id == 0L) "CREATE" else "UPDATE",
                summary = "Account saved: ${account.name.trim()} (${account.type.labelEn})",
                newAmountMinor = account.openingBalanceMinor
            )
        )
        id
    }

    suspend fun setAccountArchived(id: Long, archived: Boolean) {
        db.accountDao().setArchived(id, archived)
    }

    suspend fun saveCustomer(customer: CustomerEntity): Long = db.withTransaction {
        val cleaned = customer.copy(
            name = customer.name.trim(),
            phone = customer.phone.trim(),
            address = customer.address.trim(),
            note = customer.note.trim(),
        )
        val id = if (cleaned.id == 0L) db.customerDao().insert(cleaned) else {
            db.customerDao().update(cleaned)
            cleaned.id
        }
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "CUSTOMER",
                entityId = id,
                action = if (customer.id == 0L) "CREATE" else "UPDATE",
                summary = "Customer: ${cleaned.name}"
            )
        )
        id
    }

    suspend fun saveSupplier(supplier: SupplierEntity): Long = db.withTransaction {
        val cleaned = supplier.copy(
            name = supplier.name.trim(),
            phone = supplier.phone.trim(),
            address = supplier.address.trim(),
            note = supplier.note.trim(),
        )
        val id = if (cleaned.id == 0L) db.supplierDao().insert(cleaned) else {
            db.supplierDao().update(cleaned)
            cleaned.id
        }
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "SUPPLIER",
                entityId = id,
                action = if (supplier.id == 0L) "CREATE" else "UPDATE",
                summary = "Supplier: ${cleaned.name}"
            )
        )
        id
    }

    suspend fun addCustomCategory(name: String, type: BusinessCategoryType): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        return db.categoryDao().insert(
            BusinessCategoryEntity(
                name = trimmed,
                nameUrdu = trimmed,
                type = type,
                isCustom = true
            )
        )
    }

    suspend fun recordSale(
        customerId: Long?,
        customerNameOverride: String?,
        saleDateMillis: Long,
        invoiceNumberInput: String?,
        description: String,
        quantity: Double,
        unitPriceMinor: Long,
        discountMinor: Long,
        cogsMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        note: String = "",
    ): SaleEntity = db.withTransaction {
        require(quantity > 0.0) { "Quantity must be positive" }
        require(unitPriceMinor >= 0L) { "Unit price cannot be negative" }
        val gross = (quantity * unitPriceMinor.toDouble()).roundToLong()
        val cleanDiscount = discountMinor.coerceIn(0L, gross)
        val total = (gross - cleanDiscount).coerceAtLeast(0L)
        val cleanPaid = paidMinor.coerceIn(0L, total)
        val cleanCogs = cogsMinor.coerceAtLeast(0L)

        val resolvedCustomerName = if (customerId != null) {
            db.customerDao().getById(customerId)?.name ?: "Customer #$customerId"
        } else {
            customerNameOverride?.trim().orEmpty().ifBlank { "Walk-in Customer" }
        }

        val invoiceNo = invoiceNumberInput?.trim().orEmpty().ifBlank {
            val ym = SimpleDateFormat("yyyyMM", Locale.US).format(Date(saleDateMillis))
            val seq = (db.saleDao().getAllOnce().size + 1).toString().padStart(4, '0')
            "INV-$ym-$seq"
        }

        val sale = SaleEntity(
            invoiceNumber = invoiceNo,
            customerId = customerId,
            customerNameSnapshot = resolvedCustomerName,
            saleDateMillis = saleDateMillis,
            description = description.trim().ifBlank { "Sale $invoiceNo" },
            quantity = quantity,
            unitPriceMinor = unitPriceMinor,
            discountMinor = cleanDiscount,
            totalAmountMinor = total,
            cogsMinor = cleanCogs,
            paidMinor = cleanPaid,
            status = BusinessAnalytics.computeInvoiceStatus(total, cleanPaid),
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            note = note.trim(),
        )
        val saleId = db.saleDao().insert(sale)
        val savedSale = sale.copy(id = saleId)

        // 1. Accrual Sale Invoice ledger row (for unified history & sales tracking)
        db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = saleDateMillis,
                type = BusinessLedgerType.SALE_INVOICE,
                description = "$invoiceNo • ${savedSale.description}",
                partyType = if (customerId != null) BusinessPartyType.CUSTOMER else null,
                partyId = customerId,
                partyName = resolvedCustomerName,
                accountId = null,
                linkedSaleId = saleId,
                amountMinor = total,
                debitMinor = total,
                creditMinor = 0L,
                cogsMinor = cleanCogs,
                reference = invoiceNo,
                paymentMethod = savedSale.paymentMethod,
            )
        )

        // 2. If any cash/bank payment was received at sale time, post payment & update cash/bank account
        if (cleanPaid > 0L) {
            val targetAccId = accountId ?: db.accountDao().getAllOnce().firstOrNull { !it.isArchived }?.id
            require(targetAccId != null) { "Payment account is required for paid amount" }
            val ledgerId = db.ledgerDao().insert(
                BusinessLedgerEntryEntity(
                    timestamp = saleDateMillis,
                    type = BusinessLedgerType.CUSTOMER_PAYMENT,
                    description = "Payment for $invoiceNo",
                    partyType = if (customerId != null) BusinessPartyType.CUSTOMER else null,
                    partyId = customerId,
                    partyName = resolvedCustomerName,
                    accountId = targetAccId,
                    linkedSaleId = saleId,
                    amountMinor = cleanPaid,
                    debitMinor = 0L,
                    creditMinor = cleanPaid,
                    reference = invoiceNo,
                    paymentMethod = savedSale.paymentMethod,
                )
            )
            if (customerId != null) {
                db.partyPaymentDao().insertCustomerPayment(
                    CustomerPaymentEntity(
                        customerId = customerId,
                        saleId = saleId,
                        accountId = targetAccId,
                        amountMinor = cleanPaid,
                        paymentDateMillis = saleDateMillis,
                        paymentMethod = savedSale.paymentMethod,
                        reference = invoiceNo,
                        note = "Initial payment on $invoiceNo",
                        ledgerEntryId = ledgerId,
                    )
                )
            }
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "SALE",
                entityId = saleId,
                action = "CREATE",
                summary = "Created $invoiceNo ($resolvedCustomerName): total=$total, paid=$cleanPaid",
                newAmountMinor = total,
            )
        )
        savedSale
    }

    suspend fun recordCustomerPayment(
        customerId: Long,
        saleId: Long?,
        accountId: Long,
        amountMinor: Long,
        paymentDateMillis: Long,
        paymentMethod: String,
        reference: String = "",
        note: String = "",
    ): CustomerPaymentEntity = db.withTransaction {
        require(amountMinor > 0L) { "Payment amount must be positive" }
        val customer = db.customerDao().getById(customerId) ?: error("Customer not found")
        val targetSale = saleId?.let { db.saleDao().getById(it) }
        val refLabel = reference.trim().ifBlank {
            targetSale?.invoiceNumber ?: "CPAY-${System.currentTimeMillis() % 100000}"
        }
        val desc = note.trim().ifBlank {
            if (targetSale != null) "Payment for ${targetSale.invoiceNumber}" else "Customer payment received"
        }

        val ledgerId = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = paymentDateMillis,
                type = BusinessLedgerType.CUSTOMER_PAYMENT,
                description = desc,
                partyType = BusinessPartyType.CUSTOMER,
                partyId = customerId,
                partyName = customer.name,
                accountId = accountId,
                linkedSaleId = saleId,
                amountMinor = amountMinor,
                debitMinor = 0L,
                creditMinor = amountMinor,
                reference = refLabel,
                paymentMethod = paymentMethod.ifBlank { "Cash" },
            )
        )

        val payment = CustomerPaymentEntity(
            customerId = customerId,
            saleId = saleId,
            accountId = accountId,
            amountMinor = amountMinor,
            paymentDateMillis = paymentDateMillis,
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            reference = refLabel,
            note = desc,
            ledgerEntryId = ledgerId,
        )
        val payId = db.partyPaymentDao().insertCustomerPayment(payment)

        if (targetSale != null) {
            val newPaid = (targetSale.paidMinor + amountMinor).coerceAtMost(targetSale.totalAmountMinor)
            db.saleDao().update(
                targetSale.copy(
                    paidMinor = newPaid,
                    status = BusinessAnalytics.computeInvoiceStatus(targetSale.totalAmountMinor, newPaid)
                )
            )
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "CUSTOMER_PAYMENT",
                entityId = payId,
                action = "CREATE",
                summary = "Received $amountMinor from ${customer.name} ($refLabel)",
                newAmountMinor = amountMinor,
            )
        )
        payment.copy(id = payId)
    }

    suspend fun recordSaleReturn(
        saleId: Long,
        returnDateMillis: Long,
        returnAmountMinor: Long,
        refundMinor: Long,
        accountId: Long?,
        reason: String,
    ): SaleReturnEntity = db.withTransaction {
        require(returnAmountMinor > 0L) { "Return amount must be positive" }
        val sale = db.saleDao().getById(saleId) ?: error("Sale not found")
        val existingReturns = db.saleDao().getAllReturnsOnce().filter { it.saleId == saleId }.sumOf { it.amountMinor }
        val maxReturnable = (sale.totalAmountMinor - existingReturns).coerceAtLeast(0L)
        require(returnAmountMinor <= maxReturnable) { "Return exceeds remaining returnable invoice value" }

        val cleanRefund = refundMinor.coerceIn(0L, returnAmountMinor)
        if (cleanRefund > 0L) {
            require(accountId != null) { "Account required when cash refund is issued" }
        }

        val ret = SaleReturnEntity(
            saleId = saleId,
            customerId = sale.customerId,
            returnDateMillis = returnDateMillis,
            amountMinor = returnAmountMinor,
            refundMinor = cleanRefund,
            accountId = if (cleanRefund > 0L) accountId else null,
            reason = reason.trim().ifBlank { "Sales return on ${sale.invoiceNumber}" },
        )
        val retId = db.saleDao().insertReturn(ret)

        db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = returnDateMillis,
                type = BusinessLedgerType.SALE_RETURN,
                description = "Return ${sale.invoiceNumber}: ${ret.reason}",
                partyType = if (sale.customerId != null) BusinessPartyType.CUSTOMER else null,
                partyId = sale.customerId,
                partyName = sale.customerNameSnapshot,
                accountId = if (cleanRefund > 0L) accountId else null,
                linkedSaleId = saleId,
                amountMinor = returnAmountMinor,
                debitMinor = cleanRefund, // Cash outflow if refunded immediately
                creditMinor = returnAmountMinor, // Receivable credit
                reference = sale.invoiceNumber,
            )
        )

        // Update sale status if credit adjustment settles remaining invoice balance
        val totalReturnedNow = existingReturns + returnAmountMinor
        val effectiveBalanceDue = (sale.totalAmountMinor - totalReturnedNow - (sale.paidMinor - cleanRefund).coerceAtLeast(0L)).coerceAtLeast(0L)
        if (effectiveBalanceDue == 0L && sale.status != com.example.business.db.InvoiceStatus.PAID) {
            db.saleDao().update(sale.copy(status = com.example.business.db.InvoiceStatus.PAID))
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "SALE_RETURN",
                entityId = retId,
                action = "CREATE",
                summary = "Return on ${sale.invoiceNumber}: credit=$returnAmountMinor, cashRefund=$cleanRefund",
                newAmountMinor = returnAmountMinor,
            )
        )
        ret.copy(id = retId)
    }

    suspend fun recordPurchase(
        supplierId: Long,
        purchaseDateMillis: Long,
        invoiceNumberInput: String?,
        description: String,
        quantity: Double,
        unitCostMinor: Long,
        additionalExpenseMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        note: String = "",
    ): PurchaseEntity = db.withTransaction {
        require(quantity > 0.0) { "Quantity must be positive" }
        require(unitCostMinor >= 0L) { "Unit cost cannot be negative" }
        val supplier = db.supplierDao().getById(supplierId) ?: error("Supplier not found")
        val goodsCost = (quantity * unitCostMinor.toDouble()).roundToLong()
        val extra = additionalExpenseMinor.coerceAtLeast(0L)
        val total = goodsCost + extra
        val cleanPaid = paidMinor.coerceIn(0L, total)

        val invoiceNo = invoiceNumberInput?.trim().orEmpty().ifBlank {
            val ym = SimpleDateFormat("yyyyMM", Locale.US).format(Date(purchaseDateMillis))
            val seq = (db.purchaseDao().getAllOnce().size + 1).toString().padStart(4, '0')
            "PUR-$ym-$seq"
        }

        val purchase = PurchaseEntity(
            invoiceNumber = invoiceNo,
            supplierId = supplierId,
            supplierNameSnapshot = supplier.name,
            purchaseDateMillis = purchaseDateMillis,
            description = description.trim().ifBlank { "Purchase $invoiceNo" },
            quantity = quantity,
            unitCostMinor = unitCostMinor,
            additionalExpenseMinor = extra,
            totalAmountMinor = total,
            paidMinor = cleanPaid,
            status = BusinessAnalytics.computeInvoiceStatus(total, cleanPaid),
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            note = note.trim(),
        )
        val purchaseId = db.purchaseDao().insert(purchase)
        val savedPurchase = purchase.copy(id = purchaseId)

        db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = purchaseDateMillis,
                type = BusinessLedgerType.PURCHASE_INVOICE,
                description = "$invoiceNo • ${savedPurchase.description}",
                partyType = BusinessPartyType.SUPPLIER,
                partyId = supplierId,
                partyName = supplier.name,
                accountId = null,
                linkedPurchaseId = purchaseId,
                amountMinor = total,
                debitMinor = total,
                creditMinor = 0L,
                reference = invoiceNo,
                paymentMethod = savedPurchase.paymentMethod,
            )
        )

        if (cleanPaid > 0L) {
            val srcAccId = accountId ?: db.accountDao().getAllOnce().firstOrNull { !it.isArchived }?.id
            require(srcAccId != null) { "Payment account is required for paid amount" }
            val ledgerId = db.ledgerDao().insert(
                BusinessLedgerEntryEntity(
                    timestamp = purchaseDateMillis,
                    type = BusinessLedgerType.SUPPLIER_PAYMENT,
                    description = "Payment for $invoiceNo",
                    partyType = BusinessPartyType.SUPPLIER,
                    partyId = supplierId,
                    partyName = supplier.name,
                    accountId = srcAccId,
                    linkedPurchaseId = purchaseId,
                    amountMinor = cleanPaid,
                    debitMinor = cleanPaid,
                    creditMinor = 0L,
                    reference = invoiceNo,
                    paymentMethod = savedPurchase.paymentMethod,
                )
            )
            db.partyPaymentDao().insertSupplierPayment(
                SupplierPaymentEntity(
                    supplierId = supplierId,
                    purchaseId = purchaseId,
                    accountId = srcAccId,
                    amountMinor = cleanPaid,
                    paymentDateMillis = purchaseDateMillis,
                    paymentMethod = savedPurchase.paymentMethod,
                    reference = invoiceNo,
                    note = "Initial payment on $invoiceNo",
                    ledgerEntryId = ledgerId,
                )
            )
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "PURCHASE",
                entityId = purchaseId,
                action = "CREATE",
                summary = "Created $invoiceNo (${supplier.name}): total=$total, paid=$cleanPaid",
                newAmountMinor = total,
            )
        )
        savedPurchase
    }

    suspend fun recordSupplierPayment(
        supplierId: Long,
        purchaseId: Long?,
        accountId: Long,
        amountMinor: Long,
        paymentDateMillis: Long,
        paymentMethod: String,
        reference: String = "",
        note: String = "",
    ): SupplierPaymentEntity = db.withTransaction {
        require(amountMinor > 0L) { "Payment amount must be positive" }
        val supplier = db.supplierDao().getById(supplierId) ?: error("Supplier not found")
        val targetPurchase = purchaseId?.let { db.purchaseDao().getById(it) }
        val refLabel = reference.trim().ifBlank {
            targetPurchase?.invoiceNumber ?: "SPAY-${System.currentTimeMillis() % 100000}"
        }
        val desc = note.trim().ifBlank {
            if (targetPurchase != null) "Payment for ${targetPurchase.invoiceNumber}" else "Supplier payment"
        }

        val ledgerId = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = paymentDateMillis,
                type = BusinessLedgerType.SUPPLIER_PAYMENT,
                description = desc,
                partyType = BusinessPartyType.SUPPLIER,
                partyId = supplierId,
                partyName = supplier.name,
                accountId = accountId,
                linkedPurchaseId = purchaseId,
                amountMinor = amountMinor,
                debitMinor = amountMinor,
                creditMinor = 0L,
                reference = refLabel,
                paymentMethod = paymentMethod.ifBlank { "Cash" },
            )
        )

        val payment = SupplierPaymentEntity(
            supplierId = supplierId,
            purchaseId = purchaseId,
            accountId = accountId,
            amountMinor = amountMinor,
            paymentDateMillis = paymentDateMillis,
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            reference = refLabel,
            note = desc,
            ledgerEntryId = ledgerId,
        )
        val payId = db.partyPaymentDao().insertSupplierPayment(payment)

        if (targetPurchase != null) {
            val newPaid = (targetPurchase.paidMinor + amountMinor).coerceAtMost(targetPurchase.totalAmountMinor)
            db.purchaseDao().update(
                targetPurchase.copy(
                    paidMinor = newPaid,
                    status = BusinessAnalytics.computeInvoiceStatus(targetPurchase.totalAmountMinor, newPaid)
                )
            )
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "SUPPLIER_PAYMENT",
                entityId = payId,
                action = "CREATE",
                summary = "Paid $amountMinor to ${supplier.name} ($refLabel)",
                newAmountMinor = amountMinor,
            )
        )
        payment.copy(id = payId)
    }

    suspend fun recordBusinessExpense(
        categoryId: Long,
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        description: String,
        receiptUri: String? = null,
        reference: String = "",
    ): Long = db.withTransaction {
        require(amountMinor > 0L) { "Expense amount must be positive" }
        val desc = description.trim().ifBlank { "Business Expense" }
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = timestamp,
                type = BusinessLedgerType.BUSINESS_EXPENSE,
                description = desc,
                accountId = accountId,
                categoryId = categoryId,
                amountMinor = amountMinor,
                debitMinor = amountMinor,
                creditMinor = 0L,
                receiptUri = receiptUri,
                reference = reference.trim(),
            )
        )
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "EXPENSE",
                entityId = id,
                action = "CREATE",
                summary = "Business expense: $desc ($amountMinor)",
                newAmountMinor = amountMinor,
            )
        )
        id
    }

    suspend fun recordOtherIncome(
        categoryId: Long,
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        description: String,
        receiptUri: String? = null,
        reference: String = "",
    ): Long = db.withTransaction {
        require(amountMinor > 0L) { "Income amount must be positive" }
        val desc = description.trim().ifBlank { "Other Business Income" }
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = timestamp,
                type = BusinessLedgerType.OTHER_INCOME,
                description = desc,
                accountId = accountId,
                categoryId = categoryId,
                amountMinor = amountMinor,
                debitMinor = 0L,
                creditMinor = amountMinor,
                receiptUri = receiptUri,
                reference = reference.trim(),
            )
        )
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "OTHER_INCOME",
                entityId = id,
                action = "CREATE",
                summary = "Other business income: $desc ($amountMinor)",
                newAmountMinor = amountMinor,
            )
        )
        id
    }

    suspend fun transferBetweenAccounts(
        fromAccountId: Long,
        toAccountId: Long,
        amountMinor: Long,
        timestamp: Long,
        reason: String,
    ): Long = db.withTransaction {
        require(fromAccountId != toAccountId) { "Source and destination accounts must differ" }
        require(amountMinor > 0L) { "Transfer amount must be positive" }
        val src = db.accountDao().getById(fromAccountId)?.name ?: "Account #$fromAccountId"
        val dst = db.accountDao().getById(toAccountId)?.name ?: "Account #$toAccountId"
        val desc = reason.trim().ifBlank { "Transfer $src -> $dst" }
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = timestamp,
                type = BusinessLedgerType.ACCOUNT_TRANSFER,
                description = desc,
                accountId = fromAccountId,
                toAccountId = toAccountId,
                amountMinor = amountMinor,
                debitMinor = amountMinor,
                creditMinor = amountMinor,
            )
        )
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "TRANSFER",
                entityId = id,
                action = "CREATE",
                summary = "Transfer $src -> $dst ($amountMinor): $desc",
                newAmountMinor = amountMinor,
            )
        )
        id
    }

    suspend fun addBalanceAdjustment(
        accountId: Long,
        deltaAmountMinor: Long, // Positive to add, negative to deduct
        timestamp: Long,
        reason: String,
    ): Long = db.withTransaction {
        require(deltaAmountMinor != 0L) { "Adjustment cannot be zero" }
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "Adjustment reason is required" }
        val accName = db.accountDao().getById(accountId)?.name ?: "Account #$accountId"
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                timestamp = timestamp,
                type = BusinessLedgerType.BALANCE_ADJUSTMENT,
                description = cleanReason,
                accountId = accountId,
                amountMinor = deltaAmountMinor,
                debitMinor = if (deltaAmountMinor < 0L) -deltaAmountMinor else 0L,
                creditMinor = if (deltaAmountMinor > 0L) deltaAmountMinor else 0L,
            )
        )
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = "BALANCE_ADJUSTMENT",
                entityId = id,
                action = "ADJUST",
                summary = "Adjusted $accName by $deltaAmountMinor: $cleanReason",
                newAmountMinor = deltaAmountMinor,
            )
        )
        id
    }

    /**
     * Audited editing of ledger entries (never silently mutates or deletes financial history).
     */
    suspend fun editLedgerEntry(
        entryId: Long,
        newDescription: String,
        newAmountMinor: Long,
        newTimestamp: Long,
        editReason: String,
    ) = db.withTransaction {
        val existing = db.ledgerDao().getById(entryId) ?: error("Entry not found")
        require(!existing.isVoided) { "Cannot edit a voided entry" }
        require(newDescription.isNotBlank()) { "Description required" }
        require(editReason.trim().length >= 3) { "Edit reason is required" }
        if (existing.type != BusinessLedgerType.BALANCE_ADJUSTMENT) {
            require(newAmountMinor > 0L) { "Amount must be positive" }
        }

        val updated = when (existing.type) {
            BusinessLedgerType.CUSTOMER_PAYMENT,
            BusinessLedgerType.OTHER_INCOME -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                creditMinor = newAmountMinor,
                timestamp = newTimestamp,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.SUPPLIER_PAYMENT,
            BusinessLedgerType.BUSINESS_EXPENSE,
            BusinessLedgerType.SALE_INVOICE,
            BusinessLedgerType.PURCHASE_INVOICE -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                debitMinor = newAmountMinor,
                timestamp = newTimestamp,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.ACCOUNT_TRANSFER -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                debitMinor = newAmountMinor,
                creditMinor = newAmountMinor,
                timestamp = newTimestamp,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.BALANCE_ADJUSTMENT -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                debitMinor = if (newAmountMinor < 0L) -newAmountMinor else 0L,
                creditMinor = if (newAmountMinor > 0L) newAmountMinor else 0L,
                timestamp = newTimestamp,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.SALE_RETURN -> existing.copy(
                description = newDescription.trim(),
                timestamp = newTimestamp,
                updatedAt = System.currentTimeMillis(),
            )
        }
        db.ledgerDao().update(updated)

        // Keep linked Sale / Purchase / CustomerPayment / SupplierPayment in sync
        if (existing.type == BusinessLedgerType.CUSTOMER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllCustomerPaymentsOnce().firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().insertCustomerPayment(
                    pay.copy(amountMinor = newAmountMinor, paymentDateMillis = newTimestamp, note = newDescription.trim())
                )
                pay.saleId?.let { recalculateSalePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SUPPLIER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllSupplierPaymentsOnce().firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().insertSupplierPayment(
                    pay.copy(amountMinor = newAmountMinor, paymentDateMillis = newTimestamp, note = newDescription.trim())
                )
                pay.purchaseId?.let { recalculatePurchasePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            db.saleDao().getById(existing.linkedSaleId)?.let { s ->
                db.saleDao().update(
                    s.copy(
                        totalAmountMinor = newAmountMinor,
                        saleDateMillis = newTimestamp,
                        status = BusinessAnalytics.computeInvoiceStatus(newAmountMinor, s.paidMinor)
                    )
                )
            }
        } else if (existing.type == BusinessLedgerType.PURCHASE_INVOICE && existing.linkedPurchaseId != null) {
            db.purchaseDao().getById(existing.linkedPurchaseId)?.let { p ->
                db.purchaseDao().update(
                    p.copy(
                        totalAmountMinor = newAmountMinor,
                        purchaseDateMillis = newTimestamp,
                        status = BusinessAnalytics.computeInvoiceStatus(newAmountMinor, p.paidMinor)
                    )
                )
            }
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = existing.type.name,
                entityId = entryId,
                action = "UPDATE",
                summary = "Edited ledger #$entryId (${editReason.trim()}): ${existing.description} -> ${newDescription.trim()}",
                previousAmountMinor = existing.amountMinor,
                newAmountMinor = newAmountMinor,
            )
        )
    }

    /**
     * Prevents accidental deletion: requires explicit reason and marks entry voided with audit log rather than erasing rows.
     */
    suspend fun voidLedgerEntry(entryId: Long, reason: String) = db.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 4) { "Void reason must be at least 4 characters" }
        val existing = db.ledgerDao().getById(entryId) ?: error("Entry not found")
        if (existing.isVoided) return@withTransaction

        db.ledgerDao().update(
            existing.copy(
                isVoided = true,
                description = "${existing.description} [VOID: $cleanReason]",
                updatedAt = System.currentTimeMillis()
            )
        )

        if (existing.type == BusinessLedgerType.CUSTOMER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllCustomerPaymentsOnce().firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().voidCustomerPayment(pay.id)
                pay.saleId?.let { recalculateSalePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SUPPLIER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllSupplierPaymentsOnce().firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().voidSupplierPayment(pay.id)
                pay.purchaseId?.let { recalculatePurchasePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            db.saleDao().getById(existing.linkedSaleId)?.let { s ->
                db.saleDao().update(s.copy(isVoided = true))
            }
            // Also void any cash/bank payments linked directly to this voided invoice
            db.ledgerDao().getAllOnce()
                .filter { !it.isVoided && it.type == BusinessLedgerType.CUSTOMER_PAYMENT && it.linkedSaleId == existing.linkedSaleId }
                .forEach { payEntry ->
                    db.ledgerDao().update(payEntry.copy(isVoided = true, description = "${payEntry.description} [VOID: Invoice voided]", updatedAt = System.currentTimeMillis()))
                }
            db.partyPaymentDao().getAllCustomerPaymentsOnce()
                .filter { !it.isVoided && it.saleId == existing.linkedSaleId }
                .forEach { db.partyPaymentDao().voidCustomerPayment(it.id) }
        } else if (existing.type == BusinessLedgerType.PURCHASE_INVOICE && existing.linkedPurchaseId != null) {
            db.purchaseDao().getById(existing.linkedPurchaseId)?.let { p ->
                db.purchaseDao().update(p.copy(isVoided = true))
            }
            db.ledgerDao().getAllOnce()
                .filter { !it.isVoided && it.type == BusinessLedgerType.SUPPLIER_PAYMENT && it.linkedPurchaseId == existing.linkedPurchaseId }
                .forEach { payEntry ->
                    db.ledgerDao().update(payEntry.copy(isVoided = true, description = "${payEntry.description} [VOID: Invoice voided]", updatedAt = System.currentTimeMillis()))
                }
            db.partyPaymentDao().getAllSupplierPaymentsOnce()
                .filter { !it.isVoided && it.purchaseId == existing.linkedPurchaseId }
                .forEach { db.partyPaymentDao().voidSupplierPayment(it.id) }
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                entityType = existing.type.name,
                entityId = entryId,
                action = "VOID",
                summary = "Voided #$entryId: $cleanReason",
                previousAmountMinor = existing.amountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    private suspend fun recalculateSalePaidStatus(saleId: Long) {
        val sale = db.saleDao().getById(saleId) ?: return
        val paid = db.ledgerDao().getAllOnce()
            .filter { !it.isVoided && it.type == BusinessLedgerType.CUSTOMER_PAYMENT && it.linkedSaleId == saleId }
            .sumOf { it.amountMinor }
            .coerceAtMost(sale.totalAmountMinor)
        db.saleDao().update(
            sale.copy(
                paidMinor = paid,
                status = BusinessAnalytics.computeInvoiceStatus(sale.totalAmountMinor, paid)
            )
        )
    }

    private suspend fun recalculatePurchasePaidStatus(purchaseId: Long) {
        val purchase = db.purchaseDao().getById(purchaseId) ?: return
        val paid = db.ledgerDao().getAllOnce()
            .filter { !it.isVoided && it.type == BusinessLedgerType.SUPPLIER_PAYMENT && it.linkedPurchaseId == purchaseId }
            .sumOf { it.amountMinor }
            .coerceAtMost(purchase.totalAmountMinor)
        db.purchaseDao().update(
            purchase.copy(
                paidMinor = paid,
                status = BusinessAnalytics.computeInvoiceStatus(purchase.totalAmountMinor, paid)
            )
        )
    }
}
