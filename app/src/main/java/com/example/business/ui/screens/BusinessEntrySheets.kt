package com.example.business.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.PurchaseEntity
import com.example.business.db.PurchaseItemEntity
import com.example.business.db.PurchaseUnit
import com.example.business.db.SaleEntity
import com.example.business.db.SaleItemEntity
import com.example.business.repo.PurchaseItemInput
import com.example.business.repo.SaleItemInput
import com.example.business.ui.BusinessUiState
import com.example.business.ui.components.ReceiptAttachmentSection
import com.example.business.ui.components.businessCategoryIcon
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import kotlin.math.roundToLong

private data class PurchaseItemDraft(
    val key: Int,
    val productName: String = "",
    val qtyStr: String = "1",
    val unit: PurchaseUnit = PurchaseUnit.PIECE,
    val priceStr: String = "",
) {
    val parsedQty: Double get() = qtyStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
    val parsedPriceMinor: Long get() = MoneyFormat.parseToMinor(priceStr) ?: 0L
    val lineTotalMinor: Long get() = (parsedQty * parsedPriceMinor.toDouble()).roundToLong()
    val isCompletelyBlank: Boolean get() = productName.isBlank() && priceStr.isBlank()
    val isComplete: Boolean get() = productName.isNotBlank() && parsedQty > 0.0 && parsedPriceMinor > 0L
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleEntrySheet(
    state: BusinessUiState,
    editingSale: SaleEntity? = null,
    editingItems: List<SaleItemEntity> = emptyList(),
    onViewReceipt: (String) -> Unit = {},
    onSave: (
        customerId: Long?,
        walkInName: String?,
        saleDateMillis: Long,
        invoiceNumber: String?,
        items: List<SaleItemInput>,
        discountMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
        editReason: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeCustomers = state.customers.filter { !it.isArchived }
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val isEditing = editingSale != null

    val initialDrafts = remember(editingSale?.id) {
        if (editingSale == null) {
            listOf(PurchaseItemDraft(key = 0))
        } else if (editingItems.isNotEmpty()) {
            editingItems.mapIndexed { idx, it ->
                val matchedUnit = PurchaseUnit.entries.firstOrNull { u -> u.labelEn.equals(it.unit, true) } ?: PurchaseUnit.PIECE
                PurchaseItemDraft(
                    key = idx,
                    productName = it.productName,
                    qtyStr = trimQtyForInput(it.quantity),
                    unit = matchedUnit,
                    priceStr = MoneyFormat.minorToEditString(it.unitPriceMinor),
                )
            }
        } else {
            listOf(
                PurchaseItemDraft(
                    key = 0,
                    productName = editingSale.description,
                    qtyStr = trimQtyForInput(editingSale.quantity.takeIf { it > 0.0 } ?: 1.0),
                    unit = PurchaseUnit.PIECE,
                    priceStr = MoneyFormat.minorToEditString(editingSale.unitPriceMinor),
                )
            )
        }
    }

    var nextKey by remember(editingSale?.id) { mutableIntStateOf(initialDrafts.size + 1) }
    var itemDrafts by remember(editingSale?.id) { mutableStateOf(initialDrafts) }

    var selectedCustomerId by remember(editingSale?.id) { mutableStateOf(editingSale?.customerId) }
    var walkInName by remember(editingSale?.id) {
        mutableStateOf(
            if (editingSale != null && editingSale.customerId == null) editingSale.customerNameSnapshot else ""
        )
    }
    var saleDateMillis by remember(editingSale?.id) { mutableLongStateOf(editingSale?.saleDateMillis ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var invoiceNo by remember(editingSale?.id) { mutableStateOf(editingSale?.invoiceNumber ?: "") }
    var discountStr by remember(editingSale?.id) {
        mutableStateOf(editingSale?.discountMinor?.takeIf { it > 0L }?.let { MoneyFormat.minorToEditString(it) } ?: "0")
    }
    var paidStr by remember(editingSale?.id) {
        mutableStateOf(editingSale?.paidMinor?.takeIf { it > 0L }?.let { MoneyFormat.minorToEditString(it) } ?: "")
    }
    var selectedAccountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var paymentMethod by remember(editingSale?.id) {
        mutableStateOf(editingSale?.paymentMethod ?: activeAccounts.firstOrNull()?.type?.labelEn ?: "Cash")
    }
    var receiptUri by remember(editingSale?.id) { mutableStateOf(editingSale?.receiptUri) }
    var note by remember(editingSale?.id) { mutableStateOf(editingSale?.note ?: "") }
    var editReason by remember(editingSale?.id) { mutableStateOf("") }

    fun updateRowsWithAutoAppend(updatedList: List<PurchaseItemDraft>) {
        val last = updatedList.lastOrNull()
        itemDrafts = if (last != null && last.isComplete) {
            updatedList + PurchaseItemDraft(key = nextKey++)
        } else {
            updatedList
        }
    }

    val validItems = itemDrafts.filter { it.isComplete }
    val hasIncompleteRow = itemDrafts.any { !it.isCompletelyBlank && !it.isComplete }
    val grossMinor = validItems.sumOf { it.lineTotalMinor }
    val discountMinor = (MoneyFormat.parseToMinor(discountStr) ?: 0L).coerceIn(0L, grossMinor)
    val totalMinor = (grossMinor - discountMinor).coerceAtLeast(0L)
    val paidMinor = if (paidStr.isBlank()) 0L else (MoneyFormat.parseToMinor(paidStr) ?: 0L).coerceIn(0L, totalMinor)
    val remainingMinor = (totalMinor - paidMinor).coerceAtLeast(0L)

    val canSave = validItems.isNotEmpty() &&
        !hasIncompleteRow &&
        totalMinor > 0L &&
        (!isEditing || editReason.trim().length >= 4)

    SheetDialogShell(
        title = if (isEditing) {
            if (isUrdu) "فروخت ترمیم • ${editingSale!!.invoiceNumber}" else "Edit Sale • ${editingSale!!.invoiceNumber}"
        } else {
            bStr.newSale
        },
        onDismiss = onDismiss
    ) {
        Text(bStr.selectCustomer, style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPillChip(
                label = bStr.walkInCustomer,
                selected = selectedCustomerId == null,
                onClick = { selectedCustomerId = null }
            )
            activeCustomers.forEach { c ->
                GlassPillChip(
                    label = c.name,
                    selected = selectedCustomerId == c.id,
                    onClick = { selectedCustomerId = c.id }
                )
            }
        }
        if (selectedCustomerId == null) {
            OutlinedTextField(
                value = walkInName,
                onValueChange = { walkInName = it },
                label = { Text(if (isUrdu) "${bStr.walkInCustomer} (اختیاری نام)" else "${bStr.walkInCustomer} (Optional Name)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = invoiceNo,
                onValueChange = { if (!isEditing) invoiceNo = it },
                enabled = !isEditing,
                label = { Text(if (isUrdu) "${bStr.invoiceNumber} (اختیاری)" else "${bStr.invoiceNumber} (Optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.heightIn(min = 56.dp)
            ) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = strings.dateLabel)
                Spacer(modifier = Modifier.width(6.dp))
                Text(DateFormatUtil.formatDate(saleDateMillis, isUrdu))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isUrdu) "فروخت آئٹمز (${validItems.size})" else "Products (${validItems.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = { itemDrafts = itemDrafts + PurchaseItemDraft(key = nextKey++) },
                modifier = Modifier.testTag("sale_add_item_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isUrdu) "آئٹم شامل کریں" else "Add Item")
            }
        }

        itemDrafts.forEachIndexed { index, row ->
            ProductLineRowCard(
                tagPrefix = "sale",
                index = index,
                row = row,
                canRemove = itemDrafts.size > 1,
                currency = currency,
                isUrdu = isUrdu,
                onUpdate = { updated ->
                    val nextList = itemDrafts.mapIndexed { i, existing -> if (i == index) updated else existing }
                    updateRowsWithAutoAppend(nextList)
                },
                onRemove = {
                    val nextList = itemDrafts.filterIndexed { i, _ -> i != index }
                    itemDrafts = nextList.ifEmpty { listOf(PurchaseItemDraft(key = nextKey++)) }
                }
            )
        }

        if (hasIncompleteRow) {
            Text(
                text = if (isUrdu) "ادھوری قطار کا نام، مقدار اور قیمت مکمل کریں یا حذف کریں۔" else "Complete product name, quantity, and price on started rows or remove unused row.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = discountStr,
                onValueChange = { discountStr = it },
                label = { Text(bStr.discount) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = paidStr,
                onValueChange = { paidStr = it },
                label = { Text(bStr.paidAmount) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("sale_paid_input")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${bStr.totalAmount}: ${MoneyFormat.format(totalMinor, currency)}",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("sale_total_text")
            )
            TextButton(onClick = { paidStr = MoneyFormat.minorToEditString(totalMinor) }) {
                Text(if (isUrdu) "مکمل ادا" else "Full Paid")
            }
        }
        Text(
            text = "${bStr.remainingBalance}: ${MoneyFormat.format(remainingMinor, currency)}",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
        )
        if (paidMinor > 0L && activeAccounts.isNotEmpty()) {
            Text(strings.accountLabel, style = MaterialTheme.typography.labelLarge)
            AccountChipsRow(
                accounts = activeAccounts,
                selectedId = selectedAccountId,
                balances = state.accountBalances,
                currency = currency,
                onSelect = {
                    selectedAccountId = it.id
                    paymentMethod = it.type.labelEn
                }
            )
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(if (isUrdu) "نوٹ (اختیاری)" else "Note (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        ReceiptAttachmentSection(
            receiptUri = receiptUri,
            onReceiptChanged = { receiptUri = it },
            onViewFullScreen = onViewReceipt,
            isUrdu = isUrdu
        )
        if (isEditing) {
            MandatoryReasonSection(
                reason = editReason,
                onReasonChanged = { editReason = it },
                title = if (isUrdu) "ترمیم کی وجہ (لازمی)" else "Edit Reason (Required)",
                quickReasons = if (isUrdu) {
                    listOf("فروخت کی غلط مقدار", "فروخت کی غلط قیمت", "کسٹمر / رعایت اپڈیٹ کی")
                } else {
                    listOf("Incorrect sale quantity", "Wrong sale price entered", "Updated discount / receipt")
                },
                testTag = "sale_edit_reason_input"
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = canSave,
                onClick = {
                    val mappedItems = validItems.map {
                        SaleItemInput(
                            productName = it.productName.trim(),
                            quantity = it.parsedQty,
                            unit = it.unit.labelEn,
                            unitPriceMinor = it.parsedPriceMinor,
                        )
                    }
                    onSave(
                        selectedCustomerId,
                        walkInName.takeIf { it.isNotBlank() },
                        saleDateMillis,
                        invoiceNo.takeIf { it.isNotBlank() },
                        mappedItems,
                        discountMinor,
                        paidMinor,
                        selectedAccountId,
                        paymentMethod,
                        receiptUri,
                        "",
                        note.trim(),
                        editReason.trim(),
                    )
                },
                modifier = Modifier.testTag("sale_save_button")
            ) { Text(strings.save) }
        }
    }

    if (showDatePicker) {
        SingleDatePickerModal(
            initialMillis = saleDateMillis,
            onPicked = { saleDateMillis = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun SaleReturnSheet(
    sale: SaleEntity,
    state: BusinessUiState,
    onSave: (returnDateMillis: Long, returnAmountMinor: Long, refundMinor: Long, accountId: Long?, reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val alreadyReturned = state.saleReturns.filter { it.saleId == sale.id }.sumOf { it.amountMinor }
    val maxReturnable = (sale.totalAmountMinor - alreadyReturned).coerceAtLeast(0L)

    var returnAmtStr by remember { mutableStateOf(MoneyFormat.minorToEditString(maxReturnable)) }
    var refundStr by remember { mutableStateOf("0") }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var reason by remember { mutableStateOf("") }

    val returnMinor = MoneyFormat.parseToMinor(returnAmtStr) ?: 0L
    val refundMinor = MoneyFormat.parseToMinor(refundStr) ?: 0L

    SheetDialogShell(title = "${bStr.salesReturn} • ${sale.invoiceNumber}", onDismiss = onDismiss) {
        Text(
            text = if (isUrdu) {
                "زیادہ سے زیادہ واپسی: ${MoneyFormat.format(maxReturnable, currency)}"
            } else {
                "Max Returnable: ${MoneyFormat.format(maxReturnable, currency)}"
            },
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
        )
        OutlinedTextField(
            value = returnAmtStr,
            onValueChange = { returnAmtStr = it },
            label = { Text(bStr.returnAmount) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = refundStr,
            onValueChange = { refundStr = it },
            label = { Text(bStr.cashRefundAmount) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (refundMinor > 0L && activeAccounts.isNotEmpty()) {
            AccountChipsRow(
                accounts = activeAccounts,
                selectedId = accountId,
                balances = state.accountBalances,
                currency = currency,
                onSelect = { accountId = it.id }
            )
        }
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text(strings.mandatoryNoteLabel) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = returnMinor in 1L..maxReturnable && refundMinor <= returnMinor && reason.isNotBlank() && (refundMinor == 0L || accountId != null),
                onClick = { onSave(System.currentTimeMillis(), returnMinor, refundMinor, accountId, reason) }
            ) { Text(strings.save) }
        }
    }
}

@Composable
fun CustomerPaymentSheet(
    state: BusinessUiState,
    initialCustomerId: Long? = null,
    initialSaleId: Long? = null,
    onSave: (customerId: Long, saleId: Long?, accountId: Long, amountMinor: Long, dateMillis: Long, method: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeCustomers = state.customers.filter { !it.isArchived }
    val activeAccounts = state.accounts.filter { !it.isArchived }

    var customerId by remember { mutableStateOf(initialCustomerId ?: activeCustomers.firstOrNull()?.id) }
    var saleId by remember { mutableStateOf(initialSaleId) }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var method by remember { mutableStateOf(activeAccounts.firstOrNull()?.type?.labelEn ?: "Cash") }
    val initialSale = state.sales.firstOrNull { it.id == initialSaleId }
    var amountStr by remember {
        mutableStateOf(
            initialSale?.let { MoneyFormat.minorToEditString((it.totalAmountMinor - it.paidMinor).coerceAtLeast(0L)) } ?: ""
        )
    }
    var note by remember { mutableStateOf("") }
    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L

    SheetDialogShell(title = bStr.receivePayment, onDismiss = onDismiss) {
        if (activeCustomers.isEmpty() || activeAccounts.isEmpty()) {
            Text(
                if (isUrdu) "پہلے کسٹمر شامل کریں۔" else "Please create a Customer first.",
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = onDismiss) { Text(strings.done) }
        } else {
            Text(bStr.selectCustomer, style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                activeCustomers.forEach { c ->
                    GlassPillChip(label = c.name, selected = customerId == c.id, onClick = { customerId = c.id; saleId = null })
                }
            }
            val custInvoices = state.sales.filter { !it.isVoided && it.customerId == customerId && it.totalAmountMinor > it.paidMinor }
            if (custInvoices.isNotEmpty()) {
                Text(if (isUrdu) "انوائس سے منسلک کریں (اختیاری)" else "Link to Invoice (Optional)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillChip(label = if (isUrdu) "کھاتے میں" else "On Account", selected = saleId == null, onClick = { saleId = null })
                    custInvoices.forEach { inv ->
                        val due = inv.totalAmountMinor - inv.paidMinor
                        GlassPillChip(
                            label = "${inv.invoiceNumber} (${MoneyFormat.minorToEditString(due)})",
                            selected = saleId == inv.id,
                            onClick = {
                                saleId = inv.id
                                amountStr = MoneyFormat.minorToEditString(due)
                            }
                        )
                    }
                }
            }
            Text(if (isUrdu) "وصولی کا کھاتہ" else "Deposit To Account", style = MaterialTheme.typography.labelLarge)
            AccountChipsRow(activeAccounts, accountId, state.accountBalances, currency) {
                accountId = it.id
                method = it.type.labelEn
            }
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text(strings.amountLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("customer_payment_amount")
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(if (isUrdu) "نوٹ / حوالہ" else "Note / Reference") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = customerId != null && accountId != null && amountMinor > 0L,
                    onClick = {
                        onSave(customerId!!, saleId, accountId!!, amountMinor, System.currentTimeMillis(), method, note)
                    },
                    modifier = Modifier.testTag("customer_payment_save")
                ) { Text(strings.save) }
            }
        }
    }
}

@Composable
fun PurchaseEntrySheet(
    state: BusinessUiState,
    editingPurchase: PurchaseEntity? = null,
    editingItems: List<PurchaseItemEntity> = emptyList(),
    onViewReceipt: (String) -> Unit = {},
    onSave: (
        supplierId: Long,
        purchaseDateMillis: Long,
        invoiceNo: String?,
        items: List<PurchaseItemInput>,
        additionalExpenseMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        method: String,
        receiptUri: String?,
        description: String,
        note: String,
        editReason: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeSuppliers = state.suppliers.filter { !it.isArchived }
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val isEditing = editingPurchase != null

    val initialDrafts = remember(editingPurchase?.id) {
        if (editingPurchase == null) {
            listOf(PurchaseItemDraft(key = 0))
        } else if (editingItems.isNotEmpty()) {
            editingItems.mapIndexed { idx, it ->
                val matchedUnit = PurchaseUnit.entries.firstOrNull { u -> u.labelEn.equals(it.unit, true) } ?: PurchaseUnit.PIECE
                PurchaseItemDraft(
                    key = idx,
                    productName = it.productName,
                    qtyStr = trimQtyForInput(it.quantity),
                    unit = matchedUnit,
                    priceStr = MoneyFormat.minorToEditString(it.unitPriceMinor),
                )
            }
        } else {
            listOf(
                PurchaseItemDraft(
                    key = 0,
                    productName = editingPurchase.description,
                    qtyStr = trimQtyForInput(editingPurchase.quantity.takeIf { it > 0.0 } ?: 1.0),
                    unit = PurchaseUnit.PIECE,
                    priceStr = MoneyFormat.minorToEditString(editingPurchase.unitCostMinor),
                )
            )
        }
    }

    var nextKey by remember(editingPurchase?.id) { mutableIntStateOf(initialDrafts.size + 1) }
    var itemDrafts by remember(editingPurchase?.id) { mutableStateOf(initialDrafts) }

    var supplierId by remember(editingPurchase?.id) {
        mutableStateOf(editingPurchase?.supplierId ?: activeSuppliers.firstOrNull()?.id)
    }
    var dateMillis by remember(editingPurchase?.id) {
        mutableLongStateOf(editingPurchase?.purchaseDateMillis ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var invoiceNo by remember(editingPurchase?.id) { mutableStateOf(editingPurchase?.invoiceNumber ?: "") }
    var extraExpStr by remember(editingPurchase?.id) {
        mutableStateOf(
            editingPurchase?.additionalExpenseMinor?.takeIf { it > 0L }?.let { MoneyFormat.minorToEditString(it) } ?: "0"
        )
    }
    var paidStr by remember(editingPurchase?.id) {
        mutableStateOf(
            editingPurchase?.paidMinor?.takeIf { it > 0L }?.let { MoneyFormat.minorToEditString(it) } ?: ""
        )
    }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var method by remember { mutableStateOf(editingPurchase?.paymentMethod ?: activeAccounts.firstOrNull()?.type?.labelEn ?: "Cash") }
    var receiptUri by remember(editingPurchase?.id) { mutableStateOf(editingPurchase?.receiptUri) }
    var description by remember(editingPurchase?.id) { mutableStateOf(editingPurchase?.note ?: "") }
    var editReason by remember(editingPurchase?.id) { mutableStateOf("") }

    fun updateRowsWithAutoAppend(updatedList: List<PurchaseItemDraft>) {
        val last = updatedList.lastOrNull()
        itemDrafts = if (last != null && last.isComplete) {
            updatedList + PurchaseItemDraft(key = nextKey++)
        } else {
            updatedList
        }
    }

    val validItems = itemDrafts.filter { it.isComplete }
    val hasIncompleteRow = itemDrafts.any { !it.isCompletelyBlank && !it.isComplete }
    val goodsTotalMinor = validItems.sumOf { it.lineTotalMinor }
    val extraMinor = MoneyFormat.parseToMinor(extraExpStr) ?: 0L
    val grandTotalMinor = goodsTotalMinor + extraMinor
    val paidMinor = if (paidStr.isBlank()) 0L else (MoneyFormat.parseToMinor(paidStr) ?: 0L).coerceIn(0L, grandTotalMinor)

    val canSave = supplierId != null &&
        validItems.isNotEmpty() &&
        !hasIncompleteRow &&
        grandTotalMinor > 0L &&
        (!isEditing || editReason.trim().length >= 4)

    SheetDialogShell(
        title = if (isEditing) {
            if (isUrdu) "خریداری ترمیم • ${editingPurchase!!.invoiceNumber}" else "Edit Purchase • ${editingPurchase!!.invoiceNumber}"
        } else {
            bStr.newPurchase
        },
        onDismiss = onDismiss
    ) {
        if (activeSuppliers.isEmpty()) {
            Text(
                if (isUrdu) "پہلے پارٹیز میں سپلائر شامل کریں۔" else "Please add a Supplier in Parties & Cash first.",
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = onDismiss) { Text(strings.done) }
        } else {
            Text(bStr.selectSupplier, style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                activeSuppliers.forEach { s ->
                    GlassPillChip(label = s.name, selected = supplierId == s.id, onClick = { supplierId = s.id })
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = invoiceNo,
                    onValueChange = { if (!isEditing) invoiceNo = it },
                    enabled = !isEditing,
                    label = { Text(if (isUrdu) "بل نمبر (اختیاری)" else "${bStr.invoiceNumber} (Optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.heightIn(min = 56.dp).testTag("purchase_date_button")
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = strings.dateLabel)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(DateFormatUtil.formatDate(dateMillis, isUrdu))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUrdu) "مصنوعات (${validItems.size})" else "Products (${validItems.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = {
                        itemDrafts = itemDrafts + PurchaseItemDraft(key = nextKey++)
                    },
                    modifier = Modifier.testTag("purchase_add_item_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isUrdu) "آئٹم شامل کریں" else "Add Item")
                }
            }

            itemDrafts.forEachIndexed { index, row ->
                ProductLineRowCard(
                    tagPrefix = "purchase",
                    index = index,
                    row = row,
                    canRemove = itemDrafts.size > 1,
                    currency = currency,
                    isUrdu = isUrdu,
                    onUpdate = { updated ->
                        val nextList = itemDrafts.mapIndexed { i, existing -> if (i == index) updated else existing }
                        updateRowsWithAutoAppend(nextList)
                    },
                    onRemove = {
                        val nextList = itemDrafts.filterIndexed { i, _ -> i != index }
                        itemDrafts = nextList.ifEmpty { listOf(PurchaseItemDraft(key = nextKey++)) }
                    }
                )
            }

            if (hasIncompleteRow) {
                Text(
                    text = if (isUrdu) "ادھوری قطار کا نام، مقدار اور قیمت مکمل کریں یا حذف کریں۔" else "Complete product name, quantity, and price on started rows or remove unused row.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = extraExpStr,
                    onValueChange = { extraExpStr = it },
                    label = { Text(bStr.additionalExpenses) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = paidStr,
                    onValueChange = { paidStr = it },
                    label = { Text(bStr.paidAmount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("purchase_paid_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${bStr.totalAmount}: ${MoneyFormat.format(grandTotalMinor, currency)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("purchase_total_text")
                )
                TextButton(onClick = { paidStr = MoneyFormat.minorToEditString(grandTotalMinor) }) {
                    Text(if (isUrdu) "مکمل ادا" else "Full Paid")
                }
            }

            if (paidMinor > 0L && activeAccounts.isNotEmpty()) {
                Text(if (isUrdu) "ادائیگی کا کھاتہ" else "Pay From Account", style = MaterialTheme.typography.labelLarge)
                AccountChipsRow(activeAccounts, accountId, state.accountBalances, currency) {
                    accountId = it.id
                    method = it.type.labelEn
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(if (isUrdu) "تفصیل / نوٹ (اختیاری)" else "Description / Note (Optional)") },
                modifier = Modifier.fillMaxWidth().testTag("purchase_description_input")
            )

            ReceiptAttachmentSection(
                receiptUri = receiptUri,
                onReceiptChanged = { receiptUri = it },
                onViewFullScreen = onViewReceipt,
                isUrdu = isUrdu
            )

            if (isEditing) {
                MandatoryReasonSection(
                    reason = editReason,
                    onReasonChanged = { editReason = it },
                    title = if (isUrdu) "ترمیم کی وجہ (لازمی)" else "Edit Reason (Required)",
                    quickReasons = if (isUrdu) {
                        listOf("خریداری کی غلط مقدار", "خریداری کی غلط قیمت", "بل کی تفصیل درست کی")
                    } else {
                        listOf("Incorrect purchase quantity", "Wrong purchase price entered", "Updated receipt / supplier")
                    },
                    testTag = "purchase_edit_reason_input"
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = canSave,
                    onClick = {
                        val mappedItems = validItems.map {
                            PurchaseItemInput(
                                productName = it.productName.trim(),
                                quantity = it.parsedQty,
                                unit = it.unit.labelEn,
                                unitPriceMinor = it.parsedPriceMinor,
                            )
                        }
                        onSave(
                            supplierId!!,
                            dateMillis,
                            invoiceNo.takeIf { it.isNotBlank() },
                            mappedItems,
                            extraMinor,
                            paidMinor,
                            accountId,
                            method,
                            receiptUri,
                            description.trim(),
                            description.trim(),
                            editReason.trim(),
                        )
                    },
                    modifier = Modifier.testTag("purchase_save_button")
                ) { Text(strings.save) }
            }
        }
    }

    if (showDatePicker) {
        SingleDatePickerModal(
            initialMillis = dateMillis,
            onPicked = { dateMillis = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
private fun ProductLineRowCard(
    tagPrefix: String,
    index: Int,
    row: PurchaseItemDraft,
    canRemove: Boolean,
    currency: String,
    isUrdu: Boolean,
    onUpdate: (PurchaseItemDraft) -> Unit,
    onRemove: () -> Unit,
) {
    var showUnitMenu by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}_item_row_$index")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isUrdu) "آئٹم #${index + 1}" else "Item #${index + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.lineTotalMinor > 0L) {
                        Text(
                            text = MoneyFormat.format(row.lineTotalMinor, currency),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    if (canRemove) {
                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.size(32.dp).testTag("${tagPrefix}_remove_item_$index")
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = if (isUrdu) "آئٹم حذف کریں" else "Remove item",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = row.productName,
                onValueChange = { onUpdate(row.copy(productName = it)) },
                label = { Text(if (isUrdu) "پروڈکٹ کا نام" else "Product Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("${tagPrefix}_item_name_$index")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = row.qtyStr,
                    onValueChange = { onUpdate(row.copy(qtyStr = it)) },
                    label = { Text(if (isUrdu) "مقدار" else "Qty") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f).testTag("${tagPrefix}_item_qty_$index")
                )

                Box(modifier = Modifier.weight(1.1f)) {
                    OutlinedButton(
                        onClick = { showUnitMenu = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("${tagPrefix}_item_unit_$index")
                    ) {
                        Text(
                            text = if (isUrdu) row.unit.labelUr else row.unit.labelEn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    DropdownMenu(
                        expanded = showUnitMenu,
                        onDismissRequest = { showUnitMenu = false }
                    ) {
                        PurchaseUnit.entries.forEach { u ->
                            DropdownMenuItem(
                                text = { Text(if (isUrdu) u.labelUr else u.labelEn) },
                                onClick = {
                                    onUpdate(row.copy(unit = u))
                                    showUnitMenu = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = row.priceStr,
                    onValueChange = { onUpdate(row.copy(priceStr = it)) },
                    label = { Text(if (isUrdu) "قیمت" else "Price") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.2f).testTag("${tagPrefix}_item_price_$index")
                )
            }
        }
    }
}

@Composable
fun SupplierPaymentSheet(
    state: BusinessUiState,
    initialSupplierId: Long? = null,
    initialPurchaseId: Long? = null,
    onSave: (supplierId: Long, purchaseId: Long?, accountId: Long, amountMinor: Long, dateMillis: Long, method: String, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeSuppliers = state.suppliers.filter { !it.isArchived }
    val activeAccounts = state.accounts.filter { !it.isArchived }

    var supplierId by remember { mutableStateOf(initialSupplierId ?: activeSuppliers.firstOrNull()?.id) }
    var purchaseId by remember { mutableStateOf(initialPurchaseId) }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var method by remember { mutableStateOf(activeAccounts.firstOrNull()?.type?.labelEn ?: "Cash") }
    val initPurchase = state.purchases.firstOrNull { it.id == initialPurchaseId }
    var amountStr by remember {
        mutableStateOf(
            initPurchase?.let { MoneyFormat.minorToEditString((it.totalAmountMinor - it.paidMinor).coerceAtLeast(0L)) } ?: ""
        )
    }
    var note by remember { mutableStateOf("") }
    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L

    SheetDialogShell(title = bStr.paySupplier, onDismiss = onDismiss) {
        if (activeSuppliers.isEmpty() || activeAccounts.isEmpty()) {
            Text(
                if (isUrdu) "پہلے سپلائر شامل کریں۔" else "Please add a Supplier first.",
                color = MaterialTheme.colorScheme.error
            )
            TextButton(onClick = onDismiss) { Text(strings.done) }
        } else {
            Text(bStr.selectSupplier, style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                activeSuppliers.forEach { s ->
                    GlassPillChip(label = s.name, selected = supplierId == s.id, onClick = { supplierId = s.id; purchaseId = null })
                }
            }
            val unpaidPurchases = state.purchases.filter { !it.isVoided && it.supplierId == supplierId && it.totalAmountMinor > it.paidMinor }
            if (unpaidPurchases.isNotEmpty()) {
                Text(if (isUrdu) "خریداری سے منسلک کریں (اختیاری)" else "Link to Purchase (Optional)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillChip(label = if (isUrdu) "کھاتے میں" else "On Account", selected = purchaseId == null, onClick = { purchaseId = null })
                    unpaidPurchases.forEach { pur ->
                        val due = pur.totalAmountMinor - pur.paidMinor
                        GlassPillChip(
                            label = "${pur.invoiceNumber} (${MoneyFormat.minorToEditString(due)})",
                            selected = purchaseId == pur.id,
                            onClick = {
                                purchaseId = pur.id
                                amountStr = MoneyFormat.minorToEditString(due)
                            }
                        )
                    }
                }
            }
            Text(if (isUrdu) "ادائیگی کا کھاتہ" else "Pay From Account", style = MaterialTheme.typography.labelLarge)
            AccountChipsRow(activeAccounts, accountId, state.accountBalances, currency) {
                accountId = it.id
                method = it.type.labelEn
            }
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text(strings.amountLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("supplier_payment_amount")
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(if (isUrdu) "نوٹ / حوالہ" else "Note / Reference") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = supplierId != null && accountId != null && amountMinor > 0L,
                    onClick = {
                        onSave(supplierId!!, purchaseId, accountId!!, amountMinor, System.currentTimeMillis(), method, note)
                    },
                    modifier = Modifier.testTag("supplier_payment_save")
                ) { Text(strings.save) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BusinessExpenseIncomeSheet(
    isExpense: Boolean,
    state: BusinessUiState,
    editingEntry: BusinessLedgerEntryEntity? = null,
    onViewReceipt: (String) -> Unit = {},
    onAddCustomCategory: (String, BusinessCategoryType, (Long) -> Unit) -> Unit,
    onSave: (
        categoryId: Long,
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        description: String,
        receiptUri: String?,
        editReason: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val catType = if (isExpense) BusinessCategoryType.EXPENSE else BusinessCategoryType.INCOME
    val cats = state.categories.filter { it.type == catType }
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val isEditing = editingEntry != null

    var selectedCatId by remember(editingEntry?.id, cats) {
        mutableStateOf(editingEntry?.categoryId ?: cats.firstOrNull()?.id)
    }
    var selectedAccountId by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.accountId ?: activeAccounts.firstOrNull()?.id)
    }
    var amountStr by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.let { MoneyFormat.minorToEditString(it.amountMinor) } ?: "")
    }
    var description by remember(editingEntry?.id) {
        mutableStateOf(editingEntry?.description ?: "")
    }
    var dateMillis by remember(editingEntry?.id) {
        mutableLongStateOf(editingEntry?.timestamp ?: System.currentTimeMillis())
    }
    var receiptUri by remember(editingEntry?.id) { mutableStateOf(editingEntry?.receiptUri) }
    var editReason by remember(editingEntry?.id) { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCustomCatDialog by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }

    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L
    val canSave = selectedCatId != null &&
        selectedAccountId != null &&
        amountMinor > 0L &&
        description.isNotBlank() &&
        (!isEditing || editReason.trim().length >= 3)

    SheetDialogShell(
        title = when {
            isEditing && isExpense -> if (isUrdu) "اخراجات میں ترمیم" else "Edit Business Expense"
            isEditing && !isExpense -> if (isUrdu) "آمدنی میں ترمیم" else "Edit Business Income"
            isExpense -> bStr.quickExpense
            else -> bStr.quickOtherIncome
        },
        onDismiss = onDismiss
    ) {
        Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            cats.forEach { cat ->
                val selected = selectedCatId == cat.id
                FilterChip(
                    selected = selected,
                    onClick = { selectedCatId = cat.id },
                    label = { Text(if (isUrdu) cat.nameUrdu else cat.name) },
                    leadingIcon = {
                        Icon(
                            imageVector = businessCategoryIcon(cat.iconKey, cat.name),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("biz_cat_chip_${cat.id}")
                )
            }
            OutlinedButton(
                onClick = { showCustomCatDialog = true },
                modifier = Modifier.heightIn(min = 40.dp).testTag("biz_add_custom_cat_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.addCustomCategory)
            }
        }

        Text(strings.accountLabel, style = MaterialTheme.typography.labelLarge)
        AccountChipsRow(activeAccounts, selectedAccountId, state.accountBalances, currency) {
            selectedAccountId = it.id
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = amountStr,
                onValueChange = { amountStr = it },
                label = { Text(strings.amountLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("biz_exp_inc_amount")
            )
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = strings.dateLabel)
                Spacer(modifier = Modifier.width(4.dp))
                Text(DateFormatUtil.formatDate(dateMillis, isUrdu))
            }
        }
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(strings.mandatoryNoteLabel) },
            modifier = Modifier.fillMaxWidth().testTag("biz_exp_inc_desc")
        )

        ReceiptAttachmentSection(
            receiptUri = receiptUri,
            onReceiptChanged = { receiptUri = it },
            onViewFullScreen = onViewReceipt,
            isUrdu = isUrdu
        )

        if (isEditing) {
            MandatoryReasonSection(
                reason = editReason,
                onReasonChanged = { editReason = it },
                title = bStr.editReasonPrompt,
                quickReasons = if (isUrdu) {
                    listOf("غلط رقم درج ہوئی", "کیٹیگری درست کی", "تفصیل اپڈیٹ کی")
                } else {
                    listOf("Wrong amount entered", "Corrected category", "Updated description / receipt")
                },
                testTag = "biz_exp_inc_edit_reason"
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = canSave,
                onClick = {
                    onSave(selectedCatId!!, selectedAccountId!!, amountMinor, dateMillis, description, receiptUri, editReason.trim())
                },
                modifier = Modifier.testTag("biz_exp_inc_save")
            ) { Text(strings.save) }
        }
    }

    if (showDatePicker) {
        SingleDatePickerModal(dateMillis, { dateMillis = it; showDatePicker = false }, { showDatePicker = false })
    }
    if (showCustomCatDialog) {
        AlertDialog(
            onDismissRequest = { showCustomCatDialog = false },
            title = { Text(strings.addCustomCategory) },
            text = {
                OutlinedTextField(
                    value = newCatName,
                    onValueChange = { newCatName = it },
                    label = { Text(if (isUrdu) "کیٹیگری کا نام" else "Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_category_name_input")
                )
            },
            confirmButton = {
                Button(
                    enabled = newCatName.isNotBlank(),
                    onClick = {
                        onAddCustomCategory(newCatName, catType) { newId -> selectedCatId = newId }
                        newCatName = ""
                        showCustomCatDialog = false
                    },
                    modifier = Modifier.testTag("custom_category_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCustomCatDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
internal fun MandatoryReasonSection(
    reason: String,
    onReasonChanged: (String) -> Unit,
    title: String,
    quickReasons: List<String>,
    testTag: String,
) {
    val isUrdu = LocalAppStrings.current.business.navDashboard != "Dashboard"
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = reason,
            onValueChange = onReasonChanged,
            label = { Text(title) },
            placeholder = { Text(if (isUrdu) "وجہ درج کریں (کم از کم 4 حروف)" else "Enter reason (min 4 chars)") },
            modifier = Modifier.fillMaxWidth().testTag(testTag)
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickReasons.forEach { qr ->
                GlassPillChip(
                    label = qr,
                    selected = reason == qr,
                    onClick = { onReasonChanged(qr) }
                )
            }
        }
    }
}

@Composable
fun BusinessTransferSheet(
    state: BusinessUiState,
    onSave: (fromId: Long, toId: Long, amountMinor: Long, timestamp: Long, reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val currency = state.prefs.currencyCode
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var fromId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var toId by remember { mutableStateOf(activeAccounts.getOrNull(1)?.id) }
    var amountStr by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L

    SheetDialogShell(title = strings.business.quickTransfer, onDismiss = onDismiss) {
        Text(strings.fromAccountLabel, style = MaterialTheme.typography.labelLarge)
        AccountChipsRow(activeAccounts, fromId, state.accountBalances, currency) { fromId = it.id }
        Text(strings.toAccountLabel, style = MaterialTheme.typography.labelLarge)
        AccountChipsRow(activeAccounts, toId, state.accountBalances, currency) { toId = it.id }
        OutlinedTextField(
            value = amountStr,
            onValueChange = { amountStr = it },
            label = { Text(strings.amountLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text(strings.mandatoryNoteLabel) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = fromId != null && toId != null && fromId != toId && amountMinor > 0L && reason.isNotBlank(),
                onClick = { onSave(fromId!!, toId!!, amountMinor, System.currentTimeMillis(), reason) }
            ) { Text(strings.save) }
        }
    }
}

@Composable
fun BusinessAdjustmentSheet(
    state: BusinessUiState,
    initialAccountId: Long? = null,
    onSave: (accountId: Long, deltaMinor: Long, timestamp: Long, reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val activeAccounts = state.accounts.filter { !it.isArchived }
    var accountId by remember { mutableStateOf(initialAccountId ?: activeAccounts.firstOrNull()?.id) }
    var isIncrease by remember { mutableStateOf(true) }
    var amountStr by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L

    SheetDialogShell(title = strings.balanceAdjustmentTitle, onDismiss = onDismiss) {
        Text(strings.accountLabel, style = MaterialTheme.typography.labelLarge)
        AccountChipsRow(activeAccounts, accountId, state.accountBalances, currency) { accountId = it.id }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPillChip(label = if (isUrdu) "+ رقم شامل کریں" else "+ Add Funds", selected = isIncrease, onClick = { isIncrease = true })
            GlassPillChip(label = if (isUrdu) "- کٹوتی / نکالیں" else "- Deduct / Withdraw", selected = !isIncrease, onClick = { isIncrease = false })
        }
        OutlinedTextField(
            value = amountStr,
            onValueChange = { amountStr = it },
            label = { Text(strings.amountLabel) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text(strings.adjustmentReasonLabel) },
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = accountId != null && amountMinor > 0L && reason.trim().length >= 3,
                onClick = {
                    val delta = if (isIncrease) amountMinor else -amountMinor
                    onSave(accountId!!, delta, System.currentTimeMillis(), reason)
                }
            ) { Text(strings.save) }
        }
    }
}

@Composable
internal fun SheetDialogShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(2.dp))
                content()
            }
        }
    }
}

@Composable
private fun AccountChipsRow(
    accounts: List<BusinessAccountEntity>,
    selectedId: Long?,
    balances: Map<Long, Long>,
    currency: String,
    onSelect: (BusinessAccountEntity) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        accounts.forEach { acc ->
            val bal = balances[acc.id] ?: acc.openingBalanceMinor
            GlassPillChip(
                label = "${acc.name} (${MoneyFormat.format(bal, currency)})",
                selected = selectedId == acc.id,
                onClick = { onSelect(acc) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleDatePickerModal(
    initialMillis: Long,
    onPicked: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPicked(state.selectedDateMillis ?: initialMillis) }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    ) {
        DatePicker(state = state)
    }
}

private fun trimQtyForInput(qty: Double): String {
    val longVal = qty.toLong()
    return if (qty == longVal.toDouble()) longVal.toString() else qty.toString()
}
