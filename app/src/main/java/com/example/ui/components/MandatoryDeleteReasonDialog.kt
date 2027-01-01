package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.LocalAppSound

/**
 * Reusable dialog that enforces a mandatory deletion reason before moving any record to Trash.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MandatoryDeleteReasonDialog(
    title: String,
    itemSummary: String,
    isUrdu: Boolean,
    minLength: Int = 4,
    quickReasons: List<String> = if (isUrdu) {
        listOf("غلط اندراج", "ڈپلیکیٹ انٹری", "غلط رقم", "منسوخ ہو گیا")
    } else {
        listOf("Wrong entry", "Duplicate record", "Incorrect amount", "Cancelled")
    },
    confirmLabel: String = if (isUrdu) "ٹریش میں بھیجیں" else "Move to Trash",
    cancelLabel: String = if (isUrdu) "منسوخ" else "Cancel",
    reasonInputTag: String = "mandatory_delete_reason_input",
    confirmButtonTag: String = "mandatory_delete_confirm_button",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sound = LocalAppSound.current
    var reasonText by remember { mutableStateOf("") }
    val trimmed = reasonText.trim()
    val isValid = trimmed.length >= minLength

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = itemSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isUrdu) {
                        "حذف کرنے کی وجہ لکھنا لازمی ہے۔ یہ ریکارڈ ٹریش فولڈر میں چلا جائے گا جہاں سے آپ اسے بحال یا مستقل حذف کر سکتے ہیں۔"
                    } else {
                        "A deletion reason is required. The item will move to the Trash Folder in Settings where you can restore or permanently delete it."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    quickReasons.forEach { preset ->
                        FilterChip(
                            selected = trimmed.equals(preset, ignoreCase = true),
                            onClick = {
                                sound.playTap()
                                reasonText = preset
                            },
                            label = { Text(preset, maxLines = 1) },
                        )
                    }
                }
                OutlinedTextField(
                    value = reasonText,
                    onValueChange = { reasonText = it },
                    label = {
                        Text(if (isUrdu) "حذف کرنے کی وجہ (لازمی)" else "Reason for deleting (required)")
                    },
                    placeholder = {
                        Text(if (isUrdu) "مثال: غلط رقم درج ہوئی" else "e.g., Entered wrong amount")
                    },
                    isError = reasonText.isNotEmpty() && !isValid,
                    supportingText = {
                        Text(
                            text = if (isValid) {
                                if (isUrdu) "وجہ درست ہے" else "Valid reason entered"
                            } else {
                                if (isUrdu) "کم از کم $minLength حروف لکھیں (${trimmed.length}/$minLength)"
                                else "Minimum $minLength characters required (${trimmed.length}/$minLength)"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(reasonInputTag),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            sound.playTap()
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(cancelLabel)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isValid) {
                                sound.playDelete()
                                onConfirm(trimmed)
                            }
                        },
                        enabled = isValid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(confirmButtonTag),
                    ) {
                        Text(confirmLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
