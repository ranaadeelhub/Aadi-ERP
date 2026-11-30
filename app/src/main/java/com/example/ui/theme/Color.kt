package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Palette - Warm Ivory & Deep Emerald
val EmeraldPrimaryLight = Color(0xFF0F5C4D)
val OnEmeraldLight = Color(0xFFFFFFFF)
val EmeraldContainerLight = Color(0xFFD2F3E8)
val OnEmeraldContainerLight = Color(0xFF033329)

val AmberSecondaryLight = Color(0xFFB45309)
val OnAmberLight = Color(0xFFFFFFFF)
val AmberContainerLight = Color(0xFFFEF3C7)
val OnAmberContainerLight = Color(0xFF451A03)

val TealTertiaryLight = Color(0xFF0E7490)
val TealContainerLight = Color(0xFFCFFAFE)
val OnTealContainerLight = Color(0xFF083344)

val BackgroundLight = Color(0xFFFBF9F5)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF1EFEA)
val OnSurfaceLight = Color(0xFF141C19)
val OnSurfaceVariantLight = Color(0xFF4B5954)
val OutlineLight = Color(0xFFD5D2CA)

// Dark Palette - Obsidian Slate & Bright Mint
val EmeraldPrimaryDark = Color(0xFF5EEAD4)
val OnEmeraldDark = Color(0xFF003730)
val EmeraldContainerDark = Color(0xFF0B4B40)
val OnEmeraldContainerDark = Color(0xFFCCFBF1)

val AmberSecondaryDark = Color(0xFFFBBF24)
val OnAmberDark = Color(0xFF451A03)
val AmberContainerDark = Color(0xFF78350F)
val OnAmberContainerDark = Color(0xFFFEF3C7)

val TealTertiaryDark = Color(0xFF67E8F9)
val TealContainerDark = Color(0xFF155E75)
val OnTealContainerDark = Color(0xFFCFFAFE)

val BackgroundDark = Color(0xFF0C1210)
val SurfaceDark = Color(0xFF141E1B)
val SurfaceVariantDark = Color(0xFF1E2B27)
val OnSurfaceDark = Color(0xFFE9F0ED)
val OnSurfaceVariantDark = Color(0xFF9FB0AA)
val OutlineDark = Color(0xFF2D3E38)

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
)

val LightFinanceColors = FinanceColors(
    income = Color(0xFF15803D),
    incomeContainer = Color(0xFFDCFCE7),
    expense = Color(0xFFDC2626),
    expenseContainer = Color(0xFFFEE2E2),
    transfer = Color(0xFF0284C7),
    transferContainer = Color(0xFFE0F2FE),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    heroStart = Color(0xFF0D685F),
    heroEnd = Color(0xFF083D37),
    goldAccent = Color(0xFFF59E0B),
)

val DarkFinanceColors = FinanceColors(
    income = Color(0xFF4ADE80),
    incomeContainer = Color(0xFF14532D),
    expense = Color(0xFFF87171),
    expenseContainer = Color(0xFF7F1D1D),
    transfer = Color(0xFF38BDF8),
    transferContainer = Color(0xFF0C4A6E),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF78350F),
    heroStart = Color(0xFF114B43),
    heroEnd = Color(0xFF0A2925),
    goldAccent = Color(0xFFFBBF24),
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }
