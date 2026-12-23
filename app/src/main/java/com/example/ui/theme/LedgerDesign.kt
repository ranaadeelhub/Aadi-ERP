package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject

enum class LedgerStylePreset(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val descEn: String,
    val descUr: String,
) {
    CLASSIC_LEDGER(
        id = "classic_ledger",
        labelEn = "Classic Ledger",
        labelUr = "کلاسک لیجر",
        descEn = "Clean ruled rows with balanced padding",
        descUr = "صاف ستھری لائنوں والی قطاریں",
    ),
    MODERN_FINANCE(
        id = "modern_finance",
        labelEn = "Modern Finance",
        labelUr = "ماڈرن فنانس",
        descEn = "Crisp elevated cards with clear hierarchy",
        descUr = "واضح کارڈز اور جدید ترتیب",
    ),
    MINIMAL_WHITE(
        id = "minimal_white",
        labelEn = "Minimal White",
        labelUr = "منیمل وائٹ",
        descEn = "Airy borderless rows on bright canvas",
        descUr = "ہلکے اور سادہ منظر کے ساتھ",
    ),
    SOFT_BLUE(
        id = "soft_blue",
        labelEn = "Soft Blue",
        labelUr = "سافٹ بلیو",
        descEn = "Tinted BATVIO blue ledger surfaces",
        descUr = "ہلکے نیلے کارڈز اور بارڈرز",
    ),
    PREMIUM_CARD(
        id = "premium_card",
        labelEn = "Premium Card Style",
        labelUr = "پریمیم کارڈ اسٹائل",
        descEn = "Spacious shadowed cards with bold amounts",
        descUr = "کشادہ اور نمایاں پریمیم کارڈز",
    ),
    COMPACT_LIST(
        id = "compact_list",
        labelEn = "Compact Transaction List",
        labelUr = "کمپیکٹ لسٹ",
        descEn = "High-density view to scan more entries",
        descUr = "کم جگہ میں زیادہ اندراجات دیکھیں",
    ),
    TABLE_VIEW(
        id = "table_view",
        labelEn = "Professional Table View",
        labelUr = "پروفیشنل ٹیبل ویو",
        descEn = "Structured Date • Description • Amount columns",
        descUr = "تاریخ، تفصیل اور رقم کے کالمز",
    );

    companion object {
        fun fromId(id: String?): LedgerStylePreset =
            entries.firstOrNull { it.id == id } ?: MODERN_FINANCE
    }
}

enum class LedgerCardStyle(val id: String, val labelEn: String, val labelUr: String) {
    ELEVATED("elevated", "Elevated", "ابھرا ہوا"),
    OUTLINED("outlined", "Outlined", "بارڈر والا"),
    FLAT("flat", "Flat", "فلیٹ"),
    DIVIDER("divider", "Divided Rows", "لائن والی قطاریں");

    companion object {
        fun fromId(id: String?): LedgerCardStyle =
            entries.firstOrNull { it.id == id } ?: OUTLINED
    }
}

enum class LedgerRowSpacing(val id: String, val labelEn: String, val labelUr: String, val verticalDp: Int, val gapDp: Int) {
    COMPACT("compact", "Compact", "کم", 8, 4),
    NORMAL("normal", "Normal", "معمول", 12, 8),
    SPACIOUS("spacious", "Spacious", "کشادہ", 16, 12);

