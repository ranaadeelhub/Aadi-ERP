package com.example.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object UpdateNotificationHelper {
    const val CHANNEL_ID = "aadi_erp_updates"
    const val NOTIFICATION_ID = 2048

    const val EXTRA_OPEN_UPDATE_SHEET = "extra_open_update_sheet"
    const val EXTRA_START_UPDATE_NOW = "extra_start_update_now"
    const val EXTRA_RELEASE_TAG = "extra_release_tag"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aadi-ERP App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new Aadi-ERP Android release is published on GitHub"
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    fun showUpdateAvailableNotification(
        context: Context,
        currentVersion: String,
        release: GitHubReleaseInfo,
        isUrdu: Boolean = false,
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
            putExtra(EXTRA_RELEASE_TAG, release.tagName)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            301,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val updateNowIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
            putExtra(EXTRA_START_UPDATE_NOW, true)
            putExtra(EXTRA_RELEASE_TAG, release.tagName)
        }
        val updateNowPendingIntent = PendingIntent.getActivity(
            context,
            302,
            updateNowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remindLaterIntent = Intent(context, UpdateNotificationActionReceiver::class.java).apply {
            action = UpdateNotificationActionReceiver.ACTION_REMIND_LATER
            putExtra(EXTRA_RELEASE_TAG, release.tagName)
        }
        val remindLaterPendingIntent = PendingIntent.getBroadcast(
            context,
            303,
            remindLaterIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isUrdu) "Aadi-ERP اپ ڈیٹ دستیاب ہے!" else "Aadi-ERP Update Available!"
        val shortSummary = if (isUrdu) {
            "موجودہ: v$currentVersion → نیا: v${release.versionName} • ${release.publishedAtFormatted}"
        } else {
            "v$currentVersion → v${release.versionName} • ${release.publishedAtFormatted}"
        }

        val bigBody = buildString {
            append(shortSummary)
            if (release.releaseNotes.isNotBlank()) {
                append("\n\n")
                append(if (isUrdu) "نیا کیا ہے:" else "What's New:")
                append("\n")
                append(release.releaseNotes.take(450))
            }
        }

        val updateNowLabel = if (isUrdu) "ابھی اپ ڈیٹ کریں" else "Update Now"
        val remindLaterLabel = if (isUrdu) "بعد میں یاد دلائیں" else "Remind Me Later"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(title)
            .setContentText(shortSummary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, updateNowLabel, updateNowPendingIntent)
            .addAction(0, remindLaterLabel, remindLaterPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelUpdateNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }
}
