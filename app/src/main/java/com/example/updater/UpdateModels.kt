package com.example.updater

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class UpdateErrorReason {
    OFFLINE,
    GITHUB_UNAVAILABLE,
    RATE_LIMITED,
    INVALID_RELEASE,
    DOWNLOAD_FAILED,
    DOWNLOAD_CANCELLED,
    CHECKSUM_MISSING,
    CHECKSUM_MISMATCH,
    INVALID_APK,
    SIGNATURE_MISMATCH,
    INSTALL_PERMISSION_REQUIRED,
    INSTALL_LAUNCH_FAILED,
}

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Long?,
    val releaseName: String,
    val releaseNotes: String,
    val publishedAtIso: String,
    val publishedAtFormatted: String,
    val htmlUrl: String,
    val apkFileName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val expectedSha256: String?,
    val sha256AssetUrl: String?,
    val isDraft: Boolean = false,
    val isPrerelease: Boolean = false,
)

sealed interface UpdateAvailability {
    data object Idle : UpdateAvailability
    data object Checking : UpdateAvailability
    data class UpToDate(
        val currentVersionName: String,
        val currentVersionCode: Long,
        val checkedAtMillis: Long,
    ) : UpdateAvailability

    data class UpdateAvailable(
        val currentVersionName: String,
        val currentVersionCode: Long,
        val release: GitHubReleaseInfo,
        val checkedAtMillis: Long,
    ) : UpdateAvailability

    data class CheckFailed(
        val reason: UpdateErrorReason,
        val message: String,
        val checkedAtMillis: Long,
    ) : UpdateAvailability
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState

    data class Downloading(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val progressPercent: Int,
        val speedBytesPerSec: Long,
    ) : UpdateDownloadState

    data object Verifying : UpdateDownloadState

    data class ReadyToInstall(
        val apkFilePath: String,
        val verifiedSha256: String,
        val release: GitHubReleaseInfo,
    ) : UpdateDownloadState

    data class PermissionRequired(
        val apkFilePath: String,
        val verifiedSha256: String,
        val release: GitHubReleaseInfo,
    ) : UpdateDownloadState

    data class Installing(
        val apkFilePath: String,
        val verifiedSha256: String = "",
        val release: GitHubReleaseInfo,
    ) : UpdateDownloadState

    data class Failed(
        val reason: UpdateErrorReason,
        val message: String,
    ) : UpdateDownloadState
}

data class AppUpdateUiState(
    val availability: UpdateAvailability = UpdateAvailability.Idle,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val isSheetOpen: Boolean = false,
    val dashboardDismissedTag: String? = null,
) {
    val availableRelease: GitHubReleaseInfo?
        get() = (availability as? UpdateAvailability.UpdateAvailable)?.release

    val isUpdateAvailable: Boolean
        get() = availability is UpdateAvailability.UpdateAvailable

    val showDashboardBanner: Boolean
        get() = availableRelease != null && availableRelease?.tagName != dashboardDismissedTag
}

object VersionComparator {
    fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim().removePrefix("v").removePrefix("V")
        return trimmed
    }

    /**
     * Compares two semantic version strings (e.g. "v1.1.0" vs "1.0", "1.0.10" vs "1.0.2").
     * Trailing zero segments are treated as equal so "1.0" == "v1.0.0".
     */
    fun compareSemanticVersions(firstRaw: String, secondRaw: String): Int {
        val firstClean = normalizeVersion(firstRaw)
        val secondClean = normalizeVersion(secondRaw)

        val firstParts = firstClean.split("-", limit = 2)
        val secondParts = secondClean.split("-", limit = 2)

        val firstNums = parseNumericSegments(firstParts[0])
        val secondNums = parseNumericSegments(secondParts[0])

        val maxLen = maxOf(firstNums.size, secondNums.size)
        for (i in 0 until maxLen) {
            val a = firstNums.getOrElse(i) { 0 }
            val b = secondNums.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }

        val firstPre = firstParts.getOrNull(1)
        val secondPre = secondParts.getOrNull(1)
        return when {
            firstPre == null && secondPre == null -> 0
            firstPre == null -> 1
            secondPre == null -> -1
            else -> firstPre.compareTo(secondPre, ignoreCase = true)
        }
    }

    private fun parseNumericSegments(core: String): List<Int> {
        if (core.isBlank()) return listOf(0)
        return core.split(".").map { seg ->
            val digits = seg.takeWhile { it.isDigit() }
            digits.toIntOrNull() ?: 0
        }
    }

    fun isUpdateAvailable(
        installedVersionName: String,
        installedVersionCode: Long,
        release: GitHubReleaseInfo,
    ): Boolean {
        if (release.isDraft || release.isPrerelease) return false
        val semVerCmp = compareSemanticVersions(release.versionName, installedVersionName)
        if (semVerCmp > 0) return true
        if (semVerCmp < 0) return false
        return release.versionCode != null && release.versionCode > installedVersionCode
    }
}

object UpdateFormatters {
    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.2f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return "0 KB/s"
        val kb = 1024.0
        val mb = kb * 1024.0
        return when {
            bytesPerSec >= mb -> String.format(Locale.US, "%.2f MB/s", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / kb)
            else -> "$bytesPerSec B/s"
        }
    }

    fun formatIsoDate(isoDate: String): String {
        if (isoDate.isBlank()) return ""
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd",
        )
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = parser.parse(isoDate.trim()) ?: continue
                val out = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                return out.format(parsed)
            } catch (_: Exception) {
                // Try next pattern
            }
        }
        return isoDate.take(10)
    }
}
