package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Autorenew
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.business.db.BusinessProfileEntity
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.ui.BudgetAlertLevel
import com.example.ui.FinanceUiState
import com.example.ui.components.AmountText
import com.example.ui.components.AnimatedGlassProgressBar
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.ProfileSwitcherMenuButton
import com.example.ui.components.SparklineTrendChart
import com.example.ui.components.TransactionRowItem
import com.example.ui.theme.DashboardLayoutStyle
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalProfileAppearance
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.util.Calendar
import kotlin.math.roundToInt

enum class ModuleSheetType {
    FAMILY, LOANS, BILLS, INSTALLMENTS, COMMITTEES, RECURRING, UNIVERSAL_SEARCH
}

private data class QuickCategoryShortcut(
    val key: String,
    val labelEn: String,
    val labelUr: String,
    val icon: ImageVector,
    val categoryId: Long? = null,
    val isBills: Boolean = false,
    val isSavings: Boolean = false,
)

private const val MASKED_AMOUNT = "••••••••"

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
    onOpenBudgets: () -> Unit = onOpenSavings,
    onOpenNotifications: () -> Unit = onOpenUpdateSheet,
    onOpenAssistant: () -> Unit = {},
    onOpenCategoryLedger: (CategoryEntity) -> Unit = { cat -> onQuickCategoryExpense(cat.id) },
    onOpenReceipt: (TransactionEntity) -> Unit = onEditTransaction,
    businessProfiles: List<BusinessProfileEntity> = emptyList(),
    onSwitchToBusiness: (Long) -> Unit = {},
    onCreateBusinessProfile: (String) -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenIncomeLedger: () -> Unit = { onQuickAction(TransactionType.INCOME) },
    onOpenExpenseLedger: () -> Unit = { onQuickAction(TransactionType.EXPENSE) },
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val glassStr = strings.redesign.glass
    val finColors = LocalFinanceColors.current
    val profileAppearance = LocalProfileAppearance.current
    val isCompactLayout = profileAppearance.dashboardLayout == DashboardLayoutStyle.COMPACT || profileAppearance.compactCards
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val hideBalances = state.prefs.hideBalances
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val memberMap = state.allMembersById

    // Compute real monthly % changes vs previous month
    val (monthlyChangePct, incomeChangePct, expenseChangePct) = remember(
        state.transactions, state.monthlyIncomeMinor, state.monthlyExpenseMinor, state.currentMonthKey
    ) {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        val prevKey = DateFormatUtil.monthKey(cal.timeInMillis)
        val (pStart, pEnd) = DateFormatUtil.monthBoundsMillis(prevKey)
        val prevTx = state.transactions.filter { it.timestamp in pStart until pEnd }
        val prevInc = prevTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val prevExp = prevTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }
        val currentNet = state.monthlyIncomeMinor - state.monthlyExpenseMinor
        val prevNet = prevInc - prevExp
        val netPct = when {
            prevNet != 0L -> (((currentNet - prevNet).toDouble() / kotlin.math.abs(prevNet).toDouble()) * 100.0).roundToInt()
            state.monthlyIncomeMinor > 0L && state.monthlyExpenseMinor == 0L -> 100
            state.monthlyExpenseMinor > state.monthlyIncomeMinor -> -100
            currentNet > 0L -> 100
            else -> 0
        }
        val incPct = when {
            prevInc > 0L -> (((state.monthlyIncomeMinor - prevInc).toDouble() / prevInc.toDouble()) * 100.0).roundToInt()
            state.monthlyIncomeMinor > 0L -> 100
            else -> 0
        }
        val expPct = when {
            prevExp > 0L -> (((state.monthlyExpenseMinor - prevExp).toDouble() / prevExp.toDouble()) * 100.0).roundToInt()
            state.monthlyExpenseMinor > 0L -> 100
            else -> 0
        }
        Triple(netPct, incPct, expPct)
    }

    // Real current-month top expense categories for compact Spending Overview chart
    val topSpendingCategories = remember(state.transactions, state.categories, state.currentMonthKey) {
        val (mStart, mEnd) = DateFormatUtil.monthBoundsMillis(state.currentMonthKey)
        val totals = state.transactions
            .filter { it.type == TransactionType.EXPENSE && it.timestamp in mStart until mEnd }
            .groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
        totals.entries
            .sortedByDescending { it.value }
            .take(4)
            .map { (catId, amount) ->
                val cat = catMap[catId]
                val name = if (isUrdu) cat?.nameUrdu?.ifBlank { cat.name } ?: "دیگر" else cat?.name ?: "Other"
                name to amount
            }
    }

    // Build real sparkline points from running net progression across recent transactions
    val sparklinePoints = remember(state.transactions, state.totalBalanceMinor) {
        val recent = state.transactions.take(12).reversed()
        if (recent.isEmpty()) {
            listOf(1f, 1f)
        } else {
            var running = 0f
            val pts = mutableListOf(0f)
            recent.forEach { tx ->
                when (tx.type) {
                    TransactionType.INCOME, TransactionType.BALANCE_ADJUSTMENT, TransactionType.LOAN_RECEIVED, TransactionType.COMMITTEE_PAYOUT ->
                        running += tx.amountMinor.toFloat()
                    TransactionType.EXPENSE, TransactionType.LOAN_GIVEN, TransactionType.LOAN_REPAYMENT, TransactionType.SAVINGS_CONTRIBUTION, TransactionType.COMMITTEE_CONTRIBUTION ->
                        running -= tx.amountMinor.toFloat()
                    else -> {}
                }
                pts.add(running)
            }
            if (pts.size < 2) listOf(0f, running) else pts
        }
    }

    // Monthly budget summary (prefer overall budget, else aggregate category budgets)
    val budgetSummary = remember(state.budgetStatuses, state.monthlyExpenseMinor) {
        val overall = state.budgetStatuses.firstOrNull { it.budget.scope == BudgetScope.OVERALL }
        if (overall != null) {
            overall
        } else {
            val catStatuses = state.budgetStatuses.filter { it.budget.scope == BudgetScope.CATEGORY }
            if (catStatuses.isNotEmpty()) {
                val totalLimit = catStatuses.sumOf { it.budget.limitMinor }.coerceAtLeast(1L)
                val totalSpent = catStatuses.sumOf { it.spentMinor }
                val pct = ((totalSpent * 100L) / totalLimit).toInt()
                com.example.ui.BudgetStatus(
                    budget = catStatuses.first().budget,
                    label = glassStr.monthlyBudget,
                    spentMinor = totalSpent,
                    remainingMinor = totalLimit - totalSpent,
                    percent = pct,
                    alertLevel = when {
                        pct >= 100 -> BudgetAlertLevel.OVER_100
                        pct >= 90 -> BudgetAlertLevel.WARN_90
                        pct >= 75 -> BudgetAlertLevel.WARN_75
                        else -> BudgetAlertLevel.NONE
                    }
                )
            } else {
                null
            }
        }
    }

    val unpaidBillsCount = remember(state.bills) { state.bills.count { !it.isPaid } }
    val hasNotificationBadge = state.updateState.availableRelease != null || unpaidBillsCount > 0

    val quickCategoryItems = remember(state.categories, strings) {
        val expenseCats = state.categories.filter { it.type == CategoryType.EXPENSE }
        fun findCat(iconKey: String, nameFallback: String): CategoryEntity? =
            expenseCats.firstOrNull {
                it.iconKey.equals(iconKey, ignoreCase = true) ||
                    it.name.equals(nameFallback, ignoreCase = true)
            }

        listOf(
            findCat("food", "Food").let { cat ->
                QuickCategoryShortcut("food", cat?.name ?: "Food", cat?.nameUrdu ?: "کھانا پینا", Icons.Outlined.Restaurant, cat?.id)
            },
            findCat("cart", "Grocery").let { cat ->
                QuickCategoryShortcut("grocery", cat?.name ?: "Grocery", cat?.nameUrdu ?: "راشن", Icons.Outlined.ShoppingCart, cat?.id)
            },
            findCat("bag", "Shopping").let { cat ->
                QuickCategoryShortcut("shopping", cat?.name ?: "Shopping", cat?.nameUrdu ?: "خریداری", Icons.Outlined.ShoppingBag, cat?.id)
            },
            findCat("bus", "Transportation").let { cat ->
                QuickCategoryShortcut("transport", cat?.name ?: "Transport", cat?.nameUrdu ?: "ٹرانسپورٹ", Icons.Outlined.DirectionsBus, cat?.id)
            },
            findCat("gas", "Fuel").let { cat ->
                QuickCategoryShortcut("fuel", cat?.name ?: "Fuel", cat?.nameUrdu ?: "پیٹرول", Icons.Outlined.LocalGasStation, cat?.id)
            },
            findCat("bolt", "Electricity").let { cat ->
                QuickCategoryShortcut("electricity", cat?.name ?: "Electricity", cat?.nameUrdu ?: "بجلی بل", Icons.Outlined.ElectricBolt, cat?.id)
            },
            findCat("medical", "Medical").let { cat ->
                QuickCategoryShortcut("medical", cat?.name ?: "Medical", cat?.nameUrdu ?: "علاج / دوائی", Icons.Outlined.MedicalServices, cat?.id)
            },
            findCat("school", "Education").let { cat ->
                QuickCategoryShortcut("education", cat?.name ?: "Education", cat?.nameUrdu ?: "تعلیم / فیس", Icons.Outlined.School, cat?.id)
            },
            findCat("fire", "Gas").let { cat ->
                QuickCategoryShortcut("gas_bill", cat?.name ?: "Gas Bill", cat?.nameUrdu ?: "گیس بل", Icons.Outlined.LocalFireDepartment, cat?.id)
            },
            findCat("other", "Other").let { cat ->
                QuickCategoryShortcut("other", cat?.name ?: "Other", cat?.nameUrdu ?: "دیگر اخراجات", Icons.Outlined.Category, cat?.id)
            },
            QuickCategoryShortcut("bills", "Bills", "بلز", Icons.AutoMirrored.Outlined.ReceiptLong, isBills = true),
            QuickCategoryShortcut("savings", strings.redesign.savingsLabel, strings.redesign.savingsLabel, Icons.Outlined.Savings, isSavings = true)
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
            contentPadding = PaddingValues(
                start = if (isCompactLayout) 12.dp else 16.dp,
                end = if (isCompactLayout) 12.dp else 16.dp,
                top = if (isCompactLayout) 8.dp else 12.dp,
                bottom = 108.dp
            ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactLayout) 10.dp else 16.dp)
        ) {
            // A. Top Header (transparent) — AADI Finance logo + branding, notification icon, profile avatar
            item {
                val displayName = state.prefs.userName.trim()
                val initial = displayName.firstOrNull()?.uppercaseChar()?.toString()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, finColors.deepBlue))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.batvio_logo_icon_1798033758691),
                                contentDescription = glassStr.brandTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp))
                            )
                        }
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenProfile() }
                                .padding(vertical = 2.dp)
                                .testTag("dashboard_user_name")
                        ) {
                            Text(
                                text = glassStr.brandTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (displayName.isNotEmpty()) displayName else "Your Money, Clearly.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.updateState.availableRelease?.let { rel ->
                            Surface(
                                color = finColors.glassSurface,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, finColors.glassBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onOpenUpdateSheet() }
                                    .testTag("dashboard_update_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SystemUpdate,
                                        contentDescription = strings.updater.updateAvailableTitle,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "v${rel.versionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        // Offline Personal AI Assistant button with sparkle icon & blue-violet gradient glow (48.dp touch target)
                        val pulseTransition = rememberInfiniteTransition(label = "ai_glow")
                        val glowAlpha by pulseTransition.animateFloat(
                            initialValue = 0.28f,
                            targetValue = 0.58f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 1900),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "ai_glow_alpha"
                        )
                        IconButton(
                            onClick = onOpenAssistant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_open_assistant_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = CircleShape,
                                        ambientColor = Color(0xFF7C3AED).copy(alpha = glowAlpha),
                                        spotColor = Color(0xFF2563EB).copy(alpha = glowAlpha),
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF2563EB), Color(0xFF7C3AED))
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = if (isUrdu) "BATVIO سمارٹ اسسٹنٹ" else "BATVIO AI Assistant",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        // Notification glass icon button (48.dp touch target)
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_notifications_button")
                        ) {
                            Surface(
                                shape = profileAppearance.iconStyle.containerShape(12),
                                color = finColors.glassSurface,
                                border = BorderStroke(1.dp, finColors.glassBorder),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = glassStr.notificationsTitle,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    if (hasNotificationBadge) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = (-7).dp, y = 7.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(finColors.expense)
                                        )
                                    }
                                }
                            }
                        }

                        // Family profile avatar (48.dp touch target)
                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("dashboard_profile_icon")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(2.dp, finColors.glassHighlight),
                                modifier = Modifier
                                    .size(38.dp)
                                    .shadow(4.dp, CircleShape, ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    if (initial != null) {
                                        Text(
                                            text = initial,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = strings.yourNameOptional,
                                            tint = Color.White,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Modern three-dot (⋮) profile-switching menu
                        ProfileSwitcherMenuButton(
                            isUrdu = isUrdu,
                            isBusinessActive = false,
                            activeBusinessId = -1L,
                            businessProfiles = businessProfiles,
                            onSelectPersonal = {},
                            onSelectBusiness = onSwitchToBusiness,
                            onCreateBusinessProfile = onCreateBusinessProfile,
                            onOpenAppearance = onOpenAppearance,
                            testTag = "dashboard_profile_menu_button"
                        )
                    }
                }
            }

            // Optional Update Available Glass Banner
            if (state.updateState.showDashboardBanner) {
                state.updateState.availableRelease?.let { rel ->
                    item {
                        GlassCard(
                            cornerRadius = 22.dp,
                            onClick = onOpenUpdateSheet,
                            modifier = Modifier.testTag("dashboard_update_banner")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(finColors.softBlue),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.SystemUpdate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = strings.updater.updateAvailableTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "v${rel.versionName} • ${rel.publishedAtFormatted}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onRemindLaterUpdate,
                                    modifier = Modifier.testTag("dashboard_update_dismiss")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = strings.updater.remindMeLater,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onUpdateNow,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f).testTag("dashboard_update_now_button")
                                ) {
                                    Text(strings.updater.updateNow, color = Color.White)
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

            // B. Total Balance Blue Gradient Hero Card (blue gradient + frosted glass sheen, eye toggle, bold balance, glass wallet icon, % pill + white sparkline)
            item {
                val heroShape = RoundedCornerShape(28.dp)
                val borderBrush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.36f),
                        Color.White.copy(alpha = 0.08f)
                    )
                )
                val cardBrush = Brush.linearGradient(
                    colors = listOf(
                        finColors.heroStart,
                        finColors.heroEnd,
                        finColors.chartBlue
                    )
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 14.dp,
                            shape = heroShape,
                            ambientColor = finColors.heroEnd.copy(alpha = 0.32f),
                            spotColor = finColors.heroStart.copy(alpha = 0.32f),
                            clip = false
                        )
                        .clip(heroShape),
                    shape = heroShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, borderBrush)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(cardBrush)
                    ) {
                        // Subtle geometric rings for modern fintech depth (lightweight, zero blur)
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 46.dp, y = (-52).dp)
                                .size(190.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.09f))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 64.dp, y = 78.dp)
                                .size(180.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                        )

                        Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = strings.totalBalance,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.88f)
                                    )
                                    IconButton(
                                        onClick = { onToggleHideBalances(!hideBalances) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("dashboard_toggle_balance_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (hideBalances) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                            contentDescription = if (hideBalances) strings.redesign.showBalance else strings.redesign.hideBalance,
                                            tint = Color.White.copy(alpha = 0.92f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                Surface(
                                    onClick = onOpenAccounts,
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                                ) {
                                    Text(
                                        text = "${state.accounts.count { !it.isArchived }} ${strings.accountsOverview}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val formattedBalance = remember(state.totalBalanceMinor, currency) {
                                MoneyFormat.format(state.totalBalanceMinor, currency)
                            }
                            val balanceFontSp = remember(formattedBalance) {
                                when {
                                    formattedBalance.length <= 12 -> 31f
                                    formattedBalance.length <= 15 -> 26f
                                    formattedBalance.length <= 18 -> 22f
                                    formattedBalance.length <= 22 -> 19f
                                    else -> 16f
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (hideBalances) {
                                        Text(
                                            text = MASKED_AMOUNT,
                                            style = MaterialTheme.typography.displaySmall.copy(
                                                fontSize = 30.sp,
                                                letterSpacing = 2.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.testTag("dashboard_total_balance")
                                        )
                                    } else {
                                        Text(
                                            text = formattedBalance,
                                            style = MaterialTheme.typography.displaySmall.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontSize = balanceFontSp.sp,
                                                lineHeight = (balanceFontSp + 6f).sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.White,
                                            maxLines = 2,
                                            softWrap = true,
                                            modifier = Modifier.testTag("dashboard_total_balance")
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                // Frosted glass wallet emblem on blue gradient
                                Surface(
                                    onClick = onOpenAccounts,
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f)),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalanceWallet,
                                            contentDescription = glassStr.walletTitle,
                                            tint = Color.White,
                                            modifier = Modifier.size(23.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Monthly % change pill + white Canvas Bezier sparkline
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isPositiveChange = monthlyChangePct >= 0
                                val pillBg = Color.White.copy(alpha = 0.92f)
                                val pillFg = if (isPositiveChange) finColors.income else finColors.expense
                                val pctLabel = if (monthlyChangePct > 0) "+$monthlyChangePct%" else "$monthlyChangePct%"

                                Surface(
                                    color = pillBg,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPositiveChange) Icons.AutoMirrored.Outlined.TrendingUp else Icons.AutoMirrored.Outlined.TrendingDown,
                                            contentDescription = null,
                                            tint = pillFg,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "$pctLabel • ${glassStr.thisMonth}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = pillFg
                                        )
                                    }
                                }

                                SparklineTrendChart(
                                    points = sparklinePoints,
                                    lineColor = Color.White,
                                    modifier = Modifier
                                        .width(108.dp)
                                        .height(32.dp)
                                )
                            }
                        }
                    }
                }
            }

            // C. Two Colorful Side-by-Side Income (Green) & Expense (Coral/Red) Cards opening dedicated ledgers
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val incomeGradient = Brush.linearGradient(
                        listOf(Color(0xFF047857), Color(0xFF10B981))
                    )
                    val expenseGradient = Brush.linearGradient(
                        listOf(Color(0xFFDC2626), Color(0xFFF43F5E))
                    )
                    val cardShape = RoundedCornerShape(22.dp)

                    Surface(
                        onClick = onOpenIncomeLedger,
                        shape = cardShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(1f)
                            .shadow(
                                elevation = 8.dp,
                                shape = cardShape,
                                ambientColor = finColors.income.copy(alpha = 0.28f),
                                spotColor = finColors.income.copy(alpha = 0.28f),
                                clip = false
                            )
                            .testTag("quick_money_in")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(incomeGradient)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDownward,
                                        contentDescription = glassStr.incomeShort,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.20f)
                                ) {
                                    Text(
                                        text = if (incomeChangePct > 0) "+$incomeChangePct%" else "$incomeChangePct%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = glassStr.incomeShort,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.90f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.monthlyIncomeMinor, currency),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = InterFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("dashboard_monthly_income")
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenExpenseLedger,
                        shape = cardShape,
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .weight(1f)
                            .shadow(
                                elevation = 8.dp,
                                shape = cardShape,
                                ambientColor = finColors.expense.copy(alpha = 0.28f),
                                spotColor = finColors.expense.copy(alpha = 0.28f),
                                clip = false
                            )
                            .testTag("quick_money_out")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(expenseGradient)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = glassStr.expenseShort,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.20f)
                                ) {
                                    Text(
                                        text = if (expenseChangePct > 0) "+$expenseChangePct%" else "$expenseChangePct%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = InterFontFamily,
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = glassStr.expenseShort,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.90f),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(state.monthlyExpenseMinor, currency),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = InterFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("dashboard_monthly_expense")
                            )
                        }
                    }
                }
            }

            // D. Monthly Budget Glass Card
            item {
                GlassCard(
                    cornerRadius = 22.dp,
                    onClick = onOpenBudgets,
                    modifier = Modifier.testTag("dashboard_monthly_budget_card")
                ) {
                    val usedPct = budgetSummary?.percent ?: 0
                    val progress = (usedPct / 100f).coerceIn(0f, 1f)
                    val barColors = when (budgetSummary?.alertLevel) {
                        BudgetAlertLevel.OVER_100 -> listOf(finColors.expense, finColors.expense.copy(alpha = 0.8f))
                        BudgetAlertLevel.WARN_90 -> listOf(finColors.warning, finColors.expense)
                        else -> listOf(MaterialTheme.colorScheme.primary, finColors.chartBlue)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(finColors.softBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TrackChanges,
                                    contentDescription = glassStr.monthlyBudget,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Text(
                                text = glassStr.monthlyBudget,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        val budgetAlertCount = remember(state.budgetStatuses) {
                            state.budgetStatuses.count { it.alertLevel != BudgetAlertLevel.NONE }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (budgetAlertCount > 0) {
                                Surface(
                                    color = finColors.expenseContainer,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "$budgetAlertCount ${strings.personalUpgrade.budgetAlertsCountSuffix}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = finColors.expense,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Surface(
                                color = finColors.softBlue,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = if (budgetSummary != null) "$usedPct% ${glassStr.budgetUsedSuffix}" else strings.setBudget,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (budgetSummary?.alertLevel == BudgetAlertLevel.OVER_100) finColors.expense else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    AnimatedGlassProgressBar(
                        progress = if (budgetSummary != null) progress else 0f,
                        height = 9.dp,
                        fillColors = barColors
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (budgetSummary != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${strings.spent}: ${MoneyFormat.format(budgetSummary.spentMinor, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${strings.remaining}: ${MoneyFormat.format(budgetSummary.remainingMinor, currency)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (budgetSummary.remainingMinor < 0) finColors.expense else finColors.income
                            )
                        }
                    } else {
                        Text(
                            text = glassStr.tapToSetBudget,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // D2. Spending Overview Chart Card (real DB category breakdown)
            if (topSpendingCategories.isNotEmpty()) {
                item {
                    val maxAmount = topSpendingCategories.maxOf { it.second }.coerceAtLeast(1L)
                    GlassCard(
                        cornerRadius = 22.dp,
                        onClick = onOpenExpenseLedger,
                        modifier = Modifier.testTag("dashboard_spending_chart_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isUrdu) "اخراجات کا خلاصہ" else "Spending Overview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isUrdu) "لیجر دیکھیں" else "View Ledger",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val palette = listOf(
                            Color(0xFFEF4444),
                            Color(0xFFF59E0B),
                            Color(0xFF3B82F6),
                            Color(0xFF8B5CF6),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            topSpendingCategories.forEachIndexed { idx, (label, amt) ->
                                val barColor = palette[idx % palette.size]
                                val frac = (amt.toFloat() / maxAmount.toFloat()).coerceIn(0.05f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (hideBalances) MASKED_AMOUNT else MoneyFormat.format(amt, currency),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = InterFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(barColor.copy(alpha = 0.14f))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(frac)
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(barColor, barColor.copy(alpha = 0.72f))
                                                    )
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Compact Quick Actions & Family Tools Strip (Transfer, Loans, Bills, Family, Search...)
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        GlassToolPill(
                            label = strings.transfer,
                            icon = Icons.AutoMirrored.Outlined.CompareArrows,
                            onClick = { onQuickAction(TransactionType.TRANSFER) },
                            modifier = Modifier.testTag("quick_transfer")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.redesign.loansShortLabel,
                            icon = Icons.Outlined.Handshake,
                            onClick = { onOpenModule(ModuleSheetType.LOANS) },
                            modifier = Modifier.testTag("quick_loans")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.billsTitle,
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                            onClick = { onOpenModule(ModuleSheetType.BILLS) },
                            modifier = Modifier.testTag("module_${ModuleSheetType.BILLS.name}")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.familyMembersTitle,
                            icon = Icons.Outlined.Group,
                            onClick = { onOpenModule(ModuleSheetType.FAMILY) },
                            modifier = Modifier.testTag("module_${ModuleSheetType.FAMILY.name}")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.installmentsTitle,
                            icon = Icons.Outlined.CalendarMonth,
                            onClick = { onOpenModule(ModuleSheetType.INSTALLMENTS) },
                            modifier = Modifier.testTag("module_${ModuleSheetType.INSTALLMENTS.name}")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.committeesTitle,
                            icon = Icons.Outlined.AccountBalance,
                            onClick = { onOpenModule(ModuleSheetType.COMMITTEES) },
                            modifier = Modifier.testTag("module_${ModuleSheetType.COMMITTEES.name}")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.recurringTitle,
                            icon = Icons.Outlined.Autorenew,
                            onClick = { onOpenModule(ModuleSheetType.RECURRING) },
                            modifier = Modifier.testTag("module_${ModuleSheetType.RECURRING.name}")
                        )
                    }
                    item {
                        GlassToolPill(
                            label = strings.filterAll,
                            icon = Icons.Outlined.Search,
                            onClick = { onOpenModule(ModuleSheetType.UNIVERSAL_SEARCH) },
                            modifier = Modifier.testTag("dashboard_search_button")
                        )
                    }
                }
            }

            // Quick Expense Categories Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.redesign.quickCategoriesTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    LazyRow(
                        modifier = Modifier.testTag("dashboard_categories_row"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(quickCategoryItems, key = { it.key }) { shortcut ->
                            val label = if (isUrdu) shortcut.labelUr else shortcut.labelEn
                            GlassCategoryChip(
                                label = label,
                                icon = shortcut.icon,
                                onClick = {
                                    when {
                                        shortcut.isBills -> onOpenModule(ModuleSheetType.BILLS)
                                        shortcut.isSavings -> onOpenSavings()
                                        shortcut.categoryId != null -> {
                                            val cat = catMap[shortcut.categoryId]
                                            if (cat != null) onOpenCategoryLedger(cat)
                                            else onQuickCategoryExpense(shortcut.categoryId)
                                        }
                                        else -> onQuickAction(TransactionType.EXPENSE)
                                    }
                                },
                                modifier = Modifier.testTag("dashboard_cat_${shortcut.key}")
                            )
                        }
                    }
                }
            }

            // AI Assistant Shortcut Card (offline Personal AI Assistant)
            item {
                val aiShape = RoundedCornerShape(22.dp)
                Surface(
                    onClick = onOpenAssistant,
                    shape = aiShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, aiShape, ambientColor = Color(0xFF6366F1).copy(alpha = 0.25f), clip = false)
                        .testTag("dashboard_ai_shortcut_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF7C3AED))))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = if (isUrdu) "پرسنل اے آئی اسسٹنٹ" else "AI Financial Assistant",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUrdu) "BATVIO سمارٹ اسسٹنٹ" else "BATVIO AI Assistant",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (isUrdu) "اپنے اخراجات اور بجٹ کا آف لائن تجزیہ پوچھیں" else "Ask about your spending, income & budgets",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (isUrdu) "پوچھیں" else "Ask",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // E. Recent Transactions Header & Glass Container
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.recentTransactions,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(
                        onClick = onOpenAllTransactions,
                        modifier = Modifier.testTag("dashboard_see_all_transactions")
                    ) {
                        Text(
                            text = glassStr.seeAll,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (state.transactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = strings.noTransactionsYet,
                        subtitle = strings.noTransactionsHint,
                        icon = Icons.Outlined.Payments
                    )
                }
            } else {
                item {
                    val recentList = state.transactions.take(7)
                    GlassCard(
                        cornerRadius = 24.dp,
                        contentPadding = 12.dp
                    ) {
                        recentList.forEachIndexed { idx, tx ->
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
                                onClick = { onOpenReceipt(tx) },
                                wrapInGlassCard = false
                            )
                            if (idx < recentList.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassToolPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .shadow(6.dp, shape, ambientColor = finColors.softShadow, spotColor = finColors.softShadow, clip = false)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = finColors.glassSurface,
        border = BorderStroke(1.dp, finColors.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GlassCategoryChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .width(84.dp)
            .shadow(6.dp, shape, ambientColor = finColors.softShadow, spotColor = finColors.softShadow, clip = false)
            .clip(shape)
            .clickable(onClick = onClick),
        color = finColors.glassSurfaceSecondary,
        border = BorderStroke(1.dp, finColors.glassBorder),
        shape = shape
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(finColors.softBlue),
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
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
