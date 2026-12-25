package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BatvioAppIcon
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.ThemeColorUtils

/**
 * Uniform vector-style theme preview icon.
 * Strictly keeps the existing Classic Blue & White icon image unchanged.
 * All other themes render crisp, consistent miniature fintech UI previews.
 */
@Composable
fun BatvioThemePreviewIcon(
    preset: AppThemePreset,
    sizeDp: Dp = 44.dp,
    customTheme: CustomThemeConfig? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(sizeDp * 0.28f)

    if (preset == AppThemePreset.CLASSIC_BLUE) {
        Image(
            painter = painterResource(id = R.drawable.batvio_logo_icon_1798033758691),
            contentDescription = preset.labelEn,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp)
                .clip(shape)
                .border(1.dp, Color(0x332468F5), shape)
        )
        return
    }

    val isDarkPreview = preset.prefersDark || (preset == AppThemePreset.CUSTOM && customTheme?.isDark == true)
    val bgTop: Color
    val bgBottom: Color
    val cardColor: Color
    val primaryColor: Color
    val secondaryColor: Color
    val accentColor: Color
    val borderColor: Color
    val lineColor: Color

    when (preset) {
        AppThemePreset.DARK_PREMIUM -> {
            bgTop = Color(0xFF0A0F1A)
            bgBottom = Color(0xFF131C30)
            cardColor = Color(0xFF1C2740)
            primaryColor = Color(0xFF38BDF8)
            secondaryColor = Color(0xFF6366F1)
            accentColor = Color(0xFFF59E0B)
            borderColor = Color(0xFF2E3F63)
            lineColor = Color(0xFF475B82)
        }
        AppThemePreset.MODERN_LIGHT -> {
            bgTop = Color(0xFFFFFFFF)
            bgBottom = Color(0xFFF2F6FC)
            cardColor = Color(0xFFFFFFFF)
            primaryColor = Color(0xFF2563EB)
            secondaryColor = Color(0xFF0EA5E9)
            accentColor = Color(0xFF10B981)
            borderColor = Color(0xFFD6E0F0)
            lineColor = Color(0xFFB8C7E0)
        }
        AppThemePreset.MIDNIGHT_BLUE -> {
            bgTop = Color(0xFF071029)
            bgBottom = Color(0xFF0E1D44)
            cardColor = Color(0xFF172B5E)
            primaryColor = Color(0xFF5B87FF)
            secondaryColor = Color(0xFF2563EB)
            accentColor = Color(0xFF38BDF8)
            borderColor = Color(0xFF2A4585)
            lineColor = Color(0xFF4E6DB5)
        }
        AppThemePreset.GRAPHITE -> {
            bgTop = Color(0xFFEBEEF2)
            bgBottom = Color(0xFFDCE2E9)
            cardColor = Color(0xFFF8FAFC)
            primaryColor = Color(0xFF334155)
            secondaryColor = Color(0xFF64748B)
            accentColor = Color(0xFF0284C7)
            borderColor = Color(0xFFCBD5E1)
            lineColor = Color(0xFF94A3B8)
        }
        AppThemePreset.SOFT_WHITE -> {
            bgTop = Color(0xFFFAFBFE)
            bgBottom = Color(0xFFF1F4FA)
            cardColor = Color(0xFFFFFFFF)
            primaryColor = Color(0xFF4C6EF5)
            secondaryColor = Color(0xFF748FFC)
            accentColor = Color(0xFF12B886)
            borderColor = Color(0xFFDDE3EF)
            lineColor = Color(0xFFC0CADB)
        }
        AppThemePreset.CUSTOM -> {
            val cfg = customTheme ?: CustomThemeConfig()
            bgTop = ThemeColorUtils.parseHexColor(cfg.backgroundHex, Color(0xFFEDF1FC))
            primaryColor = ThemeColorUtils.parseHexColor(cfg.primaryHex, Color(0xFF2468F5))
            secondaryColor = ThemeColorUtils.parseHexColor(cfg.secondaryHex, Color(0xFF1452D8))
            accentColor = ThemeColorUtils.parseHexColor(cfg.accentHex, Color(0xFF10A878))
            cardColor = ThemeColorUtils.parseHexColor(cfg.cardHex, if (isDarkPreview) Color(0xFF1A2540) else Color.White)
            bgBottom = ThemeColorUtils.blend(bgTop, primaryColor, if (isDarkPreview) 0.16f else 0.08f)
            borderColor = ThemeColorUtils.blend(cardColor, primaryColor, 0.35f)
            lineColor = ThemeColorUtils.blend(cardColor, ThemeColorUtils.bestOnColor(cardColor), 0.35f)
        }
        else -> {
            primaryColor = ThemeColorUtils.parseHexColor(preset.previewPrimaryHex)
            secondaryColor = ThemeColorUtils.parseHexColor(preset.previewSecondaryHex)
            bgTop = ThemeColorUtils.parseHexColor(preset.previewBgHex)
            bgBottom = ThemeColorUtils.blend(bgTop, primaryColor, 0.10f)
            cardColor = if (isDarkPreview) ThemeColorUtils.blend(bgTop, Color.White, 0.10f) else Color.White
            accentColor = ThemeColorUtils.blend(primaryColor, Color(0xFF10B981), 0.4f)
            borderColor = ThemeColorUtils.blend(bgTop, primaryColor, 0.28f)
            lineColor = ThemeColorUtils.blend(cardColor, primaryColor, 0.32f)
        }
    }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(1.dp, borderColor, shape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = w * 0.13f

            when (preset) {
                AppThemePreset.DARK_PREMIUM -> {
                    // Sleek dark hero card + crescent indicator + glowing chart bars
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(secondaryColor, primaryColor),
                            start = Offset(pad, pad),
                            end = Offset(w - pad, h * 0.48f)
                        ),
                        topLeft = Offset(pad, pad),
                        size = Size(w - pad * 2, h * 0.34f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    // Subtle dot accent (status)
                    drawCircle(
                        color = accentColor,
                        radius = w * 0.055f,
                        center = Offset(w - pad - w * 0.10f, pad + h * 0.17f)
                    )
                    // Lower ledger card with 3 ascending bars
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad, h * 0.55f),
                        size = Size(w - pad * 2, h * 0.32f),
                        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
                    )
                    val barW = w * 0.10f
                    val barBase = h * 0.80f
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(pad + w * 0.10f, barBase - h * 0.10f),
                        size = Size(barW, h * 0.10f),
                        cornerRadius = CornerRadius(barW / 2, barW / 2)
                    )
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(pad + w * 0.27f, barBase - h * 0.14f),
                        size = Size(barW, h * 0.14f),
                        cornerRadius = CornerRadius(barW / 2, barW / 2)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(pad + w * 0.44f, barBase - h * 0.18f),
                        size = Size(barW, h * 0.18f),
                        cornerRadius = CornerRadius(barW / 2, barW / 2)
                    )
                }

                AppThemePreset.MODERN_LIGHT -> {
                    // Crisp daylight minimal layout with bright sun dot + dual cards
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.18f),
                        radius = w * 0.14f,
                        center = Offset(pad + w * 0.14f, pad + h * 0.14f)
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = w * 0.075f,
                        center = Offset(pad + w * 0.14f, pad + h * 0.14f)
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(w * 0.44f, pad + h * 0.10f),
                        size = Size(w * 0.43f, h * 0.08f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Main white balance card with blue top accent
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad, h * 0.42f),
                        size = Size(w - pad * 2, h * 0.45f),
                        cornerRadius = CornerRadius(w * 0.11f, w * 0.11f)
                    )
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(pad, h * 0.42f),
                        size = Size(w - pad * 2, h * 0.45f),
                        cornerRadius = CornerRadius(w * 0.11f, w * 0.11f),
                        style = Stroke(width = w * 0.024f)
                    )
                    drawRoundRect(
                        brush = Brush.horizontalGradient(listOf(primaryColor, secondaryColor)),
                        topLeft = Offset(pad + w * 0.09f, h * 0.54f),
                        size = Size(w * 0.36f, h * 0.075f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(pad + w * 0.09f, h * 0.69f),
                        size = Size(w * 0.54f, h * 0.065f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }

                AppThemePreset.MIDNIGHT_BLUE -> {
                    // Deep navy sky + crisp crescent moon + minimal star dots + ledger bar
                    drawCircle(
                        color = primaryColor,
                        radius = w * 0.17f,
                        center = Offset(w * 0.36f, h * 0.34f)
                    )
                    drawCircle(
                        color = bgTop,
                        radius = w * 0.14f,
                        center = Offset(w * 0.44f, h * 0.29f)
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = 0.9f),
                        radius = w * 0.04f,
                        center = Offset(w * 0.72f, h * 0.24f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.65f),
                        radius = w * 0.025f,
                        center = Offset(w * 0.64f, h * 0.40f)
                    )
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad, h * 0.59f),
                        size = Size(w - pad * 2, h * 0.28f),
                        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(pad + w * 0.09f, h * 0.69f),
                        size = Size(w * 0.42f, h * 0.075f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    drawCircle(
                        color = accentColor,
                        radius = w * 0.05f,
                        center = Offset(w - pad - w * 0.12f, h * 0.73f)
                    )
                }

                AppThemePreset.GRAPHITE -> {
                    // Architectural slate overlapping cards (Elegant Grey)
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(pad, pad),
                        size = Size(w * 0.60f, h * 0.42f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(w * 0.26f, h * 0.28f),
                        size = Size(w * 0.61f, h * 0.34f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad, h * 0.68f),
                        size = Size(w - pad * 2, h * 0.19f),
                        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(pad + w * 0.08f, h * 0.75f),
                        size = Size(w * 0.28f, h * 0.055f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }

                AppThemePreset.SOFT_WHITE -> {
                    // Airy Soft Minimal rounded sheet with clean horizontal ledger lines
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad, pad),
                        size = Size(w - pad * 2, h - pad * 2),
                        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                    )
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(pad, pad),
                        size = Size(w - pad * 2, h - pad * 2),
                        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                        style = Stroke(width = w * 0.025f)
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(pad + w * 0.11f, h * 0.28f),
                        size = Size(w * 0.38f, h * 0.09f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    drawRoundRect(
                        color = lineColor,
                        topLeft = Offset(pad + w * 0.11f, h * 0.48f),
                        size = Size(w * 0.52f, h * 0.07f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(pad + w * 0.11f, h * 0.66f),
                        size = Size(w * 0.30f, h * 0.07f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                }

                AppThemePreset.CUSTOM -> {
                    // Minimal palette swirl / quad swatch emblem
                    val sq = (w - pad * 2.5f) / 2f
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(pad, pad),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(sq * 0.35f, sq * 0.35f)
                    )
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(pad + sq + pad * 0.5f, pad),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(sq * 0.35f, sq * 0.35f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(pad, pad + sq + pad * 0.5f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(sq * 0.35f, sq * 0.35f)
                    )
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad + sq + pad * 0.5f, pad + sq + pad * 0.5f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(sq * 0.35f, sq * 0.35f)
                    )
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(pad + sq + pad * 0.5f, pad + sq + pad * 0.5f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(sq * 0.35f, sq * 0.35f),
                        style = Stroke(width = w * 0.025f)
                    )
                }

                else -> {
                    // Cohesive modern card + rising trend stroke for secondary presets
                    drawRoundRect(
                        brush = Brush.linearGradient(listOf(secondaryColor, primaryColor)),
                        topLeft = Offset(pad, pad),
                        size = Size(w - pad * 2, h * 0.42f),
                        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
                    )
                    drawRoundRect(
                        color = cardColor,
                        topLeft = Offset(pad, h * 0.61f),
                        size = Size(w - pad * 2, h * 0.26f),
                        cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
                    )
                    val path = Path().apply {
                        moveTo(pad + w * 0.10f, h * 0.38f)
                        lineTo(w * 0.42f, h * 0.26f)
                        lineTo(w * 0.58f, h * 0.33f)
                        lineTo(w - pad - w * 0.10f, h * 0.20f)
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.92f),
                        style = Stroke(
                            width = w * 0.048f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    drawRoundRect(
                        color = primaryColor.copy(alpha = 0.65f),
                        topLeft = Offset(pad + w * 0.10f, h * 0.71f),
                        size = Size(w * 0.46f, h * 0.065f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }
        }
    }
}

/**
 * Redesigned vector app icon preview tile.
 * Strictly keeps CLASSIC_B and WHITE_BLUE images unchanged,
 * while rendering crisp geometric B-ledger vector emblems for all remaining icons.
 */
@Composable
fun BatvioVectorAppIconTile(
    icon: BatvioAppIcon,
    sizeDp: Int,
    modifier: Modifier = Modifier,
) {
    val bg = ThemeColorUtils.parseHexColor(icon.previewBgHex)
    val fg = ThemeColorUtils.parseHexColor(icon.previewFgHex)
    val accent = ThemeColorUtils.parseHexColor(icon.previewAccentHex)
    val shape = RoundedCornerShape((sizeDp * 0.28f).dp)

    if (icon.previewRes != null) {
        Image(
            painter = painterResource(id = icon.previewRes),
            contentDescription = icon.labelEn,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(shape)
                .border(1.dp, Color.Gray.copy(alpha = 0.2f), shape)
        )
        return
    }

    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        bg,
                        ThemeColorUtils.blend(bg, accent, if (icon == BatvioAppIcon.DARK_PREMIUM) 0.16f else 0.30f)
                    )
                )
            )
            .border(1.dp, Color.Gray.copy(alpha = 0.2f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)

            // Modern geometric abstract "B" + ledger accent
            val xLeft = w * 0.30f
            val yTop = h * 0.22f
            val yMid = h * 0.49f
            val yBot = h * 0.78f

            val bPath = Path().apply {
                moveTo(xLeft, yTop)
                lineTo(xLeft, yBot)
                moveTo(xLeft, yTop)
                lineTo(w * 0.56f, yTop)
                quadraticTo(w * 0.72f, yTop, w * 0.72f, (yTop + yMid) / 2f)
                quadraticTo(w * 0.72f, yMid, w * 0.54f, yMid)
                lineTo(xLeft, yMid)
                moveTo(xLeft, yMid)
                lineTo(w * 0.59f, yMid)
                quadraticTo(w * 0.76f, yMid, w * 0.76f, (yMid + yBot) / 2f)
                quadraticTo(w * 0.76f, yBot, w * 0.56f, yBot)
                lineTo(xLeft, yBot)
            }

            when (icon) {
                BatvioAppIcon.DIGITAL_LEDGER -> {
                    // Clean notebook / ledger spine + lines
                    drawRoundRect(
                        color = fg.copy(alpha = 0.18f),
                        topLeft = Offset(w * 0.22f, h * 0.18f),
                        size = Size(w * 0.56f, h * 0.64f),
                        cornerRadius = CornerRadius(w * 0.10f, w * 0.10f)
                    )
                    drawLine(
                        color = accent,
                        start = Offset(w * 0.32f, h * 0.35f),
                        end = Offset(w * 0.68f, h * 0.35f),
                        strokeWidth = w * 0.075f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = fg,
                        start = Offset(w * 0.32f, h * 0.50f),
                        end = Offset(w * 0.62f, h * 0.50f),
                        strokeWidth = w * 0.07f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = fg.copy(alpha = 0.8f),
                        start = Offset(w * 0.32f, h * 0.65f),
                        end = Offset(w * 0.54f, h * 0.65f),
                        strokeWidth = w * 0.07f,
                        cap = StrokeCap.Round
                    )
                }

                BatvioAppIcon.BLUE_FINANCE -> {
                    // Rising chart bars inside rounded frame
                    drawRoundRect(
                        color = fg.copy(alpha = 0.9f),
                        topLeft = Offset(w * 0.24f, h * 0.56f),
                        size = Size(w * 0.13f, h * 0.22f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(w * 0.44f, h * 0.40f),
                        size = Size(w * 0.13f, h * 0.38f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                    drawRoundRect(
                        color = fg,
                        topLeft = Offset(w * 0.64f, h * 0.24f),
                        size = Size(w * 0.13f, h * 0.54f),
                        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                    )
                }

                BatvioAppIcon.GEOMETRIC_B -> {
                    // Diamond-framed geometric B
                    val diamond = Path().apply {
                        moveTo(w * 0.50f, h * 0.14f)
                        lineTo(w * 0.84f, h * 0.50f)
                        lineTo(w * 0.50f, h * 0.86f)
                        lineTo(w * 0.16f, h * 0.50f)
                        close()
                    }
                    drawPath(diamond, color = accent.copy(alpha = 0.28f))
                    drawPath(bPath, color = fg, style = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }

                else -> {
                    drawPath(bPath, color = fg, style = stroke)
                    drawCircle(
                        color = accent,
                        radius = w * 0.055f,
                        center = Offset(w * 0.72f, h * 0.24f)
                    )
                }
            }
        }
    }
}
