package com.example.data.security

import android.util.Base64
import org.json.JSONObject
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/**
 * Public-key specification used to wrap per-backup DEKs for authorized admin recovery.
 *
 * SECURITY: Only X.509/SPKI **public** keys are permitted here.
 * Private keys must NEVER be included in the APK, source code, GitHub, Firebase config, or user devices.
 */
data class AdminPublicKeySpec(
    val keyVersion: String,
    val publicKeySpkiBase64: String,
    val algorithm: String = Ffbak2Crypto.ADMIN_WRAP_ALG,
) {
    init {
        require(keyVersion.isNotBlank()) { "Admin key version cannot be blank." }
        require(algorithm == Ffbak2Crypto.ADMIN_WRAP_ALG) {
            "Unsupported admin wrapping algorithm: $algorithm"
        }
    }
}

/**
 * Holds versioned **public** keys only for FFBAK2 admin-assisted recovery.
 *
 * Provisioning workflow (run offline by the owner):
 *   1. python3 tools/ffbak2_admin_recovery.py generate-keypair --key-version v1 --out-dir ./offline_keys
 *   2. Store the encrypted private key strictly offline (never commit or ship it).
 *   3. Register ONLY the printed SPKI public key below (or via configurePublicKey at app startup)
 *      under its keyVersion (e.g. "v1", then "v2" on key rotation).
 */
object AdminRecoveryKeyRegistry {
    @Volatile
    private var activeVersion: String = "v1"

    @Volatile
    private var publicKeys: Map<String, AdminPublicKeySpec> = emptyMap()

    fun activeKeyVersion(): String = activeVersion

    fun activePublicKeyOrNull(): AdminPublicKeySpec? = publicKeys[activeVersion]

    fun getPublicKey(version: String): AdminPublicKeySpec? = publicKeys[version]

    fun configuredVersions(): Set<String> = publicKeys.keys.toSet()

    /**
     * Registers or rotates a validated RSA **public** key (>= 2048 bits).
     * Rejects PEM private keys and weak key sizes.
     */
    fun registerPublicKey(spec: AdminPublicKeySpec, makeActive: Boolean = true) {
        // Validate strictly before storing.
        Ffbak2Crypto.parseRsaPublicKey(spec.publicKeySpkiBase64)
        publicKeys = publicKeys + (spec.keyVersion to spec)
        if (makeActive) {
            activeVersion = spec.keyVersion
        }
    }

    /** Clears runtime-registered keys (useful for tests or disabling admin escrow). */
    fun clear() {
        publicKeys = emptyMap()
        activeVersion = "v1"
    }
}

data class Ffbak2UserWrap(
    val algorithm: String,
    val kdf: String,
    val iterations: Int,
    val salt: ByteArray,
    val iv: ByteArray,
    val wrappedDek: ByteArray,
)

data class Ffbak2AdminWrap(
    val algorithm: String,
    val keyVersion: String,
    val wrappedDek: ByteArray,
)

data class Ffbak2Header(
    val version: Int,
    val format: String,
    val userId: String,
    val dataAlgorithm: String,
    val createdAtMillis: Long,
    val dataIv: ByteArray,
    val dataIvBase64: String,
    val userWrap: Ffbak2UserWrap,
    val adminWrap: Ffbak2AdminWrap?,
)

data class Ffbak2Envelope(
    val header: Ffbak2Header,
    val headerBytes: ByteArray,
    val cipherBytes: ByteArray,
)

/**
 * BATVIO FFBAK2 Envelope Encryption Engine.
 *
 * File format:
 *   FFBAK2:<base64(headerJsonUtf8)>:<base64(ciphertext || 16-byte GCM tag)>
 *
 * Security design:
 *   - Fresh random 256-bit Data Encryption Key (DEK) per backup export.
 *   - Financial JSON encrypted with AES-256-GCM (12-byte random IV, 128-bit auth tag).
 *   - The EXACT decoded header JSON bytes are supplied as AAD to AES-256-GCM on the payload,
 *     authenticating userId, algorithms, keyVersion, userWrap, adminWrap, createdAt, and dataIv.
 *   - User wrap: PBKDF2WithHmacSHA256 (100,000 iterations default, random 16-byte salt) ->
 *     AES-256-GCM (12-byte random IV, 128-bit tag) wrapping the DEK with metadata AAD.
 *   - Admin wrap (optional until public key is provisioned): RSA-OAEP with SHA-256 and
 *     explicit MGF1(SHA-256) wrapping the DEK using the versioned Admin Public Key only.
 */