    companion object {
        fun fromId(id: String?): LedgerRowSpacing =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class LedgerAmountTone(val id: String, val labelEn: String, val labelUr: String) {
    SEMANTIC("semantic", "Red / Green", "سرخ / سبز"),
    PRIMARY_BLUE("blue", "BATVIO Blue", "نیلا رنگ"),
    HIGH_CONTRAST("contrast", "High Contrast", "تیز نمایاں");

    companion object {
        fun fromId(id: String?): LedgerAmountTone =
            entries.firstOrNull { it.id == id } ?: SEMANTIC
    }
}

enum class LedgerDateStyle(val id: String, val labelEn: String, val labelUr: String) {
    FULL_DATE("full", "Full Date", "مکمل تاریخ"),
    SHORT_DATE("short", "Short Date", "مختصر تاریخ"),
    DATE_AND_TIME("datetime", "Date & Time", "تاریخ اور وقت");

    companion object {
        fun fromId(id: String?): LedgerDateStyle =
            entries.firstOrNull { it.id == id } ?: FULL_DATE
    }
}

enum class LedgerIconSize(val id: String, val labelEn: String, val labelUr: String, val boxDp: Int, val iconDp: Int) {
    SMALL("small", "Small", "چھوٹا", 32, 16),
    MEDIUM("medium", "Medium", "درمیانہ", 40, 20),
    LARGE("large", "Large", "بڑا", 48, 24);

    companion object {
        fun fromId(id: String?): LedgerIconSize =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class LedgerCornerStyle(val id: String, val labelEn: String, val labelUr: String, val radiusDp: Int) {
    ROUNDED("rounded", "Rounded", "گول کونے", 18),
    SQUARE("square", "Square", "چوکور کونے", 6);

    companion object {
        fun fromId(id: String?): LedgerCornerStyle =
            entries.firstOrNull { it.id == id } ?: ROUNDED
    }
}

enum class LedgerAppearanceMode(val id: String, val labelEn: String, val labelUr: String) {
    FOLLOW_THEME("theme", "App Theme", "ایپ تھیم"),
    LIGHT("light", "Light", "لائٹ"),
    DARK("dark", "Dark", "ڈارک");

    companion object {
        fun fromId(id: String?): LedgerAppearanceMode =
            entries.firstOrNull { it.id == id } ?: FOLLOW_THEME
    }
}

@Immutable
data class LedgerDesignConfig(
    val preset: LedgerStylePreset = LedgerStylePreset.MODERN_FINANCE,
    val cardStyle: LedgerCardStyle = LedgerCardStyle.OUTLINED,
    val rowSpacing: LedgerRowSpacing = LedgerRowSpacing.NORMAL,
    val amountTone: LedgerAmountTone = LedgerAmountTone.SEMANTIC,
    val dateStyle: LedgerDateStyle = LedgerDateStyle.FULL_DATE,
    val iconSize: LedgerIconSize = LedgerIconSize.MEDIUM,
    val cornerStyle: LedgerCornerStyle = LedgerCornerStyle.ROUNDED,
    val appearanceMode: LedgerAppearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
) {
    fun toJson(): String {
        val obj = JSONObject()
        obj.put("preset", preset.id)
        obj.put("cardStyle", cardStyle.id)
        obj.put("rowSpacing", rowSpacing.id)
        obj.put("amountTone", amountTone.id)
        obj.put("dateStyle", dateStyle.id)
        obj.put("iconSize", iconSize.id)
        obj.put("cornerStyle", cornerStyle.id)
        obj.put("appearanceMode", appearanceMode.id)
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String?): LedgerDesignConfig {
            if (raw.isNullOrBlank()) return LedgerDesignConfig()
            return runCatching {
                val obj = JSONObject(raw)
                LedgerDesignConfig(
                    preset = LedgerStylePreset.fromId(obj.optString("preset")),
                    cardStyle = LedgerCardStyle.fromId(obj.optString("cardStyle")),
                    rowSpacing = LedgerRowSpacing.fromId(obj.optString("rowSpacing")),
                    amountTone = LedgerAmountTone.fromId(obj.optString("amountTone")),
                    dateStyle = LedgerDateStyle.fromId(obj.optString("dateStyle")),
                    iconSize = LedgerIconSize.fromId(obj.optString("iconSize")),
                    cornerStyle = LedgerCornerStyle.fromId(obj.optString("cornerStyle")),
                    appearanceMode = LedgerAppearanceMode.fromId(obj.optString("appearanceMode")),
                )
            }.getOrDefault(LedgerDesignConfig())
        }

        fun forPreset(preset: LedgerStylePreset): LedgerDesignConfig = when (preset) {
            LedgerStylePreset.CLASSIC_LEDGER -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.DIVIDER,
                rowSpacing = LedgerRowSpacing.NORMAL,
                amountTone = LedgerAmountTone.SEMANTIC,
                dateStyle = LedgerDateStyle.FULL_DATE,
                iconSize = LedgerIconSize.MEDIUM,
                cornerStyle = LedgerCornerStyle.SQUARE,
                appearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
            )
            LedgerStylePreset.MODERN_FINANCE -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.OUTLINED,
                rowSpacing = LedgerRowSpacing.NORMAL,
                amountTone = LedgerAmountTone.SEMANTIC,
                dateStyle = LedgerDateStyle.FULL_DATE,
                iconSize = LedgerIconSize.MEDIUM,
                cornerStyle = LedgerCornerStyle.ROUNDED,
                appearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
            )
            LedgerStylePreset.MINIMAL_WHITE -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.FLAT,
                rowSpacing = LedgerRowSpacing.NORMAL,
                amountTone = LedgerAmountTone.HIGH_CONTRAST,
                dateStyle = LedgerDateStyle.SHORT_DATE,
                iconSize = LedgerIconSize.SMALL,
                cornerStyle = LedgerCornerStyle.ROUNDED,
                appearanceMode = LedgerAppearanceMode.LIGHT,
            )
            LedgerStylePreset.SOFT_BLUE -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.OUTLINED,
                rowSpacing = LedgerRowSpacing.NORMAL,
                amountTone = LedgerAmountTone.PRIMARY_BLUE,
                dateStyle = LedgerDateStyle.FULL_DATE,
                iconSize = LedgerIconSize.MEDIUM,
                cornerStyle = LedgerCornerStyle.ROUNDED,
                appearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
            )
            LedgerStylePreset.PREMIUM_CARD -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.ELEVATED,
                rowSpacing = LedgerRowSpacing.SPACIOUS,
                amountTone = LedgerAmountTone.SEMANTIC,
                dateStyle = LedgerDateStyle.DATE_AND_TIME,
                iconSize = LedgerIconSize.LARGE,
                cornerStyle = LedgerCornerStyle.ROUNDED,
                appearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
            )
            LedgerStylePreset.COMPACT_LIST -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.DIVIDER,
                rowSpacing = LedgerRowSpacing.COMPACT,
                amountTone = LedgerAmountTone.SEMANTIC,
                dateStyle = LedgerDateStyle.SHORT_DATE,
                iconSize = LedgerIconSize.SMALL,
                cornerStyle = LedgerCornerStyle.ROUNDED,
                appearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
            )
            LedgerStylePreset.TABLE_VIEW -> LedgerDesignConfig(
                preset = preset,
                cardStyle = LedgerCardStyle.DIVIDER,
                rowSpacing = LedgerRowSpacing.COMPACT,
                amountTone = LedgerAmountTone.HIGH_CONTRAST,
                dateStyle = LedgerDateStyle.SHORT_DATE,
                iconSize = LedgerIconSize.SMALL,
                cornerStyle = LedgerCornerStyle.SQUARE,
                appearanceMode = LedgerAppearanceMode.FOLLOW_THEME,
            )
        }
    }
}

