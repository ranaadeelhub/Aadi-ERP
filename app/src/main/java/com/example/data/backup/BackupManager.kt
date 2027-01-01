package com.example.data.backup

import androidx.room.withTransaction
import com.example.BuildConfig
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.AssetLiabilityEntity
import com.example.data.db.AssetLiabilityKind
import com.example.data.db.AttachmentEntity
import com.example.data.db.BillEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.CommitteeEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.InstallmentEntity
import com.example.data.db.LoanDirection
import com.example.data.db.LoanEntity
import com.example.data.db.RecurrenceFrequency
import com.example.data.db.RecurringRuleEntity
import com.example.data.db.SavingsGoalEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSplitEntity
import com.example.data.db.TransactionType
import com.example.data.security.AdminPublicKeySpec
import com.example.data.security.AdminRecoveryKeyRegistry
import com.example.data.security.Ffbak2Crypto
import com.example.data.security.SecurityManager
import com.example.util.MoneyFormat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupImportSummary(
    val accountsImported: Int = 0,
    val membersImported: Int = 0,
    val categoriesImported: Int = 0,
    val transactionsImported: Int = 0,
    val duplicatesSkipped: Int = 0,
)

class BackupManager(private val db: AppDatabase) {

    suspend fun exportFullJson(): String = exportFullJsonObject().toString(2)

