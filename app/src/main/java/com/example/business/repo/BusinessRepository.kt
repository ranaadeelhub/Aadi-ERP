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
import com.example.business.db.PurchaseItemEntity
import com.example.business.db.PurchaseUnit
import com.example.business.db.SaleEntity
import com.example.business.db.SaleItemEntity
import com.example.business.db.SaleReturnEntity
import com.example.business.db.SupplierEntity
import com.example.business.db.SupplierPaymentEntity
import com.example.util.MoneyFormat
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class PurchaseItemInput(
    val productName: String,
    val quantity: Double,
    val unit: String = PurchaseUnit.PIECE.labelEn,
    val unitPriceMinor: Long,
)

data class SaleItemInput(
    val productName: String,
    val quantity: Double,
    val unit: String = PurchaseUnit.PIECE.labelEn,
    val unitPriceMinor: Long,
)

class BusinessRepository(private val db: BusinessDatabase) {
    private val seedMutex = Mutex()

    @Volatile
    var activeBusinessId: Long = 1L

    suspend fun ensureSeeded(currencyCode: String = "PKR", businessId: Long = activeBusinessId) = seedMutex.withLock {
        db.withTransaction {
            if (db.profileDao().getProfileByIdOnce(1L) == null) {
                db.profileDao().upsert(BusinessProfileEntity(id = 1L, businessName = "My Business", currency = currencyCode))
            }
            if (businessId != 1L && db.profileDao().getProfileByIdOnce(businessId) == null) {
                db.profileDao().upsert(BusinessProfileEntity(id = businessId, businessName = "Business $businessId", currency = currencyCode))
            }
            val existingCats = db.categoryDao().getAllOnce(businessId)
            if (existingCats.isEmpty()) {
                val seededCats = if (businessId == 1L) {
                    BusinessDefaultSeedData.allDefaultCategories
                } else {
                    BusinessDefaultSeedData.allDefaultCategories.map { it.copy(id = 0L, businessId = businessId) }
                }
                db.categoryDao().insertAll(seededCats)
            } else if (businessId == 1L) {
                // Upsert missing new defaults (e.g. Food, Shopping) and backfill default iconKeys after v1->v2 migration
                val defaultsById = BusinessDefaultSeedData.allDefaultCategories.associateBy { it.id }
                val missing = BusinessDefaultSeedData.allDefaultCategories.filter { def ->
                    existingCats.none { it.id == def.id || (it.name.equals(def.name, ignoreCase = true) && it.type == def.type) }
                }
                if (missing.isNotEmpty()) {
                    db.categoryDao().insertAll(missing)
                }
                existingCats.forEach { cat ->
                    val def = defaultsById[cat.id]
                    if (def != null && (cat.iconKey == "category" || cat.iconKey.isBlank())) {
                        db.categoryDao().update(cat.copy(iconKey = def.iconKey))
                    }
                }
            }
            if (db.accountDao().getAllOnce(businessId).isEmpty()) {
                listOf(
                    BusinessAccountEntity(businessId = businessId, name = "Business Cash", type = BusinessAccountType.CASH),
                    BusinessAccountEntity(businessId = businessId, name = "Business Bank", type = BusinessAccountType.BANK),
                    BusinessAccountEntity(businessId = businessId, name = "Business JazzCash", type = BusinessAccountType.JAZZCASH),
                    BusinessAccountEntity(businessId = businessId, name = "Business Easypaisa", type = BusinessAccountType.EASYPAISA),
                ).forEach { db.accountDao().insert(it) }
            }
        }
    }

    suspend fun createBusinessProfile(name: String, currency: String = "PKR"): BusinessProfileEntity = seedMutex.withLock {
        val cleanedName = name.trim()
        require(cleanedName.isNotEmpty()) { "Business name cannot be empty" }
        db.withTransaction {
            val all = db.profileDao().getAllProfilesOnce()
            require(all.none { it.businessName.equals(cleanedName, ignoreCase = true) }) {
                "A business profile named '$cleanedName' already exists"
            }
            val nextId = ((all.maxOfOrNull { it.id } ?: 1L) + 1L).coerceAtLeast(2L)
            val created = BusinessProfileEntity(
                id = nextId,
                businessName = cleanedName,
                currency = currency,
            )
            db.profileDao().upsert(created)
            db.categoryDao().insertAll(
                BusinessDefaultSeedData.allDefaultCategories.map { it.copy(id = 0L, businessId = nextId) }
            )
            listOf(
                BusinessAccountEntity(businessId = nextId, name = "Business Cash", type = BusinessAccountType.CASH),
                BusinessAccountEntity(businessId = nextId, name = "Business Bank", type = BusinessAccountType.BANK),
                BusinessAccountEntity(businessId = nextId, name = "Business JazzCash", type = BusinessAccountType.JAZZCASH),
                BusinessAccountEntity(businessId = nextId, name = "Business Easypaisa", type = BusinessAccountType.EASYPAISA),
            ).forEach { db.accountDao().insert(it) }
            created
        }
    }

    suspend fun updateBusinessProfileName(name: String, currency: String, businessId: Long = activeBusinessId) {
        val current = db.profileDao().getProfileByIdOnce(businessId) ?: BusinessProfileEntity(id = businessId)
        db.profileDao().upsert(
            current.copy(
                businessName = name.trim().ifBlank { "My Business" },
                currency = currency
            )
        )
    }

