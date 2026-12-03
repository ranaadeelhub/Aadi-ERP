package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.DefaultSeedData
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.UserPreferences
import com.example.i18n.AppLanguage
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionEntrySheet
import com.example.ui.screens.TransactionReceiptSheet
import com.example.ui.theme.FamilyFinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class FinanceUiRedesignRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleAccount = AccountEntity(
        id = 1L,
        name = "Cash Wallet",
        type = AccountType.CASH,
        scope = AccountScope.PERSONAL,
        currency = "PKR",
        openingBalanceMinor = 500_000L
    )

    private val sampleTx = TransactionEntity(
        id = 42L,
        type = TransactionType.EXPENSE,
        amountMinor = 125_000L,
        accountId = 1L,
        categoryId = 112L,
        note = "Family Dinner",
        timestamp = 1_733_040_000_000L
    )

    @Test
    fun `home dashboard displays profile balance toggle monthly stats 4 actions and categories grid`() {
        var hideState by mutableStateOf(false)
        var clickedCatId: Long? = null
        var clickedSavings = false

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    HomeDashboardScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(
                                onboardingCompleted = true,
                                language = AppLanguage.EN,
                                userName = "Adeel",
                                currencyCode = "PKR",
                                hideBalances = hideState
                            ),
                            accounts = listOf(sampleAccount),
                            accountBalances = mapOf(1L to 500_000L),
                            categories = DefaultSeedData.allDefaultCategories,
                            totalBalanceMinor = 500_000L,
                            monthlyIncomeMinor = 800_000L,
                            monthlyExpenseMinor = 300_000L,
                            monthlyRemainingMinor = 500_000L
                        ),
                        onQuickAction = {},
                        onOpenAllTransactions = {},
                        onOpenAccounts = {},
                        onEditTransaction = {},
                        onOpenModule = {},
                        onToggleHideBalances = { hideState = it },
                        onQuickCategoryExpense = { clickedCatId = it },
                        onOpenSavings = { clickedSavings = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("dashboard_profile_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_user_name").assertIsDisplayed()
        composeRule.onNodeWithText("Adeel").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_total_balance").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_money_in").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_money_out").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_monthly_income", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_monthly_expense", useUnmergedTree = true).assertIsDisplayed()

        // Toggle Hide Balance
        composeRule.onNodeWithTag("dashboard_toggle_balance_visibility").performClick()
        composeRule.waitForIdle()
        assertTrue(hideState)
        composeRule.onNodeWithTag("dashboard_total_balance").assertIsDisplayed()
        composeRule.onAllNodes(hasTestTag("dashboard_total_balance")).assertCountEquals(1)

        // 4 main action buttons
        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("quick_loans"))
        composeRule.onNodeWithTag("quick_money_in").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_money_out").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_loans").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_transfer").assertIsDisplayed()

        // Categories Strip
        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("dashboard_categories_row"))
        composeRule.onNodeWithTag("dashboard_cat_food").performClick()
        assertEquals(112L, clickedCatId)
        composeRule.onNodeWithTag("dashboard_categories_row").performScrollToNode(hasTestTag("dashboard_cat_savings"))
        composeRule.onNodeWithTag("dashboard_cat_savings").performClick()
        assertTrue(clickedSavings)
    }

    @Test
    fun `settings has single export button and single import button`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    SettingsScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true)
                        ),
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
                        onPrepareAutoImportUri = {},
                        onOpenAccounts = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_export_button"))
        composeRule.onAllNodesWithTag("settings_export_button").assertCountEquals(1)
        composeRule.onAllNodesWithTag("settings_import_button").assertCountEquals(1)

        composeRule.onNodeWithTag("settings_export_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("export_passphrase_input").assertIsDisplayed()
        composeRule.onNodeWithTag("export_confirm_ffbak_button").assertIsDisplayed()
        composeRule.onAllNodesWithTag("export_format_json").assertCountEquals(0)
        composeRule.onAllNodesWithTag("export_format_csv").assertCountEquals(0)
    }

    @Test
    fun `entry screen saves cleanly with category fallback note and supports delete inside ledger entry`() {
        var savedNote: String? = null
        var savedCatId: Long? = null
        var deletedTx: TransactionEntity? = null
        var editingState by mutableStateOf<TransactionEntity?>(null)

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    TransactionEntrySheet(
                        initialType = TransactionType.EXPENSE,
                        editingTransaction = editingState,
                        existingSplits = emptyList(),
                        existingReceiptUri = null,
                        accounts = listOf(sampleAccount),
                        categories = DefaultSeedData.allDefaultCategories,
                        members = emptyList(),
                        currencyCode = "PKR",
                        isUrdu = false,
                        onAddCustomCategory = { _, _ -> },
                        onSave = { _, _, _, _, catId, _, note, _, _, _, _ ->
                            savedCatId = catId
                            savedNote = note
                        },
                        onDismiss = {},
                        initialCategoryId = 112L,
                        onDelete = { deletedTx = it }
                    )
                }
            }
        }

        // Enter amount only; note auto-defaults to selected category ("Food")
        composeRule.onNodeWithTag("tx_amount_input").performTextInput("1500")
        composeRule.onNodeWithTag("tx_save_button").performClick()
        assertEquals(112L, savedCatId)
        assertEquals("Food", savedNote)

        // Now verify delete inside existing ledger entry
        editingState = sampleTx
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_entry_header_delete_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_delete_confirm_button").performClick()
        assertNotNull(deletedTx)
        assertEquals(sampleTx.id, deletedTx?.id)
    }

    @Test
    fun `receipt summary screen shows amount date and category clearly`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    TransactionReceiptSheet(
                        tx = sampleTx,
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
                            accounts = listOf(sampleAccount),
                            categories = DefaultSeedData.allDefaultCategories,
                            transactions = listOf(sampleTx)
                        ),
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("receipt_preview_card").assertIsDisplayed()
        composeRule.onNodeWithText("Food").assertIsDisplayed()
        composeRule.onNodeWithText("Category").assertIsDisplayed()
        composeRule.onNodeWithText("Date").assertIsDisplayed()
    }

    @Test
    fun `accounts edit dialog displays locked opening balance card cleanly`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    AccountsScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
                            accounts = listOf(sampleAccount),
                            accountBalances = mapOf(1L to 500_000L)
                        ),
                        onSaveAccount = { _, _, _, _, _, _ -> },
                        onAddBalanceAdjustment = { _, _, _, _, _, _ -> },
                        onToggleArchive = {},
                        onEditTransaction = {},
                        onOpenReceipt = {},
                        onOpenMoveMoney = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("wallet_total_balance_card").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_account_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("account_opening_locked_card").assertIsDisplayed()
    }

    @Test
    fun `analytics screen renders period filters expense overview by category spending trend and insight`() {
        val now = System.currentTimeMillis()
        val recentExpense = sampleTx.copy(id = 77L, timestamp = now)
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    com.example.ui.screens.ReportsScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
                            accounts = listOf(sampleAccount),
                            accountBalances = mapOf(1L to 500_000L),
                            categories = DefaultSeedData.allDefaultCategories,
                            transactions = listOf(recentExpense),
                            monthlyExpenseMinor = 125_000L,
                            monthlyIncomeMinor = 500_000L,
                            totalBalanceMinor = 500_000L
                        ),
                        onSaveBudget = { _, _, _ -> },
                        onDeleteBudget = {},
                        onAddGoal = { _, _, _, _, _ -> },
                        onContributeGoal = { _, _, _, _ -> },
                        onDeleteGoal = {},
                        onAddAssetLiability = { _, _, _, _, _ -> },
                        onDeleteAssetLiability = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("analytics_header_title").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_period_THIS_MONTH").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_period_LAST_MONTH").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_period_THIS_YEAR").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_expense_overview_card").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list").performScrollToNode(hasTestTag("analytics_by_category_card"))
        composeRule.onNodeWithTag("analytics_by_category_card").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list").performScrollToNode(hasTestTag("analytics_spending_trend_card"))
        composeRule.onNodeWithTag("analytics_spending_trend_card").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list").performScrollToNode(hasTestTag("analytics_insight_card"))
        composeRule.onNodeWithTag("analytics_insight_card").assertIsDisplayed()

        // Switch period filter to This Year and verify overview updates cleanly
        composeRule.onNodeWithTag("analytics_list").performScrollToNode(hasTestTag("analytics_period_THIS_YEAR"))
        composeRule.onNodeWithTag("analytics_period_THIS_YEAR").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("analytics_total_expense").assertIsDisplayed()
    }
}
