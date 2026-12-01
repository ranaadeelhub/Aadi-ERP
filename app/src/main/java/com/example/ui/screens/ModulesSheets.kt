package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.LoanDirection
import com.example.data.db.LoanEntity
import com.example.data.db.RecurrenceFrequency
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModuleHostSheet(
    moduleType: ModuleSheetType,
    state: FinanceUiState,
    onDismiss: () -> Unit,
    onSaveMember: (FamilyMemberEntity?, String, String, String?, Long) -> Unit,
    onSoftDeleteMember: (FamilyMemberEntity, String) -> Unit,
    onAddLoan: (String, LoanDirection, Long, Long, Long?, String) -> Unit,
    onRepayLoan: (Long, Long, Long, String) -> Unit,
    onAddBill: (String, String, Long, Long, Boolean) -> Unit,
    onPayBill: (Long, Long) -> Unit,
    onDeleteBill: (Long) -> Unit,
    onAddInstallment: (String, Long, Long, Long, Int, Long, Long) -> Unit,
    onPayInstallment: (Long, Long) -> Unit,
    onAddCommittee: (String, Long, Int, Int, String) -> Unit,
    onPayCommitteeMonth: (Long, Long) -> Unit,
    onReceiveCommitteePayout: (Long, Long) -> Unit,
    onAddRecurring: (String, TransactionType, Long, Long, Long, Long?, RecurrenceFrequency) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onRunDueRecurring: () -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit = {},
    onMessage: (String) -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val defaultAccId = activeAccounts.firstOrNull()?.id ?: 0L

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            when (moduleType) {
                ModuleSheetType.FAMILY -> FamilyMembersSection(
                    state = state,
                    onSaveMember = onSaveMember,
                    onSoftDeleteMember = onSoftDeleteMember,
                    onOpenReceipt = onOpenReceipt,
                    onMessage = onMessage
                )
                ModuleSheetType.LOANS -> LoansSection(state, defaultAccId, onAddLoan, onRepayLoan)
                ModuleSheetType.BILLS -> BillsSection(state, defaultAccId, onAddBill, onPayBill, onDeleteBill)
                ModuleSheetType.INSTALLMENTS -> InstallmentsSection(state, defaultAccId, onAddInstallment, onPayInstallment)
                ModuleSheetType.COMMITTEES -> CommitteesSection(state, defaultAccId, onAddCommittee, onPayCommitteeMonth, onReceiveCommitteePayout)
                ModuleSheetType.RECURRING -> RecurringSection(state, defaultAccId, onAddRecurring, onDeleteRecurring, onRunDueRecurring)
                ModuleSheetType.UNIVERSAL_SEARCH -> UniversalSearchSection(state, isUrdu, currency, finColors.income, finColors.expense)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyMembersSection(
    state: FinanceUiState,
    onSaveMember: (FamilyMemberEntity?, String, String, String?, Long) -> Unit,
    onSoftDeleteMember: (FamilyMemberEntity, String) -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onMessage: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    var showAdd by remember { mutableStateOf(false) }
    var statementMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var showDeletedTab by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.familyMembersTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(
            onClick = { showAdd = true },
            modifier = Modifier.testTag("add_family_member_button")
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addFamilyMember)
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !showDeletedTab,
            onClick = { showDeletedTab = false },
            label = { Text("${strings.activeMembersTab} (${state.members.size})") },
            modifier = Modifier.testTag("members_tab_active")
        )
        FilterChip(
            selected = showDeletedTab,
            onClick = { showDeletedTab = true },
            leadingIcon = { Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("${strings.deletedMembersHistoryTab} (${state.deletedMembers.size})") },
            modifier = Modifier.testTag("members_tab_deleted")
        )
    }
    Spacer(Modifier.height(10.dp))

    if (!showDeletedTab) {
        LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.members, key = { it.id }) { m ->
                val spent = state.memberMonthlySpending[m.id] ?: 0L
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (m.photoUri != null) {
                            AsyncImage(
                                model = m.photoUri,
                                contentDescription = m.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(44.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(modifier = Modifier.size(44.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.padding(10.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "#MEM-${m.id}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("${m.name} (${m.relationship})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Text("${strings.spent}: ${MoneyFormat.format(spent, currency)}", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(
                            onClick = { statementMember = m },
                            modifier = Modifier.testTag("member_statement_${m.id}")
                        ) {
                            Text(strings.memberStatement)
                        }
                        IconButton(
                            onClick = { deleteTarget = m },
                            modifier = Modifier.testTag("member_delete_btn_${m.id}")
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Archive ${m.name}",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    } else {
        if (state.deletedMembers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Text(
                    strings.noDeletedMembers,
                    modifier = Modifier.padding(18.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.deletedMembers, key = { it.id }) { m ->
                    val txCount = state.transactions.count { tx ->
                        tx.memberId == m.id || (state.splitsByTxId[tx.id]?.any { it.memberId == m.id } == true)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "#MEM-${m.id} • ${m.name} (${m.relationship})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${strings.deletedOnLabel}: ${m.deletedAt?.let { DateFormatUtil.formatDateTime(it, isUrdu) } ?: "-"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { statementMember = m },
                                    modifier = Modifier.testTag("deleted_member_statement_${m.id}")
                                ) {
                                    Text(strings.memberStatement)
                                }
                            }
                            Text(
                                "${strings.deletionReasonLabel}: ${m.deletionReason?.ifBlank { "-" } ?: "-"}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                "${strings.transactionsTitle}: $txCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var rel by remember { mutableStateOf("") }
        var budgetText by remember { mutableStateOf("") }
        var photoUri by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) photoUri = uri.toString()
        }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(strings.addFamilyMember) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.memberNameLabel) }, singleLine = true)
                    OutlinedTextField(value = rel, onValueChange = { rel = it }, label = { Text(strings.relationshipLabel) }, singleLine = true)
                    OutlinedTextField(value = budgetText, onValueChange = { budgetText = it }, label = { Text(strings.memberBudgetLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (photoUri != null) strings.receiptAttached else strings.pickPhoto)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveMember(null, name, rel, photoUri, MoneyFormat.parseToMinor(budgetText) ?: 0L)
                        showAdd = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }

    deleteTarget?.let { member ->
        var reason by remember(member.id) { mutableStateOf("") }
        var confirmed by remember(member.id) { mutableStateOf(false) }
        val trimmedLen = reason.trim().length
        val canConfirm = trimmedLen >= 5 && confirmed

        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("${strings.confirmDeleteMemberTitle}: ${member.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            strings.confirmDeleteMemberWarning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text(strings.deletionReasonLabel) },
                        supportingText = { Text("$trimmedLen / 5 • ${strings.deletionReasonMinHint}") },
                        isError = reason.isNotEmpty() && trimmedLen < 5,
                        modifier = Modifier.fillMaxWidth().testTag("member_delete_reason_input")
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = confirmed,
                            onCheckedChange = { confirmed = it },
                            modifier = Modifier.testTag("member_delete_confirm_checkbox")
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(strings.confirmDeleteCheckboxLabel, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSoftDeleteMember(member, reason.trim())
                        deleteTarget = null
                    },
                    enabled = canConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("member_confirm_delete_button")
                ) {
                    Text(strings.confirmDeleteMemberTitle, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    statementMember?.let { m ->
        MemberStatementDialog(
            member = m,
            state = state,
            onOpenReceipt = onOpenReceipt,
            onMessage = onMessage,
            onDismiss = { statementMember = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoansSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddLoan: (String, LoanDirection, Long, Long, Long?, String) -> Unit,
    onRepayLoan: (Long, Long, Long, String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var showAdd by remember { mutableStateOf(false) }
    var repayTarget by remember { mutableStateOf<LoanEntity?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.loansTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(onClick = { showAdd = true }) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addLoan)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.loans, key = { it.id }) { loan ->
            val remaining = (loan.principalMinor - loan.paidMinor).coerceAtLeast(0L)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(loan.personName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (loan.direction == LoanDirection.LENT) strings.lentToOthers else strings.borrowedFromOthers,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text("${strings.remaining}: ${MoneyFormat.format(remaining, currency)}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (remaining > 0L) {
                        FilledTonalButton(onClick = { repayTarget = loan }) { Text(strings.recordRepayment) }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var person by remember { mutableStateOf("") }
        var dir by remember { mutableStateOf(LoanDirection.LENT) }
        var amtText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var accId by remember { mutableStateOf(defaultAccId) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(strings.addLoan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = dir == LoanDirection.LENT, onClick = { dir = LoanDirection.LENT }, label = { Text("Lent") })
                        FilterChip(selected = dir == LoanDirection.BORROWED, onClick = { dir = LoanDirection.BORROWED }, label = { Text("Borrowed") })
                    }
                    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text(strings.personName) }, singleLine = true)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeAccounts.forEach { acc ->
                            FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (person.isNotBlank() && amt != null && amt > 0L && accId > 0L) {
                        onAddLoan(person, dir, amt, accId, null, note)
                        showAdd = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }

    repayTarget?.let { loan ->
        var amtText by remember { mutableStateOf("") }
        var accId by remember { mutableStateOf(defaultAccId) }
        AlertDialog(
            onDismissRequest = { repayTarget = null },
            title = { Text("${strings.recordRepayment} • ${loan.personName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeAccounts.forEach { acc ->
                            FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (amt != null && amt > 0L && accId > 0L) {
                        onRepayLoan(loan.id, amt, accId, "")
                        repayTarget = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { repayTarget = null }) { Text(strings.cancel) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BillsSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddBill: (String, String, Long, Long, Boolean) -> Unit,
    onPayBill: (Long, Long) -> Unit,
    onDeleteBill: (Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    var showAdd by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.billsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(onClick = { showAdd = true }) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addBill)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.bills, key = { it.id }) { bill ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bill.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${MoneyFormat.format(bill.amountMinor, currency)} • ${DateFormatUtil.formatDate(bill.dueDateMillis, isUrdu)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!bill.isPaid && defaultAccId > 0L) {
                        FilledTonalButton(onClick = { onPayBill(bill.id, defaultAccId) }) { Text(strings.markPaid) }
                    } else {
                        Text(strings.paid, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { onDeleteBill(bill.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var billType by remember { mutableStateOf("Electricity") }
        var amtText by remember { mutableStateOf("") }
        val types = listOf("Electricity", "Gas", "Water", "Internet", "Mobile", "Rent", "School")
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(strings.addBill) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        types.forEach { t ->
                            FilterChip(selected = billType == t, onClick = { billType = t; if (title.isBlank()) title = "$t Bill" }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Bill Title") }, singleLine = true)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (title.isNotBlank() && amt != null && amt > 0L) {
                        onAddBill(title, billType, amt, System.currentTimeMillis() + 5L * 86_400_000L, true)
                        showAdd = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun InstallmentsSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddInstallment: (String, Long, Long, Long, Int, Long, Long) -> Unit,
    onPayInstallment: (Long, Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    var showAdd by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.installmentsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(onClick = { showAdd = true }) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addInstallment)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.installments, key = { it.id }) { item ->
            val progress = if (item.totalInstallments > 0) item.paidInstallments.toFloat() / item.totalInstallments else 0f
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${item.paidInstallments}/${item.totalInstallments}", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(MoneyFormat.format(item.monthlyInstallmentMinor, currency), style = MaterialTheme.typography.bodySmall)
                        if (item.paidInstallments < item.totalInstallments && defaultAccId > 0L) {
                            FilledTonalButton(onClick = { onPayInstallment(item.id, defaultAccId) }) {
                                Text(strings.payInstallment)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var totalText by remember { mutableStateOf("") }
        var downText by remember { mutableStateOf("0") }
        var monthlyText by remember { mutableStateOf("") }
        var monthsText by remember { mutableStateOf("12") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(strings.addInstallment) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Item Name") }, singleLine = true)
                    OutlinedTextField(value = totalText, onValueChange = { totalText = it }, label = { Text("Purchase Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = downText, onValueChange = { downText = it }, label = { Text("Down Payment") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = monthlyText, onValueChange = { monthlyText = it }, label = { Text("Monthly Installment") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = monthsText, onValueChange = { monthsText = it }, label = { Text("Total Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tot = MoneyFormat.parseToMinor(totalText) ?: 0L
                    val down = MoneyFormat.parseToMinor(downText) ?: 0L
                    val mon = MoneyFormat.parseToMinor(monthlyText) ?: 0L
                    val count = monthsText.toIntOrNull() ?: 12
                    if (title.isNotBlank() && mon > 0L && count > 0 && defaultAccId > 0L) {
                        onAddInstallment(title, tot, down, mon, count, System.currentTimeMillis(), defaultAccId)
                        showAdd = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun CommitteesSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddCommittee: (String, Long, Int, Int, String) -> Unit,
    onPayCommitteeMonth: (Long, Long) -> Unit,
    onReceiveCommitteePayout: (Long, Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    var showAdd by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.committeesTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(onClick = { showAdd = true }) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addCommittee)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.committees, key = { it.id }) { c ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text("${c.name} • Turn #${c.receivingTurn}/${c.totalMembers}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Pool: ${MoneyFormat.format(c.totalAmountMinor, currency)} • Paid ${c.paidMonths}/${c.totalMembers}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (c.paidMonths < c.totalMembers && defaultAccId > 0L) {
                            FilledTonalButton(onClick = { onPayCommitteeMonth(c.id, defaultAccId) }) { Text(strings.payMonth) }
                        }
                        if (!c.hasReceivedPayout && defaultAccId > 0L) {
                            OutlinedButton(onClick = { onReceiveCommitteePayout(c.id, defaultAccId) }) { Text(strings.receivePayout) }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var monthlyText by remember { mutableStateOf("") }
        var membersText by remember { mutableStateOf("10") }
        var turnText by remember { mutableStateOf("1") }
        var membersList by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(strings.addCommittee) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Committee Name") }, singleLine = true)
                    OutlinedTextField(value = monthlyText, onValueChange = { monthlyText = it }, label = { Text("Monthly Contribution") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = membersText, onValueChange = { membersText = it }, label = { Text("Total Members") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = turnText, onValueChange = { turnText = it }, label = { Text("Your Receiving Turn #") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = membersList, onValueChange = { membersList = it }, label = { Text("Members (Optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mon = MoneyFormat.parseToMinor(monthlyText) ?: 0L
                    val cnt = membersText.toIntOrNull() ?: 10
                    val turn = turnText.toIntOrNull() ?: 1
                    if (name.isNotBlank() && mon > 0L && cnt > 1) {
                        onAddCommittee(name, mon, cnt, turn, membersList)
                        showAdd = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddRecurring: (String, TransactionType, Long, Long, Long, Long?, RecurrenceFrequency) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onRunDueRecurring: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    var showAdd by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.recurringTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onRunDueRecurring) { Text(strings.runDueNow) }
            FilledTonalButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, null) }
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.recurringRules, key = { it.id }) { r ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${MoneyFormat.format(r.amountMinor, currency)} • ${r.frequency.name}", style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { onDeleteRecurring(r.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var amtText by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(TransactionType.EXPENSE) }
        var freq by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
        val defaultCat = state.categories.firstOrNull {
            it.type == if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        }?.id ?: 101L
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(strings.addRecurring) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = type == TransactionType.INCOME, onClick = { type = TransactionType.INCOME }, label = { Text(strings.moneyIn) })
                        FilterChip(selected = type == TransactionType.EXPENSE, onClick = { type = TransactionType.EXPENSE }, label = { Text(strings.moneyOut) })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecurrenceFrequency.entries.forEach { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(f.labelEn) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (title.isNotBlank() && amt != null && amt > 0L && defaultAccId > 0L) {
                        onAddRecurring(title, type, amt, defaultAccId, defaultCat, null, freq)
                        showAdd = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun UniversalSearchSection(
    state: FinanceUiState,
    isUrdu: Boolean,
    currency: String,
    incomeColor: androidx.compose.ui.graphics.Color,
    expenseColor: androidx.compose.ui.graphics.Color,
) {
    val strings = LocalAppStrings.current
    var q by remember { mutableStateOf("") }
    val term = q.trim().lowercase()

    OutlinedTextField(
        value = q,
        onValueChange = { q = it },
        label = { Text(strings.searchHint) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(10.dp))
    val txHits = remember(term, state.transactions) {
        if (term.isBlank()) state.transactions.take(8)
        else state.transactions.filter { it.note.lowercase().contains(term) }
    }
    val billHits = remember(term, state.bills) {
        if (term.isBlank()) emptyList() else state.bills.filter { it.title.lowercase().contains(term) }
    }
    val loanHits = remember(term, state.loans) {
        if (term.isBlank()) emptyList() else state.loans.filter { it.personName.lowercase().contains(term) }
    }
    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(txHits, key = { "tx_${it.id}" }) { tx ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${tx.note} (${DateFormatUtil.formatDate(tx.timestamp, isUrdu)})", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                AmountText(
                    amountMinor = tx.amountMinor,
                    currencyCode = currency,
                    color = if (tx.type == TransactionType.INCOME) incomeColor else expenseColor
                )
            }
        }
        items(billHits, key = { "bill_${it.id}" }) { b ->
            Text("Bill: ${b.title} (${MoneyFormat.format(b.amountMinor, currency)})", style = MaterialTheme.typography.bodySmall)
        }
        items(loanHits, key = { "loan_${it.id}" }) { l ->
            Text("Loan: ${l.personName} (${MoneyFormat.format(l.principalMinor - l.paidMinor, currency)})", style = MaterialTheme.typography.bodySmall)
        }
    }
}
