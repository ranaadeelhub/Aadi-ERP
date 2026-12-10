package com.example.business.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.business.db.CustomerEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.BusinessDateFilter
import com.example.business.ui.BusinessUiState
import com.example.i18n.LocalAppStrings
import com.example.ui.components.AnimatedGlassProgressBar
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

enum class BusinessReportSection(val labelEn: String, val labelUr: String) {
    ALL("All Reports", "تمام رپورٹس"),
    PNL("Profit & Loss", "نفع و نقصان"),
    CASH_FLOW("Cash Flow", "کیش فلو"),
    DAILY_SALES("Daily Sales", "روزانہ فروخت"),
    MONTHLY_SALES("Monthly Sales", "ماہانہ فروخت"),
    PURCHASES("Purchases", "خریداری"),
    EXPENSES("Expenses", "اخراجات"),
    RECEIVABLES("Receivables", "وصول طلب"),
    PAYABLES("Payables", "واجب الادا"),
}

@Composable
fun BusinessReportsScreen(
    state: BusinessUiState,
    onSelectDateFilter: (BusinessDateFilter, Long?, Long?) -> Unit,
    onExportFinancialPdf: (String, Boolean) -> Unit,
    onOpenCustomerStatement: (CustomerEntity) -> Unit,
    onOpenSupplierStatement: (SupplierEntity) -> Unit,
    onExportBusinessBackup: (Uri, Boolean, String) -> Unit,
    onPrepareBusinessImport: (Uri) -> Unit,
    onConfirmBusinessImport: (Boolean, String) -> Unit,
    onDismissBusinessImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val fin = LocalFinanceColors.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu

    var selectedReport by remember { mutableStateOf(BusinessReportSection.ALL) }
    var showEncExportDialog by remember { mutableStateOf(false) }
    var exportPassphrase by rememberSaveable { mutableStateOf("") }
    var importPassphrase by rememberSaveable { mutableStateOf("") }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { onExportBusinessBackup(it, false, "") }
    }
    val exportEncLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val pass = exportPassphrase
        exportPassphrase = ""
        uri?.let { onExportBusinessBackup(it, true, pass) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { onPrepareBusinessImport(it) }
    }

    val reports = state.reports
    val periodLabel = remember(state.dateFilter, state.customStartMillis, state.customEndMillis, isUrdu) {
        when (state.dateFilter) {
            BusinessDateFilter.DAILY -> bStr.filterDaily
            BusinessDateFilter.WEEKLY -> bStr.filterWeekly
            BusinessDateFilter.MONTHLY -> bStr.filterMonthly
            BusinessDateFilter.YEARLY -> bStr.filterYearly
            BusinessDateFilter.CUSTOM_DATE -> {
                val s = state.customStartMillis?.let { DateFormatUtil.formatDate(it, isUrdu) } ?: ""
                val e = state.customEndMillis?.let { DateFormatUtil.formatDate(it, isUrdu) } ?: ""
                "$s - $e"
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("business_reports_list"),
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
                        text = bStr.navReports,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { onExportFinancialPdf(periodLabel, false) },
                            modifier = Modifier.testTag("business_export_report_pdf")
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("PDF")
                        }
                        IconButton(onClick = { onExportFinancialPdf(periodLabel, true) }) {
                            Icon(Icons.Outlined.Print, contentDescription = strings.printPdf, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Period filter strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        BusinessDateFilter.DAILY to bStr.filterDaily,
                        BusinessDateFilter.WEEKLY to bStr.filterWeekly,
                        BusinessDateFilter.MONTHLY to bStr.filterMonthly,
                        BusinessDateFilter.YEARLY to bStr.filterYearly,
                    ).forEach { (f, lbl) ->
                        GlassPillChip(
                            label = lbl,
                            selected = state.dateFilter == f,
                            onClick = { onSelectDateFilter(f, null, null) }
                        )
                    }
                }
            }

            // Report selector strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BusinessReportSection.entries.forEach { sec ->
                        GlassPillChip(
                            label = if (isUrdu) sec.labelUr else sec.labelEn,
                            selected = selectedReport == sec,
                            onClick = { selectedReport = sec },
                            modifier = Modifier.testTag("report_chip_${sec.name}")
                        )
                    }
                }
            }

            if (reports != null) {
                val pnl = reports.profitAndLoss
                val cf = reports.cashFlow

                // Cash Flow vs Accrual Profit Distinction Card
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.PNL || selectedReport == BusinessReportSection.CASH_FLOW) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("pnl_vs_cashflow_card")) {
                            Text("Accrual Profit vs Actual Cash Flow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(bStr.accrualVsCashNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bStr.netProfit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        MoneyFormat.format(pnl.accrualNetProfitMinor, currency, showSign = true, isPositive = pnl.accrualNetProfitMinor >= 0),
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                        color = if (pnl.accrualNetProfitMinor >= 0L) fin.income else fin.expense
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bStr.actualCashFlow, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        MoneyFormat.format(cf.netCashFlowMinor, currency, showSign = true, isPositive = cf.netCashFlowMinor >= 0),
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                        color = if (cf.netCashFlowMinor >= 0L) MaterialTheme.colorScheme.primary else fin.expense
                                    )
                                }
                            }
                        }
                    }
                }

                // 1. Profit & Loss Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.PNL) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_pnl")) {
                            Text("Profit & Loss Statement (Accrual)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            ReportLine("Gross Sales", MoneyFormat.format(pnl.grossSalesMinor, currency))
                            ReportLine("Less: Sales Returns", MoneyFormat.format(pnl.salesReturnsMinor, currency), fin.expense)
                            ReportLine("Net Sales", MoneyFormat.format(pnl.netSalesMinor, currency), MaterialTheme.colorScheme.primary)
                            ReportLine("Other Business Income", MoneyFormat.format(pnl.otherIncomeMinor, currency), fin.income)
                            ReportLine("Less: Cost of Goods Sold (COGS)", MoneyFormat.format(pnl.cogsMinor, currency), fin.warning)
                            ReportLine("Gross Profit", MoneyFormat.format(pnl.grossProfitMinor, currency), fin.income)
                            ReportLine("Less: Operating Expenses", MoneyFormat.format(pnl.operatingExpensesMinor, currency), fin.expense)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            ReportLine(
                                "Accrual Net Profit",
                                MoneyFormat.format(pnl.accrualNetProfitMinor, currency, showSign = true, isPositive = pnl.accrualNetProfitMinor >= 0),
                                if (pnl.accrualNetProfitMinor >= 0L) fin.income else fin.expense,
                                bold = true
                            )
                        }
                    }
                }

                // 2. Cash Flow Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.CASH_FLOW) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_cash_flow")) {
                            Text("Actual Cash Flow Statement", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            ReportLine("Customer Payments Received", MoneyFormat.format(cf.customerPaymentsReceivedMinor, currency), fin.income)
                            ReportLine("Other Business Income Received", MoneyFormat.format(cf.otherIncomeReceivedMinor, currency), fin.income)
                            ReportLine("Total Cash Inflows", MoneyFormat.format(cf.totalCashInflowMinor, currency), fin.income, bold = true)
                            Spacer(modifier = Modifier.height(4.dp))
                            ReportLine("Supplier Payments Paid", MoneyFormat.format(cf.supplierPaymentsPaidMinor, currency), fin.expense)
                            ReportLine("Operating Expenses Paid", MoneyFormat.format(cf.operatingExpensesPaidMinor, currency), fin.expense)
                            ReportLine("Sales Return Cash Refunds", MoneyFormat.format(cf.saleReturnRefundsMinor, currency), fin.expense)
                            ReportLine("Total Cash Outflows", MoneyFormat.format(cf.totalCashOutflowMinor, currency), fin.expense, bold = true)
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            ReportLine(
                                "Net Actual Cash Flow",
                                MoneyFormat.format(cf.netCashFlowMinor, currency, showSign = true, isPositive = cf.netCashFlowMinor >= 0),
                                MaterialTheme.colorScheme.primary,
                                bold = true
                            )
                            ReportLine("Internal Account Transfers (Neutral)", MoneyFormat.format(cf.internalTransfersVolumeMinor, currency))
                        }
                    }
                }

                // 3. Daily Sales Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.DAILY_SALES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_daily_sales")) {
                            Text("Daily Sales Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.dailySales.isEmpty()) {
                                Text("No sales recorded in this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.dailySales.take(20).forEach { row ->
                                    ReportLine(
                                        "${row.dateLabel} (${row.invoiceCount} inv)",
                                        "Net ${MoneyFormat.format(row.netSalesMinor, currency)}"
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Monthly Sales Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.MONTHLY_SALES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_monthly_sales")) {
                            Text("Monthly Sales Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.monthlySales.isEmpty()) {
                                Text("No monthly sales in this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.monthlySales.forEach { row ->
                                    ReportLine(
                                        "${row.monthLabel} (${row.invoiceCount} inv)",
                                        "Net ${MoneyFormat.format(row.netSalesMinor, currency)}"
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Purchase Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.PURCHASES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_purchases")) {
                            Text("Purchase Report (${reports.purchaseCount} invoices)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            ReportLine("Goods Subtotal", MoneyFormat.format(reports.purchaseGoodsSubtotalMinor, currency))
                            ReportLine("Additional Purchase Expenses", MoneyFormat.format(reports.purchaseAdditionalExpensesMinor, currency))
                            ReportLine("Total Purchases", MoneyFormat.format(reports.purchaseTotalMinor, currency), fin.warning, bold = true)
                            ReportLine("Paid on Period Purchases", MoneyFormat.format(reports.purchasePaidMinor, currency), fin.income)
                            ReportLine("Remaining Payable", MoneyFormat.format(reports.purchaseRemainingPayableMinor, currency), fin.expense)
                        }
                    }
                }

                // 6. Expense Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.EXPENSES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_expenses")) {
                            Text("Expense Report by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.expenseBreakdown.isEmpty()) {
                                Text("No operating expenses recorded in this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.expenseBreakdown.forEach { row ->
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        ReportLine(
                                            "${if (isUrdu) row.nameUr else row.nameEn} (${row.sharePercent}%)",
                                            MoneyFormat.format(row.amountMinor, currency),
                                            fin.expense
                                        )
                                        AnimatedGlassProgressBar(progress = row.sharePercent / 100f, height = 6.dp)
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Customer Receivables Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.RECEIVABLES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_receivables")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Customer Receivables", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    MoneyFormat.format(reports.totalReceivablesMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.warning
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.receivables.isEmpty()) {
                                Text("All customer balances are settled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.receivables.forEach { c ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${c.customer.name} (${c.unpaidInvoiceCount} due)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { onOpenCustomerStatement(c.customer) }) {
                                            Text(MoneyFormat.format(c.outstandingBalanceMinor, currency), fontFamily = JetBrainsMonoFamily)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Supplier Payables Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.PAYABLES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_payables")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Supplier Payables", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    MoneyFormat.format(reports.totalPayablesMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.expense
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.payables.isEmpty()) {
                                Text("All supplier payables are settled.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.payables.forEach { s ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${s.supplier.name} (${s.unpaidPurchaseCount} due)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { onOpenSupplierStatement(s.supplier) }) {
                                            Text(MoneyFormat.format(s.outstandingPayableMinor, currency), fontFamily = JetBrainsMonoFamily)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Isolated Business Backup & Restore Card (Separate from Personal Finance + Drive-ready scope)
            item {
                GlassCard(cornerRadius = 22.dp, contentPadding = 16.dp, modifier = Modifier.testTag("business_backup_card")) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(bStr.businessBackupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Exports only Business data (Sales, Purchases, Customers, Suppliers, Ledger & Audit) with scope=BUSINESS for safe offline restore or future Google Drive sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { exportJsonLauncher.launch("aadi_erp_business_backup.json") },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("business_export_json_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("JSON", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showEncExportDialog = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("business_export_ffbak_button")
                            ) {
                                Text(".ffbak", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("business_import_button")
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEncExportDialog) {
        AlertDialog(
            onDismissRequest = {
                exportPassphrase = ""
                showEncExportDialog = false
            },
            title = { Text(bStr.exportBusinessEncrypted) },
            text = {
                OutlinedTextField(
                    value = exportPassphrase,
                    onValueChange = { exportPassphrase = it },
                    label = { Text(strings.passphraseLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = exportPassphrase.isNotBlank(),
                    onClick = {
                        showEncExportDialog = false
                        exportEncLauncher.launch("aadi_erp_business_secure.ffbak")
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = {
                    exportPassphrase = ""
                    showEncExportDialog = false
                }) { Text(strings.cancel) }
            }
        )
    }

    state.pendingImport?.let { pending ->
        AlertDialog(
            onDismissRequest = onDismissBusinessImport,
            title = { Text(bStr.importBusinessBackup) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Personal Finance records will NOT be touched. Choose whether to merge into or replace Business records.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (pending.isEncrypted) {
                        OutlinedTextField(
                            value = importPassphrase,
                            onValueChange = { importPassphrase = it },
                            label = { Text(strings.passphraseLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !pending.isEncrypted || importPassphrase.isNotBlank(),
                    onClick = {
                        val p = importPassphrase
                        importPassphrase = ""
                        onConfirmBusinessImport(false, p)
                    }
                ) { Text(strings.mergeSkipDuplicates) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        enabled = !pending.isEncrypted || importPassphrase.isNotBlank(),
                        onClick = {
                            val p = importPassphrase
                            importPassphrase = ""
                            onConfirmBusinessImport(true, p)
                        }
                    ) { Text(strings.replaceAllData) }
                    TextButton(onClick = onDismissBusinessImport) { Text(strings.cancel) }
                }
            }
        )
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall).copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = valueColor
        )
    }
}
