package com.example.data.backup

import com.example.data.security.Ffbak2Crypto
import com.example.data.security.SecurityManager
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class DetectedBackupFormat {
    FFBAK2,
    FFBAK1,
    FFAUTO1,
    FFAUTO2,
    PLAINTEXT_JSON,
    BASE64_JSON,
    CSV_OR_TEXT,
    EMPTY,
    UNKNOWN,
}

data class BackupForensicReport(
    val format: DetectedBackupFormat,
    val byteSize: Long,
    val headerPreview: String,
    val colonPartsCount: Int,
    val saltLengthBytes: Int? = null,
    val ivLengthBytes: Int? = null,
    val cipherLengthBytes: Int? = null,
    val base64Valid: Boolean = false,
    val base64Issue: String? = null,
    val containsPlaintextJsonFragment: Boolean = false,
    val plaintextFragmentHint: String? = null,
    val canAttemptPassphraseRecovery: Boolean = false,
    val backupUserId: String? = null,
    val keyVersion: String? = null,
    val adminRecoveryEnabled: Boolean = false,
)

data class RecoveredRecordSummary(
    val detectedScope: String,
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val personalAccounts: Int = 0,
    val personalMembers: Int = 0,
    val personalCategories: Int = 0,
    val personalTransactions: Int = 0,
    val personalBudgets: Int = 0,
    val personalGoals: Int = 0,
    val personalLoans: Int = 0,
    val personalBills: Int = 0,
    val personalInstallments: Int = 0,
    val personalCommittees: Int = 0,
    val personalRecurringRules: Int = 0,
    val personalAssetsLiabilities: Int = 0,
    val personalAttachments: Int = 0,
    val businessAccounts: Int = 0,
    val businessCustomers: Int = 0,
    val businessSuppliers: Int = 0,
    val businessSales: Int = 0,
    val businessPurchases: Int = 0,
    val businessLedgerEntries: Int = 0,
    val receiptFiles: Int = 0,
    val validationWarnings: List<String> = emptyList(),
    val isValidStructure: Boolean = false,
) {
    val totalPersonalRecords: Int
        get() = personalAccounts + personalMembers + personalCategories + personalTransactions +
            personalBudgets + personalGoals + personalLoans + personalBills +
            personalInstallments + personalCommittees + personalRecurringRules +
            personalAssetsLiabilities + personalAttachments

    val totalBusinessRecords: Int
        get() = businessAccounts + businessCustomers + businessSuppliers +
            businessSales + businessPurchases + businessLedgerEntries
}

data class RecoveryProgress(
    val tested: Int,
    val total: Int,
)

sealed class RecoveryAttemptResult {
    data class Recovered(
        val decryptedJson: String,
        val summary: RecoveredRecordSummary,
        val matchedVariantLabel: String,
        val matchedPassphrase: String?,
    ) : RecoveryAttemptResult()

    data class NotFound(
        val testedCount: Int,
        val message: String,
    ) : RecoveryAttemptResult()

    data class Error(
        val message: String,
    ) : RecoveryAttemptResult()
}

/**
 * Strictly read-only, offline backup forensic inspector & AES-256-GCM passphrase recovery helper.
 * - Never modifies, overwrites, or deletes the original backup file.
 * - Never logs, persists, or transmits candidate passphrases.
 * - Never bypasses AES-GCM authentication tags or emits unverified plaintext.
 */
object BackupRecoveryTool {
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private val PLAINTEXT_MARKER_REGEX = Regex("\"(backupScope|accounts|transactions|ledgerEntries|familyMembers)\"")

