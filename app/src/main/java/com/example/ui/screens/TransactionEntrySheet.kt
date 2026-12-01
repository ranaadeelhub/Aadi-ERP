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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSplitEntity
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceAnalytics
import com.example.data.repo.SplitInput
import com.example.i18n.LocalAppStrings
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEntrySheet(
    initialType: TransactionType,
    editingTransaction: TransactionEntity?,
    existingSplits: List<TransactionSplitEntity>,
    existingReceiptUri: String?,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    members: List<FamilyMemberEntity>,
    currencyCode: String,
    isUrdu: Boolean,
    onAddCustomCategory: (String, CategoryType) -> Unit,
    onSave: (
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long?,
        memberId: Long?,
        note: String,
        timestamp: Long,
        transferFeeMinor: Long,
        splits: List<SplitInput>,
        receiptUri: String?,
    ) -> Unit,
    onDismiss: () -> Unit,
    accountBalances: Map<Long, Long> = emptyMap(),
    onOpenReceipt: ((TransactionEntity) -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
    val isStandardType = remember(editingTransaction) {
        editingTransaction == null ||
            editingTransaction.type == TransactionType.INCOME ||
            editingTransaction.type == TransactionType.EXPENSE ||
            editingTransaction.type == TransactionType.TRANSFER
    }
    var txType by remember {
        mutableStateOf(editingTransaction?.type ?: initialType)
    }
    var amountText by remember {
        mutableStateOf(editingTransaction?.let { MoneyFormat.minorToEditString(it.amountMinor) } ?: "")
    }
    var selectedAccountId by remember {
        mutableLongStateOf(editingTransaction?.accountId ?: activeAccounts.firstOrNull()?.id ?: 0L)
    }
    var selectedToAccountId by remember {
        mutableLongStateOf(
            editingTransaction?.toAccountId
                ?: activeAccounts.firstOrNull { it.id != selectedAccountId }?.id
                ?: activeAccounts.firstOrNull()?.id
                ?: 0L
        )
    }
    var transferFeeText by remember {
        mutableStateOf(
            if (editingTransaction != null && editingTransaction.transferFeeMinor > 0L) {
                MoneyFormat.minorToEditString(editingTransaction.transferFeeMinor)
            } else ""
        )
    }

    val filteredCategories = remember(categories, txType) {
        val catType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { it.type == catType }
    }
    var selectedCategoryId by remember(txType) {
        mutableStateOf(
            editingTransaction?.categoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
                ?: filteredCategories.firstOrNull()?.id
        )
    }
    var selectedMemberId by remember { mutableStateOf(editingTransaction?.memberId) }
    var note by remember { mutableStateOf(editingTransaction?.note ?: "") }
    var timestamp by remember { mutableLongStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis()) }
    var splitEnabled by remember { mutableStateOf(existingSplits.isNotEmpty()) }
    val splitAmounts = remember {
        mutableStateMapOf<Long, String>().apply {
            existingSplits.forEach { put(it.memberId, MoneyFormat.minorToEditString(it.amountMinor)) }
        }
    }
    var receiptUri by remember { mutableStateOf(existingReceiptUri) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCustomCategoryDialog by remember { mutableStateOf(false) }
    var customCatName by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) receiptUri = uri.toString()
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction != null) strings.editTransaction else strings.addTransaction,
                    style = MaterialTheme.typography.headlineSmall
                )
                if (editingTransaction != null && onOpenReceipt != null) {
                    TextButton(
                        onClick = { onOpenReceipt(editingTransaction) },
                        modifier = Modifier.testTag("entry_pdf_receipt_button")
                    ) {
                        Icon(Icons.Filled.ReceiptLong, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pdfReceipt)
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (isStandardType) {
                val types = listOf(
                    TransactionType.INCOME to strings.moneyIn,
                    TransactionType.EXPENSE to strings.moneyOut,
                    TransactionType.TRANSFER to strings.transfer
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    types.forEachIndexed { idx, (typeVal, label) ->
                        SegmentedButton(
                            selected = txType == typeVal,
                            onClick = { txType = typeVal; errorMessage = null },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = types.size),
                            modifier = Modifier.testTag("tx_type_${typeVal.name}")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            } else {
                val (typeEn, typeUr) = FinanceAnalytics.transactionTypeLabels(txType)
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isUrdu) typeUr else typeEn,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it; errorMessage = null },
                label = { Text("${strings.amountLabel} ($currencyCode)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(500, 1000, 5000).forEach { quick ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            val cur = amountText.toDoubleOrNull() ?: 0.0
                            amountText = (cur.toLong() + quick).toString()
                        },
                        label = { Text("+$quick") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (txType == TransactionType.TRANSFER) strings.fromAccountLabel else strings.accountLabel,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                activeAccounts.forEach { acc ->
                    FilterChip(
                        selected = selectedAccountId == acc.id,
                        onClick = { selectedAccountId = acc.id },
                        label = { Text(acc.name) }
                    )
                }
            }

            if (txType == TransactionType.TRANSFER) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(strings.toAccountLabel, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeAccounts.forEach { acc ->
                        FilterChip(
                            selected = selectedToAccountId == acc.id,
                            onClick = { selectedToAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = transferFeeText,
                    onValueChange = { transferFeeText = it },
                    label = { Text(strings.transferFeeLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else if (txType != TransactionType.BALANCE_ADJUSTMENT) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { showCustomCategoryDialog = true }) {
                        Text(strings.addCustomCategory)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(if (isUrdu) cat.nameUrdu else cat.name) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it; errorMessage = null },
                label = { Text(strings.mandatoryNoteLabel) },
                modifier = Modifier.fillMaxWidth().testTag("tx_note_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.CalendarToday, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(DateFormatUtil.formatDate(timestamp, isUrdu), maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (receiptUri != null) strings.receiptAttached else strings.attachReceipt,
                        maxLines = 1
                    )
                }
            }

            if (txType != TransactionType.TRANSFER && members.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                if (txType == TransactionType.EXPENSE && members.size >= 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.splitExpenseToggle, style = MaterialTheme.typography.titleSmall)
                        Switch(checked = splitEnabled, onCheckedChange = { splitEnabled = it })
                    }
                }
                if (splitEnabled && txType == TransactionType.EXPENSE) {
                    Spacer(modifier = Modifier.height(6.dp))
                    members.forEach { m ->
                        OutlinedTextField(
                            value = splitAmounts[m.id] ?: "",
                            onValueChange = { splitAmounts[m.id] = it; errorMessage = null },
                            label = { Text("${m.name} ($currencyCode)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        )
                    }
                } else {
                    Text(strings.familyMemberOptional, style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedMemberId == null,
                            onClick = { selectedMemberId = null },
                            label = { Text(strings.filterAll) }
                        )
                        members.forEach { m ->
                            FilterChip(
                                selected = selectedMemberId == m.id,
                                onClick = { selectedMemberId = m.id },
                                label = { Text(m.name) },
                                leadingIcon = if (selectedMemberId == m.id) {
                                    { Icon(Icons.Filled.Check, null) }
                                } else null
                            )
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        val amountMinor = MoneyFormat.parseToMinor(amountText)
                        if (amountMinor == null || amountMinor <= 0L) {
                            errorMessage = strings.invalidAmountError
                            return@Button
                        }
                        if (note.isBlank()) {
                            errorMessage = strings.noteRequiredError
                            return@Button
                        }
                        if (txType == TransactionType.TRANSFER && selectedAccountId == selectedToAccountId) {
                            errorMessage = strings.sameAccountError
                            return@Button
                        }
                        val splits = if (splitEnabled && txType == TransactionType.EXPENSE) {
                            val list = members.mapNotNull { m ->
                                val part = MoneyFormat.parseToMinor(splitAmounts[m.id] ?: "") ?: 0L
                                if (part > 0L) SplitInput(m.id, part) else null
                            }
                            if (list.sumOf { it.amountMinor } != amountMinor) {
                                errorMessage = strings.splitMismatchError
                                return@Button
                            }
                            list
                        } else emptyList()

                        val feeMinor = MoneyFormat.parseToMinor(transferFeeText) ?: 0L
                        if (txType == TransactionType.TRANSFER && accountBalances.containsKey(selectedAccountId)) {
                            val currentBal = accountBalances[selectedAccountId] ?: 0L
                            val effectiveAvailable = if (editingTransaction != null &&
                                editingTransaction.type == TransactionType.TRANSFER &&
                                editingTransaction.accountId == selectedAccountId
                            ) {
                                currentBal + editingTransaction.amountMinor
                            } else {
                                currentBal
                            }
                            val required = if (editingTransaction == null) amountMinor + feeMinor else amountMinor
                            if (required > effectiveAvailable) {
                                errorMessage = strings.insufficientBalanceError
                                return@Button
                            }
                        }

                        onSave(
                            txType,
                            amountMinor,
                            selectedAccountId,
                            if (txType == TransactionType.TRANSFER) selectedToAccountId else null,
                            if (txType == TransactionType.TRANSFER || txType == TransactionType.BALANCE_ADJUSTMENT) null else selectedCategoryId,
                            if (txType == TransactionType.TRANSFER || splitEnabled) null else selectedMemberId,
                            note.trim(),
                            timestamp,
                            feeMinor,
                            splits,
                            receiptUri
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).testTag("tx_save_button")
                ) {
                    Text(strings.save)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { timestamp = it }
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

    if (showCustomCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCustomCategoryDialog = false },
            title = { Text(strings.addCustomCategory) },
            text = {
                OutlinedTextField(
                    value = customCatName,
                    onValueChange = { customCatName = it },
                    label = { Text(strings.categoryLabel) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (customCatName.isNotBlank()) {
                        val cType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                        onAddCustomCategory(customCatName.trim(), cType)
                        customCatName = ""
                    }
                    showCustomCategoryDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomCategoryDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}