    suspend fun exportFullJsonObject(): JSONObject {
        val root = JSONObject()
        root.put("backupScope", "PERSONAL")
        root.put("schemaVersion", 2)
        root.put("appVersionCode", BuildConfig.VERSION_CODE)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("accounts", JSONArray().apply {
            db.accountDao().getAllOnce().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("type", a.type.name)
                    put("scope", a.scope.name)
                    put("currency", a.currency)
                    put("openingBalanceMinor", a.openingBalanceMinor)
                    put("isArchived", a.isArchived)
                    put("createdAt", a.createdAt)
                    put("bankName", a.bankName)
                })
            }
        })

        root.put("familyMembers", JSONArray().apply {
            db.familyMemberDao().getAllOnce().forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("relationship", m.relationship)
                    put("photoUri", m.photoUri ?: JSONObject.NULL)
                    put("monthlyBudgetMinor", m.monthlyBudgetMinor)
                    put("createdAt", m.createdAt)
                    put("isDeleted", m.isDeleted)
                    put("deletedAt", m.deletedAt ?: JSONObject.NULL)
                    put("deletionReason", m.deletionReason ?: JSONObject.NULL)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            db.categoryDao().getAllOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("nameUrdu", c.nameUrdu)
                    put("type", c.type.name)
                    put("iconKey", c.iconKey)
                    put("isCustom", c.isCustom)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            db.transactionDao().getAllOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("amountMinor", t.amountMinor)
                    put("accountId", t.accountId)
                    put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("memberId", t.memberId ?: JSONObject.NULL)
                    put("note", t.note)
                    put("timestamp", t.timestamp)
                    put("isDeleted", t.isDeleted)
                    put("deletedAt", t.deletedAt ?: JSONObject.NULL)
                    put("transferFeeMinor", t.transferFeeMinor)
                    put("linkedEntityId", t.linkedEntityId ?: JSONObject.NULL)
                    put("dedupeKey", t.dedupeKey ?: JSONObject.NULL)
                    put("reference", t.reference)
                    put("paymentMethod", t.paymentMethod)
                    put("transferReference", t.transferReference)
                })
            }
        })

        root.put("splits", JSONArray().apply {
            db.transactionDao().getAllSplitsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("transactionId", s.transactionId)
                    put("memberId", s.memberId)
                    put("amountMinor", s.amountMinor)
                })
            }
        })

        root.put("budgets", JSONArray().apply {
            db.budgetGoalDao().getAllBudgetsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("monthKey", b.monthKey)
                    put("scope", b.scope.name)
                    put("targetId", b.targetId ?: JSONObject.NULL)
                    put("limitMinor", b.limitMinor)
                })
            }
        })

        root.put("goals", JSONArray().apply {
            db.budgetGoalDao().getAllGoalsOnce().forEach { g ->
                put(JSONObject().apply {
                    put("name", g.name)
                    put("targetMinor", g.targetMinor)
                    put("currentMinor", g.currentMinor)
                    put("targetDateMillis", g.targetDateMillis ?: JSONObject.NULL)
                    put("isEmergencyFund", g.isEmergencyFund)
                })
            }
        })

        root.put("loans", JSONArray().apply {
            db.phase2Dao().getAllLoansOnce().forEach { l ->
                put(JSONObject().apply {
                    put("personName", l.personName)
                    put("direction", l.direction.name)
                    put("principalMinor", l.principalMinor)
                    put("paidMinor", l.paidMinor)
                    put("accountId", l.accountId)
                    put("dueDateMillis", l.dueDateMillis ?: JSONObject.NULL)
                    put("note", l.note)
                })
            }
        })

        root.put("bills", JSONArray().apply {
            db.phase2Dao().getAllBillsOnce().forEach { b ->
                put(JSONObject().apply {
                    put("title", b.title)
                    put("billType", b.billType)
                    put("amountMinor", b.amountMinor)
                    put("dueDateMillis", b.dueDateMillis)
                    put("isPaid", b.isPaid)
                    put("reminderEnabled", b.reminderEnabled)
                })
            }
        })

        root.put("installments", JSONArray().apply {
            db.phase2Dao().getAllInstallmentsOnce().forEach { i ->
                put(JSONObject().apply {
                    put("title", i.title)
                    put("totalPurchaseMinor", i.totalPurchaseMinor)
                    put("downPaymentMinor", i.downPaymentMinor)
                    put("monthlyInstallmentMinor", i.monthlyInstallmentMinor)
                    put("totalInstallments", i.totalInstallments)
                    put("paidInstallments", i.paidInstallments)
                    put("nextPaymentDateMillis", i.nextPaymentDateMillis)
                    put("accountId", i.accountId)
                })
            }
        })

        root.put("committees", JSONArray().apply {
            db.phase2Dao().getAllCommitteesOnce().forEach { c ->
                put(JSONObject().apply {
                    put("name", c.name)
                    put("totalAmountMinor", c.totalAmountMinor)
                    put("monthlyContributionMinor", c.monthlyContributionMinor)
                    put("totalMembers", c.totalMembers)
                    put("receivingTurn", c.receivingTurn)
                    put("paidMonths", c.paidMonths)
                    put("hasReceivedPayout", c.hasReceivedPayout)
                    put("membersSummary", c.membersSummary)
                })
            }
        })

        root.put("recurringRules", JSONArray().apply {
            db.phase2Dao().getAllRecurringOnce().forEach { r ->
                put(JSONObject().apply {
                    put("title", r.title)
                    put("type", r.type.name)
                    put("amountMinor", r.amountMinor)
                    put("accountId", r.accountId)
                    put("categoryId", r.categoryId)
                    put("memberId", r.memberId ?: JSONObject.NULL)
                    put("frequency", r.frequency.name)
                    put("nextRunMillis", r.nextRunMillis)
                    put("isActive", r.isActive)
                })
            }
        })

        root.put("assetsLiabilities", JSONArray().apply {
            db.phase2Dao().getAllAssetsLiabilitiesOnce().forEach { al ->
                put(JSONObject().apply {
                    put("name", al.name)
                    put("kind", al.kind.name)
                    put("categoryLabel", al.categoryLabel)
                    put("valueMinor", al.valueMinor)
                    put("note", al.note)
                })
            }
        })

        root.put("attachments", JSONArray().apply {
            db.transactionDao().getAllAttachmentsOnce().forEach { att ->
                put(JSONObject().apply {
                    put("transactionId", att.transactionId)
                    put("uri", att.uri)
                    put("caption", att.caption)
                    put("createdAt", att.createdAt)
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
        val json = exportFullJson()
        return Ffbak2Crypto.encrypt(
            plainText = json,
            passphrase = passphrase,
            userId = userId,
            adminPublicKey = adminPublicKey,
        )
    }

    suspend fun importEncrypted(encryptedPayload: String, passphrase: String, replaceExisting: Boolean): BackupImportSummary {
        val json = SecurityManager.decryptWithPassphrase(encryptedPayload, passphrase)
        return importFullJson(json, replaceExisting)
    }

    suspend fun importFullJson(
        jsonString: String,
        replaceExisting: Boolean,
        uriRemap: Map<String, String> = emptyMap(),
    ): BackupImportSummary {
        val root = JSONObject(jsonString)
        return importFullJsonObject(root, replaceExisting, uriRemap)
    }

    suspend fun importFullJsonObject(
        root: JSONObject,
        replaceExisting: Boolean,
        uriRemap: Map<String, String> = emptyMap(),
    ): BackupImportSummary {
        val scope = root.optString("backupScope", "PERSONAL")
        require(scope == "PERSONAL" || scope == "UNIFIED_AADI_ERP") {
            "This file is a Business backup. Please restore it via Data Transfer."
        }
        require(root.has("schemaVersion") && root.has("accounts") && root.has("transactions")) {
            "Invalid backup JSON structure"
        }

        var accountsAdded = 0
        var membersAdded = 0
        var categoriesAdded = 0
        var txAdded = 0
        var dupSkipped = 0

        db.withTransaction {
            if (replaceExisting) {
                db.clearAllTables()
            }

            val existingAccounts = db.accountDao().getAllOnce()
            val accountIdMap = mutableMapOf<Long, Long>()
            val accArr = root.getJSONArray("accounts")
            for (i in 0 until accArr.length()) {
                val o = accArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val match = existingAccounts.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (match != null && !replaceExisting) {
                    accountIdMap[oldId] = match.id
                } else {
                    val newId = db.accountDao().insert(
                        AccountEntity(
                            name = name,
                            type = runCatching { AccountType.valueOf(o.getString("type")) }.getOrDefault(AccountType.OTHER),
                            scope = runCatching { AccountScope.valueOf(o.optString("scope", "PERSONAL")) }.getOrDefault(AccountScope.PERSONAL),
                            currency = o.optString("currency", "PKR"),
                            openingBalanceMinor = o.optLong("openingBalanceMinor", 0L),
                            isArchived = o.optBoolean("isArchived", false),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            bankName = o.optString("bankName", "")
                        )
                    )
                    accountIdMap[oldId] = newId
                    accountsAdded++
                }
            }

            val existingMembers = db.familyMemberDao().getAllOnce()
            val memberIdMap = mutableMapOf<Long, Long>()
            val memArr = root.optJSONArray("familyMembers") ?: JSONArray()
            for (i in 0 until memArr.length()) {
                val o = memArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val match = existingMembers.firstOrNull { it.name.equals(name, ignoreCase = true) }
                if (match != null && !replaceExisting) {
                    memberIdMap[oldId] = match.id
                } else {
                    val newId = db.familyMemberDao().insert(
                        FamilyMemberEntity(
                            name = name,
                            relationship = o.optString("relationship", "Family"),
                            photoUri = o.optString("photoUri", "").takeIf { it.isNotBlank() && it != "null" },
                            monthlyBudgetMinor = o.optLong("monthlyBudgetMinor", 0L),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            isDeleted = o.optBoolean("isDeleted", false),
                            deletedAt = if (o.isNull("deletedAt")) null else o.optLong("deletedAt"),
                            deletionReason = if (o.isNull("deletionReason")) null else o.optString("deletionReason")
                        )
                    )
                    memberIdMap[oldId] = newId
                    membersAdded++
                }
            }

            val existingCats = db.categoryDao().getAllOnce()
            val catIdMap = mutableMapOf<Long, Long>()
            val catArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArr.length()) {
                val o = catArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val name = o.getString("name").trim()
                val type = runCatching { CategoryType.valueOf(o.getString("type")) }.getOrDefault(CategoryType.EXPENSE)
                val match = existingCats.firstOrNull { it.name.equals(name, ignoreCase = true) && it.type == type }
                if (match != null && !replaceExisting) {
                    catIdMap[oldId] = match.id
                } else {
                    val newId = db.categoryDao().insert(
                        CategoryEntity(
                            id = if (replaceExisting && oldId <= 115L) oldId else 0L,
                            name = name,
                            nameUrdu = o.optString("nameUrdu", name),
                            type = type,
                            iconKey = o.optString("iconKey", "category"),
                            isCustom = o.optBoolean("isCustom", false)
                        )
                    )
                    catIdMap[oldId] = newId
                    categoriesAdded++
                }
            }

            val existingTxs = db.transactionDao().getAllOnce()
            val existingFingerprints = existingTxs.map { txFingerprint(it.type, it.amountMinor, it.timestamp, it.note) }.toMutableSet()
            val txIdMap = mutableMapOf<Long, Long>()
            val txArr = root.getJSONArray("transactions")
            for (i in 0 until txArr.length()) {
                val o = txArr.getJSONObject(i)
                val oldId = o.getLong("id")
                val type = runCatching { TransactionType.valueOf(o.getString("type")) }.getOrDefault(TransactionType.EXPENSE)
                val amountMinor = o.getLong("amountMinor")
                val timestamp = o.getLong("timestamp")
                val note = o.getString("note")
                val fp = txFingerprint(type, amountMinor, timestamp, note)
                if (!replaceExisting && fp in existingFingerprints) {
                    dupSkipped++
                    continue
                }
                val mappedAccountId = accountIdMap[o.getLong("accountId")] ?: continue
                val mappedToAccountId = if (o.isNull("toAccountId")) null else accountIdMap[o.getLong("toAccountId")]
                val mappedCatId = if (o.isNull("categoryId")) null else catIdMap[o.getLong("categoryId")]
                val mappedMemberId = if (o.isNull("memberId")) null else memberIdMap[o.getLong("memberId")]
                val rawDedupe = if (o.isNull("dedupeKey")) null else o.optString("dedupeKey").takeIf { it.isNotBlank() }

                val newTxId = db.transactionDao().insert(
                    TransactionEntity(
                        type = type,
                        amountMinor = amountMinor,
                        accountId = mappedAccountId,
                        toAccountId = mappedToAccountId,
                        categoryId = mappedCatId,
                        memberId = mappedMemberId,
                        note = note,
                        timestamp = timestamp,
                        isDeleted = o.optBoolean("isDeleted", false),
                        deletedAt = if (o.isNull("deletedAt")) null else o.optLong("deletedAt"),
                        transferFeeMinor = o.optLong("transferFeeMinor", 0L),
                        linkedEntityId = if (o.isNull("linkedEntityId")) null else o.optLong("linkedEntityId"),
                        dedupeKey = if (rawDedupe != null && db.transactionDao().findByDedupeKey(rawDedupe) == null) rawDedupe else null,
                        reference = o.optString("reference", ""),
                        paymentMethod = o.optString("paymentMethod", ""),
                        transferReference = o.optString("transferReference", "")
                    )
                )
                txIdMap[oldId] = newTxId
                existingFingerprints.add(fp)
                txAdded++
            }

            val splitsArr = root.optJSONArray("splits") ?: JSONArray()
            val splitsToInsert = mutableListOf<TransactionSplitEntity>()
            for (i in 0 until splitsArr.length()) {
                val o = splitsArr.getJSONObject(i)
                val newTxId = txIdMap[o.getLong("transactionId")] ?: continue
                val newMemberId = memberIdMap[o.getLong("memberId")] ?: continue
                splitsToInsert.add(
                    TransactionSplitEntity(
                        transactionId = newTxId,
                        memberId = newMemberId,
                        amountMinor = o.getLong("amountMinor")
                    )
                )
            }
            if (splitsToInsert.isNotEmpty()) {
                db.transactionDao().insertSplits(splitsToInsert)
            }

            val attArr = root.optJSONArray("attachments") ?: JSONArray()
            for (i in 0 until attArr.length()) {
                val o = attArr.getJSONObject(i)
                val newTxId = txIdMap[o.getLong("transactionId")] ?: continue
                val rawUri = o.optString("uri", "").trim()
                if (rawUri.isBlank()) continue
                val mappedUri = uriRemap[rawUri] ?: rawUri
                db.transactionDao().insertAttachment(
                    AttachmentEntity(
                        transactionId = newTxId,
                        uri = mappedUri,
                        caption = o.optString("caption", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            if (replaceExisting) {
                val budgetsArr = root.optJSONArray("budgets") ?: JSONArray()
                for (i in 0 until budgetsArr.length()) {
                    val o = budgetsArr.getJSONObject(i)
                    val scope = runCatching { BudgetScope.valueOf(o.getString("scope")) }.getOrDefault(BudgetScope.OVERALL)
                    val rawTarget = if (o.isNull("targetId")) null else o.optLong("targetId")
                    val mappedTarget = when (scope) {
                        BudgetScope.OVERALL -> null
                        BudgetScope.CATEGORY -> rawTarget?.let { catIdMap[it] }
                        BudgetScope.MEMBER -> rawTarget?.let { memberIdMap[it] }
                    }
                    db.budgetGoalDao().upsertBudget(
                        BudgetEntity(
                            monthKey = o.getString("monthKey"),
                            scope = scope,
                            targetId = mappedTarget,
                            limitMinor = o.getLong("limitMinor")
                        )
                    )
                }

                val goalsArr = root.optJSONArray("goals") ?: JSONArray()
                for (i in 0 until goalsArr.length()) {
                    val o = goalsArr.getJSONObject(i)
                    db.budgetGoalDao().insertGoal(
                        SavingsGoalEntity(
                            name = o.getString("name"),
                            targetMinor = o.getLong("targetMinor"),
                            currentMinor = o.optLong("currentMinor", 0L),
                            targetDateMillis = if (o.isNull("targetDateMillis")) null else o.optLong("targetDateMillis"),
                            isEmergencyFund = o.optBoolean("isEmergencyFund", false)
                        )
                    )
                }

                val loansArr = root.optJSONArray("loans") ?: JSONArray()
                for (i in 0 until loansArr.length()) {
                    val o = loansArr.getJSONObject(i)
                    val accId = accountIdMap[o.getLong("accountId")] ?: continue
                    db.phase2Dao().insertLoan(
                        LoanEntity(
                            personName = o.getString("personName"),
                            direction = runCatching { LoanDirection.valueOf(o.getString("direction")) }.getOrDefault(LoanDirection.LENT),
                            principalMinor = o.getLong("principalMinor"),
                            paidMinor = o.optLong("paidMinor", 0L),
                            accountId = accId,
                            dueDateMillis = if (o.isNull("dueDateMillis")) null else o.optLong("dueDateMillis"),
                            note = o.optString("note", "")
                        )
                    )
                }

                val billsArr = root.optJSONArray("bills") ?: JSONArray()
                for (i in 0 until billsArr.length()) {
                    val o = billsArr.getJSONObject(i)
                    db.phase2Dao().insertBill(
                        BillEntity(
                            title = o.getString("title"),
                            billType = o.optString("billType", "OTHER"),
                            amountMinor = o.getLong("amountMinor"),
                            dueDateMillis = o.getLong("dueDateMillis"),
                            isPaid = o.optBoolean("isPaid", false),
                            reminderEnabled = o.optBoolean("reminderEnabled", true)
                        )
                    )
                }

                val instArr = root.optJSONArray("installments") ?: JSONArray()
                for (i in 0 until instArr.length()) {
                    val o = instArr.getJSONObject(i)
                    val accId = accountIdMap[o.getLong("accountId")] ?: continue
                    db.phase2Dao().insertInstallment(
                        InstallmentEntity(
                            title = o.getString("title"),
                            totalPurchaseMinor = o.getLong("totalPurchaseMinor"),
                            downPaymentMinor = o.optLong("downPaymentMinor", 0L),
                            monthlyInstallmentMinor = o.getLong("monthlyInstallmentMinor"),
                            totalInstallments = o.getInt("totalInstallments"),
                            paidInstallments = o.optInt("paidInstallments", 0),
                            nextPaymentDateMillis = o.getLong("nextPaymentDateMillis"),
                            accountId = accId
                        )
                    )
                }

                val comArr = root.optJSONArray("committees") ?: JSONArray()
                for (i in 0 until comArr.length()) {
                    val o = comArr.getJSONObject(i)
                    db.phase2Dao().insertCommittee(
                        CommitteeEntity(
                            name = o.getString("name"),
                            totalAmountMinor = o.getLong("totalAmountMinor"),
                            monthlyContributionMinor = o.getLong("monthlyContributionMinor"),
                            totalMembers = o.getInt("totalMembers"),
                            receivingTurn = o.getInt("receivingTurn"),
                            paidMonths = o.optInt("paidMonths", 0),
                            hasReceivedPayout = o.optBoolean("hasReceivedPayout", false),
                            membersSummary = o.optString("membersSummary", "")
                        )
                    )
                }

                val recArr = root.optJSONArray("recurringRules") ?: JSONArray()
                for (i in 0 until recArr.length()) {
                    val o = recArr.getJSONObject(i)
                    val accId = accountIdMap[o.getLong("accountId")] ?: continue
                    val catId = catIdMap[o.getLong("categoryId")] ?: continue
                    db.phase2Dao().insertRecurringRule(
                        RecurringRuleEntity(
                            title = o.getString("title"),
                            type = runCatching { TransactionType.valueOf(o.getString("type")) }.getOrDefault(TransactionType.EXPENSE),
                            amountMinor = o.getLong("amountMinor"),
                            accountId = accId,
                            categoryId = catId,
                            memberId = if (o.isNull("memberId")) null else memberIdMap[o.optLong("memberId")],
                            frequency = runCatching { RecurrenceFrequency.valueOf(o.getString("frequency")) }.getOrDefault(RecurrenceFrequency.MONTHLY),
                            nextRunMillis = o.getLong("nextRunMillis"),
                            isActive = o.optBoolean("isActive", true)
                        )
                    )
                }

                val alArr = root.optJSONArray("assetsLiabilities") ?: JSONArray()
                for (i in 0 until alArr.length()) {
                    val o = alArr.getJSONObject(i)
                    db.phase2Dao().insertAssetLiability(
                        AssetLiabilityEntity(
                            name = o.getString("name"),
                            kind = runCatching { AssetLiabilityKind.valueOf(o.getString("kind")) }.getOrDefault(AssetLiabilityKind.ASSET),
                            categoryLabel = o.optString("categoryLabel", "General"),
                            valueMinor = o.getLong("valueMinor"),
                            note = o.optString("note", "")
                        )
                    )
                }
            }
        }

        return BackupImportSummary(
            accountsImported = accountsAdded,
            membersImported = membersAdded,
            categoriesImported = categoriesAdded,
            transactionsImported = txAdded,
            duplicatesSkipped = dupSkipped
        )
    }

    suspend fun exportTransactionsCsv(): String {
        val accounts = db.accountDao().getAllOnce().associateBy { it.id }
        val categories = db.categoryDao().getAllOnce().associateBy { it.id }
        val members = db.familyMemberDao().getAllOnce().associateBy { it.id }
        val txs = db.transactionDao().getAllOnce().filter { !it.isDeleted }
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        val sb = StringBuilder()
        sb.appendLine("date,type,amount,account,to_account,category,member,note")
        for (tx in txs) {
            val cols = listOf(
                df.format(Date(tx.timestamp)),
                tx.type.name,
                MoneyFormat.minorToEditString(tx.amountMinor),
                accounts[tx.accountId]?.name ?: "Unknown",
                tx.toAccountId?.let { accounts[it]?.name } ?: "",
                tx.categoryId?.let { categories[it]?.name } ?: "",
                tx.memberId?.let { members[it]?.name } ?: "",
                tx.note
            )
            sb.appendLine(cols.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    suspend fun importTransactionsCsv(csvContent: String, defaultCurrency: String = "PKR"): BackupImportSummary {
        val lines = csvContent.lines().filter { it.isNotBlank() }
        require(lines.size >= 2) { "CSV file is empty or missing header" }
        val header = parseCsvLine(lines.first()).map { it.trim().lowercase(Locale.US) }
        require("date" in header && "type" in header && "amount" in header && "account" in header && "note" in header) {
            "CSV must contain columns: date, type, amount, account, note"
        }

        val idxDate = header.indexOf("date")
        val idxType = header.indexOf("type")
        val idxAmount = header.indexOf("amount")
        val idxAccount = header.indexOf("account")
        val idxToAccount = header.indexOf("to_account")
        val idxCategory = header.indexOf("category")
        val idxMember = header.indexOf("member")
        val idxNote = header.indexOf("note")

        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val dfDateOnly = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        var accountsAdded = 0
        var categoriesAdded = 0
        var membersAdded = 0
        var txAdded = 0
        var dupSkipped = 0

        db.withTransaction {
            val accountByName = db.accountDao().getAllOnce().associateBy { it.name.lowercase(Locale.US) }.toMutableMap()
            val catByName = db.categoryDao().getAllOnce().associateBy { "${it.type.name}:${it.name.lowercase(Locale.US)}" }.toMutableMap()
            val memberByName = db.familyMemberDao().getAllOnce().associateBy { it.name.lowercase(Locale.US) }.toMutableMap()
            val existingFingerprints = db.transactionDao().getAllOnce()
                .map { txFingerprint(it.type, it.amountMinor, it.timestamp, it.note) }
                .toMutableSet()

            for (lineIndex in 1 until lines.size) {
                val cols = parseCsvLine(lines[lineIndex])
                if (cols.size < 5) continue
                val dateStr = cols.getOrNull(idxDate)?.trim().orEmpty()
                val timestamp = runCatching { df.parse(dateStr)?.time }.getOrNull()
                    ?: runCatching { dfDateOnly.parse(dateStr)?.time }.getOrNull()
                    ?: continue
                val type = runCatching { TransactionType.valueOf(cols[idxType].trim().uppercase(Locale.US)) }.getOrNull()
                    ?: continue
                val amountMinor = MoneyFormat.parseToMinor(cols[idxAmount]) ?: continue
                if (amountMinor <= 0L) continue
                val note = cols.getOrNull(idxNote)?.trim().orEmpty().ifBlank { "Imported" }
                val accName = cols.getOrNull(idxAccount)?.trim().orEmpty().ifBlank { "Cash" }

                val fp = txFingerprint(type, amountMinor, timestamp, note)
                if (fp in existingFingerprints) {
                    dupSkipped++
                    continue
                }

                val account = accountByName.getOrPut(accName.lowercase(Locale.US)) {
                    val id = db.accountDao().insert(AccountEntity(name = accName, currency = defaultCurrency))
                    accountsAdded++
                    AccountEntity(id = id, name = accName, currency = defaultCurrency)
                }

                val toAccId = if (idxToAccount >= 0) {
                    val toName = cols.getOrNull(idxToAccount)?.trim().orEmpty()
                    if (toName.isNotBlank()) {
                        accountByName.getOrPut(toName.lowercase(Locale.US)) {
                            val id = db.accountDao().insert(AccountEntity(name = toName, currency = defaultCurrency))
                            accountsAdded++
                            AccountEntity(id = id, name = toName, currency = defaultCurrency)
                        }.id
                    } else null
                } else null

                val catId = if (idxCategory >= 0) {
                    val catName = cols.getOrNull(idxCategory)?.trim().orEmpty()
                    if (catName.isNotBlank()) {
                        val cType = if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                        val key = "${cType.name}:${catName.lowercase(Locale.US)}"
                        catByName.getOrPut(key) {
                            val id = db.categoryDao().insert(CategoryEntity(name = catName, nameUrdu = catName, type = cType, isCustom = true))
                            categoriesAdded++
                            CategoryEntity(id = id, name = catName, nameUrdu = catName, type = cType, isCustom = true)
                        }.id
                    } else null
                } else null

                val memberId = if (idxMember >= 0) {
                    val mName = cols.getOrNull(idxMember)?.trim().orEmpty()
                    if (mName.isNotBlank()) {
                        memberByName.getOrPut(mName.lowercase(Locale.US)) {
                            val id = db.familyMemberDao().insert(FamilyMemberEntity(name = mName, relationship = "Family"))
                            membersAdded++
                            FamilyMemberEntity(id = id, name = mName, relationship = "Family")
                        }.id
                    } else null
                } else null

                db.transactionDao().insert(
                    TransactionEntity(
                        type = type,
                        amountMinor = amountMinor,
                        accountId = account.id,
                        toAccountId = toAccId,
                        categoryId = catId,
                        memberId = memberId,
                        note = note,
                        timestamp = timestamp
                    )
                )
                existingFingerprints.add(fp)
                txAdded++
            }
        }

        return BackupImportSummary(
            accountsImported = accountsAdded,
            membersImported = membersAdded,
            categoriesImported = categoriesAdded,
            transactionsImported = txAdded,
            duplicatesSkipped = dupSkipped
        )
    }

    private fun txFingerprint(type: TransactionType, amountMinor: Long, timestamp: Long, note: String): String {
        return "${type.name}|$amountMinor|${timestamp / 1000}|${note.trim().lowercase(Locale.US)}"
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    cur.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        result.add(cur.toString())
        return result
    }
}
