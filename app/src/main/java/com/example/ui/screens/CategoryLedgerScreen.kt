package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.ui.FinanceUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LedgerDateStyle
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ResolvedLedgerVisuals
import com.example.ui.theme.resolveLedgerVisuals
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class CategoryLedgerPeriod(val labelEn: String, val labelUr: String) {
    TODAY("Today", "آج"),
    THIS_WEEK("This Week", "اس ہفتے"),
    THIS_MONTH("This Month", "اس مہینے"),
    PREVIOUS_MONTH("Previous Month", "گزشتہ مہینہ"),
    THIS_YEAR("This Year", "اس سال"),
    CUSTOM("Custom Range", "مخصوص تاریخ"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryLedgerScreen(
    category: CategoryEntity,
    state: FinanceUiState,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onAddInCategory: (CategoryEntity) -> Unit,
    onOpenLedgerDesign: () -> Unit,
    onBack: () -> Unit,
    onManageCategories: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val fin = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val config = state.prefs.ledgerDesign
    val visuals = remember(config, fin, MaterialTheme.colorScheme.primary) {
        resolveLedgerVisuals(config, fin, fin.deepBlue)
    }

    var selectedPeriod by remember { mutableStateOf(CategoryLedgerPeriod.THIS_MONTH) }
    val now = remember { System.currentTimeMillis() }
    val initialMonthStart = remember(now) { DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(now)).first }
    var customStartMillis by remember { mutableLongStateOf(initialMonthStart) }
    var customEndMillis by remember { mutableLongStateOf(now) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    val (rangeStart, rangeEnd, rangeLabel) = remember(selectedPeriod, customStartMillis, customEndMillis, now, isUrdu) {
        computeCategoryLedgerRange(selectedPeriod, customStartMillis, customEndMillis, now, isUrdu)
    }

    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

    // Strictly filter ONLY active transactions belonging to this exact category
    val categoryAllTxs = remember(state.transactions, category.id) {
        state.transactions.filter { tx ->
            !tx.isDeleted && tx.categoryId == category.id &&
                if (category.type == CategoryType.INCOME) tx.type == TransactionType.INCOME
                else tx.type == TransactionType.EXPENSE
        }.sortedByDescending { it.timestamp }
    }

    val filteredTxs = remember(categoryAllTxs, rangeStart, rangeEnd) {
        categoryAllTxs.filter { it.timestamp in rangeStart..rangeEnd }
    }

    val totalMinor = remember(filteredTxs) { filteredTxs.sumOf { it.amountMinor } }
    val txCount = filteredTxs.size
    val avgMinor = if (txCount > 0) totalMinor / txCount else 0L
    val highestMinor = remember(filteredTxs) { filteredTxs.maxOfOrNull { it.amountMinor } ?: 0L }

    val categoryTitle = if (isUrdu && category.nameUrdu.isNotBlank()) category.nameUrdu else category.name
    val catIcon = remember(category.iconKey) { categoryIconFor(category.iconKey) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = visuals.canvasColor,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onAddInCategory(category) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.navigationBarsPadding().testTag("category_ledger_add_fab")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = if (isUrdu) "نیا اندراج شامل کریں" else "Add Entry"
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .testTag("category_ledger_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(if (visuals.showDividers) 0.dp else visuals.rowGap)
            ) {
                // Top Navigation Bar
                item(key = "header_nav") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("category_ledger_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = if (isUrdu) "واپس" else "Back",
                                    tint = visuals.textPrimary
                                )
                            }
                            Text(
                                text = if (isUrdu) "کیٹیگری لیجر" else "Category Ledger",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = visuals.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onManageCategories != null) {
                                IconButton(
                                    onClick = onManageCategories,
                                    modifier = Modifier.testTag("category_ledger_manage_categories_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = if (isUrdu) "کیٹیگریز کا انتظام" else "Manage Categories",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenLedgerDesign,
                                modifier = Modifier.testTag("category_ledger_design_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Palette,
                                    contentDescription = if (isUrdu) "لیجر ڈیزائن" else "Ledger Design",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                // Header Summary Hero Card
                item(key = "hero_summary") {
                    val heroShape = RoundedCornerShape(24.dp)
                    Surface(
                        shape = heroShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .shadow(10.dp, heroShape, ambientColor = fin.heroEnd.copy(alpha = 0.28f))
                            .clip(heroShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(fin.heroStart, fin.heroEnd)
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(Color.White.copy(alpha = 0.20f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = catIcon,
                                                contentDescription = categoryTitle,
                                                tint = Color.White,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = categoryTitle,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.testTag("category_ledger_title")
                                            )
                                            Text(
                                                text = rangeLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = Color.White.copy(alpha = 0.86f),
                                                modifier = Modifier.testTag("category_ledger_range_label")
                                            )
                                        }
                                    }
                                    Surface(
                                        color = Color.White.copy(alpha = 0.20f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = if (isUrdu) "$txCount اندراجات" else "$txCount entries",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }

                                Column {
                                    Text(
                                        text = if (category.type == CategoryType.INCOME) {
                                            if (isUrdu) "کل آمدنی" else "Total Income"
                                        } else {
                                            if (isUrdu) "کل اخراجات" else "Total Spent"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White.copy(alpha = 0.82f)
                                    )
                                    Text(
                                        text = MoneyFormat.format(totalMinor, currency),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.testTag("category_ledger_total")
                                    )
                                }
                            }
                        }
                    }
                }

                // 4-Stat Financial Summary Grid
                item(key = "stat_grid") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LedgerSummaryStatCard(
                                label = if (isUrdu) "کل خرچ" else "Total",
                                value = MoneyFormat.format(totalMinor, currency),
                                valueColor = if (category.type == CategoryType.INCOME) visuals.incomeColor else visuals.expenseColor,
                                visuals = visuals,
                                modifier = Modifier.weight(1f)
                            )
                            LedgerSummaryStatCard(
                                label = if (isUrdu) "کل لین دین" else "Transactions",
                                value = "$txCount",
                                valueColor = visuals.textPrimary,
                                visuals = visuals,
                                modifier = Modifier.weight(1f).testTag("category_ledger_count")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LedgerSummaryStatCard(
                                label = if (isUrdu) "اوسط خرچ" else "Average",
                                value = MoneyFormat.format(avgMinor, currency),
                                valueColor = visuals.accentColor,
                                visuals = visuals,
                                modifier = Modifier.weight(1f).testTag("category_ledger_average")
                            )
                            LedgerSummaryStatCard(
                                label = if (isUrdu) "سب سے زیادہ" else "Highest",
                                value = MoneyFormat.format(highestMinor, currency),
                                valueColor = if (category.type == CategoryType.INCOME) visuals.incomeColor else visuals.expenseColor,
                                visuals = visuals,
                                modifier = Modifier.weight(1f).testTag("category_ledger_highest")
                            )
                        }
                    }
                }

                // Date Filter Chips
                item(key = "date_filters") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CategoryLedgerPeriod.entries.forEach { period ->
                                val selected = selectedPeriod == period
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else visuals.cardColor,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else visuals.borderColor
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { selectedPeriod = period }
                                        .testTag("ledger_filter_${period.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = if (isUrdu) period.labelUr else period.labelEn,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Color.White else visuals.textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        if (selectedPeriod == CategoryLedgerPeriod.CUSTOM) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { pickingStart = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_custom_start_btn")
                                ) {
                                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(DateFormatUtil.formatDate(customStartMillis, isUrdu), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { pickingEnd = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_custom_end_btn")
                                ) {
                                    Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(DateFormatUtil.formatDate(customEndMillis, isUrdu), maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Ledger Header Row (when table view is selected)
                if (filteredTxs.isNotEmpty() && visuals.isTableView) {
                    item(key = "table_header") {
                        Surface(
                            color = visuals.headerBgColor,
                            shape = RoundedCornerShape(topStart = visuals.cornerRadius, topEnd = visuals.cornerRadius),
                            border = BorderStroke(1.dp, visuals.borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isUrdu) "تاریخ" else "Date",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = visuals.textPrimary,
                                    modifier = Modifier.weight(0.24f)
                                )
                                Text(
                                    text = if (isUrdu) "تفصیل / اکاؤنٹ" else "Description",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = visuals.textPrimary,
                                    modifier = Modifier.weight(0.46f)
                                )
                                Text(
                                    text = if (isUrdu) "رقم" else "Amount",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = visuals.textPrimary,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(0.30f)
                                )
                            }
                        }
                    }
                }

                // Empty State vs Transactions List
                if (filteredTxs.isEmpty()) {
                    item(key = "empty_state") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            EmptyStateCard(
                                title = if (isUrdu) "اس مدت میں کوئی لین دین نہیں ملا" else "No entries in this period",
                                subtitle = if (categoryAllTxs.isNotEmpty() && selectedPeriod != CategoryLedgerPeriod.THIS_YEAR) {
                                    if (isUrdu) "پچھلی مدت کے اندراجات دیکھنے کے لیے فلٹر تبدیل کریں" else "Switch filter to This Year to view older entries"
                                } else {
                                    if (isUrdu) "نیا اندراج شامل کرنے کے لیے + بٹن دبائیں" else "Tap + to add your first entry under $categoryTitle"
                                },
                                icon = Icons.Outlined.Description
                            )
                            if (categoryAllTxs.isNotEmpty() && selectedPeriod != CategoryLedgerPeriod.THIS_YEAR) {
                                Button(
                                    onClick = { selectedPeriod = CategoryLedgerPeriod.THIS_YEAR },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Text(if (isUrdu) "اس سال کے اندراجات دیکھیں" else "View This Year")
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(filteredTxs.distinctBy { it.id }, key = { idx, tx -> "cat_tx_${tx.id}_$idx" }) { idx, tx ->
                        val accName = accountMap[tx.accountId]?.name ?: "Account #${tx.accountId}"
                        val hasReceipt = state.attachmentsByTxId[tx.id]?.isNotEmpty() == true
                        StyledLedgerTransactionRow(
                            title = tx.note.ifBlank { categoryTitle },
                            accountName = accName,
                            notes = if (tx.reference.isNotBlank()) "Ref: ${tx.reference}" else "",
                            timestamp = tx.timestamp,
                            amountMinor = tx.amountMinor,
                            isIncome = tx.type == TransactionType.INCOME,
                            hasReceipt = hasReceipt,
                            categoryIcon = catIcon,
                            currencyCode = currency,
                            isUrdu = isUrdu,
                            config = config,
                            visuals = visuals,
                            isFirst = idx == 0,
                            isLast = idx == filteredTxs.lastIndex,
                            onClick = { onOpenReceipt(tx) },
                            modifier = Modifier.testTag("category_ledger_tx_${tx.id}")
                        )
                    }
                }
            }
        }
    }

    if (pickingStart) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customStartMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { customStartMillis = it }
                    pickingStart = false
                }) { Text(if (isUrdu) "منتخب کریں" else "Select") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStart = false }) { Text(if (isUrdu) "منسوخ" else "Cancel") }
            }
        ) { DatePicker(state = dpState) }
    }

    if (pickingEnd) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customEndMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { customEndMillis = it }
                    pickingEnd = false
                }) { Text(if (isUrdu) "منتخب کریں" else "Select") }
            },
            dismissButton = {
                TextButton(onClick = { pickingEnd = false }) { Text(if (isUrdu) "منسوخ" else "Cancel") }
            }
        ) { DatePicker(state = dpState) }
    }
}

