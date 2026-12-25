package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.prefs.UserPreferences
import com.example.ui.components.BatvioThemePreviewIcon
import com.example.ui.components.BatvioVectorAppIconTile
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.AppIconContainerStyle
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BatvioAppIcon
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.DashboardLayoutStyle
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ProfileAppearanceConfig
import com.example.ui.theme.ThemeColorUtils
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.TypographyScaleStyle
import com.example.ui.theme.resolveBatvioTheme
import java.util.Locale
import kotlin.math.roundToInt

private enum class AppearanceTab {
    THEMES, LAYOUT, CUSTOM, LEDGER, ICONS
}

private enum class CustomColorRole(val labelEn: String, val labelUr: String) {
    PRIMARY("Primary", "بنیادی"),
    SECONDARY("Secondary", "ثانوی"),
    ACCENT("Accent", "نمایاں"),
    BACKGROUND("Background", "پس منظر"),
    CARD("Card", "کارڈ"),
    TEXT("Text", "متن"),
    NAV("Navigation", "نیویگیشن"),
    BUTTON("Button", "بٹن"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsScreen(
    prefs: UserPreferences,
    isUrdu: Boolean,
    onApplyThemeSelection: (AppThemePreset, ThemeMode, String?) -> Unit,
    onSaveCustomTheme: (CustomThemeConfig) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onSelectCustomTheme: (String) -> Unit,
    onApplyAppIcon: (BatvioAppIcon) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    openLedgerTabInitially: Boolean = false,
    currencyCode: String = "PKR",
    onApplyLedgerDesign: (LedgerDesignConfig) -> Unit = {},
    onResetLedgerDesign: () -> Unit = {},
    profileTitle: String = if (isUrdu) "پرسنل فنانس" else "Personal Finance",
    isBusinessProfile: Boolean = false,
    profileAppearance: ProfileAppearanceConfig = prefs.legacyPersonalAppearance(),
    onUpdateProfileAppearance: (ProfileAppearanceConfig) -> Unit = {},
) {
    BackHandler { onBack() }

    var activeTab by remember(openLedgerTabInitially) {
        mutableStateOf(if (openLedgerTabInitially) AppearanceTab.LEDGER else AppearanceTab.THEMES)
    }
    var draftPreset by remember(profileTitle, profileAppearance.themePreset) {
        mutableStateOf(profileAppearance.themePreset)
    }
    var draftMode by remember(profileTitle, profileAppearance.themeMode) {
        mutableStateOf(profileAppearance.themeMode)
    }
    var draftCustom by remember(profileTitle, profileAppearance.activeCustomTheme) {
        mutableStateOf(profileAppearance.activeCustomTheme ?: CustomThemeConfig())
    }
    var selectedColorRole by remember { mutableStateOf(CustomColorRole.PRIMARY) }
    var draftIcon by remember(prefs.selectedAppIconId) {
        mutableStateOf(BatvioAppIcon.fromId(prefs.selectedAppIconId))
    }

    val previewTokens = remember(draftPreset, draftMode, draftCustom) {
        resolveBatvioTheme(
            preset = draftPreset,
            themeMode = draftMode,
            customConfig = draftCustom,
            systemIsDark = draftMode == ThemeMode.DARK,
        )
    }

    val fin = LocalFinanceColors.current
    val hasPendingThemeChange = draftPreset != profileAppearance.themePreset ||
        draftMode != profileAppearance.themeMode ||
        (draftPreset == AppThemePreset.CUSTOM && draftCustom != profileAppearance.activeCustomTheme)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("appearance_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("appearance_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isUrdu) "واپس" else "Back",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isUrdu) "ظاہری شکل و تھیمز" else "Appearance & Themes",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isUrdu) {
                                "$profileTitle کی ترتیبات الگ محفوظ ہوتی ہیں"
                            } else {
                                "Independent styling for $profileTitle"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Active Profile Scope Banner
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("appearance_profile_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isBusinessProfile) Icons.Filled.Apps else Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUrdu) "موجودہ پروفائل: $profileTitle" else "Customizing: $profileTitle",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = if (isUrdu) {
                                    "تبدیلیاں صرف اسی پروفائل پر لاگو ہوں گی"
                                } else {
                                    "Changes here never affect your other profiles"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Section Tabs
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassPillChip(
                        label = if (isUrdu) "تھیمز (${AppThemePreset.entries.size})" else "Themes (${AppThemePreset.entries.size})",
                        selected = activeTab == AppearanceTab.THEMES,
                        onClick = { activeTab = AppearanceTab.THEMES },
                        modifier = Modifier.testTag("appearance_tab_themes")
                    )
                    GlassPillChip(
                        label = if (isUrdu) "لے آؤٹ و اسٹائل" else "Layout & Style",
                        selected = activeTab == AppearanceTab.LAYOUT,
                        onClick = { activeTab = AppearanceTab.LAYOUT },
                        modifier = Modifier.testTag("appearance_tab_layout")
                    )
                    GlassPillChip(
                        label = if (isUrdu) "کسٹم ڈیزائنر" else "Color Designer",
                        selected = activeTab == AppearanceTab.CUSTOM,
                        onClick = {
                            draftPreset = AppThemePreset.CUSTOM
                            activeTab = AppearanceTab.CUSTOM
                        },
                        modifier = Modifier.testTag("appearance_tab_custom")
                    )
                    GlassPillChip(
                        label = if (isUrdu) "لیجر ڈیزائن" else "Ledger Design",
                        selected = activeTab == AppearanceTab.LEDGER,
                        onClick = { activeTab = AppearanceTab.LEDGER },
                        modifier = Modifier.testTag("appearance_tab_ledger")
                    )
                    GlassPillChip(
                        label = if (isUrdu) "ایپ آئیکن (10)" else "App Icon (10)",
                        selected = activeTab == AppearanceTab.ICONS,
                        onClick = { activeTab = AppearanceTab.ICONS },
                        modifier = Modifier.testTag("appearance_tab_icons")
                    )
                }
            }

