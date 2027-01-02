package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.LocalAppSound

enum class ButtonAnimationStyle(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val descEn: String,
    val descUr: String,
) {
    SPRING_BOUNCE("spring_bounce", "Spring Bounce", "اسپرنگ باؤنس", "Snappy bouncy press & switch", "لچکدار اور تیز حرکت"),
    SMOOTH_SLIDE("smooth_slide", "Smooth Slide", "ہموار سلائیڈ", "Silky smooth glide transitions", "نرم اور ہموار تبدیلی"),
    PULSE_GLOW("pulse_glow", "Pulse Glow", "پلس چمک", "Subtle elevation & scale pulse", "ابھار اور ہلکی چمک"),
    RIPPLE_POP("ripple_pop", "Ripple Pop", "رپل پاپ", "Crisp quick pop with strong tap", "تیز پاپ اور واضح کلک"),
    NONE("none", "Minimal (Off)", "سادہ (بند)", "No extra motion", "کوئی اضافی اینیمیشن نہیں");

    companion object {
        fun fromId(id: String?): ButtonAnimationStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SPRING_BOUNCE
    }
}

enum class ButtonDesignStyle(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val descEn: String,
    val descUr: String,
) {
    VIBRANT_GRADIENT("vibrant_gradient", "Vibrant Gradient", "شوخ گریڈینٹ", "Rich high-contrast gradients", "گہرے اور خوبصورت رنگ"),
    HIGH_CONTRAST_SOLID("high_contrast_solid", "Bold High-Contrast", "ہائی کنٹراسٹ", "Strong solid fills for max clarity", "سب سے واضح ٹھوس رنگ"),
    NEON_GLOW("neon_glow", "Neon Glow", "نیون چمک", "Bright border glow & deep fill", "چمکدار بارڈر اور روشن انداز"),
    SOFT_GLASS("soft_glass", "Soft Glass", "نرم گلاس", "Translucent glassmorphic cards", "شفاف اور ہلکا شیشہ نما انداز");

    companion object {
        fun fromId(id: String?): ButtonDesignStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: VIBRANT_GRADIENT
    }
}

data class InteractionStyleState(
    val animationStyle: ButtonAnimationStyle = ButtonAnimationStyle.SPRING_BOUNCE,
    val buttonDesignStyle: ButtonDesignStyle = ButtonDesignStyle.VIBRANT_GRADIENT,
)

val LocalInteractionStyle = staticCompositionLocalOf { InteractionStyleState() }

object EntryButtonPalette {
    val MoneyInStart = Color(0xFF059669)
    val MoneyInEnd = Color(0xFF10B981)
    val MoneyOutStart = Color(0xFFDC2626)
    val MoneyOutEnd = Color(0xFFF43F5E)
    val TransferStart = Color(0xFF4F46E5)
    val TransferEnd = Color(0xFF2563EB)
}

