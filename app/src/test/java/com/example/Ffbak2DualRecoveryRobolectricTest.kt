package com.example

import android.content.Context
import android.util.Base64
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.business.db.BusinessDatabase
import com.example.data.backup.BackupRecoveryTool
import com.example.data.backup.DetectedBackupFormat
import com.example.data.backup.RecoveryAttemptResult
import com.example.data.backup.UnifiedAppBackupManager
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.security.AdminPublicKeySpec
import com.example.data.security.AdminRecoveryKeyRegistry
import com.example.data.security.Ffbak2Crypto
import com.example.data.security.SecurityManager
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.KeyPair
import java.security.KeyPairGenerator

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Ffbak2DualRecoveryRobolectricTest {

    private lateinit var context: Context
    private lateinit var keyPairV1: KeyPair
    private lateinit var keyPairV2: KeyPair
    private lateinit var wrongKeyPair: KeyPair
    private lateinit var specV1: AdminPublicKeySpec
    private lateinit var specV2: AdminPublicKeySpec

    private val sampleJson = """
        {
          "backupScope": "UNIFIED_AADI_ERP",
          "schemaVersion": 3,
          "personal": {
            "accounts": [{"id": 1, "name": "Cash", "type": "CASH", "scope": "PERSONAL", "currency": "PKR", "openingBalanceMinor": 50000}],
            "transactions": [{"id": 10, "type": "EXPENSE", "amountMinor": 1200, "accountId": 1, "note": "Groceries", "timestamp": 1735689600000}]
          },
          "business": {
            "accounts": [],
            "ledgerEntries": []
          }
        }
    """.trimIndent()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AdminRecoveryKeyRegistry.clear()
        val kpg = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        keyPairV1 = kpg.generateKeyPair()
        keyPairV2 = kpg.generateKeyPair()
        wrongKeyPair = kpg.generateKeyPair()
        specV1 = AdminPublicKeySpec(
            keyVersion = "v1",
            publicKeySpkiBase64 = Base64.encodeToString(keyPairV1.public.encoded, Base64.NO_WRAP),
        )
        specV2 = AdminPublicKeySpec(
            keyVersion = "v2",
            publicKeySpkiBase64 = Base64.encodeToString(keyPairV2.public.encoded, Base64.NO_WRAP),
        )
    }

    @After
    fun tearDown() {
        AdminRecoveryKeyRegistry.clear()
    }

    @Test
    fun normalPasswordRecoveryWorksWithAndWithoutAdminPublicKey() {
        val withAdmin = Ffbak2Crypto.encrypt(
            plainText = sampleJson,
            passphrase = "StrongPassword#2027",
            userId = "BAT-100001",
            adminPublicKey = specV1,
        )
        assertTrue(withAdmin.startsWith("FFBAK2:"))
        val parsedWithAdmin = Ffbak2Crypto.parseEnvelope(withAdmin)
        assertEquals("BAT-100001", parsedWithAdmin.header.userId)
        assertEquals("v1", parsedWithAdmin.header.adminWrap?.keyVersion)
        assertEquals("RSA-OAEP-256", parsedWithAdmin.header.adminWrap?.algorithm)
        assertEquals(sampleJson, Ffbak2Crypto.decryptWithPassphrase(withAdmin, "StrongPassword#2027"))
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(withAdmin, "StrongPassword#2027"))

        // Double-base64 wrapped transport survives cleanly
        val doubleWrapped = Base64.encodeToString(withAdmin.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(doubleWrapped, "StrongPassword#2027"))

        // Without provisioned admin public key: still uses envelope encryption with random DEK + user wrap
        val withoutAdmin = Ffbak2Crypto.encrypt(
            plainText = sampleJson,
            passphrase = "UserOnlyPass!99",
            userId = "local",
            adminPublicKey = null,
        )
        val parsedWithoutAdmin = Ffbak2Crypto.parseEnvelope(withoutAdmin)
        assertNull(parsedWithoutAdmin.header.adminWrap)
        assertEquals(sampleJson, Ffbak2Crypto.decryptWithPassphrase(withoutAdmin, "UserOnlyPass!99"))
    }

    @Test
    fun adminPrivateKeyRecoveryWorksWithoutUserPassword() {
        val encrypted = Ffbak2Crypto.encrypt(
            plainText = sampleJson,
            passphrase = "ForgottenPassword@999",
            userId = "uid-owner-abc",
            adminPublicKey = specV1,
        )
        val recovered = Ffbak2Crypto.decryptWithAdminPrivateKey(
            payload = encrypted,
            privateKey = keyPairV1.private,
            expectedKeyVersion = "v1",
        )
        assertEquals(sampleJson, recovered)
    }

    @Test
    fun wrongPasswordFailsWithClearError() {
        val encrypted = Ffbak2Crypto.encrypt(sampleJson, "CorrectPass#1", userId = "BAT-100002", adminPublicKey = specV1)
        try {
            Ffbak2Crypto.decryptWithPassphrase(encrypted, "WrongPass#2")
            fail("Expected IllegalArgumentException for wrong password")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true))
        }
    }

    @Test
    fun invalidPrivateKeyAndVersionMismatchFailCleanly() {
        val encrypted = Ffbak2Crypto.encrypt(sampleJson, "CorrectPass#1", userId = "BAT-100003", adminPublicKey = specV1)
        try {
            Ffbak2Crypto.decryptWithAdminPrivateKey(encrypted, wrongKeyPair.private)
            fail("Expected failure with invalid private key")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("Invalid admin private key", ignoreCase = true))
        }

        try {
            Ffbak2Crypto.decryptWithAdminPrivateKey(encrypted, keyPairV1.private, expectedKeyVersion = "v2")
            fail("Expected failure on key version mismatch")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("mismatch", ignoreCase = true))
        }
    }

    @Test
    fun tamperedCiphertextAndTamperedHeaderMetadataFailAuthentication() {
        val encrypted = Ffbak2Crypto.encrypt(sampleJson, "Strong#Pass2027", userId = "BAT-100004", adminPublicKey = specV1)
        val parts = encrypted.split(":")

        // 1. Flip a byte inside ciphertext
        val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)
        cipherBytes[cipherBytes.lastIndex] = (cipherBytes.last().toInt() xor 0xFF).toByte()
        val tamperedCipher = "FFBAK2:${parts[1]}:${Base64.encodeToString(cipherBytes, Base64.NO_WRAP)}"

        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithPassphrase(tamperedCipher, "Strong#Pass2027") }
        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithAdminPrivateKey(tamperedCipher, keyPairV1.private) }

        // 2. Tamper with plaintext metadata (userId) inside header JSON
        val headerJson = JSONObject(String(Base64.decode(parts[1], Base64.NO_WRAP), Charsets.UTF_8))
        headerJson.put("userId", "ATTACKER-999999")
        val tamperedHeaderB64 = Base64.encodeToString(headerJson.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val tamperedHeaderPayload = "FFBAK2:$tamperedHeaderB64:${parts[2]}"

        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithPassphrase(tamperedHeaderPayload, "Strong#Pass2027") }
        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithAdminPrivateKey(tamperedHeaderPayload, keyPairV1.private) }

        // 3. Tamper with createdAt (not even inside userWrap AAD — caught by full headerBytes data AAD!)
        val headerJson2 = JSONObject(String(Base64.decode(parts[1], Base64.NO_WRAP), Charsets.UTF_8))
        headerJson2.put("createdAt", 1L)
        val tamperedCreatedB64 = Base64.encodeToString(headerJson2.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val tamperedCreatedPayload = "FFBAK2:$tamperedCreatedB64:${parts[2]}"

        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithPassphrase(tamperedCreatedPayload, "Strong#Pass2027") }
        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithAdminPrivateKey(tamperedCreatedPayload, keyPairV1.private) }
    }

    @Test
    fun corruptedBackupAndPrivateKeyRejectionWork() {
        assertThrowsIllegalArg { Ffbak2Crypto.parseEnvelope("FFBAK2:not!!valid:also!!bad") }
        assertThrowsIllegalArg { Ffbak2Crypto.parseEnvelope("FFBAK2:only_two_parts") }
        assertThrowsIllegalArg { Ffbak2Crypto.parseEnvelope("FFBAK2:${Base64.encodeToString("{}".toByteArray(), Base64.NO_WRAP)}:AAAA") }

        val fakePrivatePem = "-----BEGIN PRIVATE KEY-----\nMIIEvgIBADANBgkqhkiG9w0BAQEFAASCBKg=\n-----END PRIVATE KEY-----"
        assertThrowsIllegalArg {
            AdminRecoveryKeyRegistry.registerPublicKey(
                AdminPublicKeySpec(keyVersion = "v1", publicKeySpkiBase64 = fakePrivatePem)
            )
        }
    }

    @Test
    fun keyRotationKeepsHistoricalBackupsRecoverable() {
        AdminRecoveryKeyRegistry.registerPublicKey(specV1, makeActive = true)
        val backupV1 = Ffbak2Crypto.encrypt(sampleJson, "OldPass1", userId = "BAT-100010")
        assertEquals("v1", Ffbak2Crypto.parseEnvelope(backupV1).header.adminWrap?.keyVersion)

        // Rotate active key to v2
        AdminRecoveryKeyRegistry.registerPublicKey(specV2, makeActive = true)
        assertEquals("v2", AdminRecoveryKeyRegistry.activeKeyVersion())
        val backupV2 = Ffbak2Crypto.encrypt(sampleJson, "NewPass2", userId = "BAT-100010")
        assertEquals("v2", Ffbak2Crypto.parseEnvelope(backupV2).header.adminWrap?.keyVersion)

        // Historical v1 backup still recovers with v1 private key; new v2 backup recovers with v2 private key
        assertEquals(sampleJson, Ffbak2Crypto.decryptWithAdminPrivateKey(backupV1, keyPairV1.private, "v1"))
        assertEquals(sampleJson, Ffbak2Crypto.decryptWithAdminPrivateKey(backupV2, keyPairV2.private, "v2"))
        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithAdminPrivateKey(backupV1, keyPairV2.private) }
        assertThrowsIllegalArg { Ffbak2Crypto.decryptWithAdminPrivateKey(backupV2, keyPairV1.private) }
    }

    @Test
    fun legacyFfbak1RemainsImportableAlongsideNewFfbak2RoundTrip() = runTest {
        val personalDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val businessDb = Room.inMemoryDatabaseBuilder(context, BusinessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefsRepo = UserPreferencesRepository(context)
            val manager = UnifiedAppBackupManager(context, personalDb, businessDb, prefsRepo)

            val accId = personalDb.accountDao().insert(
                AccountEntity(
                    name = "Wallet",
                    type = AccountType.CASH,
                    scope = AccountScope.PERSONAL,
                    currency = "PKR",
                    openingBalanceMinor = 250_000L,
                )
            )
            personalDb.transactionDao().insert(
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amountMinor = 4_500L,
                    accountId = accId,
                    note = "Fuel",
                    timestamp = 1_735_689_600_000L,
                )
            )

            // 1. Legacy FFBAK1 export decrypts & imports cleanly
            val rawJson = manager.exportUnifiedJson()
            val legacyFfbak1 = SecurityManager.encryptWithPassphrase(rawJson, "Legacy#123")
            assertTrue(legacyFfbak1.startsWith("FFBAK1:"))
            val legacySummary = manager.importUnifiedEncrypted(legacyFfbak1, "Legacy#123", replaceExisting = true)
            assertEquals(1, legacySummary.personal.transactionsImported)

            // 2. New FFBAK2 export uses envelope encryption with adminWrap & round-trips cleanly
            AdminRecoveryKeyRegistry.registerPublicKey(specV1, makeActive = true)
            val ffbak2 = manager.exportUnifiedEncrypted("NewPass#456", userId = "uid-roundtrip-77")
            assertTrue(ffbak2.startsWith("FFBAK2:"))
            val report = BackupRecoveryTool.inspectText(ffbak2)
            assertEquals(DetectedBackupFormat.FFBAK2, report.format)
            assertTrue(report.base64Valid)
            assertEquals("uid-roundtrip-77", report.backupUserId)
            assertEquals("v1", report.keyVersion)
            assertTrue(report.adminRecoveryEnabled)
            assertFalse(report.containsPlaintextJsonFragment)

            val summary2 = manager.importUnifiedEncrypted(ffbak2, "NewPass#456", replaceExisting = true)
            assertEquals(1, summary2.personal.transactionsImported)

            // 3. Recovery tool candidate search works on FFBAK2
            val recovery = BackupRecoveryTool.attemptRecovery(
                rawText = ffbak2,
                rawCandidateLines = listOf("wrong1", "NewPass#456"),
                includeVariants = false,
            )
            assertTrue(recovery is RecoveryAttemptResult.Recovered)
            val recovered = recovery as RecoveryAttemptResult.Recovered
            assertEquals(1, recovered.summary.personalTransactions)
            assertNotNull(recovered.matchedPassphrase)

            // 4. Admin recovery decrypts the exact same archive without the user password
            val adminPlain = Ffbak2Crypto.decryptWithAdminPrivateKey(ffbak2, keyPairV1.private, "v1")
            val adminSummary = manager.importUnifiedJson(adminPlain, replaceExisting = true)
            assertEquals(1, adminSummary.personal.transactionsImported)
        } finally {
            personalDb.close()
            businessDb.close()
        }
    }

    private fun assertThrowsIllegalArg(block: () -> Unit) {
        try {
            block()
            fail("Expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // Expected
        }
    }
}
