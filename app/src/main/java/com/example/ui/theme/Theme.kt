package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

private val LightColorScheme = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = Color.White,
    primaryContainer = SoftBlue,
    onPrimaryContainer = DeepBlue,
    secondary = DeepBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEAF0FF),
    onSecondaryContainer = PrimaryTextLight,
    tertiary = ChartTeal,
    tertiaryContainer = SoftGreenBackground,
    onTertiaryContainer = Color(0xFF0A4733),
    background = BackgroundLight,
    onBackground = PrimaryTextLight,
    surface = LightBackground,
    onSurface = PrimaryTextLight,
    surfaceVariant = SoftBlue,
    onSurfaceVariant = SecondaryTextLight,
    outline = Color(0xFFCBD8F5),
    outlineVariant = Color(0xFFE0E8FA),
    error = ExpenseRed,
    onError = Color.White,
    errorContainer = SoftRedBackground,
    onErrorContainer = Color(0xFF8C1D24),
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryBlueDark,
    onPrimary = Color.White,
    primaryContainer = SoftBlueDark,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = ChartPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF233059),
    onSecondaryContainer = PrimaryTextDark,
    tertiary = ChartTeal,
    tertiaryContainer = Color(0xFF103A2E),
    onTertiaryContainer = Color(0xFF9DF2D7),
    background = BackgroundDark,
    onBackground = PrimaryTextDark,
    surface = LightBackgroundDark,
    onSurface = PrimaryTextDark,
    surfaceVariant = Color(0xFF1A2748),
    onSurfaceVariant = SecondaryTextDark,
    outline = Color(0xFF2F4270),
    outlineVariant = Color(0xFF223158),
    error = Color(0xFFFF6E76),
    onError = Color.White,
    errorContainer = Color(0xFF441822),
    onErrorContainer = Color(0xFFFFD9DC),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FamilyFinanceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    isUrdu: Boolean = false,
    themePreset: AppThemePreset = AppThemePreset.CLASSIC_BLUE,
    customTheme: CustomThemeConfig? = null,
    profileAppearance: ProfileAppearanceConfig = ProfileAppearanceConfig(
        themePreset = themePreset,
        themeMode = themeMode,
    ),
    dashboardAccent: DashboardColorAccent = DashboardColorAccent.DEFAULT,
    dashboardCustomHex: String? = null,
    content: @Composable () -> Unit,
) {
    val systemIsDark = isSystemInDarkTheme()
    val baseResolved = resolveBatvioTheme(
        preset = themePreset,
        themeMode = themeMode,
        customConfig = customTheme,
        systemIsDark = systemIsDark,
    )
    val resolved = applyDashboardAccent(
        tokens = baseResolved,
        accent = dashboardAccent,
        customHex = dashboardCustomHex,
    )
    val typography = buildAppTypography(
        isUrdu = isUrdu,
        typographyStyle = profileAppearance.typographyStyle,
    )

    CompositionLocalProvider(
        LocalFinanceColors provides resolved.financeColors,
        LocalProfileAppearance provides profileAppearance,
    ) {
        MaterialTheme(
            colorScheme = resolved.colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