object Ffbak2Crypto {
    const val FORMAT_PREFIX = "FFBAK2"
    const val FORMAT_VERSION = 2
    const val DATA_ALG = "AES-256-GCM"
    const val USER_WRAP_KDF = "PBKDF2WithHmacSHA256"
    const val DEFAULT_KDF_ITERATIONS = 100_000
    const val MIN_KDF_ITERATIONS = 100_000
    const val MAX_KDF_ITERATIONS = 2_000_000
    const val ADMIN_WRAP_ALG = "RSA-OAEP-256"

    private const val DEK_BYTES = 32
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128
    private const val MIN_RSA_KEY_BITS = 2048

    private val OAEP_SHA256_SPEC = OAEPParameterSpec(
        "SHA-256",
        "MGF1",
        MGF1ParameterSpec.SHA256,
        PSource.PSpecified.DEFAULT,
    )

    fun isFfbak2(payload: String): Boolean {
        val cleaned = SecurityManager.stripBomAndInvisible(payload).trim().trim('"', '\'')
        return cleaned.startsWith("$FORMAT_PREFIX:", ignoreCase = true)
    }

    fun encrypt(
        plainText: String,
        passphrase: String,
        userId: String = "local",
        adminPublicKey: AdminPublicKeySpec? = AdminRecoveryKeyRegistry.activePublicKeyOrNull(),
        kdfIterations: Int = DEFAULT_KDF_ITERATIONS,
        createdAtMillis: Long = System.currentTimeMillis(),
    ): String {
        require(passphrase.isNotBlank()) { "Backup password cannot be empty." }
        require(kdfIterations in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            "Unsupported PBKDF2 iteration count: $kdfIterations"
        }
        val cleanUserId = userId.trim().ifBlank { "local" }
        val rng = SecureRandom()
        val dek = ByteArray(DEK_BYTES).also { rng.nextBytes(it) }
        val dataIv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val wrapIv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val dataIvB64 = Base64.encodeToString(dataIv, Base64.NO_WRAP)
        val keyVersion = adminPublicKey?.keyVersion.orEmpty()

        var kekBytes: ByteArray? = null
        try {
            // A. Wrap DEK with password-derived AES-256-GCM key + canonical metadata AAD
            kekBytes = deriveKekBytes(passphrase, salt, kdfIterations)
            val userWrapAad = buildUserWrapAad(cleanUserId, keyVersion, kdfIterations, dataIvB64)
            val wrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
            wrapCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(kekBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, wrapIv))
            wrapCipher.updateAAD(userWrapAad)
            val userWrappedDek = wrapCipher.doFinal(dek)

            // B. Optional asymmetric wrap of DEK with Admin Public Key (RSA-OAEP SHA-256 / MGF1-SHA-256)
            val adminWrapJson = if (adminPublicKey != null) {
                val pubKey = parseRsaPublicKey(adminPublicKey.publicKeySpkiBase64)
                val rsaCipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
                rsaCipher.init(Cipher.ENCRYPT_MODE, pubKey, OAEP_SHA256_SPEC)
                val adminWrappedDek = rsaCipher.doFinal(dek)
                JSONObject().apply {
                    put("alg", ADMIN_WRAP_ALG)
                    put("keyVersion", adminPublicKey.keyVersion)
                    put("wrappedDek", Base64.encodeToString(adminWrappedDek, Base64.NO_WRAP))
                }
            } else {
                null
            }

            // Build complete header JSON BEFORE encrypting payload so exact headerBytes act as AAD
            val headerJson = JSONObject().apply {
                put("v", FORMAT_VERSION)
                put("format", FORMAT_PREFIX)
                put("userId", cleanUserId)
                put("alg", DATA_ALG)
                put("createdAt", createdAtMillis)
                put("dataIv", dataIvB64)
                put("userWrap", JSONObject().apply {
                    put("alg", DATA_ALG)
                    put("kdf", USER_WRAP_KDF)
                    put("iterations", kdfIterations)
                    put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                    put("iv", Base64.encodeToString(wrapIv, Base64.NO_WRAP))
                    put("wrappedDek", Base64.encodeToString(userWrappedDek, Base64.NO_WRAP))
                })
                if (adminWrapJson != null) {
                    put("adminWrap", adminWrapJson)
                }
            }

            val headerBytes = headerJson.toString().toByteArray(Charsets.UTF_8)

            // Encrypt financial payload with fresh DEK and authenticate full headerBytes via AAD
            val dataCipher = Cipher.getInstance("AES/GCM/NoPadding")
            dataCipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, dataIv))
            dataCipher.updateAAD(headerBytes)
            val cipherBytes = dataCipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

            return listOf(
                FORMAT_PREFIX,
                Base64.encodeToString(headerBytes, Base64.NO_WRAP),
                Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            ).joinToString(":")
        } finally {
            dek.fill(0)
            kekBytes?.fill(0)
        }
    }

    fun parseEnvelope(payload: String): Ffbak2Envelope {
        val cleaned = SecurityManager.unwrapEncodedBackupPayload(payload)
        val parts = cleaned.split(":").map { it.trim() }
        require(parts.size == 3 && parts[0].equals(FORMAT_PREFIX, ignoreCase = true)) {
            "Invalid FFBAK2 backup format. Expected FFBAK2:<header>:<ciphertext>."
        }
        val headerBytes = decodePart(parts[1])
        val cipherBytes = decodePart(parts[2])
        require(cipherBytes.size >= 16) {
            "Backup file appears corrupted or incomplete (truncated ciphertext)."
        }

        val json = try {
            JSONObject(String(headerBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            throw IllegalArgumentException("Backup file header is corrupted or invalid JSON.", e)
        }

        val version = json.optInt("v", -1)
        val format = json.optString("format", "")
        require(version == FORMAT_VERSION && format == FORMAT_PREFIX) {
            "Unsupported FFBAK2 backup header version ($version / $format)."
        }
        val userId = json.optString("userId", "").trim()
        require(userId.isNotEmpty()) { "Backup header is missing userId." }

        val dataAlg = json.optString("alg", "")
        require(dataAlg == DATA_ALG) { "Unsupported backup encryption algorithm: $dataAlg" }

        val createdAt = json.optLong("createdAt", 0L)
        val dataIvB64 = json.optString("dataIv", "")
        val dataIv = decodePart(dataIvB64)
        require(dataIv.size in 12..16) { "Backup header has invalid data IV length (${dataIv.size})." }

        val userWrapObj = json.optJSONObject("userWrap")
            ?: throw IllegalArgumentException("Backup header is missing user password wrapper.")
        val uAlg = userWrapObj.optString("alg", "")
        val uKdf = userWrapObj.optString("kdf", "")
        val uIter = userWrapObj.optInt("iterations", -1)
        require(uAlg == DATA_ALG) { "Unsupported user wrap algorithm: $uAlg" }
        require(uKdf == USER_WRAP_KDF) { "Unsupported user wrap KDF: $uKdf" }
        require(uIter in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            "Backup header has invalid PBKDF2 iteration count: $uIter"
        }
        val uSalt = decodePart(userWrapObj.optString("salt", ""))
        val uIv = decodePart(userWrapObj.optString("iv", ""))
        val uWrappedDek = decodePart(userWrapObj.optString("wrappedDek", ""))
        require(uSalt.size == SALT_BYTES) { "Backup header has invalid salt length (${uSalt.size})." }
        require(uIv.size in 12..16) { "Backup header has invalid wrap IV length (${uIv.size})." }
        require(uWrappedDek.size == DEK_BYTES + 16) {
            "Backup header has invalid wrapped DEK length (${uWrappedDek.size})."
        }

        val adminWrapObj = json.optJSONObject("adminWrap")
        val adminWrap = if (adminWrapObj != null) {
            val aAlg = adminWrapObj.optString("alg", "")
            val aVer = adminWrapObj.optString("keyVersion", "").trim()
            val aWrapped = decodePart(adminWrapObj.optString("wrappedDek", ""))
            require(aAlg == ADMIN_WRAP_ALG) { "Unsupported admin wrap algorithm: $aAlg" }
            require(aVer.isNotEmpty()) { "Backup header is missing admin keyVersion." }
            require(aWrapped.size >= MIN_RSA_KEY_BITS / 8) {
                "Backup header has invalid admin wrapped DEK length (${aWrapped.size})."
            }
            Ffbak2AdminWrap(algorithm = aAlg, keyVersion = aVer, wrappedDek = aWrapped)
        } else {
            null
        }

        return Ffbak2Envelope(
            header = Ffbak2Header(
                version = version,
                format = format,
                userId = userId,
                dataAlgorithm = dataAlg,
                createdAtMillis = createdAt,
                dataIv = dataIv,
                dataIvBase64 = dataIvB64,
                userWrap = Ffbak2UserWrap(
                    algorithm = uAlg,
                    kdf = uKdf,
                    iterations = uIter,
                    salt = uSalt,
                    iv = uIv,
                    wrappedDek = uWrappedDek,
                ),
                adminWrap = adminWrap,
            ),
            headerBytes = headerBytes,
            cipherBytes = cipherBytes,
        )
    }

    fun decryptWithPassphrase(payload: String, passphrase: String): String {
        require(passphrase.isNotEmpty()) { "Backup password required." }
        val envelope = parseEnvelope(payload)
        return try {
            decryptEnvelopeWithPassword(envelope, passphrase)
        } catch (e: AEADBadTagException) {
            val trimmed = passphrase.trim()
            if (trimmed.isNotEmpty() && trimmed != passphrase) {
                try {
                    return decryptEnvelopeWithPassword(envelope, trimmed)
                } catch (e2: AEADBadTagException) {
                    throw IllegalArgumentException(classifyPasswordOrTamperFailure(e2), e2)
                }
            }
            throw IllegalArgumentException(classifyPasswordOrTamperFailure(e), e)
        }
    }

    /**
     * Unwraps the DEK using an authorized RSA private key and decrypts the authenticated payload.
     *
     * NOTE: For server-side / offline admin recovery utilities and unit tests ONLY.
     * Never bundle or persist an admin private key in the Android client application.
     */
    fun decryptWithAdminPrivateKey(
        payload: String,
        privateKey: PrivateKey,
        expectedKeyVersion: String? = null,
    ): String {
        val envelope = parseEnvelope(payload)
        val adminWrap = envelope.header.adminWrap
            ?: throw IllegalArgumentException("This backup does not include an admin recovery key envelope.")
        if (!expectedKeyVersion.isNullOrBlank() && adminWrap.keyVersion != expectedKeyVersion) {
            throw IllegalArgumentException(
                "Admin key version mismatch: backup requires '${adminWrap.keyVersion}', got '$expectedKeyVersion'."
            )
        }

        val dek = try {
            val rsaCipher = Cipher.getInstance("RSA/ECB/OAEPPadding")
            rsaCipher.init(Cipher.DECRYPT_MODE, privateKey, OAEP_SHA256_SPEC)
            rsaCipher.doFinal(adminWrap.wrappedDek)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid admin private key or corrupted admin key envelope.", e)
        }

        return try {
            require(dek.size == DEK_BYTES) { "Unwrapped DEK has unexpected length (${dek.size})." }
            decryptPayloadWithDek(dek, envelope)
        } catch (e: AEADBadTagException) {
            throw IllegalArgumentException(
                "Backup file appears tampered or corrupted (authentication tag mismatch).",
                e
            )
        } finally {
            dek.fill(0)
        }
    }

    internal fun parseRsaPublicKey(spkiBase64OrPem: String): PublicKey {
        val trimmed = spkiBase64OrPem.trim()
        require(!trimmed.contains("PRIVATE KEY", ignoreCase = true)) {
            "Private keys are strictly prohibited in the Android app. Provide an X.509 PUBLIC KEY only."
        }
        val cleanB64 = trimmed
            .replace("-----BEGIN PUBLIC KEY-----", "")
            .replace("-----END PUBLIC KEY-----", "")
            .replace("\r", "")
            .replace("\n", "")
            .replace(" ", "")
        require(cleanB64.isNotEmpty()) { "Admin public key cannot be empty." }
        val der = Base64.decode(cleanB64, Base64.NO_WRAP)
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(der))
        val rsaKey = key as? RSAPublicKey
            ?: throw IllegalArgumentException("Admin public key must be an RSA key.")
        require(rsaKey.modulus.bitLength() >= MIN_RSA_KEY_BITS) {
            "Admin RSA public key must be at least $MIN_RSA_KEY_BITS bits (got ${rsaKey.modulus.bitLength()})."
        }
        return rsaKey
    }

    private fun decryptEnvelopeWithPassword(envelope: Ffbak2Envelope, passphrase: String): String {
        val uw = envelope.header.userWrap
        val keyVersion = envelope.header.adminWrap?.keyVersion.orEmpty()
        val kekBytes = deriveKekBytes(passphrase, uw.salt, uw.iterations)
        var dek: ByteArray? = null
        try {
            val wrapAad = buildUserWrapAad(
                userId = envelope.header.userId,
                keyVersion = keyVersion,
                iterations = uw.iterations,
                dataIvBase64 = envelope.header.dataIvBase64,
            )
            val wrapCipher = Cipher.getInstance("AES/GCM/NoPadding")
            wrapCipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(kekBytes, "AES"), GCMParameterSpec(GCM_TAG_BITS, uw.iv))
            wrapCipher.updateAAD(wrapAad)
            dek = wrapCipher.doFinal(uw.wrappedDek)
            require(dek.size == DEK_BYTES) { "Unwrapped DEK has unexpected length (${dek.size})." }
            return try {
                decryptPayloadWithDek(dek, envelope)
            } catch (e: AEADBadTagException) {
                throw IllegalArgumentException(
                    "Backup file appears tampered or corrupted (authentication tag mismatch).",
                    e
                )
            }
        } finally {
            kekBytes.fill(0)
            dek?.fill(0)
        }
    }

    private fun decryptPayloadWithDek(dek: ByteArray, envelope: Ffbak2Envelope): String {
        val dataCipher = Cipher.getInstance("AES/GCM/NoPadding")
        dataCipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(dek, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, envelope.header.dataIv),
        )
        dataCipher.updateAAD(envelope.headerBytes)
        return String(dataCipher.doFinal(envelope.cipherBytes), Charsets.UTF_8)
    }

    private fun buildUserWrapAad(
        userId: String,
        keyVersion: String,
        iterations: Int,
        dataIvBase64: String,
    ): ByteArray = "$FORMAT_PREFIX|$FORMAT_VERSION|$userId|$keyVersion|$iterations|$dataIvBase64"
        .toByteArray(Charsets.UTF_8)

    private fun deriveKekBytes(passphrase: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, DEK_BYTES * 8)
        return SecretKeyFactory.getInstance(USER_WRAP_KDF).generateSecret(spec).encoded
    }

    private fun decodePart(raw: String): ByteArray {
        val strict = runCatching { SecurityManager.decodeBase64Strict(raw) }
        if (strict.isSuccess) return strict.getOrThrow()
        return SecurityManager.decodeBase64Flexible(raw)
    }

    private fun classifyPasswordOrTamperFailure(e: AEADBadTagException): String =
        "Incorrect backup passphrase or modified backup file."
}
