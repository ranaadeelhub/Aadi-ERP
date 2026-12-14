package com.example.data.backup

import android.content.Context
import com.example.business.db.BusinessDatabase
import com.example.data.db.AppDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.security.SecurityManager
import java.io.File

data class AutoBackupResult(
    val file: File,
    val byteSize: Long,
    val timestampMillis: Long,
)

/**
 * Manages daily encrypted local backup snapshots (`latest_auto_backup.ffauto` with `prev_auto_backup.ffauto` rotation)
 * sealed via Android Keystore AES-256-GCM (never storing plaintext backups).
 */
class AutoBackupManager(
    private val context: Context,
    private val personalDb: AppDatabase,
    private val businessDb: BusinessDatabase,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val backupDir: File
        get() = File(context.filesDir, "auto_backups").apply { mkdirs() }

    val primaryFile: File
        get() = File(backupDir, "latest_auto_backup.ffauto")

    val previousFile: File
        get() = File(backupDir, "prev_auto_backup.ffauto")

    fun hasSnapshot(): Boolean =
        (primaryFile.exists() && primaryFile.length() > 0L) ||
            (previousFile.exists() && previousFile.length() > 0L)

    fun snapshotSizeBytes(): Long =
        primaryFile.takeIf { it.exists() && it.length() > 0L }?.length()
            ?: previousFile.takeIf { it.exists() && it.length() > 0L }?.length()
            ?: 0L

    suspend fun createSnapshotNow(): AutoBackupResult {
        return try {
            val unified = UnifiedAppBackupManager(context, personalDb, businessDb, prefsRepo)
            val json = unified.exportUnifiedJson()
            val sealed = SecurityManager.sealWithKeystore(json, fallbackKeySeed = context.packageName)

            val dir = backupDir
            val tmpFile = File(dir, "latest_auto_backup.tmp")
            tmpFile.writeText(sealed, Charsets.UTF_8)

            if (primaryFile.exists() && primaryFile.length() > 0L) {
                previousFile.delete()
                primaryFile.renameTo(previousFile)
            }
            if (!tmpFile.renameTo(primaryFile)) {
                tmpFile.copyTo(primaryFile, overwrite = true)
                tmpFile.delete()
            }

            val now = System.currentTimeMillis()
            prefsRepo.recordAutoBackupResult(atMillis = now, error = "")
            AutoBackupResult(file = primaryFile, byteSize = primaryFile.length(), timestampMillis = now)
        } catch (e: Exception) {
            prefsRepo.recordAutoBackupResult(atMillis = 0L, error = e.message ?: "Snapshot failed")
            throw e
        }
    }

    suspend fun restoreLatestSnapshot(replaceExisting: Boolean): UnifiedBackupSummary {
        val candidates = listOf(primaryFile, previousFile).filter { it.exists() && it.length() > 0L }
        require(candidates.isNotEmpty()) { "No local auto-backup snapshot found" }

        var lastError: Throwable? = null
        val unified = UnifiedAppBackupManager(context, personalDb, businessDb, prefsRepo)
        for (file in candidates) {
            val attempt = runCatching {
                val payload = file.readText(Charsets.UTF_8)
                val json = SecurityManager.unsealWithKeystore(payload, fallbackKeySeed = context.packageName)
                unified.importUnifiedJson(json, replaceExisting = replaceExisting)
            }
            if (attempt.isSuccess) {
                return attempt.getOrThrow()
            }
            lastError = attempt.exceptionOrNull()
        }
        throw IllegalStateException("Auto-backup restore failed: ${lastError?.message ?: "Corrupted snapshot"}", lastError)
    }
}
