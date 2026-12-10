package com.example.business.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.CustomerEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.AccountAllocationSummary
import com.example.business.repo.AccountHistoryItem
import com.example.business.repo.CustomerStatementReport
import com.example.business.repo.SupplierStatementReport
import com.example.business.ui.components.ReceiptThumbnailBadge
import com.example.i18n.LocalAppStrings
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@Composable
fun CustomerFormDialog(
    existing: CustomerEntity?,
    onSave: (id: Long, name: String, phone: String, address: String, openingBalanceMinor: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var openingStr by remember { mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.openingBalanceMinor) } ?: "0") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    SheetDialogShell(title = if (existing == null) bStr.addCustomer else "Edit Customer", onDismiss = onDismiss) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("customer_name_input"))
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(bStr.phoneNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(bStr.address) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = openingStr,
            onValueChange = { openingStr = it },
            label = { Text(bStr.openingReceivable) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(existing?.id ?: 0L, name, phone, address, MoneyFormat.parseToMinor(openingStr) ?: 0L, note) },
                modifier = Modifier.testTag("customer_save_button")
            ) { Text(strings.save) }
        }
    }
}

@Composable
fun SupplierFormDialog(
    existing: SupplierEntity?,
    onSave: (id: Long, name: String, phone: String, address: String, openingPayableMinor: Long, note: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var openingStr by remember { mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.openingPayableMinor) } ?: "0") }
    var note by remember { mutableStateOf(existing?.note ?: "") }

    SheetDialogShell(title = if (existing == null) bStr.addSupplier else "Edit Supplier", onDismiss = onDismiss) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("supplier_name_input"))
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(bStr.phoneNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(bStr.address) }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = openingStr,
            onValueChange = { openingStr = it },
            label = { Text(bStr.openingPayable) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note") }, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(existing?.id ?: 0L, name, phone, address, MoneyFormat.parseToMinor(openingStr) ?: 0L, note) },
                modifier = Modifier.testTag("supplier_save_button")
            ) { Text(strings.save) }
        }
    }
}

