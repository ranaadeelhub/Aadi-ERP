package com.example.data.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Provides salted PBKDF2-HMAC-SHA256 PIN hashing (never plain text),
 * passphrase-based AES-256-GCM encrypted backup encryption/decryption,
 * and Android Keystore hardware-backed AES-256-GCM key management.
 */
object SecurityManager {
    private const val PBKDF2_ALGO = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val KEYSTORE_ALIAS = "family_finance_master_key"

    fun generateSaltBase64(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(PBKDF2_ALGO)
        val bytes = factory.generateSecret(spec).encoded
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, expectedHashBase64: String, saltBase64: String): Boolean {
        val candidate = Base64.decode(hashPin(pin, saltBase64), Base64.NO_WRAP)
        val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
        return MessageDigest.isEqual(candidate, expected)
    }

    fun encryptWithPassphrase(plainText: String, passphrase: String): String {
        require(passphrase.isNotBlank()) { "Passphrase required" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return listOf(
            "FFBAK1",
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(iv, Base64.NO_WRAP),
            Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
        ).joinToString(":")
    }

    fun stripBomAndInvisible(input: String): String =
        input
            .replace("\uFEFF", "")
            .replace("\u200B", "")
            .replace("\u200C", "")
            .replace("\u200D", "")
            .replace("\u2060", "")
            .replace("\u0000", "")

    /**
     * If a backup file was accidentally wrapped in an extra Base64 layer by a transfer
     * tool or mail/messaging app, unwraps it once when the decoded UTF-8 text starts
     * with `FFBAK2:`, `FFBAK1:`, or `{`. Returns the cleaned input unchanged otherwise.
     */
    fun unwrapEncodedBackupPayload(raw: String): String {
        val cleaned = stripBomAndInvisible(raw).trim().trim('"', '\'')
        if (
            cleaned.startsWith("FFBAK2:", ignoreCase = true) ||
            cleaned.startsWith("FFBAK1:", ignoreCase = true) ||
            cleaned.startsWith("{")
        ) {
            return cleaned
        }
        if (cleaned.isEmpty()) return cleaned
        val decoded = runCatching {
            String(decodeBase64Flexible(cleaned), Charsets.UTF_8)
        }.getOrNull()?.let { stripBomAndInvisible(it).trim().trim('"', '\'') }
        return if (
            decoded != null && (
                decoded.startsWith("FFBAK2:", ignoreCase = true) ||
                decoded.startsWith("FFBAK1:", ignoreCase = true) ||
                decoded.startsWith("{")
            )
        ) {
            decoded
        } else {
            cleaned
        }
    }

    /**
     * Exact strict inverse of `Base64.encodeToString(bytes, Base64.NO_WRAP)`.
     * Strips only BOM/invisible characters and ASCII/NBSP whitespace, validates the
     * standard Base64 alphabet, padding placement, and block length, and decodes cleanly.
     */
    fun decodeBase64Strict(raw: String): ByteArray {
        val s = stripBomAndInvisible(raw)
            .replace(" ", "")
            .replace("\r", "")
            .replace("\n", "")
            .replace("\t", "")
            .replace("\u00A0", "")
        require(s.isNotEmpty()) {
            "Backup file appears empty or corrupted (missing Base64 data)."
        }
        val firstPad = s.indexOf('=')
        if (firstPad != -1) {
            val padSuffix = s.substring(firstPad)
            if (padSuffix.length > 2 || padSuffix.any { it != '=' }) {
                throw IllegalArgumentException(
                    "Backup file appears corrupted or incomplete (invalid Base64 data)."
                )
            }
        }
        val bodyEnd = if (firstPad == -1) s.length else firstPad
        for (i in 0 until bodyEnd) {
            val ch = s[i]
            val ok = ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '+' || ch == '/'
            if (!ok) {
                throw IllegalArgumentException(
                    "Backup file appears corrupted or incomplete (invalid Base64 data)."
                )
            }
        }
        if (s.length % 4 != 0) {
            val unpaddedLen = bodyEnd
            if (unpaddedLen % 4 == 1) {
                throw IllegalArgumentException(
                    "Backup file appears corrupted or incomplete (truncated Base64 data). Please try another copy of your backup file."
                )
            }
            throw IllegalArgumentException(
                "Backup file appears corrupted or incomplete (invalid Base64 data)."
            )
        }
        return try {
            Base64.decode(s, Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException(
                "Backup file appears corrupted or incomplete (invalid Base64 data).",
                e
            )
        }
    }

    /**
     * Decodes Base64 strings exported by older app versions or modified in transit
     * (BOM, line wraps, spaces, URL-safe `-`/`_`, percent-escaped `%2B`/`%2F`/`%3D`,
     * missing `=` padding, or wrapping quotes/punctuation) without silently hiding
     * genuinely corrupted non-Base64 characters.
     */
    fun decodeBase64Flexible(raw: String, replaceSpaceWithPlus: Boolean = false): ByteArray {
        var s = stripBomAndInvisible(raw)
        // When recovering space-for-'+' mangling, preserve leading/trailing ASCII spaces
        // so '+' characters at the start or end of salt/IV/ciphertext are not lost.
        s = if (replaceSpaceWithPlus) s.trim('\r', '\n', '\t') else s.trim()
        // Remove wrapping quotes or trailing punctuation added by messaging/mail apps
        s = s.trim('"', '\'', ';', ',', '.')
        // Replace literal escaped newline/tab sequences if present
        s = s.replace("\\r", "").replace("\\n", "").replace("\\t", "")
        // Undo percent-encoding for Base64 special chars if present
        if (s.contains('%')) {
            s = s.replace("%2B", "+", ignoreCase = true)
                .replace("%2F", "/", ignoreCase = true)
                .replace("%3D", "=", ignoreCase = true)
        }
        // Convert URL-safe Base64 alphabet to standard Base64
        s = s.replace('-', '+').replace('_', '/')
        // Handle whitespace (either strip or convert spaces to '+' for form-encoded recovery)
        s = s.replace("\r", "").replace("\n", "").replace("\t", "").replace("\u00A0", " ")
        s = if (replaceSpaceWithPlus) {
            s.replace(' ', '+').filter { !it.isWhitespace() }
        } else {
            s.filter { !it.isWhitespace() }
        }
        require(s.isNotEmpty()) {
            "Backup file appears empty or corrupted (missing Base64 data)."
        }
        val firstPad = s.indexOf('=')
        if (firstPad != -1 && s.substring(firstPad).any { it != '=' }) {
            throw IllegalArgumentException(
                "Backup file appears corrupted or incomplete (invalid Base64 data)."
            )
        }
        val unpadded = s.replace("=", "")
        require(unpadded.isNotEmpty()) {
            "Backup file appears empty or corrupted (missing Base64 data)."
        }
        for (ch in unpadded) {
            val ok = ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch == '+' || ch == '/'
            if (!ok) {
                throw IllegalArgumentException(
                    "Backup file appears corrupted or incomplete (invalid Base64 data)."
                )
            }
        }
        val remainder = unpadded.length % 4
        if (remainder == 1) {
            throw IllegalArgumentException(
                "Backup file appears corrupted or incomplete (truncated Base64 data). Please try another copy of your backup file."
            )
        }
        val padded = when (remainder) {
            2 -> "$unpadded=="
            3 -> "$unpadded="
            else -> unpadded
        }
        return try {
            Base64.decode(padded, Base64.NO_WRAP)
        } catch (e: IllegalArgumentException) {
            throw IllegalArgumentException(
                "Backup file appears corrupted or incomplete (invalid Base64 data).",
                e
            )
        }
    }

    private fun decryptAesGcm(
        salt: ByteArray,
        iv: ByteArray,
        cipherBytes: ByteArray,
        passphrase: String,
    ): String {
        require(salt.size == 16 && iv.size in 12..16 && cipherBytes.size >= 16) {
            "Backup file header or data is incomplete or corrupted."
        }
        val key = deriveAesKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    private fun decryptWithPassphraseCandidates(
        salt: ByteArray,
        iv: ByteArray,
        cipherBytes: ByteArray,
        passphrase: String,
    ): String {
        return try {
            decryptAesGcm(salt, iv, cipherBytes, passphrase)
        } catch (e: javax.crypto.AEADBadTagException) {
            val trimmed = passphrase.trim()
            if (trimmed.isNotEmpty() && trimmed != passphrase) {
                decryptAesGcm(salt, iv, cipherBytes, trimmed)
            } else {
                throw e
            }
        }
    }

    fun decryptWithPassphrase(payload: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Passphrase required" }
        val cleaned = unwrapEncodedBackupPayload(payload)
        if (cleaned.startsWith("FFBAK2:", ignoreCase = true)) {
            return Ffbak2Crypto.decryptWithPassphrase(cleaned, passphrase)
        }
        val parts = cleaned.split(":").map { it.trim() }
        require(parts.size == 4 && parts[0].equals("FFBAK1", ignoreCase = true)) {
            "Invalid encrypted backup format. Please select a valid .ffbak backup file."
        }
        // Keep un-trimmed parts so leading/trailing spaces produced by '+' -> ' ' mangling can be recovered.
        val rawCandidate = stripBomAndInvisible(payload).trim('\r', '\n', '\t', '"', '\'')
        val rawParts = rawCandidate.split(":")
        val hasRawParts = rawParts.size == 4 && rawParts[0].trim().equals("FFBAK1", ignoreCase = true)
        val anyPartContainsSpace =
            parts[1].contains(' ') || parts[2].contains(' ') || parts[3].contains(' ') ||
                (hasRawParts && (rawParts[1].contains(' ') || rawParts[2].contains(' ') || rawParts[3].contains(' ')))

        // 1. Strict decode first (exact match for BATVIO Base64.NO_WRAP exports).
        var lastError: Throwable? = null
        var authFailure: javax.crypto.AEADBadTagException? = null
        val strictAttempt = runCatching {
            val salt = decodeBase64Strict(parts[1])
            val iv = decodeBase64Strict(parts[2])
            val cipherBytes = decodeBase64Strict(parts[3])
            decryptWithPassphraseCandidates(salt, iv, cipherBytes, passphrase)
        }
        if (strictAttempt.isSuccess) return strictAttempt.getOrThrow()
        lastError = strictAttempt.exceptionOrNull()
        if (lastError is javax.crypto.AEADBadTagException) {
            authFailure = lastError
            if (!anyPartContainsSpace) {
                throw IllegalArgumentException("Incorrect backup passphrase or modified backup file.", lastError)
            }
        }

        // 2. Flexible compatibility recovery for older/transport-modified backups.
        val attempts = buildList {
            add(parts to false)
            if (anyPartContainsSpace) {
                add((if (hasRawParts) rawParts else parts) to true)
            }
        }
        for ((candidateParts, replaceSpace) in attempts) {
            val attempt = runCatching {
                val salt = decodeBase64Flexible(candidateParts[1], replaceSpaceWithPlus = replaceSpace)
                val iv = decodeBase64Flexible(candidateParts[2], replaceSpaceWithPlus = replaceSpace)
                val cipherBytes = decodeBase64Flexible(candidateParts[3], replaceSpaceWithPlus = replaceSpace)
                decryptWithPassphraseCandidates(salt, iv, cipherBytes, passphrase)
            }
            if (attempt.isSuccess) return attempt.getOrThrow()
            val err = attempt.exceptionOrNull()
            if (err is javax.crypto.AEADBadTagException) {
                authFailure = err
            }
            lastError = err
        }
        authFailure?.let {
            throw IllegalArgumentException("Incorrect backup passphrase or modified backup file.", it)
        }
        when (val err = lastError) {
            is IllegalArgumentException -> throw err
            else -> throw IllegalArgumentException(
                err?.message?.takeIf { it.isNotBlank() } ?: "Could not decrypt backup file.",
                err
            )
        }
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val bytes = SecretKeyFactory.getInstance(PBKDF2_ALGO).generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    fun normalizeRecoveryAnswer(answer: String): String =
        answer.trim().lowercase(java.util.Locale.ROOT)

    fun sealWithKeystore(plainText: String, fallbackKeySeed: String? = null): String {
        val ksKey = getOrCreateKeystoreSecretKey()
        if (ksKey != null) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, ksKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            return listOf(
                "FFAUTO1",
                Base64.encodeToString(iv, Base64.NO_WRAP),
                Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            ).joinToString(":")
        }
        val seed = fallbackKeySeed?.takeIf { it.isNotBlank() }
            ?: error("AndroidKeyStore unavailable and no fallback seed supplied")
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveAesKey(seed, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return listOf(
            "FFAUTO2",
            Base64.encodeToString(salt, Base64.NO_WRAP),
            Base64.encodeToString(iv, Base64.NO_WRAP),
            Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
        ).joinToString(":")
    }

    fun unsealWithKeystore(payload: String, fallbackKeySeed: String? = null): String {
        val parts = stripBomAndInvisible(payload).trim().split(":").map { it.trim() }
        return when (parts.firstOrNull()?.uppercase(java.util.Locale.ROOT)) {
            "FFAUTO1" -> {
                require(parts.size == 3) { "Invalid auto-backup payload" }
                val ksKey = getOrCreateKeystoreSecretKey() ?: error("Keystore key unavailable")
                val iv = decodeBase64Flexible(parts[1])
                val cipherBytes = decodeBase64Flexible(parts[2])
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, ksKey, GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            }
            "FFAUTO2" -> {
                require(parts.size == 4) { "Invalid auto-backup payload" }
                val seed = fallbackKeySeed?.takeIf { it.isNotBlank() }
                    ?: error("Fallback key seed required")
                val salt = decodeBase64Flexible(parts[1])
                val iv = decodeBase64Flexible(parts[2])
                val cipherBytes = decodeBase64Flexible(parts[3])
                val key = deriveAesKey(seed, salt)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            }
            else -> error("Unsupported auto-backup format")
        }
    }

    fun getOrCreateKeystoreSecretKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                "AndroidKeyStore"
            )
            keyGenerator.init(
                KeyGenParameterSpec.Builder(
                    KEYSTORE_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            keyGenerator.generateKey()
        }.getOrNull()
    }
}
