package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ButtonAnimationStyle
import com.example.ui.theme.ButtonDesignStyle
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalInteractionStyle
import com.example.util.LocalAppSound

/**
 * Unified interaction states for primary and secondary action buttons across BATVIO.
 * Prevents duplicate submissions while [PROCESSING].
 */
enum class BatvioActionState {
    IDLE,
    PROCESSING,
    SUCCESS,
    ERROR,
}

@Composable
fun BatvioActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionState: BatvioActionState = BatvioActionState.IDLE,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    processingText: String? = null,
    successText: String? = null,
    errorText: String? = null,
) {
    val fin = LocalFinanceColors.current
    val style = LocalInteractionStyle.current
    val sound = LocalAppSound.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedScale = when (style.animationStyle) {
        ButtonAnimationStyle.SPRING_BOUNCE -> 0.90f
        ButtonAnimationStyle.SMOOTH_SLIDE -> 0.96f
        ButtonAnimationStyle.PULSE_GLOW -> 0.94f
        ButtonAnimationStyle.RIPPLE_POP -> 0.88f
        ButtonAnimationStyle.NONE -> 1.0f
    }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && actionState != BatvioActionState.PROCESSING) pressedScale else 1f,
        animationSpec = when (style.animationStyle) {
            ButtonAnimationStyle.SPRING_BOUNCE -> spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
            ButtonAnimationStyle.SMOOTH_SLIDE -> tween(260)
            ButtonAnimationStyle.PULSE_GLOW -> spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
            ButtonAnimationStyle.RIPPLE_POP -> spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh)
            ButtonAnimationStyle.NONE -> tween(0)
        },
        label = "btn_press_scale",
    )
    val isBusy = actionState == BatvioActionState.PROCESSING
    val baseContainer = when (actionState) {
        BatvioActionState.IDLE, BatvioActionState.PROCESSING -> MaterialTheme.colorScheme.primary
        BatvioActionState.SUCCESS -> fin.income
        BatvioActionState.ERROR -> MaterialTheme.colorScheme.error
    }
    val targetContainer = when (style.buttonDesignStyle) {
        ButtonDesignStyle.SOFT_GLASS -> baseContainer.copy(alpha = 0.16f)
        ButtonDesignStyle.NEON_GLOW -> baseContainer.copy(alpha = 0.95f)
        ButtonDesignStyle.HIGH_CONTRAST_SOLID, ButtonDesignStyle.VIBRANT_GRADIENT -> baseContainer
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(durationMillis = 200),
        label = "btn_container_color",
    )
    val targetContent = when {
        style.buttonDesignStyle == ButtonDesignStyle.SOFT_GLASS -> baseContainer
        actionState == BatvioActionState.ERROR -> MaterialTheme.colorScheme.onError
        actionState == BatvioActionState.SUCCESS -> Color.White
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val buttonBorder = when (style.buttonDesignStyle) {
        ButtonDesignStyle.NEON_GLOW -> BorderStroke(1.8.dp, Color.White.copy(alpha = 0.72f))
        ButtonDesignStyle.SOFT_GLASS -> BorderStroke(1.2.dp, baseContainer.copy(alpha = 0.55f))
        ButtonDesignStyle.HIGH_CONTRAST_SOLID -> BorderStroke(1.dp, baseContainer)
        ButtonDesignStyle.VIBRANT_GRADIENT -> null
    }
    val defaultElev = when {
        style.animationStyle == ButtonAnimationStyle.NONE -> 0.dp
        style.buttonDesignStyle == ButtonDesignStyle.NEON_GLOW -> 8.dp
        style.buttonDesignStyle == ButtonDesignStyle.SOFT_GLASS -> 0.dp
        else -> 3.dp
    }

    Button(
        onClick = {
            if (!isBusy) {
                sound.playTap()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled && !isBusy,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        border = if (enabled) buttonBorder else null,
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = defaultElev,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = targetContent,
            disabledContainerColor = containerColor.copy(alpha = if (isBusy) 0.85f else 0.42f),
            disabledContentColor = targetContent.copy(alpha = if (isBusy) 1f else 0.72f),
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        modifier = modifier
            .heightIn(min = 50.dp)
            .scale(scale),
    ) {
        AnimatedContent(
            targetState = actionState,
            transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
            label = "btn_state_content",
        ) { state ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                when (state) {
                    BatvioActionState.PROCESSING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.2.dp,
                            color = targetContent,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = processingText ?: text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    BatvioActionState.SUCCESS -> {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Success",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = successText ?: text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    BatvioActionState.ERROR -> {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = "Error",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = errorText ?: text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    BatvioActionState.IDLE -> {
                        if (leadingIcon != null) {
                            Icon(
                                imageVector = leadingIcon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BatvioOutlinedActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionState: BatvioActionState = BatvioActionState.IDLE,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    processingText: String? = null,
    successText: String? = null,
    errorText: String? = null,
) {
    val fin = LocalFinanceColors.current
    val style = LocalInteractionStyle.current
    val sound = LocalAppSound.current
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedScale = when (style.animationStyle) {
        ButtonAnimationStyle.SPRING_BOUNCE -> 0.90f
        ButtonAnimationStyle.SMOOTH_SLIDE -> 0.96f
        ButtonAnimationStyle.PULSE_GLOW -> 0.94f
        ButtonAnimationStyle.RIPPLE_POP -> 0.88f
        ButtonAnimationStyle.NONE -> 1.0f
    }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && actionState != BatvioActionState.PROCESSING) pressedScale else 1f,
        animationSpec = when (style.animationStyle) {
            ButtonAnimationStyle.SPRING_BOUNCE -> spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium)
            ButtonAnimationStyle.SMOOTH_SLIDE -> tween(260)
            ButtonAnimationStyle.PULSE_GLOW -> spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)
            ButtonAnimationStyle.RIPPLE_POP -> spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessHigh)
            ButtonAnimationStyle.NONE -> tween(0)
        },
        label = "outlined_btn_press_scale",
    )
    val isBusy = actionState == BatvioActionState.PROCESSING
    val targetTint = when (actionState) {
        BatvioActionState.SUCCESS -> fin.income
        BatvioActionState.ERROR -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    val tintColor by animateColorAsState(
        targetValue = targetTint,
        animationSpec = tween(durationMillis = 200),
        label = "outlined_btn_tint",
    )
    val strokeWidth = when (style.buttonDesignStyle) {
        ButtonDesignStyle.NEON_GLOW, ButtonDesignStyle.HIGH_CONTRAST_SOLID -> 1.8.dp
        ButtonDesignStyle.SOFT_GLASS, ButtonDesignStyle.VIBRANT_GRADIENT -> 1.dp
    }
    val outlineContainer = when (style.buttonDesignStyle) {
        ButtonDesignStyle.SOFT_GLASS -> tintColor.copy(alpha = 0.08f)
        ButtonDesignStyle.NEON_GLOW -> tintColor.copy(alpha = 0.06f)
        else -> Color.Transparent
    }

    OutlinedButton(
        onClick = {
            if (!isBusy) {
                sound.playTap()
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled && !isBusy,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(strokeWidth, if (enabled) tintColor.copy(alpha = if (style.buttonDesignStyle == ButtonDesignStyle.HIGH_CONTRAST_SOLID) 0.9f else 0.55f) else MaterialTheme.colorScheme.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = outlineContainer,
            contentColor = tintColor,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .scale(scale),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            when (actionState) {
                BatvioActionState.PROCESSING -> {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = tintColor,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = processingText ?: text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                BatvioActionState.SUCCESS -> {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Success",
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = successText ?: text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                BatvioActionState.ERROR -> {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = "Error",
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = errorText ?: text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                BatvioActionState.IDLE -> {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
