package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.TransactionEntity
import com.example.data.repo.FinanceAnalytics
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfReportGenerator
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    state: FinanceUiState,
    onSaveAccount: (AccountEntity?, String, AccountType, AccountScope, Long, String) -> Unit,
    onAddBalanceAdjustment: (Long, Long, Long, String, String, (TransactionEntity?) -> Unit) -> Unit,
    onToggleArchive: (AccountEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onOpenMoveMoney: () -> Unit,
    onSetLowBalanceLimit: (Long, Long, Boolean) -> Unit = { _, _, _ -> },
    onBack: (() -> Unit)? = null,
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val glassStr = strings.redesign.glass
    val finColors = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    var alertEditingAccount by remember { mutableStateOf<AccountEntity?>(null) }

    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var balanceAdjustAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val ledgerByAccountId = remember(state.accounts, state.transactions, state.loans) {
        state.accounts.associate { acc ->
            acc.id to FinanceAnalytics.computeAccountLedger(acc, state.transactions, state.loans)
        }
    }

    val allActiveAccounts = state.accounts.filter { !it.isArchived }
    val q = searchQuery.trim().lowercase()
    val activeAccounts = remember(allActiveAccounts, q) {
        if (q.isEmpty()) allActiveAccounts
        else allActiveAccounts.filter {
            it.name.lowercase().contains(q) ||
                it.bankName.lowercase().contains(q) ||
                it.type.labelEn.lowercase().contains(q)
        }
    }
    val archivedAccounts = remember(state.accounts, q) {
        state.accounts.filter { acc ->
            acc.isArchived && (q.isEmpty() || acc.name.lowercase().contains(q) || acc.bankName.lowercase().contains(q))
        }
    }
    val totalWalletBalance = remember(allActiveAccounts, state.accountBalances) {
        allActiveAccounts.sumOf { state.accountBalances[it.id] ?: it.openingBalanceMinor }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onBack != null) {
                            Surface(
                                shape = CircleShape,
                                color = finColors.glassSurface,
                                border = BorderStroke(1.dp, finColors.glassBorder),
                                modifier = Modifier.size(44.dp)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("accounts_back_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                                }
                            }
                        }
                        Text(
                            text = glassStr.walletTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (activeAccounts.size >= 2) {
                            OutlinedButton(
                                onClick = onOpenMoveMoney,
                                modifier = Modifier.heightIn(min = 44.dp).testTag("accounts_move_money_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.transfer, maxLines = 1)
                            }
                        }
                        Button(
                            onClick = { editingAccount = null; showAccountDialog = true },
                            modifier = Modifier.heightIn(min = 44.dp).testTag("add_account_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.addAccount, maxLines = 1)
                        }
                    }
                }
            }

            // Total Wallet Balance Glass Card
            item {
                GlassCard(
                    cornerRadius = 24.dp,
                    contentPadding = 18.dp,
                    modifier = Modifier.testTag("wallet_total_balance_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = glassStr.totalWalletBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            AmountText(
                                amountMinor = totalWalletBalance,
                                currencyCode = currency,
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${activeAccounts.size} ${strings.accountsTitle}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, finColors.deepBlue))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountBalanceWallet,
                                contentDescription = glassStr.walletTitle,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }

            if (allActiveAccounts.size >= 2) {
                item {
                    GlassCard(cornerRadius = 18.dp, contentPadding = 4.dp) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            },
                            placeholder = { Text(strings.personalUpgrade.searchAccountsHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("accounts_search_input")
                        )
                    }
                }
            }

            if (activeAccounts.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = strings.accountsTitle,
                        subtitle = strings.firstAccountTitle,
                        icon = Icons.Filled.AccountBalanceWallet
                    )
                }
            } else {
                items(activeAccounts.distinctBy { it.id }, key = { "active_acc_${it.id}" }) { acc ->
                    val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                    val summary = ledgerByAccountId[acc.id]
                    AccountCard(
                        account = acc,
                        balanceMinor = bal,
                        inflowMinor = summary?.totalInflowMinor ?: 0L,
                        outflowMinor = summary?.totalOutflowMinor ?: 0L,
                        lowBalanceLimit = state.prefs.accountLowBalanceLimits[acc.id],
                        currency = currency,
                        isUrdu = isUrdu,
                        onOpenHistory = { selectedAccountId = acc.id },
                        onEdit = { editingAccount = acc; showAccountDialog = true },
                        onEditAlert = { alertEditingAccount = acc },
                        onToggleArchive = { onToggleArchive(acc) },
                        expenseColor = finColors.expense
                    )
                }
            }

            if (archivedAccounts.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        strings.archivedAccounts,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(archivedAccounts.distinctBy { it.id }, key = { "arch_acc_${it.id}" }) { acc ->
                    val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                    val summary = ledgerByAccountId[acc.id]
                    AccountCard(
                        account = acc,
                        balanceMinor = bal,
                        inflowMinor = summary?.totalInflowMinor ?: 0L,
                        outflowMinor = summary?.totalOutflowMinor ?: 0L,
                        lowBalanceLimit = state.prefs.accountLowBalanceLimits[acc.id],
                        currency = currency,
                        isUrdu = isUrdu,
                        onOpenHistory = { selectedAccountId = acc.id },
                        onEdit = { editingAccount = acc; showAccountDialog = true },
                        onEditAlert = { alertEditingAccount = acc },
                        onToggleArchive = { onToggleArchive(acc) },
                        expenseColor = finColors.expense
                    )
                }
            }
        }
    }

    if (showAccountDialog) {
        val isEditing = editingAccount != null
        var name by remember { mutableStateOf(editingAccount?.name ?: "") }
        var bankName by remember { mutableStateOf(editingAccount?.bankName ?: "") }
        var type by remember { mutableStateOf(editingAccount?.type ?: AccountType.CASH) }
        var scope by remember { mutableStateOf(editingAccount?.scope ?: AccountScope.PERSONAL) }
        var openingText by remember {
            mutableStateOf(editingAccount?.let { MoneyFormat.minorToEditString(it.openingBalanceMinor) } ?: "0")
        }

        Dialog(
            onDismissRequest = { showAccountDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, finColors.glassBorder),
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .widthIn(max = 480.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (!isEditing) strings.addAccount else strings.editAccount,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    editingAccount?.let { existing ->
                        Text(
                            "${strings.accountIdLabel}: #${existing.id}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.accountNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                    )
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text(strings.bankNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_bank_name_input")
                    )
                    Text(strings.accountTypeLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AccountType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(if (isUrdu) t.labelUr else t.labelEn) }
                            )
                        }
                    }
                    if (state.prefs.showBusinessAccounts) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AccountScope.entries.forEach { s ->
                                FilterChip(
                                    selected = scope == s,
                                    onClick = { scope = s },
                                    label = { Text(if (s == AccountScope.PERSONAL) strings.personalScope else strings.businessScope) }
                                )
                            }
                        }
                    }
                    if (!isEditing) {
                        OutlinedTextField(
                            value = openingText,
                            onValueChange = { openingText = it },
                            label = { Text(strings.openingBalance) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("account_opening_input")
                        )
                    } else {
                        val existing = editingAccount!!
                        GlassCard(
                            cornerRadius = 18.dp,
                            backgroundColor = finColors.softBlue.copy(alpha = 0.72f),
                            contentPadding = 14.dp,
                            modifier = Modifier.testTag("account_opening_locked_card")
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(MaterialTheme.colorScheme.primary, finColors.deepBlue)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Filled.Lock,
                                                contentDescription = strings.redesign.openingBalanceLockedBadge,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = strings.openingBalance,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = MoneyFormat.format(existing.openingBalanceMinor, currency),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = strings.redesign.openingBalanceLockedBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = strings.redesign.openingBalanceLockedSub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showAccountDialog = false }) { Text(strings.cancel) }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (name.isNotBlank()) {
                                    val opening = editingAccount?.openingBalanceMinor
                                        ?: (MoneyFormat.parseToMinor(openingText) ?: 0L)
                                    onSaveAccount(editingAccount, name.trim(), type, scope, opening, bankName.trim())
                                    showAccountDialog = false
                                }
                            },
                            modifier = Modifier.testTag("account_save_button")
                        ) { Text(strings.save) }
                    }
                }
            }
        }
    }

    selectedAccountId?.let { accId ->
        val acc = state.accounts.firstOrNull { it.id == accId }
        if (acc != null) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            val accTxs = state.transactions.filter { it.accountId == acc.id || it.toAccountId == acc.id }
            val accountMap = state.accounts.associateBy { it.id }
            val catMap = state.categories.associateBy { it.id }
            val memberMap = state.allMembersById
            val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor

            ModalBottomSheet(
                onDismissRequest = { selectedAccountId = null },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                buildString {
                                    append("${strings.accountIdLabel}: #${acc.id} • ")
                                    append(if (isUrdu) acc.type.labelUr else acc.type.labelEn)
                                    if (acc.bankName.isNotBlank()) append(" • ${acc.bankName}")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = { balanceAdjustAccount = acc },
                            modifier = Modifier.testTag("account_add_balance_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addBalance, maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    GlassCard(cornerRadius = 16.dp, secondary = true, contentPadding = 14.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(finColors.softBlue),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Lock,
                                        contentDescription = strings.redesign.openingBalanceLockedBadge,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        strings.openingBalance,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        MoneyFormat.format(acc.openingBalanceMinor, currency),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(strings.currentBalance, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                AmountText(
                                    amountMinor = bal,
                                    currencyCode = currency,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (bal < 0) finColors.expense else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    val accountSummary = ledgerByAccountId[acc.id]
                        ?: FinanceAnalytics.computeAccountLedger(acc, state.transactions, state.loans)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val file = PdfReportGenerator.generateAccountStatementPdf(
                                        context, acc, accountSummary, currency, isUrdu
                                    )
                                    PdfReportGenerator.printPdfFile(context, file, "${acc.name} Statement")
                                }.onFailure { onMessage(it.message ?: "PDF failed") }
                            },
                            modifier = Modifier.weight(1f).testTag("account_print_statement_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.personalUpgrade.printStatementPdf, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    val file = PdfReportGenerator.generateAccountStatementPdf(
                                        context, acc, accountSummary, currency, isUrdu
                                    )
                                    PdfReportGenerator.sharePdfFile(context, file, strings.personalUpgrade.accountStatementPdf)
                                }.onFailure { onMessage(it.message ?: "PDF failed") }
                            },
                            modifier = Modifier.weight(1f).testTag("account_share_statement_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.personalUpgrade.accountStatementPdf, maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (accTxs.isEmpty()) {
                            item {
                                Text(
                                    strings.noTransactionsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        } else {
                            items(accTxs.distinctBy { it.id }, key = { "acc_tx_${it.id}" }) { tx ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TransactionRowItem(
                                        tx = tx,
                                        currencyCode = currency,
                                        isUrdu = isUrdu,
                                        account = accountMap[tx.accountId],
                                        toAccount = tx.toAccountId?.let { accountMap[it] },
                                        category = tx.categoryId?.let { catMap[it] },
                                        member = tx.memberId?.let { memberMap[it] },
                                        hasAttachment = state.attachmentsByTxId[tx.id]?.isNotEmpty() == true,
                                        hasSplits = state.splitsByTxId[tx.id]?.isNotEmpty() == true,
                                        onClick = { onEditTransaction(tx) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { onOpenReceipt(tx) }) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = strings.pdfReceipt,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    balanceAdjustAccount?.let { acc ->
        var amountText by remember { mutableStateOf("") }
        var reasonText by remember { mutableStateOf("") }
        var referenceText by remember { mutableStateOf("") }
        var timestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
        var showDatePicker by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        val presets = listOf(
            strings.personalUpgrade.adjPresetSalary,
            strings.personalUpgrade.adjPresetCashCount,
            strings.personalUpgrade.adjPresetRefund,
            strings.personalUpgrade.adjPresetOpeningFix
        )

        AlertDialog(
            onDismissRequest = { balanceAdjustAccount = null },
            title = { Text("${strings.balanceAdjustmentTitle} • ${acc.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorMsg = null },
                        label = { Text("${strings.amountLabel} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("balance_adjust_amount_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        presets.forEach { preset ->
                            FilterChip(
                                selected = reasonText == preset,
                                onClick = { reasonText = preset; errorMsg = null },
                                label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it; errorMsg = null },
                        label = { Text(strings.adjustmentReasonLabel) },
                        modifier = Modifier.fillMaxWidth().testTag("balance_adjust_reason_input")
                    )
                    OutlinedTextField(
                        value = referenceText,
                        onValueChange = { referenceText = it },
                        label = { Text(strings.adjustmentRefOptional) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("balance_adjust_ref_input")
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("${strings.dateLabel}: ${DateFormatUtil.formatDate(timestamp, isUrdu)}")
                    }
                    errorMsg?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = MoneyFormat.parseToMinor(amountText)
                        when {
                            amt == null || amt <= 0L -> errorMsg = strings.invalidAmountError
                            reasonText.isBlank() -> errorMsg = strings.noteRequiredError
                            else -> {
                                onAddBalanceAdjustment(acc.id, amt, timestamp, reasonText.trim(), referenceText.trim()) { createdTx ->
                                    if (createdTx != null) onOpenReceipt(createdTx)
                                }
                                balanceAdjustAccount = null
                            }
                        }
                    },
                    modifier = Modifier.testTag("balance_adjust_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { balanceAdjustAccount = null }) { Text(strings.cancel) }
            }
        )

        if (showDatePicker) {
            val dpState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        dpState.selectedDateMillis?.let { timestamp = it }
                        showDatePicker = false
                    }) { Text(strings.save) }
                },
                dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) } }
            ) { DatePicker(state = dpState) }
        }
    }
    alertEditingAccount?.let { targetAcc ->
        val existingLimit = state.prefs.accountLowBalanceLimits[targetAcc.id]
        AccountLowBalanceAlertDialog(
            account = targetAcc,
            currentBalanceMinor = state.accountBalances[targetAcc.id] ?: targetAcc.openingBalanceMinor,
            existingLimit = existingLimit,
            currency = currency,
            isUrdu = isUrdu,
            onSave = { thresholdMinor, enabled ->
                onSetLowBalanceLimit(targetAcc.id, thresholdMinor, enabled)
                alertEditingAccount = null
            },
            onDismiss = { alertEditingAccount = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountLowBalanceAlertDialog(
    account: AccountEntity,
    currentBalanceMinor: Long,
    existingLimit: com.example.data.prefs.AccountLowBalanceLimit?,
    currency: String,
    isUrdu: Boolean,
    onSave: (Long, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var hasNotifPermission by remember(account.id) {
        mutableStateOf(com.example.notifications.LocalNotificationHelper.hasPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPermission = granted || com.example.notifications.LocalNotificationHelper.hasPermission(context)
    }
    val needsRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission

    var enabled by remember(account.id) { mutableStateOf(existingLimit?.enabled ?: true) }
    var thresholdText by remember(account.id) {
        mutableStateOf(
            if (existingLimit != null && existingLimit.thresholdMinor > 0L) {
                MoneyFormat.minorToEditString(existingLimit.thresholdMinor)
            } else {
                "5000"
            },
        )
    }
    val amber = Color(0xFFD97706)
    val emerald = Color(0xFF059669)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isUrdu) "کم بیلنس الرٹ: ${account.name}" else "Low Balance Alert: ${account.name}",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) {
                        "موجودہ بیلنس: ${MoneyFormat.format(currentBalanceMinor, currency)}\nجب بیلنس صفر ہو یا آپ کی منتخب کردہ حد تک پہنچے تو آپ کے موبائل پر نوٹیفکیشن آئے گا۔"
                    } else {
                        "Current balance: ${MoneyFormat.format(currentBalanceMinor, currency)}\nYou will receive a phone notification when balance hits 0 or drops to/below your limit."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (needsRuntimePermission) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = amber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, amber.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("low_balance_permission_banner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = if (isUrdu) {
                                    "موبائل پر الرٹس حاصل کرنے کے لیے نوٹیفکیشن کی اجازت درکار ہے۔"
                                } else {
                                    "Notification permission is required to deliver balance alerts to your phone."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = amber,
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("low_balance_allow_notifications_button"),
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isUrdu) "نوٹیفکیشن کی اجازت دیں" else "Allow Notifications",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isUrdu) "موبائل الرٹ فعال کریں" else "Enable Phone Alert",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        modifier = Modifier.testTag("low_balance_alert_switch"),
                    )
                }
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { raw -> thresholdText = raw.filter { it.isDigit() || it == '.' } },
                    label = { Text(if (isUrdu) "الرٹ حد ($currency)" else "Alert Threshold ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().testTag("low_balance_threshold_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("1000", "5000", "10000", "25000").forEach { preset ->
                        FilterChip(
                            selected = thresholdText == preset,
                            onClick = {
                                enabled = true
                                thresholdText = preset
                            },
                            label = { Text(preset) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minor = MoneyFormat.parseToMinor(thresholdText) ?: 0L
                    onSave(minor, enabled && minor > 0L)
                },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = if (enabled) amber else emerald,
                    contentColor = Color.White,
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("low_balance_alert_save_button"),
            ) {
                Text(if (isUrdu) "محفوظ کریں" else "Save Alert", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isUrdu) "منسوخ" else "Cancel")
            }
        },
    )
}

@Composable
private fun AccountCard(
    account: AccountEntity,
    balanceMinor: Long,
    inflowMinor: Long,
    outflowMinor: Long,
    lowBalanceLimit: com.example.data.prefs.AccountLowBalanceLimit?,
    currency: String,
    isUrdu: Boolean,
    onOpenHistory: () -> Unit,
    onEdit: () -> Unit,
    onEditAlert: () -> Unit,
    onToggleArchive: () -> Unit,
    expenseColor: Color,
) {
    val strings = LocalAppStrings.current
    val fin = LocalFinanceColors.current
    val icon = when (account.type) {
        AccountType.BANK -> Icons.Filled.AccountBalance
        AccountType.JAZZCASH, AccountType.EASYPAISA -> Icons.Filled.Smartphone
        AccountType.CASH -> Icons.Filled.Payments
        else -> Icons.Filled.AccountBalanceWallet
    }
    val hasActiveLimit = lowBalanceLimit != null && lowBalanceLimit.enabled && lowBalanceLimit.thresholdMinor > 0L
    val isEmpty = balanceMinor <= 0L
    val isLow = !isEmpty && hasActiveLimit && balanceMinor <= lowBalanceLimit.thresholdMinor
    val alertAccent = when {
        isEmpty -> Color(0xFFDC2626)
        isLow -> Color(0xFFD97706)
        hasActiveLimit -> Color(0xFF059669)
        else -> MaterialTheme.colorScheme.primary
    }

    GlassCard(
        cornerRadius = 20.dp,
        onClick = onOpenHistory,
        modifier = Modifier.testTag("account_card_${account.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(fin.softBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = account.name,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Surface(
                            color = fin.softBlue,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#${account.id}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (account.scope == AccountScope.BUSINESS) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = strings.businessScope,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(if (isUrdu) account.type.labelUr else account.type.labelEn)
                            if (account.bankName.isNotBlank()) append(" • ${account.bankName}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${strings.openingBalance}: ${MoneyFormat.format(account.openingBalanceMinor, currency)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "+${MoneyFormat.format(inflowMinor, currency)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = fin.income
                        )
                        Text(
                            text = "-${MoneyFormat.format(outflowMinor, currency)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = expenseColor
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    AmountText(
                        amountMinor = balanceMinor,
                        currencyCode = currency,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (balanceMinor <= 0) expenseColor else MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_account_${account.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = strings.editAccount, tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onToggleArchive) {
                    Icon(
                        imageVector = if (account.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                        contentDescription = if (account.isArchived) strings.unarchiveAccount else strings.archiveAccount,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Custom Low-Balance Notification Limit button row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onEditAlert,
                    shape = RoundedCornerShape(12.dp),
                    color = alertAccent.copy(alpha = if (isEmpty || isLow) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, alertAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("account_alert_btn_${account.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (hasActiveLimit || isEmpty) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                            contentDescription = if (isUrdu) "کم بیلنس الرٹ" else "Low balance alert",
                            tint = alertAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = when {
                                isEmpty -> if (isUrdu) "خالی الرٹ!" else "Empty! Alert"
                                isLow -> if (isUrdu) "کم بیلنس (${MoneyFormat.format(lowBalanceLimit.thresholdMinor, currency)})" else "Low! Limit: ${MoneyFormat.format(lowBalanceLimit.thresholdMinor, currency)}"
                                hasActiveLimit -> if (isUrdu) "الرٹ حد: ${MoneyFormat.format(lowBalanceLimit.thresholdMinor, currency)}" else "Alert ≤ ${MoneyFormat.format(lowBalanceLimit.thresholdMinor, currency)}"
                                else -> if (isUrdu) "کم بیلنس الرٹ لگائیں" else "Set Low Balance Alert"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = alertAccent,
                        )
                    }
                }
            }
        }
    }
}

