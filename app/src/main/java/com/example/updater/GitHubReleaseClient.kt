package com.example.updater

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

sealed interface ReleaseFetchResult {
    data class Success(val release: GitHubReleaseInfo) : ReleaseFetchResult
    data class Error(val reason: UpdateErrorReason, val message: String) : ReleaseFetchResult
}

class GitHubReleaseClient(
    private val owner: String = DEFAULT_OWNER,
    private val repo: String = DEFAULT_REPO,
    private val apiBaseUrl: String = DEFAULT_API_BASE,
    private val allowCustomTestHost: Boolean = false,
    private val okHttpClient: OkHttpClient = defaultOkHttpClient(),
) {
    suspend fun fetchLatestPublishedRelease(context: Context? = null): ReleaseFetchResult =
        withContext(Dispatchers.IO) {
            if (context != null && !isNetworkAvailable(context)) {
                return@withContext ReleaseFetchResult.Error(
                    UpdateErrorReason.OFFLINE,
                    "No internet connection detected."
                )
            }

            val base = apiBaseUrl.trimEnd('/')
            val releasesUrl = "$base/repos/$owner/$repo/releases?per_page=10"
            if (!isAllowedUrl(releasesUrl)) {
                return@withContext ReleaseFetchResult.Error(
                    UpdateErrorReason.INVALID_RELEASE,
                    "Blocked untrusted release endpoint."
                )
            }

            val request = Request.Builder()
                .url(releasesUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "Aadi-ERP-Android/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            try {
                okHttpClient.newCall(request).execute().use { response ->
                    if (response.code == 403 || response.code == 429) {
                        val remaining = response.header("X-RateLimit-Remaining")
                        if (response.code == 429 || remaining == "0") {
                            return@withContext ReleaseFetchResult.Error(
                                UpdateErrorReason.RATE_LIMITED,
                                "GitHub API rate limit reached. Please try again later."
                            )
                        }
                    }
                    if (!response.isSuccessful) {
                        return@withContext ReleaseFetchResult.Error(
                            UpdateErrorReason.GITHUB_UNAVAILABLE,
                            "GitHub Releases unavailable (HTTP ${response.code})."
                        )
                    }

                    val bodyStr = response.body?.string().orEmpty()
                    if (bodyStr.isBlank()) {
                        return@withContext ReleaseFetchResult.Error(
                            UpdateErrorReason.INVALID_RELEASE,
                            "Empty response from GitHub Releases."
                        )
                    }

                    val parsed = parseLatestPublishedReleaseFromArray(bodyStr)
                        ?: return@withContext ReleaseFetchResult.Error(
                            UpdateErrorReason.INVALID_RELEASE,
                            "No published Android APK release was found."
                        )

                    val enriched = if (parsed.expectedSha256 == null && !parsed.sha256AssetUrl.isNullOrBlank()) {
                        val shaFromAsset = fetchSha256FromAsset(parsed.sha256AssetUrl, parsed.apkFileName)
                        if (shaFromAsset != null) parsed.copy(expectedSha256 = shaFromAsset) else parsed
                    } else {
                        parsed
                    }

                    ReleaseFetchResult.Success(enriched)
                }
            } catch (_: IOException) {
                ReleaseFetchResult.Error(
                    UpdateErrorReason.GITHUB_UNAVAILABLE,
                    "Unable to reach GitHub. Check your internet connection and try again."
                )
            } catch (e: Exception) {
                ReleaseFetchResult.Error(
                    UpdateErrorReason.INVALID_RELEASE,
                    e.message ?: "Failed to parse release metadata."
                )
            }
        }

    internal fun parseLatestPublishedReleaseFromArray(jsonArrayText: String): GitHubReleaseInfo? {
        val array = JSONArray(jsonArrayText)
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val parsed = parseReleaseObject(obj) ?: continue
            if (!parsed.isDraft && !parsed.isPrerelease) {
                return parsed
            }
        }
        return null
    }

    internal fun parseReleaseObject(obj: JSONObject): GitHubReleaseInfo? {
        val isDraft = obj.optBoolean("draft", false)
        val isPrerelease = obj.optBoolean("prerelease", false)
        if (isDraft || isPrerelease) return null

        val tagName = obj.optString("tag_name", "").trim()
        if (tagName.isBlank()) return null

        val assets = obj.optJSONArray("assets") ?: return null
        var apkName = ""
        var apkUrl = ""
        var apkSize = 0L
        var sha256AssetUrl: String? = null

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "").trim()
            val url = asset.optString("browser_download_url", "").trim()
            if (name.isBlank() || url.isBlank() || !isAllowedUrl(url)) continue

            val lowerName = name.lowercase(Locale.US)
            val lowerUrl = url.lowercase(Locale.US)
            when {
                lowerName.endsWith(".apk") && lowerUrl.endsWith(".apk") -> {
                    // Prefer release APK over debug APK if both somehow exist
                    val isBetter = apkName.isBlank() ||
                        (!apkName.contains("release", ignoreCase = true) && lowerName.contains("release"))
                    if (isBetter) {
                        apkName = name
                        apkUrl = url
                        apkSize = asset.optLong("size", 0L)
                    }
                }
                lowerName.endsWith(".sha256") || lowerName.contains("checksum") -> {
                    if (sha256AssetUrl == null) sha256AssetUrl = url
                }
            }
        }

        if (apkName.isBlank() || apkUrl.isBlank()) return null

        val rawBody = obj.optString("body", "")
        val releaseName = obj.optString("name", "").trim().ifBlank { "Aadi-ERP $tagName" }
        val publishedAtIso = obj.optString("published_at", obj.optString("created_at", ""))
        val htmlUrl = obj.optString("html_url", "")

        return GitHubReleaseInfo(
            tagName = tagName,
            versionName = VersionComparator.normalizeVersion(tagName),
            versionCode = extractVersionCode(rawBody),
            releaseName = releaseName,
            releaseNotes = formatReleaseNotes(rawBody),
            publishedAtIso = publishedAtIso,
            publishedAtFormatted = UpdateFormatters.formatIsoDate(publishedAtIso),
            htmlUrl = htmlUrl,
            apkFileName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            expectedSha256 = extractSha256FromText(rawBody, apkName),
            sha256AssetUrl = sha256AssetUrl,
            isDraft = isDraft,
            isPrerelease = isPrerelease,
        )
    }

    private fun fetchSha256FromAsset(url: String, apkFileName: String): String? {
        if (!isAllowedUrl(url)) return null
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Aadi-ERP-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()
        return try {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val text = resp.body?.string().orEmpty()
                extractSha256FromText(text, apkFileName)
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun isAllowedUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        val lowerPath = parsed.encodedPath.lowercase(Locale.US)
        if (lowerPath.contains("/actions/artifacts/") || lowerPath.contains("/archive/")) {
            return false
        }
        if (allowCustomTestHost) {
            return parsed.scheme == "http" || parsed.scheme == "https"
        }
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase(Locale.US)
        return host == "api.github.com" ||
            host == "github.com" ||
            host.endsWith(".github.com") ||
            host.endsWith(".githubusercontent.com")
    }

    companion object {
        const val DEFAULT_OWNER = "ranaadeelhub"
        const val DEFAULT_REPO = "Aadi-ERP"
        const val DEFAULT_API_BASE = "https://api.github.com"

        private val SHA_LABEL_REGEX = Regex(
            """SHA-256\s*(?:Checksum)?\s*[:*`\-\s]*([A-Fa-f0-9]{64})""",
            RegexOption.IGNORE_CASE
        )
        private val HEX_64_REGEX = Regex("""\b([A-Fa-f0-9]{64})\b""")
        private val VERSION_CODE_REGEX = Regex(
            """(?:Version\s*Code|App\s*Build|Build\s*Number)\s*[:*`\s]*(\d+)""",
            RegexOption.IGNORE_CASE
        )

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun isNetworkAvailable(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return true
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        fun extractSha256FromText(text: String, apkFileName: String): String? {
            if (text.isBlank()) return null

            // Check sha256sum lines first: "<64-hex>  <filename>"
            for (line in text.lineSequence()) {
                val trimmed = line.trim()
                if (apkFileName.isNotBlank() && trimmed.contains(apkFileName, ignoreCase = true)) {
                    val match = HEX_64_REGEX.find(trimmed)
                    if (match != null) return match.groupValues[1].lowercase(Locale.US)
                }
            }

            // Explicit SHA-256 Checksum field in release markdown
            SHA_LABEL_REGEX.find(text)?.let { match ->
                return match.groupValues[1].lowercase(Locale.US)
            }

            // Single-hash checksum file fallback (skip .aab lines)
            val nonAabLines = text.lineSequence()
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.endsWith(".aab", ignoreCase = true) }
                .joinToString("\n")
            return HEX_64_REGEX.find(nonAabLines)?.groupValues?.get(1)?.lowercase(Locale.US)
        }

        fun extractVersionCode(body: String): Long? {
            return VERSION_CODE_REGEX.find(body)?.groupValues?.getOrNull(1)?.toLongOrNull()
        }

        fun formatReleaseNotes(rawBody: String): String {
            if (rawBody.isBlank()) return "Performance improvements, bug fixes, and stability enhancements."
            val lines = rawBody.lines()
                .map { it.trim() }
                .filterNot {
                    it.startsWith("http://") ||
                        it.startsWith("https://") ||
                        it.contains("Direct Download URL", ignoreCase = true) ||
                        it.contains("SHA-256 Checksum", ignoreCase = true)
                }
                .map { line ->
                    line.removePrefix("### ")
                        .removePrefix("## ")
                        .removePrefix("# ")
                        .replace("**", "")
                        .replace("`", "")
                }
                .filter { it.isNotBlank() }
            return lines.joinToString("\n").ifBlank {
                "Performance improvements, bug fixes, and stability enhancements."
            }
        }
    }
}
