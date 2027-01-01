package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Payments
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessDatabase
import com.example.business.repo.BusinessRepository
import com.example.data.db.AppDatabase
import com.example.data.db.CategoryType
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceRepository
import com.example.ui.components.SelectableCategoryIcons
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.AppIconContainerStyle
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.DashboardLayoutStyle
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.LedgerStylePreset
import com.example.ui.theme.ProfileAppearanceConfig
import com.example.ui.theme.ProfileAppearanceKeys
import com.example.ui.theme.ThemeColorUtils
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TypographyScaleStyle
import com.example.ui.theme.resolveBatvioTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioNavigationAndProfilesRobolectricTest {

    private lateinit var context: Context
    private lateinit var financeDb: AppDatabase
    private lateinit var financeRepo: FinanceRepository
    private lateinit var businessDb: BusinessDatabase
    private lateinit var businessRepo: BusinessRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        financeDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        financeRepo = FinanceRepository(financeDb)

        businessDb = Room.inMemoryDatabaseBuilder(context, BusinessDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        businessRepo = BusinessRepository(businessDb)
    }

    @After
    fun tearDown() {
        financeDb.close()
        businessDb.close()
    }

    @Test
    fun `profile appearance settings stay completely independent across personal and multiple businesses`() = runBlocking {
        val prefsRepo = UserPreferencesRepository(context)
        val personalKey = ProfileAppearanceKeys.PERSONAL
        val biz1Key = ProfileAppearanceKeys.business(1L)
        val biz2Key = ProfileAppearanceKeys.business(2L)

        // Personal uses Classic Blue & White + Standard layout
        prefsRepo.updateProfileAppearance(personalKey) {
            ProfileAppearanceConfig(
                themePreset = AppThemePreset.CLASSIC_BLUE,
                themeMode = ThemeMode.LIGHT,
                dashboardLayout = DashboardLayoutStyle.STANDARD,
                typographyStyle = TypographyScaleStyle.STANDARD,
                iconStyle = AppIconContainerStyle.ROUNDED_SQUARE,
                ledgerDesign = LedgerDesignConfig(preset = LedgerStylePreset.CLASSIC_LEDGER),
            )
        }

        // Business 1 uses Modern Dark + Compact layout + Large typography + Circle icons
        prefsRepo.setProfileThemeSelection(biz1Key, AppThemePreset.DARK_PREMIUM, ThemeMode.DARK)
        prefsRepo.updateProfileAppearance(biz1Key) {
            it.copy(
                dashboardLayout = DashboardLayoutStyle.COMPACT,
                compactCards = true,
                typographyStyle = TypographyScaleStyle.LARGE,
                iconStyle = AppIconContainerStyle.CIRCLE,
            )
        }
        prefsRepo.setProfileLedgerDesign(
            biz1Key,
            LedgerDesignConfig(preset = LedgerStylePreset.TABLE_VIEW)
        )

        // Business 2 uses Midnight Blue + its own custom theme
        val biz2Custom = CustomThemeConfig(
            id = "biz2_gold",
            name = "Apex Gold",
            primaryHex = "#D97706",
            isDark = true
        )
        prefsRepo.saveProfileCustomTheme(biz2Key, biz2Custom, applyImmediately = true)
        prefsRepo.setProfileThemeSelection(biz2Key, AppThemePreset.CUSTOM, ThemeMode.DARK, "biz2_gold")

        val prefs = prefsRepo.preferencesFlow.first()
        val p = prefs.appearanceFor(personalKey)
        val b1 = prefs.appearanceFor(biz1Key)
        val b2 = prefs.appearanceFor(biz2Key)

        // Verify Personal remained untouched
        assertEquals(AppThemePreset.CLASSIC_BLUE, p.themePreset)
        assertEquals(ThemeMode.LIGHT, p.themeMode)
        assertEquals(DashboardLayoutStyle.STANDARD, p.dashboardLayout)
        assertEquals(LedgerStylePreset.CLASSIC_LEDGER, p.ledgerDesign.preset)
        assertTrue(p.customThemes.isEmpty())

        // Verify Business 1 retained its own appearance
        assertEquals(AppThemePreset.DARK_PREMIUM, b1.themePreset)
        assertEquals(ThemeMode.DARK, b1.themeMode)
        assertEquals(DashboardLayoutStyle.COMPACT, b1.dashboardLayout)
        assertEquals(TypographyScaleStyle.LARGE, b1.typographyStyle)
        assertEquals(AppIconContainerStyle.CIRCLE, b1.iconStyle)
        assertTrue(b1.compactCards)
        assertEquals(LedgerStylePreset.TABLE_VIEW, b1.ledgerDesign.preset)

        // Verify Business 2 retained its own custom theme without affecting Personal or Biz 1
        assertEquals(AppThemePreset.CUSTOM, b2.themePreset)
        assertEquals("biz2_gold", b2.activeCustomThemeId)
        assertEquals("Apex Gold", b2.activeCustomTheme?.name)
        assertNotEquals(b1.themePreset, b2.themePreset)
    }

    @Test
    fun `legacy personal theme settings remain preserved via fallback for personal profile`() = runBlocking {
        val prefsRepo = UserPreferencesRepository(context)
        prefsRepo.setThemeSelection(AppThemePreset.MIDNIGHT_BLUE, ThemeMode.DARK)
        prefsRepo.setLedgerDesign(LedgerDesignConfig(preset = LedgerStylePreset.MODERN_FINANCE))

        val prefs = prefsRepo.preferencesFlow.first()
        val personal = prefs.appearanceFor(ProfileAppearanceKeys.PERSONAL)
        assertEquals(AppThemePreset.MIDNIGHT_BLUE, personal.themePreset)
        assertEquals(ThemeMode.DARK, personal.themeMode)
        assertEquals(LedgerStylePreset.MODERN_FINANCE, personal.ledgerDesign.preset)
    }

    @Test
    fun `multi-business creation isolates accounts categories and rejects duplicate names`() = runBlocking {
        businessRepo.ensureSeeded("PKR", businessId = 1L)
        val firstName = "Alpha Trading"
        businessRepo.updateBusinessProfileName(firstName, "PKR", businessId = 1L)

        // Add an account only in Business 1
        val biz1Acct = businessRepo.saveAccount(
            BusinessAccountEntity(
                businessId = 1L,
                name = "Alpha Vault",
                type = BusinessAccountType.CASH,
                openingBalanceMinor = 50_000_00L
            )
        )
        assertTrue(biz1Acct > 0L)

        // Duplicate name (case-insensitive) should fail
        var duplicateRejected = false
        runCatching { businessRepo.createBusinessProfile("alpha trading", "PKR") }
            .onFailure { duplicateRejected = true }
        assertTrue("Duplicate business profile name must be rejected", duplicateRejected)

        // Create second business profile
        val second = businessRepo.createBusinessProfile("Beta Mart", "USD")
        assertTrue(second.id > 1L)
        assertEquals("Beta Mart", second.businessName)
        assertEquals("USD", second.currency)

        // Switch active business to Beta Mart
        businessRepo.activeBusinessId = second.id
        val secondAccounts = businessDb.accountDao().getAllOnce(second.id)
        val secondCategories = businessDb.categoryDao().getAllOnce(second.id)
        assertTrue(secondAccounts.isNotEmpty())
        assertTrue(secondCategories.isNotEmpty())
        assertTrue(secondAccounts.none { it.name == "Alpha Vault" })

        // Verify Business 1 data is completely preserved
        val firstAccounts = businessDb.accountDao().getAllOnce(1L)
        assertTrue(firstAccounts.any { it.name == "Alpha Vault" })
        val allProfiles = businessDb.profileDao().getAllProfilesOnce()
        assertEquals(2, allProfiles.size)
    }

    @Test
    fun `custom category persists chosen iconKey and prevents case-insensitive duplicates`() = runBlocking {
        financeRepo.ensureSeeded()
        val chosenIcon = "wifi"
        val createdId = financeRepo.createCustomCategory("Fiber Internet", CategoryType.EXPENSE, chosenIcon)
        assertTrue(createdId > 0L)

        val saved = financeDb.categoryDao().getAllOnce().first { it.id == createdId }
        assertEquals("Fiber Internet", saved.name)
        assertEquals(chosenIcon, saved.iconKey)
        assertTrue(saved.isCustom)

        // Every selectable icon option resolves cleanly to a dedicated vector (not generic Payments fallback)
        for (opt in SelectableCategoryIcons) {
            assertNotEquals(
                "Icon key '${opt.key}' should resolve to a dedicated icon",
                Icons.Outlined.Payments,
                categoryIconFor(opt.key)
            )
        }

        // Duplicate name for same type is rejected case-insensitively
        var duplicateRejected = false
        runCatching { financeRepo.createCustomCategory("fiber internet", CategoryType.EXPENSE, "bolt") }
            .onFailure { duplicateRejected = true }
        assertTrue("Duplicate expense category must be rejected", duplicateRejected)

        // Same name allowed for a different category type (INCOME vs EXPENSE)
        val incomeId = financeRepo.createCustomCategory("Fiber Internet", CategoryType.INCOME, "work")
        assertTrue(incomeId > 0L)
    }

    @Test
    fun `all 8 featured themes appear in featuredPresets and meet WCAG contrast`() {
        val featured = AppThemePreset.featuredPresets
        assertEquals(8, featured.size)
        val names = featured.map { it.labelEn }
        assertTrue(names.contains("Ocean Blue"))
        assertTrue(names.contains("Midnight Black"))
        assertTrue(names.contains("Aurora Purple"))
        assertTrue(names.contains("Emerald Green"))
        assertTrue(names.contains("Sunset Orange"))
        assertTrue(names.contains("Rose Pink"))
        assertTrue(names.contains("Arctic Silver"))
        assertTrue(names.contains("Elegant Grey"))

        featured.forEach { preset ->
            val light = resolveBatvioTheme(preset, ThemeMode.LIGHT, CustomThemeConfig(), false)
            val dark = resolveBatvioTheme(preset, ThemeMode.DARK, CustomThemeConfig(isDark = true), true)
            assertTrue(ThemeColorUtils.contrastRatio(light.colorScheme.onBackground, light.colorScheme.background) >= 4.5)
            assertTrue(ThemeColorUtils.contrastRatio(dark.colorScheme.onBackground, dark.colorScheme.background) >= 4.5)
        }
    }
}
