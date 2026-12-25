package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ElectricBolt
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Store
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.ui.BudgetAlertLevel
import com.example.ui.BudgetStatus
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalProfileAppearance
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@Composable
fun AmountText(
    amountMinor: Long,
    currencyCode: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    showSign: Boolean = false,
    isPositive: Boolean = amountMinor >= 0,
) {
    Text(
        text = MoneyFormat.format(amountMinor, currencyCode, showSign = showSign, isPositive = isPositive),
        style = style.copy(
            fontFamily = InterFontFamily,
            fontFeatureSettings = "tnum"
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

data class CategoryIconOption(
    val key: String,
    val labelEn: String,
    val labelUr: String,
    val icon: ImageVector,
)

val SelectableCategoryIcons: List<CategoryIconOption> = listOf(
    CategoryIconOption("food", "Food", "کھانا", Icons.Outlined.Restaurant),
    CategoryIconOption("cart", "Grocery", "راشن", Icons.Outlined.ShoppingCart),
    CategoryIconOption("bag", "Shopping", "خریداری", Icons.Outlined.ShoppingBag),
    CategoryIconOption("car", "Car", "گاڑی", Icons.Outlined.DirectionsCar),
    CategoryIconOption("bus", "Transport", "ٹرانسپورٹ", Icons.Outlined.DirectionsBus),
    CategoryIconOption("gas", "Fuel", "پیٹرول", Icons.Outlined.LocalGasStation),
    CategoryIconOption("bolt", "Electricity", "بجلی", Icons.Outlined.ElectricBolt),
    CategoryIconOption("fire", "Gas Bill", "گیس بل", Icons.Outlined.LocalFireDepartment),
    CategoryIconOption("water", "Water", "پانی", Icons.Outlined.WaterDrop),
    CategoryIconOption("wifi", "Internet", "انٹرنیٹ", Icons.Outlined.Wifi),
    CategoryIconOption("phone", "Mobile", "موبائل", Icons.Outlined.PhoneAndroid),
    CategoryIconOption("medical", "Medical", "علاج", Icons.Outlined.MedicalServices),
    CategoryIconOption("school", "Education", "تعلیم", Icons.Outlined.School),
    CategoryIconOption("home", "Home", "گھر", Icons.Outlined.Home),
    CategoryIconOption("child", "Kids", "بچے", Icons.Outlined.ChildCare),
    CategoryIconOption("fitness", "Fitness", "فٹنس", Icons.Outlined.FitnessCenter),
    CategoryIconOption("flight", "Travel", "سفر", Icons.Outlined.Flight),
    CategoryIconOption("movie", "Leisure", "تفریح", Icons.Outlined.Movie),
    CategoryIconOption("pets", "Pets", "پالتو", Icons.Outlined.Pets),
    CategoryIconOption("gift", "Gifts", "تحفے", Icons.Outlined.CardGiftcard),
    CategoryIconOption("build", "Repairs", "مرمت", Icons.Outlined.Build),
    CategoryIconOption("savings", "Savings", "بچت", Icons.Outlined.Savings),
    CategoryIconOption("work", "Work", "کام", Icons.Outlined.WorkOutline),
    CategoryIconOption("category", "General", "دیگر", Icons.Outlined.Category),
)

fun categoryIconFor(key: String?): ImageVector = when (key?.lowercase()) {
    "work" -> Icons.Outlined.WorkOutline
    "store" -> Icons.Outlined.Store
    "laptop" -> Icons.Outlined.Laptop
    "home" -> Icons.Outlined.Home
    "gift" -> Icons.Outlined.CardGiftcard
    "cart" -> Icons.Outlined.ShoppingCart
    "bolt" -> Icons.Outlined.ElectricBolt
    "fire" -> Icons.Outlined.LocalFireDepartment
    "water" -> Icons.Outlined.WaterDrop
    "gas" -> Icons.Outlined.LocalGasStation
    "car" -> Icons.Outlined.DirectionsCar
    "bus" -> Icons.Outlined.DirectionsBus
    "school" -> Icons.Outlined.School
    "medical" -> Icons.Outlined.MedicalServices
    "bag" -> Icons.Outlined.ShoppingBag
    "phone" -> Icons.Outlined.PhoneAndroid
    "wifi" -> Icons.Outlined.Wifi
    "food" -> Icons.Outlined.Fastfood
    "movie" -> Icons.Outlined.Movie
    "child" -> Icons.Outlined.ChildCare
    "fitness" -> Icons.Outlined.FitnessCenter
    "flight" -> Icons.Outlined.Flight
    "pets" -> Icons.Outlined.Pets
    "build" -> Icons.Outlined.Build
    "savings" -> Icons.Outlined.Savings
    "category", "other", "custom" -> Icons.Outlined.Category
    "overall" -> Icons.Outlined.AccountBalanceWallet
    "member" -> Icons.Outlined.PersonOutline
    else -> Icons.Outlined.Payments
}

@Composable
fun TransactionRowItem(
    tx: TransactionEntity,
    currencyCode: String,
    isUrdu: Boolean,
    account: AccountEntity?,
    toAccount: AccountEntity?,
    category: CategoryEntity?,
    member: FamilyMemberEntity?,
    hasAttachment: Boolean,
    hasSplits: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wrapInGlassCard: Boolean = true,
) {
    val finColors = LocalFinanceColors.current
    val style = when (tx.type) {
        TransactionType.INCOME, TransactionType.BALANCE_ADJUSTMENT, TransactionType.LOAN_RECEIVED, TransactionType.COMMITTEE_PAYOUT ->
            TxVisualStyle(finColors.income, finColors.incomeContainer, isPos = true, showSign = true)
        TransactionType.TRANSFER ->
            TxVisualStyle(finColors.transfer, finColors.transferContainer, isPos = true, showSign = false)
        else ->
            TxVisualStyle(finColors.expense, finColors.expenseContainer, isPos = false, showSign = true)
    }
    val tint = style.tint
    val bgTint = style.bgTint
    val isPos = style.isPos
    val showSign = style.showSign

    val icon = when (tx.type) {
        TransactionType.TRANSFER -> Icons.AutoMirrored.Outlined.CompareArrows
        TransactionType.BALANCE_ADJUSTMENT -> Icons.Outlined.AccountBalanceWallet
        TransactionType.SAVINGS_CONTRIBUTION -> Icons.Outlined.Savings
        TransactionType.LOAN_GIVEN, TransactionType.LOAN_RECEIVED, TransactionType.LOAN_REPAYMENT -> Icons.Outlined.AccountBalance
        else -> categoryIconFor(category?.iconKey)
    }

    val catLabel = when (tx.type) {
        TransactionType.TRANSFER -> "${account?.name ?: ""} → ${toAccount?.name ?: ""}"
        TransactionType.BALANCE_ADJUSTMENT -> if (isUrdu) "بیلنس ایڈجسٹمنٹ" else "Balance Adjustment"
        TransactionType.LOAN_GIVEN -> if (isUrdu) "دیا گیا قرض" else "Loan Given"
        TransactionType.LOAN_RECEIVED -> if (isUrdu) "لیا گیا قرض" else "Loan Received"
        TransactionType.LOAN_REPAYMENT -> if (isUrdu) "قرض واپسی" else "Loan Repayment"
        TransactionType.SAVINGS_CONTRIBUTION -> if (isUrdu) "بچت" else "Savings"
        TransactionType.COMMITTEE_CONTRIBUTION -> if (isUrdu) "کمیٹی قسط" else "Committee"
        TransactionType.COMMITTEE_PAYOUT -> if (isUrdu) "کمیٹی وصولی" else "Committee Payout"
        else -> category?.let { if (isUrdu) it.nameUrdu else it.name } ?: (account?.name ?: "")
    }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (wrapInGlassCard) 14.dp else 4.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(bgTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = catLabel,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.note.ifBlank { catLabel },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$catLabel • ${DateFormatUtil.formatDateTime(tx.timestamp, isUrdu)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = member.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    } else if (hasSplits) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (isUrdu) "تقسیم" else "Split",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (hasAttachment) {
                        Icon(
                            imageVector = Icons.Outlined.AttachFile,
                            contentDescription = "Receipt",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                AmountText(
                    amountMinor = tx.amountMinor,
                    currencyCode = currencyCode,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = tint,
                    showSign = showSign,
                    isPositive = isPos
                )
                account?.let {
                    Text(
                        text = it.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (wrapInGlassCard) {
        val shape = RoundedCornerShape(20.dp)
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .shadow(8.dp, shape, ambientColor = finColors.softShadow, spotColor = finColors.softShadow, clip = false)
                .clip(shape)
                .clickable(onClick = onClick),
            color = finColors.glassSurface,
            border = BorderStroke(
                1.dp,
                Brush.verticalGradient(listOf(finColors.glassHighlight, finColors.glassBorder.copy(alpha = 0.6f)))
            ),
            shape = shape
        ) {
            rowContent()
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
        ) {
            rowContent()
        }
    }
}

private data class TxVisualStyle(
    val tint: Color,
    val bgTint: Color,
    val isPos: Boolean,
    val showSign: Boolean,
)

@Composable
fun BudgetStatusCard(
    status: BudgetStatus,
    currencyCode: String,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val profileAppearance = LocalProfileAppearance.current
    val progressColor = when (status.alertLevel) {
        BudgetAlertLevel.OVER_100 -> finColors.expense
        BudgetAlertLevel.WARN_90 -> finColors.warning
        BudgetAlertLevel.WARN_75 -> finColors.goldAccent
        BudgetAlertLevel.NONE -> MaterialTheme.colorScheme.primary
    }
    val progress = (status.percent / 100f).coerceIn(0f, 1f)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val iconShape = profileAppearance.iconStyle.containerShape(12)

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        contentPadding = 16.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(progressColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconFor(status.iconKey),
                    contentDescription = status.label,
                    tint = progressColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (isRtl) "حد" else "Limit"}: ${MoneyFormat.format(status.budget.limitMinor, currencyCode)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = progressColor.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "${status.percent}%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = InterFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = progressColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        AnimatedGlassProgressBar(
            progress = progress,
            height = 9.dp,
            fillColors = if (status.alertLevel == BudgetAlertLevel.NONE) {
                listOf(MaterialTheme.colorScheme.primary, finColors.chartBlue)
            } else {
                listOf(progressColor, progressColor.copy(alpha = 0.85f))
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${strings.spent}: ${MoneyFormat.format(status.spentMinor, currencyCode)}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${strings.remaining}: ${MoneyFormat.format(status.remainingMinor, currencyCode)}",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (status.remainingMinor < 0) finColors.expense else finColors.income
            )
        }
        if (status.alertLevel != BudgetAlertLevel.NONE) {
            Spacer(modifier = Modifier.height(8.dp))
            val warningText = when (status.alertLevel) {
                BudgetAlertLevel.OVER_100 -> strings.budgetWarning100
                BudgetAlertLevel.WARN_90 -> strings.budgetWarning90
                BudgetAlertLevel.WARN_75 -> strings.budgetWarning75
                BudgetAlertLevel.NONE -> ""
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(progressColor.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = progressColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = warningText,
                    style = MaterialTheme.typography.labelMedium,
                    color = progressColor
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Outlined.AccountBalanceWallet,
    modifier: Modifier = Modifier,
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        secondary = true,
        contentPadding = 24.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

data class MonthlyBarPoint(
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
)

@Composable
fun IncomeExpenseBarChart(
    points: List<MonthlyBarPoint>,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val maxVal = (points.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) } ?: 1L).coerceAtLeast(1L)
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "bar_anim"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(156.dp)
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / points.size.coerceAtLeast(1)
            val barW = (slotW * 0.28f).coerceAtMost(28f)
            val gap = barW * 0.32f

            drawLine(
                color = gridColor,
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 2f
            )
            drawLine(
                color = gridColor.copy(alpha = 0.45f),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1.5f
            )

            points.forEachIndexed { idx, pt ->
                val cx = idx * slotW + slotW / 2f
                val incH = ((pt.incomeMinor.toFloat() / maxVal.toFloat()) * (h - 12f) * animProgress).coerceAtLeast(4f)
                val expH = ((pt.expenseMinor.toFloat() / maxVal.toFloat()) * (h - 12f) * animProgress).coerceAtLeast(4f)

                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(finColors.income, finColors.chartTeal)),
                    topLeft = Offset(cx - barW - gap / 2f, h - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(finColors.expense, finColors.expense.copy(alpha = 0.72f))),
                    topLeft = Offset(cx + gap / 2f, h - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

data class DonutSlice(
    val label: String,
    val valueMinor: Long,
    val color: Color,
)

@Composable
fun CategoryDonutChart(
    slices: List<DonutSlice>,
    modifier: Modifier = Modifier,
) {
    val total = slices.sumOf { it.valueMinor }.coerceAtLeast(1L)
    val trackColor = LocalFinanceColors.current.softBlue
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "donut_anim"
    )

    Canvas(modifier = modifier.size(144.dp)) {
        val strokeWidth = 24.dp.toPx()
        val diameter = size.minDimension - strokeWidth
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val arcSize = Size(diameter, diameter)

        if (slices.isEmpty()) {
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            return@Canvas
        }

        var startAngle = -90f
        slices.forEach { slice ->
            val rawSweep = (slice.valueMinor.toFloat() / total.toFloat()) * 360f * animProgress
            val gap = if (slices.size > 1) 3f else 0f
            drawArc(
                color = slice.color,
                startAngle = startAngle,
                sweepAngle = (rawSweep - gap).coerceAtLeast(1.5f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += rawSweep
        }
    }
}
