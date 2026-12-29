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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.repo.FinanceAnalytics
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfReportGenerator
import com.example.ui.FinanceUiState
import com.example.ui.components.FamilyMemberAvatar
import com.example.ui.components.FamilyRelationType
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.util.Calendar

private enum class StatementPeriodPreset {
    THIS_MONTH, LAST_MONTH, ALL_TIME, CUSTOM
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MemberStatementDialog(
    member: FamilyMemberEntity,
    state: FinanceUiState,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val context = LocalContext.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode

    var preset by remember { mutableStateOf(StatementPeriodPreset.ALL_TIME) }
    val now = remember { System.currentTimeMillis() }
    val (thisMonthStart, thisMonthEnd) = remember(now) { DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(now)) }
    val (lastMonthStart, lastMonthEnd) = remember(now) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.MONTH, -1)
        }
        DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(cal.timeInMillis))
    }

    var customStart by remember { mutableLongStateOf(thisMonthStart) }
    var customEnd by remember { mutableLongStateOf(now) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    val (startMillis, endMillis) = when (preset) {
        StatementPeriodPreset.THIS_MONTH -> thisMonthStart to (thisMonthEnd - 1L)
        StatementPeriodPreset.LAST_MONTH -> lastMonthStart to (lastMonthEnd - 1L)
        StatementPeriodPreset.ALL_TIME -> null to null
        StatementPeriodPreset.CUSTOM -> {
            val s = DateFormatUtil.startOfTodayMillis(minOf(customStart, customEnd))
            val e = DateFormatUtil.startOfTodayMillis(maxOf(customStart, customEnd)) + 86_399_999L
            s to e
        }
    }

    val report = remember(member, startMillis, endMillis, state.accounts, state.transactions, state.splitsByTxId, state.loans) {
        val allSplits = state.splitsByTxId.values.flatten()
        FinanceAnalytics.computeMemberStatement(
            member = member,
            startMillis = startMillis,
            endMillis = endMillis,
            accounts = state.accounts,
            transactions = state.transactions,
            splits = allSplits,
            loans = state.loans
        )
    }

    val groupedByDate = remember(report.entries, isUrdu) {
        report.entries.groupBy { DateFormatUtil.formatDate(it.dateTimeMillis, isUrdu) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                listOf(finColors.heroStart, finColors.heroEnd)
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FamilyMemberAvatar(member = member, size = 48.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${strings.redesign.glass.brandTitle} • ${strings.memberStatement}",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                member.name,
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val relLabel = member.relationship.ifBlank {
                                val relType = FamilyRelationType.fromRelationship(member.relationship)
                                if (isUrdu) relType.labelUr else relType.labelEn
                            }
                            Text(
                                "$relLabel • #MEM-${member.id}",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = strings.cancel, tint = Color.White)
                        }
                    }
                }
            },
            bottomBar = {
                Surface(tonalElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val file = PdfReportGenerator.generateMemberStatementPdf(context, report, currency, isUrdu)
                                    PdfReportGenerator.printPdfFile(context, file, "BATVIO Statement ${member.name}")
                                }.onFailure { onMessage(it.message ?: "Print failed") }
                            },
                            modifier = Modifier.weight(1f).testTag("statement_print_pdf_button")
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.printPdf, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    val file = PdfReportGenerator.generateMemberStatementPdf(context, report, currency, isUrdu)
                                    PdfReportGenerator.sharePdfFile(context, file, strings.exportPdfStatement)
                                }.onFailure { onMessage(it.message ?: "Export failed") }
                            },
                            modifier = Modifier.weight(1f).testTag("statement_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(strings.exportPdfStatement, maxLines = 1)
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Spacer(Modifier.height(4.dp)) }

                // Member Info & Metadata Card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${member.name} (${member.relationship})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = if (member.isDeleted) MaterialTheme.colorScheme.errorContainer else finColors.incomeContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (member.isDeleted) strings.deletedMembersHistoryTab else strings.activeMembersTab,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (member.isDeleted) MaterialTheme.colorScheme.error else finColors.income,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                "Member ID: #MEM-${member.id} • Generated: ${DateFormatUtil.formatDateTime(report.generatedAtMillis, isUrdu)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (member.isDeleted && !member.deletionReason.isNullOrBlank()) {
                                Text(
                                    "${strings.deletionReasonLabel}: ${member.deletionReason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Date Range Filters
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = preset == StatementPeriodPreset.ALL_TIME,
                            onClick = { preset = StatementPeriodPreset.ALL_TIME },
                            label = { Text(strings.periodAllTime) }
                        )
                        FilterChip(
                            selected = preset == StatementPeriodPreset.THIS_MONTH,
                            onClick = { preset = StatementPeriodPreset.THIS_MONTH },
                            label = { Text(strings.periodThisMonth) }
                        )
                        FilterChip(
                            selected = preset == StatementPeriodPreset.LAST_MONTH,
                            onClick = { preset = StatementPeriodPreset.LAST_MONTH },
                            label = { Text(strings.periodLastMonth) }
                        )
                        FilterChip(
                            selected = preset == StatementPeriodPreset.CUSTOM,
                            onClick = { preset = StatementPeriodPreset.CUSTOM },
                            label = { Text(strings.periodCustom) }
                        )
                    }
                    if (preset == StatementPeriodPreset.CUSTOM) {
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pickingStart = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("${strings.fromDateLabel}: ${DateFormatUtil.formatDate(customStart, isUrdu)}", maxLines = 1)
                            }
                            OutlinedButton(onClick = { pickingEnd = true }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("${strings.toDateLabel}: ${DateFormatUtil.formatDate(customEnd, isUrdu)}", maxLines = 1)
                            }
                        }
                    }
                }

                // Financial Summary Grid — prominently shows Money Given, Received & Outstanding Balance
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatementStatBox(
                                label = if (isUrdu) "دی گئی رقم" else "Money Given",
                                value = MoneyFormat.format(report.totalPaidMinor, currency),
                                color = finColors.expense,
                                modifier = Modifier.weight(1f)
                            )
                            StatementStatBox(
                                label = if (isUrdu) "وصول شدہ رقم" else "Money Received",
                                value = MoneyFormat.format(report.totalReceivedMinor, currency),
                                color = finColors.income,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatementStatBox(
                                label = if (isUrdu) "بقایا / کل بیلنس" else "Outstanding Balance",
                                value = MoneyFormat.format(report.closingBalanceMinor, currency),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            StatementStatBox(
                                label = strings.openingBalance,
                                value = MoneyFormat.format(report.openingBalanceMinor, currency),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatementStatBox(
                                label = strings.totalIncomeLabel,
                                value = MoneyFormat.format(report.totalIncomeMinor, currency),
                                color = finColors.income,
                                modifier = Modifier.weight(1f)
                            )
                            StatementStatBox(
                                label = strings.totalExpensesLabel,
                                value = MoneyFormat.format(report.totalExpensesMinor, currency),
                                color = finColors.expense,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Detailed Chronological Date-Wise Entries
                if (report.entries.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.noTransactionsYet,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    groupedByDate.forEach { (dateHeader, dayEntries) ->
                        item(key = "hdr_$dateHeader") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = dateHeader,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        itemsIndexed(dayEntries, key = { idx, it -> "st_${it.txId}_${it.runningBalanceMinor}_$idx" }) { _, entry ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenReceipt(entry.transaction) }
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#TX-${entry.txId} • ${DateFormatUtil.formatDateTime(entry.dateTimeMillis, isUrdu)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Icon(
                                            Icons.AutoMirrored.Filled.ReceiptLong,
                                            contentDescription = strings.pdfReceipt,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.height(16.dp)
                                        )
                                    }
                                    Text(entry.description, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${if (isUrdu) entry.typeLabelUr else entry.typeLabelEn} • ${entry.accountName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(strings.moneyReceivedLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                if (entry.moneyInMinor > 0L) MoneyFormat.format(entry.moneyInMinor, currency) else "—",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                color = if (entry.moneyInMinor > 0L) finColors.income else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column {
                                            Text(strings.moneyPaidLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                if (entry.moneyOutMinor > 0L) MoneyFormat.format(entry.moneyOutMinor, currency) else "—",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                color = if (entry.moneyOutMinor > 0L) finColors.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(strings.runningBalanceLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                MoneyFormat.format(entry.runningBalanceMinor, currency),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (pickingStart) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customStart)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { customStart = it }
                    pickingStart = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { pickingStart = false }) { Text(strings.cancel) } }
        ) { DatePicker(state = dpState) }
    }

    if (pickingEnd) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customEnd)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { customEnd = it }
                    pickingEnd = false
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { pickingEnd = false }) { Text(strings.cancel) } }
        ) { DatePicker(state = dpState) }
    }
}

@Composable
private fun StatementStatBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = color,
                maxLines = 1
            )
        }
    }
}