@Composable
private fun LedgerSummaryStatCard(
    label: String,
    value: String,
    valueColor: Color,
    visuals: ResolvedLedgerVisuals,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(visuals.cornerRadius),
        color = visuals.cardColor,
        border = if (visuals.borderColor != Color.Transparent) BorderStroke(1.dp, visuals.borderColor) else null,
        shadowElevation = visuals.elevation,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = visuals.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = InterFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StyledLedgerTransactionRow(
    title: String,
    accountName: String,
    notes: String,
    timestamp: Long,
    amountMinor: Long,
    isIncome: Boolean,
    hasReceipt: Boolean,
    categoryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    currencyCode: String,
    isUrdu: Boolean,
    config: LedgerDesignConfig,
    visuals: ResolvedLedgerVisuals,
    isFirst: Boolean = true,
    isLast: Boolean = true,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val dateText = remember(timestamp, config.dateStyle, isUrdu) {
        formatLedgerDate(timestamp, config.dateStyle, isUrdu)
    }
    val amountColor = if (isIncome) visuals.incomeColor else visuals.expenseColor
    val amountText = MoneyFormat.format(amountMinor, currencyCode, showSign = false)

    if (visuals.isTableView) {
        val rowShape = when {
            isLast -> RoundedCornerShape(bottomStart = visuals.cornerRadius, bottomEnd = visuals.cornerRadius)
            else -> RoundedCornerShape(0.dp)
        }
        Surface(
            color = visuals.cardColor,
            shape = rowShape,
            border = if (visuals.borderColor != Color.Transparent) BorderStroke(0.5.dp, visuals.borderColor) else null,
            modifier = modifier
                .fillMaxWidth()
                .clip(rowShape)
                .clickable(onClick = onClick)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = visuals.rowPaddingVertical),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                    color = visuals.textSecondary,
                    maxLines = 2,
                    modifier = Modifier.weight(0.24f)
                )
                Column(modifier = Modifier.weight(0.46f).padding(horizontal = 4.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = visuals.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = accountName,
                            style = MaterialTheme.typography.labelSmall,
                            color = visuals.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasReceipt) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = if (isUrdu) "رسید موجود ہے" else "Receipt attached",
                                tint = visuals.accentColor,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = amountColor,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.weight(0.30f)
                )
            }
        }
        return
    }

    val shape = if (visuals.showDividers) {
        when {
            isFirst && isLast -> RoundedCornerShape(visuals.cornerRadius)
            isFirst -> RoundedCornerShape(topStart = visuals.cornerRadius, topEnd = visuals.cornerRadius)
            isLast -> RoundedCornerShape(bottomStart = visuals.cornerRadius, bottomEnd = visuals.cornerRadius)
            else -> RoundedCornerShape(0.dp)
        }
    } else {
        RoundedCornerShape(visuals.cornerRadius)
    }

    Surface(
        color = visuals.cardColor,
        shape = shape,
        shadowElevation = visuals.elevation,
        border = if (!visuals.showDividers && visuals.borderColor != Color.Transparent) {
            BorderStroke(1.dp, visuals.borderColor)
        } else null,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = visuals.rowPaddingVertical),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(visuals.iconBoxSize)
                        .clip(RoundedCornerShape((visuals.cornerRadius.value * 0.7f).coerceIn(6f, 16f).dp))
                        .background(visuals.iconContainerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon,
                        contentDescription = null,
                        tint = visuals.accentColor,
                        modifier = Modifier.size(visuals.iconSize)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = visuals.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = null,
                            tint = visuals.textSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = accountName,
                            style = MaterialTheme.typography.labelSmall,
                            color = visuals.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("•", style = MaterialTheme.typography.labelSmall, color = visuals.textSecondary)
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelSmall,
                            color = visuals.textSecondary,
                            maxLines = 1
                        )
                    }
                    if (notes.isNotBlank()) {
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = visuals.textSecondary.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = amountText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = InterFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold
                        ),
                        color = amountColor,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (hasReceipt) Icons.Filled.AttachFile else Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = if (hasReceipt) {
                                if (isUrdu) "رسید منسلک ہے" else "Receipt attached"
                            } else {
                                if (isUrdu) "ڈیجیٹل رسید" else "Digital receipt"
                            },
                            tint = if (hasReceipt) visuals.accentColor else visuals.textSecondary.copy(alpha = 0.65f),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (hasReceipt) {
                                if (isUrdu) "تصویر رسید" else "Receipt"
                            } else {
                                if (isUrdu) "تفصیل" else "Slip"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasReceipt) visuals.accentColor else visuals.textSecondary.copy(alpha = 0.75f)
                        )
                    }
                }
            }
            if (visuals.showDividers && !isLast) {
                HorizontalDivider(
                    color = visuals.borderColor.copy(alpha = 0.65f),
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
    }
}