@Immutable
data class ResolvedLedgerVisuals(
    val isDark: Boolean,
    val canvasColor: Color,
    val cardColor: Color,
    val borderColor: Color,
    val headerBgColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val expenseColor: Color,
    val incomeColor: Color,
    val accentColor: Color,
    val iconContainerColor: Color,
    val cornerRadius: Dp,
    val rowPaddingVertical: Dp,
    val rowGap: Dp,
    val iconBoxSize: Dp,
    val iconSize: Dp,
    val elevation: Dp,
    val isTableView: Boolean,
    val showDividers: Boolean,
)

fun resolveLedgerVisuals(
    config: LedgerDesignConfig,
    fin: FinanceColors,
    primaryColor: Color,
): ResolvedLedgerVisuals {
    val isDark = when (config.appearanceMode) {
        LedgerAppearanceMode.LIGHT -> false
        LedgerAppearanceMode.DARK -> true
        LedgerAppearanceMode.FOLLOW_THEME -> fin.isDark
    }

    val canvasColor = when {
        config.preset == LedgerStylePreset.MINIMAL_WHITE && !isDark -> Color(0xFFFAFBFD)
        config.preset == LedgerStylePreset.SOFT_BLUE && !isDark -> Color(0xFFEAF2FF)
        config.preset == LedgerStylePreset.SOFT_BLUE && isDark -> Color(0xFF0E1B33)
        isDark -> Color(0xFF0C1426)
        else -> fin.bgTop
    }

    val cardColor = when {
        config.preset == LedgerStylePreset.SOFT_BLUE && !isDark -> Color(0xFFF3F8FF)
        config.preset == LedgerStylePreset.SOFT_BLUE && isDark -> Color(0xFF152544)
        config.preset == LedgerStylePreset.MINIMAL_WHITE && !isDark -> Color.White
        config.cardStyle == LedgerCardStyle.FLAT && isDark -> Color(0xFF131F38)
        isDark -> Color(0xFF16223D)
        else -> Color.White
    }

    val borderColor = when {
        config.cardStyle == LedgerCardStyle.FLAT -> Color.Transparent
        config.preset == LedgerStylePreset.SOFT_BLUE && !isDark -> Color(0xFFBFD7FE)
        config.preset == LedgerStylePreset.SOFT_BLUE && isDark -> Color(0xFF28467A)
        isDark -> Color(0xFF26365A)
        else -> Color(0xFFDCE6FA)
    }

    val headerBgColor = when {
        config.preset == LedgerStylePreset.TABLE_VIEW && isDark -> Color(0xFF1D2F54)
        config.preset == LedgerStylePreset.TABLE_VIEW -> Color(0xFFE7EEFF)
        config.preset == LedgerStylePreset.SOFT_BLUE && !isDark -> Color(0xFFDCEBFF)
        isDark -> Color(0xFF1A2948)
        else -> Color(0xFFEEF4FF)
    }

    val textPrimary = ThemeColorUtils.ensureReadableForeground(
        if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
        cardColor,
        4.5
    )
    val textSecondary = if (isDark) Color(0xFF94A3B8) else Color(0xFF5A6B89)

    val safePrimary = ThemeColorUtils.ensureReadableForeground(primaryColor, cardColor, 3.0)
    val expenseColor = when (config.amountTone) {
        LedgerAmountTone.SEMANTIC -> if (isDark) Color(0xFFFF6E76) else Color(0xFFDC2626)
        LedgerAmountTone.PRIMARY_BLUE -> safePrimary
        LedgerAmountTone.HIGH_CONTRAST -> textPrimary
    }
    val incomeColor = when (config.amountTone) {
        LedgerAmountTone.SEMANTIC -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
        LedgerAmountTone.PRIMARY_BLUE -> safePrimary
        LedgerAmountTone.HIGH_CONTRAST -> textPrimary
    }

    return ResolvedLedgerVisuals(
        isDark = isDark,
        canvasColor = canvasColor,
        cardColor = cardColor,
        borderColor = borderColor,
        headerBgColor = headerBgColor,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        expenseColor = expenseColor,
        incomeColor = incomeColor,
        accentColor = safePrimary,
        iconContainerColor = if (isDark) primaryColor.copy(alpha = 0.22f) else primaryColor.copy(alpha = 0.12f),
        cornerRadius = config.cornerStyle.radiusDp.dp,
        rowPaddingVertical = config.rowSpacing.verticalDp.dp,
        rowGap = config.rowSpacing.gapDp.dp,
        iconBoxSize = config.iconSize.boxDp.dp,
        iconSize = config.iconSize.iconDp.dp,
        elevation = if (config.cardStyle == LedgerCardStyle.ELEVATED) 4.dp else 0.dp,
        isTableView = config.preset == LedgerStylePreset.TABLE_VIEW,
        showDividers = config.cardStyle == LedgerCardStyle.DIVIDER || config.preset == LedgerStylePreset.TABLE_VIEW,
    )
}
