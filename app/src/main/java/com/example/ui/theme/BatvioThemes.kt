package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

enum class AppThemePreset(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val previewPrimaryHex: String,
    val previewSecondaryHex: String,
    val previewBgHex: String,
    val prefersDark: Boolean = false,
) {
    CLASSIC_BLUE("classic_blue", "Classic Blue & White", "کلاسک بلیو اینڈ وائٹ", "#2468F5", "#1452D8", "#EDF1FC"),
    DARK_PREMIUM("dark_premium", "Modern Dark", "ماڈرن ڈارک", "#38BDF8", "#818CF8", "#0A0E17", prefersDark = true),
    MODERN_LIGHT("modern_light", "Modern Light", "ماڈرن لائٹ", "#2563EB", "#0EA5E9", "#F9FBFF"),
    MIDNIGHT_BLUE("midnight_blue", "Midnight Blue", "مڈ نائٹ بلیو", "#4F7CFF", "#1E3A8A", "#0B1226", prefersDark = true),
    GRAPHITE("graphite", "Elegant Grey", "ایلیگینٹ گرے", "#475569", "#334155", "#F1F5F9"),
    SOFT_WHITE("soft_white", "Soft Minimal", "سافٹ منیمل", "#3B5BDB", "#5C7CFA", "#F8FAFC"),
    OCEAN_BLUE("ocean_blue", "Ocean Blue", "اوشن بلیو", "#0284C7", "#0369A1", "#E6F4FB"),
    SKY_BLUE("sky_blue", "Sky Blue", "اسکائی بلیو", "#0EA5E9", "#38BDF8", "#EFF8FF"),
    ARCTIC_BLUE("arctic_blue", "Arctic Blue", "آرکٹک بلیو", "#0891B2", "#0E7490", "#ECFEFF"),
    ARCTIC_SILVER("arctic_silver", "Arctic Silver", "آرکٹک سلور", "#64748B", "#475569", "#F1F5F9"),
    ROYAL_BLUE("royal_blue", "Royal Blue", "رائل بلیو", "#2563EB", "#4F46E5", "#EEF2FF"),
    EMERALD("emerald", "Emerald Green", "ایمرالڈ گرین", "#059669", "#047857", "#ECFDF5"),
    LAVENDER("lavender", "Lavender", "لیوینڈر", "#7C3AED", "#6D28D9", "#F5F3FF"),
    AURORA_PURPLE("aurora_purple", "Aurora Purple", "ارورا پرپل", "#8B5CF6", "#6366F1", "#F3E8FF"),
    SUNSET_ORANGE("sunset_orange", "Sunset Orange", "سن سیٹ اورنج", "#EA580C", "#F97316", "#FFF7ED"),
    ROSE_PINK("rose_pink", "Rose Pink", "روز پنک", "#E11D48", "#EC4899", "#FFF1F2"),
    MIDNIGHT_BLACK("midnight_black", "Midnight Black", "مڈ نائٹ بلیک", "#60A5FA", "#3B82F6", "#05070B", prefersDark = true),
    CUSTOM("custom", "Custom Theme", "کسٹم تھیم", "#2468F5", "#1452D8", "#EDF1FC");

    companion object {
        val featuredPresets: List<AppThemePreset> = listOf(
            OCEAN_BLUE,
            MIDNIGHT_BLACK,
            AURORA_PURPLE,
            EMERALD,
            SUNSET_ORANGE,
            ROSE_PINK,
            ARCTIC_SILVER,
            GRAPHITE,
        )

        fun fromId(id: String?): AppThemePreset =
            entries.firstOrNull { it.id == id } ?: CLASSIC_BLUE
    }
}

enum class DashboardColorAccent(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val startHex: String,
    val endHex: String,
    val primaryHex: String,
) {
    DEFAULT("default", "Default", "ڈیفالٹ", "#1452D8", "#2468F5", "#2468F5"),
    BLUE("blue", "Blue", "نیلا", "#1D4ED8", "#3B82F6", "#2563EB"),
    OCEAN("ocean", "Ocean", "سمندری", "#0369A1", "#06B6D4", "#0284C7"),
    PURPLE("purple", "Purple", "جامنی", "#6D28D9", "#8B5CF6", "#7C3AED"),
    EMERALD("emerald", "Emerald", "زمرد", "#047857", "#10B981", "#059669"),
    SUNSET("sunset", "Sunset", "غروب", "#C2410C", "#F97316", "#EA580C"),
    ROSE("rose", "Rose", "گلابی", "#BE123C", "#F43F5E", "#E11D48"),
    MIDNIGHT("midnight", "Midnight", "آدھی رات", "#0F172A", "#334155", "#3B82F6"),
    CUSTOM("custom", "Custom", "کسٹم", "#1D4ED8", "#3B82F6", "#2563EB");

    companion object {
        fun fromId(id: String?): DashboardColorAccent =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

@Immutable
data class CustomThemeConfig(
    val id: String = "custom_default",
    val name: String = "My BATVIO Theme",
    val primaryHex: String = "#2468F5",
    val secondaryHex: String = "#1452D8",
    val accentHex: String = "#10A878",
    val backgroundHex: String = "#EDF1FC",
    val cardHex: String = "#FFFFFF",
    val textHex: String = "#101A36",
    val navHex: String = "#F7F9FF",
    val buttonHex: String = "#2468F5",
    val isDark: Boolean = false,
) {
    companion object {
        fun serializeList(list: List<CustomThemeConfig>): String {
            val arr = JSONArray()
            list.forEach { cfg ->
                val obj = JSONObject()
                obj.put("id", cfg.id)
                obj.put("name", cfg.name)
                obj.put("primaryHex", cfg.primaryHex)
                obj.put("secondaryHex", cfg.secondaryHex)
                obj.put("accentHex", cfg.accentHex)
                obj.put("backgroundHex", cfg.backgroundHex)
                obj.put("cardHex", cfg.cardHex)
                obj.put("textHex", cfg.textHex)
                obj.put("navHex", cfg.navHex)
                obj.put("buttonHex", cfg.buttonHex)
                obj.put("isDark", cfg.isDark)
                arr.put(obj)
            }
            return arr.toString()
        }

        fun deserializeList(json: String?): List<CustomThemeConfig> {
            if (json.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(json)
                val out = mutableListOf<CustomThemeConfig>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(
                        CustomThemeConfig(
                            id = o.optString("id", "custom_$i").ifBlank { "custom_$i" },
                            name = o.optString("name", "Custom ${i + 1}").ifBlank { "Custom ${i + 1}" },
                            primaryHex = ThemeColorUtils.normalizeHex(o.optString("primaryHex"), "#2468F5"),
                            secondaryHex = ThemeColorUtils.normalizeHex(o.optString("secondaryHex"), "#1452D8"),
                            accentHex = ThemeColorUtils.normalizeHex(o.optString("accentHex"), "#10A878"),
                            backgroundHex = ThemeColorUtils.normalizeHex(o.optString("backgroundHex"), "#EDF1FC"),
                            cardHex = ThemeColorUtils.normalizeHex(o.optString("cardHex"), "#FFFFFF"),
                            textHex = ThemeColorUtils.normalizeHex(o.optString("textHex"), "#101A36"),
                            navHex = ThemeColorUtils.normalizeHex(o.optString("navHex"), "#F7F9FF"),
                            buttonHex = ThemeColorUtils.normalizeHex(o.optString("buttonHex"), "#2468F5"),
                            isDark = o.optBoolean("isDark", false),
                        )
                    )
                }
                out
            }.getOrDefault(emptyList())
        }
    }
}

data class ResolvedThemeTokens(
    val colorScheme: ColorScheme,
    val financeColors: FinanceColors,
    val isDark: Boolean,
)

object ThemeColorUtils {
    val presetSwatches = listOf(
        "#2468F5", "#1452D8", "#0284C7", "#0EA5E9",
        "#0891B2", "#4F46E5", "#7C3AED", "#059669",
        "#0D9488", "#D97706", "#E11D48", "#334155",
        "#0B1226", "#111827", "#EDF1FC", "#FFFFFF",
    )

    fun normalizeHex(raw: String?, fallback: String): String {
        if (raw.isNullOrBlank()) return fallback
        val cleaned = raw.trim().removePrefix("#").uppercase(Locale.US)
        return when {
            cleaned.length == 6 && cleaned.all { it in "0123456789ABCDEF" } -> "#$cleaned"
            cleaned.length == 3 && cleaned.all { it in "0123456789ABCDEF" } -> {
                val expanded = cleaned.map { "$it$it" }.joinToString("")
                "#$expanded"
            }
            else -> fallback
        }
    }

    fun isValidHex(raw: String): Boolean {
        val cleaned = raw.trim().removePrefix("#").uppercase(Locale.US)
        return (cleaned.length == 6 || cleaned.length == 3) &&
            cleaned.all { it in "0123456789ABCDEF" }
    }

    fun parseHexColor(hex: String, fallback: Color = PrimaryBlue): Color {
        val norm = normalizeHex(hex, "")
        if (norm.isBlank()) return fallback
        return runCatching {
            val rgb = norm.removePrefix("#").toLong(16)
            Color((0xFF000000L or rgb).toInt())
        }.getOrDefault(fallback)
    }

    fun toHexString(color: Color): String {
        val rgb = color.toArgb() and 0xFFFFFF
        return String.format(Locale.US, "#%06X", rgb)
    }

    fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun hasReadableContrast(foreground: Color, background: Color, minRatio: Double = 4.5): Boolean =
        contrastRatio(foreground, background) >= minRatio

    /**
     * Ensures foreground text remains readable against background (WCAG AA 4.5:1 floor).
     */
    fun ensureReadableForeground(preferred: Color, background: Color, minRatio: Double = 4.5): Color {
        if (contrastRatio(preferred, background) >= minRatio) return preferred
        val darkInk = Color(0xFF0F172A)
        val lightInk = Color(0xFFF8FAFC)
        val bestSlate = if (contrastRatio(darkInk, background) >= contrastRatio(lightInk, background)) darkInk else lightInk
        if (contrastRatio(bestSlate, background) >= minRatio) return bestSlate
        return if (contrastRatio(Color.Black, background) >= contrastRatio(Color.White, background)) Color.Black else Color.White
    }

    fun bestOnColor(background: Color): Color =
        ensureReadableForeground(Color.White, background, minRatio = 4.5)

    fun blend(a: Color, b: Color, fractionB: Float): Color {
        val f = fractionB.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * f,
            green = a.green + (b.green - a.green) * f,
            blue = a.blue + (b.blue - a.blue) * f,
            alpha = a.alpha + (b.alpha - a.alpha) * f,
        )
    }

    fun isDarkColor(color: Color): Boolean = color.luminance() < 0.35f
}

private data class PaletteSpec(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val cardLight: Color,
    val onText: Color,
    val mutedText: Color,
    val softContainer: Color,
    val outline: Color,
    val orbA: Color,
    val orbB: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val navSurface: Color,
    val isDark: Boolean,
)

private fun buildTokens(spec: PaletteSpec): ResolvedThemeTokens {
    val safeOnBg = ThemeColorUtils.ensureReadableForeground(spec.onText, spec.bgTop, 4.5)
    val safeOnCard = ThemeColorUtils.ensureReadableForeground(spec.onText, spec.cardLight, 4.5)
    val safeMuted = ThemeColorUtils.ensureReadableForeground(spec.mutedText, spec.bgTop, 3.0)
    val safeOnPrimary = ThemeColorUtils.bestOnColor(spec.primary)
    val safeOnSecondary = ThemeColorUtils.bestOnColor(spec.secondary)

    val income = if (spec.isDark) Color(0xFF34D399) else Color(0xFF10A878)
    val incomeBg = if (spec.isDark) Color(0xFF0E3328) else Color(0xFFDDF7EE)
    val expense = if (spec.isDark) Color(0xFFFF6E76) else Color(0xFFE6535B)
    val expenseBg = if (spec.isDark) Color(0xFF3E1922) else Color(0xFFFDE7EA)
    val warning = if (spec.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val warningBg = if (spec.isDark) Color(0xFF422C0A) else Color(0xFFFEF3C7)

    val colorScheme = if (spec.isDark) {
        darkColorScheme(
            primary = spec.primary,
            onPrimary = safeOnPrimary,
            primaryContainer = spec.softContainer,
            onPrimaryContainer = ThemeColorUtils.ensureReadableForeground(Color.White, spec.softContainer, 4.5),
            secondary = spec.secondary,
            onSecondary = safeOnSecondary,
            secondaryContainer = ThemeColorUtils.blend(spec.bgBottom, spec.secondary, 0.22f),
            onSecondaryContainer = safeOnBg,
            tertiary = spec.accent,
            onTertiary = ThemeColorUtils.bestOnColor(spec.accent),
            tertiaryContainer = incomeBg,
            onTertiaryContainer = Color(0xFF9DF2D7),
            background = spec.bgTop,
            onBackground = safeOnBg,
            surface = spec.bgBottom,
            onSurface = safeOnCard,
            surfaceVariant = spec.softContainer,
            onSurfaceVariant = safeMuted,
            outline = spec.outline,
            outlineVariant = ThemeColorUtils.blend(spec.bgBottom, spec.outline, 0.55f),
            error = expense,
            onError = ThemeColorUtils.bestOnColor(expense),
            errorContainer = expenseBg,
            onErrorContainer = Color(0xFFFFD9DC),
        )
    } else {
        lightColorScheme(
            primary = spec.primary,
            onPrimary = safeOnPrimary,
            primaryContainer = spec.softContainer,
            onPrimaryContainer = ThemeColorUtils.ensureReadableForeground(spec.secondary, spec.softContainer, 4.5),
            secondary = spec.secondary,
            onSecondary = safeOnSecondary,
            secondaryContainer = ThemeColorUtils.blend(Color.White, spec.secondary, 0.12f),
            onSecondaryContainer = safeOnBg,
            tertiary = spec.accent,
            onTertiary = ThemeColorUtils.bestOnColor(spec.accent),
            tertiaryContainer = incomeBg,
            onTertiaryContainer = Color(0xFF0A4733),
            background = spec.bgTop,
            onBackground = safeOnBg,
            surface = spec.bgBottom,
            onSurface = safeOnCard,
            surfaceVariant = spec.softContainer,
            onSurfaceVariant = safeMuted,
            outline = spec.outline,
            outlineVariant = ThemeColorUtils.blend(spec.cardLight, spec.outline, 0.55f),
            error = expense,
            onError = Color.White,
            errorContainer = expenseBg,
            onErrorContainer = Color(0xFF8C1D24),
        )
    }

    val glassMain = if (spec.isDark) {
        spec.cardLight
    } else {
        spec.cardLight
    }
    val glassSecondary = if (spec.isDark) {
        ThemeColorUtils.blend(spec.bgBottom, spec.cardLight, 0.72f)
    } else {
        ThemeColorUtils.blend(spec.bgTop, spec.cardLight, 0.60f)
    }
    val glassBorder = if (spec.isDark) {
        spec.outline.copy(alpha = 0.55f)
    } else {
        ThemeColorUtils.blend(spec.cardLight, spec.outline, 0.65f)
    }
    val glassHighlight = if (spec.isDark) {
        Color(0x2EC7D9FF)
    } else {
        ThemeColorUtils.blend(spec.cardLight, spec.outline, 0.42f)
    }
    val shadow = if (spec.isDark) {
        Color(0x52020612)
    } else {
        ThemeColorUtils.blend(spec.primary, Color(0xFF1E3A5F), 0.70f).copy(alpha = 0.08f)
    }

    val financeColors = FinanceColors(
        income = income,
        incomeContainer = incomeBg,
        expense = expense,
        expenseContainer = expenseBg,
        transfer = spec.primary,
        transferContainer = spec.softContainer,
        warning = warning,
        warningContainer = warningBg,
        heroStart = spec.heroStart,
        heroEnd = spec.heroEnd,
        goldAccent = Color(0xFFF59E0B),
        glassSurface = glassMain,
        glassSurfaceSecondary = glassSecondary,
        glassBorder = glassBorder,
        glassHighlight = glassHighlight,
        softShadow = shadow,
        bgTop = spec.bgTop,
        bgBottom = spec.bgBottom,
        orbBluePrimary = spec.orbA,
        orbBlueSecondary = spec.orbB,
        softBlue = spec.softContainer,
        deepBlue = spec.secondary,
        chartBlue = spec.primary,
        chartPurple = ThemeColorUtils.blend(spec.primary, Color(0xFF8960E8), 0.65f),
        chartTeal = spec.accent,
        isDark = spec.isDark,
        navSurface = spec.navSurface,
        buttonColor = spec.primary,
    )

    return ResolvedThemeTokens(
        colorScheme = colorScheme,
        financeColors = financeColors,
        isDark = spec.isDark,
    )
}

fun resolveBatvioTheme(
    preset: AppThemePreset,
    themeMode: ThemeMode,
    customConfig: CustomThemeConfig?,
    systemIsDark: Boolean,
): ResolvedThemeTokens {
    val forceDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemIsDark || preset.prefersDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    if (preset == AppThemePreset.CUSTOM && customConfig != null) {
        val rawBg = ThemeColorUtils.parseHexColor(customConfig.backgroundHex, if (forceDark) Color(0xFF0A1022) else Color(0xFFEDF1FC))
        val rawCard = ThemeColorUtils.parseHexColor(customConfig.cardHex, if (forceDark) Color(0xFF15203E) else Color.White)
        val rawNav = ThemeColorUtils.parseHexColor(customConfig.navHex, if (forceDark) Color(0xFF111A33) else Color(0xFFF7F9FF))
        val rawPrimary = ThemeColorUtils.parseHexColor(customConfig.primaryHex, PrimaryBlue)
        val rawSecondary = ThemeColorUtils.parseHexColor(customConfig.secondaryHex, DeepBlue)
        val rawAccent = ThemeColorUtils.parseHexColor(customConfig.accentHex, ChartTeal)
        val rawButton = ThemeColorUtils.parseHexColor(customConfig.buttonHex, rawPrimary)
        val rawText = ThemeColorUtils.parseHexColor(customConfig.textHex, if (forceDark) PrimaryTextDark else PrimaryTextLight)

        val effectiveDark = when (themeMode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> customConfig.isDark || ThemeColorUtils.isDarkColor(rawBg)
        }
        val bgTop = if (effectiveDark && !ThemeColorUtils.isDarkColor(rawBg)) {
            ThemeColorUtils.blend(rawBg, Color(0xFF0A1022), 0.88f)
        } else if (!effectiveDark && ThemeColorUtils.isDarkColor(rawBg)) {
            ThemeColorUtils.blend(rawBg, Color(0xFFF4F7FF), 0.88f)
        } else {
            rawBg
        }
        val card = if (effectiveDark && !ThemeColorUtils.isDarkColor(rawCard)) {
            ThemeColorUtils.blend(rawCard, Color(0xFF141E38), 0.85f)
        } else if (!effectiveDark && ThemeColorUtils.isDarkColor(rawCard)) {
            ThemeColorUtils.blend(rawCard, Color.White, 0.90f)
        } else {
            rawCard
        }
        val nav = if (effectiveDark && !ThemeColorUtils.isDarkColor(rawNav)) {
            ThemeColorUtils.blend(rawNav, Color(0xFF0F172A), 0.88f)
        } else if (!effectiveDark && ThemeColorUtils.isDarkColor(rawNav)) {
            ThemeColorUtils.blend(rawNav, Color(0xFFF8FAFF), 0.90f)
        } else {
            rawNav
        }
        val bgBottom = ThemeColorUtils.blend(bgTop, card, 0.35f)
        val soft = ThemeColorUtils.blend(bgTop, rawPrimary, if (effectiveDark) 0.24f else 0.14f)
        val outline = ThemeColorUtils.blend(bgTop, rawPrimary, if (effectiveDark) 0.34f else 0.24f)
        val safeText = ThemeColorUtils.ensureReadableForeground(rawText, bgTop, 4.5)
        val muted = ThemeColorUtils.blend(safeText, bgTop, 0.38f)

        val base = buildTokens(
            PaletteSpec(
                primary = rawPrimary,
                secondary = rawSecondary,
                accent = rawAccent,
                bgTop = bgTop,
                bgBottom = bgBottom,
                cardLight = card,
                onText = safeText,
                mutedText = muted,
                softContainer = soft,
                outline = outline,
                orbA = rawPrimary.copy(alpha = 0.7f),
                orbB = rawAccent.copy(alpha = 0.6f),
                heroStart = rawSecondary,
                heroEnd = rawPrimary,
                navSurface = nav.copy(alpha = 0.92f),
                isDark = effectiveDark,
            )
        )
        return base.copy(
            financeColors = base.financeColors.copy(buttonColor = rawButton)
        )
    }

    val spec = when (preset) {
        AppThemePreset.CLASSIC_BLUE, AppThemePreset.CUSTOM -> if (forceDark) PaletteSpec(
            primary = PrimaryBlueDark, secondary = DeepBlueDark, accent = Color(0xFF47D1BA),
            bgTop = BackgroundDark, bgBottom = LightBackgroundDark, cardLight = Color(0xFF15203E),
            onText = PrimaryTextDark, mutedText = SecondaryTextDark, softContainer = SoftBlueDark,
            outline = Color(0xFF2F4270), orbA = Color(0xFF2468F5), orbB = Color(0xFF3E359B),
            heroStart = Color(0xFF12275C), heroEnd = PrimaryBlue, navSurface = Color(0xEB111A33), isDark = true
        ) else PaletteSpec(
            primary = PrimaryBlue, secondary = DeepBlue, accent = ChartTeal,
            bgTop = BackgroundLight, bgBottom = LightBackground, cardLight = Color.White,
            onText = PrimaryTextLight, mutedText = SecondaryTextLight, softContainer = SoftBlue,
            outline = Color(0xFFCBD8F5), orbA = Color(0xFF96B8FF), orbB = Color(0xFFBBD2FF),
            heroStart = DeepBlue, heroEnd = PrimaryBlue, navSurface = Color(0xE8F7F9FF), isDark = false
        )

        AppThemePreset.OCEAN_BLUE -> if (forceDark) PaletteSpec(
            primary = Color(0xFF38BDF8), secondary = Color(0xFF0284C7), accent = Color(0xFF2DD4BF),
            bgTop = Color(0xFF071624), bgBottom = Color(0xFF0D2336), cardLight = Color(0xFF102A40),
            onText = Color(0xFFEFF8FF), mutedText = Color(0xFF8AB4CC), softContainer = Color(0xFF133652),
            outline = Color(0xFF1E4C70), orbA = Color(0xFF0284C7), orbB = Color(0xFF0D9488),
            heroStart = Color(0xFF0B3B5E), heroEnd = Color(0xFF0284C7), navSurface = Color(0xEB0B1F30), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF0284C7), secondary = Color(0xFF0369A1), accent = Color(0xFF0D9488),
            bgTop = Color(0xFFE6F4FB), bgBottom = Color(0xFFF3FAFE), cardLight = Color.White,
            onText = Color(0xFF082438), mutedText = Color(0xFF4F758F), softContainer = Color(0xFFD7EEF9),
            outline = Color(0xFFBAE0F2), orbA = Color(0xFF7DD3FC), orbB = Color(0xFF99F6E4),
            heroStart = Color(0xFF0369A1), heroEnd = Color(0xFF0EA5E9), navSurface = Color(0xEBF3FAFE), isDark = false
        )

        AppThemePreset.SKY_BLUE -> if (forceDark) PaletteSpec(
            primary = Color(0xFF60C8FF), secondary = Color(0xFF0EA5E9), accent = Color(0xFF38BDF8),
            bgTop = Color(0xFF081424), bgBottom = Color(0xFF10233B), cardLight = Color(0xFF142B47),
            onText = Color(0xFFF0F9FF), mutedText = Color(0xFF91B8D9), softContainer = Color(0xFF17385C),
            outline = Color(0xFF234D7A), orbA = Color(0xFF0EA5E9), orbB = Color(0xFF38BDF8),
            heroStart = Color(0xFF0C4A6E), heroEnd = Color(0xFF0EA5E9), navSurface = Color(0xEB0D1D30), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF0EA5E9), secondary = Color(0xFF0284C7), accent = Color(0xFF06B6D4),
            bgTop = Color(0xFFEDF7FF), bgBottom = Color(0xFFF7FBFF), cardLight = Color.White,
            onText = Color(0xFF0A2540), mutedText = Color(0xFF567494), softContainer = Color(0xFFDEF0FE),
            outline = Color(0xFFC0E2FA), orbA = Color(0xFF93C5FD), orbB = Color(0xFFA5F3FC),
            heroStart = Color(0xFF0284C7), heroEnd = Color(0xFF38BDF8), navSurface = Color(0xEBF6FBFF), isDark = false
        )

        AppThemePreset.MIDNIGHT_BLUE -> PaletteSpec(
            primary = Color(0xFF5B87FF), secondary = Color(0xFF254EDB), accent = Color(0xFF38BDF8),
            bgTop = Color(0xFF070C1A), bgBottom = Color(0xFF0E162B), cardLight = Color(0xFF131E3A),
            onText = Color(0xFFF1F5FF), mutedText = Color(0xFF8FA2CC), softContainer = Color(0xFF1A2950),
            outline = Color(0xFF283C6E), orbA = Color(0xFF1D4ED8), orbB = Color(0xFF312E81),
            heroStart = Color(0xFF0F2156), heroEnd = Color(0xFF2563EB), navSurface = Color(0xF00B1224), isDark = true
        )

        AppThemePreset.SOFT_WHITE -> if (forceDark) PaletteSpec(
            primary = Color(0xFF748FFC), secondary = Color(0xFF4C6EF5), accent = Color(0xFF38D9A9),
            bgTop = Color(0xFF12141C), bgBottom = Color(0xFF181B26), cardLight = Color(0xFF1F2330),
            onText = Color(0xFFF1F3F9), mutedText = Color(0xFF9EA5B8), softContainer = Color(0xFF262C3D),
            outline = Color(0xFF343C52), orbA = Color(0xFF4C6EF5), orbB = Color(0xFF364FC7),
            heroStart = Color(0xFF1E2A5A), heroEnd = Color(0xFF4C6EF5), navSurface = Color(0xEB151822), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF3B5BDB), secondary = Color(0xFF2B4AC0), accent = Color(0xFF12B886),
            bgTop = Color(0xFFF7F8FB), bgBottom = Color(0xFFFFFFFF), cardLight = Color.White,
            onText = Color(0xFF161D2F), mutedText = Color(0xFF646E84), softContainer = Color(0xFFEEF2FC),
            outline = Color(0xFFDDE3EF), orbA = Color(0xFFBAC8FF), orbB = Color(0xFFE0E7FF),
            heroStart = Color(0xFF2B4AC0), heroEnd = Color(0xFF4C6EF5), navSurface = Color(0xF2FFFFFF), isDark = false
        )

        AppThemePreset.ARCTIC_BLUE -> if (forceDark) PaletteSpec(
            primary = Color(0xFF22D3EE), secondary = Color(0xFF0891B2), accent = Color(0xFF5EEAD4),
            bgTop = Color(0xFF06161B), bgBottom = Color(0xFF0B2229), cardLight = Color(0xFF102D36),
            onText = Color(0xFFECFEFF), mutedText = Color(0xFF83B4BE), softContainer = Color(0xFF133A46),
            outline = Color(0xFF1E5262), orbA = Color(0xFF0891B2), orbB = Color(0xFF0D9488),
            heroStart = Color(0xFF155E75), heroEnd = Color(0xFF06B6D4), navSurface = Color(0xEB091D24), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF0891B2), secondary = Color(0xFF0E7490), accent = Color(0xFF14B8A6),
            bgTop = Color(0xFFE8FAFD), bgBottom = Color(0xFFF4FDFF), cardLight = Color.White,
            onText = Color(0xFF082F3A), mutedText = Color(0xFF4C7480), softContainer = Color(0xFFD5F3F8),
            outline = Color(0xFFB3E5EE), orbA = Color(0xFF67E8F9), orbB = Color(0xFF99F6E4),
            heroStart = Color(0xFF0E7490), heroEnd = Color(0xFF06B6D4), navSurface = Color(0xEBF2FCFE), isDark = false
        )

        AppThemePreset.ROYAL_BLUE -> if (forceDark) PaletteSpec(
            primary = Color(0xFF60A5FA), secondary = Color(0xFF6366F1), accent = Color(0xFF34D399),
            bgTop = Color(0xFF0B1026), bgBottom = Color(0xFF131B3B), cardLight = Color(0xFF19234A),
            onText = Color(0xFFF2F5FF), mutedText = Color(0xFF9AA8D6), softContainer = Color(0xFF212E61),
            outline = Color(0xFF304282), orbA = Color(0xFF2563EB), orbB = Color(0xFF4F46E5),
            heroStart = Color(0xFF1E3A8A), heroEnd = Color(0xFF4F46E5), navSurface = Color(0xEB101733), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF2563EB), secondary = Color(0xFF4F46E5), accent = Color(0xFF0EA5E9),
            bgTop = Color(0xFFEEF2FF), bgBottom = Color(0xFFF7F8FF), cardLight = Color.White,
            onText = Color(0xFF111936), mutedText = Color(0xFF5D6A96), softContainer = Color(0xFFE0E7FF),
            outline = Color(0xFFC7D2FE), orbA = Color(0xFF93C5FD), orbB = Color(0xFFC4B5FD),
            heroStart = Color(0xFF1D4ED8), heroEnd = Color(0xFF4F46E5), navSurface = Color(0xEBF5F7FF), isDark = false
        )

        AppThemePreset.EMERALD -> if (forceDark) PaletteSpec(
            primary = Color(0xFF34D399), secondary = Color(0xFF059669), accent = Color(0xFF2DD4BF),
            bgTop = Color(0xFF061612), bgBottom = Color(0xFF0C241D), cardLight = Color(0xFF112E26),
            onText = Color(0xFFECFDF5), mutedText = Color(0xFF83B8A6), softContainer = Color(0xFF153B30),
            outline = Color(0xFF205445), orbA = Color(0xFF059669), orbB = Color(0xFF0D9488),
            heroStart = Color(0xFF065F46), heroEnd = Color(0xFF10B981), navSurface = Color(0xEB091D18), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF059669), secondary = Color(0xFF047857), accent = Color(0xFF0D9488),
            bgTop = Color(0xFFECFDF5), bgBottom = Color(0xFFF5FFFA), cardLight = Color.White,
            onText = Color(0xFF082E22), mutedText = Color(0xFF4A7366), softContainer = Color(0xFFD1FAE5),
            outline = Color(0xFFA7F3D0), orbA = Color(0xFF6EE7B7), orbB = Color(0xFF99F6E4),
            heroStart = Color(0xFF047857), heroEnd = Color(0xFF10B981), navSurface = Color(0xEBF3FDF8), isDark = false
        )

        AppThemePreset.LAVENDER -> if (forceDark) PaletteSpec(
            primary = Color(0xFFA78BFA), secondary = Color(0xFF7C3AED), accent = Color(0xFF38BDF8),
            bgTop = Color(0xFF110C21), bgBottom = Color(0xFF1A1330), cardLight = Color(0xFF221A3D),
            onText = Color(0xFFF5F3FF), mutedText = Color(0xFFA79AC7), softContainer = Color(0xFF2C2250),
            outline = Color(0xFF3F3170), orbA = Color(0xFF7C3AED), orbB = Color(0xFF4F46E5),
            heroStart = Color(0xFF4C1D95), heroEnd = Color(0xFF7C3AED), navSurface = Color(0xEB161029), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF7C3AED), secondary = Color(0xFF6D28D9), accent = Color(0xFF0EA5E9),
            bgTop = Color(0xFFF5F3FF), bgBottom = Color(0xFFFAF9FF), cardLight = Color.White,
            onText = Color(0xFF231447), mutedText = Color(0xFF6D5D94), softContainer = Color(0xFFEDE9FE),
            outline = Color(0xFFDDD6FE), orbA = Color(0xFFC4B5FD), orbB = Color(0xFFBFDBFE),
            heroStart = Color(0xFF5B21B6), heroEnd = Color(0xFF8B5CF6), navSurface = Color(0xEBF9F7FF), isDark = false
        )

        AppThemePreset.GRAPHITE -> if (forceDark) PaletteSpec(
            primary = Color(0xFF94A3B8), secondary = Color(0xFF64748B), accent = Color(0xFF38BDF8),
            bgTop = Color(0xFF0F131A), bgBottom = Color(0xFF161C26), cardLight = Color(0xFF1E2532),
            onText = Color(0xFFF1F5F9), mutedText = Color(0xFF94A3B8), softContainer = Color(0xFF273040),
            outline = Color(0xFF384357), orbA = Color(0xFF475569), orbB = Color(0xFF334155),
            heroStart = Color(0xFF1E293B), heroEnd = Color(0xFF475569), navSurface = Color(0xEB131822), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF334155), secondary = Color(0xFF1E293B), accent = Color(0xFF0284C7),
            bgTop = Color(0xFFF1F5F9), bgBottom = Color(0xFFF8FAFC), cardLight = Color.White,
            onText = Color(0xFF0F172A), mutedText = Color(0xFF64748B), softContainer = Color(0xFFE2E8F0),
            outline = Color(0xFFCBD5E1), orbA = Color(0xFFCBD5E1), orbB = Color(0xFFE2E8F0),
            heroStart = Color(0xFF1E293B), heroEnd = Color(0xFF475569), navSurface = Color(0xF0F8FAFC), isDark = false
        )

        AppThemePreset.MODERN_LIGHT -> if (forceDark) PaletteSpec(
            primary = Color(0xFF60A5FA), secondary = Color(0xFF3B82F6), accent = Color(0xFF2DD4BF),
            bgTop = Color(0xFF0E1420), bgBottom = Color(0xFF141C2B), cardLight = Color(0xFF1B2538),
            onText = Color(0xFFF1F5F9), mutedText = Color(0xFF94A3B8), softContainer = Color(0xFF213049),
            outline = Color(0xFF2E4060), orbA = Color(0xFF2563EB), orbB = Color(0xFF0EA5E9),
            heroStart = Color(0xFF1E3A8A), heroEnd = Color(0xFF2563EB), navSurface = Color(0xF0111827), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF2563EB), secondary = Color(0xFF1D4ED8), accent = Color(0xFF0EA5E9),
            bgTop = Color(0xFFF9FBFF), bgBottom = Color(0xFFFFFFFF), cardLight = Color(0xFFFFFFFF),
            onText = Color(0xFF0F172A), mutedText = Color(0xFF64748B), softContainer = Color(0xFFEFF6FF),
            outline = Color(0xFFE2E8F0), orbA = Color(0xFFDBEAFE), orbB = Color(0xFFE0F2FE),
            heroStart = Color(0xFF1D4ED8), heroEnd = Color(0xFF3B82F6), navSurface = Color(0xF7FFFFFF), isDark = false
        )

        AppThemePreset.DARK_PREMIUM -> PaletteSpec(
            primary = Color(0xFF38BDF8), secondary = Color(0xFF6366F1), accent = Color(0xFFF59E0B),
            bgTop = Color(0xFF070A11), bgBottom = Color(0xFF0D1320), cardLight = Color(0xFF131B2D),
            onText = Color(0xFFF8FAFC), mutedText = Color(0xFF94A3B8), softContainer = Color(0xFF1B2740),
            outline = Color(0xFF283959), orbA = Color(0xFF0EA5E9), orbB = Color(0xFF6366F1),
            heroStart = Color(0xFF0F172A), heroEnd = Color(0xFF1D4ED8), navSurface = Color(0xF20A0F1A), isDark = true
        )

        AppThemePreset.ARCTIC_SILVER -> if (forceDark) PaletteSpec(
            primary = Color(0xFFCBD5E1), secondary = Color(0xFF94A3B8), accent = Color(0xFF38BDF8),
            bgTop = Color(0xFF0D1117), bgBottom = Color(0xFF141B24), cardLight = Color(0xFF1C2531),
            onText = Color(0xFFF1F5F9), mutedText = Color(0xFF94A3B8), softContainer = Color(0xFF263140),
            outline = Color(0xFF364558), orbA = Color(0xFF64748B), orbB = Color(0xFF38BDF8),
            heroStart = Color(0xFF334155), heroEnd = Color(0xFF64748B), navSurface = Color(0xEE111720), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF475569), secondary = Color(0xFF334155), accent = Color(0xFF0284C7),
            bgTop = Color(0xFFF1F5F9), bgBottom = Color(0xFFF8FAFC), cardLight = Color.White,
            onText = Color(0xFF0F172A), mutedText = Color(0xFF475569), softContainer = Color(0xFFE2E8F0),
            outline = Color(0xFFCBD5E1), orbA = Color(0xFFCBD5E1), orbB = Color(0xFFE0F2FE),
            heroStart = Color(0xFF334155), heroEnd = Color(0xFF64748B), navSurface = Color(0xF4FFFFFF), isDark = false
        )

        AppThemePreset.AURORA_PURPLE -> if (forceDark) PaletteSpec(
            primary = Color(0xFFA78BFA), secondary = Color(0xFF6366F1), accent = Color(0xFF22D3EE),
            bgTop = Color(0xFF0F0A22), bgBottom = Color(0xFF171133), cardLight = Color(0xFF201842),
            onText = Color(0xFFF5F3FF), mutedText = Color(0xFFB4A5E0), softContainer = Color(0xFF2A2054),
            outline = Color(0xFF40317A), orbA = Color(0xFF7C3AED), orbB = Color(0xFF06B6D4),
            heroStart = Color(0xFF4C1D95), heroEnd = Color(0xFF6366F1), navSurface = Color(0xEE140E2D), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFF7C3AED), secondary = Color(0xFF4F46E5), accent = Color(0xFF06B6D4),
            bgTop = Color(0xFFF5F3FF), bgBottom = Color(0xFFFAF9FF), cardLight = Color.White,
            onText = Color(0xFF1E1140), mutedText = Color(0xFF63538F), softContainer = Color(0xFFEDE9FE),
            outline = Color(0xFFDDD6FE), orbA = Color(0xFFC4B5FD), orbB = Color(0xFFA5F3FC),
            heroStart = Color(0xFF6D28D9), heroEnd = Color(0xFF8B5CF6), navSurface = Color(0xF2FAF8FF), isDark = false
        )

        AppThemePreset.SUNSET_ORANGE -> if (forceDark) PaletteSpec(
            primary = Color(0xFFFB923C), secondary = Color(0xFFEA580C), accent = Color(0xFFFBBF24),
            bgTop = Color(0xFF1A0F0A), bgBottom = Color(0xFF26160E), cardLight = Color(0xFF331D13),
            onText = Color(0xFFFFF7ED), mutedText = Color(0xFFD6A88A), softContainer = Color(0xFF422518),
            outline = Color(0xFF5C3422), orbA = Color(0xFFEA580C), orbB = Color(0xFFD97706),
            heroStart = Color(0xFF9A3412), heroEnd = Color(0xFFEA580C), navSurface = Color(0xEE21130C), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFFEA580C), secondary = Color(0xFFC2410C), accent = Color(0xFFF59E0B),
            bgTop = Color(0xFFFFF7ED), bgBottom = Color(0xFFFFFBF5), cardLight = Color.White,
            onText = Color(0xFF3B1A08), mutedText = Color(0xFF8C5A3C), softContainer = Color(0xFFFFEDD5),
            outline = Color(0xFFFED7AA), orbA = Color(0xFFFDBA74), orbB = Color(0xFFFDE68A),
            heroStart = Color(0xFFC2410C), heroEnd = Color(0xFFF97316), navSurface = Color(0xF2FFFBF5), isDark = false
        )

        AppThemePreset.ROSE_PINK -> if (forceDark) PaletteSpec(
            primary = Color(0xFFFB7185), secondary = Color(0xFFE11D48), accent = Color(0xFFF472B6),
            bgTop = Color(0xFF1B0B14), bgBottom = Color(0xFF26101C), cardLight = Color(0xFF331526),
            onText = Color(0xFFFFF1F2), mutedText = Color(0xFFD6A0B1), softContainer = Color(0xFF421C32),
            outline = Color(0xFF5C2845), orbA = Color(0xFFE11D48), orbB = Color(0xFFDB2777),
            heroStart = Color(0xFF9F1239), heroEnd = Color(0xFFEC4899), navSurface = Color(0xEE220E19), isDark = true
        ) else PaletteSpec(
            primary = Color(0xFFE11D48), secondary = Color(0xFFBE123C), accent = Color(0xFFEC4899),
            bgTop = Color(0xFFFFF1F2), bgBottom = Color(0xFFFFF8F9), cardLight = Color.White,
            onText = Color(0xFF3F0D1D), mutedText = Color(0xFF8C4C60), softContainer = Color(0xFFFFE4E6),
            outline = Color(0xFFFECDD3), orbA = Color(0xFFFDA4AF), orbB = Color(0xFFFBCFE8),
            heroStart = Color(0xFFBE123C), heroEnd = Color(0xFFEC4899), navSurface = Color(0xF2FFF8F9), isDark = false
        )

        AppThemePreset.MIDNIGHT_BLACK -> PaletteSpec(
            primary = Color(0xFF60A5FA), secondary = Color(0xFF3B82F6), accent = Color(0xFF22D3EE),
            bgTop = Color(0xFF03050A), bgBottom = Color(0xFF090D16), cardLight = Color(0xFF101622),
            onText = Color(0xFFF8FAFC), mutedText = Color(0xFF94A3B8), softContainer = Color(0xFF162033),
            outline = Color(0xFF24324B), orbA = Color(0xFF1D4ED8), orbB = Color(0xFF0EA5E9),
            heroStart = Color(0xFF090F1E), heroEnd = Color(0xFF1D4ED8), navSurface = Color(0xF5060910), isDark = true
        )
    }

    return buildTokens(spec)
}

