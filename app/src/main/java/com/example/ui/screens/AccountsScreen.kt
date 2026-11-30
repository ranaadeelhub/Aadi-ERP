package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.TransactionEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.LocalFinanceColors
import com.example.util.MoneyFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountsScreen(
    state: FinanceUiState,
    onSaveAccount: (AccountEntity?, String, AccountType, AccountScope, Long) -> Unit,
    onToggleArchive: (AccountEntity) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode

    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var selectedAccountForHistory by remember { mutableStateOf<AccountEntity?>(null) }

    val activeAccounts = state.accounts.filter { !it.isArchived }
    val archivedAccounts = state.accounts.filter { it.isArchived }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.accountsTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    FilledTonalButton(
                        onClick = { editingAccount = null; showAccountDialog = true },
                        modifier = Modifier.testTag("add_account_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.addAccount)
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
                items(activeAccounts, key = { it.id }) { acc ->
                    val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                    AccountCard(
                        account = acc,
                        balanceMinor = bal,
                        currency = currency,
                        isUrdu = isUrdu,
                        onOpenHistory = { selectedAccountForHistory = acc },
                        onEdit = { editingAccount = acc; showAccountDialog = true },
                        onToggleArchive = { onToggleArchive(acc) },
                        expenseColor = finColors.expense
                    )
                }
            }

            if (archivedAccounts.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(strings.archivedAccounts, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(archivedAccounts, key = { it.id }) { acc ->
                    val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                    AccountCard(
                        account = acc,
                        balanceMinor = bal,
                        currency = currency,
                        isUrdu = isUrdu,
                        onOpenHistory = { selectedAccountForHistory = acc },
                        onEdit = { editingAccount = acc; showAccountDialog = true },
                        onToggleArchive = { onToggleArchive(acc) },
                        expenseColor = finColors.expense
                    )
                }
            }
        }
    }

    if (showAccountDialog) {
        var name by remember { mutableStateOf(editingAccount?.name ?: "") }
        var type by remember { mutableStateOf(editingAccount?.type ?: AccountType.CASH) }
        var scope by remember { mutableStateOf(editingAccount?.scope ?: AccountScope.PERSONAL) }
        var openingText by remember {
            mutableStateOf(editingAccount?.let { MoneyFormat.minorToEditString(it.openingBalanceMinor) } ?: "0")
        }

        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text(if (editingAccount == null) strings.addAccount else strings.editAccount) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.accountNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_name_input")
                    )
                    Text(strings.accountTypeLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AccountType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(if (isUrdu) t.labelUr else t.labelEn) }
                            )
                        }
                    }
                    if (state.prefs.showBusinessAccounts) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AccountScope.entries.forEach { s ->
                                FilterChip(
                                    selected = scope == s,
                                    onClick = { scope = s },
                                    label = { Text(if (s == AccountScope.PERSONAL) strings.personalScope else strings.businessScope) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = openingText,
                        onValueChange = { openingText = it },
                        label = { Text(strings.openingBalance) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("account_opening_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            val opening = MoneyFormat.parseToMinor(openingText) ?: 0L
                            onSaveAccount(editingAccount, name.trim(), type, scope, opening)
                            showAccountDialog = false
                        }
                    },
                    modifier = Modifier.testTag("account_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAccountDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    selectedAccountForHistory?.let { acc ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val accTxs = state.transactions.filter { it.accountId == acc.id || it.toAccountId == acc.id }
        val accountMap = state.accounts.associateBy { it.id }
        val catMap = state.categories.associateBy { it.id }
        val memberMap = state.members.associateBy { it.id }
        val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor

        ModalBottomSheet(
            onDismissRequest = { selectedAccountForHistory = null },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
            ) {
                Text(acc.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${strings.openingBalance}: ${MoneyFormat.format(acc.openingBalanceMinor, currency)}", style = MaterialTheme.typography.bodySmall)
                    AmountText(amountMinor = bal, currencyCode = currency, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(accTxs, key = { it.id }) { tx ->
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
                            onClick = { onEditTransaction(tx) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AccountCard(
    account: AccountEntity,
    balanceMinor: Long,
    currency: String,
    isUrdu: Boolean,
    onOpenHistory: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    expenseColor: androidx.compose.ui.graphics.Color,
) {
    val strings = LocalAppStrings.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenHistory),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(account.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (account.scope == AccountScope.BUSINESS) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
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
                    text = if (isUrdu) account.type.labelUr else account.type.labelEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                AmountText(
                    amountMinor = balanceMinor,
                    currencyCode = currency,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (balanceMinor < 0) expenseColor else MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = strings.editAccount)
            }
            IconButton(onClick = onToggleArchive) {
                Icon(
                    imageVector = if (account.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                    contentDescription = if (account.isArchived) strings.unarchiveAccount else strings.archiveAccount
                )
            }
        }
    }
}
