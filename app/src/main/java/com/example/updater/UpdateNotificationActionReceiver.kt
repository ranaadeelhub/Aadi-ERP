package com.example.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class UpdateNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                UpdateNotificationHelper.cancelDownloadNotification(context)
                onCancelDownloadRequested?.invoke()
            }
            ACTION_REMIND_LATER -> {
                val pendingResult = goAsync()
                val tagName = intent.getStringExtra(UpdateNotificationHelper.EXTRA_RELEASE_TAG).orEmpty()
                UpdateNotificationHelper.cancelUpdateNotification(context)

                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        if (tagName.isNotBlank()) {
                            val prefs = UserPreferencesRepository(context)
                            prefs.snoozeUpdate(
                                tagName = tagName,
                                snoozeUntilMillis = System.currentTimeMillis() + DEFAULT_SNOOZE_MILLIS
                            )
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_REMIND_LATER = "com.example.updater.ACTION_REMIND_LATER"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.updater.ACTION_CANCEL_DOWNLOAD"
        const val DEFAULT_SNOOZE_MILLIS = 24L * 60L * 60L * 1000L

        @Volatile
        var onCancelDownloadRequested: (() -> Unit)? = null
    }
}