@Composable
fun BusinessAccountFormDialog(
    existing: BusinessAccountEntity?,
    onSave: (id: Long, name: String, type: BusinessAccountType, bankName: String, openingBalanceMinor: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val isUrdu = LocalAppStrings.current.business.navDashboard != "Dashboard"
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: BusinessAccountType.CASH) }
    var bankName by remember { mutableStateOf(existing?.bankName ?: "") }
    var openingStr by remember { mutableStateOf(existing?.let { MoneyFormat.minorToEditString(it.openingBalanceMinor) } ?: "0") }

    SheetDialogShell(title = if (existing == null) strings.addAccount else strings.editAccount, onDismiss = onDismiss) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.accountNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(strings.accountTypeLabel, style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BusinessAccountType.entries.forEach { t ->
                GlassPillChip(label = if (isUrdu) t.labelUr else t.labelEn, selected = type == t, onClick = { type = t })
            }
        }
        if (type == BusinessAccountType.BANK) {
            OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text(strings.bankNameLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        if (existing == null) {
            OutlinedTextField(
                value = openingStr,
                onValueChange = { openingStr = it },
                label = { Text(strings.openingBalanceLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Text(strings.openingBalanceLockedHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                enabled = name.isNotBlank(),
                onClick = { onSave(existing?.id ?: 0L, name, type, bankName, MoneyFormat.parseToMinor(openingStr) ?: 0L) }
            ) { Text(strings.save) }
        }
    }
}

@Composable
fun AuditedLedgerEditDialog(
    entry: BusinessLedgerEntryEntity,
    onSave: (entryId: Long, newDesc: String, newAmountMinor: Long, newTs: Long, editReason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    var description by remember { mutableStateOf(entry.description) }
    var amountStr by remember { mutableStateOf(MoneyFormat.minorToEditString(entry.amountMinor)) }
    var reason by remember { mutableStateOf("") }
    val amountMinor = MoneyFormat.parseToMinor(amountStr) ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(bStr.editLedgerEntry) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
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
                    label = { Text(bStr.editReasonPrompt) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = description.isNotBlank() && amountMinor > 0L && reason.trim().length >= 3,
                onClick = { onSave(entry.id, description, amountMinor, entry.timestamp, reason) }
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
fun DeleteWithReasonDialog(
    title: String,
    itemSummary: String,
    quickReasons: List<String>,
    onConfirmDelete: (reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = itemSummary,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Deleted records remain recoverable in the Audit tab with full history and reason.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(bStr.voidReasonPrompt) },
                    placeholder = { Text("Enter reason (min 4 chars)") },
                    modifier = Modifier.fillMaxWidth().testTag("delete_reason_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickReasons.forEach { qr ->
                        GlassPillChip(label = qr, selected = reason == qr, onClick = { reason = qr })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = reason.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                onClick = { onConfirmDelete(reason.trim()) },
                modifier = Modifier.testTag("confirm_delete_button")
            ) { Text("Confirm Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
fun VoidLedgerEntryDialog(
    entry: BusinessLedgerEntryEntity,
    onConfirmVoid: (entryId: Long, reason: String) -> Unit,
    onDismiss: () -> Unit,
) {
    DeleteWithReasonDialog(
        title = LocalAppStrings.current.business.voidEntry,
        itemSummary = entry.description,
        quickReasons = listOf("Duplicate entry", "Wrong amount entered", "Cancelled transaction"),
        onConfirmDelete = { reason -> onConfirmVoid(entry.id, reason) },
        onDismiss = onDismiss
    )
}

@Composable
fun AccountHistoryDialog(
    account: BusinessAccountEntity,
    allocation: AccountAllocationSummary?,
    items: List<AccountHistoryItem>,
    currencyCode: String,
    isUrdu: Boolean,
    onViewReceipt: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    val avail = allocation?.currentBalanceMinor ?: account.openingBalanceMinor
    val received = allocation?.totalReceivedMinor ?: 0L
    val paid = allocation?.totalPaidMinor ?: 0L

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 560.dp)
                .testTag("account_history_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Text(account.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    if (isUrdu) "اکاؤنٹ لین دین کی مکمل تفصیل" else "Account Money Flow & History",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isUrdu) "دستیاب" else "Available", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyFormat.format(avail, currencyCode),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isUrdu) "موصول" else "Received", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyFormat.format(received, currencyCode),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = fin.income
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isUrdu) "ادائیگی / خرچ" else "Paid / Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            MoneyFormat.format(paid, currencyCode),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = fin.expense
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    if (items.isEmpty()) {
                        item {
                            Text(
                                text = if (isUrdu) "اس کھاتے میں ابھی کوئی لین دین نہیں۔" else "No cash movements recorded in this account yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        }
                    } else {
                        items(items, key = { it.entry.id }) { row ->
                            val e = row.entry
                            val amtColor = when {
                                row.isTransfer -> fin.transfer
                                row.signedAmountMinor >= 0L -> fin.income
                                else -> fin.expense
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isUrdu) row.movementLabelUr else row.movementLabelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = amtColor
                                    )
                                    Text(
                                        text = row.sourceOrDestination,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = DateFormatUtil.formatDateTime(e.timestamp, isUrdu),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!e.receiptUri.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    ReceiptThumbnailBadge(
                                        receiptUri = e.receiptUri,
                                        onClick = { onViewReceipt(e.receiptUri) },
                                        size = 38.dp
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = MoneyFormat.format(
                                        kotlin.math.abs(row.signedAmountMinor),
                                        currencyCode,
                                        showSign = true,
                                        isPositive = row.signedAmountMinor >= 0L
                                    ),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = amtColor
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}

@Composable
fun CustomerStatementDialog(
    report: CustomerStatementReport,
    currencyCode: String,
    isUrdu: Boolean,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit,
    onDismiss: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(16.dp).widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(report.customer.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Customer Statement", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Row {
                        IconButton(onClick = onSharePdf) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Share PDF", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onPrintPdf) {
                            Icon(Icons.Outlined.Print, contentDescription = "Print PDF", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Opening: ${MoneyFormat.format(report.customer.openingBalanceMinor, currencyCode)} • Sales: ${MoneyFormat.format(report.summary.totalSalesMinor, currencyCode)} • Paid: ${MoneyFormat.format(report.summary.totalPaymentsReceivedMinor, currencyCode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Outstanding Balance: ${MoneyFormat.format(report.summary.outstandingBalanceMinor, currencyCode)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = if (report.summary.outstandingBalanceMinor > 0L) fin.warning else fin.income
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    items(report.rows) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${row.reference} • ${row.description}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(DateFormatUtil.formatDate(row.timestamp, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (row.debitMinor > 0L) "+${MoneyFormat.format(row.debitMinor, currencyCode)}" else "-${MoneyFormat.format(row.creditMinor, currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = if (row.debitMinor > 0L) fin.warning else fin.income
                                )
                                Text(
                                    "Bal: ${MoneyFormat.format(row.runningBalanceMinor, currencyCode)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onSharePdf) { Text("Export PDF") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}

@Composable
fun SupplierStatementDialog(
    report: SupplierStatementReport,
    currencyCode: String,
    isUrdu: Boolean,
    onSharePdf: () -> Unit,
    onPrintPdf: () -> Unit,
    onDismiss: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(16.dp).widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(report.supplier.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Supplier Payable Statement", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Row {
                        IconButton(onClick = onSharePdf) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Share PDF", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onPrintPdf) {
                            Icon(Icons.Outlined.Print, contentDescription = "Print PDF", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Opening: ${MoneyFormat.format(report.supplier.openingPayableMinor, currencyCode)} • Purchases: ${MoneyFormat.format(report.summary.totalPurchasesMinor, currencyCode)} • Paid: ${MoneyFormat.format(report.summary.totalPaymentsMadeMinor, currencyCode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Outstanding Payable: ${MoneyFormat.format(report.summary.outstandingPayableMinor, currencyCode)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = if (report.summary.outstandingPayableMinor > 0L) fin.expense else fin.income
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    items(report.rows) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${row.reference} • ${row.description}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text(DateFormatUtil.formatDate(row.timestamp, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (row.creditMinor > 0L) "+${MoneyFormat.format(row.creditMinor, currencyCode)}" else "-${MoneyFormat.format(row.debitMinor, currencyCode)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = if (row.creditMinor > 0L) fin.expense else fin.income
                                )
                                Text(
                                    "Payable: ${MoneyFormat.format(row.runningBalanceMinor, currencyCode)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = onSharePdf) { Text("Export PDF") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = onDismiss) { Text("Done") }
                }
            }
        }
    }
}
