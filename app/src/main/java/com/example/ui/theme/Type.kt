package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.Bold),
)

// Kept as an alias to InterFontFamily to enforce strictly max 2 Latin font families app-wide
val JetBrainsMonoFamily = InterFontFamily

val NotoNaskhArabicFamily = FontFamily(
    Font(R.font.noto_naskh_arabic, FontWeight.Normal),
    Font(R.font.noto_naskh_arabic, FontWeight.Medium),
    Font(R.font.noto_naskh_arabic, FontWeight.Bold),
)

fun buildAppTypography(
    isUrdu: Boolean,
    typographyStyle: TypographyScaleStyle = TypographyScaleStyle.STANDARD,
): Typography {
    // Strictly max 2 Latin font families (Plus Jakarta Sans + Inter) and 3 weights (Normal, Medium, Bold)
    val displayFamily = if (isUrdu) NotoNaskhArabicFamily else PlusJakartaSansFamily
    val bodyFamily = if (isUrdu) NotoNaskhArabicFamily else InterFontFamily
    val lineHeightBoost = if (isUrdu) 1.25f else 1.0f
    val s = typographyStyle.scaleFactor
    val headerWeight = if (typographyStyle.boldHeaders) FontWeight.Bold else FontWeight.Medium
    val bodyWeight = if (typographyStyle.boldHeaders) FontWeight.Medium else FontWeight.Normal
    return Typography(
        displaySmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (34 * s).sp,
            lineHeight = (40 * s * lineHeightBoost).sp,
            letterSpacing = (-0.8).sp,
            fontFeatureSettings = "tnum",
        ),
        headlineMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (24 * s).sp,
            lineHeight = (30 * s * lineHeightBoost).sp,
            letterSpacing = (-0.4).sp,
            fontFeatureSettings = "tnum",
        ),
        headlineSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (20 * s).sp,
            lineHeight = (26 * s * lineHeightBoost).sp,
            letterSpacing = (-0.25).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = headerWeight,
            fontSize = (18 * s).sp,
            lineHeight = (24 * s * lineHeightBoost).sp,
            letterSpacing = (-0.2).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = headerWeight,
            fontSize = (15 * s).sp,
            lineHeight = (21 * s * lineHeightBoost).sp,
            letterSpacing = (-0.1).sp,
        ),
        titleSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (14 * s).sp,
            lineHeight = (19 * s * lineHeightBoost).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = bodyWeight,
            fontSize = (15 * s).sp,
            lineHeight = (22 * s * lineHeightBoost).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = bodyWeight,
            fontSize = (13.5 * s).sp,
            lineHeight = (19 * s * lineHeightBoost).sp,
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = bodyWeight,
            fontSize = (12 * s).sp,
            lineHeight = (16 * s * lineHeightBoost).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = displayFamily,
            fontWeight = headerWeight,
            fontSize = (13 * s).sp,
            lineHeight = (18 * s * lineHeightBoost).sp,
        ),
        labelMedium = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * s).sp,
            lineHeight = (16 * s * lineHeightBoost).sp,
        ),
        labelSmall = TextStyle(
            fontFamily = displayFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11 * s).sp,
            lineHeight = (14 * s * lineHeightBoost).sp,
            letterSpacing = 0.2.sp,
        )
    )
}
