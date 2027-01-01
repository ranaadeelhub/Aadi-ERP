package com.example.data.backup

import android.content.Context
import com.example.BuildConfig
import com.example.business.backup.BusinessBackupManager
import com.example.business.backup.BusinessBackupSummary
import com.example.business.db.BusinessDatabase
import com.example.business.storage.ReceiptImageStorage
import com.example.data.db.AppDatabase
import com.example.data.prefs.AppSection
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.security.AdminPublicKeySpec
import com.example.data.security.AdminRecoveryKeyRegistry
import com.example.data.security.Ffbak2Crypto
import com.example.data.security.SecurityManager
import com.example.i18n.AppLanguage
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class UnifiedBackupSummary(
    val personal: BackupImportSummary = BackupImportSummary(),
    val business: BusinessBackupSummary = BusinessBackupSummary(),
    val receiptsRestored: Int = 0,
    val detectedScope: String = "UNIFIED_AADI_ERP",
)

/**
 * Single unified backup manager for Aadi-ERP.
 * Exports and restores ALL Personal Finance data, ALL Business Management data,
 * safe app preferences, and attached receipt images inside one encrypted `.ffbak` archive.
 */
class UnifiedAppBackupManager(
    private val context: Context,
    private val personalDb: AppDatabase,
    private val businessDb: BusinessDatabase,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val personalBackup = BackupManager(personalDb)
    private val businessBackup = BusinessBackupManager(businessDb)

    suspend fun exportUnifiedJson(): String {
        val personalJson = personalBackup.exportFullJsonObject()
        val businessJson = businessBackup.exportBusinessJsonObject()
        val prefs = prefsRepo.preferencesFlow.first()

        val root = JSONObject()
        root.put("backupScope", "UNIFIED_AADI_ERP")
        root.put("schemaVersion", 3)
        root.put("appVersionCode", BuildConfig.VERSION_CODE)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("personal", personalJson)
        root.put("business", businessJson)
        root.put("preferences", JSONObject().apply {
            put("language", prefs.language.code)
            put("themeMode", prefs.themeMode.name)
            put("currencyCode", prefs.currencyCode)
            put("userName", prefs.userName)
            put("showBusinessAccounts", prefs.showBusinessAccounts)
            put("activeAppSection", prefs.activeAppSection.name)
            put("hideBalances", prefs.hideBalances)
        })

        // Embed all unique receipt/attachment files referenced across Personal and Business
        val candidateUris = linkedSetOf<String>()
        businessDb.saleDao().getAllOnce().mapNotNull { it.receiptUri }.forEach {
            if (it.isNotBlank()) candidateUris.add(it)
        }
        businessDb.purchaseDao().getAllOnce().mapNotNull { it.receiptUri }.forEach {
            if (it.isNotBlank()) candidateUris.add(it)
        }
        businessDb.ledgerDao().getAllOnce().mapNotNull { it.receiptUri }.forEach {
            if (it.isNotBlank()) candidateUris.add(it)
        }
        personalDb.transactionDao().getAllAttachmentsOnce().map { it.uri }.forEach {
            if (it.isNotBlank()) candidateUris.add(it)
        }

        val filesArr = JSONArray()
        for (uri in candidateUris) {
            val embedded = ReceiptImageStorage.encodeReceiptFileToBase64(context, uri)
            if (embedded != null) {
                filesArr.put(JSONObject().apply {
                    put("originalUri", embedded.originalUri)
                    put("extension", embedded.extension)
                    put("mimeType", embedded.mimeType)
                    put("base64Data", embedded.base64Data)
                })
            }
        }
        root.put("receiptFiles", filesArr)

        return root.toString(2)
    }

    suspend fun exportUnifiedEncrypted(
        passphrase: String,
        userId: String = "local",
        adminPublicKey: AdminPublicKeySpec? = AdminRecoveryKeyRegistry.activePublicKeyOrNull(),
    ): String {
        require(passphrase.isNotBlank()) { "Passphrase cannot be empty" }
        val json = exportUnifiedJson()
        return Ffbak2Crypto.encrypt(
            plainText = json,
            passphrase = passphrase,
            userId = userId,
            adminPublicKey = adminPublicKey,
        )
    }

    suspend fun importUnifiedEncrypted(
        encryptedPayload: String,
        passphrase: String,
        replaceExisting: Boolean,
    ): UnifiedBackupSummary {
        val json = SecurityManager.decryptWithPassphrase(encryptedPayload, passphrase)
        return importUnifiedJson(json, replaceExisting)
    }

    suspend fun importUnifiedJson(
        jsonString: String,
        replaceExisting: Boolean,
    ): UnifiedBackupSummary {
        val cleanedJson = SecurityManager.stripBomAndInvisible(jsonString).trim()
        val root = JSONObject(cleanedJson)
        val scope = root.optString("backupScope", "")

        return when {
            scope == "UNIFIED_AADI_ERP" -> {
                val personalObj = root.optJSONObject("personal")
                val businessObj = root.optJSONObject("business")
                require(personalObj != null || businessObj != null) {
                    "Backup archive does not contain Personal or Business records."
                }
                if (personalObj != null) {
                    require(personalObj.has("accounts") && personalObj.has("transactions")) {
                        "Personal section inside backup is incomplete."
                    }
                }
                if (businessObj != null) {
                    require(businessObj.has("accounts") && businessObj.has("ledgerEntries")) {
                        "Business section inside backup is incomplete."
                    }
                }

                // Restore embedded receipt files first and remap old URIs -> new local FileProvider/filesDir URIs
                val uriRemap = mutableMapOf<String, String>()
                var receiptsRestored = 0
                val filesArr = root.optJSONArray("receiptFiles") ?: JSONArray()
                for (i in 0 until filesArr.length()) {
                    val f = filesArr.optJSONObject(i) ?: continue
                    val origUri = f.optString("originalUri", "")
                    val ext = f.optString("extension", "jpg")
                    val b64 = f.optString("base64Data", "")
                    if (origUri.isNotBlank() && b64.isNotBlank()) {
                        val restoredUri = ReceiptImageStorage.restoreReceiptFileFromBase64(context, ext, b64)
                        if (restoredUri != null) {
                            uriRemap[origUri] = restoredUri
                            receiptsRestored++
                        }
                    }
                }

                val personalSummary = if (personalObj != null) {
                    personalObj.put("backupScope", "UNIFIED_AADI_ERP")
                    personalBackup.importFullJsonObject(personalObj, replaceExisting, uriRemap)
                } else {
                    BackupImportSummary()
                }

                val businessSummary = if (businessObj != null) {
                    businessObj.put("backupScope", "UNIFIED_AADI_ERP")
                    businessBackup.importBusinessJsonObject(businessObj, replaceExisting, uriRemap)
                } else {
                    BusinessBackupSummary()
                }

                root.optJSONObject("preferences")?.let { p ->
                    if (replaceExisting) {
                        val lang = AppLanguage.fromCode(p.optString("language", "en"))
                        val theme = runCatching { ThemeMode.valueOf(p.optString("themeMode", "SYSTEM")) }
                            .getOrDefault(ThemeMode.SYSTEM)
                        val currency = p.optString("currencyCode", "PKR").ifBlank { "PKR" }
                        val userName = p.optString("userName", "")
                        val showBiz = p.optBoolean("showBusinessAccounts", false)
                        val section = runCatching { AppSection.valueOf(p.optString("activeAppSection", "PERSONAL")) }
                            .getOrDefault(AppSection.PERSONAL)
                        val hideBal = p.optBoolean("hideBalances", false)

                        prefsRepo.setLanguage(lang)
                        prefsRepo.setThemeMode(theme)
                        prefsRepo.setCurrency(currency)
                        if (userName.isNotBlank()) prefsRepo.setUserName(userName)
                        prefsRepo.setShowBusinessAccounts(showBiz)
                        prefsRepo.setActiveAppSection(section)
                        prefsRepo.setHideBalances(hideBal)
                    }
                }

                UnifiedBackupSummary(
                    personal = personalSummary,
                    business = businessSummary,
                    receiptsRestored = receiptsRestored,
                    detectedScope = "UNIFIED_AADI_ERP",
                )
            }

            scope == "BUSINESS" -> {
                val biz = businessBackup.importBusinessJsonObject(root, replaceExisting)
                UnifiedBackupSummary(
                    business = biz,
                    detectedScope = "BUSINESS",
                )
            }

            scope == "PERSONAL" || root.has("accounts") && root.has("transactions") -> {
                val per = personalBackup.importFullJsonObject(root, replaceExisting)
                UnifiedBackupSummary(
                    personal = per,
                    detectedScope = "PERSONAL",
                )
            }

            else -> error("Unrecognized backup format")
        }
    }
}
