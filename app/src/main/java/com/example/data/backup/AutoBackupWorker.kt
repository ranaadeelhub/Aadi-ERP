package com.example.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.business.db.BusinessDatabase
import com.example.data.db.AppDatabase
import com.example.data.prefs.UserPreferencesRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferencesFlow.first()
        if (!prefs.autoBackupEnabled) {
            return Result.success()
        }

        val personalDb = AppDatabase.getInstance(applicationContext)
        val businessDb = BusinessDatabase.getInstance(applicationContext)
        val manager = AutoBackupManager(applicationContext, personalDb, businessDb, prefsRepo)

        return runCatching {
            manager.createSnapshotNow()
        }.fold(
            onSuccess = { Result.success() },
            onFailure = {
                if (runAttemptCount < 2) Result.retry() else Result.success()
            }
        )
    }
}

object AutoBackupWorkScheduler {
    const val UNIQUE_PERIODIC_BACKUP_WORK = "aadi_erp_auto_backup"

    fun syncPeriodicBackups(context: Context, enabled: Boolean) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_PERIODIC_BACKUP_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_BACKUP_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