@Composable
fun EntryTypeSwitchButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    styleOverride: InteractionStyleState? = null,
    playSoundOnClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val style = styleOverride ?: LocalInteractionStyle.current
    val sound = LocalAppSound.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val targetScale = when (style.animationStyle) {
        ButtonAnimationStyle.SPRING_BOUNCE -> when {
            pressed -> 0.90f
            selected -> 1.03f
            else -> 0.97f
        }
        ButtonAnimationStyle.SMOOTH_SLIDE -> if (pressed) 0.96f else 1.0f
        ButtonAnimationStyle.PULSE_GLOW -> when {
            pressed -> 0.94f
            selected -> 1.05f
            else -> 0.98f
        }
        ButtonAnimationStyle.RIPPLE_POP -> if (pressed) 0.88f else if (selected) 1.02f else 1.0f
        ButtonAnimationStyle.NONE -> 1.0f
    }

    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = when (style.animationStyle) {
            ButtonAnimationStyle.SPRING_BOUNCE -> spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
            ButtonAnimationStyle.SMOOTH_SLIDE -> tween(260)
            ButtonAnimationStyle.PULSE_GLOW -> spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
            ButtonAnimationStyle.RIPPLE_POP -> spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh)
            ButtonAnimationStyle.NONE -> tween(0)
        },
        label = "entry_btn_scale",
    )

    val elevation by animateDpAsState(
        targetValue = if (selected && style.animationStyle != ButtonAnimationStyle.NONE) {
            if (style.buttonDesignStyle == ButtonDesignStyle.NEON_GLOW) 10.dp else 6.dp
        } else {
            0.dp
        },
        animationSpec = tween(220),
        label = "entry_btn_elevation",
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            when (style.buttonDesignStyle) {
                ButtonDesignStyle.SOFT_GLASS -> primaryColor
                else -> Color.White
            }
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(200),
        label = "entry_btn_content",
    )

    val shape = RoundedCornerShape(16.dp)
    val border = when {
        selected && style.buttonDesignStyle == ButtonDesignStyle.NEON_GLOW ->
            BorderStroke(2.5.dp, secondaryColor.copy(alpha = 0.95f))
        selected && style.buttonDesignStyle == ButtonDesignStyle.SOFT_GLASS ->
            BorderStroke(2.dp, primaryColor)
        selected -> BorderStroke(1.5.dp, Color.White.copy(alpha = 0.45f))
        else -> BorderStroke(1.dp, primaryColor.copy(alpha = 0.30f))
    }

    val backgroundBrush = when {
        selected && style.buttonDesignStyle == ButtonDesignStyle.VIBRANT_GRADIENT ->
            Brush.linearGradient(listOf(primaryColor, secondaryColor))
        selected && style.buttonDesignStyle == ButtonDesignStyle.HIGH_CONTRAST_SOLID ->
            Brush.linearGradient(listOf(primaryColor, primaryColor))
        selected && style.buttonDesignStyle == ButtonDesignStyle.NEON_GLOW ->
            Brush.linearGradient(listOf(primaryColor.copy(alpha = 0.96f), secondaryColor.copy(alpha = 0.96f)))
        selected && style.buttonDesignStyle == ButtonDesignStyle.SOFT_GLASS ->
            Brush.linearGradient(listOf(primaryColor.copy(alpha = 0.22f), secondaryColor.copy(alpha = 0.14f)))
        else ->
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    primaryColor.copy(alpha = 0.08f),
                ),
            )
    }

    Surface(
        shape = shape,
        border = border,
        color = Color.Transparent,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = primaryColor.copy(alpha = 0.55f),
                spotColor = primaryColor.copy(alpha = 0.65f),
            )
            .clip(shape)
            .background(backgroundBrush)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = if (selected) Color.White else primaryColor),
                onClick = {
                    if (playSoundOnClick != null) playSoundOnClick() else sound.playSwitch()
                    onClick()
                },
            )
            .heightIn(min = 52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) contentColor else primaryColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun EntryTypeTripleRow(
    selectedIndex: Int, // 0 = Money In, 1 = Money Out, 2 = Transfer
    labels: Triple<String, String, String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    styleOverride: InteractionStyleState? = null,
    testTags: Triple<String, String, String> = Triple("entry_type_income", "entry_type_expense", "entry_type_transfer"),
) {
    val sound = LocalAppSound.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EntryTypeSwitchButton(
            label = labels.first,
            icon = Icons.Filled.ArrowDownward,
            selected = selectedIndex == 0,
            primaryColor = EntryButtonPalette.MoneyInStart,
            secondaryColor = EntryButtonPalette.MoneyInEnd,
            onClick = { onSelect(0) },
            styleOverride = styleOverride,
            playSoundOnClick = { sound.playMoneyIn() },
            modifier = Modifier.weight(1f),
            testTag = testTags.first,
        )
        EntryTypeSwitchButton(
            label = labels.second,
            icon = Icons.Filled.ArrowUpward,
            selected = selectedIndex == 1,
            primaryColor = EntryButtonPalette.MoneyOutStart,
            secondaryColor = EntryButtonPalette.MoneyOutEnd,
            onClick = { onSelect(1) },
            styleOverride = styleOverride,
            playSoundOnClick = { sound.playMoneyOut() },
            modifier = Modifier.weight(1f),
            testTag = testTags.second,
        )
        EntryTypeSwitchButton(
            label = labels.third,
            icon = Icons.AutoMirrored.Filled.CompareArrows,
            selected = selectedIndex == 2,
            primaryColor = EntryButtonPalette.TransferStart,
            secondaryColor = EntryButtonPalette.TransferEnd,
            onClick = { onSelect(2) },
            styleOverride = styleOverride,
            playSoundOnClick = { sound.playTransfer() },
            modifier = Modifier.weight(1f),
            testTag = testTags.third,
        )
    }
}