            // Mode selector (shown on Themes & Custom tabs)
            if (activeTab == AppearanceTab.THEMES || activeTab == AppearanceTab.CUSTOM) {
                item {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isUrdu) "لائٹ / ڈارک موڈ" else "Display Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                GlassPillChip(
                                    label = if (isUrdu) "سسٹم" else "System",
                                    selected = draftMode == ThemeMode.SYSTEM,
                                    onClick = { draftMode = ThemeMode.SYSTEM },
                                    modifier = Modifier.weight(1f).testTag("appearance_mode_system")
                                )
                                GlassPillChip(
                                    label = if (isUrdu) "لائٹ" else "Light",
                                    selected = draftMode == ThemeMode.LIGHT,
                                    onClick = { draftMode = ThemeMode.LIGHT },
                                    modifier = Modifier.weight(1f).testTag("appearance_mode_light")
                                )
                                GlassPillChip(
                                    label = if (isUrdu) "ڈارک" else "Dark",
                                    selected = draftMode == ThemeMode.DARK,
                                    onClick = { draftMode = ThemeMode.DARK },
                                    modifier = Modifier.weight(1f).testTag("appearance_mode_dark")
                                )
                            }
                        }
                    }
                }

                // Live Preview Card
                item {
                    LiveThemePreviewCard(
                        previewTitle = if (draftPreset == AppThemePreset.CUSTOM) {
                            draftCustom.name.ifBlank { "Custom Theme" }
                        } else {
                            if (isUrdu) draftPreset.labelUr else draftPreset.labelEn
                        },
                        isUrdu = isUrdu,
                        tokens = previewTokens,
                        onApply = {
                            if (draftPreset == AppThemePreset.CUSTOM) {
                                onSaveCustomTheme(draftCustom)
                            }
                            onApplyThemeSelection(draftPreset, draftMode, if (draftPreset == AppThemePreset.CUSTOM) draftCustom.id else null)
                        },
                        onCancel = {
                            draftPreset = profileAppearance.themePreset
                            draftMode = profileAppearance.themeMode
                            draftCustom = profileAppearance.activeCustomTheme ?: CustomThemeConfig()
                        },
                        onReset = {
                            draftPreset = AppThemePreset.CLASSIC_BLUE
                            draftMode = ThemeMode.SYSTEM
                            draftCustom = CustomThemeConfig()
                            onApplyThemeSelection(AppThemePreset.CLASSIC_BLUE, ThemeMode.SYSTEM, null)
                        },
                        hasPendingChanges = hasPendingThemeChange,
                    )
                }
            }

            when (activeTab) {
                AppearanceTab.THEMES -> {
                    val featured = AppThemePreset.featuredPresets
                    val morePresets = AppThemePreset.entries.filterNot { it in featured }

                    item {
                        GlassCard(cornerRadius = 22.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = if (isUrdu) "اہم تھیمز" else "Featured Themes",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    maxItemsInEachRow = 2
                                ) {
                                    featured.forEach { preset ->
                                        val selected = draftPreset == preset
                                        ThemePresetCardTile(
                                            preset = preset,
                                            selected = selected,
                                            isUrdu = isUrdu,
                                            customTheme = draftCustom,
                                            onClick = {
                                                draftPreset = preset
                                                if (preset.prefersDark && draftMode == ThemeMode.LIGHT) {
                                                    draftMode = ThemeMode.DARK
                                                } else if (!preset.prefersDark && draftMode == ThemeMode.DARK && preset == AppThemePreset.MODERN_LIGHT) {
                                                    draftMode = ThemeMode.LIGHT
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        GlassCard(cornerRadius = 22.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = if (isUrdu) "مزید تھیم کلیکشن" else "More Themes",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    maxItemsInEachRow = 2
                                ) {
                                    morePresets.forEach { preset ->
                                        val selected = draftPreset == preset
                                        ThemePresetCardTile(
                                            preset = preset,
                                            selected = selected,
                                            isUrdu = isUrdu,
                                            customTheme = draftCustom,
                                            onClick = {
                                                draftPreset = preset
                                                if (preset.prefersDark && draftMode == ThemeMode.LIGHT) {
                                                    draftMode = ThemeMode.DARK
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Saved custom themes quick switcher
                    if (profileAppearance.customThemes.isNotEmpty()) {
                        item {
                            GlassCard(cornerRadius = 22.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = if (isUrdu) "محفوظ شدہ کسٹم تھیمز" else "Saved Custom Themes",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    profileAppearance.customThemes.forEach { cfg ->
                                        val isActive = profileAppearance.themePreset == AppThemePreset.CUSTOM &&
                                            profileAppearance.activeCustomThemeId == cfg.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else fin.glassSurfaceSecondary)
                                                .clickable {
                                                    draftCustom = cfg
                                                    draftPreset = AppThemePreset.CUSTOM
                                                    onSelectCustomTheme(cfg.id)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(
                                                                ThemeColorUtils.parseHexColor(cfg.primaryHex),
                                                                ThemeColorUtils.parseHexColor(cfg.secondaryHex)
                                                            )
                                                        )
                                                    )
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(cfg.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${cfg.primaryHex} • ${if (cfg.isDark) "Dark" else "Light"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (isActive) {
                                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            }
                                            IconButton(
                                                onClick = { onDeleteCustomTheme(cfg.id) },
                                                modifier = Modifier.testTag("delete_custom_theme_${cfg.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = if (isUrdu) "حذف کریں" else "Delete",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AppearanceTab.LAYOUT -> {
                    item {
                        ProfileLayoutStyleSection(
                            profileTitle = profileTitle,
                            appearance = profileAppearance,
                            isUrdu = isUrdu,
                            onUpdate = onUpdateProfileAppearance,
                        )
                    }
                }

                AppearanceTab.CUSTOM -> {
                    item {
                        CustomThemeDesignerCard(
                            config = draftCustom,
                            selectedRole = selectedColorRole,
                            isUrdu = isUrdu,
                            onRoleSelect = { selectedColorRole = it },
                            onConfigChange = {
                                draftCustom = it
                                draftPreset = AppThemePreset.CUSTOM
                            },
                            onSave = {
                                val toSave = draftCustom.copy(
                                    id = draftCustom.id.ifBlank { "custom_${System.currentTimeMillis()}" },
                                    name = draftCustom.name.trim().ifBlank { "My Custom Theme" }
                                )
                                draftCustom = toSave
                                draftPreset = AppThemePreset.CUSTOM
                                onSaveCustomTheme(toSave)
                            },
                            onSaveAsNew = {
                                val newCfg = draftCustom.copy(
                                    id = "custom_${System.currentTimeMillis()}",
                                    name = draftCustom.name.trim().ifBlank { "Custom Theme ${profileAppearance.customThemes.size + 1}" }
                                )
                                draftCustom = newCfg
                                draftPreset = AppThemePreset.CUSTOM
                                onSaveCustomTheme(newCfg)
                            },
                            onResetDefault = {
                                draftCustom = CustomThemeConfig()
                                draftPreset = AppThemePreset.CLASSIC_BLUE
                            }
                        )
                    }
                }

                AppearanceTab.ICONS -> {
                    item {
                        AppIconPickerSection(
                            selectedIcon = draftIcon,
                            appliedIconId = prefs.selectedAppIconId,
                            isUrdu = isUrdu,
                            onSelectPreview = { draftIcon = it },
                            onApplyIcon = { onApplyAppIcon(draftIcon) },
                            onRestoreDefault = {
                                draftIcon = BatvioAppIcon.CLASSIC_B
                                onApplyAppIcon(BatvioAppIcon.CLASSIC_B)
                            }
                        )
                    }
                }
                AppearanceTab.LEDGER -> {
                    item {
                        LedgerDesignCustomizationCard(
                            savedConfig = profileAppearance.ledgerDesign,
                            currencyCode = currencyCode,
                            isUrdu = isUrdu,
                            onApply = onApplyLedgerDesign,
                            onReset = onResetLedgerDesign
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveThemePreviewCard(
    previewTitle: String,
    isUrdu: Boolean,
    tokens: com.example.ui.theme.ResolvedThemeTokens,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    onReset: () -> Unit,
    hasPendingChanges: Boolean,
) {
    val fc = tokens.financeColors
    val cs = tokens.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = fc.bgTop,
        border = BorderStroke(1.dp, cs.outline),
        modifier = Modifier.fillMaxWidth().testTag("appearance_live_preview")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${if (isUrdu) "لائیو پری ویو" else "Live Preview"} • $previewTitle",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onBackground,
                )
                Text(
                    text = if (tokens.isDark) "Dark" else "Light",
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Mini Dashboard Hero Balance Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(fc.heroStart, fc.heroEnd)))
                    .padding(14.dp)
            ) {
                Column {
                    Text(
                        text = "BATVIO • ${if (isUrdu) "کل بیلنس" else "Total Balance"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(
                        text = "PKR 248,500",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            // Mini Income & Expense cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = fc.glassSurface,
                    border = BorderStroke(1.dp, fc.glassBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = null, tint = fc.income, modifier = Modifier.size(16.dp))
                        Column {
                            Text(if (isUrdu) "آمدنی" else "Income", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text("PKR 85,000", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = fc.glassSurface,
                    border = BorderStroke(1.dp, fc.glassBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = null, tint = fc.expense, modifier = Modifier.size(16.dp))
                        Column {
                            Text(if (isUrdu) "خرچ" else "Expense", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text("PKR 32,400", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.onSurface)
                        }
                    }
                }
            }

            // Mini Transaction Row
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = fc.glassSurface,
                border = BorderStroke(1.dp, fc.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(if (isUrdu) "راشن / کریانہ" else "Grocery Market", style = MaterialTheme.typography.labelLarge, color = cs.onSurface)
                        Text(if (isUrdu) "کیش اکاؤنٹ" else "Cash Account • Today", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    Text("- PKR 4,200", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = fc.expense)
                }
            }

            // Mini Nav Bar Preview
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = fc.navSurface,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Home, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Icon(Icons.Outlined.BarChart, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Icon(Icons.Filled.Settings, contentDescription = null, tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }

            // Apply / Cancel / Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onApply,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = fc.buttonColor,
                        contentColor = ThemeColorUtils.bestOnColor(fc.buttonColor)
                    ),
                    modifier = Modifier.weight(1.3f).heightIn(min = 48.dp).testTag("appearance_apply_theme_button")
                ) {
                    Text(if (isUrdu) "لاگو کریں" else if (hasPendingChanges) "Apply Theme" else "Applied")
                }
                OutlinedButton(
                    onClick = onCancel,
                    enabled = hasPendingChanges,
                    modifier = Modifier.weight(0.9f).heightIn(min = 48.dp).testTag("appearance_cancel_theme_button")
                ) {
                    Text(if (isUrdu) "منسوخ" else "Cancel", color = cs.onSurface)
                }
                IconButton(
                    onClick = onReset,
                    modifier = Modifier.testTag("appearance_reset_theme_button")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = if (isUrdu) "ری سیٹ" else "Reset", tint = cs.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomThemeDesignerCard(
    config: CustomThemeConfig,
    selectedRole: CustomColorRole,
    isUrdu: Boolean,
    onRoleSelect: (CustomColorRole) -> Unit,
    onConfigChange: (CustomThemeConfig) -> Unit,
    onSave: () -> Unit,
    onSaveAsNew: () -> Unit,
    onResetDefault: () -> Unit,
) {
    val currentHex = when (selectedRole) {
        CustomColorRole.PRIMARY -> config.primaryHex
        CustomColorRole.SECONDARY -> config.secondaryHex
        CustomColorRole.ACCENT -> config.accentHex
        CustomColorRole.BACKGROUND -> config.backgroundHex
        CustomColorRole.CARD -> config.cardHex
        CustomColorRole.TEXT -> config.textHex
        CustomColorRole.NAV -> config.navHex
        CustomColorRole.BUTTON -> config.buttonHex
    }

    fun updateRole(newHex: String) {
        val norm = ThemeColorUtils.normalizeHex(newHex, currentHex)
        onConfigChange(
            when (selectedRole) {
                CustomColorRole.PRIMARY -> config.copy(primaryHex = norm)
                CustomColorRole.SECONDARY -> config.copy(secondaryHex = norm)
                CustomColorRole.ACCENT -> config.copy(accentHex = norm)
                CustomColorRole.BACKGROUND -> config.copy(backgroundHex = norm)
                CustomColorRole.CARD -> config.copy(cardHex = norm)
                CustomColorRole.TEXT -> config.copy(textHex = norm)
                CustomColorRole.NAV -> config.copy(navHex = norm)
                CustomColorRole.BUTTON -> config.copy(buttonHex = norm)
            }
        )
    }

    var hexDraft by remember(selectedRole, currentHex) { mutableStateOf(currentHex) }
    val currentColor = ThemeColorUtils.parseHexColor(currentHex)
    val contrastTextVsBg = ThemeColorUtils.contrastRatio(
        ThemeColorUtils.parseHexColor(config.textHex),
        ThemeColorUtils.parseHexColor(config.backgroundHex)
    )
    val contrastTextVsCard = ThemeColorUtils.contrastRatio(
        ThemeColorUtils.parseHexColor(config.textHex),
        ThemeColorUtils.parseHexColor(config.cardHex)
    )
    val minContrast = minOf(contrastTextVsBg, contrastTextVsCard)
    val contrastOk = minContrast >= 4.5

    GlassCard(cornerRadius = 22.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.ColorLens, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (isUrdu) "کسٹم کلر ڈیزائنر" else "Custom Color Designer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedTextField(
                value = config.name,
                onValueChange = { onConfigChange(config.copy(name = it)) },
                label = { Text(if (isUrdu) "تھیم کا نام" else "Theme Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("custom_theme_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (isUrdu) "ڈارک بیس اسٹائل" else "Dark base style", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = config.isDark,
                    onCheckedChange = { dark ->
                        onConfigChange(
                            config.copy(
                                isDark = dark,
                                backgroundHex = if (dark) "#0A1022" else "#EDF1FC",
                                cardHex = if (dark) "#15203E" else "#FFFFFF",
                                textHex = if (dark) "#F1F5FF" else "#101A36",
                                navHex = if (dark) "#111A33" else "#F7F9FF",
                            )
                        )
                    }
                )
            }

            // Contrast badge
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (contrastOk) LocalFinanceColors.current.incomeContainer else LocalFinanceColors.current.warningContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (contrastOk) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                        tint = if (contrastOk) LocalFinanceColors.current.income else LocalFinanceColors.current.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (contrastOk) {
                            "Contrast OK (${String.format(Locale.US, "%.1f", minContrast)}:1 WCAG AA)"
                        } else {
                            "Low contrast (${String.format(Locale.US, "%.1f", minContrast)}:1) — auto-adjusted for readability on apply"
                        },
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            // Role selector chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CustomColorRole.entries.forEach { role ->
                    val roleHex = when (role) {
                        CustomColorRole.PRIMARY -> config.primaryHex
                        CustomColorRole.SECONDARY -> config.secondaryHex
                        CustomColorRole.ACCENT -> config.accentHex
                        CustomColorRole.BACKGROUND -> config.backgroundHex
                        CustomColorRole.CARD -> config.cardHex
                        CustomColorRole.TEXT -> config.textHex
                        CustomColorRole.NAV -> config.navHex
                        CustomColorRole.BUTTON -> config.buttonHex
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selectedRole == role) MaterialTheme.colorScheme.primaryContainer else LocalFinanceColors.current.glassSurfaceSecondary,
                        border = BorderStroke(
                            if (selectedRole == role) 1.5.dp else 1.dp,
                            if (selectedRole == role) MaterialTheme.colorScheme.primary else LocalFinanceColors.current.glassBorder
                        ),
                        modifier = Modifier
                            .clickable { onRoleSelect(role) }
                            .testTag("custom_role_${role.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(ThemeColorUtils.parseHexColor(roleHex))
                                    .border(0.5.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                            )
                            Text(
                                text = if (isUrdu) role.labelUr else role.labelEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selectedRole == role) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // HEX input
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(currentColor)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                )
                OutlinedTextField(
                    value = hexDraft,
                    onValueChange = { raw ->
                        hexDraft = raw.uppercase(Locale.US).take(7)
                        if (ThemeColorUtils.isValidHex(hexDraft)) {
                            updateRole(hexDraft)
                        }
                    },
                    label = { Text("${if (isUrdu) selectedRole.labelUr else selectedRole.labelEn} HEX") },
                    placeholder = { Text("#2468F5") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("custom_hex_input")
                )
            }

            // RGB visual sliders
            val r = (currentColor.red * 255f).roundToInt()
            val g = (currentColor.green * 255f).roundToInt()
            val b = (currentColor.blue * 255f).roundToInt()

            RgbSliderRow("R", r, Color(0xFFE11D48)) { nr ->
                updateRole(ThemeColorUtils.toHexString(Color(nr / 255f, g / 255f, b / 255f)))
            }
            RgbSliderRow("G", g, Color(0xFF10A878)) { ng ->
                updateRole(ThemeColorUtils.toHexString(Color(r / 255f, ng / 255f, b / 255f)))
            }
            RgbSliderRow("B", b, Color(0xFF2563EB)) { nb ->
                updateRole(ThemeColorUtils.toHexString(Color(r / 255f, g / 255f, nb / 255f)))
            }

            // Preset swatches
            Text(if (isUrdu) "پری سیٹ رنگ" else "Preset Swatches", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeColorUtils.presetSwatches.forEach { swatch ->
                    val isPicked = swatch.equals(currentHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(ThemeColorUtils.parseHexColor(swatch))
                            .border(
                                width = if (isPicked) 2.5.dp else 1.dp,
                                color = if (isPicked) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable {
                                hexDraft = swatch
                                updateRole(swatch)
                            }
                    )
                }
            }

            // Save / Save as New / Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSave,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_custom_theme_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isUrdu) "محفوظ و لاگو" else "Save & Apply")
                }
                OutlinedButton(
                    onClick = onSaveAsNew,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("save_new_custom_theme_button")
                ) {
                    Text(if (isUrdu) "نئی کاپی" else "+ Copy")
                }
            }
            TextButton(onClick = onResetDefault, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (isUrdu) "ڈیفالٹ پر واپس" else "Reset to Default")
            }
        }
    }
}

@Composable
private fun RgbSliderRow(
    label: String,
    value: Int,
    tint: Color,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, fontWeight = FontWeight.Bold, color = tint, modifier = Modifier.width(18.dp))
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = tint, activeTrackColor = tint),
            modifier = Modifier.weight(1f)
        )
        Text(value.toString(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(28.dp), textAlign = TextAlign.End)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppIconPickerSection(
    selectedIcon: BatvioAppIcon,
    appliedIconId: String,
    isUrdu: Boolean,
    onSelectPreview: (BatvioAppIcon) -> Unit,
    onApplyIcon: () -> Unit,
    onRestoreDefault: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Large Icon Preview Card
        GlassCard(cornerRadius = 22.dp) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BatvioIconPreviewTile(icon = selectedIcon, sizeDp = 76)
                Text(
                    text = if (isUrdu) selectedIcon.labelUr else selectedIcon.labelEn,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (selectedIcon.id == appliedIconId) {
                        if (isUrdu) "یہ آئیکن اس وقت فعال ہے" else "Currently active launcher icon"
                    } else {
                        if (isUrdu) "پری ویو — لاگو کرنے کے لیے نیچے بٹن دبائیں" else "Preview — tap Apply Icon to update home screen"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onApplyIcon,
                        enabled = selectedIcon.id != appliedIconId,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("apply_app_icon_button")
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isUrdu) "آئیکن لاگو کریں" else "Apply Icon")
                    }
                    OutlinedButton(
                        onClick = onRestoreDefault,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("restore_default_icon_button")
                    ) {
                        Text(if (isUrdu) "ڈیفالٹ" else "Default")
                    }
                }
                Text(
                    text = if (isUrdu) {
                        "نوٹ: اینڈرائیڈ لانچر کے لحاظ سے ہوم اسکرین آئیکن اپ ڈیٹ ہونے میں چند سیکنڈ لگ سکتے ہیں۔"
                    } else {
                        "Uses native Android activity-alias switching. Some launchers take a few seconds to refresh the home screen icon."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Grid of 10 icons
        GlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "BATVIO آئیکن کلیکشن (10)" else "BATVIO Icon Collection (10)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 2
                ) {
                    BatvioAppIcon.entries.forEach { icon ->
                        val isSelected = selectedIcon == icon
                        val isActive = appliedIconId == icon.id
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else fin.glassSurfaceSecondary,
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else fin.glassBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectPreview(icon) }
                                .testTag("app_icon_option_${icon.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BatvioIconPreviewTile(icon = icon, sizeDp = 44)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isUrdu) icon.labelUr else icon.labelEn,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isActive) {
                                        Text(
                                            text = if (isUrdu) "فعال" else "Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatvioIconPreviewTile(
    icon: BatvioAppIcon,
    sizeDp: Int,
) {
    BatvioVectorAppIconTile(icon = icon, sizeDp = sizeDp)
}

@Composable
private fun ThemePresetCardTile(
    preset: AppThemePreset,
    selected: Boolean,
    isUrdu: Boolean,
    customTheme: CustomThemeConfig,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else fin.glassSurfaceSecondary,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else fin.glassBorder
        ),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("theme_preset_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                BatvioThemePreviewIcon(
                    preset = preset,
                    sizeDp = 48.dp,
                    customTheme = if (preset == AppThemePreset.CUSTOM) customTheme else null
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isUrdu) preset.labelUr else preset.labelEn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (preset.prefersDark) {
                        if (isUrdu) "ڈارک پیلیٹ" else "Dark palette"
                    } else if (preset == AppThemePreset.CUSTOM) {
                        if (isUrdu) "حسب منشا رنگ" else "Custom colors"
                    } else {
                        if (isUrdu) "لائٹ پیلیٹ" else "Light palette"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileLayoutStyleSection(
    profileTitle: String,
    appearance: ProfileAppearanceConfig,
    isUrdu: Boolean,
    onUpdate: (ProfileAppearanceConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "ڈیش بورڈ لے آؤٹ" else "Dashboard Layout",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isUrdu) "$profileTitle کے ڈیش بورڈ کی ساخت منتخب کریں" else "Choose spacing and density for $profileTitle",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardLayoutStyle.entries.forEach { layout ->
                        val selected = appearance.dashboardLayout == layout
                        GlassPillChip(
                            label = if (isUrdu) layout.labelUr else layout.labelEn,
                            selected = selected,
                            onClick = { onUpdate(appearance.copy(dashboardLayout = layout)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("layout_style_${layout.id}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isUrdu) "کمپیکٹ کارڈز" else "Compact Cards",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (isUrdu) "زیادہ معلومات ایک نظر میں دیکھیں" else "Reduce vertical padding inside cards",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = appearance.compactCards,
                        onCheckedChange = { onUpdate(appearance.copy(compactCards = it)) },
                        modifier = Modifier.testTag("layout_compact_cards_switch")
                    )
                }
            }
        }

        GlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "ٹائپوگرافی اسٹائل" else "Typography Style",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TypographyScaleStyle.entries.forEach { style ->
                        GlassPillChip(
                            label = if (isUrdu) style.labelUr else style.labelEn,
                            selected = appearance.typographyStyle == style,
                            onClick = { onUpdate(appearance.copy(typographyStyle = style)) },
                            modifier = Modifier.testTag("typography_style_${style.id}")
                        )
                    }
                }
            }
        }

        GlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "آئیکن کنٹینر اسٹائل" else "Icon Style",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppIconContainerStyle.entries.forEach { style ->
                        GlassPillChip(
                            label = if (isUrdu) style.labelUr else style.labelEn,
                            selected = appearance.iconStyle == style,
                            onClick = { onUpdate(appearance.copy(iconStyle = style)) },
                            modifier = Modifier.testTag("icon_style_${style.id}")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = appearance.iconStyle.containerShape(14),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Surface(
                        shape = appearance.iconStyle.containerShape(14),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isUrdu) "لائیو آئیکن جھلک" else "Live icon preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

