package com.example.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.example.R

enum class BatvioAppIcon(
    val id: String,
    val labelEn: String,
    val labelUr: String,
    val aliasClassName: String,
    @DrawableRes val previewRes: Int?,
    val previewBgHex: String,
    val previewFgHex: String,
    val previewAccentHex: String,
    val isDefault: Boolean = false,
) {
    CLASSIC_B(
        id = "classic_b",
        labelEn = "Classic B",
        labelUr = "کلاسک B",
        aliasClassName = "com.example.LauncherClassicB",
        previewRes = R.drawable.batvio_logo_icon_1798033758691,
        previewBgHex = "#1452D8",
        previewFgHex = "#FFFFFF",
        previewAccentHex = "#7DD3FC",
        isDefault = true,
    ),
    GRADIENT_B(
        id = "gradient_b",
        labelEn = "Gradient B",
        labelUr = "گریڈیئنٹ B",
        aliasClassName = "com.example.LauncherGradientB",
        previewRes = null,
        previewBgHex = "#2468F5",
        previewFgHex = "#FFFFFF",
        previewAccentHex = "#38BDF8",
    ),
    MINIMAL_B(
        id = "minimal_b",
        labelEn = "Minimal B",
        labelUr = "منیمل B",
        aliasClassName = "com.example.LauncherMinimalB",
        previewRes = null,
        previewBgHex = "#F4F7FF",
        previewFgHex = "#1452D8",
        previewAccentHex = "#2468F5",
    ),
    BLUE_FINANCE(
        id = "blue_finance",
        labelEn = "Blue Finance Symbol",
        labelUr = "بلیو فنانس سمبل",
        aliasClassName = "com.example.LauncherBlueFinance",
        previewRes = null,
        previewBgHex = "#1D4ED8",
        previewFgHex = "#FFFFFF",
        previewAccentHex = "#38BDF8",
    ),
    DIGITAL_LEDGER(
        id = "digital_ledger",
        labelEn = "Digital Ledger",
        labelUr = "ڈیجیٹل لیجر",
        aliasClassName = "com.example.LauncherDigitalLedger",
        previewRes = null,
        previewBgHex = "#0369A1",
        previewFgHex = "#FFFFFF",
        previewAccentHex = "#38BDF8",
    ),
    PREMIUM_BLUE(
        id = "premium_blue",
        labelEn = "Premium Blue",
        labelUr = "پریمیم بلیو",
        aliasClassName = "com.example.LauncherPremiumBlue",
        previewRes = null,
        previewBgHex = "#0E266B",
        previewFgHex = "#F8FAFC",
        previewAccentHex = "#F59E0B",
    ),
    WHITE_BLUE(
        id = "white_blue",
        labelEn = "White and Blue",
        labelUr = "سفید اور نیلا",
        aliasClassName = "com.example.LauncherWhiteBlue",
        previewRes = R.drawable.img_batvio_logo_white_1798033759177,
        previewBgHex = "#FFFFFF",
        previewFgHex = "#1452D8",
        previewAccentHex = "#4D88FF",
    ),
    DARK_PREMIUM(
        id = "dark_premium",
        labelEn = "Dark Premium",
        labelUr = "ڈارک پریمیم",
        aliasClassName = "com.example.LauncherDarkPremium",
        previewRes = null,
        previewBgHex = "#0B1120",
        previewFgHex = "#38BDF8",
        previewAccentHex = "#E2E8F0",
    ),
    GEOMETRIC_B(
        id = "geometric_b",
        labelEn = "Geometric B",
        labelUr = "جیومیٹرک B",
        aliasClassName = "com.example.LauncherGeometricB",
        previewRes = null,
        previewBgHex = "#0F766E",
        previewFgHex = "#FFFFFF",
        previewAccentHex = "#5EEAD4",
    ),
    MODERN_ABSTRACT_B(
        id = "modern_abstract_b",
        labelEn = "Modern Abstract B",
        labelUr = "ماڈرن ایبسٹریکٹ B",
        aliasClassName = "com.example.LauncherModernAbstractB",
        previewRes = null,
        previewBgHex = "#4F46E5",
        previewFgHex = "#FFFFFF",
        previewAccentHex = "#0EA5E9",
    );

    companion object {
        fun fromId(id: String?): BatvioAppIcon =
            entries.firstOrNull { it.id == id } ?: CLASSIC_B
    }
}

object AppIconManager {
    /**
     * Switches the active native Android launcher <activity-alias>.
     * Strictly keeps exactly one launcher alias enabled at a time.
     * Note: Uses context.packageName (applicationId) paired with the manifest-expanded
     * alias class name (namespace com.example.*).
     */
    fun applyLauncherIcon(context: Context, target: BatvioAppIcon): Boolean {
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            // Enable the desired alias first so the app is never left with zero launcher entries
            pm.setComponentEnabledSetting(
                ComponentName(pkg, target.aliasClassName),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
            // Disable all other aliases
            BatvioAppIcon.entries.forEach { option ->
                if (option != target) {
                    pm.setComponentEnabledSetting(
                        ComponentName(pkg, option.aliasClassName),
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            true
        }.getOrDefault(false)
    }

    fun getCurrentlyEnabledIcon(context: Context): BatvioAppIcon {
        val pm = context.packageManager
        val pkg = context.packageName
        for (option in BatvioAppIcon.entries) {
            val state = runCatching {
                pm.getComponentEnabledSetting(ComponentName(pkg, option.aliasClassName))
            }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return option
            }
        }
        return BatvioAppIcon.CLASSIC_B
    }
}
