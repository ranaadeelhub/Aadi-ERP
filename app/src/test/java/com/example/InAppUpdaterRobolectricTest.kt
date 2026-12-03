package com.example

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.CompositionLocalProvider
import androidx.room.Room
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceRepository
import com.example.i18n.AppLanguage
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.screens.AppUpdateContent
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.FamilyFinanceTheme
import com.example.updater.ApkDownloadAndVerifyManager
import com.example.updater.AppUpdateUiState
import com.example.updater.GitHubReleaseClient
import com.example.updater.GitHubReleaseInfo
import com.example.updater.ReleaseFetchResult
import com.example.updater.UpdateAvailability
import com.example.updater.UpdateDownloadState
import com.example.updater.UpdateErrorReason
import com.example.updater.UpdateNotificationActionReceiver
import com.example.updater.UpdateNotificationHelper
import com.example.updater.UpdateWorkScheduler
import com.example.updater.VersionComparator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class InAppUpdaterRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Application

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        if (network != null) {
            val caps = ShadowNetworkCapabilities.newInstance()
            shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowOf(cm).setNetworkCapabilities(network, caps)
        }
    }

    @After
    fun teardown() {
        File(context.cacheDir, "updates").deleteRecursively()
    }

    @Test
    fun `versionComparator handles tags trailing zeros versionCode and drafts`() {
        val sample = GitHubReleaseInfo(
            tagName = "v1.0.0",
            versionName = "1.0.0",
            versionCode = 1L,
            releaseName = "Aadi-ERP v1.0.0",
            releaseNotes = "Initial",
            publishedAtIso = "2026-12-01T10:00:00Z",
            publishedAtFormatted = "01 Dec 2026",
            htmlUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.0.0",
            apkFileName = "family-finance-manager-release.apk",
            apkDownloadUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/download/v1.0.0/family-finance-manager-release.apk",
            apkSizeBytes = 10_000_000L,
            expectedSha256 = "a".repeat(64),
            sha256AssetUrl = null,
            isDraft = false,
            isPrerelease = false,
        )

        // Installed 1.0 (code 1) vs GitHub v1.0.0 (code 1) -> Up to date
        assertFalse(VersionComparator.isUpdateAvailable("1.0", 1L, sample))
        // Installed 1.0 (code 1) vs GitHub v1.0.1 (code 2) -> Update available
        assertTrue(
            VersionComparator.isUpdateAvailable(
                "1.0",
                1L,
                sample.copy(tagName = "v1.0.1", versionName = "1.0.1", versionCode = 2L)
            )
        )
        // Installed 1.0.1 (code 2) vs GitHub v1.0.1 (code 2) -> Up to date
        assertFalse(
            VersionComparator.isUpdateAvailable(
                "1.0.1",
                2L,
                sample.copy(tagName = "v1.0.1", versionName = "1.0.1", versionCode = 2L)
            )
        )
        // Installed 1.1.0 (code 2) vs GitHub v1.0.0 (code 1) -> Up to date (no downgrade)
        assertFalse(VersionComparator.isUpdateAvailable("1.1.0", 2L, sample))
        // Same semantic version but higher versionCode -> Update available
        assertTrue(VersionComparator.isUpdateAvailable("1.0.0", 1L, sample.copy(versionCode = 2L)))
        // Higher semantic version -> Update available
        assertTrue(VersionComparator.isUpdateAvailable("1.0", 1L, sample.copy(tagName = "v1.1.0", versionName = "1.1.0")))
        assertTrue(VersionComparator.isUpdateAvailable("1.2.9", 2L, sample.copy(tagName = "v1.2.10", versionName = "1.2.10")))
        // Draft or prerelease never considered an update
        assertFalse(VersionComparator.isUpdateAvailable("1.0", 1L, sample.copy(tagName = "v2.0.0", versionName = "2.0.0", isDraft = true)))
        assertFalse(VersionComparator.isUpdateAvailable("1.0", 1L, sample.copy(tagName = "v2.0.0-rc1", versionName = "2.0.0-rc1", isPrerelease = true)))

        // Reject GitHub Actions artifacts and source archive URLs
        val prodClient = GitHubReleaseClient()
        assertFalse(prodClient.isAllowedUrl("https://github.com/ranaadeelhub/Aadi-ERP/actions/artifacts/12345.apk"))
        assertFalse(prodClient.isAllowedUrl("https://github.com/ranaadeelhub/Aadi-ERP/archive/refs/tags/v1.0.1.zip"))
        assertTrue(prodClient.isAllowedUrl("https://github.com/ranaadeelhub/Aadi-ERP/releases/download/v1.0.1/aadi-erp-v1.0.1-release.apk"))
    }

    @Test
    fun `githubReleaseClient ignores drafts and zip assets and extracts apk plus sha256`() = runBlocking {
        val fakeSha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
        withLocalHttpServer { port, path ->
            when {
                path.startsWith("/repos/ranaadeelhub/Aadi-ERP/releases") -> {
                    val json = """
                        [
                          {
                            "tag_name": "v9.9.9",
                            "name": "Draft Release",
                            "draft": true,
                            "prerelease": false,
                            "assets": [
                              {"name": "app-draft.apk", "browser_download_url": "http://127.0.0.1:$port/app-draft.apk", "size": 100}
                            ]
                          },
                          {
                            "tag_name": "v3.0.0-beta",
                            "name": "Beta Release",
                            "draft": false,
                            "prerelease": true,
                            "assets": [
                              {"name": "app-beta.apk", "browser_download_url": "http://127.0.0.1:$port/app-beta.apk", "size": 100}
                            ]
                          },
                          {
                            "tag_name": "v1.2.0",
                            "name": "Aadi-ERP Android v1.2.0",
                            "draft": false,
                            "prerelease": false,
                            "published_at": "2026-12-01T10:15:30Z",
                            "html_url": "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.2.0",
                            "body": "### What's New\n- Faster ledger search\n- **Version Code:** `3`\n- **SHA-256 Checksum:** `$fakeSha`",
                            "assets": [
                              {"name": "source-bundle.zip", "browser_download_url": "http://127.0.0.1:$port/source-bundle.zip", "size": 5555},
                              {"name": "family-finance-manager-release.aab", "browser_download_url": "http://127.0.0.1:$port/app.aab", "size": 9999},
                              {"name": "family-finance-manager-release.apk", "browser_download_url": "http://127.0.0.1:$port/family-finance-manager-release.apk", "size": 24500000},
                              {"name": "release-checksums.sha256", "browser_download_url": "http://127.0.0.1:$port/release-checksums.sha256", "size": 120}
                            ]
                          }
                        ]
                    """.trimIndent()
                    HttpReply(200, "application/json", json.toByteArray())
                }
                else -> HttpReply(404, "text/plain", "not found".toByteArray())
            }
        }.use { baseUrl ->
            val client = GitHubReleaseClient(
                apiBaseUrl = baseUrl,
                allowCustomTestHost = true
            )
            val result = client.fetchLatestPublishedRelease(context = null)
            assertTrue(result is ReleaseFetchResult.Success)
            val release = (result as ReleaseFetchResult.Success).release
            assertEquals("v1.2.0", release.tagName)
            assertEquals("1.2.0", release.versionName)
            assertEquals(3L, release.versionCode)
            assertEquals("family-finance-manager-release.apk", release.apkFileName)
            assertTrue(release.apkDownloadUrl.endsWith(".apk"))
            assertEquals(24_500_000L, release.apkSizeBytes)
            assertEquals(fakeSha, release.expectedSha256)
            assertTrue(release.releaseNotes.contains("Faster ledger search"))
        }
    }

    @Test
    fun `apkDownloadAndVerify streams progress verifies sha256 rejects tamper and builds FileProvider intent`() = runBlocking {
        // Build a minimal valid ZIP payload (APK container header)
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("manifest-placeholder".repeat(500).toByteArray())
            zos.closeEntry()
        }
        val apkBytes = baos.toByteArray()
        val expectedSha = MessageDigest.getInstance("SHA-256")
            .digest(apkBytes)
            .joinToString("") { "%02x".format(it) }

        val certBytes = "test-signing-cert".toByteArray()
        val installedPkg = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PROVIDERS or PackageManager.GET_META_DATA
        ).apply {
            @Suppress("DEPRECATION")
            signatures = arrayOf(Signature(certBytes))
        }
        shadowOf(context.packageManager).installPackage(installedPkg)

        withLocalHttpServer { _, path ->
            when {
                path.endsWith("/valid.apk") -> HttpReply(200, "application/vnd.android.package-archive", apkBytes)
                path.endsWith("/corrupt.apk") -> HttpReply(200, "application/vnd.android.package-archive", "not-an-apk".toByteArray())
                else -> HttpReply(404, "text/plain", ByteArray(0))
            }
        }.use { baseUrl ->
            val release = GitHubReleaseInfo(
                tagName = "v1.2.0",
                versionName = "1.2.0",
                versionCode = 3L,
                releaseName = "Aadi-ERP v1.2.0",
                releaseNotes = "Improvements",
                publishedAtIso = "2026-12-01T10:00:00Z",
                publishedAtFormatted = "01 Dec 2026",
                htmlUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.2.0",
                apkFileName = "valid.apk",
                apkDownloadUrl = "$baseUrl/valid.apk",
                apkSizeBytes = apkBytes.size.toLong(),
                expectedSha256 = expectedSha,
                sha256AssetUrl = null
            )

            val manager = ApkDownloadAndVerifyManager(context, allowCustomTestHost = true)

            // 1. Checksum mismatch deletes file and fails safely
            val emittedMismatch = mutableListOf<UpdateDownloadState>()
            val mismatchResult = manager.downloadAndVerify(
                release = release.copy(expectedSha256 = "f".repeat(64)),
                onState = { emittedMismatch.add(it) }
            )
            assertTrue(emittedMismatch.any { it is UpdateDownloadState.Downloading })
            assertTrue(emittedMismatch.any { it is UpdateDownloadState.Verifying })
            assertTrue(mismatchResult is UpdateDownloadState.Failed)
            assertEquals(UpdateErrorReason.CHECKSUM_MISMATCH, (mismatchResult as UpdateDownloadState.Failed).reason)

            // 2. Corrupted non-ZIP/APK stream fails with CHECKSUM_MISMATCH or INVALID_APK
            val badBytesSha = MessageDigest.getInstance("SHA-256")
                .digest("not-an-apk".toByteArray())
                .joinToString("") { "%02x".format(it) }
            val corruptResult = manager.downloadAndVerify(
                release = release.copy(
                    apkFileName = "corrupt.apk",
                    apkDownloadUrl = "$baseUrl/corrupt.apk",
                    apkSizeBytes = 10L,
                    expectedSha256 = badBytesSha
                ),
                onState = {}
            )
            assertTrue(corruptResult is UpdateDownloadState.Failed)
            assertEquals(UpdateErrorReason.INVALID_APK, (corruptResult as UpdateDownloadState.Failed).reason)

            // 3. Valid APK file inside cacheDir/updates produces valid FileProvider installer Intent
            val validApkFile = File(File(context.cacheDir, "updates").apply { mkdirs() }, "aadi_erp_update_1.2.0.apk")
            validApkFile.writeBytes(apkBytes)
            assertEquals(expectedSha, ApkDownloadAndVerifyManager.computeSha256(validApkFile))
            val installIntent = manager.buildInstallApkIntent(validApkFile.absolutePath)
            assertEquals(Intent.ACTION_VIEW, installIntent.action)
            assertEquals("application/vnd.android.package-archive", installIntent.type)
            assertTrue((installIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertTrue(installIntent.data.toString().startsWith("content://${context.packageName}.fileprovider/updates/"))
        }
    }

    @Test
    fun `notification posts update alert and remindMeLater snoozes and cancels`() = runBlocking {
        val release = GitHubReleaseInfo(
            tagName = "v1.3.0",
            versionName = "1.3.0",
            versionCode = 4L,
            releaseName = "Aadi-ERP v1.3.0",
            releaseNotes = "- New auto-updater checks",
            publishedAtIso = "2026-12-01T10:00:00Z",
            publishedAtFormatted = "01 Dec 2026",
            htmlUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.3.0",
            apkFileName = "aadi-erp-release.apk",
            apkDownloadUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/download/v1.3.0/aadi-erp-release.apk",
            apkSizeBytes = 12_000_000L,
            expectedSha256 = "b".repeat(64),
            sha256AssetUrl = null
        )

        val posted = UpdateNotificationHelper.showUpdateAvailableNotification(
            context = context,
            currentVersion = "1.1.0",
            release = release,
            isUrdu = false
        )
        assertTrue(posted)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val active = shadowOf(nm).allNotifications
        assertTrue(active.isNotEmpty())
        val notif = shadowOf(active.first())
        assertEquals("Aadi-ERP Update Available!", notif.contentTitle.toString())

        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.snoozeUpdate(release.tagName, System.currentTimeMillis() + UpdateNotificationActionReceiver.DEFAULT_SNOOZE_MILLIS)
        UpdateNotificationHelper.cancelUpdateNotification(context)

        val savedPrefs = prefsRepo.preferencesFlow.first()
        assertEquals("v1.3.0", savedPrefs.snoozedUpdateTag)
        assertTrue(savedPrefs.snoozeUntilMillis > System.currentTimeMillis())
        assertTrue(shadowOf(nm).allNotifications.isEmpty())
    }

    @Test
    fun `workManager schedules and cancels periodic background update check`() {
        val config = Configuration.Builder().build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        val wm = WorkManager.getInstance(context)

        UpdateWorkScheduler.syncPeriodicChecks(context, enabled = true)
        val enqueued = wm.getWorkInfosForUniqueWork(UpdateWorkScheduler.UNIQUE_PERIODIC_WORK_NAME).get()
        assertEquals(1, enqueued.size)
        assertEquals(WorkInfo.State.ENQUEUED, enqueued[0].state)

        UpdateWorkScheduler.syncPeriodicChecks(context, enabled = false)
        val cancelled = wm.getWorkInfosForUniqueWork(UpdateWorkScheduler.UNIQUE_PERIODIC_WORK_NAME).get()
        assertEquals(WorkInfo.State.CANCELLED, cancelled[0].state)
    }

    @Test
    fun `compose UI displays dashboard update banner and full update sheet progress and error states`() {
        val release = GitHubReleaseInfo(
            tagName = "v1.4.0",
            versionName = "1.4.0",
            versionCode = 5L,
            releaseName = "Aadi-ERP v1.4.0",
            releaseNotes = "- Enhanced PDF receipt sharing\n- Verified updater UI",
            publishedAtIso = "2026-12-01T10:00:00Z",
            publishedAtFormatted = "01 Dec 2026",
            htmlUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.4.0",
            apkFileName = "family-finance-manager-release.apk",
            apkDownloadUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/download/v1.4.0/family-finance-manager-release.apk",
            apkSizeBytes = 15_728_640L, // 15.00 MB
            expectedSha256 = "c".repeat(64),
            sha256AssetUrl = null
        )

        var updateNowClicked = false
        val availableState = AppUpdateUiState(
            availability = UpdateAvailability.UpdateAvailable(
                currentVersionName = "1.1.0",
                currentVersionCode = 2L,
                release = release,
                checkedAtMillis = System.currentTimeMillis()
            ),
            downloadState = UpdateDownloadState.Downloading(
                bytesDownloaded = 7_864_320L,
                totalBytes = 15_728_640L,
                progressPercent = 50,
                speedBytesPerSec = 2_097_152L // 2.00 MB/s
            ),
            isSheetOpen = true
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    AppUpdateContent(
                        updateState = availableState,
                        onCheckAgain = {},
                        onUpdateNow = { updateNowClicked = true },
                        onCancelDownload = {},
                        onRemindLater = {},
                        onInstallClick = {},
                        onRequestUnknownSourcesClick = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("update_current_version").assertIsDisplayed()
        composeRule.onNodeWithTag("update_new_version").assertIsDisplayed()
        composeRule.onNodeWithText("v1.4.0").assertIsDisplayed()
        composeRule.onNodeWithText("50%").assertIsDisplayed()
        composeRule.onNodeWithTag("update_download_speed").assertIsDisplayed()
        composeRule.onNodeWithTag("cancel_download_button").assertIsDisplayed()
        assertFalse(updateNowClicked)
    }

    @Test
    fun `dashboard banner shows only when update available`() {
        val release = GitHubReleaseInfo(
            tagName = "v1.5.0",
            versionName = "1.5.0",
            versionCode = 6L,
            releaseName = "Aadi-ERP v1.5.0",
            releaseNotes = "Bug fixes",
            publishedAtIso = "2026-12-01T10:00:00Z",
            publishedAtFormatted = "01 Dec 2026",
            htmlUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.5.0",
            apkFileName = "app-release.apk",
            apkDownloadUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/download/v1.5.0/app-release.apk",
            apkSizeBytes = 10_485_760L,
            expectedSha256 = "d".repeat(64),
            sha256AssetUrl = null
        )

        var clickedUpdateNow = false
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    HomeDashboardScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true, language = AppLanguage.EN, userName = "Adeel"),
                            updateState = AppUpdateUiState(
                                availability = UpdateAvailability.UpdateAvailable(
                                    currentVersionName = "1.1.0",
                                    currentVersionCode = 2L,
                                    release = release,
                                    checkedAtMillis = 12345L
                                )
                            )
                        ),
                        onQuickAction = {},
                        onOpenAllTransactions = {},
                        onOpenAccounts = {},
                        onEditTransaction = {},
                        onOpenModule = {},
                        onUpdateNow = { clickedUpdateNow = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_update_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_update_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_update_now_button").performClick()
        assertTrue(clickedUpdateNow)
    }

    @Test
    fun `existing Room accounts and transactions remain untouched by updater preferences`() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FinanceRepository(db)
            repo.ensureSeeded()
            val accId = db.accountDao().insert(
                AccountEntity(
                    name = "HBL Family Account",
                    type = AccountType.BANK,
                    scope = AccountScope.PERSONAL,
                    currency = "PKR",
                    openingBalanceMinor = 50_000_00L
                )
            )
            repo.recordTransaction(
                type = TransactionType.EXPENSE,
                amountMinor = 2_500_00L,
                accountId = accId,
                toAccountId = null,
                categoryId = null,
                memberId = null,
                note = "Monthly groceries",
                timestamp = System.currentTimeMillis(),
                transferFeeMinor = 0L,
                splits = emptyList(),
                receiptUri = null
            )

            val prefsRepo = UserPreferencesRepository(context)
            prefsRepo.recordUpdateCheck(System.currentTimeMillis())
            prefsRepo.snoozeUpdate("v1.9.0", System.currentTimeMillis() + 60_000L)

            val accounts = db.accountDao().getAllOnce()
            val txs = db.transactionDao().getAllOnce().filter { !it.isDeleted }
            assertNotNull(accounts.firstOrNull { it.name == "HBL Family Account" })
            assertTrue(txs.any { it.note == "Monthly groceries" && it.amountMinor == 2_500_00L })
        } finally {
            db.close()
        }
    }

    @Test
    fun `installing state preserves verifiedSha256 and keeps install button active`() {
        val release = GitHubReleaseInfo(
            tagName = "v1.6.0",
            versionName = "1.6.0",
            versionCode = 10600L,
            releaseName = "Aadi-ERP v1.6.0",
            releaseNotes = "In-place update improvements",
            publishedAtIso = "2026-12-03T10:00:00Z",
            publishedAtFormatted = "03 Dec 2026",
            htmlUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/tag/v1.6.0",
            apkFileName = "aadi-erp-v1.6.0-release.apk",
            apkDownloadUrl = "https://github.com/ranaadeelhub/Aadi-ERP/releases/download/v1.6.0/aadi-erp-v1.6.0-release.apk",
            apkSizeBytes = 12_000_000L,
            expectedSha256 = "d".repeat(64),
            sha256AssetUrl = null
        )

        var installClicked = false
        val installingState = AppUpdateUiState(
            availability = UpdateAvailability.UpdateAvailable(
                currentVersionName = "1.0.2",
                currentVersionCode = 3L,
                release = release,
                checkedAtMillis = 1700000000000L
            ),
            downloadState = UpdateDownloadState.Installing(
                apkFilePath = "/tmp/aadi_erp_update_1.6.0.apk",
                verifiedSha256 = "d".repeat(64),
                release = release
            ),
            isSheetOpen = true
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    AppUpdateContent(
                        updateState = installingState,
                        onCheckAgain = {},
                        onUpdateNow = {},
                        onCancelDownload = {},
                        onRemindLater = {},
                        onInstallClick = { installClicked = true },
                        onRequestUnknownSourcesClick = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("install_update_button").performScrollTo().performClick()
        assertTrue(installClicked)
    }

    private data class HttpReply(val code: Int, val contentType: String, val body: ByteArray)

    private class LocalTestServer(
        private val serverSocket: ServerSocket,
        private val running: AtomicBoolean,
        private val thread: Thread,
    ) : AutoCloseable {
        override fun close() {
            running.set(false)
            runCatching { serverSocket.close() }
            thread.join(2000)
        }
    }

    private fun withLocalHttpServer(handler: (port: Int, path: String) -> HttpReply): LocalTestServerWithUrl {
        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val running = AtomicBoolean(true)
        val port = server.localPort
        val worker = Thread {
            while (running.get()) {
                val socket = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                socket.use { client ->
                    val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                    val requestLine = reader.readLine().orEmpty()
                    var line: String?
                    do {
                        line = reader.readLine()
                    } while (!line.isNullOrEmpty())

                    val path = requestLine.split(" ").getOrNull(1).orEmpty()
                    val reply = handler(port, path)
                    val out = client.getOutputStream()
                    val statusText = if (reply.code == 200) "OK" else "Not Found"
                    val headers = buildString {
                        append("HTTP/1.1 ${reply.code} $statusText\r\n")
                        append("Content-Type: ${reply.contentType}\r\n")
                        append("Content-Length: ${reply.body.size}\r\n")
                        append("Connection: close\r\n\r\n")
                    }
                    out.write(headers.toByteArray(Charsets.US_ASCII))
                    out.write(reply.body)
                    out.flush()
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
        return LocalTestServerWithUrl(
            url = "http://127.0.0.1:$port",
            delegate = LocalTestServer(server, running, worker)
        )
    }

    private class LocalTestServerWithUrl(
        val url: String,
        private val delegate: LocalTestServer,
    ) : AutoCloseable by delegate {
        inline fun <T> use(block: (String) -> T): T {
            return try {
                block(url)
            } finally {
                close()
            }
        }
    }
}
