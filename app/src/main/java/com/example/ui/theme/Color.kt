package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Palette - Clean Royal Blue, Pure White & Crisp Ink Black
val BluePrimaryLight = Color(0xFF1D4ED8)
val OnBlueLight = Color(0xFFFFFFFF)
val BlueContainerLight = Color(0xFFDBEAFE)
val OnBlueContainerLight = Color(0xFF0B132B)

val InkSecondaryLight = Color(0xFF111827)
val OnInkLight = Color(0xFFFFFFFF)
val SlateContainerLight = Color(0xFFE2E8F0)
val OnSlateContainerLight = Color(0xFF0F172A)

val AzureTertiaryLight = Color(0xFF0284C7)
val AzureContainerLight = Color(0xFFE0F2FE)
val OnAzureContainerLight = Color(0xFF082F49)

val BackgroundLight = Color(0xFFF8FAFC)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFF1F5F9)
val OnSurfaceLight = Color(0xFF0B0F19)
val OnSurfaceVariantLight = Color(0xFF475569)
val OutlineLight = Color(0xFFCBD5E1)

// Dark Palette - Deep Black, Crisp White & Electric Blue
val BluePrimaryDark = Color(0xFF3B82F6)
val OnBlueDark = Color(0xFFFFFFFF)
val BlueContainerDark = Color(0xFF1E3A8A)
val OnBlueContainerDark = Color(0xFFEFF6FF)

val InkSecondaryDark = Color(0xFFE2E8F0)
val OnInkDark = Color(0xFF0B0F19)
val SlateContainerDark = Color(0xFF1E293B)
val OnSlateContainerDark = Color(0xFFF8FAFC)

val AzureTertiaryDark = Color(0xFF38BDF8)
val AzureContainerDark = Color(0xFF0C4A6E)
val OnAzureContainerDark = Color(0xFFE0F2FE)

val BackgroundDark = Color(0xFF05070B)
val SurfaceDark = Color(0xFF0F141D)
val SurfaceVariantDark = Color(0xFF1A2230)
val OnSurfaceDark = Color(0xFFF8FAFC)
val OnSurfaceVariantDark = Color(0xFF94A3B8)
val OutlineDark = Color(0xFF283548)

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
    transfer = Color(0xFF1D4ED8),
    transferContainer = Color(0xFFDBEAFE),
    warning = Color(0xFFD97706),
    warningContainer = Color(0xFFFEF3C7),
    heroStart = Color(0xFF0B132B),
    heroEnd = Color(0xFF1D4ED8),
    goldAccent = Color(0xFFF59E0B),
)

val DarkFinanceColors = FinanceColors(
    income = Color(0xFF4ADE80),
    incomeContainer = Color(0xFF14532D),
    expense = Color(0xFFF87171),
    expenseContainer = Color(0xFF7F1D1D),
    transfer = Color(0xFF60A5FA),
    transferContainer = Color(0xFF1E3A8A),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF78350F),
    heroStart = Color(0xFF090D16),
    heroEnd = Color(0xFF1E40AF),
    goldAccent = Color(0xFFFBBF24),
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }
