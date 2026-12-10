package com.example.business.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.db.InvoiceStatus
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.ui.BusinessUiState
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

enum class BusinessOperationsTab {
    SALES, PURCHASES, EXPENSES, INCOME, LEDGER, AUDIT
}

@Composable
fun BusinessOperationsScreen(
    state: BusinessUiState,
    initialTab: BusinessOperationsTab = BusinessOperationsTab.SALES,
    onNewSale: () -> Unit,
    onNewPurchase: () -> Unit,
    onNewExpense: () -> Unit,
    onNewOtherIncome: () -> Unit,
    onReceiveSalePayment: (SaleEntity) -> Unit,
    onSaleReturn: (SaleEntity) -> Unit,
    onExportSalePdf: (SaleEntity, Boolean) -> Unit,
    onPayPurchase: (PurchaseEntity) -> Unit,
    onEditLedgerEntry: (BusinessLedgerEntryEntity) -> Unit,
    onVoidLedgerEntry: (BusinessLedgerEntryEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val fin = LocalFinanceColors.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu

    var currentTab by remember(initialTab) { mutableStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }

    val q = searchQuery.trim()
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val returnsBySaleId = remember(state.saleReturns) { state.saleReturns.groupBy { it.saleId } }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("business_operations_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bStr.navOperations,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            when (currentTab) {
                                BusinessOperationsTab.SALES -> onNewSale()
                                BusinessOperationsTab.PURCHASES -> onNewPurchase()
                                BusinessOperationsTab.EXPENSES -> onNewExpense()
                                BusinessOperationsTab.INCOME -> onNewOtherIncome()
                                else -> onNewSale()
                            }
                        },
                        modifier = Modifier.testTag("business_operations_add_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            when (currentTab) {
                                BusinessOperationsTab.PURCHASES -> bStr.quickNewPurchase
                                BusinessOperationsTab.EXPENSES -> bStr.quickExpense
                                BusinessOperationsTab.INCOME -> bStr.quickOtherIncome
                                else -> bStr.quickNewSale
                            }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val tabs = listOf(
                        BusinessOperationsTab.SALES to bStr.tabSales,
                        BusinessOperationsTab.PURCHASES to bStr.tabPurchases,
                        BusinessOperationsTab.EXPENSES to bStr.tabExpenses,
                        BusinessOperationsTab.INCOME to bStr.tabOtherIncome,
                        BusinessOperationsTab.LEDGER to bStr.tabUnifiedLedger,
                        BusinessOperationsTab.AUDIT to bStr.tabAuditLog,
                    )
                    tabs.forEach { (tab, label) ->
                        GlassPillChip(
                            label = label,
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            modifier = Modifier.testTag("business_ops_tab_${tab.name}")
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchHint) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("business_operations_search")
                )
            }

            when (currentTab) {
                BusinessOperationsTab.SALES -> {
                    val list = state.sales.filter { !it.isVoided }.filter {
                        q.isBlank() || it.invoiceNumber.contains(q, true) ||
                            it.customerNameSnapshot.contains(q, true) || it.description.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.newSale) }
                    } else {
                        items(list, key = { it.id }) { sale ->
                            val rets = returnsBySaleId[sale.id].orEmpty()
                            val returnedTotal = rets.sumOf { it.amountMinor }
                            val refundedTotal = rets.sumOf { it.refundMinor }
                            val due = (sale.totalAmountMinor - returnedTotal - (sale.paidMinor - refundedTotal).coerceAtLeast(0L)).coerceAtLeast(0L)
                            val statusColor = when (sale.status) {
                                InvoiceStatus.PAID -> fin.income
                                InvoiceStatus.PARTIAL -> fin.warning
                                InvoiceStatus.UNPAID -> fin.expense
                            }
                            GlassCard(cornerRadius = 18.dp, contentPadding = 14.dp, modifier = Modifier.testTag("sale_card_${sale.id}")) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${sale.invoiceNumber} • ${sale.customerNameSnapshot}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(sale.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(DateFormatUtil.formatDateTime(sale.saleDateMillis, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            MoneyFormat.format(sale.totalAmountMinor, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.14f)) {
                                            Text(
                                                text = if (isUrdu) sale.status.labelUr else sale.status.labelEn,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Paid: ${MoneyFormat.format(sale.paidMinor, currency)} • Due: ${MoneyFormat.format(due, currency)}" +
                                        (if (returnedTotal > 0L) " • Ret: ${MoneyFormat.format(returnedTotal, currency)}" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (due > 0L) fin.expense else fin.income
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    if (due > 0L && sale.customerId != null) {
                                        OutlinedButton(onClick = { onReceiveSalePayment(sale) }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(bStr.receivePayment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    OutlinedButton(onClick = { onSaleReturn(sale) }) {
                                        Icon(Icons.AutoMirrored.Outlined.AssignmentReturn, contentDescription = bStr.salesReturn, modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(onClick = { onExportSalePdf(sale, false) }) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = bStr.pdfInvoice, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onExportSalePdf(sale, true) }) {
                                        Icon(Icons.Outlined.Print, contentDescription = strings.printPdf, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                BusinessOperationsTab.PURCHASES -> {
                    val list = state.purchases.filter { !it.isVoided }.filter {
                        q.isBlank() || it.invoiceNumber.contains(q, true) ||
                            it.supplierNameSnapshot.contains(q, true) || it.description.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.newPurchase) }
                    } else {
                        items(list, key = { it.id }) { p ->
                            val due = (p.totalAmountMinor - p.paidMinor).coerceAtLeast(0L)
                            val statusColor = when (p.status) {
                                InvoiceStatus.PAID -> fin.income
                                InvoiceStatus.PARTIAL -> fin.warning
                                InvoiceStatus.UNPAID -> fin.expense
                            }
                            GlassCard(cornerRadius = 18.dp, contentPadding = 14.dp, modifier = Modifier.testTag("purchase_card_${p.id}")) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.invoiceNumber} • ${p.supplierNameSnapshot}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(p.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(DateFormatUtil.formatDateTime(p.purchaseDateMillis, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            MoneyFormat.format(p.totalAmountMinor, currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = fin.warning
                                        )
                                        Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.14f)) {
                                            Text(
                                                text = if (isUrdu) p.status.labelUr else p.status.labelEn,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Paid: ${MoneyFormat.format(p.paidMinor, currency)} • Payable: ${MoneyFormat.format(due, currency)}" +
                                        (if (p.additionalExpenseMinor > 0L) " • Extra Exp: ${MoneyFormat.format(p.additionalExpenseMinor, currency)}" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (due > 0L) fin.expense else fin.income
                                )
                                if (due > 0L) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(onClick = { onPayPurchase(p) }, modifier = Modifier.fillMaxWidth()) {
                                        Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(bStr.paySupplier)
                                    }
                                }
                            }
                        }
                    }
                }

                BusinessOperationsTab.EXPENSES -> {
                    val list = state.unifiedLedger.filter { !it.entry.isVoided && it.entry.type == BusinessLedgerType.BUSINESS_EXPENSE }
                        .filter { q.isBlank() || it.entry.description.contains(q, true) || it.accountName.contains(q, true) }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.quickExpense) }
                    } else {
                        items(list, key = { it.entry.id }) { row ->
                            val e = row.entry
                            val cat = e.categoryId?.let { categoryMap[it] }
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = row.accountName,
                                categoryLabel = cat?.let { if (isUrdu) it.nameUrdu else it.name } ?: "Expense",
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = fin.expense,
                                onEdit = { onEditLedgerEntry(e) },
                                onVoid = { onVoidLedgerEntry(e) }
                            )
                        }
                    }
                }

                BusinessOperationsTab.INCOME -> {
                    val list = state.unifiedLedger.filter { !it.entry.isVoided && it.entry.type == BusinessLedgerType.OTHER_INCOME }
                        .filter { q.isBlank() || it.entry.description.contains(q, true) || it.accountName.contains(q, true) }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.quickOtherIncome) }
                    } else {
                        items(list, key = { it.entry.id }) { row ->
                            val e = row.entry
                            val cat = e.categoryId?.let { categoryMap[it] }
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = row.accountName,
                                categoryLabel = cat?.let { if (isUrdu) it.nameUrdu else it.name } ?: "Business Income",
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = fin.income,
                                onEdit = { onEditLedgerEntry(e) },
                                onVoid = { onVoidLedgerEntry(e) }
                            )
                        }
                    }
                }

                BusinessOperationsTab.LEDGER -> {
                    val list = state.unifiedLedger.filter { row ->
                        q.isBlank() || row.entry.description.contains(q, true) ||
                            row.entry.partyName.contains(q, true) ||
                            row.accountName.contains(q, true) ||
                            row.entry.reference.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.tabUnifiedLedger) }
                    } else {
                        items(list, key = { it.entry.id }) { row ->
                            val e = row.entry
                            val typeColor = when {
                                e.isVoided -> MaterialTheme.colorScheme.onSurfaceVariant
                                e.type == BusinessLedgerType.CUSTOMER_PAYMENT || e.type == BusinessLedgerType.OTHER_INCOME -> fin.income
                                e.type == BusinessLedgerType.ACCOUNT_TRANSFER -> fin.transfer
                                e.type == BusinessLedgerType.SALE_INVOICE -> MaterialTheme.colorScheme.primary
                                else -> fin.expense
                            }
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = if (row.toAccountName != null) "${row.accountName} -> ${row.toAccountName}" else row.accountName,
                                categoryLabel = if (isUrdu) e.type.labelUr else e.type.labelEn,
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = typeColor,
                                onEdit = { onEditLedgerEntry(e) },
                                onVoid = { onVoidLedgerEntry(e) }
                            )
                        }
                    }
                }

                BusinessOperationsTab.AUDIT -> {
                    val list = state.auditLog.filter {
                        q.isBlank() || it.summary.contains(q, true) || it.action.contains(q, true) || it.entityType.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = "No audit events yet", subtitle = "All Business creates, edits, adjustments and voids are logged here.") }
                    } else {
                        items(list, key = { it.id }) { audit ->
                            GlassCard(cornerRadius = 16.dp, contentPadding = 12.dp) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${audit.action} • ${audit.entityType}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(DateFormatUtil.formatDateTime(audit.timestamp, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(audit.summary, style = MaterialTheme.typography.bodySmall)
                                if (audit.previousAmountMinor != null || audit.newAmountMinor != null) {
                                    Text(
                                        text = "${audit.previousAmountMinor?.let { MoneyFormat.format(it, currency) } ?: "-"} -> ${audit.newAmountMinor?.let { MoneyFormat.format(it, currency) } ?: "-"}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerEntryCard(
    entry: BusinessLedgerEntryEntity,
    accountLabel: String,
    categoryLabel: String,
    runningBalanceMinor: Long,
    currency: String,
    isUrdu: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onEdit: () -> Unit,
    onVoid: () -> Unit,
) {
    GlassCard(
        cornerRadius = 18.dp,
        contentPadding = 14.dp,
        secondary = entry.isVoided,
        modifier = Modifier.testTag("ledger_entry_card_${entry.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$categoryLabel • $accountLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (entry.partyName.isNotBlank()) {
                    Text(
                        text = entry.partyName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = DateFormatUtil.formatDateTime(entry.timestamp, isUrdu),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyFormat.format(entry.amountMinor, currency),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = accentColor
                )
                Text(
                    text = "Cash Bal: ${MoneyFormat.format(runningBalanceMinor, currency)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!entry.receiptUri.isNullOrBlank()) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = "Receipt attached", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    }
                    if (!entry.isVoided) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp).testTag("edit_ledger_${entry.id}")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit entry", modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = onVoid, modifier = Modifier.size(34.dp).testTag("void_ledger_${entry.id}")) {
                            Icon(Icons.Outlined.Block, contentDescription = "Void entry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
        if (entry.debitMinor > 0L || entry.creditMinor > 0L) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Debit: ${MoneyFormat.format(entry.debitMinor, currency)}   |   Credit: ${MoneyFormat.format(entry.creditMinor, currency)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
