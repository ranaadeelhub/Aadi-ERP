package com.example.business.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.business.db.CustomerEntity
import com.example.business.db.SupplierEntity
import com.example.business.repo.BusinessDateFilter
import com.example.business.ui.BusinessUiState
import com.example.business.ui.components.businessCategoryIcon
import com.example.i18n.LocalAppStrings
import com.example.ui.components.AnimatedGlassProgressBar
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.DonutSlice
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
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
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

    val chartPalette = listOf(
        fin.expense,
        fin.chartBlue,
        fin.warning,
        fin.chartTeal,
        fin.goldAccent,
        fin.deepBlue,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
    )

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

            item {
                GlassCard(cornerRadius = 18.dp, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUrdu) "کاروباری بیک اپ اور بحالی" else "Business Backup & Restore",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isUrdu) "اپنا تمام کاروباری ریکارڈ JSON میں محفوظ یا بحال کریں۔" else "Export or restore your isolated Business ledger as JSON.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(
                            onClick = onExportBackup,
                            modifier = Modifier.testTag("business_export_backup_button"),
                        ) { Text(if (isUrdu) "بیک اپ" else "Backup") }
                        OutlinedButton(
                            onClick = onImportBackup,
                            modifier = Modifier.testTag("business_restore_backup_button"),
                        ) { Text(if (isUrdu) "بحال" else "Restore") }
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
                                            text = if (isUrdu) {
                                                "موصول: ${MoneyFormat.format(alloc.totalReceivedMinor, currency)} • ادائیگی: ${MoneyFormat.format(alloc.totalPaidMinor, currency)}"
                                            } else {
                                                "Received: ${MoneyFormat.format(alloc.totalReceivedMinor, currency)} • Paid: ${MoneyFormat.format(alloc.totalPaidMinor, currency)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Cash Flow Report + Visual Bar Comparison
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.CASH_FLOW) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_cash_flow")) {
                            Text(
                                if (isUrdu) "حقیقی کیش فلو رپورٹ" else "Actual Cash Flow Statement",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            CashFlowComparisonChart(
                                inflowMinor = cf.totalCashInflowMinor,
                                outflowMinor = cf.totalCashOutflowMinor,
                                transfersMinor = cf.internalTransfersVolumeMinor,
                                currencyCode = currency,
                                isUrdu = isUrdu,
                                modifier = Modifier.testTag("business_cashflow_chart")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            ReportLine(
                                if (isUrdu) "کسٹمرز سے وصولیاں" else "Customer Payments Received",
                                MoneyFormat.format(cf.customerPaymentsReceivedMinor, currency),
                                fin.income
                            )
                            ReportLine(
                                if (isUrdu) "دیگر کاروباری آمدنی" else "Other Business Income Received",
                                MoneyFormat.format(cf.otherIncomeReceivedMinor, currency),
                                fin.income
                            )
                            ReportLine(
                                if (isUrdu) "کل کیش آمد" else "Total Cash Inflows",
                                MoneyFormat.format(cf.totalCashInflowMinor, currency),
                                fin.income,
                                bold = true
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            ReportLine(
                                if (isUrdu) "سپلائرز کو ادائیگیاں" else "Supplier Payments Paid",
                                MoneyFormat.format(cf.supplierPaymentsPaidMinor, currency),
                                fin.expense
                            )
                            ReportLine(
                                if (isUrdu) "کاروباری اخراجات" else "Operating Expenses Paid",
                                MoneyFormat.format(cf.operatingExpensesPaidMinor, currency),
                                fin.expense
                            )
                            ReportLine(
                                if (isUrdu) "فروخت واپسی کی رقم" else "Sales Return Cash Refunds",
                                MoneyFormat.format(cf.saleReturnRefundsMinor, currency),
                                fin.expense
                            )
                            ReportLine(
                                if (isUrdu) "کل کیش اخراج" else "Total Cash Outflows",
                                MoneyFormat.format(cf.totalCashOutflowMinor, currency),
                                fin.expense,
                                bold = true
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            ReportLine(
                                if (isUrdu) "خالص کیش فلو" else "Net Cash Flow",
                                MoneyFormat.format(cf.netCashFlowMinor, currency, showSign = true, isPositive = cf.netCashFlowMinor >= 0),
                                MaterialTheme.colorScheme.primary,
                                bold = true
                            )
                            ReportLine(
                                if (isUrdu) "کھاتوں کی اندرونی منتقلی (غیر جانبدار)" else "Internal Account Transfers (Neutral)",
                                MoneyFormat.format(cf.internalTransfersVolumeMinor, currency)
                            )
                        }
                    }
                }

                // 3. Daily Sales Report
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.DAILY_SALES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_daily_sales")) {
                            Text(
                                if (isUrdu) "روزانہ فروخت رپورٹ" else "Daily Sales Report",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.dailySales.isEmpty()) {
                                Text(
                                    if (isUrdu) "اس مدت میں کوئی فروخت ریکارڈ نہیں ہوئی۔" else "No sales recorded in this period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                reports.dailySales.take(20).forEach { row ->
                                    ReportLine(
                                        if (isUrdu) "${row.dateLabel} (${row.invoiceCount} انوائس)" else "${row.dateLabel} (${row.invoiceCount} inv)",
                                        "${if (isUrdu) "خالص" else "Net"} ${MoneyFormat.format(row.netSalesMinor, currency)}"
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
                            Text(
                                if (isUrdu) "ماہانہ فروخت رپورٹ" else "Monthly Sales Report",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.monthlySales.isEmpty()) {
                                Text(
                                    if (isUrdu) "اس مدت میں کوئی ماہانہ فروخت نہیں۔" else "No monthly sales in this period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                reports.monthlySales.forEach { row ->
                                    ReportLine(
                                        if (isUrdu) "${row.monthLabel} (${row.invoiceCount} انوائس)" else "${row.monthLabel} (${row.invoiceCount} inv)",
                                        "${if (isUrdu) "خالص" else "Net"} ${MoneyFormat.format(row.netSalesMinor, currency)}"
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
                            Text(
                                if (isUrdu) "خریداری رپورٹ (${reports.purchaseCount} بل)" else "Purchase Report (${reports.purchaseCount} invoices)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ReportLine(if (isUrdu) "سامان کا ٹوٹل" else "Goods Subtotal", MoneyFormat.format(reports.purchaseGoodsSubtotalMinor, currency))
                            ReportLine(if (isUrdu) "اضافی خریداری اخراجات" else "Additional Purchase Expenses", MoneyFormat.format(reports.purchaseAdditionalExpensesMinor, currency))
                            ReportLine(if (isUrdu) "کل خریداری" else "Total Purchases", MoneyFormat.format(reports.purchaseTotalMinor, currency), fin.warning, bold = true)
                            ReportLine(if (isUrdu) "ادا شدہ رقم" else "Paid on Period Purchases", MoneyFormat.format(reports.purchasePaidMinor, currency), fin.income)
                            ReportLine(if (isUrdu) "باقی واجب الادا" else "Remaining Payable", MoneyFormat.format(reports.purchaseRemainingPayableMinor, currency), fin.expense)
                        }
                    }
                }

                // 6. Expense Report with Category Donut Chart + Icons
                if (selectedReport == BusinessReportSection.ALL || selectedReport == BusinessReportSection.EXPENSES) {
                    item {
                        GlassCard(cornerRadius = 20.dp, contentPadding = 16.dp, modifier = Modifier.testTag("report_expenses")) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (isUrdu) "اخراجات کی رپورٹ (کیٹیگری کے مطابق)" else "Expense Report by Category",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    MoneyFormat.format(reports.totalExpensesMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.expense
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (reports.expenseBreakdown.isEmpty()) {
                                Text(
                                    if (isUrdu) "اس مدت میں کوئی کاروباری خرچ درج نہیں۔" else "No operating expenses recorded in this period.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                val slices = reports.expenseBreakdown.mapIndexed { idx, row ->
                                    DonutSlice(
                                        label = if (isUrdu) row.nameUr else row.nameEn,
                                        valueMinor = row.amountMinor,
                                        color = chartPalette[idx % chartPalette.size]
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    CategoryDonutChart(
                                        slices = slices,
                                        modifier = Modifier.size(124.dp).testTag("business_expense_donut_chart")
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        slices.take(5).forEachIndexed { idx, slice ->
                                            val row = reports.expenseBreakdown[idx]
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(slice.color)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = slice.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = "${row.sharePercent}%",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                                    color = slice.color
                                                )
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

                                reports.expenseBreakdown.forEachIndexed { idx, row ->
                                    val barColor = chartPalette[idx % chartPalette.size]
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = businessCategoryIcon(row.iconKey, row.nameEn),
                                                contentDescription = null,
                                                tint = barColor,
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
                                                color = barColor
                                            )
                                        }
                                        AnimatedGlassProgressBar(
                                            progress = row.sharePercent / 100f,
                                            height = 6.dp,
                                            fillColors = listOf(barColor, barColor.copy(alpha = 0.78f))
                                        )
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
                                Text(
                                    if (isUrdu) "کسٹمرز سے وصول طلب رقم" else "Customer Receivables",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    MoneyFormat.format(reports.totalReceivablesMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.warning
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.receivables.isEmpty()) {
                                Text(
                                    if (isUrdu) "تمام کسٹمرز کا حساب برابر ہے۔" else "All customer balances are settled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                reports.receivables.forEach { c ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (isUrdu) "${c.customer.name} (${c.unpaidInvoiceCount} واجب)" else "${c.customer.name} (${c.unpaidInvoiceCount} due)",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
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
                                Text(
                                    if (isUrdu) "سپلائرز کو واجب الادا رقم" else "Supplier Payables",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    MoneyFormat.format(reports.totalPayablesMinor, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = fin.expense
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (reports.payables.isEmpty()) {
                                Text(
                                    if (isUrdu) "تمام سپلائرز کی ادائیگی مکمل ہے۔" else "All supplier payables are settled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                reports.payables.forEach { s ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (isUrdu) "${s.supplier.name} (${s.unpaidPurchaseCount} باقی)" else "${s.supplier.name} (${s.unpaidPurchaseCount} due)",
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f)
                                        )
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

@Composable
private fun CashFlowComparisonChart(
    inflowMinor: Long,
    outflowMinor: Long,
    transfersMinor: Long,
    currencyCode: String,
    isUrdu: Boolean,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    val maxVal = maxOf(inflowMinor, outflowMinor, transfersMinor, 1L)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "biz_cf_bar_anim"
    )
    val bars = listOf(
        Triple(if (isUrdu) "آمد (Inflow)" else "Cash Inflow", inflowMinor, fin.income),
        Triple(if (isUrdu) "اخراج (Outflow)" else "Cash Outflow", outflowMinor, fin.expense),
        Triple(if (isUrdu) "منتقلی" else "Transfers", transfersMinor, fin.transfer),
    )

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val rowCount = bars.size
            val rowHeight = size.height / rowCount
            val barHeight = (rowHeight * 0.56f).coerceAtMost(26f)
            val maxW = (size.width - 8f).coerceAtLeast(1f)

            bars.forEachIndexed { idx, (_, value, barColor) ->
                val yTop = idx * rowHeight + (rowHeight - barHeight) / 2f
                // Track
                drawRoundRect(
                    color = barColor.copy(alpha = 0.14f),
                    topLeft = Offset(0f, yTop),
                    size = Size(maxW, barHeight),
                    cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
                )
                val fraction = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) * animProgress
                val w = if (value > 0L) (maxW * fraction).coerceAtLeast(12f) else 0f
                if (w > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(0f, yTop),
                        size = Size(w, barHeight),
                        cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            bars.forEach { (label, value, dotColor) ->
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = MoneyFormat.format(value, currencyCode),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = dotColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
