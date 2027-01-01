package com.example.business.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.CustomerEntity
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.BusinessAnalytics
import com.example.business.repo.CustomerSummary
import com.example.business.ui.BusinessViewModel
import com.example.business.ui.components.FullScreenReceiptDialog
import com.example.i18n.LocalAppStrings
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.SmartAssistantScreen
import com.example.ui.theme.BatvioAppIcon
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ProfileAppearanceKeys

enum class BusinessTab {
    DASHBOARD, OPERATIONS, PARTIES, REPORTS
}

private data class BizNavDest(
    val tab: BusinessTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
fun BusinessShell(
    viewModel: BusinessViewModel,
    onBackToPersonal: () -> Unit = {},
    onSwitchBusinessProfile: (Long) -> Unit = viewModel::switchBusinessProfile,
    onCreateBusinessProfile: (String) -> Unit = { viewModel.createBusinessProfile(it) },
    onApplyAppIcon: (BatvioAppIcon) -> Unit = {},
    isNewEntryLocked: Boolean = false,
    paidPlansComingSoon: Boolean = true,
    onShowPlanLocked: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val isAssistantProcessing by viewModel.isAssistantProcessing.collectAsStateWithLifecycle()
    val useCloudAi by viewModel.useCloudAi.collectAsStateWithLifecycle()
    val assistantError by viewModel.assistantError.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val fin = LocalFinanceColors.current

    var currentTab by remember { mutableStateOf(BusinessTab.DASHBOARD) }
    var showAppearanceScreen by remember { mutableStateOf(false) }
    var showAssistantScreen by remember { mutableStateOf(false) }
    var opsInitialTab by remember { mutableStateOf(BusinessOperationsTab.SALES) }
    var partiesInitialTab by remember { mutableStateOf(BusinessPartiesTab.CUSTOMERS) }

    var showSaleSheet by remember { mutableStateOf(false) }
    var editingSale by remember { mutableStateOf<SaleEntity?>(null) }
    var deletingSale by remember { mutableStateOf<SaleEntity?>(null) }
    var saleForReturn by remember { mutableStateOf<SaleEntity?>(null) }
    var showCustomerPayment by remember { mutableStateOf<Pair<Long?, Long?>?>(null) }
    var showPurchaseSheet by remember { mutableStateOf(false) }
    var editingPurchase by remember { mutableStateOf<PurchaseEntity?>(null) }
    var deletingPurchase by remember { mutableStateOf<PurchaseEntity?>(null) }
    var showSupplierPayment by remember { mutableStateOf<Pair<Long?, Long?>?>(null) }
    var showExpenseSheet by remember { mutableStateOf<Boolean?>(null) } // true=expense, false=otherIncome
    var editingExpenseIncomeEntry by remember { mutableStateOf<BusinessLedgerEntryEntity?>(null) }
    var showTransferSheet by remember { mutableStateOf(false) }
    var adjustAccount by remember { mutableStateOf<Long?>(null) }
    var historyAccount by remember { mutableStateOf<BusinessAccountEntity?>(null) }

    var editingCustomer by remember { mutableStateOf<Pair<Boolean, CustomerEntity?>?>(null) }
    var editingSupplier by remember { mutableStateOf<Pair<Boolean, SupplierEntity?>?>(null) }
    var editingAccount by remember { mutableStateOf<Pair<Boolean, BusinessAccountEntity?>?>(null) }
    var editingLedgerEntry by remember { mutableStateOf<BusinessLedgerEntryEntity?>(null) }
    var voidingLedgerEntry by remember { mutableStateOf<BusinessLedgerEntryEntity?>(null) }
    var statementCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var statementSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
    var reminderCustomer by remember { mutableStateOf<CustomerSummary?>(null) }
    var fullScreenReceiptUri by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = viewModel.exportBusinessBackupJson()
                    withContext(Dispatchers.IO) {
                        val cr = context.contentResolver
                        val stream = runCatching { cr.openOutputStream(uri, "wt") }.getOrNull()
                            ?: cr.openOutputStream(uri)
                            ?: error("Could not open backup destination")
                        stream.buffered().use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                            out.flush()
                        }
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Business backup exported successfully.")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Backup export failed: ${err.localizedMessage ?: "error"}")
                }
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: error("Could not read selected file")
                        com.example.data.security.SecurityManager.stripBomAndInvisible(String(bytes, Charsets.UTF_8)).trim()
                    }
                }.onSuccess { json ->
                    viewModel.importBusinessBackupJson(json, replaceExisting = false)
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Restore failed: ${err.localizedMessage ?: "error"}")
                }
            }
        }
    }
    val guardNewEntry: (() -> Unit) -> Unit = { action ->
        if (isNewEntryLocked) onShowPlanLocked() else action()
    }
    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (!state.isReady) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (showAppearanceScreen) {
        BackHandler { showAppearanceScreen = false }
    } else if (showAssistantScreen) {
        BackHandler { showAssistantScreen = false }
    } else if (currentTab != BusinessTab.DASHBOARD) {
        BackHandler { currentTab = BusinessTab.DASHBOARD }
    } else {
        BackHandler { onBackToPersonal() }
    }

    val navItems = listOf(
        BizNavDest(BusinessTab.DASHBOARD, bStr.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
        BizNavDest(BusinessTab.OPERATIONS, bStr.navOperations, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong),
        BizNavDest(BusinessTab.PARTIES, bStr.navParties, Icons.Filled.Group, Icons.Outlined.Group),
        BizNavDest(BusinessTab.REPORTS, bStr.navReports, Icons.Filled.Assessment, Icons.Outlined.Assessment),
    )

    fun handleInspectOrEditLedgerEntry(entry: BusinessLedgerEntryEntity) {
        when (entry.type) {
            BusinessLedgerType.BUSINESS_EXPENSE,
            BusinessLedgerType.OTHER_INCOME -> editingExpenseIncomeEntry = entry
            BusinessLedgerType.PURCHASE_INVOICE -> {
                val pur = entry.linkedPurchaseId?.let { id -> state.purchases.firstOrNull { it.id == id } }
                if (pur != null && !pur.isVoided) {
                    editingPurchase = pur
                } else {
                    editingLedgerEntry = entry
                }
            }
            BusinessLedgerType.SALE_INVOICE -> {
                val sale = entry.linkedSaleId?.let { id -> state.sales.firstOrNull { it.id == id } }
                if (sale != null && !sale.isVoided) {
                    editingSale = sale
                } else {
                    editingLedgerEntry = entry
                }
            }
            else -> editingLedgerEntry = entry
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding().padding(bottom = 84.dp)
                )
            },
            floatingActionButton = {
                if (useRail && !showAppearanceScreen && !showAssistantScreen) {
                    FloatingActionButton(
                        onClick = { guardNewEntry { showSaleSheet = true } },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.testTag("fab_business_new_sale")
                    ) {
                        Icon(
                            imageVector = if (isNewEntryLocked) androidx.compose.material.icons.Icons.Filled.Lock else Icons.Filled.Add,
                            contentDescription = bStr.newSale
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && !showAppearanceScreen && !showAssistantScreen) {
                    BusinessBottomNavBar(
                        currentTab = currentTab,
                        items = navItems,
                        addDescription = bStr.newSale,
                        isAddLocked = isNewEntryLocked,
                        onSelectTab = { currentTab = it },
                        onAddClick = { guardNewEntry { showSaleSheet = true } }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                if (useRail) {
                    NavigationRail(containerColor = fin.glassSurface) {
                        navItems.forEach { dest ->
                            val selected = currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest.tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("business_rail_${dest.tab.name}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (isNewEntryLocked) {
                        com.example.membership.ui.ReadOnlyPlanExpiredBanner(
                            isUrdu = state.prefs.language.isUrdu,
                            paidPlansComingSoon = paidPlansComingSoon,
                            onViewPlan = onShowPlanLocked,
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (showAppearanceScreen) {
                        val bizKey = ProfileAppearanceKeys.business(state.activeBusinessId)
                        val bizAppearance = state.prefs.appearanceFor(bizKey)
                        AppearanceSettingsScreen(
                            prefs = state.prefs,
                            isUrdu = state.prefs.language.isUrdu,
                            onApplyThemeSelection = viewModel::setBusinessThemeSelection,
                            onSaveCustomTheme = viewModel::saveBusinessCustomTheme,
                            onDeleteCustomTheme = viewModel::deleteBusinessCustomTheme,
                            onSelectCustomTheme = viewModel::selectBusinessCustomTheme,
                            onApplyAppIcon = onApplyAppIcon,
                            onBack = { showAppearanceScreen = false },
                            currencyCode = state.prefs.currencyCode,
                            onApplyLedgerDesign = viewModel::setBusinessLedgerDesign,
                            onResetLedgerDesign = viewModel::resetBusinessLedgerDesign,
                            profileTitle = state.profile.businessName,
                            isBusinessProfile = true,
                            profileAppearance = bizAppearance,
                            onUpdateProfileAppearance = viewModel::updateBusinessAppearance,
                        )
                    } else if (showAssistantScreen) {
                        SmartAssistantScreen(
                            messages = assistantMessages,
                            isUrdu = state.prefs.language.isUrdu,
                            onAskQuestion = viewModel::askSmartAssistant,
                            onClearConversation = viewModel::clearAssistantConversation,
                            onViewAllTransactions = {
                                showAssistantScreen = false
                                opsInitialTab = BusinessOperationsTab.LEDGER
                                currentTab = BusinessTab.OPERATIONS
                            },
                            onBack = { showAssistantScreen = false },
                            isProcessing = isAssistantProcessing,
                            profileBadge = state.profile.businessName,
                            isBusinessMode = true,
                            useCloudAi = useCloudAi,
                            onToggleCloudAi = viewModel::toggleCloudAiMode,
                            onAskGemini = viewModel::askGeminiCloud,
                            onToggleBookmark = viewModel::toggleBookmark,
                            errorMessage = assistantError,
                            onRetryLastQuery = viewModel::retryLastAssistantQuery,
                            onDismissError = viewModel::dismissAssistantError,
                        )
                    } else when (currentTab) {
                        BusinessTab.DASHBOARD -> BusinessDashboardScreen(
                            state = state,
                            onSelectDateFilter = viewModel::setDateFilter,
                            onQuickAction = { action ->
                                guardNewEntry {
                                    when (action) {
                                        BusinessQuickAction.NEW_SALE -> showSaleSheet = true
                                        BusinessQuickAction.NEW_PURCHASE -> showPurchaseSheet = true
                                        BusinessQuickAction.EXPENSE -> showExpenseSheet = true
                                        BusinessQuickAction.OTHER_INCOME -> showExpenseSheet = false
                                        BusinessQuickAction.RECEIVE_PAYMENT -> showCustomerPayment = null to null
                                        BusinessQuickAction.PAY_SUPPLIER -> showSupplierPayment = null to null
                                        BusinessQuickAction.TRANSFER -> showTransferSheet = true
                                        BusinessQuickAction.ADJUSTMENT -> adjustAccount = state.accounts.firstOrNull { !it.isArchived }?.id
                                    }
                                }
                            },
                            onUpdateBusinessName = viewModel::updateBusinessName,
                            onOpenLedger = {
                                opsInitialTab = BusinessOperationsTab.LEDGER
                                currentTab = BusinessTab.OPERATIONS
                            },
                            onOpenCashInLedger = {
                                opsInitialTab = BusinessOperationsTab.CASH_IN
                                currentTab = BusinessTab.OPERATIONS
                            },
                            onOpenCashOutLedger = {
                                opsInitialTab = BusinessOperationsTab.CASH_OUT
                                currentTab = BusinessTab.OPERATIONS
                            },
                            onOpenParties = {
                                partiesInitialTab = BusinessPartiesTab.CUSTOMERS
                                currentTab = BusinessTab.PARTIES
                            },
                            onOpenAccounts = {
                                partiesInitialTab = BusinessPartiesTab.ACCOUNTS
                                currentTab = BusinessTab.PARTIES
                            },
                            onInspectEntry = ::handleInspectOrEditLedgerEntry,
                            onViewReceipt = { fullScreenReceiptUri = it },
                            onBackToPersonal = onBackToPersonal,
                            onSwitchBusinessProfile = onSwitchBusinessProfile,
                            onCreateBusinessProfile = onCreateBusinessProfile,
                            onOpenAppearance = { showAppearanceScreen = true },
                            onOpenAssistant = { showAssistantScreen = true },
                        )

                        BusinessTab.OPERATIONS -> BusinessOperationsScreen(
                            state = state,
                            initialTab = opsInitialTab,
                            onNewSale = { guardNewEntry { showSaleSheet = true } },
                            onNewPurchase = { guardNewEntry { showPurchaseSheet = true } },
                            onNewExpense = { guardNewEntry { showExpenseSheet = true } },
                            onNewOtherIncome = { guardNewEntry { showExpenseSheet = false } },
                            onReceiveSalePayment = { sale -> guardNewEntry { showCustomerPayment = sale.customerId to sale.id } },
                            onSaleReturn = { sale -> guardNewEntry { saleForReturn = sale } },
                            onExportSalePdf = viewModel::exportAndShareSaleInvoicePdf,
                            onPayPurchase = { pur -> guardNewEntry { showSupplierPayment = pur.supplierId to pur.id } },
                            onEditLedgerEntry = ::handleInspectOrEditLedgerEntry,
                            onVoidLedgerEntry = { entry -> voidingLedgerEntry = entry },
                            onEditPurchase = { pur -> editingPurchase = pur },
                            onDeletePurchase = { pur -> deletingPurchase = pur },
                            onRestorePurchase = viewModel::restoreDeletedPurchase,
                            onExportPurchasePdf = viewModel::exportAndSharePurchaseInvoicePdf,
                            onEditSale = { sale -> editingSale = sale },
                            onDeleteSale = { sale -> deletingSale = sale },
                            onRestoreSale = viewModel::restoreDeletedSale,
                            onRestoreLedgerEntry = viewModel::restoreVoidedLedgerEntry,
                            onViewReceipt = { fullScreenReceiptUri = it }
                        )

                        BusinessTab.PARTIES -> BusinessPartiesScreen(
                            state = state,
                            initialTab = partiesInitialTab,
                            onAddOrEditCustomer = { c ->
                                if (c == null) guardNewEntry { editingCustomer = true to null }
                                else editingCustomer = true to c
                            },
                            onCollectCustomerPayment = { c -> guardNewEntry { showCustomerPayment = c.id to null } },
                            onOpenCustomerStatement = { c -> statementCustomer = c },
                            onAddOrEditSupplier = { s ->
                                if (s == null) guardNewEntry { editingSupplier = true to null }
                                else editingSupplier = true to s
                            },
                            onPaySupplier = { s -> guardNewEntry { showSupplierPayment = s.id to null } },
                            onOpenSupplierStatement = { s -> statementSupplier = s },
                            onAddOrEditAccount = { a ->
                                if (a == null) guardNewEntry { editingAccount = true to null }
                                else editingAccount = true to a
                            },
                            onToggleArchiveAccount = viewModel::toggleArchiveAccount,
                            onTransferAccounts = { guardNewEntry { showTransferSheet = true } },
                            onAdjustAccountBalance = { a -> guardNewEntry { adjustAccount = a.id } },
                            onOpenAccountHistory = { acc -> historyAccount = acc },
                            onToggleArchiveCustomer = viewModel::toggleArchiveCustomer,
                            onToggleArchiveSupplier = viewModel::toggleArchiveSupplier,
                            onRemindCustomer = { summary -> reminderCustomer = summary },
                        )

                        BusinessTab.REPORTS -> BusinessReportsScreen(
                            state = state,
                            onSelectDateFilter = viewModel::setDateFilter,
                            onExportFinancialPdf = viewModel::exportAndShareFinancialReportPdf,
                            onOpenCustomerStatement = { c -> statementCustomer = c },
                            onOpenSupplierStatement = { s -> statementSupplier = s },
                            onExportBackup = {
                                exportBackupLauncher.launch("batvio_business_backup_${System.currentTimeMillis()}.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
                            },
                        )
                    }
                }
                }
            }
        }
    }

    // Entry Sheets & Dialogs
    if (showSaleSheet) {
        SaleEntrySheet(
            state = state,
            onViewReceipt = { fullScreenReceiptUri = it },
            onSave = { custId, walkIn, dt, inv, items, disc, paid, accId, method, receiptUri, desc, note, _ ->
                viewModel.recordSaleWithItems(
                    customerId = custId,
                    customerNameOverride = walkIn,
                    saleDateMillis = dt,
                    invoiceNumberInput = inv,
                    items = items,
                    discountMinor = disc,
                    paidMinor = paid,
                    accountId = accId,
                    paymentMethod = method,
                    receiptUri = receiptUri,
                    description = desc,
                    note = note,
                )
                showSaleSheet = false
            },
            onDismiss = { showSaleSheet = false }
        )
    }

    editingSale?.let { sale ->
        val existingSaleItems = state.saleItemsBySaleId[sale.id].orEmpty()
        SaleEntrySheet(
            state = state,
            editingSale = sale,
            editingItems = existingSaleItems,
            onViewReceipt = { fullScreenReceiptUri = it },
            onSave = { custId, walkIn, dt, _, items, disc, paid, accId, method, receiptUri, desc, note, editReason ->
                viewModel.editSaleWithItems(
                    saleId = sale.id,
                    customerId = custId,
                    customerNameOverride = walkIn,
                    saleDateMillis = dt,
                    items = items,
                    discountMinor = disc,
                    paidMinor = paid,
                    accountId = accId,
                    paymentMethod = method,
                    receiptUri = receiptUri,
                    description = desc,
                    note = note,
                    editReason = editReason,
                )
                editingSale = null
            },
            onDismiss = { editingSale = null }
        )
    }

    deletingSale?.let { sale ->
        DeleteWithReasonDialog(
            title = if (state.prefs.language.isUrdu) "فروخت حذف کریں" else "Delete Sale",
            itemSummary = "${sale.invoiceNumber} • ${sale.customerNameSnapshot}",
            quickReasons = if (state.prefs.language.isUrdu) {
                listOf("فروخت کی غلط مقدار", "فروخت کی غلط قیمت", "ڈپلیکیٹ انوائس", "فروخت منسوخ")
            } else {
                listOf("Incorrect sale quantity", "Wrong sale price entered", "Duplicate invoice", "Sale cancelled")
            },
            onConfirmDelete = { reason ->
                viewModel.deleteSale(sale.id, reason)
                deletingSale = null
            },
            onDismiss = { deletingSale = null }
        )
    }

    saleForReturn?.let { s ->
        SaleReturnSheet(
            sale = s,
            state = state,
            onSave = { dt, retAmt, refAmt, accId, reason ->
                viewModel.recordSaleReturn(s.id, dt, retAmt, refAmt, accId, reason)
                saleForReturn = null
            },
            onDismiss = { saleForReturn = null }
        )
    }

    showCustomerPayment?.let { (custId, saleId) ->
        CustomerPaymentSheet(
            state = state,
            initialCustomerId = custId,
            initialSaleId = saleId,
            onSave = { cId, sId, accId, amt, dt, method, note ->
                viewModel.recordCustomerPayment(cId, sId, accId, amt, dt, method, note = note)
                showCustomerPayment = null
            },
            onDismiss = { showCustomerPayment = null }
        )
    }

    if (showPurchaseSheet) {
        PurchaseEntrySheet(
            state = state,
            onViewReceipt = { fullScreenReceiptUri = it },
            onSave = { supId, dt, inv, items, extra, paid, accId, method, receiptUri, desc, note, _ ->
                viewModel.recordPurchaseWithItems(
                    supplierId = supId,
                    purchaseDateMillis = dt,
                    invoiceNumberInput = inv,
                    items = items,
                    additionalExpenseMinor = extra,
                    paidMinor = paid,
                    accountId = accId,
                    paymentMethod = method,
                    receiptUri = receiptUri,
                    description = desc,
                    note = note
                )
                showPurchaseSheet = false
            },
            onDismiss = { showPurchaseSheet = false }
        )
    }

    editingPurchase?.let { pur ->
        val existingItems = state.purchaseItemsByPurchaseId[pur.id].orEmpty()
        PurchaseEntrySheet(
            state = state,
            editingPurchase = pur,
            editingItems = existingItems,
            onViewReceipt = { fullScreenReceiptUri = it },
            onSave = { supId, dt, _, items, extra, paid, accId, method, receiptUri, desc, note, editReason ->
                viewModel.editPurchaseWithItems(
                    purchaseId = pur.id,
                    supplierId = supId,
                    purchaseDateMillis = dt,
                    items = items,
                    additionalExpenseMinor = extra,
                    paidMinor = paid,
                    accountId = accId,
                    paymentMethod = method,
                    receiptUri = receiptUri,
                    description = desc,
                    note = note,
                    editReason = editReason
                )
                editingPurchase = null
            },
            onDismiss = { editingPurchase = null }
        )
    }

    deletingPurchase?.let { pur ->
        DeleteWithReasonDialog(
            title = if (state.prefs.language.isUrdu) "خریداری حذف کریں" else "Delete Purchase",
            itemSummary = "${pur.invoiceNumber} • ${pur.supplierNameSnapshot}",
            quickReasons = if (state.prefs.language.isUrdu) {
                listOf("خریداری کی غلط مقدار", "خریداری کی غلط قیمت", "ڈپلیکیٹ اندراج", "خریداری منسوخ")
            } else {
                listOf("Incorrect purchase quantity", "Wrong purchase price entered", "Duplicate purchase entry", "Purchase cancelled")
            },
            onConfirmDelete = { reason ->
                viewModel.deletePurchase(pur.id, reason)
                deletingPurchase = null
            },
            onDismiss = { deletingPurchase = null }
        )
    }

    showSupplierPayment?.let { (supId, purId) ->
        SupplierPaymentSheet(
            state = state,
            initialSupplierId = supId,
            initialPurchaseId = purId,
            onSave = { sId, pId, accId, amt, dt, method, note ->
                viewModel.recordSupplierPayment(sId, pId, accId, amt, dt, method, note = note)
                showSupplierPayment = null
            },
            onDismiss = { showSupplierPayment = null }
        )
    }

    showExpenseSheet?.let { isExpense ->
        BusinessExpenseIncomeSheet(
            isExpense = isExpense,
            state = state,
            onViewReceipt = { fullScreenReceiptUri = it },
            onAddCustomCategory = viewModel::addCustomCategory,
            onSave = { catId, accId, amt, ts, desc, uri, _ ->
                if (isExpense) viewModel.recordExpense(catId, accId, amt, ts, desc, uri)
                else viewModel.recordOtherIncome(catId, accId, amt, ts, desc, uri)
                showExpenseSheet = null
            },
            onDismiss = { showExpenseSheet = null }
        )
    }

    editingExpenseIncomeEntry?.let { entry ->
        val isExpense = entry.type == BusinessLedgerType.BUSINESS_EXPENSE
        BusinessExpenseIncomeSheet(
            isExpense = isExpense,
            state = state,
            editingEntry = entry,
            onViewReceipt = { fullScreenReceiptUri = it },
            onAddCustomCategory = viewModel::addCustomCategory,
            onSave = { catId, accId, amt, ts, desc, uri, editReason ->
                viewModel.editExpenseOrIncome(
                    entryId = entry.id,
                    categoryId = catId,
                    accountId = accId,
                    amountMinor = amt,
                    timestamp = ts,
                    description = desc,
                    receiptUri = uri,
                    editReason = editReason
                )
                editingExpenseIncomeEntry = null
            },
            onDismiss = { editingExpenseIncomeEntry = null }
        )
    }

    if (showTransferSheet) {
        BusinessTransferSheet(
            state = state,
            onSave = { fromId, toId, amt, ts, reason ->
                viewModel.transferAccounts(fromId, toId, amt, ts, reason)
                showTransferSheet = false
            },
            onDismiss = { showTransferSheet = false }
        )
    }

    adjustAccount?.let { accId ->
        BusinessAdjustmentSheet(
            state = state,
            initialAccountId = accId,
            onSave = { targetId, delta, ts, reason ->
                viewModel.adjustAccountBalance(targetId, delta, ts, reason)
                adjustAccount = null
            },
            onDismiss = { adjustAccount = null }
        )
    }

    historyAccount?.let { acc ->
        val allocation = state.reports?.accountAllocations?.firstOrNull { it.account.id == acc.id }
        val items = BusinessAnalytics.computeAccountHistory(
            accountId = acc.id,
            accounts = state.accounts,
            categories = state.categories,
            ledgerEntries = state.unifiedLedger.map { it.entry }
        )
        AccountHistoryDialog(
            account = acc,
            allocation = allocation,
            items = items,
            currencyCode = state.prefs.currencyCode,
            isUrdu = state.prefs.language.isUrdu,
            onViewReceipt = { fullScreenReceiptUri = it },
            onDismiss = { historyAccount = null }
        )
    }

    editingCustomer?.let { (_, existing) ->
        CustomerFormDialog(
            existing = existing,
            onSave = { id, name, phone, addr, opening, note ->
                viewModel.saveCustomer(id, name, phone, addr, opening, note)
                editingCustomer = null
            },
            onDismiss = { editingCustomer = null }
        )
    }

    editingSupplier?.let { (_, existing) ->
        SupplierFormDialog(
            existing = existing,
            onSave = { id, name, phone, addr, opening, note ->
                viewModel.saveSupplier(id, name, phone, addr, opening, note)
                editingSupplier = null
            },
            onDismiss = { editingSupplier = null }
        )
    }

    editingAccount?.let { (_, existing) ->
        BusinessAccountFormDialog(
            existing = existing,
            onSave = { id, name, type, bank, opening ->
                viewModel.saveAccount(id, name, type, bank, opening)
                editingAccount = null
            },
            onDismiss = { editingAccount = null }
        )
    }

    editingLedgerEntry?.let { entry ->
        AuditedLedgerEditDialog(
            entry = entry,
            onSave = { id, desc, amt, ts, reason ->
                viewModel.editLedgerEntry(id, desc, amt, ts, reason)
                editingLedgerEntry = null
            },
            onDismiss = { editingLedgerEntry = null }
        )
    }

    voidingLedgerEntry?.let { entry ->
        VoidLedgerEntryDialog(
            entry = entry,
            onConfirmVoid = { id, reason ->
                viewModel.voidLedgerEntry(id, reason)
                voidingLedgerEntry = null
            },
            onDismiss = { voidingLedgerEntry = null }
        )
    }

    statementCustomer?.let { cust ->
        val report = viewModel.buildCustomerStatement(cust)
        if (report != null) {
            CustomerStatementDialog(
                report = report,
                currencyCode = state.prefs.currencyCode,
                isUrdu = state.prefs.language.isUrdu,
                onSharePdf = { viewModel.exportAndShareCustomerStatementPdf(cust, print = false) },
                onPrintPdf = { viewModel.exportAndShareCustomerStatementPdf(cust, print = true) },
                onDismiss = { statementCustomer = null }
            )
        }
    }

    statementSupplier?.let { sup ->
        val report = viewModel.buildSupplierStatement(sup)
        if (report != null) {
            SupplierStatementDialog(
                report = report,
                currencyCode = state.prefs.currencyCode,
                isUrdu = state.prefs.language.isUrdu,
                onSharePdf = { viewModel.exportAndShareSupplierStatementPdf(sup, print = false) },
                onPrintPdf = { viewModel.exportAndShareSupplierStatementPdf(sup, print = true) },
                onDismiss = { statementSupplier = null }
            )
        }
    }

    reminderCustomer?.let { summary ->
        CustomerPaymentReminderDialog(
            summary = summary,
            businessName = state.profile.businessName,
            currencyCode = state.prefs.currencyCode,
            isUrdu = state.prefs.language.isUrdu,
            onDismiss = { reminderCustomer = null }
        )
    }

    fullScreenReceiptUri?.let { uri ->
        FullScreenReceiptDialog(
            receiptUri = uri,
            isUrdu = state.prefs.language.isUrdu,
            onDismiss = { fullScreenReceiptUri = null }
        )
    }
}

@Composable
private fun BusinessBottomNavBar(
    currentTab: BusinessTab,
    items: List<BizNavDest>,
    addDescription: String,
    isAddLocked: Boolean = false,
    onSelectTab: (BusinessTab) -> Unit,
    onAddClick: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    val navShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(18.dp, navShape, ambientColor = fin.softShadow, spotColor = fin.softShadow, clip = false),
            shape = navShape,
            color = if (fin.isDark) Color(0xE6141F3D) else Color(0xEBFFFFFF),
            border = BorderStroke(1.dp, fin.glassHighlight)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                items.take(2).forEach { dest ->
                    BizNavItem(
                        dest = dest,
                        selected = currentTab == dest.tab,
                        onClick = { onSelectTab(dest.tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.width(68.dp))
                items.drop(2).forEach { dest ->
                    BizNavItem(
                        dest = dest,
                        selected = currentTab == dest.tab,
                        onClick = { onSelectTab(dest.tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(58.dp)
                .shadow(14.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (isAddLocked) listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
                        else listOf(MaterialTheme.colorScheme.primary, fin.deepBlue)
                    )
                )
                .clickable(onClick = onAddClick)
                .testTag("fab_business_new_sale"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isAddLocked) Icons.Filled.Lock else Icons.Filled.Add,
                contentDescription = addDescription,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun BizNavItem(
    dest: BizNavDest,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("business_nav_${dest.tab.name}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
            contentDescription = dest.label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = dest.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
