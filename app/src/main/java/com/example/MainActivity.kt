package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.i18n.UrduStrings
import com.example.ui.FinanceViewModel
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.ModuleHostSheet
import com.example.ui.screens.ModuleSheetType
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionEntrySheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.FamilyFinanceTheme

enum class AppTab {
    HOME, ACCOUNTS, TRANSACTIONS, REPORTS, SETTINGS
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FamilyFinanceApp()
        }
    }
}

@Composable
fun FamilyFinanceApp(
    viewModel: FinanceViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isUrdu = state.prefs.language.isUrdu
    val strings = if (isUrdu) UrduStrings else EnglishStrings
    val layoutDir = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDir
    ) {
        FamilyFinanceTheme(
            themeMode = state.prefs.themeMode,
            isUrdu = isUrdu
        ) {
            if (!state.isReady) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                return@FamilyFinanceTheme
            }

            if (!state.prefs.onboardingCompleted) {
                OnboardingScreen(
                    currentLanguage = state.prefs.language,
                    onLanguageChange = viewModel::setLanguage,
                    onComplete = viewModel::completeOnboarding
                )
                return@FamilyFinanceTheme
            }

            if (!state.isUnlocked && state.prefs.isPinEnabled) {
                LockScreen(
                    biometricEnabled = state.prefs.biometricEnabled,
                    onVerifyPin = viewModel::verifyAndUnlockPin,
                    onBiometricSuccess = viewModel::unlockWithBiometricSuccess
                )
                return@FamilyFinanceTheme
            }

            MainShell(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun MainShell(
    state: com.example.ui.FinanceUiState,
    viewModel: FinanceViewModel,
) {
    val strings = LocalAppStrings.current
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showEntrySheet by remember { mutableStateOf(false) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var activeModuleSheet by remember { mutableStateOf<ModuleSheetType?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val navItems: List<Triple<AppTab, String, ImageVector>> = listOf(
        Triple(AppTab.HOME, strings.navHome, Icons.Filled.Home),
        Triple(AppTab.ACCOUNTS, strings.navAccounts, Icons.Filled.AccountBalanceWallet),
        Triple(AppTab.TRANSACTIONS, strings.navTransactions, Icons.AutoMirrored.Filled.ReceiptLong),
        Triple(AppTab.REPORTS, strings.navReports, Icons.Filled.BarChart),
        Triple(AppTab.SETTINGS, strings.navSettings, Icons.Filled.Settings),
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab != AppTab.SETTINGS && state.accounts.any { !it.isArchived }) {
                    FloatingActionButton(
                        onClick = {
                            editingTx = null
                            initialTxType = TransactionType.EXPENSE
                            showEntrySheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_transaction")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = strings.addTransaction)
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { (tab, label, icon) ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTab = tab },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.name}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppTab.HOME -> HomeDashboardScreen(
                            state = state,
                            onQuickAction = { type ->
                                editingTx = null
                                initialTxType = type
                                showEntrySheet = true
                            },
                            onOpenAllTransactions = { currentTab = AppTab.TRANSACTIONS },
                            onOpenAccounts = { currentTab = AppTab.ACCOUNTS },
                            onEditTransaction = { tx ->
                                editingTx = tx
                                showEntrySheet = true
                            },
                            onOpenModule = { mod -> activeModuleSheet = mod }
                        )

                        AppTab.ACCOUNTS -> AccountsScreen(
                            state = state,
                            onSaveAccount = viewModel::saveAccount,
                            onToggleArchive = viewModel::toggleArchiveAccount,
                            onEditTransaction = { tx ->
                                editingTx = tx
                                showEntrySheet = true
                            }
                        )

                        AppTab.TRANSACTIONS -> TransactionsScreen(
                            state = state,
                            onEditTransaction = { tx ->
                                editingTx = tx
                                showEntrySheet = true
                            },
                            onDeleteTransaction = viewModel::deleteTransaction,
                            onRestoreTransaction = viewModel::restoreTransaction,
                            onPurgeTransaction = viewModel::purgeTransaction
                        )

                        AppTab.REPORTS -> ReportsScreen(
                            state = state,
                            onSaveBudget = viewModel::saveBudget,
                            onDeleteBudget = viewModel::deleteBudget,
                            onAddGoal = viewModel::addSavingsGoal,
                            onContributeGoal = viewModel::contributeGoal,
                            onDeleteGoal = viewModel::deleteGoal,
                            onAddAssetLiability = viewModel::addAssetLiability,
                            onDeleteAssetLiability = viewModel::deleteAssetLiability
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            state = state,
                            onLanguageChange = viewModel::setLanguage,
                            onThemeChange = viewModel::setThemeMode,
                            onCurrencyChange = viewModel::setCurrency,
                            onBusinessModeChange = viewModel::setShowBusinessAccounts,
                            onSetupPin = viewModel::setupPin,
                            onDisablePin = viewModel::disablePin,
                            onBiometricChange = viewModel::setBiometricEnabled,
                            onAutoLockChange = viewModel::setAutoLockImmediate,
                            onExportUri = viewModel::exportToUri,
                            onPrepareImportUri = viewModel::prepareImportFromUri,
                            onConfirmImport = viewModel::executePendingImport,
                            onDismissImport = viewModel::dismissPendingImport
                        )
                    }
                }
            }
        }
    }

    if (showEntrySheet) {
        val tx = editingTx
        TransactionEntrySheet(
            initialType = initialTxType,
            editingTransaction = tx,
            existingSplits = tx?.let { state.splitsByTxId[it.id] }.orEmpty(),
            existingReceiptUri = tx?.let { state.attachmentsByTxId[it.id]?.firstOrNull()?.uri },
            accounts = state.accounts,
            categories = state.categories,
            members = state.members,
            currencyCode = state.prefs.currencyCode,
            isUrdu = state.prefs.language.isUrdu,
            onAddCustomCategory = viewModel::addCustomCategory,
            onSave = { type, amt, accId, toAccId, catId, memId, note, ts, fee, splits, receipt ->
                viewModel.saveTransaction(tx, type, amt, accId, toAccId, catId, memId, note, ts, fee, splits, receipt)
            },
            onDismiss = { showEntrySheet = false; editingTx = null }
        )
    }

    activeModuleSheet?.let { modType ->
        ModuleHostSheet(
            moduleType = modType,
            state = state,
            onDismiss = { activeModuleSheet = null },
            onSaveMember = viewModel::saveFamilyMember,
            onDeleteMember = viewModel::deleteFamilyMember,
            onAddLoan = viewModel::addLoan,
            onRepayLoan = viewModel::recordLoanRepayment,
            onAddBill = viewModel::addBill,
            onPayBill = viewModel::payBill,
            onDeleteBill = viewModel::deleteBill,
            onAddInstallment = viewModel::addInstallment,
            onPayInstallment = viewModel::payNextInstallment,
            onAddCommittee = viewModel::addCommittee,
            onPayCommitteeMonth = viewModel::payCommitteeMonth,
            onReceiveCommitteePayout = viewModel::receiveCommitteePayout,
            onAddRecurring = viewModel::addRecurringRule,
            onDeleteRecurring = viewModel::deleteRecurringRule,
            onRunDueRecurring = viewModel::runDueRecurringNow
        )
    }
}
