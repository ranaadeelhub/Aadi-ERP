package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AccountEntity
import com.example.data.db.AccountType
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.i18n.AppLanguage
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.i18n.UrduStrings
import com.example.ui.FinanceUiState
import com.example.ui.components.AddEntryActionContent
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.DashboardColorAccent
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.ThemeColorUtils
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.applyDashboardAccent
import com.example.ui.theme.resolveBatvioTheme
import com.example.updater.GitHubReleaseInfo
import com.example.updater.UpdateNotificationActionReceiver
import com.example.updater.UpdateNotificationHelper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioRedesignAndNotificationsRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @After
    fun clearFileProviderCache() {
        runCatching {
            val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            val cache = field.get(null) as? MutableMap<*, *>
            cache?.clear()
        }
    }

    private val sampleRelease = GitHubReleaseInfo(
        tagName = "v1.0.9",
        versionName = "1.0.9",
        versionCode = 9L,
        releaseName = "BATVIO 1.0.9",
        releaseNotes = "Glassmorphism update",
        publishedAtIso = "2026-04-01T10:00:00Z",
        publishedAtFormatted = "01 Apr 2026",
        htmlUrl = "https://github.com/example/batvio/releases/tag/v1.0.9",
        apkFileName = "batvio.apk",
        apkDownloadUrl = "https://github.com/example/batvio/releases/download/v1.0.9/batvio.apk",
        apkSizeBytes = 12_000_000L,
        expectedSha256 = "a".repeat(64),
        sha256AssetUrl = null,
    )

    @Test
    fun `featured 8 themes and all dashboard color accents keep readable contrast`() {
        assertEquals(8, AppThemePreset.featuredPresets.size)
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.OCEAN_BLUE))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.MIDNIGHT_BLACK))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.AURORA_PURPLE))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.EMERALD))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.SUNSET_ORANGE))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.ROSE_PINK))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.ARCTIC_SILVER))
        assertTrue(AppThemePreset.featuredPresets.contains(AppThemePreset.GRAPHITE))

        val baseLight = resolveBatvioTheme(AppThemePreset.CLASSIC_BLUE, ThemeMode.LIGHT, null, false)
        val baseDark = resolveBatvioTheme(AppThemePreset.MIDNIGHT_BLACK, ThemeMode.DARK, null, true)
        for (accent in DashboardColorAccent.entries) {
            val l = applyDashboardAccent(baseLight, accent, "#0F766E")
            val d = applyDashboardAccent(baseDark, accent, "#38BDF8")
            assertTrue(
                "Light contrast low for ${accent.id}",
                ThemeColorUtils.contrastRatio(l.colorScheme.onPrimary, l.colorScheme.primary) >= 3.0
            )
            assertTrue(
                "Dark contrast low for ${accent.id}",
                ThemeColorUtils.contrastRatio(d.colorScheme.onPrimary, d.colorScheme.primary) >= 3.0
            )
        }
    }

    @Test
    fun `dashboard color accent and custom hex persist cleanly in DataStore`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        repo.setDashboardColorAccent(DashboardColorAccent.CUSTOM, "#7C3AED")
        val updated = repo.preferencesFlow.first()
        assertEquals(DashboardColorAccent.CUSTOM, updated.dashboardColorAccent)
        assertEquals("#7C3AED", updated.dashboardCustomHex)

        repo.resetDashboardColorAccent()
        val reset = repo.preferencesFlow.first()
        assertEquals(DashboardColorAccent.DEFAULT, reset.dashboardColorAccent)
        assertEquals("#2468F5", reset.dashboardCustomHex)
    }

    @Test
    fun `plus action panel displays exactly three options and routes correctly`() {
        var moneyClicked = false
        var outClicked = false
        var transferClicked = false

        composeRule.setContent {
            FamilyFinanceTheme {
                AddEntryActionContent(
                    isUrdu = false,
                    onSelectMoneyIn = { moneyClicked = true },
                    onSelectMoneyOut = { outClicked = true },
                    onSelectTransfer = { transferClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("plus_action_money").assertIsDisplayed()
        composeRule.onNodeWithTag("plus_action_money_out").assertIsDisplayed()
        composeRule.onNodeWithTag("plus_action_transfer").assertIsDisplayed()
        composeRule.onNodeWithText("MONEY").assertIsDisplayed()
        composeRule.onNodeWithText("MONEY OUT").assertIsDisplayed()
        composeRule.onNodeWithText("TRANSFER").assertIsDisplayed()

        composeRule.onNodeWithTag("plus_action_money").performClick()
        assertTrue(moneyClicked)
        composeRule.onNodeWithTag("plus_action_money_out").performClick()
        assertTrue(outClicked)
        composeRule.onNodeWithTag("plus_action_transfer").performClick()
        assertTrue(transferClicked)
    }

    @Test
    fun `dashboard income and expense cards open dedicated ledgers and AI button triggers navigation`() {
        var openedIncomeLedger = false
        var openedExpenseLedger = false
        var openedAssistant = false

        val state = FinanceUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true, userName = "Adeel"),
            totalBalanceMinor = 500_00L,
            monthlyIncomeMinor = 800_00L,
            monthlyExpenseMinor = 300_00L,
            accounts = listOf(AccountEntity(id = 1L, name = "Cash", type = AccountType.CASH, openingBalanceMinor = 500_00L)),
            categories = listOf(CategoryEntity(id = 10L, name = "Food", nameUrdu = "کھانا", type = CategoryType.EXPENSE, iconKey = "food")),
            transactions = listOf(
                TransactionEntity(id = 1L, type = TransactionType.EXPENSE, amountMinor = 300_00L, accountId = 1L, categoryId = 10L, timestamp = System.currentTimeMillis(), note = "Dinner")
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    HomeDashboardScreen(
                        state = state,
                        onQuickAction = {},
                        onOpenAllTransactions = {},
                        onOpenAccounts = {},
                        onEditTransaction = {},
                        onOpenModule = {},
                        onOpenAssistant = { openedAssistant = true },
                        onOpenIncomeLedger = { openedIncomeLedger = true },
                        onOpenExpenseLedger = { openedExpenseLedger = true },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_open_assistant_button").performClick()
        assertTrue(openedAssistant)

        composeRule.onNodeWithTag("quick_money_in").performClick()
        assertTrue(openedIncomeLedger)

        composeRule.onNodeWithTag("quick_money_out").performClick()
        assertTrue(openedExpenseLedger)
    }

    @Test
    fun `transactions screen in income ledger mode filters income shows summary and triggers add entry`() {
        var addedType: TransactionType? = null
        val now = System.currentTimeMillis()
        val state = FinanceUiState(
            isReady = true,
            prefs = UserPreferences(onboardingCompleted = true),
            accounts = listOf(AccountEntity(id = 1L, name = "Cash", type = AccountType.CASH, openingBalanceMinor = 0L)),
            transactions = listOf(
                TransactionEntity(id = 1L, type = TransactionType.INCOME, amountMinor = 250_00L, accountId = 1L, timestamp = now, note = "Salary"),
                TransactionEntity(id = 2L, type = TransactionType.EXPENSE, amountMinor = 90_00L, accountId = 1L, timestamp = now, note = "Tea"),
            )
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    TransactionsScreen(
                        state = state,
                        initialFilterType = TransactionType.INCOME,
                        onAddEntry = { addedType = it },
                        onEditTransaction = {},
                        onOpenReceipt = {},
                        onRestoreTransaction = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Income Ledger").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger_summary_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("ledger_tx_row_1").assertIsDisplayed()
        composeRule.onAllNodesWithTag("ledger_tx_row_2").assertCountEquals(0)

        composeRule.onNodeWithTag("ledger_add_entry_button").performClick()
        assertEquals(TransactionType.INCOME, addedType)
    }

    @Test
    fun `settings renders all 11 sections collapsed by default and expands on tap`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides UrduStrings) {
                FamilyFinanceTheme {
                    SettingsScreen(
                        state = FinanceUiState(isReady = true, prefs = UserPreferences(onboardingCompleted = true, language = AppLanguage.UR)),
                        onLanguageChange = {},
                        onThemeChange = {},
                        onCurrencyChange = {},
                        onBusinessModeChange = {},
                        onSetupPin = {},
                        onDisablePin = {},
                        onBiometricChange = {},
                        onAutoLockChange = {},
                        onExportUri = { _, _, _ -> },
                        onPrepareImportUri = { _, _, _ -> },
                        onConfirmImport = { _, _ -> },
                        onDismissImport = {},
                        onOpenAccounts = {},
                        onOpenTrashFolder = {},
                        onSoundEnabledChange = {},
                        onSelectedSoundChange = {},
                        onDashboardColorAccentChange = { _, _ -> },
                        onResetDashboardColorAccent = {},
                    )
                }
            }
        }

        val sections = listOf(
            "settings_section_notifications",
            "settings_section_language",
            "settings_section_appearance",
            "settings_section_currency",
            "settings_section_dashboard_custom",
            "settings_section_personal_finance",
            "settings_section_business",
            "settings_section_backup",
            "settings_section_membership",
            "settings_section_security",
            "settings_section_about",
        )
        for (tag in sections) {
            composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        // Everything starts collapsed by default
        composeRule.onAllNodesWithTag("settings_export_button").assertCountEquals(0)
        composeRule.onAllNodesWithTag("dashboard_custom_live_preview").assertCountEquals(0)

        // Expand Dashboard Customization & verify live preview + controls
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_section_dashboard_custom"))
        composeRule.onNodeWithTag("settings_section_dashboard_custom").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("dashboard_custom_live_preview"))
        composeRule.onNodeWithTag("dashboard_custom_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_custom_apply_button").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_custom_reset_button").assertIsDisplayed()
    }

    @Test
    fun `update and download notification channels and lifecycle notifications work properly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        UpdateNotificationHelper.ensureChannels(app)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertNotNull(nm.getNotificationChannel(UpdateNotificationHelper.CHANNEL_ID))
            assertNotNull(nm.getNotificationChannel(UpdateNotificationHelper.DOWNLOAD_CHANNEL_ID))
        }

        // Progress notification
        assertTrue(
            UpdateNotificationHelper.showDownloadProgressNotification(
                context = app,
                release = sampleRelease,
                progressPercent = 45,
                bytesDownloaded = 5_400_000L,
                totalBytes = 12_000_000L,
                speedBytesPerSec = 900_000L,
            )
        )
        val progressNotif = shadowOf(nm).getNotification(UpdateNotificationHelper.DOWNLOAD_NOTIFICATION_ID)
        assertNotNull(progressNotif)

        // Completed notification with FileProvider install intent
        val updatesDir = File(app.cacheDir, "updates").apply { mkdirs() }
        val fakeApk = File(updatesDir, "batvio_test.apk").apply { writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04)) }
        assertTrue(
            UpdateNotificationHelper.showDownloadCompletedNotification(
                context = app,
                release = sampleRelease,
                apkFilePath = fakeApk.absolutePath,
            )
        )
        val doneNotif = shadowOf(nm).getNotification(UpdateNotificationHelper.DOWNLOAD_NOTIFICATION_ID)
        assertNotNull(doneNotif)
        assertNotNull(doneNotif.contentIntent)
        val savedIntent = shadowOf(doneNotif.contentIntent).savedIntent
        assertEquals(Intent.ACTION_VIEW, savedIntent.action)
        assertEquals("application/vnd.android.package-archive", savedIntent.type)
        assertTrue((savedIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        // Permission-required notification
        assertTrue(
            UpdateNotificationHelper.showInstallPermissionRequiredNotification(app, sampleRelease)
        )

        // Cancel broadcast receiver clears download notification & invokes callback
        var cancelInvoked = false
        UpdateNotificationActionReceiver.onCancelDownloadRequested = { cancelInvoked = true }
        val receiver = UpdateNotificationActionReceiver()
        receiver.onReceive(app, Intent(UpdateNotificationActionReceiver.ACTION_CANCEL_DOWNLOAD))
        assertTrue(cancelInvoked)
        UpdateNotificationActionReceiver.onCancelDownloadRequested = null

        // Failed notification
        assertTrue(
            UpdateNotificationHelper.showDownloadFailedNotification(
                context = app,
                release = sampleRelease,
                message = "Network timeout",
                isCancelled = false,
            )
        )
        UpdateNotificationHelper.cancelDownloadNotification(app)
        assertFalse(shadowOf(nm).allNotifications.any { it.hashCode() == UpdateNotificationHelper.DOWNLOAD_NOTIFICATION_ID })
        fakeApk.delete()
    }
}
