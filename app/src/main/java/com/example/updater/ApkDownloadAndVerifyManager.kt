package com.example.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

class ApkDownloadAndVerifyManager(
    private val context: Context,
    private val allowCustomTestHost: Boolean = false,
    private val okHttpClient: OkHttpClient = defaultDownloadClient(allowCustomTestHost),
) {
    private val activeCall = AtomicReference<Call?>(null)

    fun cancelDownload() {
        activeCall.getAndSet(null)?.cancel()
    }

    suspend fun downloadAndVerify(
        release: GitHubReleaseInfo,
        notifySystem: Boolean = true,
        isUrdu: Boolean = false,
        onState: (UpdateDownloadState) -> Unit,
    ): UpdateDownloadState = withContext(Dispatchers.IO) {
        fun failAndNotify(failed: UpdateDownloadState.Failed): UpdateDownloadState.Failed {
            if (notifySystem) {
                UpdateNotificationHelper.showDownloadFailedNotification(
                    context = context,
                    release = release,
                    message = failed.message,
                    isCancelled = failed.reason == UpdateErrorReason.DOWNLOAD_CANCELLED,
                    isUrdu = isUrdu,
                )
            }
            return failed.also(onState)
        }

        if (!GitHubReleaseClient.isNetworkAvailable(context)) {
            return@withContext failAndNotify(
                UpdateDownloadState.Failed(
                    UpdateErrorReason.OFFLINE,
                    "Internet connection unavailable. Please connect and retry."
                )
            )
        }

        val url = release.apkDownloadUrl.trim()
        if (!isValidDownloadUrl(url)) {
            return@withContext failAndNotify(
                UpdateDownloadState.Failed(
                    UpdateErrorReason.INVALID_RELEASE,
                    "Invalid or untrusted APK download link."
                )
            )
        }

        val expectedSha = release.expectedSha256?.trim()?.lowercase(Locale.US)
        if (expectedSha.isNullOrBlank() || expectedSha.length != 64) {
            return@withContext failAndNotify(
                UpdateDownloadState.Failed(
                    UpdateErrorReason.CHECKSUM_MISSING,
                    "Release checksum missing. Update blocked for your safety."
                )
            )
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        cleanupOldFiles(updatesDir)

        val safeTag = VersionComparator.normalizeVersion(release.tagName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "latest" }
        val targetFile = File(updatesDir, "aadi_erp_update_$safeTag.apk")
        val partFile = File(updatesDir, "aadi_erp_update_$safeTag.apk.part")

        val dirPrefix = updatesDir.canonicalPath + File.separator
        if (!targetFile.canonicalPath.startsWith(dirPrefix) || !partFile.canonicalPath.startsWith(dirPrefix)) {
            return@withContext failAndNotify(
                UpdateDownloadState.Failed(
                    UpdateErrorReason.INVALID_RELEASE,
                    "Invalid update file path."
                )
            )
        }

        onState(
            UpdateDownloadState.Downloading(
                bytesDownloaded = 0L,
                totalBytes = release.apkSizeBytes,
                progressPercent = 0,
                speedBytesPerSec = 0L
            )
        )
        if (notifySystem) {
            UpdateNotificationHelper.showDownloadProgressNotification(
                context = context,
                release = release,
                progressPercent = 0,
                bytesDownloaded = 0L,
                totalBytes = release.apkSizeBytes,
                speedBytesPerSec = 0L,
                isUrdu = isUrdu,
            )
        }

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Aadi-ERP-Android")
            .get()
            .build()

        val call = okHttpClient.newCall(request)
        activeCall.set(call)

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    partFile.delete()
                    return@withContext failAndNotify(
                        UpdateDownloadState.Failed(
                            UpdateErrorReason.DOWNLOAD_FAILED,
                            "Download failed (HTTP ${response.code})."
                        )
                    )
                }

                val body = response.body ?: run {
                    partFile.delete()
                    return@withContext failAndNotify(
                        UpdateDownloadState.Failed(
                            UpdateErrorReason.DOWNLOAD_FAILED,
                            "Empty APK download stream."
                        )
                    )
                }

                val contentLen = body.contentLength()
                val totalBytes = when {
                    contentLen > 0L -> contentLen
                    release.apkSizeBytes > 0L -> release.apkSizeBytes
                    else -> 0L
                }

                var downloaded = 0L
                val startTimeNs = System.nanoTime()
                var lastEmitTimeNs = startTimeNs
                var lastNotifyTimeNs = startTimeNs
                var lastNotifiedPct = 0
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val nowNs = System.nanoTime()
                            val shouldEmitUi = nowNs - lastEmitTimeNs >= 80_000_000L || downloaded == totalBytes
                            if (shouldEmitUi) {
                                lastEmitTimeNs = nowNs
                                val elapsedSec = ((nowNs - startTimeNs).coerceAtLeast(1_000_000L)) / 1_000_000_000.0
                                val speed = (downloaded / elapsedSec).toLong().coerceAtLeast(0L)
                                val pct = if (totalBytes > 0L) {
                                    ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                                } else {
                                    0
                                }
                                onState(
                                    UpdateDownloadState.Downloading(
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        progressPercent = pct,
                                        speedBytesPerSec = speed
                                    )
                                )
                                if (notifySystem && (nowNs - lastNotifyTimeNs >= 450_000_000L || pct >= lastNotifiedPct + 5 || downloaded == totalBytes)) {
                                    lastNotifyTimeNs = nowNs
                                    lastNotifiedPct = pct
                                    UpdateNotificationHelper.showDownloadProgressNotification(
                                        context = context,
                                        release = release,
                                        progressPercent = pct,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        speedBytesPerSec = speed,
                                        isUrdu = isUrdu,
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded <= 0L || (contentLen > 0L && downloaded != contentLen)) {
                    partFile.delete()
                    return@withContext failAndNotify(
                        UpdateDownloadState.Failed(
                            UpdateErrorReason.DOWNLOAD_FAILED,
                            "Incomplete download ($downloaded bytes received)."
                        )
                    )
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
            }

            onState(UpdateDownloadState.Verifying)
            if (notifySystem) {
                UpdateNotificationHelper.showDownloadProgressNotification(
                    context = context,
                    release = release,
                    progressPercent = 100,
                    bytesDownloaded = targetFile.length(),
                    totalBytes = targetFile.length(),
                    speedBytesPerSec = 0L,
                    isVerifying = true,
                    isUrdu = isUrdu,
                )
            }

            // 1. Verify SHA-256 integrity
            val actualSha = computeSha256(targetFile)
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                targetFile.delete()
                return@withContext failAndNotify(
                    UpdateDownloadState.Failed(
                        UpdateErrorReason.CHECKSUM_MISMATCH,
                        "Security verification failed: SHA-256 checksum mismatch."
                    )
                )
            }

            // 2. Verify APK archive validity, package name, and signing compatibility
            val apkCheck = verifyDownloadedApkPackage(targetFile)
            if (apkCheck != null) {
                targetFile.delete()
                return@withContext failAndNotify(apkCheck)
            }

            val finalState = if (canRequestPackageInstalls()) {
                UpdateDownloadState.ReadyToInstall(
                    apkFilePath = targetFile.absolutePath,
                    verifiedSha256 = actualSha,
                    release = release
                ).also { ready ->
                    if (notifySystem) {
                        UpdateNotificationHelper.showDownloadCompletedNotification(
                            context = context,
                            release = release,
                            apkFilePath = ready.apkFilePath,
                            isUrdu = isUrdu,
                        )
                    }
                }
            } else {
                UpdateDownloadState.PermissionRequired(
                    apkFilePath = targetFile.absolutePath,
                    verifiedSha256 = actualSha,
                    release = release
                ).also {
                    if (notifySystem) {
                        UpdateNotificationHelper.showInstallPermissionRequiredNotification(
                            context = context,
                            release = release,
                            isUrdu = isUrdu,
                        )
                    }
                }
            }
            onState(finalState)
            finalState
        } catch (_: CancellationException) {
            partFile.delete()
            failAndNotify(
                UpdateDownloadState.Failed(
                    UpdateErrorReason.DOWNLOAD_CANCELLED,
                    "Download cancelled."
                )
            )
        } catch (e: IOException) {
            partFile.delete()
            val reason = if (call.isCanceled()) UpdateErrorReason.DOWNLOAD_CANCELLED else UpdateErrorReason.DOWNLOAD_FAILED
            val msg = if (call.isCanceled()) "Download cancelled." else "Download interrupted: ${e.message ?: "network error"}"
            failAndNotify(UpdateDownloadState.Failed(reason, msg))
        } catch (e: Exception) {
            partFile.delete()
            failAndNotify(
                UpdateDownloadState.Failed(
                    UpdateErrorReason.DOWNLOAD_FAILED,
                    e.message ?: "Update download failed."
                )
            )
        } finally {
            activeCall.compareAndSet(call, null)
        }
    }

    internal fun verifyDownloadedApkPackage(apkFile: File): UpdateDownloadState.Failed? {
        if (!apkFile.exists() || apkFile.length() < 4) {
            return UpdateDownloadState.Failed(
                UpdateErrorReason.INVALID_APK,
                "Downloaded APK file is empty or unreadable."
            )
        }

        // Check ZIP/APK magic header ("PK") quickly
        val header = ByteArray(2)
        apkFile.inputStream().use { it.read(header) }
        if (header[0] != 'P'.code.toByte() || header[1] != 'K'.code.toByte()) {
            return UpdateDownloadState.Failed(
                UpdateErrorReason.INVALID_APK,
                "Downloaded file is not a valid Android APK package."
            )
        }

        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        val archiveInfo: PackageInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        } catch (_: Exception) {
            null
        } ?: return UpdateDownloadState.Failed(
            UpdateErrorReason.INVALID_APK,
            "APK package appears corrupted or invalid."
        )

        if (archiveInfo.packageName != context.packageName) {
            return UpdateDownloadState.Failed(
                UpdateErrorReason.INVALID_APK,
                "Package ID mismatch (${archiveInfo.packageName} != ${context.packageName})."
            )
        }

        val installedInfo = getInstalledPackageInfo(pm, flags)
        if (installedInfo != null) {
            val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                archiveInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                archiveInfo.versionCode.toLong()
            }
            val installedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                installedInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                installedInfo.versionCode.toLong()
            }
            if (archiveVersionCode < installedVersionCode) {
                return UpdateDownloadState.Failed(
                    UpdateErrorReason.INVALID_APK,
                    "Downloaded APK version code ($archiveVersionCode) is older than installed ($installedVersionCode)."
                )
            }
        }

        val installedCerts = installedInfo?.let { extractCertificateHashes(it) } ?: emptySet()
        val archiveCerts = extractCertificateHashes(archiveInfo)
        if (installedCerts.isNotEmpty() && archiveCerts.isNotEmpty()) {
            val matches = archiveCerts.any { it in installedCerts }
            if (!matches) {
                return UpdateDownloadState.Failed(
                    UpdateErrorReason.SIGNATURE_MISMATCH,
                    "Signing key mismatch: this release was signed with a different key than the currently installed app. Export an encrypted .ffbak backup in Settings, uninstall once, and install this APK so all future updates install directly."
                )
            }
        }

        return null
    }

    private fun getInstalledPackageInfo(pm: PackageManager, flags: Int): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractCertificateHashes(info: PackageInfo): Set<String> {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
                ?: info.signingInfo?.signingCertificateHistory
                ?: emptyArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: emptyArray()
        }
        return signatures.map { sig ->
            val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            digest.joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildInstallApkIntent(apkFilePath: String): Intent {
        val file = File(apkFilePath)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun isValidDownloadUrl(rawUrl: String): Boolean {
        if (!rawUrl.lowercase(Locale.US).endsWith(".apk")) return false
        return GitHubReleaseClient(allowCustomTestHost = allowCustomTestHost).isAllowedUrl(rawUrl)
    }

    private fun cleanupOldFiles(dir: File) {
        dir.listFiles()?.forEach { f ->
            if (f.isFile && (f.name.endsWith(".apk") || f.name.endsWith(".part"))) {
                f.delete()
            }
        }
    }

    companion object {
        fun defaultDownloadClient(allowCustomTestHost: Boolean = false): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addNetworkInterceptor { chain ->
                val req = chain.request()
                val validator = GitHubReleaseClient(allowCustomTestHost = allowCustomTestHost)
                if (!validator.isAllowedUrl(req.url.toString())) {
                    throw IOException("Blocked redirect to untrusted host: ${req.url.host}")
                }
                chain.proceed(req)
            }
            .build()

        fun computeSha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            file.inputStream().use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    md.update(buffer, 0, read)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
