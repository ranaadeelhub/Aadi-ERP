package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AssetLiabilityEntity
import com.example.data.db.AssetLiabilityKind
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.SavingsGoalEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfReportGenerator
import com.example.pdf.PersonalAccountPdfRow
import com.example.pdf.PersonalCategoryPdfRow
import com.example.ui.BudgetStatus
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.AnimatedGlassProgressBar
import com.example.ui.components.BudgetStatusCard
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.DonutSlice
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.components.SelectableCategoryIcons
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalProfileAppearance
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ReportsTab {
    OVERVIEW, BUDGETS, GOALS, CALENDAR, NET_WORTH
}

enum class AnalyticsPeriod {
    DAILY, WEEKLY, THIS_MONTH, LAST_MONTH, THIS_YEAR, CUSTOM_DATE
}

private data class TrendPoint(
    val label: String,
    val amountMinor: Long,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: FinanceUiState,
    onSaveBudget: (BudgetScope, Long?, Long) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onAddGoal: (String, Long, Long, Long?, Boolean) -> Unit,
    onContributeGoal: (Long, Long, Long, String) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    onAddAssetLiability: (String, AssetLiabilityKind, String, Long, String) -> Unit,
    onDeleteAssetLiability: (Long) -> Unit,
    initialTab: ReportsTab = ReportsTab.OVERVIEW,
    onBack: (() -> Unit)? = null,
    onOpenTransactions: (() -> Unit)? = null,
    onUpdateGoal: ((SavingsGoalEntity) -> Unit)? = null,
    onWithdrawGoal: ((Long, Long, Long, String) -> Unit)? = null,
    onUpdateAssetLiability: ((AssetLiabilityEntity) -> Unit)? = null,
    onOpenTransaction: ((TransactionEntity) -> Unit)? = null,
    onAddCustomCategory: ((String, CategoryType, String, (Long?) -> Unit) -> Unit)? = null,
    onMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val glassStr = strings.redesign.glass
    val finColors = LocalFinanceColors.current
    val profileAppearance = LocalProfileAppearance.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var selectedPeriod by remember { mutableStateOf(AnalyticsPeriod.THIS_MONTH) }

    var customStartMillis by remember {
        mutableLongStateOf(
            Calendar.getInstance().apply {
                timeInMillis = DateFormatUtil.startOfTodayMillis()
                add(Calendar.DAY_OF_YEAR, -6)
            }.timeInMillis
        )
    }
    var customEndMillis by remember { mutableLongStateOf(DateFormatUtil.startOfTodayMillis()) }
    var pickingCustomStart by remember { mutableStateOf(false) }
    var pickingCustomEnd by remember { mutableStateOf(false) }

    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudgetStatus by remember { mutableStateOf<BudgetStatus?>(null) }
    var preselectedBudgetScope by remember { mutableStateOf<BudgetScope?>(null) }
    var preselectedBudgetCategoryId by remember { mutableStateOf<Long?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var contributeGoalId by remember { mutableStateOf<Long?>(null) }
    var withdrawGoalId by remember { mutableStateOf<Long?>(null) }
    var showAssetDialog by remember { mutableStateOf(false) }
    var editingAssetItem by remember { mutableStateOf<AssetLiabilityEntity?>(null) }
    var calendarMonthOffset by remember { mutableIntStateOf(0) }
    var selectedDayOfMonth by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) }

    // Dynamic bounds for selectedPeriod and its comparison prior period
    val periodBounds = remember(selectedPeriod, state.currentMonthKey, customStartMillis, customEndMillis) {
        val now = Calendar.getInstance()
        when (selectedPeriod) {
            AnalyticsPeriod.DAILY -> {
                val curStart = DateFormatUtil.startOfTodayMillis(now.timeInMillis)
                val curEnd = Calendar.getInstance().apply {
                    timeInMillis = curStart
                    add(Calendar.DAY_OF_YEAR, 1)
                }.timeInMillis
                val prevStart = Calendar.getInstance().apply {
                    timeInMillis = curStart
                    add(Calendar.DAY_OF_YEAR, -1)
                }.timeInMillis
                (curStart to curEnd) to (prevStart to curStart)
            }
            AnalyticsPeriod.WEEKLY -> {
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = DateFormatUtil.startOfTodayMillis(now.timeInMillis)
                    while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
                        add(Calendar.DAY_OF_YEAR, -1)
                    }
                }
                val curStart = startCal.timeInMillis
                val curEnd = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 7) }.timeInMillis
                val prevStart = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
                (curStart to curEnd) to (prevStart to curStart)
            }
            AnalyticsPeriod.THIS_MONTH -> {
                val (curS, curE) = DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(now.timeInMillis))
                val prevCal = (now.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                val (prevS, prevE) = DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(prevCal.timeInMillis))
                (curS to curE) to (prevS to prevE)
            }
            AnalyticsPeriod.LAST_MONTH -> {
                val lastCal = (now.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
                val (curS, curE) = DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(lastCal.timeInMillis))
                val twoAgoCal = (now.clone() as Calendar).apply { add(Calendar.MONTH, -2) }
                val (prevS, prevE) = DateFormatUtil.monthBoundsMillis(DateFormatUtil.monthKey(twoAgoCal.timeInMillis))
                (curS to curE) to (prevS to prevE)
            }
            AnalyticsPeriod.THIS_YEAR -> {
                val year = now.get(Calendar.YEAR)
                val curStart = Calendar.getInstance().apply {
                    set(year, Calendar.JANUARY, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val curEnd = Calendar.getInstance().apply {
                    set(year + 1, Calendar.JANUARY, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val prevStart = Calendar.getInstance().apply {
                    set(year - 1, Calendar.JANUARY, 1, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                (curStart to curEnd) to (prevStart to curStart)
            }
            AnalyticsPeriod.CUSTOM_DATE -> {
                val minDate = minOf(customStartMillis, customEndMillis)
                val maxDate = maxOf(customStartMillis, customEndMillis)
                val curStart = DateFormatUtil.startOfTodayMillis(minDate)
                val curEnd = Calendar.getInstance().apply {
                    timeInMillis = DateFormatUtil.startOfTodayMillis(maxDate)
                    add(Calendar.DAY_OF_YEAR, 1)
                }.timeInMillis
                val span = (curEnd - curStart).coerceAtLeast(86_400_000L)
                (curStart to curEnd) to ((curStart - span) to curStart)
            }
        }
    }

    val (curStart, curEnd) = periodBounds.first
    val (prevStart, prevEnd) = periodBounds.second

    val periodExpenses = remember(state.transactions, curStart, curEnd) {
        state.transactions.filter {
            !it.isDeleted && it.type == TransactionType.EXPENSE && it.timestamp in curStart until curEnd
        }
    }
    val periodIncomeTotal = remember(state.transactions, curStart, curEnd) {
        state.transactions
            .filter { !it.isDeleted && it.type == TransactionType.INCOME && it.timestamp in curStart until curEnd }
            .sumOf { it.amountMinor }
    }
    val previousPeriodExpenseTotal = remember(state.transactions, prevStart, prevEnd) {
        state.transactions
            .filter { !it.isDeleted && it.type == TransactionType.EXPENSE && it.timestamp in prevStart until prevEnd }
            .sumOf { it.amountMinor }
    }
    val periodExpenseTotal = remember(periodExpenses) { periodExpenses.sumOf { it.amountMinor } }
    val periodDiffPct = remember(periodExpenseTotal, previousPeriodExpenseTotal) {
        when {
            previousPeriodExpenseTotal > 0L ->
                (((periodExpenseTotal - previousPeriodExpenseTotal).toDouble() / previousPeriodExpenseTotal.toDouble()) * 100.0).roundToInt()
            periodExpenseTotal > 0L -> 100
            else -> 0
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("analytics_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // A. Header: Back button on left, centered Analytics title, Calendar icon on right
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (onBack != null) {
                        Surface(
                            onClick = onBack,
                            shape = CircleShape,
                            color = finColors.glassSurface,
                            border = BorderStroke(1.dp, finColors.glassBorder),
                            modifier = Modifier.size(44.dp).testTag("analytics_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = strings.back,
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(44.dp))
                    }

                    Text(
                        text = glassStr.analyticsTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.testTag("analytics_header_title")
                    )

                    Surface(
                        onClick = {
                            selectedTab = if (selectedTab == ReportsTab.CALENDAR) ReportsTab.OVERVIEW else ReportsTab.CALENDAR
                        },
                        shape = CircleShape,
                        color = if (selectedTab == ReportsTab.CALENDAR) MaterialTheme.colorScheme.primary else finColors.glassSurface,
                        border = BorderStroke(1.dp, finColors.glassBorder),
                        modifier = Modifier.size(44.dp).testTag("analytics_calendar_button")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = strings.tabCalendar,
                                tint = if (selectedTab == ReportsTab.CALENDAR) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Planning & Analytics Mode Tabs (Overview, Budgets, Savings, Calendar, Net Worth)
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf(
                        ReportsTab.OVERVIEW to strings.tabOverview,
                        ReportsTab.BUDGETS to strings.tabBudgets,
                        ReportsTab.GOALS to strings.tabGoals,
                        ReportsTab.CALENDAR to strings.tabCalendar,
                        ReportsTab.NET_WORTH to strings.tabNetWorth,
                    )
                    items(tabs, key = { (tab, _) -> "rep_tab_${tab.name}" }) { (tab, label) ->
                        GlassPillChip(
                            label = label,
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            modifier = Modifier.testTag("reports_tab_${tab.name}")
                        )
                    }
                }
            }

            when (selectedTab) {
                ReportsTab.OVERVIEW -> {
                    // B. Time Filter Buttons: This Month, Last Month, This Year + Daily, Weekly (Hafta), Custom Date
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val primaryPeriods = listOf(
                                AnalyticsPeriod.THIS_MONTH to glassStr.thisMonth,
                                AnalyticsPeriod.LAST_MONTH to glassStr.lastMonth,
                                AnalyticsPeriod.THIS_YEAR to glassStr.thisYear,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                primaryPeriods.forEach { (period, label) ->
                                    GlassPillChip(
                                        label = label,
                                        selected = selectedPeriod == period,
                                        onClick = { selectedPeriod = period },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("analytics_period_${period.name}")
                                    )
                                }
                            }
                            val extraPeriods = listOf(
                                AnalyticsPeriod.DAILY to glassStr.daily,
                                AnalyticsPeriod.WEEKLY to glassStr.weekly,
                                AnalyticsPeriod.CUSTOM_DATE to glassStr.customDate,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                extraPeriods.forEach { (period, label) ->
                                    GlassPillChip(
                                        label = label,
                                        selected = selectedPeriod == period,
                                        onClick = { selectedPeriod = period },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("analytics_period_${period.name}")
                                    )
                                }
                            }
                            if (selectedPeriod == AnalyticsPeriod.CUSTOM_DATE) {
                                GlassCard(
                                    cornerRadius = 18.dp,
                                    secondary = true,
                                    contentPadding = 12.dp,
                                    modifier = Modifier.testTag("analytics_custom_date_range_card")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { pickingCustomStart = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("analytics_custom_from_date")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CalendarToday,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${strings.fromDateLabel}: ${DateFormatUtil.formatDate(minOf(customStartMillis, customEndMillis), isUrdu)}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { pickingCustomEnd = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("analytics_custom_to_date")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CalendarToday,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${strings.toDateLabel}: ${DateFormatUtil.formatDate(maxOf(customStartMillis, customEndMillis), isUrdu)}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                            val periodLabelStr = when (selectedPeriod) {
                                AnalyticsPeriod.DAILY -> glassStr.daily
                                AnalyticsPeriod.WEEKLY -> glassStr.weekly
                                AnalyticsPeriod.THIS_MONTH -> glassStr.thisMonth
                                AnalyticsPeriod.LAST_MONTH -> glassStr.lastMonth
                                AnalyticsPeriod.THIS_YEAR -> glassStr.thisYear
                                AnalyticsPeriod.CUSTOM_DATE -> "${DateFormatUtil.formatDate(minOf(customStartMillis, customEndMillis), isUrdu)} - ${DateFormatUtil.formatDate(maxOf(customStartMillis, customEndMillis), isUrdu)}"
                            }
                            val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }
                            val catsById = remember(state.categories) { state.categories.associateBy { it.id } }
                            val periodTxsAll = remember(state.transactions, curStart, curEnd) {
                                state.transactions.filter { !it.isDeleted && it.timestamp in curStart until curEnd }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val totalExp = periodExpenses.sumOf { it.amountMinor }.coerceAtLeast(1L)
                                            val catRows = periodExpenses.groupBy { it.categoryId }.entries
                                                .map { (cid, list) ->
                                                    val nm = cid?.let { catsById[it]?.let { c -> if (isUrdu) c.nameUrdu else c.name } }
                                                        ?: (if (isUrdu) "دیگر" else "Other")
                                                    val sum = list.sumOf { it.amountMinor }
                                                    PersonalCategoryPdfRow(nm, sum, sum.toFloat() / totalExp.toFloat())
                                                }.sortedByDescending { it.amountMinor }
                                            val accRows = state.accounts.filter { !it.isArchived }.map { a ->
                                                PersonalAccountPdfRow(
                                                    a.name,
                                                    if (isUrdu) a.type.labelUr else a.type.labelEn,
                                                    state.accountBalances[a.id] ?: a.openingBalanceMinor
                                                )
                                            }
                                            val file = PdfReportGenerator.generatePersonalSummaryPdf(
                                                context, periodLabelStr, periodIncomeTotal, periodExpenseTotal,
                                                catRows, accRows, periodTxsAll, accountsById, catsById, currency, isUrdu
                                            )
                                            PdfReportGenerator.printPdfFile(context, file, "BATVIO Report $periodLabelStr")
                                        }.onFailure { onMessage(it.message ?: "PDF print failed") }
                                    },
                                    modifier = Modifier.weight(1f).testTag("reports_print_pdf_button")
                                ) {
                                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.personalUpgrade.printReportPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = {
                                        runCatching {
                                            val totalExp = periodExpenses.sumOf { it.amountMinor }.coerceAtLeast(1L)
                                            val catRows = periodExpenses.groupBy { it.categoryId }.entries
                                                .map { (cid, list) ->
                                                    val nm = cid?.let { catsById[it]?.let { c -> if (isUrdu) c.nameUrdu else c.name } }
                                                        ?: (if (isUrdu) "دیگر" else "Other")
                                                    val sum = list.sumOf { it.amountMinor }
                                                    PersonalCategoryPdfRow(nm, sum, sum.toFloat() / totalExp.toFloat())
                                                }.sortedByDescending { it.amountMinor }
                                            val accRows = state.accounts.filter { !it.isArchived }.map { a ->
                                                PersonalAccountPdfRow(
                                                    a.name,
                                                    if (isUrdu) a.type.labelUr else a.type.labelEn,
                                                    state.accountBalances[a.id] ?: a.openingBalanceMinor
                                                )
                                            }
                                            val file = PdfReportGenerator.generatePersonalSummaryPdf(
                                                context, periodLabelStr, periodIncomeTotal, periodExpenseTotal,
                                                catRows, accRows, periodTxsAll, accountsById, catsById, currency, isUrdu
                                            )
                                            PdfReportGenerator.sharePdfFile(context, file, strings.personalUpgrade.exportReportPdf)
                                        }.onFailure { onMessage(it.message ?: "PDF export failed") }
                                    },
                                    modifier = Modifier.weight(1f).testTag("reports_share_pdf_button")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.personalUpgrade.exportReportPdf, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    // C. Expense Overview Card with Dynamic Period Bar Chart
                    item {
                        val periodSubtitle = remember(selectedPeriod, curStart, curEnd, isUrdu) {
                            when (selectedPeriod) {
                                AnalyticsPeriod.DAILY -> DateFormatUtil.formatDate(curStart, isUrdu)
                                AnalyticsPeriod.WEEKLY, AnalyticsPeriod.CUSTOM_DATE ->
                                    "${DateFormatUtil.formatDate(curStart, isUrdu)} – ${DateFormatUtil.formatDate(curEnd - 1L, isUrdu)}"
                                else -> null
                            }
                        }
                        val barBuckets = remember(periodExpenses, selectedPeriod, curStart, curEnd) {
                            buildPeriodBarBuckets(periodExpenses, selectedPeriod, curStart, curEnd)
                        }

                        GlassCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier.testTag("analytics_expense_overview_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = glassStr.expenseOverview,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (periodSubtitle != null) {
                                        Text(
                                            text = periodSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    AmountText(
                                        amountMinor = periodExpenseTotal,
                                        currencyCode = currency,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("analytics_total_expense")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${glassStr.incomeShort}: ${MoneyFormat.format(periodIncomeTotal, currency)}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = finColors.income,
                                            modifier = Modifier.testTag("analytics_total_income")
                                        )
                                        if (periodIncomeTotal > 0L) {
                                            val ratePct = (((periodIncomeTotal - periodExpenseTotal) * 100.0) / periodIncomeTotal.toDouble()).roundToInt()
                                            Surface(
                                                color = if (ratePct >= 0) finColors.incomeContainer else finColors.expenseContainer,
                                                shape = RoundedCornerShape(999.dp)
                                            ) {
                                                Text(
                                                    text = "${strings.personalUpgrade.savingsRateLabel}: $ratePct%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (ratePct >= 0) finColors.income else finColors.expense,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                val isHigher = periodDiffPct > 0
                                val pillBg = if (isHigher) finColors.expenseContainer else finColors.incomeContainer
                                val pillFg = if (isHigher) finColors.expense else finColors.income
                                val diffLabel = if (periodDiffPct > 0) "+$periodDiffPct%" else "$periodDiffPct%"

                                Surface(color = pillBg, shape = RoundedCornerShape(999.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isHigher) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown,
                                            contentDescription = null,
                                            tint = pillFg,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = diffLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = pillFg
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))
                            WeeklyExpenseBarChart(days = barBuckets)
                        }
                    }

                    // D. Category Breakdown ("By Category") with Animated Donut Chart + % Values
                    item {
                        val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
                        val palette = listOf(
                            finColors.chartBlue,
                            finColors.chartPurple,
                            finColors.chartTeal,
                            MaterialTheme.colorScheme.primary,
                            finColors.income,
                            finColors.expense,
                        )
                        val slices = remember(periodExpenses, catMap, isUrdu, palette) {
                            periodExpenses
                                .groupBy { it.categoryId }
                                .entries
                                .mapIndexed { idx, (cid, txs) ->
                                    val cName = cid?.let { catMap[it]?.let { c -> if (isUrdu) c.nameUrdu else c.name } }
                                        ?: (if (isUrdu) "دیگر" else "Other")
                                    DonutSlice(cName, txs.sumOf { it.amountMinor }, palette[idx % palette.size])
                                }
                                .sortedByDescending { it.valueMinor }
                        }
                        val totalSlice = slices.sumOf { it.valueMinor }.coerceAtLeast(1L)

                        GlassCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier.testTag("analytics_by_category_card")
                        ) {
                            Text(
                                text = glassStr.byCategory,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CategoryDonutChart(slices = slices.take(6))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${slices.size}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.categoryLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (slices.isEmpty()) {
                                        Text(
                                            text = strings.noTransactionsYet,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        slices.take(6).forEach { s ->
                                            val pct = ((s.valueMinor * 100L) / totalSlice).toInt()
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(s.color)
                                                    )
                                                    Spacer(modifier = Modifier.width(7.dp))
                                                    Text(
                                                        text = s.label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Medium,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = InterFontFamily,
                                                        fontFeatureSettings = "tnum",
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // E. Spending Trend Smooth Bezier Line Chart + Interactive Point Tooltip
                    item {
                        val trendPoints = remember(periodExpenses, selectedPeriod, curStart, curEnd) {
                            buildSpendingTrendPoints(periodExpenses, selectedPeriod, curStart, curEnd)
                        }
                        var selectedPointIdx by remember(trendPoints) {
                            mutableIntStateOf((trendPoints.size - 1).coerceAtLeast(0))
                        }

                        GlassCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier.testTag("analytics_spending_trend_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = glassStr.spendingTrend,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                trendPoints.getOrNull(selectedPointIdx)?.let { pt ->
                                    Surface(
                                        color = finColors.softBlue,
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "${pt.label}: ${MoneyFormat.format(pt.amountMinor, currency)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            SpendingTrendBezierChart(
                                points = trendPoints,
                                selectedIndex = selectedPointIdx,
                                onSelectIndex = { selectedPointIdx = it }
                            )
                        }
                    }

                    // E2. 6-Month Income vs Expense Grouped Comparison Chart
                    item {
                        val sixMonthBuckets = remember(state.transactions) {
                            buildSixMonthIncomeExpenseBuckets(state.transactions)
                        }
                        GlassCard(
                            cornerRadius = 24.dp,
                            modifier = Modifier.testTag("analytics_six_month_cashflow_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.personalUpgrade.sixMonthCashflowTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(finColors.income))
                                        Text(glassStr.incomeShort, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(finColors.expense))
                                        Text(glassStr.expenseShort, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            SixMonthIncomeExpenseChart(buckets = sixMonthBuckets)
                        }
                    }

                    // F. Financial Insight Card at Bottom
                    item {
                        val (insightMessage, isHigher, iconBg, iconTint) = when {
                            periodExpenseTotal == 0L && previousPeriodExpenseTotal == 0L ->
                                InsightVisual(glassStr.insightNoData, false, finColors.softBlue, MaterialTheme.colorScheme.primary)
                            periodDiffPct > 0 ->
                                InsightVisual(String.format(Locale.US, glassStr.insightMore, abs(periodDiffPct)), true, finColors.expenseContainer, finColors.expense)
                            periodDiffPct < 0 ->
                                InsightVisual(String.format(Locale.US, glassStr.insightLess, abs(periodDiffPct)), false, finColors.incomeContainer, finColors.income)
                            else ->
                                InsightVisual(glassStr.insightEven, false, finColors.softBlue, MaterialTheme.colorScheme.primary)
                        }

                        GlassCard(
                            cornerRadius = 22.dp,
                            onClick = { onOpenTransactions?.invoke() ?: run { selectedTab = ReportsTab.BUDGETS } },
                            modifier = Modifier.testTag("analytics_insight_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(iconBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            periodExpenseTotal == 0L && previousPeriodExpenseTotal == 0L -> Icons.Outlined.Insights
                                            isHigher -> Icons.AutoMirrored.Outlined.TrendingUp
                                            else -> Icons.AutoMirrored.Outlined.TrendingDown
                                        },
                                        contentDescription = glassStr.financialInsight,
                                        tint = iconTint,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = glassStr.financialInsight,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = insightMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = finColors.softBlue,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = glassStr.seeAll,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.members.isNotEmpty()) {
                        item {
                            val periodMemberSpending = remember(periodExpenses, state.splitsByTxId) {
                                val totals = mutableMapOf<Long, Long>()
                                periodExpenses.forEach { tx ->
                                    val splits = state.splitsByTxId[tx.id].orEmpty()
                                    if (splits.isNotEmpty()) {
                                        splits.forEach { sp ->
                                            totals[sp.memberId] = (totals[sp.memberId] ?: 0L) + sp.amountMinor
                                        }
                                    } else if (tx.memberId != null) {
                                        totals[tx.memberId] = (totals[tx.memberId] ?: 0L) + tx.amountMinor
                                    }
                                }
                                totals
                            }
                            GlassCard(cornerRadius = 22.dp) {
                                Text(strings.familySpending, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(10.dp))
                                state.members.forEach { m ->
                                    val spent = periodMemberSpending[m.id] ?: 0L
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${m.name} (${m.relationship})", style = MaterialTheme.typography.bodyMedium)
                                        AmountText(amountMinor = spent, currencyCode = currency, style = MaterialTheme.typography.titleSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                ReportsTab.BUDGETS -> {
                    val allExpenseCategories = state.categories.filter { it.type == CategoryType.EXPENSE }
                    val categoryBudgetById = state.budgetStatuses
                        .filter { it.budget.scope == BudgetScope.CATEGORY && it.budget.targetId != null }
                        .associateBy { it.budget.targetId!! }
                    val totalBudgetLimit = state.budgetStatuses
                        .firstOrNull { it.budget.scope == BudgetScope.OVERALL }?.budget?.limitMinor
                        ?: state.budgetStatuses.filter { it.budget.scope == BudgetScope.CATEGORY }.sumOf { it.budget.limitMinor }
                    val monthlySpentByCat = state.transactions
                        .filter {
                            it.type == TransactionType.EXPENSE &&
                                it.categoryId != null &&
                                DateFormatUtil.monthKey(it.timestamp) == state.currentMonthKey
                        }
                        .groupBy { it.categoryId!! }
                        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
                    val totalSpentMonth = state.monthlyExpenseMinor
                    val summaryRemaining = totalBudgetLimit - totalSpentMonth
                    val summaryPct = if (totalBudgetLimit > 0L) ((totalSpentMonth * 100L) / totalBudgetLimit).toInt() else 0

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.budgetsTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalButton(
                                    onClick = {
                                        editingBudgetStatus = null
                                        preselectedBudgetScope = null
                                        preselectedBudgetCategoryId = null
                                        showBudgetDialog = true
                                    },
                                    modifier = Modifier.testTag("add_budget_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.setBudget)
                                }
                            }
                            if (onAddCustomCategory != null) {
                                OutlinedButton(
                                    onClick = { showAddCategoryDialog = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("budget_add_custom_category_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Outlined.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isUrdu) "+ نئی کیٹیگری شامل کریں" else "Add Custom Category",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    if (totalBudgetLimit > 0L) {
                        item {
                            GlassCard(cornerRadius = 22.dp, contentPadding = 16.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = if (isUrdu) "ماہانہ بجٹ کا خلاصہ" else "Monthly Budget Summary",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        AmountText(
                                            amountMinor = totalBudgetLimit,
                                            currencyCode = currency,
                                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (summaryPct >= 100) finColors.expenseContainer else MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "$summaryPct%",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = if (summaryPct >= 100) finColors.expense else MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                AnimatedGlassProgressBar(
                                    progress = (summaryPct / 100f).coerceIn(0f, 1f),
                                    height = 10.dp,
                                    fillColors = if (summaryPct >= 100) {
                                        listOf(finColors.expense, finColors.warning)
                                    } else {
                                        listOf(MaterialTheme.colorScheme.primary, finColors.chartBlue)
                                    }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${strings.spent}: ${MoneyFormat.format(totalSpentMonth, currency)}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${strings.remaining}: ${MoneyFormat.format(summaryRemaining, currency)}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (summaryRemaining < 0L) finColors.expense else finColors.income
                                    )
                                }
                            }
                        }
                    }

                    if (state.budgetStatuses.isEmpty()) {
                        item {
                            EmptyStateCard(title = strings.budgetsTitle, subtitle = strings.overallMonthlyBudget)
                        }
                    } else {
                        items(state.budgetStatuses.distinctBy { it.budget.id }, key = { "budget_${it.budget.id}" }) { bs ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                BudgetStatusCard(status = bs, currencyCode = currency, modifier = Modifier.weight(1f))
                                Column {
                                    IconButton(
                                        onClick = {
                                            editingBudgetStatus = bs
                                            preselectedBudgetScope = null
                                            preselectedBudgetCategoryId = null
                                            showBudgetDialog = true
                                        },
                                        modifier = Modifier.testTag("edit_budget_${bs.budget.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.personalUpgrade.editBudget, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = { onDeleteBudget(bs.budget.id) },
                                        modifier = Modifier.testTag("delete_budget_${bs.budget.id}")
                                    ) {
                                        Icon(Icons.Outlined.Delete, contentDescription = strings.deleteTransaction)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isUrdu) "تمام اخراجاتی کیٹیگریز (${allExpenseCategories.size})" else "All Expense Categories (${allExpenseCategories.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    items(allExpenseCategories, key = { "budget_cat_${it.id}" }) { cat ->
                        val catBudget = categoryBudgetById[cat.id]
                        val spent = monthlySpentByCat[cat.id] ?: 0L
                        val catName = if (isUrdu) cat.nameUrdu else cat.name
                        val limit = catBudget?.budget?.limitMinor ?: 0L
                        val pct = if (limit > 0L) ((spent * 100L) / limit).toInt() else 0
                        val iconShape = profileAppearance.iconStyle.containerShape(12)
                        val accentColor = when {
                            catBudget == null -> MaterialTheme.colorScheme.primary
                            pct >= 100 -> finColors.expense
                            pct >= 90 -> finColors.warning
                            pct >= 75 -> finColors.goldAccent
                            else -> MaterialTheme.colorScheme.primary
                        }

                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("budget_category_row_${cat.id}"),
                            cornerRadius = 18.dp,
                            contentPadding = 14.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(iconShape)
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = categoryIconFor(cat.iconKey),
                                        contentDescription = catName,
                                        tint = accentColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = catName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (cat.isCustom) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = if (isUrdu) "کسٹم" else "Custom",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = if (catBudget != null) {
                                            "${strings.spent}: ${MoneyFormat.format(spent, currency)} / ${MoneyFormat.format(limit, currency)}"
                                        } else {
                                            "${strings.spent}: ${MoneyFormat.format(spent, currency)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (catBudget != null) {
                                    IconButton(
                                        onClick = {
                                            editingBudgetStatus = catBudget
                                            preselectedBudgetScope = null
                                            preselectedBudgetCategoryId = null
                                            showBudgetDialog = true
                                        },
                                        modifier = Modifier.testTag("budget_cat_edit_${cat.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = strings.personalUpgrade.editBudget,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            editingBudgetStatus = null
                                            preselectedBudgetScope = BudgetScope.CATEGORY
                                            preselectedBudgetCategoryId = cat.id
                                            showBudgetDialog = true
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("budget_cat_set_${cat.id}")
                                    ) {
                                        Text(
                                            text = if (isUrdu) "حد مقرر کریں" else "Set Limit",
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            if (catBudget != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                AnimatedGlassProgressBar(
                                    progress = (pct / 100f).coerceIn(0f, 1f),
                                    height = 6.dp,
                                    fillColors = listOf(accentColor, accentColor.copy(alpha = 0.8f))
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${strings.remaining}: ${MoneyFormat.format(catBudget.remainingMinor, currency)}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (catBudget.remainingMinor < 0L) finColors.expense else finColors.income
                                    )
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = accentColor
                                    )
                                }
                            }
                        }
                    }
                }

                ReportsTab.GOALS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.savingsGoalsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            FilledTonalButton(
                                onClick = { editingGoal = null; showGoalDialog = true },
                                modifier = Modifier.testTag("add_goal_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addGoal)
                            }
                        }
                    }
                    if (state.goals.isEmpty()) {
                        item {
                            EmptyStateCard(title = strings.savingsGoalsTitle, subtitle = strings.emergencyFund, icon = Icons.Outlined.Savings)
                        }
                    } else {
                        items(state.goals.distinctBy { it.id }, key = { "goal_${it.id}" }) { goal ->
                            val pct = if (goal.targetMinor > 0) ((goal.currentMinor * 100L) / goal.targetMinor).toInt().coerceIn(0, 100) else 0
                            val rem = (goal.targetMinor - goal.currentMinor).coerceAtLeast(0L)
                            val reached = goal.currentMinor >= goal.targetMinor && goal.targetMinor > 0L
                            GlassCard(cornerRadius = 20.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            if (reached) {
                                                Surface(color = finColors.incomeContainer, shape = RoundedCornerShape(999.dp)) {
                                                    Text(
                                                        strings.personalUpgrade.goalReachedBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = finColors.income,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        if (goal.isEmergencyFund) {
                                            Text(strings.emergencyFund, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        goal.targetDateMillis?.let { td ->
                                            Text(
                                                "${strings.personalUpgrade.targetDateLabel}: ${DateFormatUtil.formatDate(td, isUrdu)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row {
                                        if (onUpdateGoal != null) {
                                            IconButton(
                                                onClick = { editingGoal = goal; showGoalDialog = true },
                                                modifier = Modifier.testTag("edit_goal_${goal.id}")
                                            ) {
                                                Icon(Icons.Filled.Edit, contentDescription = strings.personalUpgrade.editGoal, tint = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = strings.deleteTransaction)
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                AnimatedGlassProgressBar(progress = pct / 100f)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${MoneyFormat.format(goal.currentMinor, currency)} / ${MoneyFormat.format(goal.targetMinor, currency)}", style = MaterialTheme.typography.bodySmall)
                                    Text("$pct%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${strings.remaining}: ${MoneyFormat.format(rem, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (onWithdrawGoal != null && goal.currentMinor > 0L) {
                                            OutlinedButton(
                                                onClick = { withdrawGoalId = goal.id },
                                                modifier = Modifier.testTag("withdraw_goal_${goal.id}")
                                            ) {
                                                Text(strings.personalUpgrade.withdrawSavings)
                                            }
                                        }
                                        FilledTonalButton(onClick = { contributeGoalId = goal.id }) {
                                            Text(strings.contribute)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ReportsTab.CALENDAR -> {
                    item {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_MONTH, 1)
                            add(Calendar.MONTH, calendarMonthOffset)
                        }
                        val calMonthKey = DateFormatUtil.monthKey(cal.timeInMillis)
                        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        val (mStart, mEnd) = DateFormatUtil.monthBoundsMillis(calMonthKey)
                        val txsInMonth = state.transactions.filter { !it.isDeleted && it.timestamp in mStart until mEnd }
                        val byDay = txsInMonth.groupBy { tx ->
                            Calendar.getInstance().apply { timeInMillis = tx.timestamp }.get(Calendar.DAY_OF_MONTH)
                        }

                        GlassCard(cornerRadius = 22.dp, modifier = Modifier.testTag("reports_calendar_card")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        calendarMonthOffset -= 1
                                        selectedDayOfMonth = 1
                                    },
                                    modifier = Modifier.testTag("calendar_prev_month_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.personalUpgrade.prevMonth)
                                }
                                Text(
                                    "${strings.calendarTitle} • ${DateFormatUtil.formatMonthLabel(calMonthKey, isUrdu)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("calendar_month_label")
                                )
                                IconButton(
                                    onClick = {
                                        calendarMonthOffset += 1
                                        selectedDayOfMonth = 1
                                    },
                                    modifier = Modifier.testTag("calendar_next_month_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = strings.personalUpgrade.nextMonth)
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                maxItemsInEachRow = 7,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                for (day in 1..daysInMonth) {
                                    val dayTxs = byDay[day].orEmpty()
                                    val hasInc = dayTxs.any { it.type == TransactionType.INCOME }
                                    val hasExp = dayTxs.any { it.type == TransactionType.EXPENSE }
                                    val selected = selectedDayOfMonth.coerceIn(1, daysInMonth) == day
                                    Surface(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedDayOfMonth = day },
                                        color = if (selected) MaterialTheme.colorScheme.primary else finColors.softBlue
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                text = "$day",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (hasInc) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(finColors.income))
                                                if (hasExp) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(finColors.expense))
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            val clampedDay = selectedDayOfMonth.coerceIn(1, daysInMonth)
                            val selectedTxs = byDay[clampedDay].orEmpty()
                            Text(
                                "${strings.personalUpgrade.dayPrefix} $clampedDay (${selectedTxs.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            if (selectedTxs.isEmpty()) {
                                Text(
                                    strings.personalUpgrade.calendarEmptyDay,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                selectedTxs.forEach { tx ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = onOpenTransaction != null) { onOpenTransaction?.invoke(tx) }
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(tx.note.ifBlank { tx.type.name }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        AmountText(
                                            amountMinor = tx.amountMinor,
                                            currencyCode = currency,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (tx.type == TransactionType.INCOME) finColors.income else finColors.expense
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ReportsTab.NET_WORTH -> {
                    item {
                        GlassCard(cornerRadius = 24.dp) {
                            Text(strings.netWorthTitle, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            AmountText(
                                amountMinor = state.netWorthMinor,
                                currencyCode = currency,
                                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${strings.assets}: ${MoneyFormat.format(state.totalAssetsMinor, currency)}", style = MaterialTheme.typography.bodySmall, color = finColors.income)
                                Text("${strings.liabilities}: ${MoneyFormat.format(state.totalLiabilitiesMinor, currency)}", style = MaterialTheme.typography.bodySmall, color = finColors.expense)
                            }
                        }
                    }
                    item {
                        FilledTonalButton(onClick = { editingAssetItem = null; showAssetDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addAssetLiability)
                        }
                    }
                    items(state.assetsLiabilities.distinctBy { it.id }, key = { "asset_${it.id}" }) { item ->
                        val kindLabel = if (item.kind == AssetLiabilityKind.ASSET) {
                            strings.personalUpgrade.assetLabel
                        } else {
                            strings.personalUpgrade.liabilityLabel
                        }
                        GlassCard(cornerRadius = 18.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("$kindLabel • ${item.categoryLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AmountText(
                                    amountMinor = item.valueMinor,
                                    currencyCode = currency,
                                    color = if (item.kind == AssetLiabilityKind.ASSET) finColors.income else finColors.expense
                                )
                                if (onUpdateAssetLiability != null) {
                                    IconButton(
                                        onClick = { editingAssetItem = item; showAssetDialog = true },
                                        modifier = Modifier.testTag("edit_asset_${item.id}")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = strings.personalUpgrade.editAssetLiability, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                IconButton(onClick = { onDeleteAssetLiability(item.id) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = strings.deleteTransaction)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        val editing = editingBudgetStatus
        val expenseCats = state.categories.filter { it.type == CategoryType.EXPENSE }
        var scope by remember(editing, preselectedBudgetScope) {
            mutableStateOf(editing?.budget?.scope ?: preselectedBudgetScope ?: BudgetScope.OVERALL)
        }
        var targetId by remember(editing, preselectedBudgetCategoryId) {
            mutableStateOf(editing?.budget?.targetId ?: preselectedBudgetCategoryId)
        }
        var limitText by remember(editing) {
            mutableStateOf(editing?.budget?.let { MoneyFormat.minorToEditString(it.limitMinor) } ?: "")
        }
        AlertDialog(
            onDismissRequest = {
                showBudgetDialog = false
                editingBudgetStatus = null
                preselectedBudgetScope = null
                preselectedBudgetCategoryId = null
            },
            title = { Text(if (editing != null) strings.personalUpgrade.editBudget else strings.setBudget) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = scope == BudgetScope.OVERALL,
                            enabled = editing == null,
                            onClick = { scope = BudgetScope.OVERALL; targetId = null },
                            label = { Text(strings.personalUpgrade.overallLabel) }
                        )
                        FilterChip(
                            selected = scope == BudgetScope.CATEGORY,
                            enabled = editing == null,
                            onClick = { scope = BudgetScope.CATEGORY; targetId = targetId ?: expenseCats.firstOrNull()?.id },
                            label = { Text(strings.categoryLabel) }
                        )
                        if (state.members.isNotEmpty()) {
                            FilterChip(
                                selected = scope == BudgetScope.MEMBER,
                                enabled = editing == null,
                                onClick = { scope = BudgetScope.MEMBER; targetId = state.members.firstOrNull()?.id },
                                label = { Text(strings.familyMembersTitle) }
                            )
                        }
                    }
                    if (scope == BudgetScope.CATEGORY) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            expenseCats.forEach { c ->
                                FilterChip(
                                    selected = targetId == c.id,
                                    enabled = editing == null,
                                    onClick = { targetId = c.id },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = categoryIconFor(c.iconKey),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(if (isUrdu) c.nameUrdu else c.name) },
                                    modifier = Modifier.testTag("budget_dialog_cat_${c.id}")
                                )
                            }
                        }
                        if (editing == null && onAddCustomCategory != null) {
                            TextButton(
                                onClick = {
                                    showBudgetDialog = false
                                    showAddCategoryDialog = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("budget_dialog_add_custom_category")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isUrdu) "نئی کیٹیگری شامل کریں" else "Add Custom Category")
                            }
                        }
                    } else if (scope == BudgetScope.MEMBER) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.members.forEach { m ->
                                FilterChip(
                                    selected = targetId == m.id,
                                    enabled = editing == null,
                                    onClick = { targetId = m.id },
                                    label = { Text(m.name) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("${strings.amountLabel} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_limit_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = MoneyFormat.parseToMinor(limitText)
                        if (amt != null && amt > 0L) {
                            if (scope == BudgetScope.CATEGORY && targetId == null) {
                                onMessage(if (isUrdu) "براہ کرم کیٹیگری منتخب کریں" else "Please select a category")
                            } else {
                                onSaveBudget(scope, targetId, amt)
                                showBudgetDialog = false
                                editingBudgetStatus = null
                                preselectedBudgetScope = null
                                preselectedBudgetCategoryId = null
                            }
                        }
                    },
                    modifier = Modifier.testTag("budget_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBudgetDialog = false
                        editingBudgetStatus = null
                        preselectedBudgetScope = null
                        preselectedBudgetCategoryId = null
                    }
                ) { Text(strings.cancel) }
            }
        )
    }

    if (showAddCategoryDialog && onAddCustomCategory != null) {
        AddCustomCategoryDialog(
            existingExpenseCategories = state.categories.filter { it.type == CategoryType.EXPENSE },
            currencyCode = currency,
            isUrdu = isUrdu,
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, iconKey, optionalLimitMinor ->
                onAddCustomCategory(name, CategoryType.EXPENSE, iconKey) { createdId ->
                    if (createdId != null) {
                        if (optionalLimitMinor != null && optionalLimitMinor > 0L) {
                            onSaveBudget(BudgetScope.CATEGORY, createdId, optionalLimitMinor)
                        }
                        onMessage(if (isUrdu) "کیٹیگری شامل ہو گئی" else "Category added")
                        showAddCategoryDialog = false
                    }
                }
            }
        )
    }

    if (showGoalDialog) {
        val editing = editingGoal
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var targetText by remember(editing) {
            mutableStateOf(editing?.let { MoneyFormat.minorToEditString(it.targetMinor) } ?: "")
        }
        var currentText by remember(editing) {
            mutableStateOf(editing?.let { MoneyFormat.minorToEditString(it.currentMinor) } ?: "0")
        }
        var isEmergency by remember(editing) { mutableStateOf(editing?.isEmergencyFund ?: false) }
        var targetDateMillis by remember(editing) { mutableStateOf(editing?.targetDateMillis) }
        var pickingGoalDate by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showGoalDialog = false; editingGoal = null },
            title = { Text(if (editing != null) strings.personalUpgrade.editGoal else strings.addGoal) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.goalName) }, singleLine = true)
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text(strings.targetAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (editing == null) {
                        OutlinedTextField(value = currentText, onValueChange = { currentText = it }, label = { Text(strings.currentAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                    OutlinedButton(onClick = { pickingGoalDate = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            targetDateMillis?.let { "${strings.personalUpgrade.targetDateLabel}: ${DateFormatUtil.formatDate(it, isUrdu)}" }
                                ?: strings.personalUpgrade.targetDateLabel
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isEmergency, onCheckedChange = { isEmergency = it })
                        Text(strings.emergencyFund)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val tgt = MoneyFormat.parseToMinor(targetText) ?: 0L
                    val cur = MoneyFormat.parseToMinor(currentText) ?: 0L
                    if (name.isNotBlank() && tgt > 0L) {
                        if (editing == null) {
                            onAddGoal(name.trim(), tgt, cur, targetDateMillis, isEmergency)
                        } else {
                            onUpdateGoal?.invoke(
                                editing.copy(
                                    name = name.trim(),
                                    targetMinor = tgt,
                                    targetDateMillis = targetDateMillis,
                                    isEmergencyFund = isEmergency
                                )
                            )
                        }
                        showGoalDialog = false
                        editingGoal = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false; editingGoal = null }) { Text(strings.cancel) }
            }
        )

        if (pickingGoalDate) {
            val dpState = rememberDatePickerState(initialSelectedDateMillis = targetDateMillis ?: System.currentTimeMillis())
            DatePickerDialog(
                onDismissRequest = { pickingGoalDate = false },
                confirmButton = {
                    TextButton(onClick = {
                        dpState.selectedDateMillis?.let { targetDateMillis = it }
                        pickingGoalDate = false
                    }) { Text(strings.save) }
                },
                dismissButton = { TextButton(onClick = { pickingGoalDate = false }) { Text(strings.cancel) } }
            ) { DatePicker(state = dpState) }
        }
    }

    contributeGoalId?.let { gid ->
        var amountText by remember { mutableStateOf("") }
        val activeAccounts = state.accounts.filter { !it.isArchived }
        var accId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id ?: 0L) }
        AlertDialog(
            onDismissRequest = { contributeGoalId = null },
            title = { Text(strings.contribute) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeAccounts.forEach { acc ->
                            FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amountText)
                    if (amt != null && amt > 0L && accId > 0L) {
                        onContributeGoal(gid, amt, accId, "")
                        contributeGoalId = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { contributeGoalId = null }) { Text(strings.cancel) } }
        )
    }

    withdrawGoalId?.let { gid ->
        var amountText by remember { mutableStateOf("") }
        val activeAccounts = state.accounts.filter { !it.isArchived }
        var accId by remember { mutableStateOf(activeAccounts.firstOrNull()?.id ?: 0L) }
        AlertDialog(
            onDismissRequest = { withdrawGoalId = null },
            title = { Text(strings.personalUpgrade.withdrawSavings) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Text(strings.personalUpgrade.withdrawToAccountLabel, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeAccounts.forEach { acc ->
                            FilterChip(selected = accId == acc.id, onClick = { accId = acc.id }, label = { Text(acc.name) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(amountText)
                    if (amt != null && amt > 0L && accId > 0L) {
                        onWithdrawGoal?.invoke(gid, amt, accId, "")
                        withdrawGoalId = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { withdrawGoalId = null }) { Text(strings.cancel) } }
        )
    }

    if (showAssetDialog) {
        val editing = editingAssetItem
        var name by remember(editing) { mutableStateOf(editing?.name ?: "") }
        var kind by remember(editing) { mutableStateOf(editing?.kind ?: AssetLiabilityKind.ASSET) }
        var cat by remember(editing) { mutableStateOf(editing?.categoryLabel ?: strings.personalUpgrade.categoryExampleLabel) }
        var valText by remember(editing) { mutableStateOf(editing?.let { MoneyFormat.minorToEditString(it.valueMinor) } ?: "") }
        AlertDialog(
            onDismissRequest = { showAssetDialog = false; editingAssetItem = null },
            title = { Text(if (editing != null) strings.personalUpgrade.editAssetLiability else strings.addAssetLiability) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kind == AssetLiabilityKind.ASSET, onClick = { kind = AssetLiabilityKind.ASSET }, label = { Text(strings.personalUpgrade.assetLabel) })
                        FilterChip(selected = kind == AssetLiabilityKind.LIABILITY, onClick = { kind = AssetLiabilityKind.LIABILITY }, label = { Text(strings.personalUpgrade.liabilityLabel) })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.personalUpgrade.nameLabel) }, singleLine = true)
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text(strings.categoryLabel) }, singleLine = true)
                    OutlinedTextField(value = valText, onValueChange = { valText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = MoneyFormat.parseToMinor(valText) ?: 0L
                    if (name.isNotBlank()) {
                        if (editing == null) {
                            onAddAssetLiability(name, kind, cat, v, "")
                        } else {
                            onUpdateAssetLiability?.invoke(editing.copy(name = name.trim(), kind = kind, categoryLabel = cat.trim(), valueMinor = v))
                        }
                        showAssetDialog = false
                        editingAssetItem = null
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAssetDialog = false; editingAssetItem = null }) { Text(strings.cancel) } }
        )
    }

    if (pickingCustomStart) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customStartMillis)
        DatePickerDialog(
            onDismissRequest = { pickingCustomStart = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { customStartMillis = it }
                    pickingCustomStart = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { pickingCustomStart = false }) { Text(strings.cancel) }
            }
        ) { DatePicker(state = dpState) }
    }

    if (pickingCustomEnd) {
        val dpState = rememberDatePickerState(initialSelectedDateMillis = customEndMillis)
        DatePickerDialog(
            onDismissRequest = { pickingCustomEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    dpState.selectedDateMillis?.let { customEndMillis = it }
                    pickingCustomEnd = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { pickingCustomEnd = false }) { Text(strings.cancel) }
            }
        ) { DatePicker(state = dpState) }
    }
}

private data class InsightVisual(
    val text: String,
    val isHigher: Boolean,
    val bg: Color,
    val tint: Color,
)

@Composable
private fun WeeklyExpenseBarChart(
    days: List<Pair<String, Long>>,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    val primaryBlue = MaterialTheme.colorScheme.primary
    val chartBlue = finColors.chartBlue
    val trackBg = finColors.softBlue.copy(alpha = 0.7f)
    val maxVal = (days.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(1L)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "weekly_bar_anim"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / days.size.coerceAtLeast(1)
            val barW = (slotW * 0.44f).coerceAtMost(24.dp.toPx())

            // Faint horizontal guide lines
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                drawLine(
                    color = trackBg.copy(alpha = 0.65f),
                    start = Offset(0f, h * frac),
                    end = Offset(w, h * frac),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
            }

            days.forEachIndexed { idx, (_, amt) ->
                val cx = idx * slotW + slotW / 2f
                val left = cx - barW / 2f
                // Soft background pill track
                drawRoundRect(
                    color = trackBg,
                    topLeft = Offset(left, 0f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                if (amt > 0L) {
                    val barH = ((amt.toFloat() / maxVal.toFloat()) * h * animProgress).coerceAtLeast(10.dp.toPx())
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(primaryBlue, chartBlue)),
                        topLeft = Offset(left, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEach { (label, _) ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun buildPeriodBarBuckets(
    expenses: List<TransactionEntity>,
    period: AnalyticsPeriod,
    curStart: Long,
    curEnd: Long,
): List<Pair<String, Long>> {
    val c = Calendar.getInstance()
    if (period == AnalyticsPeriod.DAILY) {
        val labels = listOf("12a", "4a", "8a", "12p", "4p", "8p")
        val buckets = LongArray(6)
        expenses.forEach { tx ->
            c.timeInMillis = tx.timestamp
            val idx = (c.get(Calendar.HOUR_OF_DAY) / 4).coerceIn(0, 5)
            buckets[idx] += tx.amountMinor
        }
        return labels.mapIndexed { i, label -> label to buckets[i] }
    }
    if (period == AnalyticsPeriod.CUSTOM_DATE) {
        val dayCount = (((curEnd - curStart) + 86_399_999L) / 86_400_000L).toInt().coerceAtLeast(1)
        if (dayCount <= 7) {
            val fmt = SimpleDateFormat("dd/M", Locale.ENGLISH)
            val buckets = LongArray(dayCount)
            expenses.forEach { tx ->
                val idx = ((tx.timestamp - curStart) / 86_400_000L).toInt().coerceIn(0, dayCount - 1)
                buckets[idx] += tx.amountMinor
            }
            return (0 until dayCount).map { d ->
                c.timeInMillis = curStart + d * 86_400_000L
                fmt.format(c.time) to buckets[d]
            }
        }
    }
    val totals = LongArray(7)
    expenses.forEach { tx ->
        c.timeInMillis = tx.timestamp
        val idx = when (c.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        totals[idx] += tx.amountMinor
    }
    return listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").mapIndexed { i, day ->
        day to totals[i]
    }
}

private fun buildSpendingTrendPoints(
    expenses: List<TransactionEntity>,
    period: AnalyticsPeriod,
    curStart: Long,
    curEnd: Long,
): List<TrendPoint> {
    val c = Calendar.getInstance()
    if (period == AnalyticsPeriod.DAILY) {
        val labels = listOf("12a", "4a", "8a", "12p", "4p", "8p")
        val buckets = LongArray(6)
        expenses.forEach { tx ->
            c.timeInMillis = tx.timestamp
            val idx = (c.get(Calendar.HOUR_OF_DAY) / 4).coerceIn(0, 5)
            buckets[idx] += tx.amountMinor
        }
        return labels.mapIndexed { i, label -> TrendPoint(label, buckets[i]) }
    }
    if (period == AnalyticsPeriod.WEEKLY) {
        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val buckets = LongArray(7)
        expenses.forEach { tx ->
            val idx = ((tx.timestamp - curStart) / 86_400_000L).toInt().coerceIn(0, 6)
            buckets[idx] += tx.amountMinor
        }
        return (0 until 7).map { i ->
            c.timeInMillis = curStart + i * 86_400_000L
            TrendPoint(dayFmt.format(c.time), buckets[i])
        }
    }
    if (period == AnalyticsPeriod.CUSTOM_DATE) {
        val span = (curEnd - curStart).coerceAtLeast(86_400_000L)
        val pointCount = 5
        val stepMs = (span / pointCount).coerceAtLeast(1L)
        val buckets = LongArray(pointCount)
        expenses.forEach { tx ->
            val idx = ((tx.timestamp - curStart) / stepMs).toInt().coerceIn(0, pointCount - 1)
            buckets[idx] += tx.amountMinor
        }
        val fmt = SimpleDateFormat("d MMM", Locale.ENGLISH)
        return (0 until pointCount).map { i ->
            c.timeInMillis = curStart + i * stepMs
            TrendPoint(fmt.format(c.time), buckets[i])
        }
    }
    if (period == AnalyticsPeriod.THIS_YEAR) {
        val monthSums = LongArray(12)
        expenses.forEach { tx ->
            c.timeInMillis = tx.timestamp
            val m = c.get(Calendar.MONTH).coerceIn(0, 11)
            monthSums[m] += tx.amountMinor
        }
        val currentMonth = Calendar.getInstance().get(Calendar.MONTH).coerceIn(0, 11)
        val labels = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val startM = (currentMonth - 5).coerceAtLeast(0)
        return (startM..currentMonth).map { idx ->
            TrendPoint(labels[idx], monthSums[idx])
        }
    }

    // Monthly mode: split the month into 5 clean date buckets (e.g. 1-6, 7-12, 13-18, 19-24, 25+)
    val bucketSums = LongArray(5)
    c.timeInMillis = curStart
    val monthFmt = SimpleDateFormat("MMM", Locale.ENGLISH)
    val monthName = monthFmt.format(c.time)
    expenses.forEach { tx ->
        c.timeInMillis = tx.timestamp
        val day = c.get(Calendar.DAY_OF_MONTH)
        val bucket = ((day - 1) / 6).coerceIn(0, 4)
        bucketSums[bucket] += tx.amountMinor
    }
    val dayTags = listOf("1", "7", "13", "19", "25")
    return dayTags.mapIndexed { i, d ->
        TrendPoint("$monthName $d", bucketSums[i])
    }
}

@Composable
private fun SpendingTrendBezierChart(
    points: List<TrendPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    val primaryBlue = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "trend_anim"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.size > 1 && size.width > 0) {
                            val step = size.width.toFloat() / (points.size - 1)
                            val idx = (offset.x / step).roundToInt().coerceIn(0, points.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val padX = 12.dp.toPx()
            val padY = 14.dp.toPx()
            val usableW = (w - padX * 2f).coerceAtLeast(1f)
            val usableH = (h - padY * 2f).coerceAtLeast(1f)
            val maxVal = (points.maxOfOrNull { it.amountMinor } ?: 1L).coerceAtLeast(1L)

            // Horizontal & vertical subtle guide lines
            listOf(0.2f, 0.5f, 0.8f).forEach { frac ->
                drawLine(
                    color = gridColor,
                    start = Offset(padX, h * frac),
                    end = Offset(w - padX, h * frac),
                    strokeWidth = 1.dp.toPx()
                )
            }

            val stepX = if (points.size > 1) usableW / (points.size - 1) else 0f
            val coords = points.mapIndexed { idx, pt ->
                val x = padX + idx * stepX
                val norm = pt.amountMinor.toFloat() / maxVal.toFloat()
                val y = h - padY - norm * usableH * animProgress
                Offset(x, y)
            }

            coords.forEach { pt ->
                drawLine(
                    color = gridColor.copy(alpha = 0.55f),
                    start = Offset(pt.x, padY),
                    end = Offset(pt.x, h - padY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )
            }

            if (coords.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 0 until coords.size - 1) {
                        val p0 = coords[i]
                        val p1 = coords[i + 1]
                        val midX = (p0.x + p1.x) / 2f
                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(strokePath)
                    lineTo(coords.last().x, h - padY)
                    lineTo(coords.first().x, h - padY)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(primaryBlue.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(
                    path = strokePath,
                    brush = Brush.horizontalGradient(listOf(primaryBlue, finColors.chartBlue)),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            coords.forEachIndexed { idx, pt ->
                val isSelected = idx == selectedIndex
                if (isSelected) {
                    drawCircle(color = primaryBlue.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = pt)
                    drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = pt)
                    drawCircle(color = primaryBlue, radius = 3.5.dp.toPx(), center = pt)
                } else {
                    drawCircle(color = primaryBlue, radius = 3.dp.toPx(), center = pt)
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { onSelectIndex(idx) }
                )
            }
        }
    }
}

private data class MonthIncomeExpenseBucket(
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
)

private fun buildSixMonthIncomeExpenseBuckets(transactions: List<TransactionEntity>): List<MonthIncomeExpenseBucket> {
    val labelFmt = SimpleDateFormat("MMM", Locale.ENGLISH)
    val buckets = mutableListOf<MonthIncomeExpenseBucket>()
    val now = Calendar.getInstance()
    for (offset in 5 downTo 0) {
        val c = (now.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
        val mKey = DateFormatUtil.monthKey(c.timeInMillis)
        val (mStart, mEnd) = DateFormatUtil.monthBoundsMillis(mKey)
        var inc = 0L
        var exp = 0L
        transactions.forEach { tx ->
            if (!tx.isDeleted && tx.timestamp in mStart until mEnd) {
                when (tx.type) {
                    TransactionType.INCOME -> inc += tx.amountMinor
                    TransactionType.EXPENSE -> exp += tx.amountMinor
                    else -> {}
                }
            }
        }
        buckets.add(MonthIncomeExpenseBucket(labelFmt.format(c.time), inc, exp))
    }
    return buckets
}

@Composable
private fun SixMonthIncomeExpenseChart(
    buckets: List<MonthIncomeExpenseBucket>,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    val trackColor = finColors.softBlue.copy(alpha = 0.55f)
    val maxVal = buckets.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) }?.coerceAtLeast(1L) ?: 1L
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "six_month_bar_anim"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / buckets.size.coerceAtLeast(1)
            val barW = (slotW * 0.24f).coerceAtMost(16.dp.toPx())
            val gap = 4.dp.toPx()

            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                drawLine(
                    color = trackColor,
                    start = Offset(0f, h * frac),
                    end = Offset(w, h * frac),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
            }

            buckets.forEachIndexed { idx, bucket ->
                val cx = idx * slotW + slotW / 2f
                val leftInc = cx - gap / 2f - barW
                val leftExp = cx + gap / 2f

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(leftInc, 0f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(leftExp, 0f),
                    size = Size(barW, h),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                )

                if (bucket.incomeMinor > 0L) {
                    val incH = ((bucket.incomeMinor.toFloat() / maxVal.toFloat()) * h * animProgress).coerceAtLeast(8.dp.toPx())
                    drawRoundRect(
                        color = finColors.income,
                        topLeft = Offset(leftInc, h - incH),
                        size = Size(barW, incH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
                if (bucket.expenseMinor > 0L) {
                    val expH = ((bucket.expenseMinor.toFloat() / maxVal.toFloat()) * h * animProgress).coerceAtLeast(8.dp.toPx())
                    drawRoundRect(
                        color = finColors.expense,
                        topLeft = Offset(leftExp, h - expH),
                        size = Size(barW, expH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            buckets.forEach { b ->
                Text(
                    text = b.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCustomCategoryDialog(
    existingExpenseCategories: List<CategoryEntity>,
    currencyCode: String,
    isUrdu: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, iconKey: String, optionalLimitMinor: Long?) -> Unit,
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf("") }
    var selectedIconKey by remember { mutableStateOf(SelectableCategoryIcons.first().key) }
    var optionalLimitText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val trimmedName = name.trim()
    val isDuplicate = remember(trimmedName, existingExpenseCategories) {
        trimmedName.isNotEmpty() && existingExpenseCategories.any {
            it.name.trim().equals(trimmedName, ignoreCase = true) ||
                it.nameUrdu.trim().equals(trimmedName, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isUrdu) "نئی کیٹیگری شامل کریں" else "Add Custom Category",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    label = { Text(if (isUrdu) "کیٹیگری کا نام" else "Category Name") },
                    singleLine = true,
                    isError = isDuplicate || errorText != null,
                    supportingText = {
                        when {
                            isDuplicate -> Text(
                                if (isUrdu) "یہ کیٹیگری پہلے سے موجود ہے" else "This category already exists"
                            )
                            errorText != null -> Text(errorText!!)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_name_input")
                )

                Text(
                    text = if (isUrdu) "آئیکون منتخب کریں" else "Choose Icon",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectableCategoryIcons.forEach { option ->
                        val selected = option.key == selectedIconKey
                        Surface(
                            onClick = { selectedIconKey = option.key },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("custom_category_icon_${option.key}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = if (isUrdu) option.labelUr else option.labelEn,
                                    tint = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = optionalLimitText,
                    onValueChange = { optionalLimitText = it },
                    label = {
                        Text(
                            if (isUrdu) "اختیاری ماہانہ بجٹ حد ($currencyCode)"
                            else "Optional Monthly Budget Limit ($currencyCode)"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_budget_limit_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (trimmedName.isBlank()) {
                        errorText = if (isUrdu) "کیٹیگری کا نام لکھیں" else "Please enter a category name"
                        return@Button
                    }
                    if (isDuplicate) {
                        errorText = if (isUrdu) "یہ کیٹیگری پہلے سے موجود ہے" else "This category already exists"
                        return@Button
                    }
                    val parsedLimit = if (optionalLimitText.isBlank()) {
                        null
                    } else {
                        val amt = MoneyFormat.parseToMinor(optionalLimitText)
                        if (amt == null || amt <= 0L) {
                            errorText = if (isUrdu) "درست رقم لکھیں" else "Enter a valid positive limit"
                            return@Button
                        }
                        amt
                    }
                    onSave(trimmedName, selectedIconKey, parsedLimit)
                },
                enabled = !isDuplicate && trimmedName.isNotBlank(),
                modifier = Modifier.testTag("custom_category_save_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}

