package com.example.business.backup

import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessAuditLogEntity
import com.example.business.db.BusinessCategoryEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessDatabase
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.BusinessPartyType
import com.example.business.db.BusinessProfileEntity
import com.example.business.db.CustomerEntity
import com.example.business.db.CustomerPaymentEntity
import com.example.business.db.InvoiceStatus
import com.example.business.db.PurchaseEntity
import com.example.business.db.PurchaseItemEntity
import com.example.business.db.PurchaseUnit
import com.example.business.db.SaleEntity
import com.example.business.db.SaleItemEntity
import com.example.business.db.SaleReturnEntity
import com.example.business.db.SupplierEntity
import com.example.business.db.SupplierPaymentEntity
import com.example.data.security.AdminPublicKeySpec
import com.example.data.security.AdminRecoveryKeyRegistry
import com.example.data.security.Ffbak2Crypto
import com.example.data.security.SecurityManager
import org.json.JSONArray
import org.json.JSONObject

data class BusinessBackupSummary(
    val accountsRestored: Int = 0,
    val customersRestored: Int = 0,
    val suppliersRestored: Int = 0,
    val salesRestored: Int = 0,
    val purchasesRestored: Int = 0,
    val ledgerEntriesRestored: Int = 0,
)

/**
 * Business backup serializer/deserializer supporting schema v2 (purchaseItems, receiptUri,
 * category iconKey, enhanced audit history) and receipt URI remapping during unified restore.
 */
class BusinessBackupManager(private val db: BusinessDatabase) {

    suspend fun exportBusinessJson(): String = exportBusinessJsonObject().toString(2)

