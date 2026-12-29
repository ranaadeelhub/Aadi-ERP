package com.example.business.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Restore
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.business.ui.components.ReceiptThumbnailBadge
import com.example.business.ui.components.businessCategoryIcon
import com.example.i18n.LocalAppStrings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

enum class BusinessOperationsTab {
    CASH_IN, CASH_OUT, SALES, PURCHASES, EXPENSES, INCOME, LEDGER, AUDIT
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
    onEditPurchase: (PurchaseEntity) -> Unit = {},
    onDeletePurchase: (PurchaseEntity) -> Unit = {},
    onRestorePurchase: (Long) -> Unit = {},
    onExportPurchasePdf: (PurchaseEntity, Boolean) -> Unit = { _, _ -> },
    onEditSale: (SaleEntity) -> Unit = {},
    onDeleteSale: (SaleEntity) -> Unit = {},
    onRestoreSale: (Long) -> Unit = {},
    onRestoreLedgerEntry: (Long) -> Unit = {},
    onViewReceipt: (String) -> Unit = {},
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
                                BusinessOperationsTab.CASH_IN -> onNewOtherIncome()
                                BusinessOperationsTab.CASH_OUT -> onNewExpense()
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
                                BusinessOperationsTab.CASH_IN -> if (isUrdu) "کیش اِن" else "Cash In"
                                BusinessOperationsTab.CASH_OUT -> if (isUrdu) "کیش آؤٹ" else "Cash Out"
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
                        BusinessOperationsTab.CASH_IN to (if (isUrdu) "کیش اِن" else "Cash In"),
                        BusinessOperationsTab.CASH_OUT to (if (isUrdu) "کیش آؤٹ" else "Cash Out"),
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
                BusinessOperationsTab.CASH_IN -> {
                    val list = state.unifiedLedger.filter { row ->
                        val e = row.entry
                        !e.isVoided && (
                            e.type == BusinessLedgerType.CUSTOMER_PAYMENT ||
                                e.type == BusinessLedgerType.OTHER_INCOME ||
                                (e.type == BusinessLedgerType.BALANCE_ADJUSTMENT && e.amountMinor > 0L)
                            ) && (
                            q.isBlank() ||
                                e.description.contains(q, true) ||
                                e.partyName.contains(q, true) ||
                                e.paymentMethod.contains(q, true) ||
                                row.accountName.contains(q, true)
                            )
                    }
                    val totalIn = list.sumOf { it.entry.amountMinor }
                    item {
                        GlassCard(cornerRadius = 16.dp, contentPadding = 12.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isUrdu) "کل کیش اِن (${list.size})" else "Total Cash In (${list.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(MoneyFormat.format(totalIn, currency), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = fin.income)
                            }
                        }
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = if (isUrdu) "ابھی کوئی کیش اِن نہیں" else "No Cash In entries yet", subtitle = if (isUrdu) "رقم موصول ہونے پر یہاں درج کریں۔" else "Tap + Cash In to record money received.") }
                    } else {
                        items(list.distinctBy { it.entry.id }, key = { "cashin_${it.entry.id}" }) { row ->
                            val e = row.entry
                            val cat = e.categoryId?.let { categoryMap[it] }
                            val methodSuffix = if (e.paymentMethod.isNotBlank()) " • ${e.paymentMethod}" else ""
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = row.accountName + methodSuffix,
                                categoryLabel = if (isUrdu) cat?.nameUrdu ?: e.type.labelUr else cat?.name ?: e.type.labelEn,
                                leadingIcon = cat?.let { businessCategoryIcon(it.iconKey) },
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = fin.income,
                                onViewReceipt = onViewReceipt,
                                onEdit = { onEditLedgerEntry(e) },
                                onVoid = { onVoidLedgerEntry(e) },
                            )
                        }
                    }
                }

                BusinessOperationsTab.CASH_OUT -> {
                    val list = state.unifiedLedger.filter { row ->
                        val e = row.entry
                        !e.isVoided && (
                            e.type == BusinessLedgerType.SUPPLIER_PAYMENT ||
                                e.type == BusinessLedgerType.BUSINESS_EXPENSE ||
                                (e.type == BusinessLedgerType.SALE_RETURN && e.debitMinor > 0L) ||
                                (e.type == BusinessLedgerType.BALANCE_ADJUSTMENT && e.amountMinor < 0L)
                            ) && (
                            q.isBlank() ||
                                e.description.contains(q, true) ||
                                e.partyName.contains(q, true) ||
                                e.paymentMethod.contains(q, true) ||
                                row.accountName.contains(q, true)
                            )
                    }
                    val totalOut = list.sumOf { row ->
                        val e = row.entry
                        if (e.type == BusinessLedgerType.SALE_RETURN) e.debitMinor else kotlin.math.abs(e.amountMinor)
                    }
                    item {
                        GlassCard(cornerRadius = 16.dp, contentPadding = 12.dp) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (isUrdu) "کل کیش آؤٹ (${list.size})" else "Total Cash Out (${list.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(MoneyFormat.format(totalOut, currency), style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = fin.expense)
                            }
                        }
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = if (isUrdu) "ابھی کوئی کیش آؤٹ نہیں" else "No Cash Out entries yet", subtitle = if (isUrdu) "ادائیگی یا خرچ یہاں درج کریں۔" else "Tap + Cash Out to record expenses or supplier payments.") }
                    } else {
                        items(list.distinctBy { it.entry.id }, key = { "cashout_${it.entry.id}" }) { row ->
                            val e = row.entry
                            val cat = e.categoryId?.let { categoryMap[it] }
                            val methodSuffix = if (e.paymentMethod.isNotBlank()) " • ${e.paymentMethod}" else ""
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = row.accountName + methodSuffix,
                                categoryLabel = if (isUrdu) cat?.nameUrdu ?: e.type.labelUr else cat?.name ?: e.type.labelEn,
                                leadingIcon = cat?.let { businessCategoryIcon(it.iconKey) },
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = fin.expense,
                                onViewReceipt = onViewReceipt,
                                onEdit = { onEditLedgerEntry(e) },
                                onVoid = { onVoidLedgerEntry(e) },
                            )
                        }
                    }
                }

                BusinessOperationsTab.SALES -> {
                    val list = state.sales.filter { !it.isVoided }.filter {
                        val itemsText = state.saleItemsBySaleId[it.id].orEmpty().joinToString(" ") { item -> item.productName }
                        q.isBlank() || it.invoiceNumber.contains(q, true) ||
                            it.customerNameSnapshot.contains(q, true) ||
                            it.description.contains(q, true) ||
                            itemsText.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.newSale) }
                    } else {
                        items(list.distinctBy { it.id }, key = { "sale_${it.id}" }) { sale ->
                            val items = state.saleItemsBySaleId[sale.id].orEmpty()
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
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${sale.invoiceNumber} • ${sale.customerNameSnapshot}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (items.isEmpty()) {
                                            Text(sale.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        } else if (sale.note.isNotBlank()) {
                                            Text(sale.note, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(DateFormatUtil.formatDateTime(sale.saleDateMillis, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!sale.receiptUri.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        ReceiptThumbnailBadge(
                                            receiptUri = sale.receiptUri,
                                            onClick = { onViewReceipt(sale.receiptUri) },
                                            size = 44.dp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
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

                                if (items.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    items.forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "• ${item.productName} (${trimQtyShort(item.quantity)} ${item.unit} × ${MoneyFormat.minorToEditString(item.unitPriceMinor)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = MoneyFormat.format(item.lineTotalMinor, currency),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = (if (isUrdu) "وصول شدہ: " else "Paid: ") + MoneyFormat.format(sale.paidMinor, currency) +
                                        (if (isUrdu) " • بقیہ: " else " • Due: ") + MoneyFormat.format(due, currency) +
                                        (if (returnedTotal > 0L) (if (isUrdu) " • واپسی: " else " • Ret: ") + MoneyFormat.format(returnedTotal, currency) else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (due > 0L) fin.expense else fin.income
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (due > 0L && sale.customerId != null) {
                                        OutlinedButton(onClick = { onReceiveSalePayment(sale) }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(bStr.receivePayment, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                    IconButton(onClick = { onSaleReturn(sale) }) {
                                        Icon(Icons.AutoMirrored.Outlined.AssignmentReturn, contentDescription = bStr.salesReturn, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onExportSalePdf(sale, false) }) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = bStr.pdfInvoice, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onExportSalePdf(sale, true) }) {
                                        Icon(Icons.Outlined.Print, contentDescription = strings.printPdf, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onEditSale(sale) },
                                        modifier = Modifier.testTag("edit_sale_${sale.id}")
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = if (isUrdu) "فروخت ترمیم" else "Edit sale")
                                    }
                                    IconButton(
                                        onClick = { onDeleteSale(sale) },
                                        modifier = Modifier.testTag("delete_sale_${sale.id}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isUrdu) "فروخت حذف کریں" else "Delete sale", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                BusinessOperationsTab.PURCHASES -> {
                    val list = state.purchases.filter { !it.isVoided }.filter {
                        val itemsText = state.purchaseItemsByPurchaseId[it.id].orEmpty().joinToString(" ") { item -> item.productName }
                        q.isBlank() || it.invoiceNumber.contains(q, true) ||
                            it.supplierNameSnapshot.contains(q, true) ||
                            it.description.contains(q, true) ||
                            itemsText.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.newPurchase) }
                    } else {
                        items(list.distinctBy { it.id }, key = { "pur_${it.id}" }) { p ->
                            val items = state.purchaseItemsByPurchaseId[p.id].orEmpty()
                            val due = (p.totalAmountMinor - p.paidMinor).coerceAtLeast(0L)
                            val statusColor = when (p.status) {
                                InvoiceStatus.PAID -> fin.income
                                InvoiceStatus.PARTIAL -> fin.warning
                                InvoiceStatus.UNPAID -> fin.expense
                            }
                            GlassCard(cornerRadius = 18.dp, contentPadding = 14.dp, modifier = Modifier.testTag("purchase_card_${p.id}")) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.invoiceNumber} • ${p.supplierNameSnapshot}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (p.note.isNotBlank()) {
                                            Text(p.note, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(DateFormatUtil.formatDateTime(p.purchaseDateMillis, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (!p.receiptUri.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        ReceiptThumbnailBadge(
                                            receiptUri = p.receiptUri,
                                            onClick = { onViewReceipt(p.receiptUri) },
                                            size = 44.dp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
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

                                if (items.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    items.forEach { item ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "• ${item.productName} (${trimQtyShort(item.quantity)} ${item.unit} × ${MoneyFormat.minorToEditString(item.unitPriceMinor)})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = MoneyFormat.format(item.lineTotalMinor, currency),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(p.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = (if (isUrdu) "ادا شدہ: " else "Paid: ") + MoneyFormat.format(p.paidMinor, currency) +
                                        (if (isUrdu) " • واجب الادا: " else " • Payable: ") + MoneyFormat.format(due, currency) +
                                        (if (p.additionalExpenseMinor > 0L) (if (isUrdu) " • اضافی: " else " • Extra: ") + MoneyFormat.format(p.additionalExpenseMinor, currency) else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (due > 0L) fin.expense else fin.income
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (due > 0L) {
                                        OutlinedButton(onClick = { onPayPurchase(p) }, modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Outlined.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(bStr.paySupplier, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                    IconButton(
                                        onClick = { onExportPurchasePdf(p, false) },
                                        modifier = Modifier.testTag("purchase_pdf_${p.id}")
                                    ) {
                                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = bStr.pdfInvoice, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onExportPurchasePdf(p, true) },
                                        modifier = Modifier.testTag("purchase_print_${p.id}")
                                    ) {
                                        Icon(Icons.Outlined.Print, contentDescription = strings.printPdf, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onEditPurchase(p) },
                                        modifier = Modifier.testTag("edit_purchase_${p.id}")
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = if (isUrdu) "خریداری ترمیم" else "Edit purchase")
                                    }
                                    IconButton(
                                        onClick = { onDeletePurchase(p) },
                                        modifier = Modifier.testTag("delete_purchase_${p.id}")
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = if (isUrdu) "خریداری حذف کریں" else "Delete purchase", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                BusinessOperationsTab.EXPENSES -> {
                    val list = state.unifiedLedger.filter { !it.entry.isVoided && it.entry.type == BusinessLedgerType.BUSINESS_EXPENSE }
                        .filter {
                            val cat = it.entry.categoryId?.let { id -> categoryMap[id] }
                            q.isBlank() || it.entry.description.contains(q, true) ||
                                it.accountName.contains(q, true) ||
                                (cat?.name?.contains(q, true) == true)
                        }
                    val totalMatchingExpenses = list.sumOf { it.entry.amountMinor }

                    item {
                        GlassCard(cornerRadius = 18.dp, contentPadding = 14.dp, modifier = Modifier.testTag("expenses_total_card")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (isUrdu) "کل کاروباری اخراجات" else bStr.totalBusinessExpenses,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${list.size} ${if (isUrdu) "اندراجات" else "entries"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = MoneyFormat.format(totalMatchingExpenses, currency),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.expense
                                )
                            }
                        }
                    }

                    if (list.isEmpty()) {
                        item { EmptyStateCard(title = bStr.noEntriesYet, subtitle = bStr.quickExpense) }
                    } else {
                        items(list.distinctBy { it.entry.id }, key = { "exp_${it.entry.id}" }) { row ->
                            val e = row.entry
                            val cat = e.categoryId?.let { categoryMap[it] }
                            val icon = businessCategoryIcon(cat?.iconKey ?: "other", cat?.name ?: "")
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = row.accountName,
                                categoryLabel = cat?.let { if (isUrdu) it.nameUrdu else it.name } ?: "Expense",
                                leadingIcon = icon,
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = fin.expense,
                                onViewReceipt = onViewReceipt,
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
                        items(list.distinctBy { it.entry.id }, key = { "inc_${it.entry.id}" }) { row ->
                            val e = row.entry
                            val cat = e.categoryId?.let { categoryMap[it] }
                            val icon = businessCategoryIcon(cat?.iconKey ?: "commission", cat?.name ?: "")
                            LedgerEntryCard(
                                entry = e,
                                accountLabel = row.accountName,
                                categoryLabel = cat?.let { if (isUrdu) it.nameUrdu else it.name } ?: "Business Income",
                                leadingIcon = icon,
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = fin.income,
                                onViewReceipt = onViewReceipt,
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
                        items(list.distinctBy { it.entry.id }, key = { "led_${it.entry.id}" }) { row ->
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
                                leadingIcon = null,
                                runningBalanceMinor = row.runningCashBalanceMinor,
                                currency = currency,
                                isUrdu = isUrdu,
                                accentColor = typeColor,
                                onViewReceipt = onViewReceipt,
                                onEdit = { onEditLedgerEntry(e) },
                                onVoid = { onVoidLedgerEntry(e) }
                            )
                        }
                    }
                }

                BusinessOperationsTab.AUDIT -> {
                    val list = state.auditLog.filter {
                        q.isBlank() || it.summary.contains(q, true) || it.action.contains(q, true) ||
                            it.entityType.contains(q, true) || it.reason.contains(q, true)
                    }
                    if (list.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = if (isUrdu) "ابھی تک کوئی آڈٹ ریکارڈ نہیں" else "No audit events yet",
                                subtitle = if (isUrdu) "تمام نئی انٹریز، ترامیم اور وجوہات کے ساتھ حذف ریکارڈ یہاں محفوظ ہوتے ہیں۔" else "All Business creates, edits, adjustments and deletions with reasons are logged here."
                            )
                        }
                    } else {
                        items(list.distinctBy { it.id }, key = { "biz_audit_${it.id}" }) { audit ->
                            val canRestorePurchase = audit.entityType == "PURCHASE" &&
                                (audit.action == "DELETE" || audit.action == "VOID") &&
                                state.purchases.any { it.id == audit.entityId && it.isVoided }
                            val canRestoreSale = audit.entityType == "SALE" &&
                                (audit.action == "DELETE" || audit.action == "VOID") &&
                                state.sales.any { it.id == audit.entityId && it.isVoided }
                            val canRestoreLedger = audit.entityType != "PURCHASE" && audit.entityType != "SALE" &&
                                (audit.action == "DELETE" || audit.action == "VOID") &&
                                state.unifiedLedger.any { it.entry.id == audit.entityId && it.entry.isVoided }

                            GlassCard(cornerRadius = 16.dp, contentPadding = 12.dp, modifier = Modifier.testTag("audit_card_${audit.id}")) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "${audit.action} • ${audit.entityType}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (audit.action == "DELETE" || audit.action == "VOID") fin.expense else MaterialTheme.colorScheme.primary
                                    )
                                    Text(DateFormatUtil.formatDateTime(audit.timestamp, isUrdu), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(audit.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (audit.reason.isNotBlank()) {
                                    Text(
                                        text = (if (isUrdu) "وجہ: " else "Reason: ") + audit.reason,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = fin.warning
                                    )
                                }
                                if (audit.previousValues.isNotBlank()) {
                                    Text(
                                        text = (if (isUrdu) "پہلے: " else "Previous: ") + audit.previousValues,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (audit.updatedValues.isNotBlank()) {
                                    Text(
                                        text = (if (isUrdu) "تبدیل شدہ: " else "Updated: ") + audit.updatedValues,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (audit.previousAmountMinor != null || audit.newAmountMinor != null) {
                                    Text(
                                        text = "${audit.previousAmountMinor?.let { MoneyFormat.format(it, currency) } ?: "-"} -> ${audit.newAmountMinor?.let { MoneyFormat.format(it, currency) } ?: "-"}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canRestorePurchase || canRestoreSale || canRestoreLedger) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    OutlinedButton(
                                        onClick = {
                                            when {
                                                canRestorePurchase -> onRestorePurchase(audit.entityId)
                                                canRestoreSale -> onRestoreSale(audit.entityId)
                                                else -> onRestoreLedgerEntry(audit.entityId)
                                            }
                                        },
                                        modifier = Modifier.testTag("audit_restore_${audit.id}")
                                    ) {
                                        Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isUrdu) "ریکارڈ بحال کریں" else "Restore Record")
                                    }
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
    leadingIcon: ImageVector?,
    runningBalanceMinor: Long,
    currency: String,
    isUrdu: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onViewReceipt: (String) -> Unit,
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
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                if (leadingIcon != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(leadingIcon, contentDescription = categoryLabel, tint = accentColor, modifier = Modifier.size(18.dp))
                    }
                }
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
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!entry.receiptUri.isNullOrBlank()) {
                        ReceiptThumbnailBadge(
                            receiptUri = entry.receiptUri,
                            onClick = { onViewReceipt(entry.receiptUri) },
                            size = 34.dp
                        )
                    }
                    if (!entry.isVoided) {
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp).testTag("edit_ledger_${entry.id}")) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit entry", modifier = Modifier.size(17.dp))
                        }
                        IconButton(onClick = onVoid, modifier = Modifier.size(34.dp).testTag("void_ledger_${entry.id}")) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun trimQtyShort(qty: Double): String {
    val longVal = qty.toLong()
    return if (qty == longVal.toDouble()) longVal.toString() else qty.toString()
}
