package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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

        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_section_backup"))
        composeRule.onNodeWithTag("settings_section_backup").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("settings_export_button"))
        composeRule.onAllNodesWithTag("settings_export_button").assertCountEquals(1)
        composeRule.onAllNodesWithTag("settings_import_button").assertCountEquals(1)
        composeRule.onAllNodesWithTag("export_passphrase_input").assertCountEquals(0)
        composeRule.onAllNodesWithTag("export_confirm_ffbak_button").assertCountEquals(0)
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

        // Now verify delete inside existing ledger entry requires a mandatory reason
        editingState = sampleTx
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_entry_header_delete_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_delete_confirm_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("tx_delete_reason_input").performTextInput("Wrong entry amount")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_delete_confirm_button").assertIsEnabled().performClick()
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
        composeRule.onNodeWithTag("analytics_period_DAILY").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_period_WEEKLY").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_period_CUSTOM_DATE").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_expense_overview_card").assertIsDisplayed()

        // Verify Daily, Weekly, and Custom Date selection
        composeRule.onNodeWithTag("analytics_period_DAILY").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("analytics_total_expense").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_period_WEEKLY").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("analytics_total_expense").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_period_CUSTOM_DATE").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("analytics_custom_date_range_card").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_custom_from_date").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_custom_to_date").assertIsDisplayed()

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

    @Test
    fun `transaction entry shows per account available balances and prior sent highlight across modes`() {
        val bankAccount = AccountEntity(
            id = 2L,
            name = "Meezan Bank",
            type = AccountType.BANK,
            scope = AccountScope.PERSONAL,
            currency = "PKR",
            openingBalanceMinor = 1_200_000L
        )
        val priorTransfer = TransactionEntity(
            id = 88L,
            type = TransactionType.TRANSFER,
            amountMinor = 250_000L,
            accountId = 1L,
            toAccountId = 2L,
            note = "Bank deposit"
        )
        val priorMemberExpense = TransactionEntity(
            id = 89L,
            type = TransactionType.EXPENSE,
            amountMinor = 75_000L,
            accountId = 1L,
            categoryId = 112L,
            memberId = 10L,
            note = "Groceries for Ayesha"
        )
        val member = com.example.data.db.FamilyMemberEntity(
            id = 10L,
            name = "Ayesha",
            relationship = "Spouse"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    TransactionEntrySheet(
                        initialType = TransactionType.TRANSFER,
                        editingTransaction = null,
                        existingSplits = emptyList(),
                        existingReceiptUri = null,
                        accounts = listOf(sampleAccount, bankAccount),
                        categories = DefaultSeedData.allDefaultCategories,
                        members = listOf(member),
                        currencyCode = "PKR",
                        isUrdu = false,
                        onAddCustomCategory = { _, _ -> },
                        onSave = { _, _, _, _, _, _, _, _, _, _, _ -> },
                        onDismiss = {},
                        accountBalances = mapOf(1L to 500_000L, 2L to 1_200_000L),
                        transactions = listOf(priorTransfer, priorMemberExpense)
                    )
                }
            }
        }

        // Verify available balances on source and destination accounts in Transfer mode
        composeRule.onNodeWithTag("tx_account_balance_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tx_account_balance_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tx_to_account_balance_2", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

        // Verify recipient highlight shows destination and previously sent amount (Rs. 2,500)
        composeRule.onNodeWithTag("tx_recipient_prior_highlight").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Going to: Meezan Bank", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Rs. 2,500", useUnmergedTree = true).assertIsDisplayed()

        // Switch to Money Out (Expense) and select family member Ayesha -> highlight shows previously sent Rs. 750
        composeRule.onNodeWithTag("tx_type_EXPENSE").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_account_balance_1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tx_member_chip_10").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_recipient_prior_highlight").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Going to: Ayesha", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Rs. 750", useUnmergedTree = true).assertIsDisplayed()

        // Switch to Money In (Income) -> available balances & highlight card still visible
        composeRule.onNodeWithTag("tx_type_INCOME").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_account_balance_1", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("tx_recipient_prior_highlight").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `money move out sheet displays available balances and prior transfer highlight`() {
        val bankAccount = AccountEntity(
            id = 2L,
            name = "HBL Savings",
            type = AccountType.BANK,
            scope = AccountScope.PERSONAL,
            currency = "PKR",
            openingBalanceMinor = 900_000L
        )
        val priorTransfer = TransactionEntity(
            id = 91L,
            type = TransactionType.TRANSFER,
            amountMinor = 400_000L,
            accountId = 1L,
            toAccountId = 2L,
            note = "Monthly savings"
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    com.example.ui.screens.MoneyMoveOutSheet(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
                            accounts = listOf(sampleAccount, bankAccount),
                            accountBalances = mapOf(1L to 500_000L, 2L to 900_000L),
                            transactions = listOf(priorTransfer)
                        ),
                        onExecuteTransfer = { _, _, _, _, _, _, _, _ -> },
                        onOpenReceipt = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("move_out_src_balance_1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("move_out_dst_balance_2", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("move_out_recipient_highlight").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Going to: HBL Savings", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Rs. 4,000", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `reports screen renders six month cashflow chart pdf export buttons and calendar navigation`() {
        val now = System.currentTimeMillis()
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
                            transactions = listOf(sampleTx.copy(id = 10L, timestamp = now)),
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

        composeRule.onNodeWithTag("reports_print_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("reports_share_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("analytics_list").performScrollToNode(hasTestTag("analytics_six_month_cashflow_card"))
        composeRule.onNodeWithTag("analytics_six_month_cashflow_card").assertIsDisplayed()

        composeRule.onNodeWithTag("analytics_list").performScrollToNode(hasTestTag("analytics_calendar_button"))
        composeRule.onNodeWithTag("analytics_calendar_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reports_calendar_card").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_prev_month_button").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_next_month_button").assertIsDisplayed()
        composeRule.onNodeWithTag("calendar_prev_month_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_month_label").assertIsDisplayed()
    }

    @Test
    fun `transactions screen export menu and accounts statement buttons are accessible`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    com.example.ui.screens.TransactionsScreen(
                        state = FinanceUiState(
                            isReady = true,
                            prefs = UserPreferences(onboardingCompleted = true, currencyCode = "PKR"),
                            accounts = listOf(sampleAccount),
                            categories = DefaultSeedData.allDefaultCategories,
                            transactions = listOf(sampleTx)
                        ),
                        onEditTransaction = {},
                        onOpenReceipt = {},
                        onRestoreTransaction = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tx_export_menu_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tx_export_pdf_item").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_print_pdf_item").assertIsDisplayed()
        composeRule.onNodeWithTag("tx_export_csv_item").assertIsDisplayed()
    }
}
