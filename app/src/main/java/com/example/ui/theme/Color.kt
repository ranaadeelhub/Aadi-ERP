package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Primary Palette — White + Soft Blue Glassmorphism (AADI Finance)
val PrimaryBlue = Color(0xFF2468F5)
val DeepBlue = Color(0xFF1452D8)
val SoftBlue = Color(0xFFE7EEFF)
val BackgroundLight = Color(0xFFEDF1FC)
val LightBackground = Color(0xFFF7F9FF)
val PrimaryTextLight = Color(0xFF101A36)
val SecondaryTextLight = Color(0xFF647494)

// Glass Surfaces — Light
val MainGlassSurfaceLight = Color(0xADFFFFFF)       // rgba(255,255,255,0.68)
val SecondaryGlassSurfaceLight = Color(0x7AFFFFFF)  // rgba(255,255,255,0.48)
val GlassBorderLight = Color(0xD9FFFFFF)            // rgba(255,255,255,0.85)
val GlassHighlightLight = Color(0xF2FFFFFF)         // rgba(255,255,255,0.95)
val SoftShadowLight = Color(0x1A415A96)             // rgba(65,90,150,0.10)

// Financial Indicator & Chart Colors
val IncomeGreen = Color(0xFF10A878)
val SoftGreenBackground = Color(0xFFDDF7EE)
val ExpenseRed = Color(0xFFE6535B)
val SoftRedBackground = Color(0xFFFDE7EA)
val ChartBlue = Color(0xFF3478F6)
val ChartPurple = Color(0xFF8960E8)
val ChartTeal = Color(0xFF39BDA6)

// Dark Mode Glass Palette (Midnight Sapphire Frosted Glass)
val PrimaryBlueDark = Color(0xFF4D88FF)
val DeepBlueDark = Color(0xFF2468F5)
val SoftBlueDark = Color(0xFF1A2B56)
val BackgroundDark = Color(0xFF0A1022)
val LightBackgroundDark = Color(0xFF111A33)
val PrimaryTextDark = Color(0xFFF1F5FF)
val SecondaryTextDark = Color(0xFF93A4C8)
val MainGlassSurfaceDark = Color(0xBF15203E)
val SecondaryGlassSurfaceDark = Color(0x8C1B284C)
val GlassBorderDark = Color(0x36FFFFFF)
val GlassHighlightDark = Color(0x4DFFFFFF)
val SoftShadowDark = Color(0x40040814)

@Immutable
data class FinanceColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val goldAccent: Color,
    val glassSurface: Color,
    val glassSurfaceSecondary: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val softShadow: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val orbBluePrimary: Color,
    val orbBlueSecondary: Color,
    val softBlue: Color,
    val deepBlue: Color,
    val chartBlue: Color,
    val chartPurple: Color,
    val chartTeal: Color,
    val isDark: Boolean,
    val navSurface: Color = bgBottom,
    val buttonColor: Color = transfer,
)

val LightFinanceColors = FinanceColors(
    income = IncomeGreen,
    incomeContainer = SoftGreenBackground,
    expense = ExpenseRed,
    expenseContainer = SoftRedBackground,
    transfer = PrimaryBlue,
    transferContainer = SoftBlue,
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    heroStart = DeepBlue,
    heroEnd = PrimaryBlue,
    goldAccent = Color(0xFFF59E0B),
    glassSurface = MainGlassSurfaceLight,
    glassSurfaceSecondary = SecondaryGlassSurfaceLight,
    glassBorder = GlassBorderLight,
    glassHighlight = GlassHighlightLight,
    softShadow = SoftShadowLight,
    bgTop = BackgroundLight,
    bgBottom = LightBackground,
    orbBluePrimary = Color(0xFF96B8FF),
    orbBlueSecondary = Color(0xFFBBD2FF),
    softBlue = SoftBlue,
    deepBlue = DeepBlue,
    chartBlue = ChartBlue,
    chartPurple = ChartPurple,
    chartTeal = ChartTeal,
    isDark = false,
    navSurface = Color(0xE8F7F9FF),
    buttonColor = PrimaryBlue,
)

val DarkFinanceColors = FinanceColors(
    income = Color(0xFF2CD49E),
    incomeContainer = Color(0xFF103A2E),
    expense = Color(0xFFFF6E76),
    expenseContainer = Color(0xFF441822),
    transfer = PrimaryBlueDark,
    transferContainer = SoftBlueDark,
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF4A3009),
    heroStart = Color(0xFF12275C),
    heroEnd = PrimaryBlue,
    goldAccent = Color(0xFFFBBF24),
    glassSurface = MainGlassSurfaceDark,
    glassSurfaceSecondary = SecondaryGlassSurfaceDark,
    glassBorder = GlassBorderDark,
    glassHighlight = GlassHighlightDark,
    softShadow = SoftShadowDark,
    bgTop = BackgroundDark,
    bgBottom = LightBackgroundDark,
    orbBluePrimary = Color(0xFF2468F5),
    orbBlueSecondary = Color(0xFF3E359B),
    softBlue = SoftBlueDark,
    deepBlue = DeepBlueDark,
    chartBlue = Color(0xFF5A95FF),
    chartPurple = Color(0xFFA07CF2),
    chartTeal = Color(0xFF47D1BA),
    isDark = true,
    navSurface = Color(0xEB111A33),
    buttonColor = PrimaryBlueDark,
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }
