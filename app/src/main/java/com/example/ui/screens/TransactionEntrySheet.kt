package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.business.ui.components.FullScreenReceiptDialog
import com.example.business.ui.components.ReceiptAttachmentSection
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
import com.example.ui.components.AadiGlassBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.components.MandatoryDeleteReasonDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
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
    initialCategoryId: Long? = null,
    onDelete: ((TransactionEntity) -> Unit)? = null,
    onDeleteWithReason: ((TransactionEntity, String) -> Unit)? = null,
    transactions: List<TransactionEntity> = emptyList(),
    splitsByTxId: Map<Long, List<TransactionSplitEntity>> = emptyMap(),
    onUpdateCustomCategory: ((CategoryEntity, String) -> Unit)? = null,
    onDeleteCustomCategory: ((Long) -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val glassStr = strings.redesign.glass
    val fin = LocalFinanceColors.current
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
    var selectedCategoryId by remember(txType, initialCategoryId) {
        mutableStateOf(
            editingTransaction?.categoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
                ?: initialCategoryId?.takeIf { id -> filteredCategories.any { it.id == id } }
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
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showManageCategoriesDialog by remember { mutableStateOf(false) }
    var renamingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var renameCatText by remember { mutableStateOf("") }
    var fullScreenReceiptUri by remember { mutableStateOf<String?>(null) }
    var customCatName by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AadiGlassBackground {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = if (editingTransaction != null) strings.editTransaction else strings.addTransaction,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("tx_entry_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back
                            )
                        }
                    },
                    actions = {
                        if (editingTransaction != null && onOpenReceipt != null) {
                            IconButton(
                                onClick = { onOpenReceipt(editingTransaction) },
                                modifier = Modifier.testTag("entry_pdf_receipt_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = strings.pdfReceipt,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (editingTransaction != null && (onDeleteWithReason != null || onDelete != null)) {
                            IconButton(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier.testTag("tx_entry_header_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = strings.redesign.deleteEntryButton,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = fin.glassSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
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
                            color = fin.softBlue,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, fin.glassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isUrdu) typeUr else typeEn,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    // Prominent Glass Amount Card
                    GlassCard(cornerRadius = 22.dp, contentPadding = 16.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it; errorMessage = null },
                                label = { Text("${strings.amountLabel} ($currencyCode)") },
                                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().testTag("tx_amount_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(500, 1000, 5000).forEach { quick ->
                                    GlassPillChip(
                                        label = "+$quick",
                                        selected = false,
                                        onClick = {
                                            val cur = amountText.toDoubleOrNull() ?: 0.0
                                            amountText = (cur.toLong() + quick).toString()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Account selector with available balances
                    val selectedAccObj = activeAccounts.firstOrNull { it.id == selectedAccountId }
                    val selectedAccBal = accountBalances[selectedAccountId] ?: (selectedAccObj?.openingBalanceMinor ?: 0L)
                    val parsedAmountMinor = MoneyFormat.parseToMinor(amountText) ?: 0L
                    val parsedFeeMinor = MoneyFormat.parseToMinor(transferFeeText) ?: 0L

                    GlassCard(cornerRadius = 20.dp, secondary = true, contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (txType == TransactionType.TRANSFER) strings.fromAccountLabel else strings.accountLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (selectedAccObj != null) {
                                    Text(
                                        text = "${glassStr.availableShort} ${MoneyFormat.format(selectedAccBal, currencyCode)}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (selectedAccBal < 0L) fin.expense else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("tx_selected_account_balance")
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeAccounts.forEach { acc ->
                                    val bal = accountBalances[acc.id] ?: acc.openingBalanceMinor
                                    EntryAccountBalanceCard(
                                        account = acc,
                                        balanceText = "${glassStr.availableShort} ${MoneyFormat.format(bal, currencyCode)}",
                                        isNegative = bal < 0L,
                                        selected = selectedAccountId == acc.id,
                                        isUrdu = isUrdu,
                                        onClick = {
                                            selectedAccountId = acc.id
                                            if (txType == TransactionType.TRANSFER && selectedToAccountId == acc.id) {
                                                selectedToAccountId = activeAccounts.firstOrNull { it.id != acc.id }?.id ?: acc.id
                                            }
                                            errorMessage = null
                                        },
                                        balanceTag = "tx_account_balance_${acc.id}",
                                        modifier = Modifier.testTag("tx_account_card_${acc.id}")
                                    )
                                }
                            }
                            if (parsedAmountMinor > 0L && selectedAccObj != null && txType != TransactionType.BALANCE_ADJUSTMENT) {
                                val projectedBal = when (txType) {
                                    TransactionType.INCOME -> selectedAccBal + parsedAmountMinor
                                    TransactionType.EXPENSE -> selectedAccBal - parsedAmountMinor
                                    TransactionType.TRANSFER -> selectedAccBal - parsedAmountMinor - parsedFeeMinor
                                    else -> selectedAccBal
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (txType == TransactionType.INCOME) strings.updatedBalanceLabel else strings.remainingAfterTransfer,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = MoneyFormat.format(projectedBal, currencyCode),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (projectedBal < 0L) fin.expense else fin.income
                                    )
                                }
                            }
                        }
                    }

                    if (txType == TransactionType.TRANSFER) {
                        val toAccountObj = activeAccounts.firstOrNull { it.id == selectedToAccountId }
                        val priorTransferTxs = remember(transactions, selectedToAccountId, editingTransaction?.id) {
                            transactions.filter {
                                !it.isDeleted &&
                                    it.id != editingTransaction?.id &&
                                    it.type == TransactionType.TRANSFER &&
                                    it.toAccountId == selectedToAccountId
                            }
                        }
                        val priorTransferTotal = remember(priorTransferTxs) { priorTransferTxs.sumOf { it.amountMinor } }

                        GlassCard(cornerRadius = 20.dp, secondary = true, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = strings.toAccountLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    activeAccounts.forEach { acc ->
                                        val bal = accountBalances[acc.id] ?: acc.openingBalanceMinor
                                        EntryAccountBalanceCard(
                                            account = acc,
                                            balanceText = "${glassStr.availableShort} ${MoneyFormat.format(bal, currencyCode)}",
                                            isNegative = bal < 0L,
                                            selected = selectedToAccountId == acc.id,
                                            isUrdu = isUrdu,
                                            enabled = acc.id != selectedAccountId,
                                            onClick = {
                                                selectedToAccountId = acc.id
                                                errorMessage = null
                                            },
                                            balanceTag = "tx_to_account_balance_${acc.id}",
                                            modifier = Modifier.testTag("tx_to_account_card_${acc.id}")
                                        )
                                    }
                                }
                                if (toAccountObj != null) {
                                    RecipientPriorHighlightCard(
                                        title = "${glassStr.goingToLabel}: ${toAccountObj.name}",
                                        subtitle = if (priorTransferTxs.isEmpty()) {
                                            glassStr.firstTimeRecipientHint
                                        } else {
                                            "${priorTransferTxs.size} ${glassStr.entriesCountSuffix}"
                                        },
                                        amountLabel = glassStr.previouslySentLabel,
                                        amountValue = MoneyFormat.format(priorTransferTotal, currencyCode),
                                        modifier = Modifier.testTag("tx_recipient_prior_highlight")
                                    )
                                }
                                OutlinedTextField(
                                    value = transferFeeText,
                                    onValueChange = { transferFeeText = it },
                                    label = { Text(strings.transferFeeLabel) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else if (txType != TransactionType.BALANCE_ADJUSTMENT) {
                        GlassCard(cornerRadius = 20.dp, secondary = true, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.categoryLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val customCats = filteredCategories.filter { it.isCustom }
                                        if (customCats.isNotEmpty() && (onUpdateCustomCategory != null || onDeleteCustomCategory != null)) {
                                            IconButton(
                                                onClick = { showManageCategoriesDialog = true },
                                                modifier = Modifier.testTag("tx_manage_categories_button")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Tune,
                                                    contentDescription = strings.personalUpgrade.manageCategories,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        TextButton(
                                            onClick = { showCustomCategoryDialog = true },
                                            modifier = Modifier.testTag("tx_add_custom_category_button")
                                        ) {
                                            Text(strings.addCustomCategory)
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    filteredCategories.forEach { cat ->
                                        GlassPillChip(
                                            label = if (isUrdu) cat.nameUrdu else cat.name,
                                            selected = selectedCategoryId == cat.id,
                                            onClick = { selectedCategoryId = cat.id },
                                            modifier = Modifier.testTag("tx_category_chip_${cat.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GlassCard(cornerRadius = 20.dp, contentPadding = 14.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it; errorMessage = null },
                                label = { Text(strings.mandatoryNoteLabel) },
                                placeholder = {
                                    val selectedCat = filteredCategories.firstOrNull { it.id == selectedCategoryId }
                                    val fallbackLabel = selectedCat?.let { if (isUrdu) it.nameUrdu else it.name }
                                        ?: FinanceAnalytics.transactionTypeLabels(txType).let { if (isUrdu) it.second else it.first }
                                    Text(fallbackLabel)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().testTag("tx_note_input")
                            )

                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(DateFormatUtil.formatDate(timestamp, isUrdu), maxLines = 1)
                            }
                            ReceiptAttachmentSection(
                                receiptUri = receiptUri,
                                onReceiptChanged = { receiptUri = it },
                                onViewFullScreen = { uri -> fullScreenReceiptUri = uri },
                                isUrdu = isUrdu
                            )
                        }
                    }

                    if (txType != TransactionType.TRANSFER && members.isNotEmpty()) {
                        GlassCard(cornerRadius = 20.dp, secondary = true, contentPadding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                val total = MoneyFormat.parseToMinor(amountText) ?: 0L
                                                if (total > 0L && members.isNotEmpty()) {
                                                    val count = members.size.toLong()
                                                    val base = total / count
                                                    val rem = total % count
                                                    members.forEachIndexed { idx, member ->
                                                        val part = base + if (idx == 0) rem else 0L
                                                        splitAmounts[member.id] = MoneyFormat.minorToEditString(part)
                                                    }
                                                    errorMessage = null
                                                } else if (total <= 0L) {
                                                    errorMessage = strings.invalidAmountError
                                                }
                                            },
                                            modifier = Modifier.testTag("tx_split_equally_button")
                                        ) {
                                            Text(strings.personalUpgrade.splitEqually)
                                        }
                                    }
                                    members.forEach { m ->
                                        OutlinedTextField(
                                            value = splitAmounts[m.id] ?: "",
                                            onValueChange = { splitAmounts[m.id] = it; errorMessage = null },
                                            label = { Text("${m.name} ($currencyCode)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag("tx_split_input_${m.id}")
                                        )
                                    }
                                } else {
                                    Text(strings.familyMemberOptional, style = MaterialTheme.typography.labelLarge)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GlassPillChip(
                                            label = strings.filterAll,
                                            selected = selectedMemberId == null,
                                            onClick = { selectedMemberId = null }
                                        )
                                        members.forEach { m ->
                                            GlassPillChip(
                                                label = m.name,
                                                selected = selectedMemberId == m.id,
                                                onClick = { selectedMemberId = m.id },
                                                modifier = Modifier.testTag("tx_member_chip_${m.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Highlight banner showing destination / recipient & how much has gone there previously
                    if (txType == TransactionType.EXPENSE || txType == TransactionType.INCOME) {
                        val selectedMember = members.firstOrNull { it.id == selectedMemberId }
                        val selectedCat = filteredCategories.firstOrNull { it.id == selectedCategoryId }
                        val highlightSummary = remember(
                            txType,
                            selectedMember,
                            selectedCat,
                            selectedAccObj,
                            transactions,
                            splitsByTxId,
                            editingTransaction?.id,
                            isUrdu
                        ) {
                            when {
                                txType == TransactionType.EXPENSE && selectedMember != null -> {
                                    var total = 0L
                                    var count = 0
                                    transactions.forEach { tx ->
                                        if (!tx.isDeleted && tx.id != editingTransaction?.id && tx.type == TransactionType.EXPENSE) {
                                            val splits = splitsByTxId[tx.id].orEmpty()
                                            if (splits.isNotEmpty()) {
                                                val part = splits.filter { it.memberId == selectedMember.id }.sumOf { it.amountMinor }
                                                if (part > 0L) {
                                                    total += part
                                                    count++
                                                }
                                            } else if (tx.memberId == selectedMember.id) {
                                                total += tx.amountMinor
                                                count++
                                            }
                                        }
                                    }
                                    RecipientHighlightInfo(
                                        title = "${glassStr.goingToLabel}: ${selectedMember.name}",
                                        amountLabel = glassStr.previouslySentLabel,
                                        totalMinor = total,
                                        count = count
                                    )
                                }
                                txType == TransactionType.EXPENSE && selectedCat != null -> {
                                    val matching = transactions.filter {
                                        !it.isDeleted &&
                                            it.id != editingTransaction?.id &&
                                            it.type == TransactionType.EXPENSE &&
                                            it.categoryId == selectedCat.id
                                    }
                                    val catLabel = if (isUrdu) selectedCat.nameUrdu else selectedCat.name
                                    RecipientHighlightInfo(
                                        title = "${glassStr.goingToLabel}: $catLabel",
                                        amountLabel = glassStr.previouslySpentLabel,
                                        totalMinor = matching.sumOf { it.amountMinor },
                                        count = matching.size
                                    )
                                }
                                txType == TransactionType.INCOME && selectedMember != null -> {
                                    val matching = transactions.filter {
                                        !it.isDeleted &&
                                            it.id != editingTransaction?.id &&
                                            it.type == TransactionType.INCOME &&
                                            it.memberId == selectedMember.id
                                    }
                                    RecipientHighlightInfo(
                                        title = "${glassStr.depositingToLabel}: ${selectedAccObj?.name ?: ""} (${selectedMember.name})",
                                        amountLabel = glassStr.previouslyReceivedLabel,
                                        totalMinor = matching.sumOf { it.amountMinor },
                                        count = matching.size
                                    )
                                }
                                txType == TransactionType.INCOME && selectedAccObj != null -> {
                                    val matching = transactions.filter {
                                        !it.isDeleted &&
                                            it.id != editingTransaction?.id &&
                                            it.type == TransactionType.INCOME &&
                                            it.accountId == selectedAccObj.id
                                    }
                                    RecipientHighlightInfo(
                                        title = "${glassStr.depositingToLabel}: ${selectedAccObj.name}",
                                        amountLabel = glassStr.previouslyReceivedLabel,
                                        totalMinor = matching.sumOf { it.amountMinor },
                                        count = matching.size
                                    )
                                }
                                else -> null
                            }
                        }

                        highlightSummary?.let { info ->
                            RecipientPriorHighlightCard(
                                title = info.title,
                                subtitle = if (info.count == 0) {
                                    glassStr.firstTimeRecipientHint
                                } else {
                                    "${info.count} ${glassStr.entriesCountSuffix}"
                                },
                                amountLabel = info.amountLabel,
                                amountValue = MoneyFormat.format(info.totalMinor, currencyCode),
                                modifier = Modifier.testTag("tx_recipient_prior_highlight")
                            )
                        }
                    }

                    if (editingTransaction != null && onDelete != null) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("tx_delete_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.redesign.deleteEntryButton, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    errorMessage?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Bottom pinned Glass Save Bar
                Surface(
                    color = fin.glassSurface,
                    border = BorderStroke(1.dp, fin.glassBorder),
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = {
                                val amountMinor = MoneyFormat.parseToMinor(amountText)
                                if (amountMinor == null || amountMinor <= 0L) {
                                    errorMessage = strings.invalidAmountError
                                    return@Button
                                }
                                val selectedCat = filteredCategories.firstOrNull { it.id == selectedCategoryId }
                                val defaultNote = selectedCat?.let { if (isUrdu) it.nameUrdu else it.name }
                                    ?: FinanceAnalytics.transactionTypeLabels(txType).let { if (isUrdu) it.second else it.first }
                                val resolvedNote = note.trim().ifBlank { defaultNote }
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
                                    resolvedNote,
                                    timestamp,
                                    feeMinor,
                                    splits,
                                    receiptUri
                                )
                                onDismiss()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, fin.deepBlue))
                                )
                                .testTag("tx_save_button")
                        ) {
                            Text(
                                text = strings.save,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm && editingTransaction != null && (onDeleteWithReason != null || onDelete != null)) {
        val summaryText = "${editingTransaction.note.ifBlank { editingTransaction.type.name }} • ${MoneyFormat.format(editingTransaction.amountMinor, currencyCode)}"
        MandatoryDeleteReasonDialog(
            title = if (isUrdu) "لین دین حذف کریں" else "Delete Transaction",
            itemSummary = summaryText,
            isUrdu = isUrdu,
            minLength = 3,
            reasonInputTag = "tx_delete_reason_input",
            confirmButtonTag = "tx_delete_confirm_button",
            onConfirm = { reason ->
                showDeleteConfirm = false
                if (onDeleteWithReason != null) {
                    onDeleteWithReason(editingTransaction, reason)
                } else {
                    onDelete?.invoke(editingTransaction)
                }
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false },
        )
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

    if (showManageCategoriesDialog) {
        val customCats = filteredCategories.filter { it.isCustom }
        Dialog(
            onDismissRequest = { showManageCategoriesDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, fin.glassBorder),
                modifier = Modifier.fillMaxWidth().padding(24.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.personalUpgrade.manageCategories, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (customCats.isEmpty()) {
                        Text(strings.noTransactionsYet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        customCats.forEach { cat ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(cat.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                if (onUpdateCustomCategory != null) {
                                    IconButton(
                                        onClick = { renamingCategory = cat; renameCatText = cat.name },
                                        modifier = Modifier.testTag("edit_custom_cat_${cat.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.personalUpgrade.editCategory)
                                    }
                                }
                                if (onDeleteCustomCategory != null) {
                                    IconButton(
                                        onClick = {
                                            if (selectedCategoryId == cat.id) {
                                                selectedCategoryId = filteredCategories.firstOrNull { it.id != cat.id }?.id
                                            }
                                            onDeleteCustomCategory(cat.id)
                                        },
                                        modifier = Modifier.testTag("delete_custom_cat_${cat.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.DeleteOutline,
                                            contentDescription = strings.personalUpgrade.deleteCategory,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showManageCategoriesDialog = false }) { Text(strings.done) }
                    }
                }
            }
        }
    }

    renamingCategory?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingCategory = null },
            title = { Text(strings.personalUpgrade.editCategory) },
            text = {
                OutlinedTextField(
                    value = renameCatText,
                    onValueChange = { renameCatText = it },
                    label = { Text(strings.categoryLabel) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameCatText.isNotBlank()) {
                        onUpdateCustomCategory?.invoke(target, renameCatText.trim())
                    }
                    renamingCategory = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renamingCategory = null }) { Text(strings.cancel) }
            }
        )
    }

    fullScreenReceiptUri?.let { uri ->
        FullScreenReceiptDialog(
            receiptUri = uri,
            isUrdu = isUrdu,
            onDismiss = { fullScreenReceiptUri = null },
            onRemove = {
                receiptUri = null
                fullScreenReceiptUri = null
            }
        )
    }
}

private data class RecipientHighlightInfo(
    val title: String,
    val amountLabel: String,
    val totalMinor: Long,
    val count: Int,
)

@Composable
private fun EntryAccountBalanceCard(
    account: AccountEntity,
    balanceText: String,
    isNegative: Boolean,
    selected: Boolean,
    isUrdu: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    balanceTag: String,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> fin.glassSurface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else fin.glassBorder
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                text = account.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            Text(
                text = if (account.bankName.isNotBlank()) account.bankName else if (isUrdu) account.type.labelUr else account.type.labelEn,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = balanceText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    isNegative -> fin.expense
                    else -> MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.testTag(balanceTag)
            )
        }
    }
}

@Composable
private fun RecipientPriorHighlightCard(
    title: String,
    subtitle: String,
    amountLabel: String,
    amountValue: String,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = fin.softBlue,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = amountLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = amountValue,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
