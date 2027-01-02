package com.example.notifications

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

object LocalNotificationHelper {
    const val CHANNEL_ID = "family_finance_reminders"
    const val CHANNEL_BALANCE_ALERTS = "batvio_balance_alerts"
    const val CHANNEL_BUDGET_ALERTS = "batvio_budget_alerts"

    fun ensureChannel(context: Context) {
        ensureAllChannels(context)
    }

    fun ensureAllChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val reminderChannel = NotificationChannel(
                CHANNEL_ID,
                "BATVIO Reminders",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Offline reminders for due bills and scheduled entries"
            }
            val balanceChannel = NotificationChannel(
                CHANNEL_BALANCE_ALERTS,
                "Account Balance Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Instant phone alerts when an account reaches zero or drops below your custom limit"
                enableVibration(true)
            }
            val budgetChannel = NotificationChannel(
                CHANNEL_BUDGET_ALERTS,
                "Budget Limit Alerts",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Instant phone alerts when a budget nears or reaches its monthly limit"
                enableVibration(true)
            }
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(balanceChannel)
            nm.createNotificationChannel(budgetChannel)
        }
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun openAppPendingIntent(context: Context, requestCode: Int): PendingIntent? {
        return runCatching {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            PendingIntent.getActivity(context, requestCode, intent, flags)
        }.getOrNull()
    }

    fun showReminder(context: Context, id: Int, title: String, body: String) {
        postNotification(
            context = context,
            channelId = CHANNEL_ID,
            id = id,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT,
        )
    }

    fun showAccountEmptyNotification(context: Context, id: Int, title: String, body: String) {
        postNotification(
            context = context,
            channelId = CHANNEL_BALANCE_ALERTS,
            id = id,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH,
        )
    }

    fun showLowBalanceNotification(context: Context, id: Int, title: String, body: String) {
        postNotification(
            context = context,
            channelId = CHANNEL_BALANCE_ALERTS,
            id = id,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH,
        )
    }

    fun showBudgetLimitNotification(context: Context, id: Int, title: String, body: String) {
        postNotification(
            context = context,
            channelId = CHANNEL_BUDGET_ALERTS,
            id = id,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH,
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        id: Int,
        title: String,
        body: String,
        priority: Int,
    ) {
        if (!hasPermission(context)) return
        ensureAllChannels(context)
        val contentIntent = openAppPendingIntent(context, id)
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_update_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_SOUND or NotificationCompat.DEFAULT_VIBRATE)
        if (contentIntent != null) {
            builder.setContentIntent(contentIntent)
        }
        try {
            NotificationManagerCompat.from(context).notify(id, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked at runtime
        }
    }
}