fun applyDashboardAccent(
    tokens: ResolvedThemeTokens,
    accent: DashboardColorAccent,
    customHex: String? = null,
): ResolvedThemeTokens {
    if (accent == DashboardColorAccent.DEFAULT) return tokens
    val customColor = customHex?.takeIf { ThemeColorUtils.isValidHex(it) }
        ?.let { ThemeColorUtils.parseHexColor(it) }
    val heroStart = when (accent) {
        DashboardColorAccent.CUSTOM -> customColor?.let { ThemeColorUtils.blend(it, Color(0xFF0F172A), 0.32f) }
            ?: tokens.financeColors.heroStart
        else -> ThemeColorUtils.parseHexColor(accent.startHex, tokens.financeColors.heroStart)
    }
    val heroEnd = when (accent) {
        DashboardColorAccent.CUSTOM -> customColor ?: tokens.financeColors.heroEnd
        else -> ThemeColorUtils.parseHexColor(accent.endHex, tokens.financeColors.heroEnd)
    }
    val primary = when (accent) {
        DashboardColorAccent.CUSTOM -> customColor ?: tokens.colorScheme.primary
        else -> ThemeColorUtils.parseHexColor(accent.primaryHex, tokens.colorScheme.primary)
    }
    val safePrimary = if (tokens.isDark && ThemeColorUtils.contrastRatio(primary, tokens.colorScheme.background) < 3.0) {
        ThemeColorUtils.blend(primary, Color.White, 0.35f)
    } else if (!tokens.isDark && ThemeColorUtils.contrastRatio(primary, tokens.colorScheme.background) < 3.0) {
        ThemeColorUtils.blend(primary, Color(0xFF0F172A), 0.35f)
    } else {
        primary
    }
    val updatedScheme = tokens.colorScheme.copy(
        primary = safePrimary,
        onPrimary = ThemeColorUtils.bestOnColor(safePrimary),
        secondary = heroStart,
        onSecondary = ThemeColorUtils.bestOnColor(heroStart),
    )
    val updatedFin = tokens.financeColors.copy(
        heroStart = heroStart,
        heroEnd = heroEnd,
        chartBlue = safePrimary,
        buttonColor = safePrimary,
        deepBlue = heroStart,
        orbBluePrimary = heroEnd.copy(alpha = if (tokens.isDark) 0.55f else 0.42f),
        orbBlueSecondary = heroStart.copy(alpha = if (tokens.isDark) 0.48f else 0.35f),
    )
    return tokens.copy(
        colorScheme = updatedScheme,
        financeColors = updatedFin,
    )
}
