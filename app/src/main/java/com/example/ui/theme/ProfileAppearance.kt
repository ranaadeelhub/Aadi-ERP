package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import org.json.JSONObject

enum class DashboardLayoutStyle(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val descEn: String,
    val descUr: String,
) {
    STANDARD(
        id = "standard",
        labelEn = "Standard",
        labelUr = "معیاری",
        descEn = "Balanced cards and comfortable spacing",
        descUr = "متوازن کارڈز اور کشادہ ترتیب",
    ),
    COMPACT(
        id = "compact",
        labelEn = "Compact",
        labelUr = "کمپیکٹ",
        descEn = "Tighter spacing to view more at once",
        descUr = "کم جگہ میں زیادہ معلومات",
    );

    companion object {
        fun fromId(id: String?): DashboardLayoutStyle =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class TypographyScaleStyle(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val scaleFactor: Float,
    val boldHeaders: Boolean = false,
) {
    COMPACT("compact", "Compact", "چھوٹا", 0.92f, false),
    STANDARD("standard", "Standard", "معیاری", 1.0f, false),
    LARGE("large", "Large", "بڑا", 1.09f, false),
    BOLD("bold", "Crisp Bold", "واضح بولڈ", 1.02f, true);

    companion object {
        fun fromId(id: String?): TypographyScaleStyle =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

enum class AppIconContainerStyle(
    val id: String,
    val labelEn: String,
    val labelUr: String,
) {
    ROUNDED_SQUARE("rounded_square", "Rounded Square", "گول چوکور"),
    CIRCLE("circle", "Circular", "گول دائرہ"),
    MINIMAL("minimal", "Minimal", "سادہ");

    fun containerShape(cornerDp: Int = 14): Shape = when (this) {
        ROUNDED_SQUARE -> RoundedCornerShape(cornerDp.dp)
        CIRCLE -> CircleShape
        MINIMAL -> RoundedCornerShape((cornerDp / 2).coerceAtLeast(6).dp)
    }

    companion object {
        fun fromId(id: String?): AppIconContainerStyle =
            entries.firstOrNull { it.id == id } ?: ROUNDED_SQUARE
    }
}

object ProfileAppearanceKeys {
    const val PERSONAL = "personal"

    fun business(businessId: Long): String = "business_$businessId"
}

@Immutable
data class ProfileAppearanceConfig(
    val themePreset: AppThemePreset = AppThemePreset.CLASSIC_BLUE,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val customThemes: List<CustomThemeConfig> = emptyList(),
    val activeCustomThemeId: String? = null,
    val ledgerDesign: LedgerDesignConfig = LedgerDesignConfig(),
    val dashboardLayout: DashboardLayoutStyle = DashboardLayoutStyle.STANDARD,
    val typographyStyle: TypographyScaleStyle = TypographyScaleStyle.STANDARD,
    val iconStyle: AppIconContainerStyle = AppIconContainerStyle.ROUNDED_SQUARE,
    val compactCards: Boolean = false,
    val hideBalances: Boolean = false,
) {
    val activeCustomTheme: CustomThemeConfig?
        get() = customThemes.firstOrNull { it.id == activeCustomThemeId } ?: customThemes.firstOrNull()

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("themePreset", themePreset.id)
        put("themeMode", themeMode.name)
        put("customThemesJson", CustomThemeConfig.serializeList(customThemes))
        if (activeCustomThemeId != null) {
            put("activeCustomThemeId", activeCustomThemeId)
        }
        put("ledgerDesignJson", ledgerDesign.toJson())
        put("dashboardLayout", dashboardLayout.id)
        put("typographyStyle", typographyStyle.id)
        put("iconStyle", iconStyle.id)
        put("compactCards", compactCards)
        put("hideBalances", hideBalances)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): ProfileAppearanceConfig {
            val activeId = obj.optString("activeCustomThemeId", "").takeIf { it.isNotBlank() }
            return ProfileAppearanceConfig(
                themePreset = AppThemePreset.fromId(obj.optString("themePreset")),
                themeMode = runCatching {
                    ThemeMode.valueOf(obj.optString("themeMode", ThemeMode.SYSTEM.name))
                }.getOrDefault(ThemeMode.SYSTEM),
                customThemes = CustomThemeConfig.deserializeList(obj.optString("customThemesJson")),
                activeCustomThemeId = activeId,
                ledgerDesign = LedgerDesignConfig.fromJson(obj.optString("ledgerDesignJson")),
                dashboardLayout = DashboardLayoutStyle.fromId(obj.optString("dashboardLayout")),
                typographyStyle = TypographyScaleStyle.fromId(obj.optString("typographyStyle")),
                iconStyle = AppIconContainerStyle.fromId(obj.optString("iconStyle")),
                compactCards = obj.optBoolean("compactCards", false),
                hideBalances = obj.optBoolean("hideBalances", false),
            )
        }

        fun serializeMap(map: Map<String, ProfileAppearanceConfig>): String {
            val root = JSONObject()
            map.forEach { (key, value) ->
                root.put(key, value.toJsonObject())
            }
            return root.toString()
        }

        fun deserializeMap(raw: String?): Map<String, ProfileAppearanceConfig> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(raw)
                val out = linkedMapOf<String, ProfileAppearanceConfig>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    out[key] = fromJsonObject(obj)
                }
                out
            }.getOrDefault(emptyMap())
        }
    }
}

val LocalProfileAppearance = compositionLocalOf { ProfileAppearanceConfig() }
