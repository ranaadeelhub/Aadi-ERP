package com.example.ui.components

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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.i18n.LocalAppStrings
import com.example.ui.BudgetAlertLevel
import com.example.ui.BudgetStatus
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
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
            fontFamily = JetBrainsMonoFamily,
            fontFeatureSettings = "tnum"
        ),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

fun categoryIconFor(key: String?): ImageVector = when (key) {
    "work" -> Icons.Filled.Work
    "store" -> Icons.Filled.Store
    "laptop" -> Icons.Filled.Laptop
    "home" -> Icons.Filled.Home
    "gift" -> Icons.Filled.CardGiftcard
    "cart" -> Icons.Filled.ShoppingCart
    "bolt" -> Icons.Filled.ElectricBolt
    "fire" -> Icons.Filled.Bolt
    "water" -> Icons.Filled.WaterDrop
    "gas" -> Icons.Filled.LocalGasStation
    "bus" -> Icons.Filled.DirectionsBus
    "school" -> Icons.Filled.School
    "medical" -> Icons.Filled.MedicalServices
    "bag" -> Icons.Filled.ShoppingBag
    "phone" -> Icons.Filled.PhoneAndroid
    "food" -> Icons.Filled.Fastfood
    "movie" -> Icons.Filled.Movie
    "savings" -> Icons.Filled.Savings
    else -> Icons.Filled.Payments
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
        TransactionType.TRANSFER -> Icons.AutoMirrored.Filled.CompareArrows
        TransactionType.BALANCE_ADJUSTMENT -> Icons.Filled.AccountBalanceWallet
        TransactionType.SAVINGS_CONTRIBUTION -> Icons.Filled.Savings
        TransactionType.LOAN_GIVEN, TransactionType.LOAN_RECEIVED, TransactionType.LOAN_REPAYMENT -> Icons.Filled.AccountBalance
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

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.note.ifBlank { catLabel },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$catLabel • ${DateFormatUtil.formatDate(tx.timestamp, isUrdu)}",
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
                            imageVector = Icons.Filled.AttachFile,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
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
    val progressColor = when (status.alertLevel) {
        BudgetAlertLevel.OVER_100 -> finColors.expense
        BudgetAlertLevel.WARN_90 -> finColors.warning
        BudgetAlertLevel.WARN_75 -> finColors.goldAccent
        BudgetAlertLevel.NONE -> MaterialTheme.colorScheme.primary
    }
    val progress = (status.percent / 100f).coerceIn(0f, 1f)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${status.percent}%",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                    color = progressColor
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${strings.spent}: ${MoneyFormat.format(status.spentMinor, currencyCode)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${strings.remaining}: ${MoneyFormat.format(status.remainingMinor, currencyCode)}",
                    style = MaterialTheme.typography.bodySmall,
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(progressColor.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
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
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Filled.AccountBalanceWallet,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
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
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    val maxVal = (points.maxOfOrNull { maxOf(it.incomeMinor, it.expenseMinor) } ?: 1L).coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            val w = size.width
            val h = size.height
            val slotW = w / points.size.coerceAtLeast(1)
            val barW = (slotW * 0.28f).coerceAtMost(28f)
            val gap = barW * 0.35f

            drawLine(
                color = gridColor,
                start = Offset(0f, h),
                end = Offset(w, h),
                strokeWidth = 2f
            )
            drawLine(
                color = gridColor.copy(alpha = 0.25f),
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 1.5f
            )

            points.forEachIndexed { idx, pt ->
                val cx = idx * slotW + slotW / 2f
                val incH = ((pt.incomeMinor.toFloat() / maxVal.toFloat()) * (h - 12f)).coerceAtLeast(4f)
                val expH = ((pt.expenseMinor.toFloat() / maxVal.toFloat()) * (h - 12f)).coerceAtLeast(4f)

                drawRoundRect(
                    color = finColors.income,
                    topLeft = Offset(cx - barW - gap / 2f, h - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = finColors.expense,
                    topLeft = Offset(cx + gap / 2f, h - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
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
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier = modifier.size(140.dp)) {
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
            val sweep = (slice.valueMinor.toFloat() / total.toFloat()) * 360f
            drawArc(
                color = slice.color,
                startAngle = startAngle,
                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += sweep
        }
    }
}