    fun decodeFileBytesToText(bytes: ByteArray): String {
        val decoded = when {
            bytes.size >= 3 &&
                (bytes[0].toInt() and 0xFF) == 0xEF &&
                (bytes[1].toInt() and 0xFF) == 0xBB &&
                (bytes[2].toInt() and 0xFF) == 0xBF ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 &&
                (bytes[0].toInt() and 0xFF) == 0xFF &&
                (bytes[1].toInt() and 0xFF) == 0xFE ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 &&
                (bytes[0].toInt() and 0xFF) == 0xFE &&
                (bytes[1].toInt() and 0xFF) == 0xFF ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
        return SecurityManager.stripBomAndInvisible(decoded)
    }

    fun inspectBytes(bytes: ByteArray): BackupForensicReport {
        if (bytes.isEmpty()) {
            return BackupForensicReport(
                format = DetectedBackupFormat.EMPTY,
                byteSize = 0L,
                headerPreview = "",
                colonPartsCount = 0,
                base64Issue = "Selected file is empty (0 bytes).",
            )
        }
        val rawText = decodeFileBytesToText(bytes)
        return inspectText(rawText, bytes.size.toLong())
    }

    fun inspectText(rawText: String, byteSize: Long = rawText.toByteArray(Charsets.UTF_8).size.toLong()): BackupForensicReport {
        val trimmedRaw = SecurityManager.stripBomAndInvisible(rawText).trim().trim('"', '\'')
        if (trimmedRaw.isEmpty()) {
            return BackupForensicReport(
                format = DetectedBackupFormat.EMPTY,
                byteSize = byteSize,
                headerPreview = "",
                colonPartsCount = 0,
                base64Issue = "Selected file contains no readable data.",
            )
        }

        val unwrapped = SecurityManager.unwrapEncodedBackupPayload(trimmedRaw)
        val wasBase64Wrapped = unwrapped != trimmedRaw
        val safeHeader = unwrapped.take(12).replace("\r", "").replace("\n", "")
        val parts = unwrapped.split(":").map { it.trim() }

        val markerMatch = PLAINTEXT_MARKER_REGEX.find(trimmedRaw)
        val hasPlainFragment = markerMatch != null
        val fragmentHint = markerMatch?.let { "Found unencrypted JSON key: ${it.value}" }

        if (unwrapped.startsWith("FFBAK2:", ignoreCase = true)) {
            return runCatching {
                val env = Ffbak2Crypto.parseEnvelope(unwrapped)
                BackupForensicReport(
                    format = DetectedBackupFormat.FFBAK2,
                    byteSize = byteSize,
                    headerPreview = if (wasBase64Wrapped) "B64(FFBAK2)" else "FFBAK2",
                    colonPartsCount = parts.size,
                    saltLengthBytes = env.header.userWrap.salt.size,
                    ivLengthBytes = env.header.dataIv.size,
                    cipherLengthBytes = env.cipherBytes.size,
                    base64Valid = true,
                    containsPlaintextJsonFragment = hasPlainFragment,
                    plaintextFragmentHint = fragmentHint,
                    canAttemptPassphraseRecovery = true,
                    backupUserId = env.header.userId,
                    keyVersion = env.header.adminWrap?.keyVersion,
                    adminRecoveryEnabled = env.header.adminWrap != null,
                )
            }.getOrElse { err ->
                BackupForensicReport(
                    format = DetectedBackupFormat.FFBAK2,
                    byteSize = byteSize,
                    headerPreview = "FFBAK2",
                    colonPartsCount = parts.size,
                    base64Valid = false,
                    base64Issue = err.message ?: "Invalid or corrupted FFBAK2 backup envelope.",
                    containsPlaintextJsonFragment = hasPlainFragment,
                    plaintextFragmentHint = fragmentHint,
                    canAttemptPassphraseRecovery = false,
                )
            }
        }

        if (unwrapped.startsWith("FFBAK1:", ignoreCase = true)) {
            if (parts.size != 4) {
                return BackupForensicReport(
                    format = DetectedBackupFormat.FFBAK1,
                    byteSize = byteSize,
                    headerPreview = "FFBAK1",
                    colonPartsCount = parts.size,
                    base64Valid = false,
                    base64Issue = "Expected 4 colon-separated parts (FFBAK1:salt:iv:cipher), found ${parts.size}.",
                    containsPlaintextJsonFragment = hasPlainFragment,
                    plaintextFragmentHint = fragmentHint,
                    canAttemptPassphraseRecovery = false,
                )
            }
            val saltRes = decodePartWithDiagnostics("salt", parts[1])
            val ivRes = decodePartWithDiagnostics("iv", parts[2])
            val cipherRes = decodePartWithDiagnostics("ciphertext", parts[3])
            val firstIssue = saltRes.error ?: ivRes.error ?: cipherRes.error
                ?: when {
                    saltRes.bytes!!.size != 16 -> "Salt length is ${saltRes.bytes.size} bytes (expected 16 bytes)."
                    ivRes.bytes!!.size !in 12..16 -> "IV length is ${ivRes.bytes.size} bytes (expected 12–16 bytes)."
                    cipherRes.bytes!!.size < 16 -> "Ciphertext is only ${cipherRes.bytes.size} bytes (incomplete AES-GCM tag)."
                    else -> null
                }
            return BackupForensicReport(
                format = DetectedBackupFormat.FFBAK1,
                byteSize = byteSize,
                headerPreview = if (wasBase64Wrapped) "B64(FFBAK1)" else "FFBAK1",
                colonPartsCount = parts.size,
                saltLengthBytes = saltRes.bytes?.size,
                ivLengthBytes = ivRes.bytes?.size,
                cipherLengthBytes = cipherRes.bytes?.size,
                base64Valid = firstIssue == null,
                base64Issue = firstIssue,
                containsPlaintextJsonFragment = hasPlainFragment,
                plaintextFragmentHint = fragmentHint,
                canAttemptPassphraseRecovery = firstIssue == null,
            )
        }

        if (unwrapped.startsWith("FFAUTO1:", ignoreCase = true)) {
            return BackupForensicReport(
                format = DetectedBackupFormat.FFAUTO1,
                byteSize = byteSize,
                headerPreview = "FFAUTO1",
                colonPartsCount = parts.size,
                base64Issue = "FFAUTO1 uses Android Keystore hardware key bound to the original installation (deleted on uninstall).",
                containsPlaintextJsonFragment = hasPlainFragment,
                plaintextFragmentHint = fragmentHint,
                canAttemptPassphraseRecovery = false,
            )
        }

        if (unwrapped.startsWith("FFAUTO2:", ignoreCase = true)) {
            val saltRes = parts.getOrNull(1)?.let { decodePartWithDiagnostics("salt", it) }
            val ivRes = parts.getOrNull(2)?.let { decodePartWithDiagnostics("iv", it) }
            val cipherRes = parts.getOrNull(3)?.let { decodePartWithDiagnostics("ciphertext", it) }
            val issue = if (parts.size != 4) "Expected 4 parts for FFAUTO2." else saltRes?.error ?: ivRes?.error ?: cipherRes?.error
            return BackupForensicReport(
                format = DetectedBackupFormat.FFAUTO2,
                byteSize = byteSize,
                headerPreview = "FFAUTO2",
                colonPartsCount = parts.size,
                saltLengthBytes = saltRes?.bytes?.size,
                ivLengthBytes = ivRes?.bytes?.size,
                cipherLengthBytes = cipherRes?.bytes?.size,
                base64Valid = issue == null,
                base64Issue = issue,
                containsPlaintextJsonFragment = hasPlainFragment,
                plaintextFragmentHint = fragmentHint,
                canAttemptPassphraseRecovery = issue == null,
            )
        }

        if (unwrapped.startsWith("{")) {
            return BackupForensicReport(
                format = if (wasBase64Wrapped) DetectedBackupFormat.BASE64_JSON else DetectedBackupFormat.PLAINTEXT_JSON,
                byteSize = byteSize,
                headerPreview = if (wasBase64Wrapped) "B64(JSON)" else "{JSON}",
                colonPartsCount = parts.size,
                base64Valid = true,
                containsPlaintextJsonFragment = true,
                plaintextFragmentHint = fragmentHint ?: "Unencrypted JSON backup detected.",
                canAttemptPassphraseRecovery = true,
            )
        }

        val lower = unwrapped.lowercase(Locale.ROOT)
        if (lower.startsWith("date,") && lower.contains("amount") && lower.contains("account")) {
            return BackupForensicReport(
                format = DetectedBackupFormat.CSV_OR_TEXT,
                byteSize = byteSize,
                headerPreview = "CSV",
                colonPartsCount = parts.size,
                base64Issue = "CSV transaction export detected (no encryption passphrase required).",
                containsPlaintextJsonFragment = false,
                canAttemptPassphraseRecovery = false,
            )
        }

        return BackupForensicReport(
            format = DetectedBackupFormat.UNKNOWN,
            byteSize = byteSize,
            headerPreview = safeHeader,
            colonPartsCount = parts.size,
            base64Valid = false,
            base64Issue = "Unrecognized backup header. Expected FFBAK1:, FFAUTO1:/FFAUTO2:, JSON ({...}), or CSV.",
            containsPlaintextJsonFragment = hasPlainFragment,
            plaintextFragmentHint = fragmentHint,
            canAttemptPassphraseRecovery = false,
        )
    }

    fun expandCandidates(rawLines: List<String>, includeVariants: Boolean): List<Pair<String, String>> {
        val seen = linkedSetOf<String>()
        val result = mutableListOf<Pair<String, String>>()
        fun addIfNew(value: String, label: String) {
            if (value.isNotEmpty() && seen.add(value)) {
                result.add(value to label)
            }
        }
        for ((idx, raw) in rawLines.withIndex()) {
            val baseNum = idx + 1
            if (raw.isEmpty()) continue
            addIfNew(raw, "#$baseNum (exact)")
            if (!includeVariants) continue
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty() && trimmed != raw) addIfNew(trimmed, "#$baseNum (trimmed)")
            val seed = trimmed.ifEmpty { raw }
            val lower = seed.lowercase(Locale.ROOT)
            val upper = seed.uppercase(Locale.ROOT)
            val capitalized = seed.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
            }
            val noSpaces = seed.replace(" ", "")
            addIfNew(lower, "#$baseNum (lowercase)")
            addIfNew(upper, "#$baseNum (uppercase)")
            addIfNew(capitalized, "#$baseNum (capitalized)")
            if (noSpaces != seed) {
                addIfNew(noSpaces, "#$baseNum (no spaces)")
                addIfNew(noSpaces.lowercase(Locale.ROOT), "#$baseNum (no spaces lowercase)")
            }
        }
        return result
    }

    fun validateAndSummarizeJson(jsonString: String): RecoveredRecordSummary {
        val cleaned = SecurityManager.stripBomAndInvisible(jsonString).trim()
        val root = JSONObject(cleaned)
        val rawScope = root.optString("backupScope", "")
        val schemaVersion = root.optInt("schemaVersion", 0)
        val exportedAt = root.optLong("exportedAt", 0L)
        val warnings = mutableListOf<String>()

        fun arrCount(obj: JSONObject?, key: String): Int {
            if (obj == null || !obj.has(key)) return 0
            val a: JSONArray = obj.optJSONArray(key) ?: return 0
            return a.length()
        }

        val personalObj: JSONObject?
        val businessObj: JSONObject?
        val resolvedScope: String
        var valid = false

        when {
            rawScope == "UNIFIED_AADI_ERP" -> {
                resolvedScope = "UNIFIED_AADI_ERP"
                personalObj = root.optJSONObject("personal")
                businessObj = root.optJSONObject("business")
                valid = personalObj != null || businessObj != null
                if (personalObj != null && (!personalObj.has("accounts") || !personalObj.has("transactions"))) {
                    warnings.add("Personal section is missing accounts or transactions.")
                    valid = false
                }
                if (businessObj != null && (!businessObj.has("accounts") || !businessObj.has("ledgerEntries"))) {
                    warnings.add("Business section is missing accounts or ledgerEntries.")
                    valid = false
                }
            }
            rawScope == "BUSINESS" -> {
                resolvedScope = "BUSINESS"
                personalObj = null
                businessObj = root
                valid = root.has("accounts") && root.has("ledgerEntries")
                if (!valid) warnings.add("Business backup is missing accounts or ledgerEntries.")
            }
            rawScope == "PERSONAL" || (root.has("accounts") && root.has("transactions")) -> {
                resolvedScope = "PERSONAL"
                personalObj = root
                businessObj = null
                valid = root.has("accounts") && root.has("transactions")
                if (!valid) warnings.add("Personal backup is missing accounts or transactions.")
            }
            else -> {
                resolvedScope = rawScope.ifBlank { "UNKNOWN" }
                personalObj = null
                businessObj = null
                warnings.add("Unrecognized backup JSON scope.")
            }
        }

        if (schemaVersion <= 0) {
            warnings.add("Missing schemaVersion field (legacy structure).")
        }

        return RecoveredRecordSummary(
            detectedScope = resolvedScope,
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAt,
            personalAccounts = arrCount(personalObj, "accounts"),
            personalMembers = arrCount(personalObj, "familyMembers"),
            personalCategories = arrCount(personalObj, "categories"),
            personalTransactions = arrCount(personalObj, "transactions"),
            personalBudgets = arrCount(personalObj, "budgets"),
            personalGoals = arrCount(personalObj, "goals"),
            personalLoans = arrCount(personalObj, "loans"),
            personalBills = arrCount(personalObj, "bills"),
            personalInstallments = arrCount(personalObj, "installments"),
            personalCommittees = arrCount(personalObj, "committees"),
            personalRecurringRules = arrCount(personalObj, "recurringRules"),
            personalAssetsLiabilities = arrCount(personalObj, "assetsLiabilities"),
            personalAttachments = arrCount(personalObj, "attachments"),
            businessAccounts = arrCount(businessObj, "accounts"),
            businessCustomers = arrCount(businessObj, "customers"),
            businessSuppliers = arrCount(businessObj, "suppliers"),
            businessSales = arrCount(businessObj, "sales"),
            businessPurchases = arrCount(businessObj, "purchases"),
            businessLedgerEntries = arrCount(businessObj, "ledgerEntries"),
            receiptFiles = arrCount(root, "receiptFiles"),
            validationWarnings = warnings,
            isValidStructure = valid,
        )
    }

    suspend fun attemptRecovery(
        rawText: String,
        rawCandidateLines: List<String>,
        includeVariants: Boolean = true,
        fallbackKeySeed: String? = null,
        onProgress: (RecoveryProgress) -> Unit = {},
    ): RecoveryAttemptResult {
        val unwrapped = SecurityManager.unwrapEncodedBackupPayload(rawText)
        val report = inspectText(unwrapped)

        // Direct unencrypted/Base64-wrapped JSON recovery (no passphrase required)
        if (report.format == DetectedBackupFormat.PLAINTEXT_JSON || report.format == DetectedBackupFormat.BASE64_JSON) {
            return runCatching {
                val summary = validateAndSummarizeJson(unwrapped)
                if (!summary.isValidStructure) {
                    RecoveryAttemptResult.Error(
                        summary.validationWarnings.firstOrNull() ?: "JSON backup structure is incomplete."
                    )
                } else {
                    RecoveryAttemptResult.Recovered(
                        decryptedJson = unwrapped,
                        summary = summary,
                        matchedVariantLabel = "Unencrypted JSON",
                        matchedPassphrase = null,
                    )
                }
            }.getOrElse { RecoveryAttemptResult.Error("Invalid JSON backup: ${it.message}") }
        }

        // Fallback-seed snapshot recovery (only works if original FFAUTO2 used known packageName seed)
        if (report.format == DetectedBackupFormat.FFAUTO2) {
            val seed = fallbackKeySeed?.takeIf { it.isNotBlank() }
            if (seed != null) {
                val unsealed = runCatching {
                    SecurityManager.unsealWithKeystore(unwrapped, fallbackKeySeed = seed)
                }.getOrNull()
                if (unsealed != null) {
                    val summary = runCatching { validateAndSummarizeJson(unsealed) }.getOrNull()
                    if (summary != null && summary.isValidStructure) {
                        return RecoveryAttemptResult.Recovered(
                            decryptedJson = unsealed,
                            summary = summary,
                            matchedVariantLabel = "App Fallback Seed (FFAUTO2)",
                            matchedPassphrase = null,
                        )
                    }
                }
            }
            return RecoveryAttemptResult.NotFound(
                testedCount = if (seed != null) 1 else 0,
                message = "Could not unseal FFAUTO2 snapshot with the app fallback seed.",
            )
        }

        if (report.format == DetectedBackupFormat.FFBAK2) {
            if (!report.base64Valid) {
                return RecoveryAttemptResult.Error(
                    report.base64Issue ?: "FFBAK2 backup file is incomplete or corrupted."
                )
            }
            val candidates = expandCandidates(rawCandidateLines, includeVariants = includeVariants)
            if (candidates.isEmpty()) {
                return RecoveryAttemptResult.Error("Enter at least one possible passphrase to test.")
            }
            var tested = 0
            for ((candidate, label) in candidates) {
                currentCoroutineContext().ensureActive()
                tested++
                onProgress(RecoveryProgress(tested = tested, total = candidates.size))
                val decrypted = try {
                    Ffbak2Crypto.decryptWithPassphrase(unwrapped, candidate)
                } catch (_: IllegalArgumentException) {
                    continue
                } catch (e: Exception) {
                    return RecoveryAttemptResult.Error("Decryption error: ${e.message ?: "unknown"}")
                }
                val summary = runCatching { validateAndSummarizeJson(decrypted) }.getOrNull()
                if (summary != null && summary.isValidStructure) {
                    return RecoveryAttemptResult.Recovered(
                        decryptedJson = decrypted,
                        summary = summary,
                        matchedVariantLabel = label,
                        matchedPassphrase = candidate,
                    )
                }
                return RecoveryAttemptResult.Error(
                    "Passphrase matched AES-GCM tag, but recovered content is not a valid BATVIO JSON archive."
                )
            }
            return RecoveryAttemptResult.NotFound(
                testedCount = tested,
                message = "Tested $tested passphrase candidate(s); none matched the FFBAK2 envelope.",
            )
        }

        if (report.format != DetectedBackupFormat.FFBAK1) {
            return RecoveryAttemptResult.Error(
                report.base64Issue ?: "Unsupported backup format for passphrase recovery."
            )
        }
        if (!report.base64Valid) {
            return RecoveryAttemptResult.Error(
                report.base64Issue ?: "Backup file Base64 payload is incomplete or corrupted."
            )
        }

        val candidates = expandCandidates(rawCandidateLines, includeVariants = includeVariants)
        if (candidates.isEmpty()) {
            return RecoveryAttemptResult.Error("Enter at least one possible passphrase to test.")
        }

        val parts = unwrapped.split(":").map { it.trim() }
        val salt = decodePartWithDiagnostics("salt", parts[1]).bytes
            ?: return RecoveryAttemptResult.Error("Could not decode backup salt.")
        val iv = decodePartWithDiagnostics("iv", parts[2]).bytes
            ?: return RecoveryAttemptResult.Error("Could not decode backup IV.")
        val cipherBytes = decodePartWithDiagnostics("ciphertext", parts[3]).bytes
            ?: return RecoveryAttemptResult.Error("Could not decode backup ciphertext.")

        val keyFactory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(128, iv)

        var tested = 0
        for ((candidate, label) in candidates) {
            currentCoroutineContext().ensureActive()
            tested++
            onProgress(RecoveryProgress(tested = tested, total = candidates.size))
            val decrypted = try {
                val spec = PBEKeySpec(candidate.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
                val keyBytes = keyFactory.generateSecret(spec).encoded
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), gcmSpec)
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            } catch (_: AEADBadTagException) {
                continue
            } catch (e: Exception) {
                return RecoveryAttemptResult.Error("Decryption error: ${e.message ?: "unknown"}")
            }

            // AES-GCM authentication succeeded — now strictly validate JSON structure before accepting.
            val summary = runCatching { validateAndSummarizeJson(decrypted) }.getOrNull()
            if (summary != null && summary.isValidStructure) {
                return RecoveryAttemptResult.Recovered(
                    decryptedJson = decrypted,
                    summary = summary,
                    matchedVariantLabel = label,
                    matchedPassphrase = candidate,
                )
            }
            return RecoveryAttemptResult.Error(
                "Passphrase matched AES-GCM tag, but recovered content is not a valid BATVIO JSON archive."
            )
        }

        return RecoveryAttemptResult.NotFound(
            testedCount = tested,
            message = "Tested $tested passphrase candidate(s); none matched the AES-256-GCM authentication tag.",
        )
    }

    private data class DecodePartResult(val bytes: ByteArray? = null, val error: String? = null)

    private fun decodePartWithDiagnostics(partName: String, raw: String): DecodePartResult {
        val strict = runCatching { SecurityManager.decodeBase64Strict(raw) }
        if (strict.isSuccess) return DecodePartResult(bytes = strict.getOrThrow())
        val flex = runCatching { SecurityManager.decodeBase64Flexible(raw, replaceSpaceWithPlus = false) }
        if (flex.isSuccess) return DecodePartResult(bytes = flex.getOrThrow())
        if (raw.contains(' ')) {
            val flexSpace = runCatching { SecurityManager.decodeBase64Flexible(raw, replaceSpaceWithPlus = true) }
            if (flexSpace.isSuccess) return DecodePartResult(bytes = flexSpace.getOrThrow())
        }
        val msg = flex.exceptionOrNull()?.message ?: strict.exceptionOrNull()?.message ?: "invalid Base64 data"
        return DecodePartResult(error = "$partName: $msg")
    }
}
