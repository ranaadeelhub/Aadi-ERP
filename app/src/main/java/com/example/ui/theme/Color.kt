package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Primary Palette — Calm 70/20/10 Soft Blue & White (BATVIO Finance)
val PrimaryBlue = Color(0xFF1D5EEB)
val DeepBlue = Color(0xFF1346C4)
val SoftBlue = Color(0xFFE8F0FE)
val BackgroundLight = Color(0xFFF3F7FD)
val LightBackground = Color(0xFFF9FBFF)
val PrimaryTextLight = Color(0xFF0E1A33)
val SecondaryTextLight = Color(0xFF5A6B88)

// Elevated Card Surfaces — Light (crisp white over soft blue canvas)
val MainGlassSurfaceLight = Color(0xFFFFFFFF)
val SecondaryGlassSurfaceLight = Color(0xFFF5F8FE)
val GlassBorderLight = Color(0xFFDCE6F5)
val GlassHighlightLight = Color(0xFFFFFFFF)
val SoftShadowLight = Color(0x141D3566)

// Financial Indicator & Chart Colors
val IncomeGreen = Color(0xFF0E9F6E)
val SoftGreenBackground = Color(0xFFE1F8EF)
val ExpenseRed = Color(0xFFE04453)
val SoftRedBackground = Color(0xFFFEEBEF)
val ChartBlue = Color(0xFF2B6DF3)
val ChartPurple = Color(0xFF6B5CE7)
val ChartTeal = Color(0xFF0EA5A4)

// Dark Mode Palette (Crisp Midnight Navy)
val PrimaryBlueDark = Color(0xFF5B93FF)
val DeepBlueDark = Color(0xFF2563EB)
val SoftBlueDark = Color(0xFF182747)
val BackgroundDark = Color(0xFF091020)
val LightBackgroundDark = Color(0xFF0F182D)
val PrimaryTextDark = Color(0xFFF1F5FF)
val SecondaryTextDark = Color(0xFF8EA1C6)
val MainGlassSurfaceDark = Color(0xFF131D35)
val SecondaryGlassSurfaceDark = Color(0xFF192642)
val GlassBorderDark = Color(0x289AB6EE)
val GlassHighlightDark = Color(0x38C7D9FF)
val SoftShadowDark = Color(0x52020612)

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
