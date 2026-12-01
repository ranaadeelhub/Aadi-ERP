package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.ui.BudgetAlertLevel
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.LocalFinanceColors
import com.example.util.MoneyFormat

enum class ModuleSheetType {
    FAMILY, LOANS, BILLS, INSTALLMENTS, COMMITTEES, RECURRING, UNIVERSAL_SEARCH
}

@Composable
fun HomeDashboardScreen(
    state: FinanceUiState,
    onQuickAction: (TransactionType) -> Unit,
    onOpenAllTransactions: () -> Unit,
    onOpenAccounts: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onOpenModule: (ModuleSheetType) -> Unit,
    onOpenUpdateSheet: () -> Unit = {},
    onUpdateNow: () -> Unit = {},
    onRemindLaterUpdate: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val accountMap = state.accounts.associateBy { it.id }
    val catMap = state.categories.associateBy { it.id }
    val memberMap = state.allMembersById
    val activeAccounts = state.accounts.filter { !it.isArchived }
    val topAlert = state.budgetStatuses.maxByOrNull { it.percent }?.takeIf { it.alertLevel != BudgetAlertLevel.NONE }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (state.prefs.userName.isNotBlank()) {
                                "${strings.helloUser}, ${state.prefs.userName}"
                            } else {
                                strings.helloUser
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.updateState.availableRelease?.let { rel ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onOpenUpdateSheet() }
                                    .testTag("dashboard_update_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SystemUpdate,
                                        contentDescription = strings.updater.updateAvailableTitle,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "v${rel.versionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        IconButton(
                            onClick = { onOpenModule(ModuleSheetType.UNIVERSAL_SEARCH) },
                            modifier = Modifier.testTag("dashboard_search_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = strings.searchHint)
                        }
                        IconButton(
                            onClick = { onOpenModule(ModuleSheetType.FAMILY) },
                            modifier = Modifier.testTag("dashboard_family_button")
                        ) {
                            Icon(Icons.Filled.Group, contentDescription = strings.familyMembersTitle)
                        }
                    }
                }
            }

            if (state.updateState.showDashboardBanner) {
                state.updateState.availableRelease?.let { rel ->
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUpdateSheet() }
                                .testTag("dashboard_update_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SystemUpdate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = strings.updater.updateAvailableTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = "v${rel.versionName} • ${rel.publishedAtFormatted}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onRemindLaterUpdate,
                                        modifier = Modifier.testTag("dashboard_update_dismiss")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = strings.updater.remindMeLater,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onUpdateNow,
                                        modifier = Modifier.weight(1f).testTag("dashboard_update_now_button")
                                    ) {
                                        Text(strings.updater.updateNow)
                                    }
                                    TextButton(
                                        onClick = onOpenUpdateSheet,
                                        modifier = Modifier.testTag("dashboard_update_details_button")
                                    ) {
                                        Text(strings.updater.whatsNewLabel)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hero Balance Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(listOf(finColors.heroStart, finColors.heroEnd))
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Text(
                            text = strings.totalBalance,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        AmountText(
                            amountMinor = state.totalBalanceMinor,
                            currencyCode = currency,
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            modifier = Modifier.testTag("dashboard_total_balance")
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroMetricPill(
                                label = strings.todayIncome,
                                value = MoneyFormat.format(state.todayIncomeMinor, currency),
                                tint = Color(0xFF86EFAC),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricPill(
                                label = strings.todayExpense,
                                value = MoneyFormat.format(state.todayExpenseMinor, currency),
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MonthlyMiniStat(strings.monthlyIncome, MoneyFormat.format(state.monthlyIncomeMinor, currency))
                                MonthlyMiniStat(strings.monthlyExpense, MoneyFormat.format(state.monthlyExpenseMinor, currency))
                                MonthlyMiniStat(strings.monthlyRemaining, MoneyFormat.format(state.monthlyRemainingMinor, currency))
                            }
                        }
                    }
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionButton(
                        label = strings.moneyIn,
                        icon = Icons.Filled.ArrowDownward,
                        tint = finColors.income,
                        bg = finColors.incomeContainer,
                        onClick = { onQuickAction(TransactionType.INCOME) },
                        modifier = Modifier.weight(1f).testTag("quick_money_in")
                    )
                    QuickActionButton(
                        label = strings.moneyOut,
                        icon = Icons.Filled.ArrowUpward,
                        tint = finColors.expense,
                        bg = finColors.expenseContainer,
                        onClick = { onQuickAction(TransactionType.EXPENSE) },
                        modifier = Modifier.weight(1f).testTag("quick_money_out")
                    )
                    QuickActionButton(
                        label = strings.transfer,
                        icon = Icons.AutoMirrored.Filled.CompareArrows,
                        tint = finColors.transfer,
                        bg = finColors.transferContainer,
                        onClick = { onQuickAction(TransactionType.TRANSFER) },
                        modifier = Modifier.weight(1f).testTag("quick_transfer")
                    )
                }
            }

            if (topAlert != null) {
                item {
                    val alertColor = when (topAlert.alertLevel) {
                        BudgetAlertLevel.OVER_100 -> finColors.expense
                        BudgetAlertLevel.WARN_90 -> finColors.warning
                        else -> finColors.goldAccent
                    }
                    Surface(
                        color = alertColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = alertColor)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "${topAlert.label}: ${topAlert.percent}% (${MoneyFormat.format(topAlert.spentMinor, currency)})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = alertColor
                            )
                        }
                    }
                }
            }

            // Accounts Overview
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.accountsOverview, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenAccounts) { Text(strings.viewAll) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(activeAccounts, key = { it.id }) { acc ->
                        val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                        Card(
                            modifier = Modifier
                                .width(156.dp)
                                .clickable { onOpenAccounts() },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = acc.name,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AmountText(
                                    amountMinor = bal,
                                    currencyCode = currency,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (bal < 0) finColors.expense else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Phase 2 Family Modules Quick Launcher
            item {
                Text(strings.quickModules, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val modules = listOf(
                        Triple(ModuleSheetType.FAMILY, strings.familyMembersTitle, Icons.Filled.Group),
                        Triple(ModuleSheetType.LOANS, strings.loansTitle, Icons.Filled.Handshake),
                        Triple(ModuleSheetType.BILLS, strings.billsTitle, Icons.AutoMirrored.Filled.ReceiptLong),
                        Triple(ModuleSheetType.INSTALLMENTS, strings.installmentsTitle, Icons.Filled.CalendarMonth),
                        Triple(ModuleSheetType.COMMITTEES, strings.committeesTitle, Icons.Filled.AccountBalance),
                        Triple(ModuleSheetType.RECURRING, strings.recurringTitle, Icons.Filled.Autorenew),
                    )
                    items(modules) { (modType, title, icon) ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenModule(modType) }
                                .testTag("module_${modType.name}"),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Recent Transactions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.recentTransactions, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onOpenAllTransactions) { Text(strings.viewAll) }
                }
            }

            if (state.transactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = strings.noTransactionsYet,
                        subtitle = strings.noTransactionsHint,
                        icon = Icons.Filled.Payments
                    )
                }
            } else {
                items(state.transactions.take(8), key = { it.id }) { tx ->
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
                        onClick = { onEditTransaction(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, color = tint, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun MonthlyMiniStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