    suspend fun saveAccount(account: BusinessAccountEntity): Long = db.withTransaction {
        val bizId = if (account.id == 0L) activeBusinessId else account.businessId
        val normalized = account.copy(businessId = bizId, name = account.name.trim())
        val id = if (normalized.id == 0L) {
            db.accountDao().insert(normalized)
        } else {
            val existing = db.accountDao().getById(normalized.id)
            val preservedOpening = existing?.openingBalanceMinor ?: normalized.openingBalanceMinor
            db.accountDao().update(normalized.copy(openingBalanceMinor = preservedOpening))
            normalized.id
        }
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = bizId,
                entityType = "ACCOUNT",
                entityId = id,
                action = if (account.id == 0L) "CREATE" else "UPDATE",
                summary = "Account saved: ${normalized.name} (${normalized.type.labelEn})",
                newAmountMinor = normalized.openingBalanceMinor
            )
        )
        id
    }

    suspend fun setAccountArchived(id: Long, archived: Boolean) {
        db.accountDao().setArchived(id, archived)
    }

    suspend fun saveCustomer(customer: CustomerEntity): Long = db.withTransaction {
        val bizId = if (customer.id == 0L) activeBusinessId else customer.businessId
        val cleaned = customer.copy(
            businessId = bizId,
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
                businessId = bizId,
                entityType = "CUSTOMER",
                entityId = id,
                action = if (customer.id == 0L) "CREATE" else "UPDATE",
                summary = "Customer: ${cleaned.name}"
            )
        )
        id
    }

    suspend fun saveSupplier(supplier: SupplierEntity): Long = db.withTransaction {
        val bizId = if (supplier.id == 0L) activeBusinessId else supplier.businessId
        val cleaned = supplier.copy(
            businessId = bizId,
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
                businessId = bizId,
                entityType = "SUPPLIER",
                entityId = id,
                action = if (supplier.id == 0L) "CREATE" else "UPDATE",
                summary = "Supplier: ${cleaned.name}"
            )
        )
        id
    }

    suspend fun setCustomerArchived(id: Long, archived: Boolean) {
        db.customerDao().setArchived(id, archived)
    }

    suspend fun setSupplierArchived(id: Long, archived: Boolean) {
        db.supplierDao().setArchived(id, archived)
    }

    suspend fun addCustomCategory(name: String, type: BusinessCategoryType, iconKey: String = "custom"): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Category name cannot be empty" }
        val bizId = activeBusinessId
        return db.categoryDao().insert(
            BusinessCategoryEntity(
                businessId = bizId,
                name = trimmed,
                nameUrdu = trimmed,
                type = type,
                iconKey = iconKey,
                isCustom = true
            )
        )
    }

    suspend fun recordSaleWithItems(
        customerId: Long?,
        customerNameOverride: String?,
        saleDateMillis: Long,
        invoiceNumberInput: String?,
        items: List<SaleItemInput>,
        discountMinor: Long = 0L,
        cogsMinor: Long = 0L,
        paidMinor: Long = 0L,
        accountId: Long? = null,
        paymentMethod: String = "Cash",
        receiptUri: String? = null,
        description: String = "",
        note: String = "",
    ): SaleEntity = db.withTransaction {
        val bizId = activeBusinessId
        require(items.isNotEmpty()) { "At least one product item is required" }
        val normalizedItems = items.mapIndexed { idx, raw ->
            val pName = raw.productName.trim()
            require(pName.isNotEmpty()) { "Product name is required for row ${idx + 1}" }
            require(raw.quantity > 0.0) { "Quantity must be positive for $pName" }
            require(raw.unitPriceMinor >= 0L) { "Price cannot be negative for $pName" }
            val lineTotal = (raw.quantity * raw.unitPriceMinor.toDouble()).roundToLong()
            SaleItemEntity(
                businessId = bizId,
                saleId = 0L,
                productName = pName,
                quantity = raw.quantity,
                unit = raw.unit.trim().ifBlank { PurchaseUnit.PIECE.labelEn },
                unitPriceMinor = raw.unitPriceMinor,
                lineTotalMinor = lineTotal,
                sortOrder = idx,
            )
        }

        val gross = normalizedItems.sumOf { it.lineTotalMinor }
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
            val seq = (db.saleDao().getAllOnce(bizId).size + 1).toString().padStart(4, '0')
            "INV-$ym-$seq"
        }

        val autoDesc = buildSaleItemsSummary(normalizedItems)
        val finalDesc = description.trim().ifBlank { autoDesc.ifBlank { "Sale $invoiceNo" } }
        val firstItem = normalizedItems.first()
        val totalQty = normalizedItems.sumOf { it.quantity }
        val summaryUnitPrice = if (normalizedItems.size == 1) firstItem.unitPriceMinor else gross
        val cleanReceipt = receiptUri?.takeIf { it.isNotBlank() }

        val sale = SaleEntity(
            businessId = bizId,
            invoiceNumber = invoiceNo,
            customerId = customerId,
            customerNameSnapshot = resolvedCustomerName,
            saleDateMillis = saleDateMillis,
            description = finalDesc,
            quantity = totalQty,
            unitPriceMinor = summaryUnitPrice,
            discountMinor = cleanDiscount,
            totalAmountMinor = total,
            cogsMinor = cleanCogs,
            paidMinor = cleanPaid,
            status = BusinessAnalytics.computeInvoiceStatus(total, cleanPaid),
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            receiptUri = cleanReceipt,
            note = note.trim(),
        )
        val saleId = db.saleDao().insert(sale)
        val savedSale = sale.copy(id = saleId)

        db.saleDao().insertItems(normalizedItems.map { it.copy(saleId = saleId) })

        db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
                receiptUri = cleanReceipt,
                reference = invoiceNo,
                paymentMethod = savedSale.paymentMethod,
            )
        )

        if (cleanPaid > 0L) {
            val targetAccId = accountId ?: db.accountDao().getAllOnce(bizId).firstOrNull { !it.isArchived }?.id
            require(targetAccId != null) { "Payment account is required for paid amount" }
            val ledgerId = db.ledgerDao().insert(
                BusinessLedgerEntryEntity(
                    businessId = bizId,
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
                    receiptUri = cleanReceipt,
                    reference = invoiceNo,
                    paymentMethod = savedSale.paymentMethod,
                )
            )
            if (customerId != null) {
                db.partyPaymentDao().insertCustomerPayment(
                    CustomerPaymentEntity(
                        businessId = bizId,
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
                businessId = bizId,
                entityType = "SALE",
                entityId = saleId,
                action = "CREATE",
                summary = "Created $invoiceNo ($resolvedCustomerName): $autoDesc",
                updatedValues = formatSaleAuditSnapshot(resolvedCustomerName, normalizedItems, total, cleanPaid, cleanReceipt != null),
                newAmountMinor = total,
            )
        )
        savedSale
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
        receiptUri: String? = null,
    ): SaleEntity = recordSaleWithItems(
        customerId = customerId,
        customerNameOverride = customerNameOverride,
        saleDateMillis = saleDateMillis,
        invoiceNumberInput = invoiceNumberInput,
        items = listOf(
            SaleItemInput(
                productName = description.trim().ifBlank { "Sold Item" },
                quantity = quantity,
                unit = PurchaseUnit.PIECE.labelEn,
                unitPriceMinor = unitPriceMinor,
            )
        ),
        discountMinor = discountMinor,
        cogsMinor = cogsMinor,
        paidMinor = paidMinor,
        accountId = accountId,
        paymentMethod = paymentMethod,
        receiptUri = receiptUri,
        description = description,
        note = note,
    )

    suspend fun editSaleWithItems(
        saleId: Long,
        customerId: Long?,
        customerNameOverride: String?,
        saleDateMillis: Long,
        items: List<SaleItemInput>,
        discountMinor: Long = 0L,
        paidMinor: Long? = null,
        accountId: Long? = null,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
        editReason: String,
    ): SaleEntity = db.withTransaction {
        val cleanReason = editReason.trim()
        require(cleanReason.length >= 4) { "Edit reason is required (at least 4 characters)" }
        val existing = db.saleDao().getById(saleId) ?: error("Sale not found")
        require(!existing.isVoided) { "Cannot edit a deleted sale. Restore it first." }
        require(items.isNotEmpty()) { "At least one product item is required" }

        val oldItems = db.saleDao().getItemsBySaleOnce(saleId)
        val oldSnapshot = if (oldItems.isNotEmpty()) {
            formatSaleAuditSnapshot(existing.customerNameSnapshot, oldItems, existing.totalAmountMinor, existing.paidMinor, existing.receiptUri != null)
        } else {
            "${existing.customerNameSnapshot} | ${existing.description} | Total: ${MoneyFormat.minorToEditString(existing.totalAmountMinor)} | Paid: ${MoneyFormat.minorToEditString(existing.paidMinor)}"
        }

        val normalizedItems = items.mapIndexed { idx, raw ->
            val pName = raw.productName.trim()
            require(pName.isNotEmpty()) { "Product name is required for row ${idx + 1}" }
            require(raw.quantity > 0.0) { "Quantity must be positive for $pName" }
            require(raw.unitPriceMinor >= 0L) { "Price cannot be negative for $pName" }
            val lineTotal = (raw.quantity * raw.unitPriceMinor.toDouble()).roundToLong()
            SaleItemEntity(
                businessId = existing.businessId,
                saleId = saleId,
                productName = pName,
                quantity = raw.quantity,
                unit = raw.unit.trim().ifBlank { PurchaseUnit.PIECE.labelEn },
                unitPriceMinor = raw.unitPriceMinor,
                lineTotalMinor = lineTotal,
                sortOrder = idx,
            )
        }

        val resolvedCustomerName = if (customerId != null) {
            db.customerDao().getById(customerId)?.name ?: "Customer #$customerId"
        } else {
            customerNameOverride?.trim().orEmpty().ifBlank { "Walk-in Customer" }
        }

        val gross = normalizedItems.sumOf { it.lineTotalMinor }
        val cleanDiscount = discountMinor.coerceIn(0L, gross)
        val newTotal = (gross - cleanDiscount).coerceAtLeast(0L)
        val targetPaid = (paidMinor ?: existing.paidMinor).coerceIn(0L, newTotal)
        val autoDesc = buildSaleItemsSummary(normalizedItems)
        val finalDesc = description.trim().ifBlank { autoDesc.ifBlank { existing.description } }
        val firstItem = normalizedItems.first()
        val totalQty = normalizedItems.sumOf { it.quantity }
        val summaryUnitPrice = if (normalizedItems.size == 1) firstItem.unitPriceMinor else gross
        val cleanReceipt = receiptUri?.takeIf { it.isNotBlank() }

        db.saleDao().deleteItemsBySale(saleId)
        db.saleDao().insertItems(normalizedItems)

        val allLedger = db.ledgerDao().getAllOnce(existing.businessId)
        val invoiceLedger = allLedger.firstOrNull {
            !it.isVoided && it.type == BusinessLedgerType.SALE_INVOICE && it.linkedSaleId == saleId
        }
        if (invoiceLedger != null) {
            db.ledgerDao().update(
                invoiceLedger.copy(
                    timestamp = saleDateMillis,
                    description = "${existing.invoiceNumber} • $finalDesc",
                    partyType = if (customerId != null) BusinessPartyType.CUSTOMER else null,
                    partyId = customerId,
                    partyName = resolvedCustomerName,
                    amountMinor = newTotal,
                    debitMinor = newTotal,
                    receiptUri = cleanReceipt,
                    paymentMethod = paymentMethod.ifBlank { existing.paymentMethod },
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }

        if (paidMinor != null) {
            val activePaymentLedgers = allLedger.filter {
                !it.isVoided && it.type == BusinessLedgerType.CUSTOMER_PAYMENT && it.linkedSaleId == saleId
            }
            val activeCustPayments = db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId)
                .filter { !it.isVoided && it.saleId == saleId }

            if (activePaymentLedgers.size == 1) {
                val le = activePaymentLedgers.first()
                val newAccId = accountId ?: le.accountId
                if (targetPaid == 0L) {
                    db.ledgerDao().update(le.copy(isVoided = true, updatedAt = System.currentTimeMillis()))
                    activeCustPayments.firstOrNull { it.ledgerEntryId == le.id }?.let {
                        db.partyPaymentDao().voidCustomerPayment(it.id)
                    }
                } else {
                    db.ledgerDao().update(
                        le.copy(
                            timestamp = saleDateMillis,
                            partyType = if (customerId != null) BusinessPartyType.CUSTOMER else null,
                            partyId = customerId,
                            partyName = resolvedCustomerName,
                            accountId = newAccId,
                            amountMinor = targetPaid,
                            creditMinor = targetPaid,
                            receiptUri = cleanReceipt,
                            paymentMethod = paymentMethod.ifBlank { le.paymentMethod },
                            updatedAt = System.currentTimeMillis(),
                        )
                    )
                    val matchingCp = activeCustPayments.firstOrNull { it.ledgerEntryId == le.id }
                    if (matchingCp != null) {
                        if (customerId != null) {
                            db.partyPaymentDao().insertCustomerPayment(
                                matchingCp.copy(
                                    customerId = customerId,
                                    accountId = newAccId ?: matchingCp.accountId,
                                    amountMinor = targetPaid,
                                    paymentDateMillis = saleDateMillis,
                                    paymentMethod = paymentMethod.ifBlank { matchingCp.paymentMethod },
                                )
                            )
                        } else {
                            db.partyPaymentDao().voidCustomerPayment(matchingCp.id)
                        }
                    } else if (customerId != null && newAccId != null) {
                        db.partyPaymentDao().insertCustomerPayment(
                            CustomerPaymentEntity(
                                businessId = existing.businessId,
                                customerId = customerId,
                                saleId = saleId,
                                accountId = newAccId,
                                amountMinor = targetPaid,
                                paymentDateMillis = saleDateMillis,
                                paymentMethod = paymentMethod.ifBlank { "Cash" },
                                reference = existing.invoiceNumber,
                                note = "Initial payment on ${existing.invoiceNumber}",
                                ledgerEntryId = le.id,
                            )
                        )
                    }
                }
            } else if (activePaymentLedgers.isEmpty() && targetPaid > 0L) {
                val targetAccId = accountId ?: db.accountDao().getAllOnce(existing.businessId).firstOrNull { !it.isArchived }?.id
                if (targetAccId != null) {
                    val ledgerId = db.ledgerDao().insert(
                        BusinessLedgerEntryEntity(
                            businessId = existing.businessId,
                            timestamp = saleDateMillis,
                            type = BusinessLedgerType.CUSTOMER_PAYMENT,
                            description = "Payment for ${existing.invoiceNumber}",
                            partyType = if (customerId != null) BusinessPartyType.CUSTOMER else null,
                            partyId = customerId,
                            partyName = resolvedCustomerName,
                            accountId = targetAccId,
                            linkedSaleId = saleId,
                            amountMinor = targetPaid,
                            debitMinor = 0L,
                            creditMinor = targetPaid,
                            receiptUri = cleanReceipt,
                            reference = existing.invoiceNumber,
                            paymentMethod = paymentMethod.ifBlank { "Cash" },
                        )
                    )
                    if (customerId != null) {
                        db.partyPaymentDao().insertCustomerPayment(
                            CustomerPaymentEntity(
                                businessId = existing.businessId,
                                customerId = customerId,
                                saleId = saleId,
                                accountId = targetAccId,
                                amountMinor = targetPaid,
                                paymentDateMillis = saleDateMillis,
                                paymentMethod = paymentMethod.ifBlank { "Cash" },
                                reference = existing.invoiceNumber,
                                note = "Payment updated on ${existing.invoiceNumber}",
                                ledgerEntryId = ledgerId,
                            )
                        )
                    }
                }
            }
        }

        val recomputedPaid = db.ledgerDao().getAllOnce(existing.businessId)
            .filter { !it.isVoided && it.type == BusinessLedgerType.CUSTOMER_PAYMENT && it.linkedSaleId == saleId }
            .sumOf { it.amountMinor }
            .coerceAtMost(newTotal)

        val updatedSale = existing.copy(
            customerId = customerId,
            customerNameSnapshot = resolvedCustomerName,
            saleDateMillis = saleDateMillis,
            description = finalDesc,
            quantity = totalQty,
            unitPriceMinor = summaryUnitPrice,
            discountMinor = cleanDiscount,
            totalAmountMinor = newTotal,
            paidMinor = recomputedPaid,
            status = BusinessAnalytics.computeInvoiceStatus(newTotal, recomputedPaid),
            paymentMethod = paymentMethod.ifBlank { existing.paymentMethod },
            receiptUri = cleanReceipt,
            note = note.trim(),
        )
        db.saleDao().update(updatedSale)

        val newSnapshot = formatSaleAuditSnapshot(resolvedCustomerName, normalizedItems, newTotal, recomputedPaid, cleanReceipt != null)
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "SALE",
                entityId = saleId,
                action = "EDIT",
                summary = "Edited ${existing.invoiceNumber} ($resolvedCustomerName)",
                reason = cleanReason,
                previousValues = oldSnapshot,
                updatedValues = newSnapshot,
                previousAmountMinor = existing.totalAmountMinor,
                newAmountMinor = newTotal,
            )
        )
        updatedSale
    }

    suspend fun deleteSale(saleId: Long, reason: String) = db.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 4) { "Deletion reason must be at least 4 characters" }
        val existing = db.saleDao().getById(saleId) ?: error("Sale not found")
        if (existing.isVoided) return@withTransaction

        val items = db.saleDao().getItemsBySaleOnce(saleId)
        val oldSnapshot = if (items.isNotEmpty()) {
            formatSaleAuditSnapshot(existing.customerNameSnapshot, items, existing.totalAmountMinor, existing.paidMinor, existing.receiptUri != null)
        } else {
            "${existing.customerNameSnapshot} | ${existing.description} | Total: ${MoneyFormat.minorToEditString(existing.totalAmountMinor)}"
        }

        db.saleDao().update(existing.copy(isVoided = true))

        val now = System.currentTimeMillis()
        db.ledgerDao().getAllOnce(existing.businessId)
            .filter { !it.isVoided && it.linkedSaleId == saleId && (it.type == BusinessLedgerType.SALE_INVOICE || it.type == BusinessLedgerType.CUSTOMER_PAYMENT) }
            .forEach { entry ->
                val marker = if (entry.type == BusinessLedgerType.SALE_INVOICE) " [VOID: $cleanReason]" else " [VOID: Sale deleted]"
                db.ledgerDao().update(entry.copy(isVoided = true, description = "${entry.description}$marker", updatedAt = now))
            }
        db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId)
            .filter { !it.isVoided && it.saleId == saleId }
            .forEach { db.partyPaymentDao().voidCustomerPayment(it.id) }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "SALE",
                entityId = saleId,
                action = "DELETE",
                summary = "Deleted ${existing.invoiceNumber} (${existing.customerNameSnapshot})",
                reason = cleanReason,
                previousValues = oldSnapshot,
                updatedValues = "Moved to recoverable audit history",
                previousAmountMinor = existing.totalAmountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    suspend fun restoreDeletedSale(saleId: Long, reason: String = "Restored from Audit History") = db.withTransaction {
        val existing = db.saleDao().getById(saleId) ?: error("Sale not found")
        if (!existing.isVoided) return@withTransaction

        db.saleDao().update(existing.copy(isVoided = false))

        val now = System.currentTimeMillis()
        val allLedger = db.ledgerDao().getAllOnce(existing.businessId)
        val restoredLedgerIds = mutableSetOf<Long>()
        allLedger.filter { it.isVoided && it.linkedSaleId == saleId && (it.type == BusinessLedgerType.SALE_INVOICE || it.type == BusinessLedgerType.CUSTOMER_PAYMENT) }
            .forEach { entry ->
                val strippedDesc = entry.description
                    .replace(Regex("""\s*\[VOID: [^\]]*\]$"""), "")
                    .trim()
                db.ledgerDao().update(entry.copy(isVoided = false, description = strippedDesc, updatedAt = now))
                restoredLedgerIds.add(entry.id)
            }

        db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId)
            .filter { it.isVoided && it.saleId == saleId && (it.ledgerEntryId in restoredLedgerIds || it.ledgerEntryId == 0L) }
            .forEach { pay ->
                db.partyPaymentDao().insertCustomerPayment(pay.copy(isVoided = false))
            }

        recalculateSalePaidStatus(saleId)

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "SALE",
                entityId = saleId,
                action = "RESTORE",
                summary = "Restored ${existing.invoiceNumber} (${existing.customerNameSnapshot})",
                reason = reason.trim().ifBlank { "Restored from Audit History" },
                previousValues = "Deleted",
                updatedValues = "Active (${MoneyFormat.minorToEditString(existing.totalAmountMinor)})",
                previousAmountMinor = 0L,
                newAmountMinor = existing.totalAmountMinor,
            )
        )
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

        val bizId = customer.businessId
        val ledgerId = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
            businessId = bizId,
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
                businessId = bizId,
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
        val bizId = sale.businessId
        val existingReturns = db.saleDao().getAllReturnsOnce(bizId).filter { it.saleId == saleId }.sumOf { it.amountMinor }
        val maxReturnable = (sale.totalAmountMinor - existingReturns).coerceAtLeast(0L)
        require(returnAmountMinor <= maxReturnable) { "Return exceeds remaining returnable invoice value" }

        val cleanRefund = refundMinor.coerceIn(0L, returnAmountMinor)
        if (cleanRefund > 0L) {
            require(accountId != null) { "Account required when cash refund is issued" }
        }

        val ret = SaleReturnEntity(
            businessId = bizId,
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
                businessId = bizId,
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
                businessId = bizId,
                entityType = "SALE_RETURN",
                entityId = retId,
                action = "CREATE",
                summary = "Return on ${sale.invoiceNumber}: credit=$returnAmountMinor, cashRefund=$cleanRefund",
                newAmountMinor = returnAmountMinor,
            )
        )
        ret.copy(id = retId)
    }

    suspend fun recordPurchaseWithItems(
        supplierId: Long,
        purchaseDateMillis: Long,
        invoiceNumberInput: String?,
        items: List<PurchaseItemInput>,
        additionalExpenseMinor: Long = 0L,
        paidMinor: Long = 0L,
        accountId: Long? = null,
        paymentMethod: String = "Cash",
        receiptUri: String? = null,
        description: String = "",
        note: String = "",
    ): PurchaseEntity = db.withTransaction {
        val supplier = db.supplierDao().getById(supplierId) ?: error("Supplier not found")
        val bizId = supplier.businessId
        require(items.isNotEmpty()) { "At least one product item is required" }
        val normalizedItems = items.mapIndexed { idx, raw ->
            val pName = raw.productName.trim()
            require(pName.isNotEmpty()) { "Product name is required for row ${idx + 1}" }
            require(raw.quantity > 0.0) { "Quantity must be positive for $pName" }
            require(raw.unitPriceMinor >= 0L) { "Price cannot be negative for $pName" }
            val lineTotal = (raw.quantity * raw.unitPriceMinor.toDouble()).roundToLong()
            PurchaseItemEntity(
                businessId = bizId,
                purchaseId = 0L,
                productName = pName,
                quantity = raw.quantity,
                unit = raw.unit.trim().ifBlank { PurchaseUnit.PIECE.labelEn },
                unitPriceMinor = raw.unitPriceMinor,
                lineTotalMinor = lineTotal,
                sortOrder = idx,
            )
        }

        val goodsCost = normalizedItems.sumOf { it.lineTotalMinor }
        val extra = additionalExpenseMinor.coerceAtLeast(0L)
        val total = goodsCost + extra
        val cleanPaid = paidMinor.coerceIn(0L, total)

        val invoiceNo = invoiceNumberInput?.trim().orEmpty().ifBlank {
            val ym = SimpleDateFormat("yyyyMM", Locale.US).format(Date(purchaseDateMillis))
            val seq = (db.purchaseDao().getAllOnce(bizId).size + 1).toString().padStart(4, '0')
            "PUR-$ym-$seq"
        }

        val autoDesc = buildItemsSummary(normalizedItems)
        val finalDesc = description.trim().ifBlank { autoDesc.ifBlank { "Purchase $invoiceNo" } }
        val firstItem = normalizedItems.first()
        val totalQty = normalizedItems.sumOf { it.quantity }
        val avgUnitCost = if (normalizedItems.size == 1) firstItem.unitPriceMinor else goodsCost

        val purchase = PurchaseEntity(
            businessId = bizId,
            invoiceNumber = invoiceNo,
            supplierId = supplierId,
            supplierNameSnapshot = supplier.name,
            purchaseDateMillis = purchaseDateMillis,
            description = finalDesc,
            quantity = totalQty,
            unitCostMinor = avgUnitCost,
            additionalExpenseMinor = extra,
            totalAmountMinor = total,
            paidMinor = cleanPaid,
            status = BusinessAnalytics.computeInvoiceStatus(total, cleanPaid),
            paymentMethod = paymentMethod.ifBlank { "Cash" },
            receiptUri = receiptUri?.takeIf { it.isNotBlank() },
            note = note.trim(),
        )
        val purchaseId = db.purchaseDao().insert(purchase)
        val savedPurchase = purchase.copy(id = purchaseId)

        db.purchaseDao().insertItems(normalizedItems.map { it.copy(purchaseId = purchaseId) })

        db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
                timestamp = purchaseDateMillis,
                type = BusinessLedgerType.PURCHASE_INVOICE,
                description = "$invoiceNo • $finalDesc",
                partyType = BusinessPartyType.SUPPLIER,
                partyId = supplierId,
                partyName = supplier.name,
                accountId = null,
                linkedPurchaseId = purchaseId,
                amountMinor = total,
                debitMinor = total,
                creditMinor = 0L,
                receiptUri = savedPurchase.receiptUri,
                reference = invoiceNo,
                paymentMethod = savedPurchase.paymentMethod,
            )
        )

        if (cleanPaid > 0L) {
            val srcAccId = accountId ?: db.accountDao().getAllOnce(bizId).firstOrNull { !it.isArchived }?.id
            require(srcAccId != null) { "Payment account is required for paid amount" }
            val ledgerId = db.ledgerDao().insert(
                BusinessLedgerEntryEntity(
                    businessId = bizId,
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
                    receiptUri = savedPurchase.receiptUri,
                    reference = invoiceNo,
                    paymentMethod = savedPurchase.paymentMethod,
                )
            )
            db.partyPaymentDao().insertSupplierPayment(
                SupplierPaymentEntity(
                    businessId = bizId,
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
                businessId = bizId,
                entityType = "PURCHASE",
                entityId = purchaseId,
                action = "CREATE",
                summary = "Created $invoiceNo (${supplier.name}): $autoDesc",
                updatedValues = formatPurchaseAuditSnapshot(supplier.name, normalizedItems, total, cleanPaid, savedPurchase.receiptUri != null),
                newAmountMinor = total,
            )
        )
        savedPurchase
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
        receiptUri: String? = null,
    ): PurchaseEntity = recordPurchaseWithItems(
        supplierId = supplierId,
        purchaseDateMillis = purchaseDateMillis,
        invoiceNumberInput = invoiceNumberInput,
        items = listOf(
            PurchaseItemInput(
                productName = description.trim().ifBlank { "Purchased Item" },
                quantity = quantity,
                unit = PurchaseUnit.PIECE.labelEn,
                unitPriceMinor = unitCostMinor,
            )
        ),
        additionalExpenseMinor = additionalExpenseMinor,
        paidMinor = paidMinor,
        accountId = accountId,
        paymentMethod = paymentMethod,
        receiptUri = receiptUri,
        description = description,
        note = note,
    )

    suspend fun editPurchaseWithItems(
        purchaseId: Long,
        supplierId: Long,
        purchaseDateMillis: Long,
        items: List<PurchaseItemInput>,
        additionalExpenseMinor: Long = 0L,
        paidMinor: Long? = null,
        accountId: Long? = null,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
        editReason: String,
    ): PurchaseEntity = db.withTransaction {
        val cleanReason = editReason.trim()
        require(cleanReason.length >= 4) { "Edit reason is required (at least 4 characters)" }
        val existing = db.purchaseDao().getById(purchaseId) ?: error("Purchase not found")
        require(!existing.isVoided) { "Cannot edit a deleted purchase. Restore it first." }
        require(items.isNotEmpty()) { "At least one product item is required" }

        val oldItems = db.purchaseDao().getItemsByPurchaseOnce(purchaseId)
        val oldSnapshot = if (oldItems.isNotEmpty()) {
            formatPurchaseAuditSnapshot(existing.supplierNameSnapshot, oldItems, existing.totalAmountMinor, existing.paidMinor, existing.receiptUri != null)
        } else {
            "${existing.supplierNameSnapshot} | ${existing.description} | Total: ${MoneyFormat.minorToEditString(existing.totalAmountMinor)} | Paid: ${MoneyFormat.minorToEditString(existing.paidMinor)}"
        }

        val normalizedItems = items.mapIndexed { idx, raw ->
            val pName = raw.productName.trim()
            require(pName.isNotEmpty()) { "Product name is required for row ${idx + 1}" }
            require(raw.quantity > 0.0) { "Quantity must be positive for $pName" }
            require(raw.unitPriceMinor >= 0L) { "Price cannot be negative for $pName" }
            val lineTotal = (raw.quantity * raw.unitPriceMinor.toDouble()).roundToLong()
            PurchaseItemEntity(
                businessId = existing.businessId,
                purchaseId = purchaseId,
                productName = pName,
                quantity = raw.quantity,
                unit = raw.unit.trim().ifBlank { PurchaseUnit.PIECE.labelEn },
                unitPriceMinor = raw.unitPriceMinor,
                lineTotalMinor = lineTotal,
                sortOrder = idx,
            )
        }

        val supplier = db.supplierDao().getById(supplierId) ?: error("Supplier not found")
        val goodsCost = normalizedItems.sumOf { it.lineTotalMinor }
        val extra = additionalExpenseMinor.coerceAtLeast(0L)
        val newTotal = goodsCost + extra
        val targetPaid = (paidMinor ?: existing.paidMinor).coerceIn(0L, newTotal)
        val autoDesc = buildItemsSummary(normalizedItems)
        val finalDesc = description.trim().ifBlank { autoDesc.ifBlank { existing.description } }
        val firstItem = normalizedItems.first()
        val totalQty = normalizedItems.sumOf { it.quantity }
        val avgUnitCost = if (normalizedItems.size == 1) firstItem.unitPriceMinor else goodsCost
        val cleanReceipt = receiptUri?.takeIf { it.isNotBlank() }

        db.purchaseDao().deleteItemsByPurchase(purchaseId)
        db.purchaseDao().insertItems(normalizedItems)

        // Update linked accrual PURCHASE_INVOICE ledger entry
        val allLedger = db.ledgerDao().getAllOnce(existing.businessId)
        val invoiceLedger = allLedger.firstOrNull { !it.isVoided && it.type == BusinessLedgerType.PURCHASE_INVOICE && it.linkedPurchaseId == purchaseId }
        if (invoiceLedger != null) {
            db.ledgerDao().update(
                invoiceLedger.copy(
                    timestamp = purchaseDateMillis,
                    description = "${existing.invoiceNumber} • $finalDesc",
                    partyId = supplierId,
                    partyName = supplier.name,
                    amountMinor = newTotal,
                    debitMinor = newTotal,
                    receiptUri = cleanReceipt,
                    paymentMethod = paymentMethod.ifBlank { existing.paymentMethod },
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }

        // Synchronize initial / single linked payment if caller supplied paidMinor
        if (paidMinor != null) {
            val activePayments = db.partyPaymentDao().getAllSupplierPaymentsOnce(existing.businessId)
                .filter { !it.isVoided && it.purchaseId == purchaseId }
            if (activePayments.size == 1) {
                val p = activePayments.first()
                val newAccId = accountId ?: p.accountId
                if (targetPaid == 0L) {
                    db.partyPaymentDao().voidSupplierPayment(p.id)
                    db.ledgerDao().getById(p.ledgerEntryId)?.let { le ->
                        db.ledgerDao().update(le.copy(isVoided = true, updatedAt = System.currentTimeMillis()))
                    }
                } else {
                    db.partyPaymentDao().insertSupplierPayment(
                        p.copy(
                            supplierId = supplierId,
                            accountId = newAccId,
                            amountMinor = targetPaid,
                            paymentDateMillis = purchaseDateMillis,
                            paymentMethod = paymentMethod.ifBlank { p.paymentMethod },
                        )
                    )
                    db.ledgerDao().getById(p.ledgerEntryId)?.let { le ->
                        db.ledgerDao().update(
                            le.copy(
                                timestamp = purchaseDateMillis,
                                partyId = supplierId,
                                partyName = supplier.name,
                                accountId = newAccId,
                                amountMinor = targetPaid,
                                debitMinor = targetPaid,
                                receiptUri = cleanReceipt,
                                paymentMethod = paymentMethod.ifBlank { le.paymentMethod },
                                updatedAt = System.currentTimeMillis(),
                            )
                        )
                    }
                }
            } else if (activePayments.isEmpty() && targetPaid > 0L) {
                val srcAccId = accountId ?: db.accountDao().getAllOnce(existing.businessId).firstOrNull { !it.isArchived }?.id
                if (srcAccId != null) {
                    val ledgerId = db.ledgerDao().insert(
                        BusinessLedgerEntryEntity(
                            businessId = existing.businessId,
                            timestamp = purchaseDateMillis,
                            type = BusinessLedgerType.SUPPLIER_PAYMENT,
                            description = "Payment for ${existing.invoiceNumber}",
                            partyType = BusinessPartyType.SUPPLIER,
                            partyId = supplierId,
                            partyName = supplier.name,
                            accountId = srcAccId,
                            linkedPurchaseId = purchaseId,
                            amountMinor = targetPaid,
                            debitMinor = targetPaid,
                            creditMinor = 0L,
                            receiptUri = cleanReceipt,
                            reference = existing.invoiceNumber,
                            paymentMethod = paymentMethod.ifBlank { "Cash" },
                        )
                    )
                    db.partyPaymentDao().insertSupplierPayment(
                        SupplierPaymentEntity(
                            businessId = existing.businessId,
                            supplierId = supplierId,
                            purchaseId = purchaseId,
                            accountId = srcAccId,
                            amountMinor = targetPaid,
                            paymentDateMillis = purchaseDateMillis,
                            paymentMethod = paymentMethod.ifBlank { "Cash" },
                            reference = existing.invoiceNumber,
                            note = "Payment updated on ${existing.invoiceNumber}",
                            ledgerEntryId = ledgerId,
                        )
                    )
                }
            }
        }

        val recomputedPaid = db.ledgerDao().getAllOnce(existing.businessId)
            .filter { !it.isVoided && it.type == BusinessLedgerType.SUPPLIER_PAYMENT && it.linkedPurchaseId == purchaseId }
            .sumOf { it.amountMinor }
            .coerceAtMost(newTotal)

        val updatedPurchase = existing.copy(
            supplierId = supplierId,
            supplierNameSnapshot = supplier.name,
            purchaseDateMillis = purchaseDateMillis,
            description = finalDesc,
            quantity = totalQty,
            unitCostMinor = avgUnitCost,
            additionalExpenseMinor = extra,
            totalAmountMinor = newTotal,
            paidMinor = recomputedPaid,
            status = BusinessAnalytics.computeInvoiceStatus(newTotal, recomputedPaid),
            paymentMethod = paymentMethod.ifBlank { existing.paymentMethod },
            receiptUri = cleanReceipt,
            note = note.trim(),
        )
        db.purchaseDao().update(updatedPurchase)

        val newSnapshot = formatPurchaseAuditSnapshot(supplier.name, normalizedItems, newTotal, recomputedPaid, cleanReceipt != null)
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "PURCHASE",
                entityId = purchaseId,
                action = "EDIT",
                summary = "Edited ${existing.invoiceNumber} (${supplier.name})",
                reason = cleanReason,
                previousValues = oldSnapshot,
                updatedValues = newSnapshot,
                previousAmountMinor = existing.totalAmountMinor,
                newAmountMinor = newTotal,
            )
        )
        updatedPurchase
    }

    suspend fun deletePurchase(purchaseId: Long, reason: String) = db.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 4) { "Deletion reason must be at least 4 characters" }
        val existing = db.purchaseDao().getById(purchaseId) ?: error("Purchase not found")
        if (existing.isVoided) return@withTransaction

        val items = db.purchaseDao().getItemsByPurchaseOnce(purchaseId)
        val oldSnapshot = if (items.isNotEmpty()) {
            formatPurchaseAuditSnapshot(existing.supplierNameSnapshot, items, existing.totalAmountMinor, existing.paidMinor, existing.receiptUri != null)
        } else {
            "${existing.supplierNameSnapshot} | ${existing.description} | Total: ${MoneyFormat.minorToEditString(existing.totalAmountMinor)}"
        }

        db.purchaseDao().update(existing.copy(isVoided = true))

        val now = System.currentTimeMillis()
        db.ledgerDao().getAllOnce(existing.businessId)
            .filter { !it.isVoided && it.linkedPurchaseId == purchaseId && (it.type == BusinessLedgerType.PURCHASE_INVOICE || it.type == BusinessLedgerType.SUPPLIER_PAYMENT) }
            .forEach { entry ->
                val marker = if (entry.type == BusinessLedgerType.PURCHASE_INVOICE) " [VOID: $cleanReason]" else " [VOID: Purchase deleted]"
                db.ledgerDao().update(entry.copy(isVoided = true, description = "${entry.description}$marker", updatedAt = now))
            }
        db.partyPaymentDao().getAllSupplierPaymentsOnce(existing.businessId)
            .filter { !it.isVoided && it.purchaseId == purchaseId }
            .forEach { db.partyPaymentDao().voidSupplierPayment(it.id) }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "PURCHASE",
                entityId = purchaseId,
                action = "DELETE",
                summary = "Deleted ${existing.invoiceNumber} (${existing.supplierNameSnapshot})",
                reason = cleanReason,
                previousValues = oldSnapshot,
                updatedValues = "Moved to recoverable audit history",
                previousAmountMinor = existing.totalAmountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    suspend fun restoreDeletedPurchase(purchaseId: Long, reason: String = "Restored from Audit History") = db.withTransaction {
        val existing = db.purchaseDao().getById(purchaseId) ?: error("Purchase not found")
        if (!existing.isVoided) return@withTransaction

        db.purchaseDao().update(existing.copy(isVoided = false))

        val now = System.currentTimeMillis()
        val allLedger = db.ledgerDao().getAllOnce(existing.businessId)
        val restoredLedgerIds = mutableSetOf<Long>()
        allLedger.filter { it.isVoided && it.linkedPurchaseId == purchaseId && (it.type == BusinessLedgerType.PURCHASE_INVOICE || it.type == BusinessLedgerType.SUPPLIER_PAYMENT) }
            .forEach { entry ->
                val strippedDesc = entry.description
                    .replace(Regex("""\s*\[VOID: [^\]]*\]$"""), "")
                    .trim()
                db.ledgerDao().update(entry.copy(isVoided = false, description = strippedDesc, updatedAt = now))
                restoredLedgerIds.add(entry.id)
            }

        db.partyPaymentDao().getAllSupplierPaymentsOnce(existing.businessId)
            .filter { it.isVoided && it.purchaseId == purchaseId && (it.ledgerEntryId in restoredLedgerIds || it.ledgerEntryId == 0L) }
            .forEach { pay ->
                db.partyPaymentDao().insertSupplierPayment(pay.copy(isVoided = false))
            }

        recalculatePurchasePaidStatus(purchaseId)

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "PURCHASE",
                entityId = purchaseId,
                action = "RESTORE",
                summary = "Restored ${existing.invoiceNumber} (${existing.supplierNameSnapshot})",
                reason = reason.trim().ifBlank { "Restored from Audit History" },
                previousValues = "Deleted",
                updatedValues = "Active (${MoneyFormat.minorToEditString(existing.totalAmountMinor)})",
                previousAmountMinor = 0L,
                newAmountMinor = existing.totalAmountMinor,
            )
        )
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

        val bizId = supplier.businessId
        val ledgerId = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
            businessId = bizId,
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
                businessId = bizId,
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
        val bizId = activeBusinessId
        val desc = description.trim().ifBlank { "Business Expense" }
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
                businessId = bizId,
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
        val bizId = activeBusinessId
        val desc = description.trim().ifBlank { "Other Business Income" }
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
                businessId = bizId,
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
        val srcAcc = db.accountDao().getById(fromAccountId)
        val bizId = srcAcc?.businessId ?: activeBusinessId
        val src = srcAcc?.name ?: "Account #$fromAccountId"
        val dst = db.accountDao().getById(toAccountId)?.name ?: "Account #$toAccountId"
        val desc = reason.trim().ifBlank { "Transfer $src -> $dst" }
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
                businessId = bizId,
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
        val acc = db.accountDao().getById(accountId)
        val bizId = acc?.businessId ?: activeBusinessId
        val accName = acc?.name ?: "Account #$accountId"
        val id = db.ledgerDao().insert(
            BusinessLedgerEntryEntity(
                businessId = bizId,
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
                businessId = bizId,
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
     * Audited editing of ledger entries (expenses, income, payments, transfers, adjustments).
     */
    suspend fun editLedgerEntry(
        entryId: Long,
        newDescription: String,
        newAmountMinor: Long,
        newTimestamp: Long,
        editReason: String,
        newCategoryId: Long? = null,
        newAccountId: Long? = null,
        newReceiptUri: String? = null,
        updateReceiptUri: Boolean = false,
    ) = db.withTransaction {
        val existing = db.ledgerDao().getById(entryId) ?: error("Entry not found")
        require(!existing.isVoided) { "Cannot edit a voided entry" }
        require(newDescription.isNotBlank()) { "Description required" }
        val cleanReason = editReason.trim()
        require(cleanReason.length >= 3) { "Edit reason is required" }
        if (existing.type != BusinessLedgerType.BALANCE_ADJUSTMENT) {
            require(newAmountMinor > 0L) { "Amount must be positive" }
        }

        val resolvedCategoryId = newCategoryId ?: existing.categoryId
        val resolvedAccountId = newAccountId ?: existing.accountId
        val resolvedReceipt = if (updateReceiptUri) newReceiptUri?.takeIf { it.isNotBlank() } else existing.receiptUri

        val updated = when (existing.type) {
            BusinessLedgerType.CUSTOMER_PAYMENT,
            BusinessLedgerType.OTHER_INCOME -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                creditMinor = newAmountMinor,
                timestamp = newTimestamp,
                categoryId = resolvedCategoryId,
                accountId = resolvedAccountId,
                receiptUri = resolvedReceipt,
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
                categoryId = resolvedCategoryId,
                accountId = resolvedAccountId,
                receiptUri = resolvedReceipt,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.ACCOUNT_TRANSFER -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                debitMinor = newAmountMinor,
                creditMinor = newAmountMinor,
                timestamp = newTimestamp,
                accountId = resolvedAccountId,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.BALANCE_ADJUSTMENT -> existing.copy(
                description = newDescription.trim(),
                amountMinor = newAmountMinor,
                debitMinor = if (newAmountMinor < 0L) -newAmountMinor else 0L,
                creditMinor = if (newAmountMinor > 0L) newAmountMinor else 0L,
                timestamp = newTimestamp,
                accountId = resolvedAccountId,
                updatedAt = System.currentTimeMillis(),
            )
            BusinessLedgerType.SALE_RETURN -> existing.copy(
                description = newDescription.trim(),
                timestamp = newTimestamp,
                updatedAt = System.currentTimeMillis(),
            )
        }
        db.ledgerDao().update(updated)

        if (existing.type == BusinessLedgerType.CUSTOMER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllCustomerPaymentsOnce().firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().insertCustomerPayment(
                    pay.copy(
                        accountId = resolvedAccountId ?: pay.accountId,
                        amountMinor = newAmountMinor,
                        paymentDateMillis = newTimestamp,
                        note = newDescription.trim(),
                    )
                )
                pay.saleId?.let { recalculateSalePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SUPPLIER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllSupplierPaymentsOnce().firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().insertSupplierPayment(
                    pay.copy(
                        accountId = resolvedAccountId ?: pay.accountId,
                        amountMinor = newAmountMinor,
                        paymentDateMillis = newTimestamp,
                        note = newDescription.trim(),
                    )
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

        val prevSnapshot = "${existing.description} • Amount: ${MoneyFormat.minorToEditString(existing.amountMinor)}"
        val newSnapshot = "${newDescription.trim()} • Amount: ${MoneyFormat.minorToEditString(newAmountMinor)}"
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = existing.type.name,
                entityId = entryId,
                action = "EDIT",
                summary = "Edited ${existing.type.labelEn} #$entryId",
                reason = cleanReason,
                previousValues = prevSnapshot,
                updatedValues = newSnapshot,
                previousAmountMinor = existing.amountMinor,
                newAmountMinor = newAmountMinor,
            )
        )
    }

    /**
     * Prevents silent deletion: requires explicit reason and marks entry voided with audit log rather than erasing rows.
     */
    suspend fun voidLedgerEntry(entryId: Long, reason: String) = db.withTransaction {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 4) { "Deletion reason must be at least 4 characters" }
        val existing = db.ledgerDao().getById(entryId) ?: error("Entry not found")
        if (existing.isVoided) return@withTransaction

        if (existing.type == BusinessLedgerType.PURCHASE_INVOICE && existing.linkedPurchaseId != null) {
            deletePurchase(existing.linkedPurchaseId, cleanReason)
            return@withTransaction
        }
        if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            deleteSale(existing.linkedSaleId, cleanReason)
            return@withTransaction
        }

        val prevSnapshot = "${existing.description} • Amount: ${MoneyFormat.minorToEditString(existing.amountMinor)}"

        db.ledgerDao().update(
            existing.copy(
                isVoided = true,
                description = "${existing.description} [VOID: $cleanReason]",
                updatedAt = System.currentTimeMillis()
            )
        )

        if (existing.type == BusinessLedgerType.CUSTOMER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId).firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().voidCustomerPayment(pay.id)
                pay.saleId?.let { recalculateSalePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SUPPLIER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllSupplierPaymentsOnce(existing.businessId).firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().voidSupplierPayment(pay.id)
                pay.purchaseId?.let { recalculatePurchasePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            db.saleDao().getById(existing.linkedSaleId)?.let { s ->
                db.saleDao().update(s.copy(isVoided = true))
            }
            db.ledgerDao().getAllOnce(existing.businessId)
                .filter { !it.isVoided && it.type == BusinessLedgerType.CUSTOMER_PAYMENT && it.linkedSaleId == existing.linkedSaleId }
                .forEach { payEntry ->
                    db.ledgerDao().update(payEntry.copy(isVoided = true, description = "${payEntry.description} [VOID: Invoice voided]", updatedAt = System.currentTimeMillis()))
                }
            db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId)
                .filter { !it.isVoided && it.saleId == existing.linkedSaleId }
                .forEach { db.partyPaymentDao().voidCustomerPayment(it.id) }
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = existing.type.name,
                entityId = entryId,
                action = "DELETE",
                summary = "Deleted ${existing.type.labelEn} #$entryId",
                reason = cleanReason,
                previousValues = prevSnapshot,
                updatedValues = "Moved to recoverable audit history",
                previousAmountMinor = existing.amountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    suspend fun restoreVoidedLedgerEntry(entryId: Long, reason: String = "Restored from Audit History") = db.withTransaction {
        val existing = db.ledgerDao().getById(entryId) ?: error("Entry not found")
        if (!existing.isVoided) return@withTransaction

        if (existing.type == BusinessLedgerType.PURCHASE_INVOICE && existing.linkedPurchaseId != null) {
            restoreDeletedPurchase(existing.linkedPurchaseId, reason)
            return@withTransaction
        }
        if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            restoreDeletedSale(existing.linkedSaleId, reason)
            return@withTransaction
        }

        val cleanDesc = existing.description.replace(Regex("""\s*\[VOID: [^\]]*\]$"""), "").trim()
        db.ledgerDao().update(existing.copy(isVoided = false, description = cleanDesc, updatedAt = System.currentTimeMillis()))

        if (existing.type == BusinessLedgerType.CUSTOMER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId).firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().insertCustomerPayment(pay.copy(isVoided = false))
                pay.saleId?.let { recalculateSalePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SUPPLIER_PAYMENT) {
            val pay = db.partyPaymentDao().getAllSupplierPaymentsOnce(existing.businessId).firstOrNull { it.ledgerEntryId == entryId }
            if (pay != null) {
                db.partyPaymentDao().insertSupplierPayment(pay.copy(isVoided = false))
                pay.purchaseId?.let { recalculatePurchasePaidStatus(it) }
            }
        } else if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            db.saleDao().getById(existing.linkedSaleId)?.let { s ->
                db.saleDao().update(s.copy(isVoided = false))
            }
            db.ledgerDao().getAllOnce(existing.businessId)
                .filter { it.isVoided && it.type == BusinessLedgerType.CUSTOMER_PAYMENT && it.linkedSaleId == existing.linkedSaleId }
                .forEach { payEntry ->
                    db.ledgerDao().update(
                        payEntry.copy(
                            isVoided = false,
                            description = payEntry.description.replace(Regex("""\s*\[VOID: [^\]]*\]$"""), "").trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            db.partyPaymentDao().getAllCustomerPaymentsOnce(existing.businessId)
                .filter { it.isVoided && it.saleId == existing.linkedSaleId }
                .forEach { db.partyPaymentDao().insertCustomerPayment(it.copy(isVoided = false)) }
            recalculateSalePaidStatus(existing.linkedSaleId)
        }

        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = existing.type.name,
                entityId = entryId,
                action = "RESTORE",
                summary = "Restored ${existing.type.labelEn} #$entryId",
                reason = reason.trim().ifBlank { "Restored from Audit History" },
                previousValues = "Deleted",
                updatedValues = "$cleanDesc • Amount: ${MoneyFormat.minorToEditString(existing.amountMinor)}",
                previousAmountMinor = 0L,
                newAmountMinor = existing.amountMinor,
            )
        )
    }

    suspend fun purgeVoidedSale(saleId: Long) = db.withTransaction {
        val existing = db.saleDao().getById(saleId) ?: return@withTransaction
        require(existing.isVoided) { "Only voided/trashed sales can be permanently deleted." }
        db.partyPaymentDao().deleteCustomerPaymentsBySale(saleId)
        db.saleDao().deleteReturnsBySale(saleId)
        db.saleDao().deleteItemsBySale(saleId)
        db.ledgerDao().deleteVoidedBySaleId(saleId)
        db.saleDao().deleteVoidedById(saleId)
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "SALE",
                entityId = saleId,
                action = "PURGE",
                summary = "Permanently deleted sale ${existing.invoiceNumber}",
                reason = "Deleted from Trash Folder",
                previousAmountMinor = existing.totalAmountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    suspend fun purgeVoidedPurchase(purchaseId: Long) = db.withTransaction {
        val existing = db.purchaseDao().getById(purchaseId) ?: return@withTransaction
        require(existing.isVoided) { "Only voided/trashed purchases can be permanently deleted." }
        db.partyPaymentDao().deleteSupplierPaymentsByPurchase(purchaseId)
        db.purchaseDao().deleteItemsByPurchase(purchaseId)
        db.ledgerDao().deleteVoidedByPurchaseId(purchaseId)
        db.purchaseDao().deleteVoidedById(purchaseId)
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = "PURCHASE",
                entityId = purchaseId,
                action = "PURGE",
                summary = "Permanently deleted purchase ${existing.invoiceNumber}",
                reason = "Deleted from Trash Folder",
                previousAmountMinor = existing.totalAmountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    suspend fun purgeVoidedLedgerEntry(entryId: Long) = db.withTransaction {
        val existing = db.ledgerDao().getById(entryId) ?: return@withTransaction
        require(existing.isVoided) { "Only voided/trashed entries can be permanently deleted." }
        if (existing.type == BusinessLedgerType.PURCHASE_INVOICE && existing.linkedPurchaseId != null) {
            purgeVoidedPurchase(existing.linkedPurchaseId)
            return@withTransaction
        }
        if (existing.type == BusinessLedgerType.SALE_INVOICE && existing.linkedSaleId != null) {
            purgeVoidedSale(existing.linkedSaleId)
            return@withTransaction
        }
        db.partyPaymentDao().deleteCustomerPaymentsByLedgerEntry(entryId)
        db.partyPaymentDao().deleteSupplierPaymentsByLedgerEntry(entryId)
        db.ledgerDao().deleteVoidedById(entryId)
        db.ledgerDao().insertAudit(
            BusinessAuditLogEntity(
                businessId = existing.businessId,
                entityType = existing.type.name,
                entityId = entryId,
                action = "PURGE",
                summary = "Permanently deleted ${existing.type.labelEn} #$entryId",
                reason = "Deleted from Trash Folder",
                previousAmountMinor = existing.amountMinor,
                newAmountMinor = 0L,
            )
        )
    }

    suspend fun emptyBusinessTrash(businessId: Long) = db.withTransaction {
        val voidedSales = db.saleDao().getAllOnce(businessId).filter { it.isVoided }
        voidedSales.forEach { sale ->
            db.partyPaymentDao().deleteCustomerPaymentsBySale(sale.id)
            db.saleDao().deleteReturnsBySale(sale.id)
            db.saleDao().deleteItemsBySale(sale.id)
            db.ledgerDao().deleteVoidedBySaleId(sale.id)
            db.saleDao().deleteVoidedById(sale.id)
        }
        val voidedPurchases = db.purchaseDao().getAllOnce(businessId).filter { it.isVoided }
        voidedPurchases.forEach { pur ->
            db.partyPaymentDao().deleteSupplierPaymentsByPurchase(pur.id)
            db.purchaseDao().deleteItemsByPurchase(pur.id)
            db.ledgerDao().deleteVoidedByPurchaseId(pur.id)
            db.purchaseDao().deleteVoidedById(pur.id)
        }
        val voidedEntries = db.ledgerDao().getAllOnce(businessId).filter { it.isVoided }
        voidedEntries.forEach { entry ->
            db.partyPaymentDao().deleteCustomerPaymentsByLedgerEntry(entry.id)
            db.partyPaymentDao().deleteSupplierPaymentsByLedgerEntry(entry.id)
            db.ledgerDao().deleteVoidedById(entry.id)
        }
    }

    private suspend fun recalculateSalePaidStatus(saleId: Long) {
        val sale = db.saleDao().getById(saleId) ?: return
        val paid = db.ledgerDao().getAllOnce(sale.businessId)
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
        val paid = db.ledgerDao().getAllOnce(purchase.businessId)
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

    private fun buildItemsSummary(items: List<PurchaseItemEntity>): String {
        if (items.isEmpty()) return ""
        val first = items.first()
        val qtyLabel = trimQty(first.quantity)
        return if (items.size == 1) {
            "${first.productName} ($qtyLabel ${first.unit})"
        } else {
            "${first.productName} ($qtyLabel ${first.unit}) +${items.size - 1} items"
        }
    }

    private fun buildSaleItemsSummary(items: List<SaleItemEntity>): String {
        if (items.isEmpty()) return ""
        val first = items.first()
        val qtyLabel = trimQty(first.quantity)
        return if (items.size == 1) {
            "${first.productName} ($qtyLabel ${first.unit})"
        } else {
            "${first.productName} ($qtyLabel ${first.unit}) +${items.size - 1} items"
        }
    }

    private fun formatPurchaseAuditSnapshot(
        supplierName: String,
        items: List<PurchaseItemEntity>,
        totalMinor: Long,
        paidMinor: Long,
        hasReceipt: Boolean,
    ): String {
        val itemText = items.take(4).joinToString(", ") {
            "${it.productName} (${trimQty(it.quantity)} ${it.unit} x ${MoneyFormat.minorToEditString(it.unitPriceMinor)})"
        } + if (items.size > 4) " +${items.size - 4} more" else ""
        val receiptTag = if (hasReceipt) " | Receipt attached" else ""
        return "Supplier: $supplierName | Items: $itemText | Total: ${MoneyFormat.minorToEditString(totalMinor)} | Paid: ${MoneyFormat.minorToEditString(paidMinor)}$receiptTag"
    }

    private fun formatSaleAuditSnapshot(
        customerName: String,
        items: List<SaleItemEntity>,
        totalMinor: Long,
        paidMinor: Long,
        hasReceipt: Boolean,
    ): String {
        val itemText = items.take(4).joinToString(", ") {
            "${it.productName} (${trimQty(it.quantity)} ${it.unit} x ${MoneyFormat.minorToEditString(it.unitPriceMinor)})"
        } + if (items.size > 4) " +${items.size - 4} more" else ""
        val receiptTag = if (hasReceipt) " | Receipt attached" else ""
        return "Customer: $customerName | Items: $itemText | Total: ${MoneyFormat.minorToEditString(totalMinor)} | Paid: ${MoneyFormat.minorToEditString(paidMinor)}$receiptTag"
    }

    private fun trimQty(qty: Double): String {
        val longVal = qty.toLong()
        return if (qty == longVal.toDouble()) longVal.toString() else String.format(Locale.US, "%.2f", qty)
    }
}
