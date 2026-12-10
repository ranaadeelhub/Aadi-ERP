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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.business.db.CustomerEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.BusinessDateFilter
import com.example.business.ui.BusinessUiState
import com.example.business.ui.components.businessCategoryIcon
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
    ALLOCATION("Money Allocation", "رقم کی تقسیم"),
    CASH_FLOW("Cash Flow", "کیش فلو"),
    DAILY_SALES("Daily Sales", "روزانہ فروخت"),
    MONTHLY_SALES("Monthly Sales", "ماہانہ فروخت"),
    PURCHASES("Purchases", "خریداری"),
    EXPENSES("Expenses", "اخراجات"),
    RECEIVABLES("Receivables", "وصول طلب"),
    PAYABLES("Payables", "واجب الادا"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessReportsScreen(
    state: BusinessUiState,
    onSelectDateFilter: (BusinessDateFilter, Long?, Long?) -> Unit,
    onExportFinancialPdf: (String, Boolean) -> Unit,
    onOpenCustomerStatement: (CustomerEntity) -> Unit,
    onOpenSupplierStatement: (SupplierEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val fin = LocalFinanceColors.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu

    var selectedReport by remember { mutableStateOf(BusinessReportSection.ALL) }
    var showCustomRangePicker by remember { mutableStateOf(false) }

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

            // Period filter strip (Daily, Weekly, Monthly, Yearly, Custom Date)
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
                        BusinessDateFilter.CUSTOM_DATE to bStr.filterCustom,
                    ).forEach { (f, lbl) ->
                        GlassPillChip(
                            label = lbl,
                            selected = state.dateFilter == f,
                            onClick = {
                                if (f == BusinessDateFilter.CUSTOM_DATE) {
                                    showCustomRangePicker = true
                                } else {
                                    onSelectDateFilter(f, null, null)
                                }
                            }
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
                val cf = reports.cashFlow

                // 1. Money Allocation & Account Balances Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.ALLOCATION) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_money_allocation")) {
                            Text(
                                if (isUrdu) "رقم کی تقسیم اور کھاتوں کا بیلنس" else "Money Allocation & Account Balances",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(bStr.accrualVsCashNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(8.dp))
                            ReportLine(
                                if (isUrdu) "دستیاب کل بیلنس" else "Total Available Balance",
                                MoneyFormat.format(reports.totalAvailableBalanceMinor, currency),
                                MaterialTheme.colorScheme.primary,
                                bold = true
                            )
                            ReportLine(
                                if (isUrdu) "خریداری و اخراجات (کل خرچ)" else "Invested & Spent (Purchases + Expenses)",
                                MoneyFormat.format(reports.totalInvestedSpentMinor, currency),
                                fin.warning
                            )
                            if (reports.accountAllocations.isNotEmpty()) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                reports.accountAllocations.filter { !it.account.isArchived }.forEach { alloc ->
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        ReportLine(
                                            alloc.account.name,
                                            MoneyFormat.format(alloc.currentBalanceMinor, currency),
                                            if (alloc.currentBalanceMinor >= 0L) fin.income else fin.expense,
                                            bold = true
                                        )
                                        Text(
                                            text = "Received: ${MoneyFormat.format(alloc.totalReceivedMinor, currency)} • Paid: ${MoneyFormat.format(alloc.totalPaidMinor, currency)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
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
                                "Net Cash Flow",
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

                // 6. Expense Report with Category Icons
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.EXPENSES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_expenses")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Expense Report by Category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    MoneyFormat.format(reports.totalExpensesMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.expense
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.expenseBreakdown.isEmpty()) {
                                Text("No operating expenses recorded in this period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                reports.expenseBreakdown.forEach { row ->
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = businessCategoryIcon(row.iconKey, row.nameEn),
                                                contentDescription = null,
                                                tint = fin.expense,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${if (isUrdu) row.nameUr else row.nameEn} (${row.sharePercent}%)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = MoneyFormat.format(row.amountMinor, currency),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = fin.expense
                                            )
                                        }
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
        }
    }

    if (showCustomRangePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = state.customStartMillis,
            initialSelectedEndDateMillis = state.customEndMillis,
        )
        DatePickerDialog(
            onDismissRequest = { showCustomRangePicker = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedStartDateMillis != null && pickerState.selectedEndDateMillis != null,
                    onClick = {
                        onSelectDateFilter(
                            BusinessDateFilter.CUSTOM_DATE,
                            pickerState.selectedStartDateMillis,
                            pickerState.selectedEndDateMillis
                        )
                        showCustomRangePicker = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCustomRangePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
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
