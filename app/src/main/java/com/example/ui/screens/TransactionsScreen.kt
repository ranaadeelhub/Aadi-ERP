package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfReportGenerator
import com.example.ui.FinanceUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.util.Calendar

enum class TxSortOrder {
    DATE_DESC, AMOUNT_DESC, AMOUNT_ASC
}

enum class TxDateRange {
    ALL, TODAY, THIS_WEEK, THIS_MONTH, LAST_MONTH
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: FinanceUiState,
    onEditTransaction: (TransactionEntity) -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onRestoreTransaction: (TransactionEntity) -> Unit,
    onBack: (() -> Unit)? = null,
    onMessage: (String) -> Unit = {},
    initialFilterType: TransactionType? = null,
    ledgerTitleOverride: String? = null,
    onAddEntry: ((TransactionType) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val fin = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode

    var query by remember { mutableStateOf("") }
    var filterType by remember(initialFilterType) { mutableStateOf(initialFilterType) }
    var dateRange by remember { mutableStateOf(TxDateRange.ALL) }
    var filterAccountId by remember { mutableStateOf<Long?>(null) }
    var filterCategoryId by remember { mutableStateOf<Long?>(null) }
    var filterMemberId by remember { mutableStateOf<Long?>(null) }
    var sortOrder by remember { mutableStateOf(TxSortOrder.DATE_DESC) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showAuditSheet by remember { mutableStateOf(false) }

    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val memberMap = state.allMembersById

    val dateBounds = remember(dateRange, state.currentMonthKey) {
        when (dateRange) {
            TxDateRange.ALL -> null
            TxDateRange.TODAY -> {
                val cal = Calendar.getInstance()
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                start to (start + 24L * 60L * 60L * 1000L)
            }
            TxDateRange.THIS_WEEK -> {
                val cal = Calendar.getInstance()
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                start to (start + 7L * 24L * 60L * 60L * 1000L)
            }
            TxDateRange.THIS_MONTH -> DateFormatUtil.monthBoundsMillis(state.currentMonthKey)
            TxDateRange.LAST_MONTH -> {
                val cal = Calendar.getInstance()
                cal.add(Calendar.MONTH, -1)
                DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(cal.timeInMillis))
            }
        }
    }

    val filtered = remember(
        state.transactions, query, filterType, dateBounds, filterAccountId, filterCategoryId, filterMemberId, sortOrder, memberMap
    ) {
        val q = query.trim().lowercase()
        val list = state.transactions.filter { tx ->
            (filterType == null || tx.type == filterType) &&
                (dateBounds == null || tx.timestamp in dateBounds.first until dateBounds.second) &&
                (filterAccountId == null || tx.accountId == filterAccountId || tx.toAccountId == filterAccountId) &&
                (filterCategoryId == null || tx.categoryId == filterCategoryId) &&
                (filterMemberId == null || tx.memberId == filterMemberId ||
                    (state.splitsByTxId[tx.id]?.any { it.memberId == filterMemberId } == true)) &&
                (q.isEmpty() ||
                    tx.note.lowercase().contains(q) ||
                    tx.reference.lowercase().contains(q) ||
                    tx.transferReference.lowercase().contains(q) ||
                    (catMap[tx.categoryId]?.name?.lowercase()?.contains(q) == true) ||
                    (memberMap[tx.memberId]?.name?.lowercase()?.contains(q) == true) ||
                    (accountMap[tx.accountId]?.name?.lowercase()?.contains(q) == true))
        }
        when (sortOrder) {
            TxSortOrder.DATE_DESC -> list.sortedWith(compareByDescending<TransactionEntity> { it.timestamp }.thenByDescending { it.id })
            TxSortOrder.AMOUNT_DESC -> list.sortedByDescending { it.amountMinor }
            TxSortOrder.AMOUNT_ASC -> list.sortedBy { it.amountMinor }
        }
    }

    val filteredTotalMinor = remember(filtered) { filtered.sumOf { it.amountMinor } }
    val resolvedTitle = ledgerTitleOverride ?: when (filterType) {
        TransactionType.INCOME -> if (isUrdu) "آمدنی لیجر" else "Income Ledger"
        TransactionType.EXPENSE -> if (isUrdu) "اخراجات لیجر" else "Expense Ledger"
        else -> strings.transactionsTitle
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onBack != null) {
                            Surface(
                                shape = CircleShape,
                                color = fin.glassSurface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, fin.glassBorder),
                                modifier = Modifier.size(44.dp)
                            ) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("tx_back_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = strings.back,
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        Text(
                            text = resolvedTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = fin.glassSurface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, fin.glassBorder),
                                modifier = Modifier.size(44.dp)
                            ) {
                                IconButton(
                                    onClick = { showExportMenu = true },
                                    modifier = Modifier.testTag("tx_export_menu_button")
                                ) {
                                    Icon(Icons.Filled.FileDownload, contentDescription = strings.personalUpgrade.ledgerExportPdf)
                                }
                            }
                            DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.personalUpgrade.ledgerExportPdf) },
                                    onClick = {
                                        showExportMenu = false
                                        val filterLbl = filterType?.name ?: strings.filterAll
                                        runCatching {
                                            val file = PdfReportGenerator.generateTransactionsLedgerPdf(
                                                context, filterLbl, filtered, accountMap, catMap, memberMap, currency, isUrdu
                                            )
                                            PdfReportGenerator.sharePdfFile(context, file, strings.personalUpgrade.ledgerExportPdf)
                                        }.onFailure { onMessage(it.message ?: "PDF export failed") }
                                    },
                                    modifier = Modifier.testTag("tx_export_pdf_item")
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.personalUpgrade.ledgerPrintPdf) },
                                    onClick = {
                                        showExportMenu = false
                                        val filterLbl = filterType?.name ?: strings.filterAll
                                        runCatching {
                                            val file = PdfReportGenerator.generateTransactionsLedgerPdf(
                                                context, filterLbl, filtered, accountMap, catMap, memberMap, currency, isUrdu
                                            )
                                            PdfReportGenerator.printPdfFile(context, file, "Aadi-ERP Ledger")
                                        }.onFailure { onMessage(it.message ?: "PDF print failed") }
                                    },
                                    modifier = Modifier.testTag("tx_print_pdf_item")
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.personalUpgrade.ledgerExportCsv) },
                                    onClick = {
                                        showExportMenu = false
                                        runCatching {
                                            val file = PdfReportGenerator.generateTransactionsCsvFile(
                                                context, filtered, accountMap, catMap, memberMap, currency
                                            )
                                            PdfReportGenerator.shareCsvFile(context, file, strings.personalUpgrade.ledgerExportCsv)
                                        }.onFailure { onMessage(it.message ?: "CSV export failed") }
                                    },
                                    modifier = Modifier.testTag("tx_export_csv_item")
                                )
                            }
                        }
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = fin.glassSurface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, fin.glassBorder),
                                modifier = Modifier.size(44.dp)
                            ) {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = strings.sortDateDesc)
                                }
                            }
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(strings.sortDateDesc) },
                                    onClick = { sortOrder = TxSortOrder.DATE_DESC; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortAmountDesc) },
                                    onClick = { sortOrder = TxSortOrder.AMOUNT_DESC; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortAmountAsc) },
                                    onClick = { sortOrder = TxSortOrder.AMOUNT_ASC; showSortMenu = false }
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = fin.glassSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, fin.glassBorder),
                            modifier = Modifier.size(44.dp)
                        ) {
                            IconButton(onClick = { showAuditSheet = true }) {
                                Icon(Icons.Filled.History, contentDescription = strings.auditHistory)
                            }
                        }
                    }
                }
            }

            // Total Summary Banner & colorful + Entry button
            item {
                val summaryGradient = when (filterType) {
                    TransactionType.INCOME -> listOf(Color(0xFF047857), Color(0xFF10B981))
                    TransactionType.EXPENSE -> listOf(Color(0xFFDC2626), Color(0xFFF43F5E))
                    else -> listOf(fin.heroStart, fin.heroEnd)
                }
                val entryTargetType = when (filterType) {
                    TransactionType.INCOME -> TransactionType.INCOME
                    TransactionType.EXPENSE -> TransactionType.EXPENSE
                    else -> TransactionType.EXPENSE
                }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth().testTag("ledger_summary_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(summaryGradient))
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when (filterType) {
                                    TransactionType.INCOME -> if (isUrdu) "کل آمدنی" else "Total Income"
                                    TransactionType.EXPENSE -> if (isUrdu) "کل اخراجات" else "Total Expenses"
                                    else -> if (isUrdu) "فلٹر شدہ کل رقم" else "Total Shown"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = MoneyFormat.format(filteredTotalMinor, currency),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                modifier = Modifier.testTag("ledger_summary_total")
                            )
                            Text(
                                text = if (isUrdu) "${filtered.size} اندراجات" else "${filtered.size} entries",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        if (onAddEntry != null) {
                            Button(
                                onClick = { onAddEntry(entryTargetType) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = summaryGradient.first()
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("ledger_add_entry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = if (isUrdu) "اندراج شامل کریں" else "Add Entry",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isUrdu) "اندراج" else "Entry",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item {
                GlassCard(cornerRadius = 18.dp, contentPadding = 4.dp) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        placeholder = { Text(strings.searchHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("tx_search_input")
                    )
                }
            }

            // Date range chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        GlassPillChip(
                            label = if (isUrdu) "تمام تاریخیں" else "All Dates",
                            selected = dateRange == TxDateRange.ALL,
                            onClick = { dateRange = TxDateRange.ALL }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = if (isUrdu) "آج" else "Today",
                            selected = dateRange == TxDateRange.TODAY,
                            onClick = { dateRange = TxDateRange.TODAY }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = if (isUrdu) "اس ہفتے" else "This Week",
                            selected = dateRange == TxDateRange.THIS_WEEK,
                            onClick = { dateRange = TxDateRange.THIS_WEEK }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = if (isUrdu) "اس مہینے" else "This Month",
                            selected = dateRange == TxDateRange.THIS_MONTH,
                            onClick = { dateRange = TxDateRange.THIS_MONTH }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = if (isUrdu) "گزشتہ مہینہ" else "Last Month",
                            selected = dateRange == TxDateRange.LAST_MONTH,
                            onClick = { dateRange = TxDateRange.LAST_MONTH }
                        )
                    }
                }
            }

            // Type & Account & Active Member Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        GlassPillChip(
                            label = strings.filterAll,
                            selected = filterType == null && filterAccountId == null && filterMemberId == null && filterCategoryId == null,
                            onClick = {
                                filterType = null; filterAccountId = null; filterMemberId = null; filterCategoryId = null
                            }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = strings.moneyIn,
                            selected = filterType == TransactionType.INCOME,
                            onClick = { filterType = if (filterType == TransactionType.INCOME) null else TransactionType.INCOME }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = strings.moneyOut,
                            selected = filterType == TransactionType.EXPENSE,
                            onClick = { filterType = if (filterType == TransactionType.EXPENSE) null else TransactionType.EXPENSE }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = strings.transfer,
                            selected = filterType == TransactionType.TRANSFER,
                            onClick = { filterType = if (filterType == TransactionType.TRANSFER) null else TransactionType.TRANSFER }
                        )
                    }
                    item {
                        GlassPillChip(
                            label = strings.addBalance,
                            selected = filterType == TransactionType.BALANCE_ADJUSTMENT,
                            onClick = { filterType = if (filterType == TransactionType.BALANCE_ADJUSTMENT) null else TransactionType.BALANCE_ADJUSTMENT }
                        )
                    }
                    items(state.accounts.filter { !it.isArchived }, key = { "acc_${it.id}" }) { acc ->
                        GlassPillChip(
                            label = acc.name,
                            selected = filterAccountId == acc.id,
                            onClick = { filterAccountId = if (filterAccountId == acc.id) null else acc.id }
                        )
                    }
                    items(state.members, key = { "mem_${it.id}" }) { m ->
                        GlassPillChip(
                            label = m.name,
                            selected = filterMemberId == m.id,
                            onClick = { filterMemberId = if (filterMemberId == m.id) null else m.id }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(title = strings.noTransactionsYet, subtitle = strings.noTransactionsHint)
                }
            } else {
                items(filtered.distinctBy { it.id }, key = { "tx_${it.id}" }) { tx ->
                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = 10.dp,
                        modifier = Modifier.testTag("ledger_tx_row_${tx.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TransactionRowItem(
                                tx = tx,
                                currencyCode = currency,
                                isUrdu = isUrdu,
                                account = accountMap[tx.accountId],
                                toAccount = tx.toAccountId?.let { accountMap[it] },
                                category = tx.categoryId?.let { catMap[it] },
                                member = tx.memberId?.let { memberMap[it] },
                                hasAttachment = state.attachmentsByTxId[tx.id]?.isNotEmpty() == true,
                                hasSplits = state.splitsByTxId[tx.id]?.isNotEmpty() == true,
                                onClick = { onEditTransaction(tx) },
                                wrapInGlassCard = false,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = fin.softBlue,
                                modifier = Modifier.size(40.dp)
                            ) {
                                IconButton(
                                    onClick = { onOpenReceipt(tx) },
                                    modifier = Modifier.testTag("receipt_tx_${tx.id}")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ReceiptLong,
                                        contentDescription = strings.pdfReceipt,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAuditSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showAuditSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
            ) {
                Text(strings.auditHistory, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.deletedTransactions.isNotEmpty()) {
                        item {
                            Text(strings.deletedTransactions, style = MaterialTheme.typography.titleSmall)
                        }
                        items(state.deletedTransactions.distinctBy { it.id }, key = { "del_tx_${it.id}" }) { tx ->
                            GlassCard(cornerRadius = 14.dp, secondary = true, contentPadding = 12.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.note, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${MoneyFormat.format(tx.amountMinor, currency)} • ${DateFormatUtil.formatDate(tx.timestamp, isUrdu)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onRestoreTransaction(tx) }) {
                                        Icon(Icons.Filled.Restore, contentDescription = strings.restoreTransaction)
                                    }
                                }
                            }
                        }
                    }
                    items(state.auditLog.take(50).distinctBy { it.id }, key = { "audit_${it.id}" }) { log ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${log.action}: ${log.summary}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                DateFormatUtil.formatDateTime(log.timestamp, isUrdu),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                TextButton(
                    onClick = { showAuditSheet = false },
                    modifier = Modifier.align(Alignment.End)
                ) { Text(strings.done) }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
