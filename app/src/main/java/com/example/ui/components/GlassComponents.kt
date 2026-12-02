package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.PrimaryBlue

/**
 * Full-screen white and soft-blue glassmorphism backdrop with subtle blurred radial light orbs.
 * Note: Blur is applied ONLY to decorative background orbs (never onto text-bearing glass cards).
 */
@Composable
fun AadiGlassBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val fin = LocalFinanceColors.current
    val orbModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(fin.bgTop, fin.bgBottom, fin.bgTop)
                )
            )
    ) {
        // Top-right soft blue glow
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 70.dp, y = (-40).dp)
                .size(280.dp)
                .then(orbModifier)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            fin.orbBluePrimary.copy(alpha = if (fin.isDark) 0.30f else 0.42f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )
        // Mid-left soft lavender-blue glow
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-90).dp, y = (-60).dp)
                .size(260.dp)
                .then(orbModifier)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            fin.orbBlueSecondary.copy(alpha = if (fin.isDark) 0.24f else 0.45f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )
        // Bottom-right accent glow
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 50.dp, y = 70.dp)
                .size(240.dp)
                .then(orbModifier)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            fin.orbBluePrimary.copy(alpha = if (fin.isDark) 0.22f else 0.30f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        content()
    }
}

/**
 * Frosted glassmorphism container card with translucent background, white top-highlight border,
 * and soft ambient shadow.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    secondary: Boolean = false,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fin = LocalFinanceColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val surfaceColor = backgroundColor ?: if (secondary) fin.glassSurfaceSecondary else fin.glassSurface
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            fin.glassHighlight,
            fin.glassBorder.copy(alpha = if (fin.isDark) 0.55f else 0.65f)
        )
    )

    val clickMod = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = fin.softShadow,
                spotColor = fin.softShadow,
                clip = false
            )
            .clip(shape)
            .then(clickMod),
        shape = shape,
        color = surfaceColor,
        border = BorderStroke(1.dp, borderBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Frosted capsule filter button (active = vibrant blue gradient, inactive = translucent glass).
 */
@Composable
fun GlassPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    val shape = RoundedCornerShape(999.dp)

    val bgModifier = if (selected) {
        Modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = PrimaryBlue.copy(alpha = 0.35f),
                spotColor = PrimaryBlue.copy(alpha = 0.35f)
            )
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, fin.deepBlue)))
    } else {
        Modifier
            .clip(shape)
            .background(fin.glassSurfaceSecondary)
    }

    Surface(
        modifier = modifier
            .then(bgModifier)
            .clickable(onClick = onClick),
        shape = shape,
        color = Color.Transparent,
        border = if (selected) null else BorderStroke(1.dp, fin.glassBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Smooth animated horizontal progress bar with soft blue track and vibrant blue gradient fill.
 */
@Composable
fun AnimatedGlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 9.dp,
    fillColors: List<Color>? = null,
    trackColor: Color? = null,
) {
    val fin = LocalFinanceColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "glass_progress"
    )
    val resolvedTrack = trackColor ?: fin.softBlue
    val resolvedFill = fillColors ?: listOf(MaterialTheme.colorScheme.primary, fin.chartBlue)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(resolvedTrack)
    ) {
        if (animated > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(resolvedFill))
            )
        }
    }
}

/**
 * Subtle curved Bezier sparkline used inside the Home Total Balance card.
 */
@Composable
fun SparklineTrendChart(
    points: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "sparkline"
    )

    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: 0f
        val maxVal = points.maxOrNull() ?: 1f
        val range = (maxVal - minVal).takeIf { it > 0.0001f } ?: 1f

        val w = size.width
        val h = size.height
        val padY = 4.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val stepX = w / (points.size - 1).coerceAtLeast(1)

        val coords = points.mapIndexed { idx, v ->
            val norm = (v - minVal) / range
            val x = idx * stepX
            val y = h - padY - norm * usableH * progress
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 0 until coords.size - 1) {
                val p0 = coords[i]
                val p1 = coords[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(coords.last().x, h)
            lineTo(coords.first().x, h)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent)
            )
        )
        drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        // Subtle end dot
        val last = coords.last()
        drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 5.dp.toPx(), center = last)
        drawCircle(color = lineColor, radius = 2.6.dp.toPx(), center = last)
    }
}
