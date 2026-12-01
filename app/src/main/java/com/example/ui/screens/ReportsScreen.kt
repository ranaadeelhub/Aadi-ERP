package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.AssetLiabilityKind
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryType
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.BudgetStatusCard
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.DonutSlice
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IncomeExpenseBarChart
import com.example.ui.components.MonthlyBarPoint
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class ReportsTab {
    OVERVIEW, BUDGETS, GOALS, CALENDAR, NET_WORTH
}

@OptIn(ExperimentalLayoutApi::class)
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
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }

    var showBudgetDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var contributeGoalId by remember { mutableStateOf<Long?>(null) }
    var showAssetDialog by remember { mutableStateOf(false) }
    var selectedDayOfMonth by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(strings.reportsTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf(
                        ReportsTab.OVERVIEW to strings.tabOverview,
                        ReportsTab.BUDGETS to strings.tabBudgets,
                        ReportsTab.GOALS to strings.tabGoals,
                        ReportsTab.CALENDAR to strings.tabCalendar,
                        ReportsTab.NET_WORTH to strings.tabNetWorth,
                    )
                    items(tabs) { (tab, label) ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(label) },
                            modifier = Modifier.testTag("reports_tab_${tab.name}")
                        )
                    }
                }
            }

            when (selectedTab) {
                ReportsTab.OVERVIEW -> {
                    item {
                        val sixMonthPoints = remember(state.transactions) {
                            val cal = Calendar.getInstance()
                            val list = mutableListOf<MonthlyBarPoint>()
                            val fmt = SimpleDateFormat("MMM", Locale.ENGLISH)
                            for (offset in 5 downTo 0) {
                                val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
                                val mk = DateFormatUtil.monthKey(c.timeInMillis)
                                val (s, e) = DateFormatUtil.monthBoundsMillis(mk)
                                val mTx = state.transactions.filter { it.timestamp in s until e }
                                val inc = mTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
                                val exp = mTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
                                list.add(MonthlyBarPoint(fmt.format(c.time), inc, exp))
                            }
                            list
                        }
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(strings.incomeVsExpense, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(12.dp))
                                IncomeExpenseBarChart(points = sixMonthPoints)
                            }
                        }
                    }

                    item {
                        val catMap = state.categories.associateBy { it.id }
                        val (mStart, mEnd) = DateFormatUtil.monthBoundsMillis(state.currentMonthKey)
                        val palette = listOf(
                            Color(0xFF0F5C4D), Color(0xFFD97706), Color(0xFF0284C7),
                            Color(0xFFDC2626), Color(0xFF7C3AED), Color(0xFF059669)
                        )
                        val slices = remember(state.transactions, state.categories, isUrdu) {
                            state.transactions
                                .filter { it.type == TransactionType.EXPENSE && it.timestamp in mStart until mEnd }
                                .groupBy { it.categoryId }
                                .entries
                                .mapIndexed { idx, (cid, txs) ->
                                    val cName = cid?.let { catMap[it]?.let { c -> if (isUrdu) c.nameUrdu else c.name } } ?: "Other"
                                    DonutSlice(cName, txs.sumOf { it.amountMinor }, palette[idx % palette.size])
                                }
                                .sortedByDescending { it.valueMinor }
                        }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(strings.categoryBreakdown, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CategoryDonutChart(slices = slices.take(6))
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (slices.isEmpty()) {
                                            Text(strings.noTransactionsYet, style = MaterialTheme.typography.bodySmall)
                                        } else {
                                            slices.take(6).forEach { s ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(s.color))
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Text(s.label, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                                    }
                                                    Text(MoneyFormat.format(s.valueMinor, currency), style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.members.isNotEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(strings.familySpending, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    state.members.forEach { m ->
                                        val spent = state.memberMonthlySpending[m.id] ?: 0L
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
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
                }

                ReportsTab.BUDGETS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.budgetsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            FilledTonalButton(onClick = { showBudgetDialog = true }, modifier = Modifier.testTag("add_budget_button")) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.setBudget)
                            }
                        }
                    }
                    if (state.budgetStatuses.isEmpty()) {
                        item {
                            EmptyStateCard(title = strings.budgetsTitle, subtitle = strings.overallMonthlyBudget)
                        }
                    } else {
                        items(state.budgetStatuses, key = { it.budget.id }) { bs ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BudgetStatusCard(status = bs, currencyCode = currency, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onDeleteBudget(bs.budget.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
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
                            FilledTonalButton(onClick = { showGoalDialog = true }, modifier = Modifier.testTag("add_goal_button")) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.addGoal)
                            }
                        }
                    }
                    if (state.goals.isEmpty()) {
                        item {
                            EmptyStateCard(title = strings.savingsGoalsTitle, subtitle = strings.emergencyFund, icon = Icons.Filled.Savings)
                        }
                    } else {
                        items(state.goals, key = { it.id }) { goal ->
                            val pct = if (goal.targetMinor > 0) ((goal.currentMinor * 100L) / goal.targetMinor).toInt().coerceIn(0, 100) else 0
                            val rem = (goal.targetMinor - goal.currentMinor).coerceAtLeast(0L)
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                            if (goal.isEmergencyFund) {
                                                Text(strings.emergencyFund, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { pct / 100f },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${MoneyFormat.format(goal.currentMinor, currency)} / ${MoneyFormat.format(goal.targetMinor, currency)}", style = MaterialTheme.typography.bodySmall)
                                        Text("$pct%", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("${strings.remaining}: ${MoneyFormat.format(rem, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        val cal = Calendar.getInstance()
                        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        val (mStart, mEnd) = DateFormatUtil.monthBoundsMillis(state.currentMonthKey)
                        val txsInMonth = state.transactions.filter { it.timestamp in mStart until mEnd }
                        val byDay = txsInMonth.groupBy { tx ->
                            Calendar.getInstance().apply { timeInMillis = tx.timestamp }.get(Calendar.DAY_OF_MONTH)
                        }

                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "${strings.calendarTitle} • ${DateFormatUtil.formatMonthLabel(state.currentMonthKey, isUrdu)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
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
                                        val selected = selectedDayOfMonth == day
                                        Surface(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { selectedDayOfMonth = day },
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text("$day", style = MaterialTheme.typography.labelMedium)
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (hasInc) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(finColors.income))
                                                    if (hasExp) Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(finColors.expense))
                                                }
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                val selectedTxs = byDay[selectedDayOfMonth].orEmpty()
                                Text("Day $selectedDayOfMonth (${selectedTxs.size})", style = MaterialTheme.typography.titleSmall)
                                selectedTxs.forEach { tx ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(tx.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                        AmountText(amountMinor = tx.amountMinor, currencyCode = currency, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                ReportsTab.NET_WORTH -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(strings.netWorthTitle, style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                AmountText(
                                    amountMinor = state.netWorthMinor,
                                    currencyCode = currency,
                                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${strings.assets}: ${MoneyFormat.format(state.totalAssetsMinor, currency)}", style = MaterialTheme.typography.bodySmall)
                                    Text("${strings.liabilities}: ${MoneyFormat.format(state.totalLiabilitiesMinor, currency)}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    item {
                        FilledTonalButton(onClick = { showAssetDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.addAssetLiability)
                        }
                    }
                    items(state.assetsLiabilities, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text("${item.kind.name} • ${item.categoryLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                AmountText(
                                    amountMinor = item.valueMinor,
                                    currencyCode = currency,
                                    color = if (item.kind == AssetLiabilityKind.ASSET) finColors.income else finColors.expense
                                )
                                IconButton(onClick = { onDeleteAssetLiability(item.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        var scope by remember { mutableStateOf(BudgetScope.OVERALL) }
        var targetId by remember { mutableStateOf<Long?>(null) }
        var limitText by remember { mutableStateOf("") }
        val expenseCats = state.categories.filter { it.type == CategoryType.EXPENSE }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text(strings.setBudget) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = scope == BudgetScope.OVERALL, onClick = { scope = BudgetScope.OVERALL; targetId = null }, label = { Text("Overall") })
                        FilterChip(selected = scope == BudgetScope.CATEGORY, onClick = { scope = BudgetScope.CATEGORY; targetId = expenseCats.firstOrNull()?.id }, label = { Text(strings.categoryLabel) })
                        if (state.members.isNotEmpty()) {
                            FilterChip(selected = scope == BudgetScope.MEMBER, onClick = { scope = BudgetScope.MEMBER; targetId = state.members.firstOrNull()?.id }, label = { Text(strings.familyMembersTitle) })
                        }
                    }
                    if (scope == BudgetScope.CATEGORY) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            expenseCats.take(8).forEach { c ->
                                FilterChip(
                                    selected = targetId == c.id,
                                    onClick = { targetId = c.id },
                                    label = { Text(if (isUrdu) c.nameUrdu else c.name) }
                                )
                            }
                        }
                    } else if (scope == BudgetScope.MEMBER) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.members.forEach { m ->
                                FilterChip(selected = targetId == m.id, onClick = { targetId = m.id }, label = { Text(m.name) })
                            }
                        }
                    }
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("${strings.amountLabel} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = MoneyFormat.parseToMinor(limitText)
                    if (amt != null && amt > 0L) {
                        onSaveBudget(scope, targetId, amt)
                        showBudgetDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showBudgetDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showGoalDialog) {
        var name by remember { mutableStateOf("") }
        var targetText by remember { mutableStateOf("") }
        var currentText by remember { mutableStateOf("0") }
        var isEmergency by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text(strings.addGoal) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.goalName) }, singleLine = true)
                    OutlinedTextField(value = targetText, onValueChange = { targetText = it }, label = { Text(strings.targetAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = currentText, onValueChange = { currentText = it }, label = { Text(strings.currentAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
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
                        onAddGoal(name.trim(), tgt, cur, null, isEmergency)
                        showGoalDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showGoalDialog = false }) { Text(strings.cancel) } }
        )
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

    if (showAssetDialog) {
        var name by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf(AssetLiabilityKind.ASSET) }
        var cat by remember { mutableStateOf("Gold / Property") }
        var valText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAssetDialog = false },
            title = { Text(strings.addAssetLiability) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = kind == AssetLiabilityKind.ASSET, onClick = { kind = AssetLiabilityKind.ASSET }, label = { Text("Asset") })
                        FilterChip(selected = kind == AssetLiabilityKind.LIABILITY, onClick = { kind = AssetLiabilityKind.LIABILITY }, label = { Text("Liability") })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = cat, onValueChange = { cat = it }, label = { Text(strings.categoryLabel) }, singleLine = true)
                    OutlinedTextField(value = valText, onValueChange = { valText = it }, label = { Text(strings.amountLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val v = MoneyFormat.parseToMinor(valText) ?: 0L
                    if (name.isNotBlank()) {
                        onAddAssetLiability(name, kind, cat, v, "")
                        showAssetDialog = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAssetDialog = false }) { Text(strings.cancel) } }
        )
    }
}
