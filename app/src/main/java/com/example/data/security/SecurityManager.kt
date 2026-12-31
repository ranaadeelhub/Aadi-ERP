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
     * Decodes Base64 strings exported by older app versions or modified in transit
     * (BOM, line wraps, spaces, URL-safe `-`/`_`, percent-escaped `%2B`/`%2F`/`%3D`,
     * missing/extra `=` padding, or wrapping quotes/punctuation).
     */
    fun decodeBase64Flexible(raw: String, replaceSpaceWithPlus: Boolean = false): ByteArray {
        var s = stripBomAndInvisible(raw).trim()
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
        s = s.replace("\r", "").replace("\n", "").replace("\t", "")
        s = if (replaceSpaceWithPlus) {
            s.replace(' ', '+').filter { !it.isWhitespace() }
        } else {
            s.filter { !it.isWhitespace() }
        }
        // Remove any remaining stray non-Base64 characters (except '=')
        s = s.filter { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '+' || it == '/' || it == '=' }
        // Normalize padding: strip existing '=' and re-pad cleanly
        val unpadded = s.replace("=", "")
        require(unpadded.isNotEmpty()) {
            "Backup file appears empty or corrupted (missing Base64 data)."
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
        return Base64.decode(padded, Base64.DEFAULT)
    }

    fun decryptWithPassphrase(payload: String, passphrase: String): String {
        val cleaned = stripBomAndInvisible(payload).trim().trim('"', '\'')
        val parts = cleaned.split(":").map { it.trim() }
        require(parts.size == 4 && parts[0].equals("FFBAK1", ignoreCase = true)) {
            "Invalid encrypted backup format. Please select a valid .ffbak backup file."
        }
        val strategies = listOf(false, true)
        var lastError: Throwable? = null
        for (replaceSpace in strategies) {
            val attempt = runCatching {
                val salt = decodeBase64Flexible(parts[1], replaceSpaceWithPlus = replaceSpace)
                val iv = decodeBase64Flexible(parts[2], replaceSpaceWithPlus = replaceSpace)
                val cipherBytes = decodeBase64Flexible(parts[3], replaceSpaceWithPlus = replaceSpace)
                require(salt.size == 16 && iv.size in 12..16 && cipherBytes.isNotEmpty()) {
                    "Backup file header or data is incomplete or corrupted."
                }
                val key = deriveAesKey(passphrase, salt)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            }
            if (attempt.isSuccess) return attempt.getOrThrow()
            lastError = attempt.exceptionOrNull()
            // Wrong passphrase won't be fixed by retrying with space-to-plus if strict decode already passed
            if (lastError is javax.crypto.AEADBadTagException && !replaceSpace && !parts[3].contains(' ')) {
                break
            }
        }
        when (val err = lastError) {
            is javax.crypto.AEADBadTagException ->
                throw IllegalArgumentException("Incorrect backup passphrase or modified backup file.", err)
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
