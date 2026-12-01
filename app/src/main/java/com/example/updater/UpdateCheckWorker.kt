package com.example.updater

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.preferencesFlow.first()
        if (!prefs.autoUpdateCheckEnabled) {
            return Result.success()
        }

        val client = GitHubReleaseClient()
        return when (val result = client.fetchLatestPublishedRelease(applicationContext)) {
            is ReleaseFetchResult.Success -> {
                val now = System.currentTimeMillis()
                prefsRepo.recordUpdateCheck(now)
                val release = result.release
                val updateAvailable = VersionComparator.isUpdateAvailable(
                    installedVersionName = BuildConfig.VERSION_NAME,
                    installedVersionCode = BuildConfig.VERSION_CODE.toLong(),
                    release = release
                )
                if (!updateAvailable) {
                    prefsRepo.clearUpdateSnooze()
                    UpdateNotificationHelper.cancelUpdateNotification(applicationContext)
                    return Result.success()
                }

                val isSnoozed = prefs.snoozedUpdateTag == release.tagName && now < prefs.snoozeUntilMillis
                val alreadyNotified = prefs.lastNotifiedUpdateTag == release.tagName
                if (!isSnoozed && !alreadyNotified) {
                    val posted = UpdateNotificationHelper.showUpdateAvailableNotification(
                        context = applicationContext,
                        currentVersion = BuildConfig.VERSION_NAME,
                        release = release,
                        isUrdu = prefs.language.isUrdu
                    )
                    if (posted) {
                        prefsRepo.recordUpdateNotified(release.tagName)
                    }
                }
                Result.success()
            }

            is ReleaseFetchResult.Error -> {
                when (result.reason) {
                    UpdateErrorReason.OFFLINE,
                    UpdateErrorReason.GITHUB_UNAVAILABLE -> Result.retry()
                    else -> Result.success()
                }
            }
        }
    }
}

object UpdateWorkScheduler {
    const val UNIQUE_PERIODIC_WORK_NAME = "aadi_erp_periodic_update_check"

    fun syncPeriodicChecks(context: Context, enabled: Boolean) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!enabled) {
            wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
