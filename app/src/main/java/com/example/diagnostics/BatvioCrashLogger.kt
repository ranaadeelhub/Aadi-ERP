package com.example.diagnostics

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Privacy-safe, offline-only crash recorder.
 * Stores technical crash metadata (app version, Android version, stack trace) in app-internal storage
 * without collecting any personal financial data or sending telemetry over the network.
 */
object BatvioCrashLogger {
    private const val DIR_NAME = "diagnostics"
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_REPORT_CHARS = 12_000

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    recordCrash(appContext, thread.name, throwable)
                } catch (_: Throwable) {
                    // Never mask the original crash.
                } finally {
                    previousHandler?.uncaughtException(thread, throwable)
                }
            }
            installed = true
        }
    }

    internal fun recordCrash(context: Context, threadName: String, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        val raw = buildString {
            appendLine("BATVIO Crash Report")
            appendLine("Timestamp (UTC): $iso")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android: API ${Build.VERSION.SDK_INT} (${Build.MANUFACTURER} ${Build.MODEL})")
            appendLine("Thread: $threadName")
            appendLine()
            append(sw.toString())
        }
        val safeReport = if (raw.length > MAX_REPORT_CHARS) {
            raw.take(MAX_REPORT_CHARS) + "\n...[truncated]"
        } else {
            raw
        }
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val tmp = File(dir, "$FILE_NAME.tmp")
        val target = File(dir, FILE_NAME)
        tmp.writeText(safeReport, Charsets.UTF_8)
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    fun readLastCrash(context: Context): String? {
        val file = File(File(context.filesDir, DIR_NAME), FILE_NAME)
        if (!file.exists() || !file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } }.getOrNull()
    }

    fun clearLastCrash(context: Context) {
        runCatching {
            val file = File(File(context.filesDir, DIR_NAME), FILE_NAME)
            if (file.exists()) file.delete()
        }
    }
}
