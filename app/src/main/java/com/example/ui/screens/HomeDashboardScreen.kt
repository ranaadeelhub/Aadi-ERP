package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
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

private data class QuickCategoryShortcut(
    val key: String,
    val labelEn: String,
    val labelUr: String,
    val icon: ImageVector,
    val iconKeyMatch: String?,
    val categoryId: Long? = null,
    val isBills: Boolean = false,
    val isSavings: Boolean = false,
)

private const val MASKED_AMOUNT = "••••••"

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
    onToggleHideBalances: (Boolean) -> Unit = {},
    onQuickCategoryExpense: (Long) -> Unit = {},
    onOpenSavings: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val hideBalances = state.prefs.hideBalances
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val memberMap = state.allMembersById
    val activeAccounts = remember(state.accounts) { state.accounts.filter { !it.isArchived } }
    val topAlert = state.budgetStatuses.maxByOrNull { it.percent }?.takeIf { it.alertLevel != BudgetAlertLevel.NONE }

    val quickCategoryItems = remember(state.categories, strings) {
        val expenseCats = state.categories.filter { it.type == CategoryType.EXPENSE }
        fun findCat(iconKey: String, nameFallback: String): CategoryEntity? =
            expenseCats.firstOrNull {
                it.iconKey.equals(iconKey, ignoreCase = true) ||
                    it.name.equals(nameFallback, ignoreCase = true)
            }

        listOf(
            findCat("food", "Food").let { cat ->
                QuickCategoryShortcut(
                    key = "food",
                    labelEn = cat?.name ?: "Food",
                    labelUr = cat?.nameUrdu ?: "کھانا پینا",
                    icon = Icons.Filled.Restaurant,
                    iconKeyMatch = "food",
                    categoryId = cat?.id
                )
            },
            findCat("gas", "Fuel").let { cat ->
                QuickCategoryShortcut(
                    key = "fuel",
                    labelEn = cat?.name ?: "Petrol",
                    labelUr = cat?.nameUrdu ?: "پیٹرول",
                    icon = Icons.Filled.LocalGasStation,
                    iconKeyMatch = "gas",
                    categoryId = cat?.id
                )
            },
            findCat("bolt", "Electricity").let { cat ->
                QuickCategoryShortcut(
                    key = "electricity",
                    labelEn = cat?.name ?: "Electricity",
                    labelUr = cat?.nameUrdu ?: "بجلی بل",
                    icon = Icons.Filled.ElectricBolt,
                    iconKeyMatch = "bolt",
                    categoryId = cat?.id
                )
            },
            findCat("fire", "Gas").let { cat ->
                QuickCategoryShortcut(
                    key = "gas_bill",
                    labelEn = cat?.name ?: "Gas Bill",
                    labelUr = cat?.nameUrdu ?: "گیس بل",
                    icon = Icons.Filled.LocalFireDepartment,
                    iconKeyMatch = "fire",
                    categoryId = cat?.id
                )
            },
            findCat("cart", "Grocery").let { cat ->
                QuickCategoryShortcut(
                    key = "grocery",
                    labelEn = cat?.name ?: "Grocery",
                    labelUr = cat?.nameUrdu ?: "راشن",
                    icon = Icons.Filled.ShoppingCart,
                    iconKeyMatch = "cart",
                    categoryId = cat?.id
                )
            },
            findCat("bag", "Shopping").let { cat ->
                QuickCategoryShortcut(
                    key = "shopping",
                    labelEn = cat?.name ?: "Shopping",
                    labelUr = cat?.nameUrdu ?: "خریداری",
                    icon = Icons.Filled.ShoppingBag,
                    iconKeyMatch = "bag",
                    categoryId = cat?.id
                )
            },
            QuickCategoryShortcut(
                key = "bills",
                labelEn = "Bills",
                labelUr = "بلز",
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                iconKeyMatch = null,
                isBills = true
            ),
            QuickCategoryShortcut(
                key = "savings",
                labelEn = strings.redesign.savingsLabel,
                labelUr = strings.redesign.savingsLabel,
                icon = Icons.Filled.Savings,
                iconKeyMatch = null,
                isSavings = true
            )
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header: Profile Icon + User Name + Search & Family shortcuts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val displayName = state.prefs.userName.trim()
                        val initial = displayName.firstOrNull()?.uppercaseChar()?.toString()
                        Surface(
                            onClick = onOpenProfile,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("dashboard_profile_icon")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                if (initial != null) {
                                    Text(
                                        text = initial,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = strings.yourNameOptional,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenProfile() }
                                .padding(vertical = 2.dp)
                                .testTag("dashboard_user_name")
                        ) {
                            Text(
                                text = if (displayName.isNotEmpty()) displayName else strings.helloUser,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (displayName.isNotEmpty()) "${strings.helloUser} • ${strings.appTitle}" else strings.appTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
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

            // Hero Balance Card (Blue/Black Gradient + Hide/Show Balance Toggle + Monthly Income & Expense)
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.totalBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            IconButton(
                                onClick = { onToggleHideBalances(!hideBalances) },
                                modifier = Modifier.testTag("dashboard_toggle_balance_visibility")
                            ) {
                                Icon(
                                    imageVector = if (hideBalances) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                    contentDescription = if (hideBalances) strings.redesign.showBalance else strings.redesign.hideBalance,
                                    tint = Color.White
                                )
                            }
                        }

                        if (hideBalances) {
                            Text(
                                text = MASKED_AMOUNT,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_total_balance")
                            )
                        } else {
                            AmountText(
                                amountMinor = state.totalBalanceMinor,
                                currencyCode = currency,
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                                modifier = Modifier.testTag("dashboard_total_balance")
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Monthly Income & Monthly Expense prominent pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroMetricPill(
                                label = strings.monthlyIncome,
                                value = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.monthlyIncomeMinor, currency),
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.weight(1f).testTag("dashboard_monthly_income")
                            )
                            HeroMetricPill(
                                label = strings.monthlyExpense,
                                value = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.monthlyExpenseMinor, currency),
                                tint = Color(0xFFFCA5A5),
                                modifier = Modifier.weight(1f).testTag("dashboard_monthly_expense")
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
                                MonthlyMiniStat(
                                    label = strings.monthlyRemaining,
                                    value = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.monthlyRemainingMinor, currency)
                                )
                                MonthlyMiniStat(
                                    label = strings.todayIncome,
                                    value = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.todayIncomeMinor, currency)
                                )
                                MonthlyMiniStat(
                                    label = strings.todayExpense,
                                    value = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.todayExpenseMinor, currency)
                                )
                            }
                        }
                    }
                }
            }

            // 4 Large Main Action Buttons: Income, Expense, Loans (Udhaar), Transfer
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MainActionTile(
                            label = strings.moneyIn,
                            icon = Icons.Filled.ArrowDownward,
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onQuickAction(TransactionType.INCOME) },
                            modifier = Modifier.weight(1f).testTag("quick_money_in")
                        )
                        MainActionTile(
                            label = strings.moneyOut,
                            icon = Icons.Filled.ArrowUpward,
                            accent = MaterialTheme.colorScheme.secondary,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onQuickAction(TransactionType.EXPENSE) },
                            modifier = Modifier.weight(1f).testTag("quick_money_out")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MainActionTile(
                            label = strings.redesign.loansShortLabel,
                            icon = Icons.Filled.Handshake,
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            onClick = { onOpenModule(ModuleSheetType.LOANS) },
                            modifier = Modifier.weight(1f).testTag("quick_loans")
                        )
                        MainActionTile(
                            label = strings.transfer,
                            icon = Icons.AutoMirrored.Filled.CompareArrows,
                            accent = MaterialTheme.colorScheme.secondary,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onQuickAction(TransactionType.TRANSFER) },
                            modifier = Modifier.weight(1f).testTag("quick_transfer")
                        )
                    }
                }
            }

            // Expense Categories Grid (2 rows x 4 columns)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.redesign.quickCategoriesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        quickCategoryItems.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { shortcut ->
                                    val label = if (isUrdu) shortcut.labelUr else shortcut.labelEn
                                    CategoryGridTile(
                                        label = label,
                                        icon = shortcut.icon,
                                        onClick = {
                                            when {
                                                shortcut.isBills -> onOpenModule(ModuleSheetType.BILLS)
                                                shortcut.isSavings -> onOpenSavings()
                                                shortcut.categoryId != null -> onQuickCategoryExpense(shortcut.categoryId)
                                                else -> onQuickAction(TransactionType.EXPENSE)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("dashboard_cat_${shortcut.key}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (topAlert != null) {
                item {
                    val alertColor = when (topAlert.alertLevel) {
                        BudgetAlertLevel.OVER_100 -> finColors.expense
                        BudgetAlertLevel.WARN_90 -> finColors.warning
                        else -> MaterialTheme.colorScheme.primary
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
                                text = "${topAlert.label}: ${topAlert.percent}% (${if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(topAlert.spentMinor, currency)})",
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
                    TextButton(
                        onClick = onOpenAccounts,
                        modifier = Modifier.testTag("dashboard_view_accounts_button")
                    ) {
                        Text(strings.viewAll)
                    }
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
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                if (hideBalances) {
                                    Text(
                                        text = MASKED_AMOUNT,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                } else {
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
            }

            // Family & Finance Tools Launcher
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
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleSmall, color = tint, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun MonthlyMiniStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun MainActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CategoryGridTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
