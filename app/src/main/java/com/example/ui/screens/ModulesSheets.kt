package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.business.storage.ReceiptImageStorage
import com.example.data.db.AccountEntity
import com.example.data.db.BillEntity
import com.example.data.db.CategoryType
import com.example.data.db.CommitteeEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.InstallmentEntity
import com.example.data.db.LoanDirection
import com.example.data.db.LoanEntity
import com.example.data.db.RecurrenceFrequency
import com.example.data.db.RecurringRuleEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceAnalytics
import com.example.i18n.LocalAppStrings
import com.example.i18n.PersonalUpgradeStrings
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.FamilyMemberAvatar
import com.example.ui.components.FamilyRelationType
import com.example.ui.components.FamilyRelationshipPicker
import com.example.ui.components.MandatoryDeleteReasonDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    onUpdateLoan: (LoanEntity) -> Unit = {},
    onDeleteLoan: (Long) -> Unit = {},
    onUpdateBill: (BillEntity) -> Unit = {},
    onUpdateInstallment: (InstallmentEntity) -> Unit = {},
    onDeleteInstallment: (Long) -> Unit = {},
    onUpdateCommittee: (CommitteeEntity) -> Unit = {},
    onDeleteCommittee: (Long) -> Unit = {},
    onAddRecurringWithDate: ((String, TransactionType, Long, Long, Long, Long?, RecurrenceFrequency, Long) -> Unit)? = null,
    onUpdateRecurring: (RecurringRuleEntity) -> Unit = {},
    onSetRecurringActive: (Long, Boolean) -> Unit = { _, _ -> },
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
                ModuleSheetType.LOANS -> LoansSection(
                    state = state,
                    defaultAccId = defaultAccId,
                    onAddLoan = onAddLoan,
                    onRepayLoan = onRepayLoan,
                    onUpdateLoan = onUpdateLoan,
                    onDeleteLoan = onDeleteLoan
                )
                ModuleSheetType.BILLS -> BillsSection(
                    state = state,
                    defaultAccId = defaultAccId,
                    onAddBill = onAddBill,
                    onUpdateBill = onUpdateBill,
                    onPayBill = onPayBill,
                    onDeleteBill = onDeleteBill
                )
                ModuleSheetType.INSTALLMENTS -> InstallmentsSection(
                    state = state,
                    defaultAccId = defaultAccId,
                    onAddInstallment = onAddInstallment,
                    onUpdateInstallment = onUpdateInstallment,
                    onDeleteInstallment = onDeleteInstallment,
                    onPayInstallment = onPayInstallment
                )
                ModuleSheetType.COMMITTEES -> CommitteesSection(
                    state = state,
                    defaultAccId = defaultAccId,
                    onAddCommittee = onAddCommittee,
                    onUpdateCommittee = onUpdateCommittee,
                    onDeleteCommittee = onDeleteCommittee,
                    onPayCommitteeMonth = onPayCommitteeMonth,
                    onReceiveCommitteePayout = onReceiveCommitteePayout
                )
                ModuleSheetType.RECURRING -> RecurringSection(
                    state = state,
                    defaultAccId = defaultAccId,
                    onAddRecurring = onAddRecurring,
                    onAddRecurringWithDate = onAddRecurringWithDate,
                    onUpdateRecurring = onUpdateRecurring,
                    onSetRecurringActive = onSetRecurringActive,
                    onDeleteRecurring = onDeleteRecurring,
                    onRunDueRecurring = onRunDueRecurring
                )
                ModuleSheetType.UNIVERSAL_SEARCH -> UniversalSearchSection(
                    state = state,
                    isUrdu = isUrdu,
                    currency = currency,
                    incomeColor = finColors.income,
                    expenseColor = finColors.expense,
                    onOpenReceipt = onOpenReceipt
                )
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
    val pStr = strings.personalUpgrade
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    var showMemberDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var statementMember by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<FamilyMemberEntity?>(null) }
    var showDeletedTab by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.familyMembersTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(
            onClick = {
                editingMember = null
                showMemberDialog = true
            },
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
        val finColors = LocalFinanceColors.current
        val allSplits = remember(state.splitsByTxId) { state.splitsByTxId.values.flatten() }
        LazyColumn(modifier = Modifier.height(380.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.members.distinctBy { it.id }, key = { "mem_${it.id}" }) { m ->
                val relation = remember(m.relationship) { FamilyRelationType.fromRelationship(m.relationship) }
                val memberReport = remember(m.id, state.accounts, state.transactions, allSplits, state.loans) {
                    FinanceAnalytics.computeMemberStatement(
                        member = m,
                        startMillis = null,
                        endMillis = null,
                        accounts = state.accounts,
                        transactions = state.transactions,
                        splits = allSplits,
                        loans = state.loans
                    )
                }
                val givenMinor = memberReport.totalPaidMinor
                val receivedMinor = memberReport.totalReceivedMinor
                val balanceMinor = memberReport.closingBalanceMinor

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { statementMember = m }
                        .testTag("member_card_${m.id}")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FamilyMemberAvatar(member = m, size = 50.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = m.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "#MEM-${m.id}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = m.relationship.ifBlank { if (isUrdu) relation.labelUr else relation.labelEn },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    editingMember = m
                                    showMemberDialog = true
                                },
                                modifier = Modifier.testTag("member_edit_${m.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "${pStr.editMember} ${m.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { deleteTarget = m },
                                modifier = Modifier.testTag("member_delete_btn_${m.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "${strings.confirmDeleteMemberTitle} ${m.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = finColors.expenseContainer.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Text(
                                        text = if (isUrdu) "دیا گیا" else "Given",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = MoneyFormat.format(givenMinor, currency),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = finColors.expense,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = finColors.incomeContainer.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Text(
                                        text = if (isUrdu) "وصول کیا" else "Received",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = MoneyFormat.format(receivedMinor, currency),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = finColors.income,
                                        maxLines = 1
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                    Text(
                                        text = if (isUrdu) "بیلنس" else "Balance",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = MoneyFormat.format(balanceMinor, currency),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { statementMember = m },
                                modifier = Modifier.testTag("member_statement_${m.id}")
                            ) {
                                Text(if (isUrdu) "مکمل لیجر اور اسٹیٹمنٹ دیکھیں" else "View Ledger & Statement")
                            }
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
                items(state.deletedMembers.distinctBy { it.id }, key = { "del_mem_${it.id}" }) { m ->
                    val txCount = state.transactions.count { tx ->
                        tx.memberId == m.id || (state.splitsByTxId[tx.id]?.any { it.memberId == m.id } == true)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FamilyMemberAvatar(member = m, size = 40.dp)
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

    if (showMemberDialog) {
        val existing = editingMember
        var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
        var rel by remember(existing?.id) { mutableStateOf(existing?.relationship.orEmpty()) }
        var budgetText by remember(existing?.id) {
            mutableStateOf(
                existing?.monthlyBudgetMinor?.takeIf { it > 0L }?.let { MoneyFormat.minorToEditString(it) }.orEmpty()
            )
        }
        var photoUri by remember(existing?.id) { mutableStateOf(existing?.photoUri) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                scope.launch {
                    val persisted = withContext(Dispatchers.IO) {
                        ReceiptImageStorage.persistImageFromUri(context, uri.toString())
                    }
                    photoUri = persisted
                }
            }
        }
        val previewMember = remember(existing?.id, name, rel, photoUri) {
            FamilyMemberEntity(
                id = existing?.id ?: 0L,
                name = name.ifBlank { if (isUrdu) "رکن" else "Member" },
                relationship = rel,
                photoUri = photoUri
            )
        }
        AlertDialog(
            onDismissRequest = {
                showMemberDialog = false
                editingMember = null
            },
            title = { Text(if (existing == null) strings.addFamilyMember else pStr.editMember) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FamilyMemberAvatar(member = previewMember, size = 56.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OutlinedButton(
                                onClick = {
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.testTag("member_pick_photo_button")
                            ) {
                                Text(
                                    if (photoUri != null) {
                                        if (isUrdu) "تصویر تبدیل کریں" else "Change Photo"
                                    } else {
                                        strings.pickPhoto
                                    }
                                )
                            }
                            if (photoUri != null) {
                                TextButton(onClick = { photoUri = null }) {
                                    Text(if (isUrdu) "آئیکن استعمال کریں" else "Use Vector Icon")
                                }
                            }
                        }
                    }

                    Text(
                        text = if (isUrdu) "رشتہ منتخب کریں" else "Select Relationship Icon",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FamilyRelationshipPicker(
                        selectedRelationship = rel,
                        isUrdu = isUrdu,
                        onSelect = { selected -> rel = selected }
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(strings.memberNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                    )
                    OutlinedTextField(
                        value = rel,
                        onValueChange = { rel = it },
                        label = { Text(strings.relationshipLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("member_rel_input")
                    )
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = { Text(strings.memberBudgetLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("member_budget_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveMember(existing, name, rel, photoUri, MoneyFormat.parseToMinor(budgetText) ?: 0L)
                            showMemberDialog = false
                            editingMember = null
                        }
                    },
                    modifier = Modifier.testTag("member_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showMemberDialog = false
                    editingMember = null
                }) { Text(strings.cancel) }
            }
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun LoansSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddLoan: (String, LoanDirection, Long, Long, Long?, String) -> Unit,
    onRepayLoan: (Long, Long, Long, String) -> Unit,
    onUpdateLoan: (LoanEntity) -> Unit,
    onDeleteLoan: (Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val pStr = strings.personalUpgrade
    val context = LocalContext.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var showAddOrEdit by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<LoanEntity?>(null) }
    var repayTarget by remember { mutableStateOf<LoanEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<LoanEntity?>(null) }
    val now = System.currentTimeMillis()

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.loansTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(
            onClick = {
                editingLoan = null
                showAddOrEdit = true
            },
            modifier = Modifier.testTag("add_loan_button")
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addLoan)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.loans.distinctBy { it.id }, key = { "loan_${it.id}" }) { loan ->
            val remaining = (loan.principalMinor - loan.paidMinor).coerceAtLeast(0L)
            val isOverdue = remaining > 0L && loan.dueDateMillis != null && loan.dueDateMillis < now
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(loan.personName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                if (isOverdue) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            pStr.overdueBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                if (loan.direction == LoanDirection.LENT) strings.lentToOthers else strings.borrowedFromOthers,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text("${strings.remaining}: ${MoneyFormat.format(remaining, currency)}", style = MaterialTheme.typography.bodySmall)
                            loan.dueDateMillis?.let { due ->
                                Text(
                                    "${pStr.dueDateRequired}: ${DateFormatUtil.formatDate(due, isUrdu)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (loan.note.isNotBlank()) {
                                Text(loan.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(
                            onClick = {
                                editingLoan = loan
                                showAddOrEdit = true
                            },
                            modifier = Modifier.testTag("loan_edit_${loan.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = pStr.editLoan, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { deleteTarget = loan },
                            modifier = Modifier.testTag("loan_delete_${loan.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = pStr.deleteLoan, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (remaining > 0L) {
                            FilledTonalButton(
                                onClick = { repayTarget = loan },
                                modifier = Modifier.testTag("loan_repay_${loan.id}")
                            ) {
                                Text(strings.recordRepayment)
                            }
                            OutlinedButton(
                                onClick = {
                                    val dueLabel = loan.dueDateMillis?.let { DateFormatUtil.formatDate(it, isUrdu) } ?: "-"
                                    val directionLine = if (loan.direction == LoanDirection.LENT) pStr.lentShort else pStr.borrowedShort
                                    val shareBody = "${strings.loansTitle}: ${loan.personName} ($directionLine)\n${strings.remaining}: ${MoneyFormat.format(remaining, currency)}\n${pStr.dueDateRequired}: $dueLabel"
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareBody)
                                    }
                                    context.startActivity(Intent.createChooser(intent, pStr.shareReminder))
                                },
                                modifier = Modifier.testTag("loan_remind_${loan.id}")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(pStr.shareReminder)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddOrEdit) {
        val existing = editingLoan
        var person by remember(existing?.id) { mutableStateOf(existing?.personName.orEmpty()) }
        var dir by remember(existing?.id) { mutableStateOf(existing?.direction ?: LoanDirection.LENT) }
        var amtText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.principalMinor) }.orEmpty())
        }
        var note by remember(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
        var accId by remember(existing?.id) { mutableLongStateOf(existing?.accountId ?: defaultAccId) }
        var dueDateMillis by remember(existing?.id) { mutableStateOf(existing?.dueDateMillis) }
        var showDueDatePicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showAddOrEdit = false
                editingLoan = null
            },
            title = { Text(if (existing == null) strings.addLoan else pStr.editLoan) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (existing == null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = dir == LoanDirection.LENT, onClick = { dir = LoanDirection.LENT }, label = { Text(pStr.lentShort) })
                            FilterChip(selected = dir == LoanDirection.BORROWED, onClick = { dir = LoanDirection.BORROWED }, label = { Text(pStr.borrowedShort) })
                        }
                    }
                    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text(strings.personName) }, singleLine = true)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(pStr.loanNoteOptional) }, singleLine = true)
                    OutlinedButton(
                        onClick = { showDueDatePicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("loan_due_date_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            dueDateMillis?.let { "${pStr.dueDateRequired}: ${DateFormatUtil.formatDate(it, isUrdu)}" }
                                ?: pStr.dueDateOptional
                        )
                    }
                    if (existing == null) {
                        Text(strings.accountLabel, style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeAccounts.forEach { acc ->
                                FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (person.isNotBlank() && amt != null && amt > 0L && (existing != null || accId > 0L)) {
                        if (existing == null) {
                            onAddLoan(person, dir, amt, accId, dueDateMillis, note)
                        } else {
                            onUpdateLoan(
                                existing.copy(
                                    personName = person.trim(),
                                    principalMinor = amt.coerceAtLeast(existing.paidMinor),
                                    dueDateMillis = dueDateMillis,
                                    note = note.trim()
                                )
                            )
                        }
                        showAddOrEdit = false
                        editingLoan = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddOrEdit = false
                    editingLoan = null
                }) { Text(strings.cancel) }
            }
        )

        if (showDueDatePicker) {
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis ?: System.currentTimeMillis())
            DatePickerDialog(
                onDismissRequest = { showDueDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        dueDateMillis = pickerState.selectedDateMillis ?: dueDateMillis
                        showDueDatePicker = false
                    }) { Text(strings.save) }
                },
                dismissButton = {
                    TextButton(onClick = { showDueDatePicker = false }) { Text(strings.cancel) }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    repayTarget?.let { loan ->
        var amtText by remember { mutableStateOf("") }
        var accId by remember { mutableLongStateOf(defaultAccId) }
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

    deleteTarget?.let { loan ->
        MandatoryDeleteReasonDialog(
            title = "${pStr.deleteLoan}: ${loan.personName}",
            itemSummary = "${loan.personName} • ${MoneyFormat.format(loan.principalMinor, currency)}",
            isUrdu = isUrdu,
            minLength = 4,
            confirmLabel = pStr.deleteLoan,
            confirmButtonTag = "loan_confirm_delete_button",
            onConfirm = { _ ->
                onDeleteLoan(loan.id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun BillsSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddBill: (String, String, Long, Long, Boolean) -> Unit,
    onUpdateBill: (BillEntity) -> Unit,
    onPayBill: (Long, Long) -> Unit,
    onDeleteBill: (Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val pStr = strings.personalUpgrade
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var showAddOrEdit by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<BillEntity?>(null) }
    var payingBill by remember { mutableStateOf<BillEntity?>(null) }
    var deletingBill by remember { mutableStateOf<BillEntity?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.billsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(
            onClick = {
                editingBill = null
                showAddOrEdit = true
            },
            modifier = Modifier.testTag("add_bill_button")
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addBill)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.bills.distinctBy { it.id }, key = { "bill_${it.id}" }) { bill ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(bill.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${billTypeLabel(bill.billType, pStr)} • ${MoneyFormat.format(bill.amountMinor, currency)} • ${DateFormatUtil.formatDate(bill.dueDateMillis, isUrdu)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!bill.isPaid && activeAccounts.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = {
                                if (activeAccounts.size == 1) {
                                    onPayBill(bill.id, activeAccounts.first().id)
                                } else {
                                    payingBill = bill
                                }
                            },
                            modifier = Modifier.testTag("bill_pay_${bill.id}")
                        ) { Text(strings.markPaid) }
                    } else {
                        Text(strings.paid, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = {
                            editingBill = bill
                            showAddOrEdit = true
                        },
                        modifier = Modifier.testTag("bill_edit_${bill.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = pStr.editBill, tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { deletingBill = bill },
                        modifier = Modifier.testTag("bill_delete_${bill.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.deleteTransaction)
                    }
                }
            }
        }
    }

    if (showAddOrEdit) {
        val existing = editingBill
        var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
        var billType by remember(existing?.id) { mutableStateOf(existing?.billType ?: "Electricity") }
        var amtText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.amountMinor) }.orEmpty())
        }
        var dueDateMillis by remember(existing?.id) {
            mutableLongStateOf(existing?.dueDateMillis ?: (System.currentTimeMillis() + 5L * 86_400_000L))
        }
        var showDueDatePicker by remember { mutableStateOf(false) }
        val types = listOf("Electricity", "Gas", "Water", "Internet", "Mobile", "Rent", "School")

        AlertDialog(
            onDismissRequest = {
                showAddOrEdit = false
                editingBill = null
            },
            title = { Text(if (existing == null) strings.addBill else pStr.editBill) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        types.forEach { t ->
                            val localized = billTypeLabel(t, pStr)
                            FilterChip(
                                selected = billType == t,
                                onClick = {
                                    billType = t
                                    if (title.isBlank()) title = localized
                                },
                                label = { Text(localized) }
                            )
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(pStr.titleLabel) }, singleLine = true)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedButton(
                        onClick = { showDueDatePicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("bill_due_date_button")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${pStr.dueDateRequired}: ${DateFormatUtil.formatDate(dueDateMillis, isUrdu)}")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (title.isNotBlank() && amt != null && amt > 0L) {
                        if (existing == null) {
                            onAddBill(title, billType, amt, dueDateMillis, true)
                        } else {
                            onUpdateBill(
                                existing.copy(
                                    title = title.trim(),
                                    billType = billType,
                                    amountMinor = amt,
                                    dueDateMillis = dueDateMillis
                                )
                            )
                        }
                        showAddOrEdit = false
                        editingBill = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddOrEdit = false
                    editingBill = null
                }) { Text(strings.cancel) }
            }
        )

        if (showDueDatePicker) {
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
            DatePickerDialog(
                onDismissRequest = { showDueDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        dueDateMillis = pickerState.selectedDateMillis ?: dueDateMillis
                        showDueDatePicker = false
                    }) { Text(strings.save) }
                },
                dismissButton = {
                    TextButton(onClick = { showDueDatePicker = false }) { Text(strings.cancel) }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    payingBill?.let { bill ->
        ChooseAccountDialog(
            title = "${pStr.choosePaymentAccount} • ${bill.title}",
            accounts = activeAccounts,
            defaultAccountId = defaultAccId,
            onConfirm = { accId ->
                onPayBill(bill.id, accId)
                payingBill = null
            },
            onDismiss = { payingBill = null }
        )
    }

    deletingBill?.let { bill ->
        MandatoryDeleteReasonDialog(
            title = if (isUrdu) "بل حذف کریں" else "Delete Bill",
            itemSummary = "${bill.title} • ${MoneyFormat.format(bill.amountMinor, currency)}",
            isUrdu = isUrdu,
            minLength = 4,
            confirmButtonTag = "bill_confirm_delete_button",
            onConfirm = { _ ->
                onDeleteBill(bill.id)
                deletingBill = null
            },
            onDismiss = { deletingBill = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun InstallmentsSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddInstallment: (String, Long, Long, Long, Int, Long, Long) -> Unit,
    onUpdateInstallment: (InstallmentEntity) -> Unit,
    onDeleteInstallment: (Long) -> Unit,
    onPayInstallment: (Long, Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val pStr = strings.personalUpgrade
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var showAddOrEdit by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<InstallmentEntity?>(null) }
    var payingItem by remember { mutableStateOf<InstallmentEntity?>(null) }
    var deletingItem by remember { mutableStateOf<InstallmentEntity?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.installmentsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(
            onClick = {
                editingItem = null
                showAddOrEdit = true
            },
            modifier = Modifier.testTag("add_installment_button")
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addInstallment)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.installments.distinctBy { it.id }, key = { "inst_${it.id}" }) { item ->
            val progress = if (item.totalInstallments > 0) item.paidInstallments.toFloat() / item.totalInstallments else 0f
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${item.paidInstallments}/${item.totalInstallments} • ${DateFormatUtil.formatDate(item.nextPaymentDateMillis, isUrdu)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                editingItem = item
                                showAddOrEdit = true
                            },
                            modifier = Modifier.testTag("installment_edit_${item.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = pStr.editInstallment, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { deletingItem = item },
                            modifier = Modifier.testTag("installment_delete_${item.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = pStr.deleteInstallment, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)))
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(MoneyFormat.format(item.monthlyInstallmentMinor, currency), style = MaterialTheme.typography.bodySmall)
                        if (item.paidInstallments < item.totalInstallments && activeAccounts.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    if (activeAccounts.size == 1) {
                                        onPayInstallment(item.id, activeAccounts.first().id)
                                    } else {
                                        payingItem = item
                                    }
                                },
                                modifier = Modifier.testTag("installment_pay_${item.id}")
                            ) {
                                Text(strings.payInstallment)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddOrEdit) {
        val existing = editingItem
        var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
        var totalText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.totalPurchaseMinor) }.orEmpty())
        }
        var downText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.downPaymentMinor) } ?: "0")
        }
        var monthlyText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.monthlyInstallmentMinor) }.orEmpty())
        }
        var monthsText by remember(existing?.id) { mutableStateOf(existing?.totalInstallments?.toString() ?: "12") }
        var accId by remember(existing?.id) { mutableLongStateOf(existing?.accountId ?: defaultAccId) }
        var nextDateMillis by remember(existing?.id) {
            mutableLongStateOf(existing?.nextPaymentDateMillis ?: System.currentTimeMillis())
        }
        var showNextDatePicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showAddOrEdit = false
                editingItem = null
            },
            title = { Text(if (existing == null) strings.addInstallment else pStr.editInstallment) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(pStr.itemNameLabel) }, singleLine = true)
                    OutlinedTextField(value = totalText, onValueChange = { totalText = it }, label = { Text(pStr.purchasePriceLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (existing == null) {
                        OutlinedTextField(value = downText, onValueChange = { downText = it }, label = { Text(pStr.downPaymentLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                    OutlinedTextField(value = monthlyText, onValueChange = { monthlyText = it }, label = { Text(pStr.monthlyInstallmentLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = monthsText, onValueChange = { monthsText = it }, label = { Text(pStr.totalMonthsLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedButton(
                        onClick = { showNextDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${pStr.nextDateLabel}: ${DateFormatUtil.formatDate(nextDateMillis, isUrdu)}")
                    }
                    if (activeAccounts.isNotEmpty()) {
                        Text(strings.accountLabel, style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeAccounts.forEach { acc ->
                                FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tot = MoneyFormat.parseToMinor(totalText) ?: 0L
                    val down = MoneyFormat.parseToMinor(downText) ?: 0L
                    val mon = MoneyFormat.parseToMinor(monthlyText) ?: 0L
                    val count = monthsText.toIntOrNull() ?: 12
                    if (title.isNotBlank() && mon > 0L && count > 0 && accId > 0L) {
                        if (existing == null) {
                            onAddInstallment(title, tot, down, mon, count, nextDateMillis, accId)
                        } else {
                            onUpdateInstallment(
                                existing.copy(
                                    title = title.trim(),
                                    totalPurchaseMinor = tot,
                                    monthlyInstallmentMinor = mon,
                                    totalInstallments = count.coerceAtLeast(existing.paidInstallments),
                                    nextPaymentDateMillis = nextDateMillis,
                                    accountId = accId
                                )
                            )
                        }
                        showAddOrEdit = false
                        editingItem = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddOrEdit = false
                    editingItem = null
                }) { Text(strings.cancel) }
            }
        )

        if (showNextDatePicker) {
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = nextDateMillis)
            DatePickerDialog(
                onDismissRequest = { showNextDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        nextDateMillis = pickerState.selectedDateMillis ?: nextDateMillis
                        showNextDatePicker = false
                    }) { Text(strings.save) }
                },
                dismissButton = {
                    TextButton(onClick = { showNextDatePicker = false }) { Text(strings.cancel) }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    payingItem?.let { item ->
        ChooseAccountDialog(
            title = "${pStr.choosePaymentAccount} • ${item.title}",
            accounts = activeAccounts,
            defaultAccountId = item.accountId.takeIf { id -> activeAccounts.any { it.id == id } } ?: defaultAccId,
            onConfirm = { accId ->
                onPayInstallment(item.id, accId)
                payingItem = null
            },
            onDismiss = { payingItem = null }
        )
    }

    deletingItem?.let { item ->
        MandatoryDeleteReasonDialog(
            title = pStr.deleteInstallment,
            itemSummary = "${item.title} • ${MoneyFormat.format(item.monthlyInstallmentMinor, currency)}",
            isUrdu = isUrdu,
            minLength = 4,
            confirmButtonTag = "installment_confirm_delete_button",
            onConfirm = { _ ->
                onDeleteInstallment(item.id)
                deletingItem = null
            },
            onDismiss = { deletingItem = null },
        )
    }
}

@Composable
private fun CommitteesSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddCommittee: (String, Long, Int, Int, String) -> Unit,
    onUpdateCommittee: (CommitteeEntity) -> Unit,
    onDeleteCommittee: (Long) -> Unit,
    onPayCommitteeMonth: (Long, Long) -> Unit,
    onReceiveCommitteePayout: (Long, Long) -> Unit,
) {
    val strings = LocalAppStrings.current
    val pStr = strings.personalUpgrade
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var showAddOrEdit by remember { mutableStateOf(false) }
    var editingCommittee by remember { mutableStateOf<CommitteeEntity?>(null) }
    var payActionTarget by remember { mutableStateOf<Pair<CommitteeEntity, Boolean>?>(null) } // Boolean = isPayout
    var deletingCommittee by remember { mutableStateOf<CommitteeEntity?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.committeesTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        FilledTonalButton(
            onClick = {
                editingCommittee = null
                showAddOrEdit = true
            },
            modifier = Modifier.testTag("add_committee_button")
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(4.dp))
            Text(strings.addCommittee)
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.committees.distinctBy { it.id }, key = { "comm_${it.id}" }) { c ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${c.name} • #${c.receivingTurn}/${c.totalMembers}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${pStr.poolShort}: ${MoneyFormat.format(c.totalAmountMinor, currency)} • ${pStr.paidLabel} ${c.paidMonths}/${c.totalMembers}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(
                            onClick = {
                                editingCommittee = c
                                showAddOrEdit = true
                            },
                            modifier = Modifier.testTag("committee_edit_${c.id}")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = pStr.editCommittee, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(
                            onClick = { deletingCommittee = c },
                            modifier = Modifier.testTag("committee_delete_${c.id}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = pStr.deleteCommittee, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (c.paidMonths < c.totalMembers && activeAccounts.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    if (activeAccounts.size == 1) {
                                        onPayCommitteeMonth(c.id, activeAccounts.first().id)
                                    } else {
                                        payActionTarget = c to false
                                    }
                                },
                                modifier = Modifier.testTag("committee_pay_${c.id}")
                            ) { Text(strings.payMonth) }
                        }
                        if (!c.hasReceivedPayout && activeAccounts.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    if (activeAccounts.size == 1) {
                                        onReceiveCommitteePayout(c.id, activeAccounts.first().id)
                                    } else {
                                        payActionTarget = c to true
                                    }
                                },
                                modifier = Modifier.testTag("committee_payout_${c.id}")
                            ) { Text(strings.receivePayout) }
                        }
                    }
                }
            }
        }
    }

    if (showAddOrEdit) {
        val existing = editingCommittee
        var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
        var monthlyText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.monthlyContributionMinor) }.orEmpty())
        }
        var membersText by remember(existing?.id) { mutableStateOf(existing?.totalMembers?.toString() ?: "10") }
        var turnText by remember(existing?.id) { mutableStateOf(existing?.receivingTurn?.toString() ?: "1") }
        var membersList by remember(existing?.id) { mutableStateOf(existing?.membersSummary.orEmpty()) }
        AlertDialog(
            onDismissRequest = {
                showAddOrEdit = false
                editingCommittee = null
            },
            title = { Text(if (existing == null) strings.addCommittee else pStr.editCommittee) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(pStr.committeeNameLabel) }, singleLine = true)
                    OutlinedTextField(value = monthlyText, onValueChange = { monthlyText = it }, label = { Text(pStr.monthlyContributionLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = membersText, onValueChange = { membersText = it }, label = { Text(pStr.totalMembersLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = turnText, onValueChange = { turnText = it }, label = { Text(pStr.receivingTurnLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = membersList, onValueChange = { membersList = it }, label = { Text(pStr.membersListOptionalLabel) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val mon = MoneyFormat.parseToMinor(monthlyText) ?: 0L
                    val cnt = membersText.toIntOrNull() ?: 10
                    val turn = turnText.toIntOrNull() ?: 1
                    if (name.isNotBlank() && mon > 0L && cnt > 1) {
                        if (existing == null) {
                            onAddCommittee(name, mon, cnt, turn, membersList)
                        } else {
                            val clampedMembers = cnt.coerceAtLeast(existing.paidMonths.coerceAtLeast(2))
                            onUpdateCommittee(
                                existing.copy(
                                    name = name.trim(),
                                    monthlyContributionMinor = mon,
                                    totalMembers = clampedMembers,
                                    totalAmountMinor = mon * clampedMembers,
                                    receivingTurn = turn.coerceIn(1, clampedMembers),
                                    membersSummary = membersList.trim()
                                )
                            )
                        }
                        showAddOrEdit = false
                        editingCommittee = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddOrEdit = false
                    editingCommittee = null
                }) { Text(strings.cancel) }
            }
        )
    }

    payActionTarget?.let { (committee, isPayout) ->
        ChooseAccountDialog(
            title = "${if (isPayout) strings.receivePayout else strings.payMonth} • ${committee.name}",
            accounts = activeAccounts,
            defaultAccountId = defaultAccId,
            onConfirm = { accId ->
                if (isPayout) {
                    onReceiveCommitteePayout(committee.id, accId)
                } else {
                    onPayCommitteeMonth(committee.id, accId)
                }
                payActionTarget = null
            },
            onDismiss = { payActionTarget = null }
        )
    }

    deletingCommittee?.let { c ->
        MandatoryDeleteReasonDialog(
            title = pStr.deleteCommittee,
            itemSummary = "${c.name} • ${MoneyFormat.format(c.totalAmountMinor, currency)}",
            isUrdu = isUrdu,
            minLength = 4,
            confirmButtonTag = "committee_confirm_delete_button",
            onConfirm = { _ ->
                onDeleteCommittee(c.id)
                deletingCommittee = null
            },
            onDismiss = { deletingCommittee = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun RecurringSection(
    state: FinanceUiState,
    defaultAccId: Long,
    onAddRecurring: (String, TransactionType, Long, Long, Long, Long?, RecurrenceFrequency) -> Unit,
    onAddRecurringWithDate: ((String, TransactionType, Long, Long, Long, Long?, RecurrenceFrequency, Long) -> Unit)?,
    onUpdateRecurring: (RecurringRuleEntity) -> Unit,
    onSetRecurringActive: (Long, Boolean) -> Unit,
    onDeleteRecurring: (Long) -> Unit,
    onRunDueRecurring: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val pStr = strings.personalUpgrade
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var showAddOrEdit by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<RecurringRuleEntity?>(null) }
    var deletingRule by remember { mutableStateOf<RecurringRuleEntity?>(null) }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(strings.recurringTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onRunDueRecurring) { Text(strings.runDueNow) }
            FilledTonalButton(
                onClick = {
                    editingRule = null
                    showAddOrEdit = true
                },
                modifier = Modifier.testTag("add_recurring_button")
            ) { Icon(Icons.Filled.Add, null) }
        }
    }
    Spacer(Modifier.height(12.dp))
    LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(state.recurringRules.distinctBy { it.id }, key = { "rec_${it.id}" }) { r ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${MoneyFormat.format(r.amountMinor, currency)} • ${frequencyLabel(r.frequency, pStr)} • ${DateFormatUtil.formatDate(r.nextRunMillis, isUrdu)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            if (r.isActive) pStr.activeStatus else pStr.pausedStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (r.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = r.isActive,
                        onCheckedChange = { onSetRecurringActive(r.id, it) },
                        modifier = Modifier.testTag("recurring_toggle_${r.id}")
                    )
                    IconButton(
                        onClick = {
                            editingRule = r
                            showAddOrEdit = true
                        },
                        modifier = Modifier.testTag("recurring_edit_${r.id}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = pStr.editRecurring, tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { deletingRule = r },
                        modifier = Modifier.testTag("recurring_delete_${r.id}")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = strings.deleteTransaction)
                    }
                }
            }
        }
    }

    if (showAddOrEdit) {
        val existing = editingRule
        var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
        var amtText by remember(existing?.id) {
            mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.amountMinor) }.orEmpty())
        }
        var type by remember(existing?.id) { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
        var freq by remember(existing?.id) { mutableStateOf(existing?.frequency ?: RecurrenceFrequency.MONTHLY) }
        var accId by remember(existing?.id) { mutableLongStateOf(existing?.accountId ?: defaultAccId) }
        val filteredCats = state.categories.filter {
            it.type == if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        }
        var catId by remember(existing?.id, type) {
            mutableLongStateOf(
                existing?.categoryId?.takeIf { id -> filteredCats.any { it.id == id } }
                    ?: filteredCats.firstOrNull()?.id
                    ?: 101L
            )
        }
        var nextRunMillis by remember(existing?.id) {
            mutableLongStateOf(existing?.nextRunMillis ?: System.currentTimeMillis())
        }
        var showDatePicker by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                showAddOrEdit = false
                editingRule = null
            },
            title = { Text(if (existing == null) strings.addRecurring else pStr.editRecurring) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = type == TransactionType.INCOME, onClick = { type = TransactionType.INCOME }, label = { Text(strings.moneyIn) })
                        FilterChip(selected = type == TransactionType.EXPENSE, onClick = { type = TransactionType.EXPENSE }, label = { Text(strings.moneyOut) })
                    }
                    Text(pStr.frequencyLabel, style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecurrenceFrequency.entries.forEach { f ->
                            FilterChip(selected = freq == f, onClick = { freq = f }, label = { Text(frequencyLabel(f, pStr)) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(pStr.titleLabel) }, singleLine = true)
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("${pStr.firstRunDateLabel}: ${DateFormatUtil.formatDate(nextRunMillis, isUrdu)}")
                    }
                    if (activeAccounts.isNotEmpty()) {
                        Text(strings.accountLabel, style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            activeAccounts.forEach { acc ->
                                FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                            }
                        }
                    }
                    if (filteredCats.isNotEmpty()) {
                        Text(strings.categoryLabel, style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            filteredCats.forEach { cat ->
                                val label = if (isUrdu) cat.nameUrdu else cat.name
                                FilterChip(selected = catId == cat.id, onClick = { catId = cat.id }, label = { Text(label) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amtText)
                    if (title.isNotBlank() && amt != null && amt > 0L && accId > 0L) {
                        if (existing == null) {
                            if (onAddRecurringWithDate != null) {
                                onAddRecurringWithDate(title, type, amt, accId, catId, null, freq, nextRunMillis)
                            } else {
                                onAddRecurring(title, type, amt, accId, catId, null, freq)
                            }
                        } else {
                            onUpdateRecurring(
                                existing.copy(
                                    title = title.trim(),
                                    type = type,
                                    amountMinor = amt,
                                    accountId = accId,
                                    categoryId = catId,
                                    frequency = freq,
                                    nextRunMillis = nextRunMillis
                                )
                            )
                        }
                        showAddOrEdit = false
                        editingRule = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddOrEdit = false
                    editingRule = null
                }) { Text(strings.cancel) }
            }
        )

        if (showDatePicker) {
            val pickerState = rememberDatePickerState(initialSelectedDateMillis = nextRunMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        nextRunMillis = pickerState.selectedDateMillis ?: nextRunMillis
                        showDatePicker = false
                    }) { Text(strings.save) }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
                }
            ) {
                DatePicker(state = pickerState)
            }
        }
    }

    deletingRule?.let { r ->
        MandatoryDeleteReasonDialog(
            title = if (isUrdu) "بار بار انٹری حذف کریں" else "Delete Recurring Rule",
            itemSummary = "${r.title} • ${MoneyFormat.format(r.amountMinor, currency)}",
            isUrdu = isUrdu,
            minLength = 4,
            confirmButtonTag = "recurring_confirm_delete_button",
            onConfirm = { _ ->
                onDeleteRecurring(r.id)
                deletingRule = null
            },
            onDismiss = { deletingRule = null },
        )
    }
}

@Composable
private fun UniversalSearchSection(
    state: FinanceUiState,
    isUrdu: Boolean,
    currency: String,
    incomeColor: Color,
    expenseColor: Color,
    onOpenReceipt: (TransactionEntity) -> Unit,
) {
    val strings = LocalAppStrings.current
    val pStr = strings.personalUpgrade
    var q by remember { mutableStateOf("") }
    val term = q.trim().lowercase()

    OutlinedTextField(
        value = q,
        onValueChange = { q = it },
        label = { Text(strings.searchHint) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("universal_search_input")
    )
    Spacer(Modifier.height(10.dp))

    if (term.isBlank()) {
        Text(
            text = pStr.searchEmptyHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
    }

    val txHits = remember(term, state.transactions) {
        if (term.isBlank()) state.transactions.take(6)
        else state.transactions.filter {
            it.note.lowercase().contains(term) || it.reference.lowercase().contains(term)
        }
    }
    val billHits = remember(term, state.bills) {
        if (term.isBlank()) emptyList() else state.bills.filter { it.title.lowercase().contains(term) || it.billType.lowercase().contains(term) }
    }
    val loanHits = remember(term, state.loans) {
        if (term.isBlank()) emptyList() else state.loans.filter { it.personName.lowercase().contains(term) || it.note.lowercase().contains(term) }
    }
    val memberHits = remember(term, state.members) {
        if (term.isBlank()) emptyList() else state.members.filter { it.name.lowercase().contains(term) || it.relationship.lowercase().contains(term) }
    }
    val goalHits = remember(term, state.goals) {
        if (term.isBlank()) emptyList() else state.goals.filter { it.name.lowercase().contains(term) }
    }
    val installmentHits = remember(term, state.installments) {
        if (term.isBlank()) emptyList() else state.installments.filter { it.title.lowercase().contains(term) }
    }
    val committeeHits = remember(term, state.committees) {
        if (term.isBlank()) emptyList() else state.committees.filter { it.name.lowercase().contains(term) }
    }
    val recurringHits = remember(term, state.recurringRules) {
        if (term.isBlank()) emptyList() else state.recurringRules.filter { it.title.lowercase().contains(term) }
    }
    val accountHits = remember(term, state.accounts) {
        if (term.isBlank()) emptyList() else state.accounts.filter { it.name.lowercase().contains(term) || it.bankName.lowercase().contains(term) }
    }
    val categoryHits = remember(term, state.categories) {
        if (term.isBlank()) emptyList() else state.categories.filter { it.name.lowercase().contains(term) || it.nameUrdu.lowercase().contains(term) }
    }

    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(txHits, key = { "tx_${it.id}" }) { tx ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenReceipt(tx) }
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${tx.note.ifBlank { tx.type.name }} (${DateFormatUtil.formatDate(tx.timestamp, isUrdu)})",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                AmountText(
                    amountMinor = tx.amountMinor,
                    currencyCode = currency,
                    color = if (tx.type == TransactionType.INCOME) incomeColor else expenseColor
                )
            }
        }
        items(accountHits, key = { "acc_${it.id}" }) { acc ->
            val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
            Text("${pStr.searchSectionAccounts}: ${acc.name} (${MoneyFormat.format(bal, currency)})", style = MaterialTheme.typography.bodySmall)
        }
        items(categoryHits, key = { "cat_${it.id}" }) { cat ->
            val name = if (isUrdu) cat.nameUrdu else cat.name
            Text("${pStr.searchSectionCategories}: $name", style = MaterialTheme.typography.bodySmall)
        }
        items(billHits, key = { "bill_${it.id}" }) { b ->
            Text("${strings.billsTitle}: ${b.title} (${MoneyFormat.format(b.amountMinor, currency)})", style = MaterialTheme.typography.bodySmall)
        }
        items(loanHits, key = { "loan_${it.id}" }) { l ->
            Text("${strings.loansTitle}: ${l.personName} (${MoneyFormat.format(l.principalMinor - l.paidMinor, currency)})", style = MaterialTheme.typography.bodySmall)
        }
        items(memberHits, key = { "mem_${it.id}" }) { m ->
            Text("${strings.familyMembersTitle}: ${m.name} (${m.relationship})", style = MaterialTheme.typography.bodySmall)
        }
        items(goalHits, key = { "goal_${it.id}" }) { g ->
            Text("${strings.savingsGoalsTitle}: ${g.name} (${MoneyFormat.format(g.currentMinor, currency)} / ${MoneyFormat.format(g.targetMinor, currency)})", style = MaterialTheme.typography.bodySmall)
        }
        items(installmentHits, key = { "inst_${it.id}" }) { inst ->
            Text("${strings.installmentsTitle}: ${inst.title} (${inst.paidInstallments}/${inst.totalInstallments})", style = MaterialTheme.typography.bodySmall)
        }
        items(committeeHits, key = { "comm_${it.id}" }) { c ->
            Text("${strings.committeesTitle}: ${c.name} (${c.paidMonths}/${c.totalMembers})", style = MaterialTheme.typography.bodySmall)
        }
        items(recurringHits, key = { "rec_${it.id}" }) { r ->
            Text("${strings.recurringTitle}: ${r.title} (${MoneyFormat.format(r.amountMinor, currency)})", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChooseAccountDialog(
    title: String,
    accounts: List<AccountEntity>,
    defaultAccountId: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    var selectedAccId by remember { mutableLongStateOf(defaultAccountId.takeIf { id -> accounts.any { it.id == id } } ?: (accounts.firstOrNull()?.id ?: 0L)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                accounts.forEach { acc ->
                    FilterChip(
                        selected = selectedAccId == acc.id,
                        onClick = { selectedAccId = acc.id },
                        label = { Text(acc.name) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (selectedAccId > 0L) onConfirm(selectedAccId) },
                enabled = selectedAccId > 0L
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

private fun billTypeLabel(raw: String, pStr: PersonalUpgradeStrings): String = when (raw.lowercase()) {
    "electricity" -> pStr.billTypeElectricity
    "gas" -> pStr.billTypeGas
    "water" -> pStr.billTypeWater
    "internet" -> pStr.billTypeInternet
    "mobile" -> pStr.billTypeMobile
    "rent" -> pStr.billTypeRent
    "school" -> pStr.billTypeSchool
    else -> raw
}

private fun frequencyLabel(freq: RecurrenceFrequency, pStr: PersonalUpgradeStrings): String = when (freq) {
    RecurrenceFrequency.DAILY -> pStr.freqDaily
    RecurrenceFrequency.WEEKLY -> pStr.freqWeekly
    RecurrenceFrequency.MONTHLY -> pStr.freqMonthly
    RecurrenceFrequency.YEARLY -> pStr.freqYearly
}
