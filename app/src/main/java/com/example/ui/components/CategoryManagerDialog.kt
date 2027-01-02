package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.prefs.CategoryAuditRecord
import com.example.util.DateFormatUtil

/**
 * Full Category Manager & Recovery dialog supporting BOTH built-in AND custom categories.
 * Every edit or hide requires a mandatory reason (>= 3 chars) and saves an audit snapshot
 * so changes can be recovered or reverted anytime without touching the Room schema.
 */
@Composable
fun CategoryManagerDialog(
    allCategories: List<CategoryEntity>,
    hiddenCategoryIds: Set<Long>,
    auditHistory: List<CategoryAuditRecord>,
    isUrdu: Boolean,
    initialFilterType: CategoryType? = null,
    onEditCategory: (CategoryEntity, String, String, String, (Boolean) -> Unit) -> Unit,
    onHideCategory: (CategoryEntity, String, (Boolean) -> Unit) -> Unit,
    onRestoreCategory: (CategoryEntity) -> Unit,
    onRevertAudit: (CategoryAuditRecord) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Active, 1 = Hidden/Recovery, 2 = History
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var hidingCategory by remember { mutableStateOf<CategoryEntity?>(null) }

    val indigo = Color(0xFF4F46E5)
    val emerald = Color(0xFF059669)
    val crimson = Color(0xFFDC2626)
    val amber = Color(0xFFD97706)

    val filteredAll = remember(allCategories, initialFilterType) {
        if (initialFilterType != null) allCategories.filter { it.type == initialFilterType } else allCategories
    }
    val activeList = remember(filteredAll, hiddenCategoryIds) {
        filteredAll.filterNot { it.id in hiddenCategoryIds }
    }
    val hiddenList = remember(allCategories, hiddenCategoryIds) {
        allCategories.filter { it.id in hiddenCategoryIds }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isUrdu) "کیٹیگری مینیجر اور ریکوری" else "Manage Categories & Recovery",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val tabs = listOf(
                        Triple(0, if (isUrdu) "فعال (${activeList.size})" else "Active (${activeList.size})", Icons.Filled.Category),
                        Triple(1, if (isUrdu) "چھپی (${hiddenList.size})" else "Hidden (${hiddenList.size})", Icons.Filled.Restore),
                        Triple(2, if (isUrdu) "تاریخ (${auditHistory.size})" else "History (${auditHistory.size})", Icons.Filled.History),
                    )
                    tabs.forEach { (idx, label, _) ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = indigo,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cat_mgr_tab_$idx"),
                        )
                    }
                }

                when (selectedTab) {
                    0 -> {
                        Text(
                            text = if (isUrdu) {
                                "پہلے سے بنی اور کسٹم دونوں کیٹیگریز کو وجہ بتا کر تبدیل یا چھپایا جا سکتا ہے۔"
                            } else {
                                "Edit or hide ANY built-in or custom category. A reason is required and saved for recovery."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(activeList, key = { "act_cat_${it.id}" }) { cat ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isUrdu && cat.nameUrdu.isNotBlank()) cat.nameUrdu else cat.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Text(
                                                text = buildString {
                                                    append(cat.type.name)
                                                    append(" • ")
                                                    append(if (cat.isCustom) (if (isUrdu) "کسٹم" else "Custom") else (if (isUrdu) "پہلے سے بنی" else "Built-in"))
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = { editingCategory = cat },
                                            modifier = Modifier.testTag("cat_edit_btn_${cat.id}"),
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit category", tint = indigo)
                                        }
                                        IconButton(
                                            onClick = { hidingCategory = cat },
                                            modifier = Modifier.testTag("cat_hide_btn_${cat.id}"),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Hide category", tint = crimson)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        if (hiddenList.isEmpty()) {
                            Text(
                                text = if (isUrdu) "کوئی چھپی ہوئی یا حذف شدہ کیٹیگری نہیں ہے۔" else "No hidden categories right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(hiddenList, key = { "hid_cat_${it.id}" }) { cat ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = amber.copy(alpha = 0.08f),
                                        border = BorderStroke(1.dp, amber.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isUrdu && cat.nameUrdu.isNotBlank()) cat.nameUrdu else cat.name,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(cat.type.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Button(
                                                onClick = { onRestoreCategory(cat) },
                                                colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = Color.White),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("cat_restore_btn_${cat.id}"),
                                            ) {
                                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.size(4.dp))
                                                Text(if (isUrdu) "بحال کریں" else "Restore", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (auditHistory.isEmpty()) {
                            Text(
                                text = if (isUrdu) "ابھی تک کسی کیٹیگری میں تبدیلی نہیں ہوئی۔" else "No category edit or recovery history yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(auditHistory, key = { it.id }) { rec ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "${rec.action}: ${rec.previousName} → ${rec.newName}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (rec.action == "EDITED" || rec.action == "HIDDEN") {
                                                    TextButton(
                                                        onClick = { onRevertAudit(rec) },
                                                        modifier = Modifier.heightIn(min = 48.dp),
                                                    ) {
                                                        Text(if (isUrdu) "واپس کریں" else "Revert", color = emerald, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                            Text(
                                                text = if (isUrdu) "وجہ: ${rec.reason}" else "Reason: ${rec.reason}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = indigo,
                                            )
                                            Text(
                                                text = DateFormatUtil.formatDateTime(rec.timestampMillis, isUrdu),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isUrdu) "بند کریں" else "Close")
            }
        },
    )

    editingCategory?.let { cat ->
        var newName by remember(cat.id) { mutableStateOf(cat.name) }
        var newNameUrdu by remember(cat.id) { mutableStateOf(cat.nameUrdu) }
        var reason by remember(cat.id) { mutableStateOf("") }
        var error by remember(cat.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text(if (isUrdu) "کیٹیگری ترمیم کریں" else "Edit Category", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it; error = null },
                        label = { Text(if (isUrdu) "انگریزی نام" else "Category Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cat_edit_name_input"),
                    )
                    OutlinedTextField(
                        value = newNameUrdu,
                        onValueChange = { newNameUrdu = it },
                        label = { Text(if (isUrdu) "اردو نام (اختیاری)" else "Urdu Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; error = null },
                        label = { Text(if (isUrdu) "تبدیلی کی وجہ (لازمی)" else "Reason for edit (required)") },
                        placeholder = { Text(if (isUrdu) "کم از کم 3 حروف لکھیں" else "At least 3 characters") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("cat_edit_reason_input"),
                    )
                    error?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = crimson, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            newName.trim().isBlank() -> error = if (isUrdu) "نام خالی نہیں ہو سکتا" else "Name cannot be blank"
                            reason.trim().length < 3 -> error = if (isUrdu) "وجہ کم از کم 3 حروف کی ہونی چاہیے" else "Please enter a reason (min 3 chars)"
                            else -> onEditCategory(cat, newName, newNameUrdu, reason) { ok ->
                                if (ok) editingCategory = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = indigo, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("cat_edit_save_button"),
                ) {
                    Text(if (isUrdu) "تبدیلی محفوظ کریں" else "Save Edit", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCategory = null }) { Text(if (isUrdu) "منسوخ" else "Cancel") }
            },
        )
    }

    hidingCategory?.let { cat ->
        var reason by remember(cat.id) { mutableStateOf("") }
        var error by remember(cat.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { hidingCategory = null },
            title = {
                Text(
                    if (isUrdu) "کیٹیگری چھپائیں / حذف کریں" else "Hide / Soft-Delete Category",
                    fontWeight = FontWeight.Bold,
                    color = crimson,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isUrdu) {
                            "\"${cat.nameUrdu.ifBlank { cat.name }}\" کی پرانی تمام اینٹریاں محفوظ رہیں گی اور آپ اسے کسی بھی وقت دوبارہ بحال کر سکیں گے۔"
                        } else {
                            "\"${cat.name}\" will be hidden from pickers. Existing history stays safe and you can recover it anytime."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it; error = null },
                        label = { Text(if (isUrdu) "حذف کرنے کی وجہ (لازمی)" else "Reason (required)") },
                        placeholder = { Text(if (isUrdu) "کم از کم 3 حروف لکھیں" else "At least 3 characters") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("cat_hide_reason_input"),
                    )
                    error?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = crimson, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reason.trim().length < 3) {
                            error = if (isUrdu) "وجہ کم از کم 3 حروف کی ہونی چاہیے" else "Please enter a reason (min 3 chars)"
                        } else {
                            onHideCategory(cat, reason) { ok ->
                                if (ok) hidingCategory = null
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = crimson, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("cat_hide_confirm_button"),
                ) {
                    Text(if (isUrdu) "چھپائیں" else "Hide Category", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { hidingCategory = null }) { Text(if (isUrdu) "منسوخ" else "Cancel") }
            },
        )
    }
}
