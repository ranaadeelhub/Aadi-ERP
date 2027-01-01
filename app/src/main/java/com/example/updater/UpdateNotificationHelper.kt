package com.example.updater

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import java.io.File

object UpdateNotificationHelper {
    const val CHANNEL_ID = "aadi_erp_updates"
    const val NOTIFICATION_ID = 2048

    const val DOWNLOAD_CHANNEL_ID = "batvio_update_downloads"
    const val DOWNLOAD_NOTIFICATION_ID = 2049

    const val EXTRA_OPEN_UPDATE_SHEET = "extra_open_update_sheet"
    const val EXTRA_START_UPDATE_NOW = "extra_start_update_now"
    const val EXTRA_RELEASE_TAG = "extra_release_tag"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(context: Context) {
        ensureChannels(context)
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val updateChannel = NotificationChannel(
                CHANNEL_ID,
                "BATVIO App Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new BATVIO Android release is published on GitHub"
            }
            val downloadChannel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                "BATVIO APK Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Live progress and completion notifications for BATVIO APK updates"
                setShowBadge(false)
            }
            nm.createNotificationChannel(updateChannel)
            nm.createNotificationChannel(downloadChannel)
        }
    }

    fun showUpdateAvailableNotification(
        context: Context,
        currentVersion: String,
        release: GitHubReleaseInfo,
        isUrdu: Boolean = false,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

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

        val title = if (isUrdu) "BATVIO اپ ڈیٹ دستیاب ہے!" else "BATVIO Update Available!"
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

    fun showDownloadProgressNotification(
        context: Context,
        release: GitHubReleaseInfo,
        progressPercent: Int,
        bytesDownloaded: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        isVerifying: Boolean = false,
        isUrdu: Boolean = false,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
            putExtra(EXTRA_RELEASE_TAG, release.tagName)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            310,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(context, UpdateNotificationActionReceiver::class.java).apply {
            action = UpdateNotificationActionReceiver.ACTION_CANCEL_DOWNLOAD
            putExtra(EXTRA_RELEASE_TAG, release.tagName)
        }
        val cancelPendingIntent = PendingIntent.getBroadcast(
            context,
            311,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isVerifying) {
            if (isUrdu) "BATVIO v${release.versionName} کی تصدیق ہو رہی ہے" else "Verifying BATVIO v${release.versionName}"
        } else {
            if (isUrdu) "BATVIO v${release.versionName} ڈاؤن لوڈ ہو رہا ہے" else "Downloading BATVIO v${release.versionName}"
        }
        val text = if (isVerifying) {
            if (isUrdu) "SHA-256 اور سگنیچر چیک ہو رہے ہیں..." else "Checking SHA-256 checksum and signature..."
        } else {
            val sizePart = if (totalBytes > 0L) {
                "${UpdateFormatters.formatFileSize(bytesDownloaded)} / ${UpdateFormatters.formatFileSize(totalBytes)}"
            } else {
                UpdateFormatters.formatFileSize(bytesDownloaded)
            }
            val speedPart = if (speedBytesPerSec > 0L) " • ${UpdateFormatters.formatSpeed(speedBytesPerSec)}" else ""
            "$progressPercent% • $sizePart$speedPart"
        }

        val indeterminate = isVerifying || totalBytes <= 0L
        val builder = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setProgress(100, progressPercent.coerceIn(0, 100), indeterminate)
            .setContentIntent(openPendingIntent)

        if (!isVerifying) {
            builder.addAction(
                0,
                if (isUrdu) "منسوخ کریں" else "Cancel",
                cancelPendingIntent
            )
        }

        return try {
            NotificationManagerCompat.from(context).notify(DOWNLOAD_NOTIFICATION_ID, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showDownloadCompletedNotification(
        context: Context,
        release: GitHubReleaseInfo,
        apkFilePath: String,
        isUrdu: Boolean = false,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val file = File(apkFilePath)
        val installIntent = runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }.getOrElse {
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
                putExtra(EXTRA_RELEASE_TAG, release.tagName)
            }
        }

        val installPendingIntent = PendingIntent.getActivity(
            context,
            312,
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isUrdu) {
            "BATVIO v${release.versionName} انسٹال کے لیے تیار ہے"
        } else {
            "BATVIO v${release.versionName} ready to install"
        }
        val body = if (isUrdu) {
            "APK تصدیق شدہ ہے۔ اینڈرائیڈ انسٹالر کھولنے کے لیے ٹیپ کریں۔"
        } else {
            "APK verified. Tap to open the Android installer."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(installPendingIntent)
            .addAction(0, if (isUrdu) "انسٹال کریں" else "Install", installPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(DOWNLOAD_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showInstallPermissionRequiredNotification(
        context: Context,
        release: GitHubReleaseInfo,
        isUrdu: Boolean = false,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val settingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            313,
            settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isUrdu) {
            "انسٹال کی اجازت درکار ہے"
        } else {
            "Install permission required"
        }
        val body = if (isUrdu) {
            "BATVIO v${release.versionName} انسٹال کرنے کے لیے نامعلوم ایپس کی اجازت دیں۔"
        } else {
            "Allow installing unknown apps to finish installing BATVIO v${release.versionName}."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(0, if (isUrdu) "سیٹنگز کھولیں" else "Open Settings", pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(DOWNLOAD_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showDownloadFailedNotification(
        context: Context,
        release: GitHubReleaseInfo,
        message: String,
        isCancelled: Boolean = false,
        isUrdu: Boolean = false,
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
            putExtra(EXTRA_RELEASE_TAG, release.tagName)
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            314,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isCancelled) {
            if (isUrdu) "BATVIO اپ ڈیٹ ڈاؤن لوڈ منسوخ" else "BATVIO update download cancelled"
        } else {
            if (isUrdu) "BATVIO اپ ڈیٹ ڈاؤن لوڈ ناکام" else "BATVIO update download failed"
        }

        val notification = NotificationCompat.Builder(context, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setOngoing(false)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(DOWNLOAD_NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelUpdateNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    fun cancelDownloadNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(DOWNLOAD_NOTIFICATION_ID)
    }
}

