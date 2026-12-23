package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.LedgerAmountTone
import com.example.ui.theme.LedgerAppearanceMode
import com.example.ui.theme.LedgerCardStyle
import com.example.ui.theme.LedgerCornerStyle
import com.example.ui.theme.LedgerDateStyle
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.LedgerIconSize
import com.example.ui.theme.LedgerRowSpacing
import com.example.ui.theme.LedgerStylePreset
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.resolveLedgerVisuals

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerDesignCustomizationCard(
    savedConfig: LedgerDesignConfig,
    currencyCode: String,
    isUrdu: Boolean,
    onApply: (LedgerDesignConfig) -> Unit,
    onReset: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    var draft by remember(savedConfig) { mutableStateOf(savedConfig) }
    val previewVisuals = remember(draft, fin) {
        resolveLedgerVisuals(draft, fin, fin.deepBlue)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 7 Professional Ledger Style Presets
        GlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isUrdu) "لیجر ڈیزائن اسٹائل (7)" else "Ledger Design Styles (7)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isUrdu) {
                        "یہ سیٹنگ صرف کیٹیگری لیجرز کی ظاہری شکل بدلتی ہے، مالی ریکارڈ محفوظ رہتا ہے۔"
                    } else {
                        "Personalize how category ledgers look without modifying any financial data."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                LedgerStylePreset.entries.forEach { preset ->
                    val selected = draft.preset == preset
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else fin.glassSurfaceSecondary,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else fin.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { draft = LedgerDesignConfig.forPreset(preset) }
                            .testTag("ledger_preset_${preset.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isUrdu) preset.labelUr else preset.labelEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isUrdu) preset.descUr else preset.descEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = if (isUrdu) "منتخب" else "Selected",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fine-Grained Customization Options
        GlassCard(cornerRadius = 22.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "مزید کسٹمائزیشن" else "Customization Options",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OptionSelectorRow(
                    title = if (isUrdu) "لیجر موڈ (لائٹ / ڈارک)" else "Ledger Appearance",
                    options = LedgerAppearanceMode.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.appearanceMode == it) },
                    onSelect = { idx -> draft = draft.copy(appearanceMode = LedgerAppearanceMode.entries[idx]) }
                )
                OptionSelectorRow(
                    title = if (isUrdu) "کارڈ اسٹائل" else "Card Style",
                    options = LedgerCardStyle.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.cardStyle == it) },
                    onSelect = { idx -> draft = draft.copy(cardStyle = LedgerCardStyle.entries[idx]) }
                )
                OptionSelectorRow(
                    title = if (isUrdu) "قطار کا فاصلہ" else "Row Spacing",
                    options = LedgerRowSpacing.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.rowSpacing == it) },
                    onSelect = { idx -> draft = draft.copy(rowSpacing = LedgerRowSpacing.entries[idx]) }
                )
                OptionSelectorRow(
                    title = if (isUrdu) "رقم کا رنگ" else "Amount Color",
                    options = LedgerAmountTone.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.amountTone == it) },
                    onSelect = { idx -> draft = draft.copy(amountTone = LedgerAmountTone.entries[idx]) }
                )
                OptionSelectorRow(
                    title = if (isUrdu) "تاریخ کا انداز" else "Date Style",
                    options = LedgerDateStyle.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.dateStyle == it) },
                    onSelect = { idx -> draft = draft.copy(dateStyle = LedgerDateStyle.entries[idx]) }
                )
                OptionSelectorRow(
                    title = if (isUrdu) "کیٹیگری آئیکن سائز" else "Category Icon Size",
                    options = LedgerIconSize.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.iconSize == it) },
                    onSelect = { idx -> draft = draft.copy(iconSize = LedgerIconSize.entries[idx]) }
                )
                OptionSelectorRow(
                    title = if (isUrdu) "کونوں کا انداز" else "Corner Style",
                    options = LedgerCornerStyle.entries.map { (if (isUrdu) it.labelUr else it.labelEn) to (draft.cornerStyle == it) },
                    onSelect = { idx -> draft = draft.copy(cornerStyle = LedgerCornerStyle.entries[idx]) }
                )
            }
        }

        // Live Preview Card (Sample Ledger)
        GlassCard(cornerRadius = 22.dp, modifier = Modifier.testTag("ledger_design_live_preview")) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isUrdu) "لائیو پری ویو (نمونہ)" else "Live Sample Preview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (isUrdu) draft.preset.labelUr else draft.preset.labelEn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(previewVisuals.canvasColor)
                        .padding(12.dp)
                ) {
                    val sampleNow = remember { System.currentTimeMillis() }
                    Column(verticalArrangement = Arrangement.spacedBy(if (previewVisuals.showDividers) 0.dp else previewVisuals.rowGap)) {
                        if (previewVisuals.isTableView) {
                            Surface(
                                color = previewVisuals.headerBgColor,
                                shape = RoundedCornerShape(topStart = previewVisuals.cornerRadius, topEnd = previewVisuals.cornerRadius),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(if (isUrdu) "تاریخ" else "Date", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = previewVisuals.textPrimary, modifier = Modifier.weight(0.24f))
                                    Text(if (isUrdu) "تفصیل" else "Description", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = previewVisuals.textPrimary, modifier = Modifier.weight(0.46f))
                                    Text(if (isUrdu) "رقم" else "Amount", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = previewVisuals.textPrimary, modifier = Modifier.weight(0.30f))
                                }
                            }
                        }
                        StyledLedgerTransactionRow(
                            title = if (isUrdu) "فیملی ڈنر" else "Family Dinner",
                            accountName = "Cash Wallet",
                            notes = if (isUrdu) "نمونہ اندراج" else "Sample entry",
                            timestamp = sampleNow,
                            amountMinor = 3_500_00L,
                            isIncome = false,
                            hasReceipt = true,
                            categoryIcon = Icons.Outlined.Fastfood,
                            currencyCode = currencyCode,
                            isUrdu = isUrdu,
                            config = draft,
                            visuals = previewVisuals,
                            isFirst = true,
                            isLast = false
                        )
                        StyledLedgerTransactionRow(
                            title = if (isUrdu) "ماہانہ راشن" else "Monthly Grocery",
                            accountName = "Bank Account",
                            notes = "",
                            timestamp = sampleNow - 86_400_000L,
                            amountMinor = 12_800_00L,
                            isIncome = false,
                            hasReceipt = false,
                            categoryIcon = Icons.Outlined.ShoppingCart,
                            currencyCode = currencyCode,
                            isUrdu = isUrdu,
                            config = draft,
                            visuals = previewVisuals,
                            isFirst = false,
                            isLast = true
                        )
                    }
                }
            }
        }

        // Apply & Reset to Default Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val def = LedgerDesignConfig()
                    draft = def
                    onReset()
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_design_reset_button")
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isUrdu) "ڈیفالٹ" else "Reset Default", maxLines = 1)
            }
            Button(
                onClick = { onApply(draft) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ledger_design_apply_button")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isUrdu) "لاگو کریں" else "Apply Design", maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OptionSelectorRow(
    title: String,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEachIndexed { idx, (label, selected) ->
                GlassPillChip(
                    label = label,
                    selected = selected,
                    onClick = { onSelect(idx) }
                )
            }
        }
    }
}