    suspend fun exportBusinessJsonObject(): JSONObject {
        val root = JSONObject()
        root.put("backupScope", "BUSINESS")
        root.put("schemaVersion", 4)
        root.put("appVersionCode", BuildConfig.VERSION_CODE)
        root.put("exportedAt", System.currentTimeMillis())

        val profile = db.profileDao().getProfileOnce() ?: BusinessProfileEntity()
        root.put("profile", JSONObject().apply {
            put("id", profile.id)
            put("businessName", profile.businessName)
            put("currency", profile.currency)
            put("createdAt", profile.createdAt)
        })

        root.put("accounts", JSONArray().apply {
            db.accountDao().getAllOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("businessId", a.businessId)
                    put("name", a.name)
                    put("type", a.type.name)
                    put("bankName", a.bankName)
                    put("openingBalanceMinor", a.openingBalanceMinor)
                    put("isArchived", a.isArchived)
                    put("createdAt", a.createdAt)
                })
            }
        })

        root.put("customers", JSONArray().apply {
            db.customerDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("businessId", c.businessId)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("address", c.address)
                    put("openingBalanceMinor", c.openingBalanceMinor)
                    put("note", c.note)
                    put("isArchived", c.isArchived)
                    put("createdAt", c.createdAt)
                })
            }
        })

        root.put("suppliers", JSONArray().apply {
            db.supplierDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("businessId", s.businessId)
                    put("name", s.name)
                    put("phone", s.phone)
                    put("address", s.address)
                    put("openingPayableMinor", s.openingPayableMinor)
                    put("note", s.note)
                    put("isArchived", s.isArchived)
                    put("createdAt", s.createdAt)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            db.categoryDao().getAllOnce().forEach { cat ->
                put(JSONObject().apply {
                    put("id", cat.id)
                    put("businessId", cat.businessId)
                    put("name", cat.name)
                    put("nameUrdu", cat.nameUrdu)
                    put("type", cat.type.name)
                    put("iconKey", cat.iconKey)
                    put("isCustom", cat.isCustom)
                })
            }
        })

        root.put("sales", JSONArray().apply {
            db.saleDao().getAllOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("businessId", s.businessId)
                    put("invoiceNumber", s.invoiceNumber)
                    put("customerId", s.customerId ?: JSONObject.NULL)
                    put("customerNameSnapshot", s.customerNameSnapshot)
                    put("saleDateMillis", s.saleDateMillis)
                    put("description", s.description)
                    put("quantity", s.quantity)
                    put("unitPriceMinor", s.unitPriceMinor)
                    put("discountMinor", s.discountMinor)
                    put("totalAmountMinor", s.totalAmountMinor)
                    put("cogsMinor", s.cogsMinor)
                    put("paidMinor", s.paidMinor)
                    put("status", s.status.name)
                    put("paymentMethod", s.paymentMethod)
                    put("receiptUri", s.receiptUri ?: JSONObject.NULL)
                    put("note", s.note)
                    put("dueDateMillis", s.dueDateMillis ?: JSONObject.NULL)
                    put("isVoided", s.isVoided)
                    put("createdAt", s.createdAt)
                })
            }
        })

        root.put("saleItems", JSONArray().apply {
            db.saleDao().getAllItemsOnce().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("businessId", item.businessId)
                    put("saleId", item.saleId)
                    put("productName", item.productName)
                    put("quantity", item.quantity)
                    put("unit", item.unit)
                    put("unitPriceMinor", item.unitPriceMinor)
                    put("lineTotalMinor", item.lineTotalMinor)
                    put("sortOrder", item.sortOrder)
                })
            }
        })

        root.put("saleReturns", JSONArray().apply {
            db.saleDao().getAllReturnsOnce().forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("businessId", r.businessId)
                    put("saleId", r.saleId)
                    put("customerId", r.customerId ?: JSONObject.NULL)
                    put("returnDateMillis", r.returnDateMillis)
                    put("amountMinor", r.amountMinor)
                    put("refundMinor", r.refundMinor)
                    put("accountId", r.accountId ?: JSONObject.NULL)
                    put("reason", r.reason)
                    put("createdAt", r.createdAt)
                })
            }
        })

        root.put("purchases", JSONArray().apply {
            db.purchaseDao().getAllOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("businessId", p.businessId)
                    put("invoiceNumber", p.invoiceNumber)
                    put("supplierId", p.supplierId)
                    put("supplierNameSnapshot", p.supplierNameSnapshot)
                    put("purchaseDateMillis", p.purchaseDateMillis)
                    put("description", p.description)
                    put("quantity", p.quantity)
                    put("unitCostMinor", p.unitCostMinor)
                    put("additionalExpenseMinor", p.additionalExpenseMinor)
                    put("totalAmountMinor", p.totalAmountMinor)
                    put("paidMinor", p.paidMinor)
                    put("status", p.status.name)
                    put("paymentMethod", p.paymentMethod)
                    put("receiptUri", p.receiptUri ?: JSONObject.NULL)
                    put("note", p.note)
                    put("dueDateMillis", p.dueDateMillis ?: JSONObject.NULL)
                    put("isVoided", p.isVoided)
                    put("createdAt", p.createdAt)
                })
            }
        })

        root.put("purchaseItems", JSONArray().apply {
            db.purchaseDao().getAllItemsOnce().forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("businessId", item.businessId)
                    put("purchaseId", item.purchaseId)
                    put("productName", item.productName)
                    put("quantity", item.quantity)
                    put("unit", item.unit)
                    put("unitPriceMinor", item.unitPriceMinor)
                    put("lineTotalMinor", item.lineTotalMinor)
                    put("sortOrder", item.sortOrder)
                })
            }
        })

        root.put("customerPayments", JSONArray().apply {
            db.partyPaymentDao().getAllCustomerPaymentsOnce().forEach { cp ->
                put(JSONObject().apply {
                    put("id", cp.id)
                    put("businessId", cp.businessId)
                    put("customerId", cp.customerId)
                    put("saleId", cp.saleId ?: JSONObject.NULL)
                    put("accountId", cp.accountId)
                    put("amountMinor", cp.amountMinor)
                    put("paymentDateMillis", cp.paymentDateMillis)
                    put("paymentMethod", cp.paymentMethod)
                    put("reference", cp.reference)
                    put("note", cp.note)
                    put("ledgerEntryId", cp.ledgerEntryId)
                    put("isVoided", cp.isVoided)
                    put("createdAt", cp.createdAt)
                })
            }
        })

        root.put("supplierPayments", JSONArray().apply {
            db.partyPaymentDao().getAllSupplierPaymentsOnce().forEach { sp ->
                put(JSONObject().apply {
                    put("id", sp.id)
                    put("businessId", sp.businessId)
                    put("supplierId", sp.supplierId)
                    put("purchaseId", sp.purchaseId ?: JSONObject.NULL)
                    put("accountId", sp.accountId)
                    put("amountMinor", sp.amountMinor)
                    put("paymentDateMillis", sp.paymentDateMillis)
                    put("paymentMethod", sp.paymentMethod)
                    put("reference", sp.reference)
                    put("note", sp.note)
                    put("ledgerEntryId", sp.ledgerEntryId)
                    put("isVoided", sp.isVoided)
                    put("createdAt", sp.createdAt)
                })
            }
        })

        root.put("ledgerEntries", JSONArray().apply {
            db.ledgerDao().getAllOnce().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("businessId", e.businessId)
                    put("timestamp", e.timestamp)
                    put("type", e.type.name)
                    put("description", e.description)
                    put("partyType", e.partyType?.name ?: JSONObject.NULL)
                    put("partyId", e.partyId ?: JSONObject.NULL)
                    put("partyName", e.partyName)
                    put("accountId", e.accountId ?: JSONObject.NULL)
                    put("toAccountId", e.toAccountId ?: JSONObject.NULL)
                    put("categoryId", e.categoryId ?: JSONObject.NULL)
                    put("linkedSaleId", e.linkedSaleId ?: JSONObject.NULL)
                    put("linkedPurchaseId", e.linkedPurchaseId ?: JSONObject.NULL)
                    put("amountMinor", e.amountMinor)
                    put("debitMinor", e.debitMinor)
                    put("creditMinor", e.creditMinor)
                    put("cogsMinor", e.cogsMinor)
                    put("receiptUri", e.receiptUri ?: JSONObject.NULL)
                    put("reference", e.reference)
                    put("paymentMethod", e.paymentMethod)
                    put("isVoided", e.isVoided)
                    put("createdAt", e.createdAt)
                    put("updatedAt", e.updatedAt)
                })
            }
        })

        root.put("auditLog", JSONArray().apply {
            db.ledgerDao().getAllAuditOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("businessId", a.businessId)
                    put("entityType", a.entityType)
                    put("entityId", a.entityId)
                    put("action", a.action)
                    put("summary", a.summary)
                    put("reason", a.reason)
                    put("previousValues", a.previousValues)
                    put("updatedValues", a.updatedValues)
                    put("previousAmountMinor", a.previousAmountMinor ?: JSONObject.NULL)
                    put("newAmountMinor", a.newAmountMinor ?: JSONObject.NULL)
                    put("timestamp", a.timestamp)
                })
            }
        })

        return root
    }

    suspend fun exportEncrypted(
        passphrase: String,
        userId: String = "local",
        adminPublicKey: AdminPublicKeySpec? = AdminRecoveryKeyRegistry.activePublicKeyOrNull(),
    ): String {
        val json = exportBusinessJson()
        return Ffbak2Crypto.encrypt(
            plainText = json,
            passphrase = passphrase,
            userId = userId,
            adminPublicKey = adminPublicKey,
        )
    }

    suspend fun importEncrypted(encryptedPayload: String, passphrase: String, replaceExisting: Boolean): BusinessBackupSummary {
        val json = SecurityManager.decryptWithPassphrase(encryptedPayload, passphrase)
        return importBusinessJson(json, replaceExisting)
    }

    suspend fun importBusinessJson(
        jsonString: String,
        replaceExisting: Boolean,
        uriRemap: Map<String, String> = emptyMap(),
    ): BusinessBackupSummary {
        val root = JSONObject(jsonString)
        return importBusinessJsonObject(root, replaceExisting, uriRemap)
    }

    suspend fun importBusinessJsonObject(
        root: JSONObject,
        replaceExisting: Boolean,
        uriRemap: Map<String, String> = emptyMap(),
    ): BusinessBackupSummary {
        val scope = root.optString("backupScope", "")
        require(scope == "BUSINESS" || scope == "UNIFIED_AADI_ERP") {
            if (scope == "PERSONAL" || root.has("familyMembers")) {
                "This file is a Personal Finance backup. Restore it via Data Transfer."
            } else {
                "Invalid Business backup file"
            }
        }
        require(root.has("accounts") && root.has("ledgerEntries")) {
            "Incomplete Business backup structure"
        }

        var accountsCount = 0
        var customersCount = 0
        var suppliersCount = 0
        var salesCount = 0
        var purchasesCount = 0
        var ledgerCount = 0

        db.withTransaction {
            if (replaceExisting) {
                db.clearAllTables()
            }

            root.optJSONObject("profile")?.let { p ->
                db.profileDao().upsert(
                    BusinessProfileEntity(
                        id = 1L,
                        businessName = p.optString("businessName", "My Business"),
                        currency = p.optString("currency", "PKR"),
                        createdAt = p.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val existingAccs = db.accountDao().getAllOnce()
            val accMap = mutableMapOf<Long, Long>()
            val accArr = root.getJSONArray("accounts")
            for (i in 0 until accArr.length()) {
                val o = accArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val match = existingAccs.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (match != null && !replaceExisting) {
                    accMap[oldId] = match.id
                } else {
                    val newId = db.accountDao().insert(
                        BusinessAccountEntity(
                            name = name,
                            type = runCatching { BusinessAccountType.valueOf(o.getString("type")) }.getOrDefault(BusinessAccountType.OTHER),
                            bankName = o.optString("bankName", ""),
                            openingBalanceMinor = o.optLong("openingBalanceMinor", 0L),
                            isArchived = o.optBoolean("isArchived", false),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                    accMap[oldId] = newId
                    accountsCount++
                }
            }

            val existingCusts = db.customerDao().getAllOnce()
            val custMap = mutableMapOf<Long, Long>()
            val custArr = root.optJSONArray("customers") ?: JSONArray()
            for (i in 0 until custArr.length()) {
                val o = custArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val match = existingCusts.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (match != null && !replaceExisting) {
                    custMap[oldId] = match.id
                } else {
                    val newId = db.customerDao().insert(
                        CustomerEntity(
                            name = name,
                            phone = o.optString("phone", ""),
                            address = o.optString("address", ""),
                            openingBalanceMinor = o.optLong("openingBalanceMinor", 0L),
                            note = o.optString("note", ""),
                            isArchived = o.optBoolean("isArchived", false),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                    custMap[oldId] = newId
                    customersCount++
                }
            }

            val existingSups = db.supplierDao().getAllOnce()
            val supMap = mutableMapOf<Long, Long>()
            val supArr = root.optJSONArray("suppliers") ?: JSONArray()
            for (i in 0 until supArr.length()) {
                val o = supArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val match = existingSups.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (match != null && !replaceExisting) {
                    supMap[oldId] = match.id
                } else {
                    val newId = db.supplierDao().insert(
                        SupplierEntity(
                            name = name,
                            phone = o.optString("phone", ""),
                            address = o.optString("address", ""),
                            openingPayableMinor = o.optLong("openingPayableMinor", 0L),
                            note = o.optString("note", ""),
                            isArchived = o.optBoolean("isArchived", false),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                    supMap[oldId] = newId
                    suppliersCount++
                }
            }

            val existingCats = db.categoryDao().getAllOnce()
            val catMap = mutableMapOf<Long, Long>()
            val catArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArr.length()) {
                val o = catArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val type = runCatching { BusinessCategoryType.valueOf(o.getString("type")) }.getOrDefault(BusinessCategoryType.EXPENSE)
                val match = existingCats.firstOrNull { it.name.equals(name, ignoreCase = true) && it.type == type }
                if (match != null && !replaceExisting) {
                    catMap[oldId] = match.id
                } else {
                    val newId = db.categoryDao().insert(
                        BusinessCategoryEntity(
                            id = if (replaceExisting && oldId <= 200L) oldId else 0L,
                            name = name,
                            nameUrdu = o.optString("nameUrdu", name),
                            type = type,
                            iconKey = o.optString("iconKey", "category"),
                            isCustom = o.optBoolean("isCustom", false)
                        )
                    )
                    catMap[oldId] = newId
                }
            }

            val existingInvoiceNumbers = db.saleDao().getAllOnce().map { it.invoiceNumber }.toMutableSet()
            val saleMap = mutableMapOf<Long, Long>()
            val saleArr = root.optJSONArray("sales") ?: JSONArray()
            for (i in 0 until saleArr.length()) {
                val o = saleArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val invNo = o.getString("invoiceNumber")
                if (!replaceExisting && invNo in existingInvoiceNumbers) continue
                val mappedCustId = if (o.isNull("customerId")) null else custMap[o.optLong("customerId")]
                val rawReceipt = if (o.isNull("receiptUri")) null else o.optString("receiptUri").takeIf { it.isNotBlank() }
                val remappedReceipt = rawReceipt?.let { uriRemap[it] ?: it }
                val newId = db.saleDao().insert(
                    SaleEntity(
                        invoiceNumber = invNo,
                        customerId = mappedCustId,
                        customerNameSnapshot = o.optString("customerNameSnapshot", "Walk-in Customer"),
                        saleDateMillis = o.getLong("saleDateMillis"),
                        description = o.optString("description", ""),
                        quantity = o.optDouble("quantity", 1.0),
                        unitPriceMinor = o.optLong("unitPriceMinor", 0L),
                        discountMinor = o.optLong("discountMinor", 0L),
                        totalAmountMinor = o.getLong("totalAmountMinor"),
                        cogsMinor = o.optLong("cogsMinor", 0L),
                        paidMinor = o.optLong("paidMinor", 0L),
                        status = runCatching { InvoiceStatus.valueOf(o.optString("status")) }.getOrDefault(InvoiceStatus.UNPAID),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        receiptUri = remappedReceipt,
                        note = o.optString("note", ""),
                        dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis").takeIf { it > 0L },
                        isVoided = o.optBoolean("isVoided", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                saleMap[oldId] = newId
                existingInvoiceNumbers.add(invNo)
                salesCount++
            }

            val saleItemsArr = root.optJSONArray("saleItems") ?: JSONArray()
            val saleItemsToInsert = mutableListOf<SaleItemEntity>()
            for (i in 0 until saleItemsArr.length()) {
                val o = saleItemsArr.getJSONObject(i)
                val mappedSaleId = saleMap[o.getLong("saleId")] ?: continue
                saleItemsToInsert.add(
                    SaleItemEntity(
                        saleId = mappedSaleId,
                        productName = o.optString("productName", "Product"),
                        quantity = o.optDouble("quantity", 1.0),
                        unit = o.optString("unit", PurchaseUnit.PIECE.labelEn),
                        unitPriceMinor = o.optLong("unitPriceMinor", 0L),
                        lineTotalMinor = o.optLong("lineTotalMinor", 0L),
                        sortOrder = o.optInt("sortOrder", i),
                    )
                )
            }
            if (saleItemsToInsert.isNotEmpty()) {
                db.saleDao().insertItems(saleItemsToInsert)
            }

            val retArr = root.optJSONArray("saleReturns") ?: JSONArray()
            for (i in 0 until retArr.length()) {
                val o = retArr.getJSONObject(i)
                val newSaleId = saleMap[o.getLong("saleId")] ?: continue
                db.saleDao().insertReturn(
                    SaleReturnEntity(
                        saleId = newSaleId,
                        customerId = if (o.isNull("customerId")) null else custMap[o.optLong("customerId")],
                        returnDateMillis = o.getLong("returnDateMillis"),
                        amountMinor = o.getLong("amountMinor"),
                        refundMinor = o.optLong("refundMinor", 0L),
                        accountId = if (o.isNull("accountId")) null else accMap[o.optLong("accountId")],
                        reason = o.optString("reason", "Return"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val existingPurNos = db.purchaseDao().getAllOnce().map { it.invoiceNumber }.toMutableSet()
            val purMap = mutableMapOf<Long, Long>()
            val purArr = root.optJSONArray("purchases") ?: JSONArray()
            for (i in 0 until purArr.length()) {
                val o = purArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val invNo = o.getString("invoiceNumber")
                if (!replaceExisting && invNo in existingPurNos) continue
                val mappedSupId = supMap[o.getLong("supplierId")] ?: continue
                val rawReceipt = if (o.isNull("receiptUri")) null else o.optString("receiptUri").takeIf { it.isNotBlank() }
                val remappedReceipt = rawReceipt?.let { uriRemap[it] ?: it }
                val newId = db.purchaseDao().insert(
                    PurchaseEntity(
                        invoiceNumber = invNo,
                        supplierId = mappedSupId,
                        supplierNameSnapshot = o.optString("supplierNameSnapshot", "Supplier"),
                        purchaseDateMillis = o.getLong("purchaseDateMillis"),
                        description = o.optString("description", ""),
                        quantity = o.optDouble("quantity", 1.0),
                        unitCostMinor = o.optLong("unitCostMinor", 0L),
                        additionalExpenseMinor = o.optLong("additionalExpenseMinor", 0L),
                        totalAmountMinor = o.getLong("totalAmountMinor"),
                        paidMinor = o.optLong("paidMinor", 0L),
                        status = runCatching { InvoiceStatus.valueOf(o.optString("status")) }.getOrDefault(InvoiceStatus.UNPAID),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        receiptUri = remappedReceipt,
                        note = o.optString("note", ""),
                        dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis").takeIf { it > 0L },
                        isVoided = o.optBoolean("isVoided", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                purMap[oldId] = newId
                existingPurNos.add(invNo)
                purchasesCount++
            }

            val itemsArr = root.optJSONArray("purchaseItems") ?: JSONArray()
            val itemsToInsert = mutableListOf<PurchaseItemEntity>()
            for (i in 0 until itemsArr.length()) {
                val o = itemsArr.getJSONObject(i)
                val mappedPurchaseId = purMap[o.getLong("purchaseId")] ?: continue
                itemsToInsert.add(
                    PurchaseItemEntity(
                        purchaseId = mappedPurchaseId,
                        productName = o.optString("productName", "Product"),
                        quantity = o.optDouble("quantity", 1.0),
                        unit = o.optString("unit", PurchaseUnit.PIECE.labelEn),
                        unitPriceMinor = o.optLong("unitPriceMinor", 0L),
                        lineTotalMinor = o.optLong("lineTotalMinor", 0L),
                        sortOrder = o.optInt("sortOrder", i),
                    )
                )
            }
            if (itemsToInsert.isNotEmpty()) {
                db.purchaseDao().insertItems(itemsToInsert)
            }

            val ledgerMap = mutableMapOf<Long, Long>()
            val existingLedgerKeys = db.ledgerDao().getAllOnce()
                .map { "${it.type.name}|${it.timestamp}|${it.amountMinor}|${it.description}" }
                .toMutableSet()
            val ledgerArr = root.getJSONArray("ledgerEntries")
            for (i in 0 until ledgerArr.length()) {
                val o = ledgerArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val type = runCatching { BusinessLedgerType.valueOf(o.getString("type")) }.getOrDefault(BusinessLedgerType.BUSINESS_EXPENSE)
                val ts = o.getLong("timestamp")
                val amt = o.getLong("amountMinor")
                val desc = o.optString("description", "")
                val key = "${type.name}|$ts|$amt|$desc"
                if (!replaceExisting && key in existingLedgerKeys) continue

                val partyType = if (o.isNull("partyType")) null else runCatching { BusinessPartyType.valueOf(o.getString("partyType")) }.getOrNull()
                val rawPartyId = if (o.isNull("partyId")) null else o.optLong("partyId")
                val mappedPartyId = when (partyType) {
                    BusinessPartyType.CUSTOMER -> rawPartyId?.let { custMap[it] }
                    BusinessPartyType.SUPPLIER -> rawPartyId?.let { supMap[it] }
                    null -> null
                }

                val rawReceipt = if (o.isNull("receiptUri")) null else o.optString("receiptUri").takeIf { it.isNotBlank() }
                val remappedReceipt = rawReceipt?.let { uriRemap[it] ?: it }
                val newId = db.ledgerDao().insert(
                    BusinessLedgerEntryEntity(
                        timestamp = ts,
                        type = type,
                        description = desc,
                        partyType = partyType,
                        partyId = mappedPartyId,
                        partyName = o.optString("partyName", ""),
                        accountId = if (o.isNull("accountId")) null else accMap[o.optLong("accountId")],
                        toAccountId = if (o.isNull("toAccountId")) null else accMap[o.optLong("toAccountId")],
                        categoryId = if (o.isNull("categoryId")) null else catMap[o.optLong("categoryId")],
                        linkedSaleId = if (o.isNull("linkedSaleId")) null else saleMap[o.optLong("linkedSaleId")],
                        linkedPurchaseId = if (o.isNull("linkedPurchaseId")) null else purMap[o.optLong("linkedPurchaseId")],
                        amountMinor = amt,
                        debitMinor = o.optLong("debitMinor", 0L),
                        creditMinor = o.optLong("creditMinor", 0L),
                        cogsMinor = o.optLong("cogsMinor", 0L),
                        receiptUri = remappedReceipt,
                        reference = o.optString("reference", ""),
                        paymentMethod = o.optString("paymentMethod", ""),
                        isVoided = o.optBoolean("isVoided", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                ledgerMap[oldId] = newId
                existingLedgerKeys.add(key)
                ledgerCount++
            }

            val cpArr = root.optJSONArray("customerPayments") ?: JSONArray()
            for (i in 0 until cpArr.length()) {
                val o = cpArr.getJSONObject(i)
                val oldLedgerId = o.optLong("ledgerEntryId", 0L)
                val mappedLedgerId = ledgerMap[oldLedgerId] ?: 0L
                if (!replaceExisting && oldLedgerId != 0L && mappedLedgerId == 0L) continue
                val mappedCustId = custMap[o.getLong("customerId")] ?: continue
                val mappedAccId = accMap[o.getLong("accountId")] ?: continue
                db.partyPaymentDao().insertCustomerPayment(
                    CustomerPaymentEntity(
                        customerId = mappedCustId,
                        saleId = if (o.isNull("saleId")) null else saleMap[o.optLong("saleId")],
                        accountId = mappedAccId,
                        amountMinor = o.getLong("amountMinor"),
                        paymentDateMillis = o.getLong("paymentDateMillis"),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        reference = o.optString("reference", ""),
                        note = o.optString("note", ""),
                        ledgerEntryId = mappedLedgerId,
                        isVoided = o.optBoolean("isVoided", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            val spArr = root.optJSONArray("supplierPayments") ?: JSONArray()
            for (i in 0 until spArr.length()) {
                val o = spArr.getJSONObject(i)
                val oldLedgerId = o.optLong("ledgerEntryId", 0L)
                val mappedLedgerId = ledgerMap[oldLedgerId] ?: 0L
                if (!replaceExisting && oldLedgerId != 0L && mappedLedgerId == 0L) continue
                val mappedSupId = supMap[o.getLong("supplierId")] ?: continue
                val mappedAccId = accMap[o.getLong("accountId")] ?: continue
                db.partyPaymentDao().insertSupplierPayment(
                    SupplierPaymentEntity(
                        supplierId = mappedSupId,
                        purchaseId = if (o.isNull("purchaseId")) null else purMap[o.optLong("purchaseId")],
                        accountId = mappedAccId,
                        amountMinor = o.getLong("amountMinor"),
                        paymentDateMillis = o.getLong("paymentDateMillis"),
                        paymentMethod = o.optString("paymentMethod", "Cash"),
                        reference = o.optString("reference", ""),
                        note = o.optString("note", ""),
                        ledgerEntryId = mappedLedgerId,
                        isVoided = o.optBoolean("isVoided", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            if (replaceExisting) {
                val auditArr = root.optJSONArray("auditLog") ?: JSONArray()
                for (i in 0 until auditArr.length()) {
                    val o = auditArr.getJSONObject(i)
                    db.ledgerDao().insertAudit(
                        BusinessAuditLogEntity(
                            entityType = o.optString("entityType", "SYSTEM"),
                            entityId = o.optLong("entityId", 0L),
                            action = o.optString("action", "RESTORE"),
                            summary = o.optString("summary", ""),
                            reason = o.optString("reason", ""),
                            previousValues = o.optString("previousValues", ""),
                            updatedValues = o.optString("updatedValues", ""),
                            previousAmountMinor = if (o.isNull("previousAmountMinor")) null else o.optLong("previousAmountMinor"),
                            newAmountMinor = if (o.isNull("newAmountMinor")) null else o.optLong("newAmountMinor"),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
            } else {
                db.ledgerDao().insertAudit(
                    BusinessAuditLogEntity(
                        entityType = "BACKUP",
                        entityId = 0L,
                        action = "RESTORE",
                        summary = "Merged Business backup (+$ledgerCount ledger rows)"
                    )
                )
            }
        }

        return BusinessBackupSummary(
            accountsRestored = accountsCount,
            customersRestored = customersCount,
            suppliersRestored = suppliersCount,
            salesRestored = salesCount,
            purchasesRestored = purchasesCount,
            ledgerEntriesRestored = ledgerCount,
        )
    }
}
