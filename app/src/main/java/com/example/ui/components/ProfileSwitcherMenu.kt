package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.business.db.BusinessProfileEntity
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.LocalProfileAppearance

/**
 * Modern three-dot (⋮) profile-switching menu shared across Personal Finance
 * and Business profile dashboards.
 */
@Composable
fun ProfileSwitcherMenuButton(
    isUrdu: Boolean,
    isBusinessActive: Boolean,
    activeBusinessId: Long,
    businessProfiles: List<BusinessProfileEntity>,
    onSelectPersonal: () -> Unit,
    onSelectBusiness: (Long) -> Unit,
    onCreateBusinessProfile: (String) -> Unit,
    onOpenAppearance: (() -> Unit)? = null,
    testTag: String = "profile_menu_button",
    useLightIcon: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var showAddBusinessDialog by remember { mutableStateOf(false) }
    val fin = LocalFinanceColors.current
    val appearance = LocalProfileAppearance.current

    val iconTint = if (useLightIcon) Color.White else MaterialTheme.colorScheme.onSurface
    val containerColor = if (useLightIcon) Color.White.copy(alpha = 0.16f) else fin.glassSurfaceSecondary
    val borderColor = if (useLightIcon) Color.White.copy(alpha = 0.30f) else fin.glassBorder

    Box(modifier = modifier) {
        Surface(
            shape = appearance.iconStyle.containerShape(14),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
        ) {
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = if (isUrdu) "پروفائل مینو" else "Switch Profile Menu",
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .widthIn(min = 240.dp, max = 300.dp)
                .testTag("profile_switcher_dropdown")
        ) {
            Text(
                text = if (isUrdu) "پروفائل تبدیل کریں" else "Switch Profile",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Personal Finance item
            DropdownMenuItem(
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(appearance.iconStyle.containerShape(10))
                                .background(
                                    if (!isBusinessActive) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (!isBusinessActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUrdu) "پرسنل فنانس" else "Personal Finance",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (!isBusinessActive) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isUrdu) "بنیادی پروفائل" else "Default home",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!isBusinessActive) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                onClick = {
                    expanded = false
                    onSelectPersonal()
                },
                modifier = Modifier.testTag("profile_menu_personal")
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            Text(
                text = if (isUrdu) "کاروباری پروفائلز" else "Business Profiles",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            val visibleBusinesses = businessProfiles.ifEmpty {
                listOf(BusinessProfileEntity(id = 1L, businessName = if (isUrdu) "میرا کاروبار" else "My Business"))
            }

            visibleBusinesses.forEach { biz ->
                val isCurrentBiz = isBusinessActive && activeBusinessId == biz.id
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(appearance.iconStyle.containerShape(10))
                                    .background(
                                        if (isCurrentBiz) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = if (isCurrentBiz) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = biz.businessName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrentBiz) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = if (isUrdu) "کاروباری ڈیش بورڈ" else "Business dashboard",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (isCurrentBiz) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectBusiness(biz.id)
                    },
                    modifier = Modifier.testTag("profile_menu_business_${biz.id}")
                )
            }

            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.AddBusiness,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        text = if (isUrdu) "+ نیا کاروبار شامل کریں" else "Add Business Profile",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                onClick = {
                    expanded = false
                    showAddBusinessDialog = true
                },
                modifier = Modifier.testTag("profile_menu_add_business")
            )

            if (onOpenAppearance != null) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    text = {
                        Text(
                            text = if (isUrdu) "اس پروفائل کی تھیم / ڈیزائن" else "Profile Appearance",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    onClick = {
                        expanded = false
                        onOpenAppearance()
                    },
                    modifier = Modifier.testTag("profile_menu_appearance")
                )
            }
        }
    }

    if (showAddBusinessDialog) {
        AddBusinessProfileDialog(
            isUrdu = isUrdu,
            existingNames = businessProfiles.map { it.businessName },
            onDismiss = { showAddBusinessDialog = false },
            onCreate = { name ->
                showAddBusinessDialog = false
                onCreateBusinessProfile(name)
            }
        )
    }
}

@Composable
fun AddBusinessProfileDialog(
    isUrdu: Boolean,
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.AddBusiness, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        title = {
            Text(
                text = if (isUrdu) "نیا کاروباری پروفائل" else "New Business Profile",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isUrdu) {
                        "ہر کاروباری پروفائل کے کھاتے، فروخت، گاہک اور تھیم الگ محفوظ ہوتے ہیں۔"
                    } else {
                        "Each business profile keeps its own accounts, sales, customers, and appearance settings."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorText = null
                    },
                    singleLine = true,
                    label = { Text(if (isUrdu) "کاروبار کا نام" else "Business name") },
                    placeholder = { Text(if (isUrdu) "مثلاً: علی ٹریڈرز" else "e.g., Ali Traders") },
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_business_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    when {
                        trimmed.isEmpty() -> {
                            errorText = if (isUrdu) "کاروبار کا نام لکھیں" else "Enter a business name"
                        }
                        existingNames.any { it.equals(trimmed, ignoreCase = true) } -> {
                            errorText = if (isUrdu) "یہ نام پہلے سے موجود ہے" else "A profile with this name already exists"
                        }
                        else -> onCreate(trimmed)
                    }
                },
                modifier = Modifier.testTag("add_business_confirm_button")
            ) {
                Text(if (isUrdu) "بنائیں" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isUrdu) "منسوخ" else "Cancel")
            }
        }
    )
}
