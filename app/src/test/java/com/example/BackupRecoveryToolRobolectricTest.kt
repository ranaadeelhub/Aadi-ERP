package com.example

import com.example.data.backup.BackupRecoveryTool
import com.example.data.backup.DetectedBackupFormat
import com.example.data.backup.RecoveryAttemptResult
import com.example.data.security.SecurityManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class BackupRecoveryToolRobolectricTest {

    private val sampleUnifiedJson = """
        {
          "backupScope": "UNIFIED_AADI_ERP",
          "schemaVersion": 3,
          "exportedAt": 1700000000000,
          "personal": {
            "accounts": [{"id": 1, "name": "Cash"}],
            "familyMembers": [{"id": 1, "name": "Ali"}],
            "categories": [{"id": 1, "name": "Food"}],
            "transactions": [{"id": 1, "amountMinor": 50000}, {"id": 2, "amountMinor": 25000}],
            "budgets": [{"monthKey": "2026-12"}],
            "goals": [],
            "loans": [],
            "bills": [],
            "installments": [],
            "committees": [],
            "recurringRules": [],
            "assetsLiabilities": [],
            "attachments": []
          },
          "business": {
            "accounts": [{"id": 1, "name": "Shop Cash"}],
            "customers": [{"id": 1, "name": "Customer A"}],
            "suppliers": [],
            "sales": [{"id": 1}],
            "purchases": [],
            "ledgerEntries": [{"id": 1}, {"id": 2}]
          },
          "receiptFiles": [{"originalUri": "file:///a.jpg", "extension": "jpg", "base64Data": "AA=="}]
        }
    """.trimIndent()

    @Test
    fun `forensic inspect detects valid FFBAK1 structure and confirms no plaintext JSON leaks`() {
        val encrypted = SecurityManager.encryptWithPassphrase(sampleUnifiedJson, "MyPass2026")
        val report = BackupRecoveryTool.inspectBytes(encrypted.toByteArray(Charsets.UTF_8))

        assertEquals(DetectedBackupFormat.FFBAK1, report.format)
        assertEquals(4, report.colonPartsCount)
        assertEquals(16, report.saltLengthBytes)
        assertEquals(12, report.ivLengthBytes)
        assertNotNull(report.cipherLengthBytes)
        assertTrue(report.base64Valid)
        assertNull(report.base64Issue)
        assertFalse(report.containsPlaintextJsonFragment)
        assertTrue(report.canAttemptPassphraseRecovery)
    }

    @Test
    fun `forensic inspect identifies exact corrupted Base64 part without modifying payload`() {
        val encrypted = SecurityManager.encryptWithPassphrase(sampleUnifiedJson, "MyPass2026")
        val parts = encrypted.split(":")
        val badCipher = "FFBAK1:${parts[1]}:${parts[2]}:ABCD!!!@@@EFGH"
        val report = BackupRecoveryTool.inspectText(badCipher)

        assertEquals(DetectedBackupFormat.FFBAK1, report.format)
        assertFalse(report.base64Valid)
        assertFalse(report.canAttemptPassphraseRecovery)
        assertTrue(report.base64Issue.orEmpty().startsWith("ciphertext:"))
    }

    @Test
    fun `forensic inspect detects plaintext JSON and Base64-wrapped JSON and validates record counts`() = runTest {
        val b64Json = android.util.Base64.encodeToString(
            sampleUnifiedJson.toByteArray(Charsets.UTF_8),
            android.util.Base64.NO_WRAP,
        )
        val report = BackupRecoveryTool.inspectText(b64Json)
        assertEquals(DetectedBackupFormat.BASE64_JSON, report.format)
        assertTrue(report.canAttemptPassphraseRecovery)

        val result = BackupRecoveryTool.attemptRecovery(
            rawText = b64Json,
            rawCandidateLines = emptyList(),
        )
        assertTrue(result is RecoveryAttemptResult.Recovered)
        val recovered = result as RecoveryAttemptResult.Recovered
        assertTrue(recovered.summary.isValidStructure)
        assertEquals(1, recovered.summary.personalAccounts)
        assertEquals(2, recovered.summary.personalTransactions)
        assertEquals(1, recovered.summary.businessSales)
        assertEquals(2, recovered.summary.businessLedgerEntries)
        assertEquals(1, recovered.summary.receiptFiles)
    }

    @Test
    fun `attemptRecovery finds matching passphrase via smart variation and validates records`() = runTest {
        val encrypted = SecurityManager.encryptWithPassphrase(sampleUnifiedJson, "batvio2026")
        val result = BackupRecoveryTool.attemptRecovery(
            rawText = encrypted,
            rawCandidateLines = listOf("wrong1", "  BATVIO 2026  "),
            includeVariants = true,
        )
        assertTrue(result is RecoveryAttemptResult.Recovered)
        val recovered = result as RecoveryAttemptResult.Recovered
        assertEquals("batvio2026", recovered.matchedPassphrase)
        assertTrue(recovered.summary.isValidStructure)
        assertEquals("UNIFIED_AADI_ERP", recovered.summary.detectedScope)
        assertEquals(2, recovered.summary.personalTransactions)
        assertEquals(1, recovered.summary.businessCustomers)
    }

    @Test
    fun `attemptRecovery returns NotFound when no candidate matches AES-GCM tag`() = runTest {
        val encrypted = SecurityManager.encryptWithPassphrase(sampleUnifiedJson, "RealSecret#99")
        val result = BackupRecoveryTool.attemptRecovery(
            rawText = encrypted,
            rawCandidateLines = listOf("guess1", "guess2"),
            includeVariants = false,
        )
        assertTrue(result is RecoveryAttemptResult.NotFound)
        val notFound = result as RecoveryAttemptResult.NotFound
        assertEquals(2, notFound.testedCount)
    }

    @Test
    fun `attemptRecovery rejects decrypted payload with invalid JSON structure`() = runTest {
        val encryptedGarbage = SecurityManager.encryptWithPassphrase("{\"notABackup\":true}", "pass1")
        val result = BackupRecoveryTool.attemptRecovery(
            rawText = encryptedGarbage,
            rawCandidateLines = listOf("pass1"),
            includeVariants = false,
        )
        assertTrue(result is RecoveryAttemptResult.Error)
        assertTrue((result as RecoveryAttemptResult.Error).message.contains("not a valid BATVIO JSON", ignoreCase = true))
    }

    @Test
    fun `forensic inspect reports FFAUTO1 as hardware-bound and non-recoverable after uninstall`() {
        val report = BackupRecoveryTool.inspectText("FFAUTO1:AAAAAAAAAAAAAAAA:BBBBBBBBBBBBBBBBBBBBBB==")
        assertEquals(DetectedBackupFormat.FFAUTO1, report.format)
        assertFalse(report.canAttemptPassphraseRecovery)
        assertTrue(report.base64Issue.orEmpty().contains("Keystore", ignoreCase = true))
    }
}
