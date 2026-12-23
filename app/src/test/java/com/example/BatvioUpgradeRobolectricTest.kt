package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AssistantLedgerSnapshot
import com.example.assistant.AssistantTone
import com.example.assistant.BatvioSmartAssistantEngine
import com.example.assistant.ParsedAssistantQuery
import com.example.assistant.SmartQueryParser
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.LoanDirection
import com.example.data.db.LoanEntity
import com.example.data.db.LoanRepaymentEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferencesRepository
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BatvioAppIcon
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.ThemeColorUtils
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.resolveBatvioTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioUpgradeRobolectricTest {

    // --- 1. Theme System & WCAG Contrast ---

    @Test
    fun `all 12 theme presets resolve with readable WCAG AA contrast`() {
        assertEquals(12, AppThemePreset.entries.size)
        for (preset in AppThemePreset.entries) {
            val lightTokens = resolveBatvioTheme(
                preset = preset,
                themeMode = ThemeMode.LIGHT,
                customConfig = CustomThemeConfig(name = "Test"),
                systemIsDark = false,
            )
            val darkTokens = resolveBatvioTheme(
                preset = preset,
                themeMode = ThemeMode.DARK,
                customConfig = CustomThemeConfig(name = "Test Dark", isDark = true),
                systemIsDark = true,
            )

            assertTrue(
                "Light onBackground contrast low for ${preset.id}",
                ThemeColorUtils.contrastRatio(lightTokens.colorScheme.onBackground, lightTokens.colorScheme.background) >= 4.5
            )
            assertTrue(
                "Light onSurface contrast low for ${preset.id}",
                ThemeColorUtils.contrastRatio(lightTokens.colorScheme.onSurface, lightTokens.colorScheme.surface) >= 4.5
            )
            assertTrue(
                "Light onPrimary contrast low for ${preset.id}",
                ThemeColorUtils.contrastRatio(lightTokens.colorScheme.onPrimary, lightTokens.colorScheme.primary) >= 4.5
            )
            assertTrue(
                "Dark onBackground contrast low for ${preset.id}",
                ThemeColorUtils.contrastRatio(darkTokens.colorScheme.onBackground, darkTokens.colorScheme.background) >= 4.5
            )
            assertTrue(
                "Dark onSurface contrast low for ${preset.id}",
                ThemeColorUtils.contrastRatio(darkTokens.colorScheme.onSurface, darkTokens.colorScheme.surface) >= 4.5
            )
            assertTrue(
                "Dark onPrimary contrast low for ${preset.id}",
                ThemeColorUtils.contrastRatio(darkTokens.colorScheme.onPrimary, darkTokens.colorScheme.primary) >= 4.5
            )
        }
    }

    @Test
    fun `custom theme JSON serialization round-trip preserves all 8 color roles`() {
        val configs = listOf(
            CustomThemeConfig(
                id = "t1",
                name = "Brand One",
                primaryHex = "#0EA5E9",
                secondaryHex = "#0369A1",
                accentHex = "#10B981",
                backgroundHex = "#F0F9FF",
                cardHex = "#FFFFFF",
                textHex = "#0F172A",
                navHex = "#E0F2FE",
                buttonHex = "#0284C7",
                isDark = false,
            ),
            CustomThemeConfig(
                id = "t2",
                name = "Night Vault",
                primaryHex = "#38BDF8",
                secondaryHex = "#818CF8",
                accentHex = "#34D399",
                backgroundHex = "#0B1120",
                cardHex = "#111827",
                textHex = "#F8FAFC",
                navHex = "#0F172A",
                buttonHex = "#0EA5E9",
                isDark = true,
            ),
        )
        val encoded = CustomThemeConfig.serializeList(configs)
        val decoded = CustomThemeConfig.deserializeList(encoded)
        assertEquals(configs, decoded)
    }

    @Test
    fun `unreadable custom text color is auto-corrected for accessibility`() {
        val badCustom = CustomThemeConfig(
            id = "bad",
            name = "Low Contrast",
            backgroundHex = "#FFFFFF",
            cardHex = "#FFFFFF",
            textHex = "#FEFEFE", // near-invisible white on white
            primaryHex = "#FFFF00", // bright yellow
            isDark = false,
        )
        val resolved = resolveBatvioTheme(
            preset = AppThemePreset.CUSTOM,
            themeMode = ThemeMode.LIGHT,
            customConfig = badCustom,
            systemIsDark = false,
        )
        assertTrue(
            ThemeColorUtils.contrastRatio(resolved.colorScheme.onBackground, resolved.colorScheme.background) >= 4.5
        )
        assertTrue(
            ThemeColorUtils.contrastRatio(resolved.colorScheme.onPrimary, resolved.colorScheme.primary) >= 4.5
        )
        val corrected = ThemeColorUtils.ensureReadableForeground(Color.White, Color.White, 4.5)
        assertTrue(ThemeColorUtils.contrastRatio(corrected, Color.White) >= 4.5)
    }

    @Test
    fun `appearance preferences persist in DataStore without affecting Room DB`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = UserPreferencesRepository(context)
        val custom = CustomThemeConfig(id = "saved_1", name = "My Emerald", primaryHex = "#059669")

        repo.saveCustomTheme(custom, applyImmediately = true)
        repo.setThemeSelection(AppThemePreset.CUSTOM, ThemeMode.DARK, "saved_1")
        repo.setSelectedAppIcon(BatvioAppIcon.DARK_PREMIUM.id)

        val prefs = repo.preferencesFlow.first()
        assertEquals(AppThemePreset.CUSTOM, prefs.themePreset)
        assertEquals(ThemeMode.DARK, prefs.themeMode)
        assertEquals("saved_1", prefs.activeCustomThemeId)
        assertEquals("My Emerald", prefs.activeCustomTheme?.name)
        assertEquals(BatvioAppIcon.DARK_PREMIUM.id, prefs.selectedAppIconId)
    }

    // --- 2. Launcher Icon Aliases ---

    @Test
    fun `app icon manager keeps exactly one alias enabled across 10 icons`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(10, BatvioAppIcon.entries.size)

        val target = BatvioAppIcon.PREMIUM_BLUE
        assertTrue(AppIconManager.applyLauncherIcon(context, target))
        assertEquals(target, AppIconManager.getCurrentlyEnabledIcon(context))

        val pm = context.packageManager
        val pkg = context.packageName
        var enabledCount = 0
        for (icon in BatvioAppIcon.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(pkg, icon.aliasClassName))
            if (icon == target) {
                assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state)
                enabledCount++
            } else {
                assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state)
            }
        }
        assertEquals(1, enabledCount)

        // Switch back to default Classic B
        assertTrue(AppIconManager.applyLauncherIcon(context, BatvioAppIcon.CLASSIC_B))
        assertEquals(BatvioAppIcon.CLASSIC_B, AppIconManager.getCurrentlyEnabledIcon(context))
    }

    // --- 3. Smart Offline Assistant Engine ---

    private fun buildSampleSnapshot(nowMillis: Long): AssistantLedgerSnapshot {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayNoon = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val yesterdayNoon = todayNoon - 86_400_000L
        val lastMonthNoon = (cal.clone() as Calendar).apply {
            add(Calendar.MONTH, -1)
            set(Calendar.DAY_OF_MONTH, 10)
            set(Calendar.HOUR_OF_DAY, 12)
        }.timeInMillis

        val cashPkr = AccountEntity(
            id = 1, name = "Cash Wallet", type = AccountType.CASH, scope = AccountScope.PERSONAL,
            currency = "PKR", openingBalanceMinor = 50_000_00L
        )
        val bankPkr = AccountEntity(
            id = 2, name = "Meezan Bank", type = AccountType.BANK, scope = AccountScope.PERSONAL,
            currency = "PKR", openingBalanceMinor = 100_000_00L
        )
        val usdAccount = AccountEntity(
            id = 3, name = "USD Savings", type = AccountType.BANK, scope = AccountScope.PERSONAL,
            currency = "USD", openingBalanceMinor = 500_00L
        )

        val foodCat = CategoryEntity(id = 10, name = "Grocery", nameUrdu = "راشن", type = CategoryType.EXPENSE)
        val salaryCat = CategoryEntity(id = 11, name = "Salary", nameUrdu = "تنخواہ", type = CategoryType.INCOME)
        val ali = FamilyMemberEntity(id = 20, name = "Ali", relationship = "Brother")

        val txs = listOf(
            // Today income: PKR 10,000
            TransactionEntity(
                id = 101, type = TransactionType.INCOME, amountMinor = 10_000_00L,
                accountId = 2, categoryId = 11, note = "Bonus", timestamp = todayNoon
            ),
            // Today expense: PKR 2,500
            TransactionEntity(
                id = 102, type = TransactionType.EXPENSE, amountMinor = 2_500_00L,
                accountId = 1, categoryId = 10, memberId = 20, note = "Ali grocery", timestamp = todayNoon
            ),
            // Internal transfer: PKR 20,000 (MUST NOT count as income or expense)
            TransactionEntity(
                id = 103, type = TransactionType.TRANSFER, amountMinor = 20_000_00L,
                accountId = 2, toAccountId = 1, note = "Cash withdrawal", timestamp = todayNoon
            ),
            // Deleted expense: PKR 99,000 (MUST be ignored)
            TransactionEntity(
                id = 104, type = TransactionType.EXPENSE, amountMinor = 99_000_00L,
                accountId = 1, categoryId = 10, note = "Cancelled", timestamp = todayNoon, isDeleted = true
            ),
            // Yesterday expense: PKR 1,500
            TransactionEntity(
                id = 105, type = TransactionType.EXPENSE, amountMinor = 1_500_00L,
                accountId = 1, categoryId = 10, note = "Yesterday market", timestamp = yesterdayNoon
            ),
            // Last month expense: PKR 6,000
            TransactionEntity(
                id = 106, type = TransactionType.EXPENSE, amountMinor = 6_000_00L,
                accountId = 2, categoryId = 10, note = "Last month grocery", timestamp = lastMonthNoon
            ),
            // USD income: USD 200 (MUST NOT be added to PKR totals!)
            TransactionEntity(
                id = 107, type = TransactionType.INCOME, amountMinor = 200_00L,
                accountId = 3, note = "Freelance USD", timestamp = todayNoon
            ),
        )

        val loans = listOf(
            LoanEntity(
                id = 301, personName = "Ali", direction = LoanDirection.LENT,
                principalMinor = 15_000_00L, paidMinor = 5_000_00L, accountId = 1,
                createdAt = yesterdayNoon, note = "Urgent loan"
            )
        )
        val repayments = listOf(
            LoanRepaymentEntity(
                id = 401, loanId = 301, amountMinor = 5_000_00L, accountId = 1,
                transactionId = 108, timestamp = todayNoon, note = "First partial repayment"
            )
        )

        return AssistantLedgerSnapshot(
            accounts = listOf(cashPkr, bankPkr, usdAccount),
            transactions = txs,
            categories = listOf(foodCat, salaryCat),
            members = listOf(ali),
            splits = emptyList(),
            loans = loans,
            repayments = repayments,
            defaultCurrencyCode = "PKR",
            nowMillis = nowMillis,
        )
    }

    @Test
    fun `assistant accurately calculates today income and expense excluding transfers deleted and foreign currency`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val snapshot = buildSampleSnapshot(now)

        val incReply = BatvioSmartAssistantEngine.answer("How much income today?", snapshot, isUrdu = false)
        assertTrue(incReply.summaryLines.any { it.valueText.contains("10,000") && it.tone == AssistantTone.INCOME })
        assertTrue(incReply.summaryLines.any { it.valueText.contains("200") && (it.valueText.contains("USD") || it.valueText.contains("$")) })
        assertFalse(incReply.summaryLines.any { it.valueText.contains("20,000") }) // transfer excluded
        assertFalse(incReply.summaryLines.any { it.valueText.contains("10,200") }) // currencies never mixed

        val expReply = BatvioSmartAssistantEngine.answer("آج کتنا خرچ ہوا؟", snapshot, isUrdu = true)
        assertTrue(expReply.summaryLines.any { it.valueText.contains("2,500") && it.tone == AssistantTone.EXPENSE })
        assertFalse(expReply.summaryLines.any { it.valueText.contains("99,000") }) // deleted excluded
        assertFalse(expReply.summaryLines.any { it.valueText.contains("20,000") }) // transfer excluded
    }

    @Test
    fun `assistant excludes opening balances from income and reports partial loan repayments accurately`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val snapshot = buildSampleSnapshot(now)

        // All-time income should only show PKR 10,000 (not opening balance 150,000)
        val totalInc = BatvioSmartAssistantEngine.answer("Total income?", snapshot, isUrdu = false)
        assertTrue(totalInc.summaryLines.any { it.valueText.contains("10,000") })
        assertFalse(totalInc.summaryLines.any { it.valueText.contains("160,000") })

        // Receivables should show remaining PKR 10,000 (15,000 lent - 5,000 repaid)
        val recReply = BatvioSmartAssistantEngine.answer("Who owes me money?", snapshot, isUrdu = false)
        assertTrue(recReply.summaryLines.any { it.valueText.contains("10,000") })

        // Person query for Ali
        val aliReply = BatvioSmartAssistantEngine.answer("How much does Ali owe me?", snapshot, isUrdu = false)
        assertTrue(aliReply.summaryLines.any { it.valueText.contains("10,000") })
    }

    @Test
    fun `assistant handles Urdu kal disambiguation and month comparison`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val snapshot = buildSampleSnapshot(now)

        // Ambiguous bare "کل خرچ کتنا؟" asks clarification (Total vs Yesterday)
        val ambiguous = SmartQueryParser.parse("کل خرچ کتنا؟", snapshot, isUrduPreferred = true)
        assertTrue(ambiguous is ParsedAssistantQuery.ClarificationNeeded)

        // Explicit "کل جمع" means Total Income
        val explicitTotal = SmartQueryParser.parse("میری کل جمع کتنی ہے؟", snapshot, isUrduPreferred = true)
        assertTrue(explicitTotal is ParsedAssistantQuery.AllTimeSummary)

        // Explicit "گزشتہ کل" means Yesterday
        val explicitYesterday = SmartQueryParser.parse("گزشتہ کل کتنا خرچ ہوا؟", snapshot, isUrduPreferred = true)
        assertTrue(explicitYesterday is ParsedAssistantQuery.PeriodSummary)

        // Period comparison: this month (2,500 + 1,500 = 4,000) vs last month (6,000)
        val cmpReply = BatvioSmartAssistantEngine.answer(
            "Compare this month vs last month spending",
            snapshot,
            isUrdu = false
        )
        assertTrue(cmpReply.summaryLines.any { it.valueText.contains("4,000") })
        assertTrue(cmpReply.summaryLines.any { it.valueText.contains("6,000") })
    }

    @Test
    fun `assistant supports custom date range and no-matching-records response`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val snapshot = buildSampleSnapshot(now)

        // Date range with no records
        val emptyReply = BatvioSmartAssistantEngine.answer(
            "Expenses from 2024-01-01 to 2024-01-31",
            snapshot,
            isUrdu = false
        )
        assertTrue(emptyReply.noDataFound)

        // Account balance breakdown stays separated by currency
        val balReply = BatvioSmartAssistantEngine.answer(
            "Balance in each account?",
            snapshot,
            isUrdu = false
        )
        assertNotNull(balReply.summaryLines.firstOrNull { it.label.contains("Cash Wallet") })
        assertNotNull(balReply.summaryLines.firstOrNull { it.label.contains("USD Savings") && (it.valueText.contains("USD") || it.valueText.contains("$")) })
    }
}
