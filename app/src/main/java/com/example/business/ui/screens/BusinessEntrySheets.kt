package com.example.business.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.ui.BusinessUiState
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleEntrySheet(
    state: BusinessUiState,
    onSave: (
        customerId: Long?,
        walkInName: String?,
        saleDateMillis: Long,
        invoiceNumber: String?,
        description: String,
        qty: Double,
        unitPriceMinor: Long,
        discountMinor: Long,
        cogsMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        note: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeAccounts = state.accounts.filter { !it.isArchived }

    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var walkInName by remember { mutableStateOf("") }
    var saleDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var invoiceNo by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var qtyStr by remember { mutableStateOf("1") }
    var unitPriceStr by remember { mutableStateOf("") }
    var discountStr by remember { mutableStateOf("0") }
    var cogsStr by remember { mutableStateOf("0") }
    var paidStr by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var paymentMethod by remember { mutableStateOf("Cash") }
    var note by remember { mutableStateOf("") }

    val qty = qtyStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
    val unitPriceMinor = MoneyFormat.parseToMinor(unitPriceStr) ?: 0L
    val grossMinor = (qty * unitPriceMinor.toDouble()).roundToLong()
    val discountMinor = (MoneyFormat.parseToMinor(discountStr) ?: 0L).coerceIn(0L, grossMinor)
    val totalMinor = (grossMinor - discountMinor).coerceAtLeast(0L)
    val cogsMinor = MoneyFormat.parseToMinor(cogsStr) ?: 0L
    val paidMinor = if (paidStr.isBlank()) 0L else (MoneyFormat.parseToMinor(paidStr) ?: 0L).coerceIn(0L, totalMinor)
    val remainingMinor = (totalMinor - paidMinor).coerceAtLeast(0L)

    SheetDialogShell(title = bStr.newSale, onDismiss = onDismiss) {
        Text(bStr.selectCustomer, style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPillChip(
                label = bStr.walkInCustomer,
                selected = selectedCustomerId == null,
                onClick = { selectedCustomerId = null }
            )
            state.customers.filter { !it.isArchived }.forEach { c ->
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
                label = { Text("${bStr.walkInCustomer} (Optional Name)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = invoiceNo,
                onValueChange = { invoiceNo = it },
                label = { Text(bStr.invoiceNumber) },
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
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description / Items Sold") },
            modifier = Modifier.fillMaxWidth().testTag("sale_description_input")
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = qtyStr,
                onValueChange = { qtyStr = it },
                label = { Text(bStr.quantity) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("sale_qty_input")
            )
            OutlinedTextField(
                value = unitPriceStr,
                onValueChange = { unitPriceStr = it },
                label = { Text(bStr.unitPrice) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1.3f).testTag("sale_price_input")
            )
        }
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
                value = cogsStr,
                onValueChange = { cogsStr = it },
                label = { Text(bStr.cogsOptional) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1.2f).testTag("sale_cogs_input")
            )
        }
        Text(
            text = "${bStr.totalAmount}: ${MoneyFormat.format(totalMinor, currency)}",
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = paidStr,
                onValueChange = { paidStr = it },
                label = { Text(bStr.paidAmount) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("sale_paid_input")
            )
            OutlinedButton(
                onClick = { paidStr = MoneyFormat.minorToEditString(totalMinor) },
                modifier = Modifier.heightIn(min = 56.dp)
            ) { Text("Full Paid") }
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
            label = { Text("Note (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = qty > 0.0 && totalMinor > 0L && description.isNotBlank(),
                onClick = {
                    onSave(
                        selectedCustomerId,
                        walkInName.takeIf { it.isNotBlank() },
                        saleDateMillis,
                        invoiceNo.takeIf { it.isNotBlank() },
                        description,
                        qty,
                        unitPriceMinor,
                        discountMinor,
                        cogsMinor,
                        paidMinor,
                        selectedAccountId,
                        paymentMethod,
                        note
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
            text = "Max Returnable: ${MoneyFormat.format(maxReturnable, currency)}",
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
            Text("Please create a Customer first.", color = MaterialTheme.colorScheme.error)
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
                Text("Link to Invoice (Optional)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillChip(label = "On Account", selected = saleId == null, onClick = { saleId = null })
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
            Text("Deposit To Account", style = MaterialTheme.typography.labelLarge)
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
                label = { Text("Note / Reference") },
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
    onSave: (
        supplierId: Long,
        purchaseDateMillis: Long,
        invoiceNo: String?,
        description: String,
        qty: Double,
        unitCostMinor: Long,
        extraExpenseMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        method: String,
        note: String,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val activeSuppliers = state.suppliers.filter { !it.isArchived }
    val activeAccounts = state.accounts.filter { !it.isArchived }

    var supplierId by remember { mutableStateOf(activeSuppliers.firstOrNull()?.id) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var invoiceNo by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var qtyStr by remember { mutableStateOf("1") }
    var unitCostStr by remember { mutableStateOf("") }
    var extraExpStr by remember { mutableStateOf("0") }
    var paidStr by remember { mutableStateOf("") }
    var accountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var method by remember { mutableStateOf("Cash") }
    var note by remember { mutableStateOf("") }

    val qty = qtyStr.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
    val unitCostMinor = MoneyFormat.parseToMinor(unitCostStr) ?: 0L
    val extraMinor = MoneyFormat.parseToMinor(extraExpStr) ?: 0L
    val totalMinor = (qty * unitCostMinor.toDouble()).roundToLong() + extraMinor
    val paidMinor = if (paidStr.isBlank()) 0L else (MoneyFormat.parseToMinor(paidStr) ?: 0L).coerceIn(0L, totalMinor)

    SheetDialogShell(title = bStr.newPurchase, onDismiss = onDismiss) {
        if (activeSuppliers.isEmpty()) {
            Text("Please add a Supplier in Parties & Cash first.", color = MaterialTheme.colorScheme.error)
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
                    onValueChange = { invoiceNo = it },
                    label = { Text(bStr.invoiceNumber) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = strings.dateLabel)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(DateFormatUtil.formatDate(dateMillis, isUrdu))
                }
            }
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Purchased Goods Description") },
                modifier = Modifier.fillMaxWidth().testTag("purchase_description_input")
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text(bStr.quantity) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unitCostStr,
                    onValueChange = { unitCostStr = it },
                    label = { Text(bStr.unitCost) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("purchase_cost_input")
                )
            }
            OutlinedTextField(
                value = extraExpStr,
                onValueChange = { extraExpStr = it },
                label = { Text(bStr.additionalExpenses) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "${bStr.totalAmount}: ${MoneyFormat.format(totalMinor, currency)}",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = paidStr,
                    onValueChange = { paidStr = it },
                    label = { Text(bStr.paidAmount) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("purchase_paid_input")
                )
                OutlinedButton(
                    onClick = { paidStr = MoneyFormat.minorToEditString(totalMinor) },
                    modifier = Modifier.heightIn(min = 56.dp)
                ) { Text("Full Paid") }
            }
            if (paidMinor > 0L && activeAccounts.isNotEmpty()) {
                AccountChipsRow(activeAccounts, accountId, state.accountBalances, currency) {
                    accountId = it.id
                    method = it.type.labelEn
                }
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (Optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(strings.cancel) }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    enabled = supplierId != null && qty > 0.0 && totalMinor > 0L && description.isNotBlank(),
                    onClick = {
                        onSave(supplierId!!, dateMillis, invoiceNo.takeIf { it.isNotBlank() }, description, qty, unitCostMinor, extraMinor, paidMinor, accountId, method, note)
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
            Text("Please add a Supplier first.", color = MaterialTheme.colorScheme.error)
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
                Text("Link to Purchase (Optional)", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassPillChip(label = "On Account", selected = purchaseId == null, onClick = { purchaseId = null })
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
            Text("Pay From Account", style = MaterialTheme.typography.labelLarge)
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
                label = { Text("Note / Reference") },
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

@Composable
fun BusinessExpenseIncomeSheet(
    isExpense: Boolean,
    state: BusinessUiState,
    onAddCustomCategory: (String, BusinessCategoryType, (Long) -> Unit) -> Unit,
    onSave: (categoryId: Long, accountId: Long, amountMinor: Long, timestamp: Long, description: String, receiptUri: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu
    val catType = if (isExpense) BusinessCategoryType.EXPENSE else BusinessCategoryType.INCOME
    val cats = state.categories.filter { it.type == catType }
    val activeAccounts = state.accounts.filter { !it.isArchived }

    var selectedCatId by remember(cats) { mutableStateOf(cats.firstOrNull()?.id) }
    var selectedAccountId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id) }
    var amountStr by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var receiptUri by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCustomCatDialog by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) receiptUri = uri.toString()
    }

    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L

    SheetDialogShell(
        title = if (isExpense) bStr.quickExpense else bStr.quickOtherIncome,
        onDismiss = onDismiss
    ) {
        Text(strings.categoryLabel, style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            cats.forEach { cat ->
                GlassPillChip(
                    label = if (isUrdu) cat.nameUrdu else cat.name,
                    selected = selectedCatId == cat.id,
                    onClick = { selectedCatId = cat.id }
                )
            }
            OutlinedButton(onClick = { showCustomCatDialog = true }) {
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
        OutlinedButton(
            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Outlined.AttachFile, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (receiptUri != null) strings.receiptAttached else strings.attachReceipt)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = selectedCatId != null && selectedAccountId != null && amountMinor > 0L && description.isNotBlank(),
                onClick = { onSave(selectedCatId!!, selectedAccountId!!, amountMinor, dateMillis, description, receiptUri) },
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
                OutlinedTextField(value = newCatName, onValueChange = { newCatName = it }, label = { Text("Category Name") }, singleLine = true)
            },
            confirmButton = {
                Button(enabled = newCatName.isNotBlank(), onClick = {
                    onAddCustomCategory(newCatName, catType) { newId -> selectedCatId = newId }
                    newCatName = ""
                    showCustomCatDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCustomCatDialog = false }) { Text(strings.cancel) } }
        )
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
            GlassPillChip(label = "+ Add Funds", selected = isIncrease, onClick = { isIncrease = true })
            GlassPillChip(label = "- Deduct Funds", selected = !isIncrease, onClick = { isIncrease = false })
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
                .widthIn(max = 520.dp)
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
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onPicked(state.selectedDateMillis ?: initialMillis) }) { Text("OK") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state)
    }
}
