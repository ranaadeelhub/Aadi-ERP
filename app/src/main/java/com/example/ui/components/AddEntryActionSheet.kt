package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ButtonAnimationStyle
import com.example.ui.theme.ButtonDesignStyle
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalInteractionStyle
import com.example.util.LocalAppSound

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEntryActionSheet(
    isUrdu: Boolean,
    onSelectMoneyIn: () -> Unit,
    onSelectMoneyOut: () -> Unit,
    onSelectTransfer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        AddEntryActionContent(
            isUrdu = isUrdu,
            onSelectMoneyIn = onSelectMoneyIn,
            onSelectMoneyOut = onSelectMoneyOut,
            onSelectTransfer = onSelectTransfer,
        )
    }
}

@Composable
fun AddEntryActionContent(
    isUrdu: Boolean,
    onSelectMoneyIn: () -> Unit,
    onSelectMoneyOut: () -> Unit,
    onSelectTransfer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sound = LocalAppSound.current
    val fin = LocalFinanceColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .testTag("plus_action_panel"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (isUrdu) "نیا اندراج منتخب کریں" else "Quick Entry",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isUrdu) "آمدنی، خرچ یا ٹرانسفر فوری درج کریں" else "Record income, spending, or a transfer",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. MONEY (Income) — Emerald Green Gradient
        PlusGradientActionCard(
            title = if (isUrdu) "رقم آئی (آمدنی)" else "MONEY",
            subtitle = if (isUrdu) "تنخواہ، منافع یا وصولی شامل کریں" else "Add income, salary, or cash received",
            icon = Icons.Outlined.ArrowDownward,
            gradientColors = listOf(Color(0xFF047857), Color(0xFF10B981)),
            shadowColor = fin.income,
            onClick = {
                sound.playMoneyIn()
                onSelectMoneyIn()
            },
            modifier = Modifier.testTag("plus_action_money")
        )

        // 2. MONEY OUT (Expense) — Coral / Red Gradient
        PlusGradientActionCard(
            title = if (isUrdu) "رقم گئی (خرچ)" else "MONEY OUT",
            subtitle = if (isUrdu) "بل، خریداری یا روزمرہ خرچ درج کریں" else "Record an expense, bill, or purchase",
            icon = Icons.Outlined.ArrowUpward,
            gradientColors = listOf(Color(0xFFDC2626), Color(0xFFF43F5E)),
            shadowColor = fin.expense,
            onClick = {
                sound.playMoneyOut()
                onSelectMoneyOut()
            },
            modifier = Modifier.testTag("plus_action_money_out")
        )

        // 3. TRANSFER — Blue / Purple Gradient
        PlusGradientActionCard(
            title = if (isUrdu) "ٹرانسفر" else "TRANSFER",
            subtitle = if (isUrdu) "اپنے اکاؤنٹس کے درمیان رقم منتقل کریں" else "Move funds between your accounts",
            icon = Icons.AutoMirrored.Outlined.CompareArrows,
            gradientColors = listOf(Color(0xFF2563EB), Color(0xFF7C3AED)),
            shadowColor = Color(0xFF4F46E5),
            onClick = {
                sound.playTransfer()
                onSelectTransfer()
            },
            modifier = Modifier.testTag("plus_action_transfer")
        )

        Spacer(modifier = Modifier.height(2.dp))
    }
}

@Composable
private fun PlusGradientActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradientColors: List<Color>,
    shadowColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = LocalInteractionStyle.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = when (style.animationStyle) {
            ButtonAnimationStyle.NONE -> 1f
            ButtonAnimationStyle.RIPPLE_POP -> if (pressed) 0.92f else 1f
            ButtonAnimationStyle.SPRING_BOUNCE -> if (pressed) 0.94f else 1f
            ButtonAnimationStyle.PULSE_GLOW -> if (pressed) 0.96f else 1f
            ButtonAnimationStyle.SMOOTH_SLIDE -> if (pressed) 0.98f else 1f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "plus_card_scale"
    )
    val shape = RoundedCornerShape(22.dp)
    val isSoftGlass = style.buttonDesignStyle == ButtonDesignStyle.SOFT_GLASS
    val isNeon = style.buttonDesignStyle == ButtonDesignStyle.NEON_GLOW
    val isSolid = style.buttonDesignStyle == ButtonDesignStyle.HIGH_CONTRAST_SOLID
    val fgColor = if (isSoftGlass) gradientColors.first() else Color.White
    val bgBrush = when {
        isSoftGlass -> Brush.linearGradient(gradientColors.map { it.copy(alpha = 0.16f) })
        isSolid -> Brush.linearGradient(listOf(gradientColors.first(), gradientColors.first()))
        else -> Brush.linearGradient(gradientColors)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .shadow(
                elevation = if (pressed) 4.dp else if (isNeon) 16.dp else 10.dp,
                shape = shape,
                ambientColor = shadowColor.copy(alpha = if (isNeon) 0.55f else 0.28f),
                spotColor = shadowColor.copy(alpha = if (isNeon) 0.60f else 0.28f),
                clip = false
            )
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(
            width = if (isNeon || isSoftGlass) 2.dp else 1.dp,
            color = when {
                isNeon -> gradientColors.last()
                isSoftGlass -> gradientColors.first().copy(alpha = 0.65f)
                else -> Color.White.copy(alpha = 0.28f)
            },
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgBrush)
                .padding(horizontal = 18.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(if (isSoftGlass) gradientColors.first().copy(alpha = 0.18f) else Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = fgColor,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = fgColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = fgColor.copy(alpha = 0.90f),
                        maxLines = 2
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowForwardIos,
                    contentDescription = null,
                    tint = fgColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
