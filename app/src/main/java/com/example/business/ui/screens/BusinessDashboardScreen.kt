package com.example.business.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AddShoppingCart
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessLedgerType
import com.example.business.repo.BusinessDateFilter
import com.example.business.ui.BusinessUiState
import com.example.business.ui.components.ReceiptThumbnailBadge
import com.example.i18n.LocalAppStrings
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.components.ProfileSwitcherMenuButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalProfileAppearance
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

enum class BusinessQuickAction {
    NEW_SALE, NEW_PURCHASE, EXPENSE, OTHER_INCOME, RECEIVE_PAYMENT, PAY_SUPPLIER, TRANSFER, ADJUSTMENT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessDashboardScreen(
    state: BusinessUiState,
    onSelectDateFilter: (BusinessDateFilter, Long?, Long?) -> Unit,
    onQuickAction: (BusinessQuickAction) -> Unit,
    onUpdateBusinessName: (String) -> Unit,
    onOpenLedger: () -> Unit,
    onOpenParties: () -> Unit,
    onInspectEntry: (BusinessLedgerEntryEntity) -> Unit,
    onOpenAccounts: () -> Unit = onOpenParties,
    onOpenCashInLedger: () -> Unit = onOpenLedger,
    onOpenCashOutLedger: () -> Unit = onOpenLedger,
    onViewReceipt: (String) -> Unit = {},
    onBackToPersonal: () -> Unit = {},
    onSwitchBusinessProfile: (Long) -> Unit = {},
    onCreateBusinessProfile: (String) -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    onOpenAssistant: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val bStr = strings.business
    val fin = LocalFinanceColors.current
    val profileAppearance = LocalProfileAppearance.current
    val currency = state.prefs.currencyCode
    val isUrdu = state.prefs.language.isUrdu

    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedName by remember(state.profile.businessName) { mutableStateOf(state.profile.businessName) }
    var showCustomRangePicker by remember { mutableStateOf(false) }

    val d = state.dashboard
    val activeAccounts = remember(state.accounts) { state.accounts.filter { !it.isArchived } }
    val recentRows = remember(state.unifiedLedger) {
        state.unifiedLedger.filter { !it.entry.isVoided }.take(6)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .testTag("business_dashboard_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Back to Personal Finance + Business Profile Name + Three-Dot Profile Menu
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().testTag("business_dashboard_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBackToPersonal,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("business_back_to_personal_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (isUrdu) "پرسنل فنانس پر واپس" else "Back to Personal Finance",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(profileAppearance.iconStyle.containerShape(12))
                                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, fin.deepBlue))),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Storefront, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.profile.businessName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isUrdu) "پرسنل فنانس پر واپسی • ${state.prefs.currencyCode}" else "Business Profile • ${state.prefs.currencyCode}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onOpenAssistant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("business_assistant_button")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF2563EB), Color(0xFF7C3AED))
                                        )
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = "BATVIO Business Assistant",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                editedName = state.profile.businessName
                                showEditNameDialog = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("business_edit_name_button")
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = if (isUrdu) "کاروبار کا نام تبدیل کریں" else "Edit business name",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        ProfileSwitcherMenuButton(
                            isUrdu = isUrdu,
                            isBusinessActive = true,
                            activeBusinessId = state.activeBusinessId,
                            businessProfiles = state.profiles,
                            onSelectPersonal = onBackToPersonal,
                            onSelectBusiness = onSwitchBusinessProfile,
                            onCreateBusinessProfile = onCreateBusinessProfile,
                            onOpenAppearance = onOpenAppearance,
                            testTag = "business_profile_menu_button"
                        )
                    }
                }
            }

            // Date Filter Pills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filters = listOf(
                        BusinessDateFilter.DAILY to bStr.filterDaily,
                        BusinessDateFilter.WEEKLY to bStr.filterWeekly,
                        BusinessDateFilter.MONTHLY to bStr.filterMonthly,
                        BusinessDateFilter.YEARLY to bStr.filterYearly,
                        BusinessDateFilter.CUSTOM_DATE to bStr.filterCustom,
                    )
                    filters.forEach { (f, label) ->
                        GlassPillChip(
                            label = label,
                            selected = state.dateFilter == f,
                            onClick = {
                                if (f == BusinessDateFilter.CUSTOM_DATE) {
                                    showCustomRangePicker = true
                                } else {
                                    onSelectDateFilter(f, null, null)
                                }
                            },
                            modifier = Modifier.testTag("business_filter_${f.name}")
                        )
                    }
                }
                if (state.dateFilter == BusinessDateFilter.CUSTOM_DATE && state.customStartMillis != null && state.customEndMillis != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${DateFormatUtil.formatDate(state.customStartMillis, isUrdu)} — ${DateFormatUtil.formatDate(state.customEndMillis, isUrdu)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Hero Blue Gradient Card — Available Cash & Live Account Balances
            item {
                val heroShape = RoundedCornerShape(28.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(18.dp, heroShape, ambientColor = fin.deepBlue.copy(alpha = 0.24f), spotColor = fin.deepBlue.copy(alpha = 0.24f))
                        .clip(heroShape)
                        .background(Brush.linearGradient(listOf(fin.heroStart, fin.heroEnd)))
                        .testTag("business_hero_card")
                ) {
                    // Subtle geometric rings for refined visual depth without heavy blur
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(160.dp)
                            .background(Color.White.copy(alpha = 0.08f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .size(120.dp)
                            .background(Color.White.copy(alpha = 0.05f), CircleShape)
                    )
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isUrdu) "دستیاب کاروباری رقم" else "Available Business Balance",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = MoneyFormat.format(d.totalLiquidBalanceMinor, currency),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = if (isUrdu) "کیش اِن / کیش آؤٹ" else "Cash In / Cash Out",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = "+${MoneyFormat.minorToEditString(d.totalCashInAllTimeMinor)} / -${MoneyFormat.minorToEditString(d.totalCashOutAllTimeMinor)}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Text(
                            text = if (isUrdu) {
                                "موجودہ بیلنس = ابتدائی + کل کیش اِن − کل کیش آؤٹ"
                            } else {
                                "Current Balance = Opening (${MoneyFormat.minorToEditString(d.openingBalanceTotalMinor)}) + Cash In − Cash Out"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )

                        if (activeAccounts.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeAccounts.forEach { acc ->
                                    val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                                    HeroLiquidMiniStat(
                                        label = acc.name,
                                        value = MoneyFormat.format(bal, currency),
                                        modifier = Modifier
                                            .widthIn(min = 112.dp)
                                            .clickable(onClick = onOpenAccounts)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Prominent Cash In & Cash Out Primary Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        onClick = { onQuickAction(BusinessQuickAction.OTHER_INCOME) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("business_primary_cash_in"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(Color(0xFF047857), Color(0xFF10B981)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isUrdu) "+ کیش اِن" else "+ Cash In",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                    Surface(
                        onClick = { onQuickAction(BusinessQuickAction.EXPENSE) },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("business_primary_cash_out"),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFFF43F5E)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isUrdu) "− کیش آؤٹ" else "− Cash Out",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Today / Weekly / Monthly Activity Strip
            item {
                GlassCard(cornerRadius = 20.dp, contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isUrdu) "کیش سرگرمی (آج / ہفتہ / مہینہ)" else "Cash Activity (Today / Weekly / Monthly)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bStr.filterDaily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("+${MoneyFormat.minorToEditString(d.todayCashInMinor)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = fin.income, fontWeight = FontWeight.Bold)
                                Text("-${MoneyFormat.minorToEditString(d.todayCashOutMinor)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = fin.expense, fontWeight = FontWeight.SemiBold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bStr.filterWeekly, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("+${MoneyFormat.minorToEditString(d.weekCashInMinor)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = fin.income, fontWeight = FontWeight.Bold)
                                Text("-${MoneyFormat.minorToEditString(d.weekCashOutMinor)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = fin.expense, fontWeight = FontWeight.SemiBold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bStr.filterMonthly, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("+${MoneyFormat.minorToEditString(d.monthCashInMinor)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = fin.income, fontWeight = FontWeight.Bold)
                                Text("-${MoneyFormat.minorToEditString(d.monthCashOutMinor)}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = fin.expense, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 8 Quick Business Actions (2 rows of 4)
            item {
                val actions = listOf(
                    Triple(BusinessQuickAction.NEW_SALE, bStr.quickNewSale, Icons.Outlined.PointOfSale),
                    Triple(BusinessQuickAction.NEW_PURCHASE, bStr.quickNewPurchase, Icons.Outlined.AddShoppingCart),
                    Triple(BusinessQuickAction.EXPENSE, bStr.quickExpense, Icons.Outlined.Receipt),
                    Triple(BusinessQuickAction.OTHER_INCOME, bStr.quickOtherIncome, Icons.Outlined.AttachMoney),
                    Triple(BusinessQuickAction.RECEIVE_PAYMENT, bStr.quickReceivePayment, Icons.Outlined.Payments),
                    Triple(BusinessQuickAction.PAY_SUPPLIER, bStr.quickPaySupplier, Icons.Outlined.AccountBalance),
                    Triple(BusinessQuickAction.TRANSFER, bStr.quickTransfer, Icons.AutoMirrored.Outlined.CompareArrows),
                    Triple(BusinessQuickAction.ADJUSTMENT, bStr.quickAdjustment, Icons.Outlined.Tune),
                )
                GlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        actions.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { (action, label, icon) ->
                                    QuickActionTile(
                                        label = label,
                                        icon = icon,
                                        onClick = { onQuickAction(action) },
                                        modifier = Modifier.weight(1f).testTag("business_quick_${action.name}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Money Allocation Overview Card
            item {
                GlassCard(
                    cornerRadius = 20.dp,
                    contentPadding = 14.dp,
                    onClick = onOpenAccounts,
                    modifier = Modifier.testTag("money_allocation_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isUrdu) "رقم کی تقسیم اور سرمایہ کاری" else "Money Allocation & Spending",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isUrdu) "تمام کھاتے دیکھیں" else "View Accounts",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isUrdu) "دستیاب رقم" else "Available Cash", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                MoneyFormat.format(d.totalLiquidBalanceMinor, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = fin.income
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isUrdu) "خریداری و اخراجات" else "Invested / Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                MoneyFormat.format(d.totalInvestedSpentMinor, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = fin.warning
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bStr.actualCashFlow, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                MoneyFormat.format(d.periodCashFlowMinor, currency, showSign = true, isPositive = d.periodCashFlowMinor >= 0),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = if (isUrdu) "کھاتوں کے درمیان منتقلی آمدنی یا خرچ میں شامل نہیں ہوتی۔" else "Transfers between business accounts move cash only and never count as income or expense.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // KPI Cards Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiGlassTile(
                            title = bStr.todaysSales,
                            amountMinor = d.todaySalesMinor,
                            currency = currency,
                            tint = fin.income,
                            modifier = Modifier.weight(1f).testTag("kpi_todays_sales")
                        )
                        KpiGlassTile(
                            title = bStr.monthlySales,
                            amountMinor = d.monthlySalesMinor,
                            currency = currency,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f).testTag("kpi_monthly_sales")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiGlassTile(
                            title = bStr.totalBusinessIncome,
                            amountMinor = d.periodTotalIncomeMinor,
                            currency = currency,
                            tint = fin.income,
                            modifier = Modifier.weight(1f).testTag("kpi_total_income")
                        )
                        KpiGlassTile(
                            title = bStr.totalBusinessExpenses,
                            amountMinor = d.periodExpensesMinor,
                            currency = currency,
                            tint = fin.expense,
                            modifier = Modifier.weight(1f).testTag("kpi_total_expenses")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiGlassTile(
                            title = if (isUrdu) "کل کیش اِن" else "Total Cash In",
                            amountMinor = d.totalCashInAllTimeMinor,
                            currency = currency,
                            tint = fin.income,
                            onClick = onOpenCashInLedger,
                            modifier = Modifier.weight(1f).testTag("kpi_cash_in")
                        )
                        KpiGlassTile(
                            title = if (isUrdu) "کل کیش آؤٹ" else "Total Cash Out",
                            amountMinor = d.totalCashOutAllTimeMinor,
                            currency = currency,
                            tint = fin.expense,
                            onClick = onOpenCashOutLedger,
                            modifier = Modifier.weight(1f).testTag("kpi_cash_out")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val recTitle = if (d.overdueReceivablesCount > 0) {
                            "${bStr.customerReceivables} (${d.overdueReceivablesCount} Overdue)"
                        } else bStr.customerReceivables
                        val payTitle = if (d.overduePayablesCount > 0) {
                            "${bStr.supplierPayables} (${d.overduePayablesCount} Overdue)"
                        } else bStr.supplierPayables
                        KpiGlassTile(
                            title = recTitle,
                            amountMinor = d.customerReceivablesMinor,
                            currency = currency,
                            tint = fin.warning,
                            onClick = onOpenParties,
                            modifier = Modifier.weight(1f).testTag("kpi_receivables")
                        )
                        KpiGlassTile(
                            title = payTitle,
                            amountMinor = d.supplierPayablesMinor,
                            currency = currency,
                            tint = fin.expense,
                            onClick = onOpenParties,
                            modifier = Modifier.weight(1f).testTag("kpi_payables")
                        )
                    }
                }
            }

            // Recent Business Transactions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bStr.recentTransactions,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onOpenLedger) {
                        Text(strings.viewAll)
                    }
                }
            }

            if (recentRows.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = bStr.noEntriesYet,
                        subtitle = if (isUrdu) {
                            "اپنا کاروباری کھاتہ شروع کرنے کے لیے اوپر سے فروخت، خریداری، خرچ یا وصولی درج کریں۔"
                        } else {
                            "Create a Sale, Purchase, Expense or Receipt above to start your Business ledger."
                        },
                        icon = Icons.AutoMirrored.Outlined.ReceiptLong
                    )
                }
            } else {
                items(recentRows.distinctBy { it.entry.id }, key = { "biz_recent_${it.entry.id}" }) { row ->
                    val e = row.entry
                    val isPositive = e.type == BusinessLedgerType.CUSTOMER_PAYMENT ||
                        e.type == BusinessLedgerType.OTHER_INCOME ||
                        e.type == BusinessLedgerType.SALE_INVOICE ||
                        (e.type == BusinessLedgerType.BALANCE_ADJUSTMENT && e.amountMinor >= 0L)
                    val amtColor = when (e.type) {
                        BusinessLedgerType.ACCOUNT_TRANSFER -> fin.transfer
                        BusinessLedgerType.SALE_INVOICE -> MaterialTheme.colorScheme.primary
                        BusinessLedgerType.PURCHASE_INVOICE -> fin.warning
                        else -> if (isPositive) fin.income else fin.expense
                    }

                    GlassCard(
                        cornerRadius = 18.dp,
                        contentPadding = 12.dp,
                        onClick = { onInspectEntry(e) },
                        modifier = Modifier.testTag("business_recent_entry_${e.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = e.description,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (isUrdu) e.type.labelUr else e.type.labelEn} • ${row.accountName} • ${DateFormatUtil.formatDate(e.timestamp, isUrdu)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!e.receiptUri.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                ReceiptThumbnailBadge(
                                    receiptUri = e.receiptUri,
                                    onClick = { onViewReceipt(e.receiptUri) },
                                    size = 38.dp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = MoneyFormat.format(e.amountMinor, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = amtColor
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text(if (isUrdu) "کاروبار کا نام" else "Business Name") },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text(if (isUrdu) "دکان / کاروبار کا نام" else "Shop / Business Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateBusinessName(editedName)
                    showEditNameDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text(strings.cancel) }
            }
        )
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
private fun HeroLiquidMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(fin.softBlue),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KpiGlassTile(
    title: String,
    amountMinor: Long,
    currency: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    GlassCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        contentPadding = 14.dp,
        onClick = onClick
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = MoneyFormat.format(amountMinor, currency),
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
