package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.util.LocalAppSound
import com.example.ui.theme.DashboardColorAccent
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ThemeColorUtils

@Composable
fun CollapsibleSettingsCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconGradient: List<Color>,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fin = LocalFinanceColors.current
    val sound = LocalAppSound.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "settings_chevron"
    )
    val shape = RoundedCornerShape(22.dp)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = fin.glassSurface,
        border = BorderStroke(
            width = if (expanded) 1.25.dp else 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.42f) else fin.glassBorder
        ),
        shadowElevation = if (expanded) 6.dp else 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .clickable {
                        sound.playTap()
                        onToggle()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(iconGradient)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }

                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(24.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    )
                    content()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardColorCustomizerPanel(
    currentAccent: DashboardColorAccent,
    currentCustomHex: String,
    isUrdu: Boolean,
    onApply: (DashboardColorAccent, String) -> Unit,
    onReset: () -> Unit,
) {
    var draftAccent by remember(currentAccent) { mutableStateOf(currentAccent) }
    var draftHex by remember(currentCustomHex) { mutableStateOf(currentCustomHex.ifBlank { "#2468F5" }) }
    val normalizedCustom = ThemeColorUtils.normalizeHex(draftHex, "#2468F5")
    val isHexValid = ThemeColorUtils.isValidHex(draftHex.trim().let { if (it.startsWith("#")) it else "#$it" })

    val previewStart = if (draftAccent == DashboardColorAccent.CUSTOM) {
        val c = ThemeColorUtils.parseHexColor(normalizedCustom, Color(0xFF2468F5))
        ThemeColorUtils.blend(c, Color(0xFF0F172A), 0.30f)
    } else {
        ThemeColorUtils.parseHexColor(draftAccent.startHex, Color(0xFF1452D8))
    }
    val previewEnd = if (draftAccent == DashboardColorAccent.CUSTOM) {
        ThemeColorUtils.parseHexColor(normalizedCustom, Color(0xFF2468F5))
    } else {
        ThemeColorUtils.parseHexColor(draftAccent.endHex, Color(0xFF2468F5))
    }

    val options = listOf(
        DashboardColorAccent.BLUE,
        DashboardColorAccent.OCEAN,
        DashboardColorAccent.PURPLE,
        DashboardColorAccent.EMERALD,
        DashboardColorAccent.SUNSET,
        DashboardColorAccent.ROSE,
        DashboardColorAccent.MIDNIGHT,
        DashboardColorAccent.CUSTOM,
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Live mini dashboard hero preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(previewStart, previewEnd)))
                .padding(16.dp)
                .testTag("dashboard_custom_live_preview")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (isUrdu) "لائیو ڈیش بورڈ پیش نظارہ" else "Live Dashboard Preview",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(
                    text = "PKR 248,500",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = if (isUrdu) draftAccent.labelUr else draftAccent.labelEn,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.90f)
                )
            }
        }

        // Swatch chips
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { opt ->
                val selected = draftAccent == opt
                val swatchStart = if (opt == DashboardColorAccent.CUSTOM) {
                    ThemeColorUtils.parseHexColor(normalizedCustom, Color(0xFF2468F5))
                } else {
                    ThemeColorUtils.parseHexColor(opt.startHex)
                }
                val swatchEnd = if (opt == DashboardColorAccent.CUSTOM) {
                    ThemeColorUtils.blend(swatchStart, Color(0xFF7C3AED), 0.35f)
                } else {
                    ThemeColorUtils.parseHexColor(opt.endHex)
                }
                Surface(
                    onClick = { draftAccent = opt },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("dashboard_accent_${opt.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(swatchStart, swatchEnd)))
                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Text(
                            text = if (isUrdu) opt.labelUr else opt.labelEn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (draftAccent == DashboardColorAccent.CUSTOM) {
            OutlinedTextField(
                value = draftHex,
                onValueChange = { if (it.length <= 7) draftHex = it },
                label = { Text(if (isUrdu) "کسٹم رنگ ہیکس کوڈ (مثلاً #2563EB)" else "Custom Hex Color (e.g. #2563EB)") },
                isError = draftHex.isNotBlank() && !isHexValid,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_custom_hex_input")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                enabled = draftAccent != DashboardColorAccent.CUSTOM || isHexValid,
                onClick = {
                    val safeHex = if (draftHex.trim().startsWith("#")) draftHex.trim() else "#${draftHex.trim()}"
                    onApply(draftAccent, ThemeColorUtils.normalizeHex(safeHex, "#2468F5"))
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_custom_apply_button")
            ) {
                Text(if (isUrdu) "لاگو کریں" else "Apply", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = {
                    draftAccent = DashboardColorAccent.DEFAULT
                    draftHex = "#2468F5"
                    onReset()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dashboard_custom_reset_button")
            ) {
                Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (isUrdu) "ڈیفالٹ" else "Reset")
            }
        }
    }
}
