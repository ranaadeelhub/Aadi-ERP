package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.backup.BackupForensicReport
import com.example.data.backup.BackupRecoveryTool
import com.example.data.backup.DetectedBackupFormat
import com.example.data.backup.RecoveryAttemptResult
import com.example.data.backup.RecoveryProgress
import com.example.ui.theme.LocalFinanceColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupRecoveryDialog(
    isUrdu: Boolean,
    onImportRecoveredJson: (String) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val fin = LocalFinanceColors.current
    val scope = rememberCoroutineScope()

    var rawFileText by remember { mutableStateOf<String?>(null) }
    var forensicReport by remember { mutableStateOf<BackupForensicReport?>(null) }
    var candidateInput by remember { mutableStateOf("") }
    var includeVariants by remember { mutableStateOf(true) }
    var isTesting by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<RecoveryProgress?>(null) }
    var attemptResult by remember { mutableStateOf<RecoveryAttemptResult?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            activeJob?.cancel()
            candidateInput = ""
            rawFileText = null
            attemptResult = null
        }
    }

    val pickBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            activeJob?.cancel()
            attemptResult = null
            progress = null
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.buffered()?.use {
                            it.readBytes()
                        } ?: error("Cannot read selected file")
                        val text = BackupRecoveryTool.decodeFileBytesToText(bytes)
                        val report = BackupRecoveryTool.inspectBytes(bytes)
                        text to report
                    }
                }
                res.onSuccess { (text, report) ->
                    rawFileText = text
                    forensicReport = report
                }.onFailure { err ->
                    onMessage(err.message ?: "Could not inspect file")
                }
            }
        }
    }

    val exportRecoveredLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val recovered = attemptResult as? RecoveryAttemptResult.Recovered ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val cr = context.contentResolver
                        val stream = runCatching { cr.openOutputStream(uri, "wt") }.getOrNull()
                            ?: cr.openOutputStream(uri)
                            ?: error("Cannot open export file")
                        stream.buffered().use { out ->
                            out.write(recovered.decryptedJson.toByteArray(Charsets.UTF_8))
                            out.flush()
                        }
                    }
                }
                res.onSuccess {
                    onMessage(
                        if (isUrdu) "بحال شدہ JSON الگ فائل میں محفوظ ہو گیا۔"
                        else "Recovered JSON exported to a separate file."
                    )
                }.onFailure { err ->
                    onMessage("Export failed: ${err.message}")
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            activeJob?.cancel()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, fin.glassBorder),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .testTag("backup_recovery_dialog"),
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = if (isUrdu) "بیک اپ فورینزک و ریکوری ٹول" else "Backup Recovery Tool",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = if (isUrdu) {
                        "یہ ٹول آپ کی اصل .ffbak فائل کو کبھی تبدیل یا حذف نہیں کرتا۔ یہ صرف آف لائن فارمیٹ جانچتا ہے اور آپ کے دیے گئے ممکنہ پاس ورڈز کو اصل AES-256-GCM تصدیق کے ساتھ آزماتا ہے۔"
                    } else {
                        "Strictly read-only & offline. Your original .ffbak file is never modified or deleted. AES-256-GCM encryption cannot be bypassed without the correct passphrase."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedButton(
                    onClick = { pickBackupLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("recovery_pick_file_button"),
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (isUrdu) "اصل بیک اپ فائل (.ffbak) منتخب کریں"
                        else "Select Original Backup (.ffbak)"
                    )
                }

                forensicReport?.let { report ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().testTag("recovery_forensic_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (isUrdu) "فائل کی تکنیکی رپورٹ" else "Forensic Report",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Format: ${report.format.name} (${report.headerPreview.ifBlank { "none" }}) • ${report.byteSize} bytes",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            if (report.saltLengthBytes != null || report.ivLengthBytes != null || report.cipherLengthBytes != null) {
                                Text(
                                    text = "Parts: ${report.colonPartsCount} • Salt: ${report.saltLengthBytes ?: "-"} B • IV: ${report.ivLengthBytes ?: "-"} B • Cipher: ${report.cipherLengthBytes ?: "-"} B",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                            Text(
                                text = if (report.base64Valid) {
                                    if (isUrdu) "Base64 اور ہیڈر: درست ✓" else "Base64 & Header: Valid ✓"
                                } else {
                                    report.base64Issue ?: "Invalid structure"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (report.base64Valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                            )
                            if (report.containsPlaintextJsonFragment) {
                                Text(
                                    text = report.plaintextFragmentHint ?: "Plaintext JSON marker found.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else if (report.format == DetectedBackupFormat.FFBAK1 || report.format == DetectedBackupFormat.FFBAK2) {
                                Text(
                                    text = if (isUrdu) {
                                        "غیر خفیہ (plaintext) ڈیٹا موجود نہیں — تمام ریکارڈز AES-256-GCM میں محفوظ ہیں۔"
                                    } else {
                                        "No plaintext JSON fragments found — all records are encrypted inside AES-256-GCM."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    val needsCandidates = (report.format == DetectedBackupFormat.FFBAK1 || report.format == DetectedBackupFormat.FFBAK2) && report.canAttemptPassphraseRecovery
                    if (needsCandidates) {
                        OutlinedTextField(
                            value = candidateInput,
                            onValueChange = { candidateInput = it },
                            label = {
                                Text(
                                    if (isUrdu) "ممکنہ پاس ورڈز (ہر لائن پر ایک)"
                                    else "Possible Passphrases (one per line)"
                                )
                            },
                            placeholder = { Text("Example123\nmybackup\n...") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recovery_candidates_input"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isUrdu) {
                                    "سمارٹ تبدیلیاں آزمائیں (trim، حروفِ کلاں/خرد، بغیر اسپیس)"
                                } else {
                                    "Try smart variations (trim, case, no spaces)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = includeVariants,
                                onCheckedChange = { includeVariants = it },
                                modifier = Modifier.testTag("recovery_variants_switch"),
                            )
                        }
                    }

                    if (isTesting) {
                        progress?.let { p ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { if (p.total > 0) p.tested.toFloat() / p.total else 0f },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    text = if (isUrdu) "جانچ جاری: ${p.tested} / ${p.total}"
                                    else "Testing candidate ${p.tested} of ${p.total}…",
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                activeJob?.cancel()
                                isTesting = false
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(if (isUrdu) "روکیں" else "Cancel Test")
                        }
                    } else if (report.canAttemptPassphraseRecovery) {
                        Button(
                            enabled = !needsCandidates || candidateInput.isNotBlank(),
                            onClick = {
                                val text = rawFileText ?: return@Button
                                val lines = candidateInput.lines().filter { it.isNotEmpty() }
                                isTesting = true
                                attemptResult = null
                                progress = RecoveryProgress(0, lines.size)
                                activeJob = scope.launch {
                                    val result = withContext(Dispatchers.Default) {
                                        BackupRecoveryTool.attemptRecovery(
                                            rawText = text,
                                            rawCandidateLines = lines,
                                            includeVariants = includeVariants,
                                            fallbackKeySeed = context.packageName,
                                            onProgress = { p -> progress = p },
                                        )
                                    }
                                    attemptResult = result
                                    isTesting = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("recovery_run_button"),
                        ) {
                            Text(
                                when {
                                    needsCandidates && isUrdu -> "پاس ورڈز آزمائیں"
                                    needsCandidates -> "Test Passphrases"
                                    isUrdu -> "بیک اپ کی توثیق اور پیش نظارہ"
                                    else -> "Validate & Preview Backup"
                                }
                            )
                        }
                    }
                }

                when (val res = attemptResult) {
                    is RecoveryAttemptResult.Recovered -> {
                        val s = res.summary
                        HorizontalDivider()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth().testTag("recovery_preview_card"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = if (isUrdu) "ڈیٹا کامیابی سے تصدیق ہو گیا!" else "Backup Verified & Decrypted!",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "Match: ${res.matchedVariantLabel}" +
                                        (res.matchedPassphrase?.let { " • Key found (in memory only)" } ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                                Text(
                                    text = "Scope: ${s.detectedScope} (schema v${s.schemaVersion})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Personal: ${s.personalAccounts} accounts, ${s.personalTransactions} transactions, ${s.personalMembers} members, ${s.personalCategories} categories, ${s.personalBudgets} budgets, ${s.personalLoans} loans, ${s.personalBills} bills, ${s.personalInstallments} installments, ${s.personalCommittees} committees, ${s.personalGoals} goals",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                if (s.totalBusinessRecords > 0 || s.detectedScope != "PERSONAL") {
                                    Text(
                                        text = "Business: ${s.businessAccounts} accounts, ${s.businessCustomers} customers, ${s.businessSuppliers} suppliers, ${s.businessSales} sales, ${s.businessPurchases} purchases, ${s.businessLedgerEntries} ledger rows",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (s.receiptFiles > 0) {
                                    Text(
                                        text = "Embedded receipts: ${s.receiptFiles}",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                if (s.validationWarnings.isNotEmpty()) {
                                    Text(
                                        text = "Warnings: ${s.validationWarnings.joinToString("; ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    exportRecoveredLauncher.launch("batvio_recovered_backup.json")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("recovery_export_json_button"),
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isUrdu) "JSON برآمد کریں" else "Export JSON", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    onImportRecoveredJson(res.decryptedJson)
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("recovery_import_merge_button"),
                            ) {
                                Text(if (isUrdu) "محفوظ انضمام" else "Merge Import", maxLines = 1)
                            }
                        }
                    }

                    is RecoveryAttemptResult.NotFound -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("recovery_not_found_banner"),
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    is RecoveryAttemptResult.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.testTag("recovery_error_banner"),
                        ) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = res.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    null -> Unit
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = {
                            activeJob?.cancel()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("recovery_close_button"),
                    ) {
                        Text(if (isUrdu) "بند کریں" else "Close")
                    }
                }
            }
        }
    }
}