private fun formatLedgerDate(timestamp: Long, style: LedgerDateStyle, isUrdu: Boolean): String {
    return when (style) {
        LedgerDateStyle.FULL_DATE -> DateFormatUtil.formatDate(timestamp, isUrdu)
        LedgerDateStyle.SHORT_DATE -> SimpleDateFormat("dd MMM", if (isUrdu) Locale.forLanguageTag("ur") else Locale.US).format(Date(timestamp))
        LedgerDateStyle.DATE_AND_TIME -> DateFormatUtil.formatDateTime(timestamp, isUrdu)
    }
}

internal fun computeCategoryLedgerRange(
    period: CategoryLedgerPeriod,
    customStartMillis: Long,
    customEndMillis: Long,
    nowMillis: Long,
    isUrdu: Boolean,
): Triple<Long, Long, String> {
    val startOfToday = DateFormatUtil.startOfTodayMillis(nowMillis)
    val endOfToday = startOfToday + 86_399_999L
    return when (period) {
        CategoryLedgerPeriod.TODAY -> Triple(
            startOfToday,
            endOfToday,
            if (isUrdu) "آج • ${DateFormatUtil.formatDate(nowMillis, true)}" else "Today • ${DateFormatUtil.formatDate(nowMillis, false)}"
        )
        CategoryLedgerPeriod.THIS_WEEK -> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = startOfToday
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            }
            val start = cal.timeInMillis
            val label = "${DateFormatUtil.formatDate(start, isUrdu)} – ${DateFormatUtil.formatDate(endOfToday, isUrdu)}"
            Triple(start, endOfToday, label)
        }
        CategoryLedgerPeriod.THIS_MONTH -> {
            val (s, e) = DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(nowMillis))
            Triple(s, e - 1L, if (isUrdu) "اس مہینے" else SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(nowMillis)))
        }
        CategoryLedgerPeriod.PREVIOUS_MONTH -> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.MONTH, -1)
            }
            val (s, e) = DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(cal.timeInMillis))
            Triple(s, e - 1L, if (isUrdu) "گزشتہ مہینہ" else SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(cal.timeInMillis)))
        }
        CategoryLedgerPeriod.THIS_YEAR -> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.MONTH, Calendar.JANUARY)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.set(Calendar.MONTH, Calendar.DECEMBER)
            cal.set(Calendar.DAY_OF_MONTH, 31)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val year = cal.get(Calendar.YEAR)
            Triple(start, cal.timeInMillis, if (isUrdu) "سال $year" else "Year $year")
        }
        CategoryLedgerPeriod.CUSTOM -> {
            val s = DateFormatUtil.startOfTodayMillis(minOf(customStartMillis, customEndMillis))
            val e = DateFormatUtil.startOfTodayMillis(maxOf(customStartMillis, customEndMillis)) + 86_399_999L
            Triple(s, e, "${DateFormatUtil.formatDate(s, isUrdu)} – ${DateFormatUtil.formatDate(e, isUrdu)}")
        }
    }
}
