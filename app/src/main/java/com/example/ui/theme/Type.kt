package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
)

val NotoNaskhArabicFamily = FontFamily(
    Font(R.font.noto_naskh_arabic, FontWeight.Normal),
    Font(R.font.noto_naskh_arabic, FontWeight.Bold),
)

fun buildAppTypography(
    isUrdu: Boolean,
    typographyStyle: TypographyScaleStyle = TypographyScaleStyle.STANDARD,
): Typography {
    val baseFamily = if (isUrdu) NotoNaskhArabicFamily else InterFontFamily
    val lineHeightBoost = if (isUrdu) 1.25f else 1.0f
    val s = typographyStyle.scaleFactor
    val headerWeight = if (typographyStyle.boldHeaders) FontWeight.Bold else FontWeight.SemiBold
    val bodyWeight = if (typographyStyle.boldHeaders) FontWeight.Medium else FontWeight.Normal
    return Typography(
        displaySmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (32 * s).sp,
            lineHeight = (38 * s * lineHeightBoost).sp,
            letterSpacing = (-0.6).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = headerWeight,
            fontSize = (24 * s).sp,
            lineHeight = (30 * s * lineHeightBoost).sp,
            letterSpacing = (-0.3).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = headerWeight,
            fontSize = (20 * s).sp,
            lineHeight = (26 * s * lineHeightBoost).sp
        ),
        titleLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = headerWeight,
            fontSize = (18 * s).sp,
            lineHeight = (24 * s * lineHeightBoost).sp
        ),
        titleMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = headerWeight,
            fontSize = (15 * s).sp,
            lineHeight = (21 * s * lineHeightBoost).sp
        ),
        titleSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = if (typographyStyle.boldHeaders) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = (14 * s).sp,
            lineHeight = (19 * s * lineHeightBoost).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = bodyWeight,
            fontSize = (15 * s).sp,
            lineHeight = (22 * s * lineHeightBoost).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = bodyWeight,
            fontSize = (13 * s).sp,
            lineHeight = (19 * s * lineHeightBoost).sp
        ),
        bodySmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = bodyWeight,
            fontSize = (12 * s).sp,
            lineHeight = (16 * s * lineHeightBoost).sp
        ),
        labelLarge = TextStyle(
            fontFamily = baseFamily,
            fontWeight = headerWeight,
            fontSize = (13 * s).sp,
            lineHeight = (18 * s * lineHeightBoost).sp
        ),
        labelMedium = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * s).sp,
            lineHeight = (16 * s * lineHeightBoost).sp
        ),
        labelSmall = TextStyle(
            fontFamily = baseFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11 * s).sp,
            lineHeight = (14 * s * lineHeightBoost).sp
        )
    )
}
