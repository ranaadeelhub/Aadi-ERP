package com.example.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.notifications.LocalNotificationHelper
import com.example.ui.FinanceUiState
import com.example.ui.theme.ThemeMode
import com.example.updater.UpdateAvailability
import com.example.util.DateFormatUtil
import com.example.util.SupportedCurrency

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: FinanceUiState,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onBusinessModeChange: (Boolean) -> Unit,
    onSetupPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onAutoLockChange: (Boolean) -> Unit,
    onExportUri: (Uri, String, String) -> Unit,
    onPrepareImportUri: (Uri, Boolean, Boolean) -> Unit,
    onConfirmImport: (Boolean, String) -> Unit,
    onDismissImport: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    onAutoUpdateCheckChange: (Boolean) -> Unit = {},
    onPrepareAutoImportUri: ((Uri) -> Unit)? = null,
    onOpenAccounts: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showExportChoiceDialog by remember { mutableStateOf(false) }
    var showEncryptedExportDialog by remember { mutableStateOf(false) }
    var exportPassphrase by remember { mutableStateOf("") }
    var importPassphrase by remember { mutableStateOf("") }
    var hasNotifPerm by remember { mutableStateOf(LocalNotificationHelper.hasPermission(context)) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { onExportUri(it, "JSON", "") }
    }
    val exportEncLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        uri?.let { onExportUri(it, "ENCRYPTED", exportPassphrase) }
        exportPassphrase = ""
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let { onExportUri(it, "CSV", "") }
    }

    val importUnifiedLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { picked ->
            if (onPrepareAutoImportUri != null) {
                onPrepareAutoImportUri(picked)
            } else {
                onPrepareImportUri(picked, true, false)
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize().testTag("settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(strings.settingsTitle, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }

            // Localization, Theme, Currency, Business Scope
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(strings.languageSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.prefs.language == AppLanguage.EN,
                                onClick = { onLanguageChange(AppLanguage.EN) },
                                label = { Text("English") },
                                modifier = Modifier.testTag("settings_lang_en")
                            )
                            FilterChip(
                                selected = state.prefs.language == AppLanguage.UR,
                                onClick = { onLanguageChange(AppLanguage.UR) },
                                label = { Text("اردو (RTL)") },
                                modifier = Modifier.testTag("settings_lang_ur")
                            )
                        }

                        Text(strings.themeSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = state.prefs.themeMode == ThemeMode.SYSTEM, onClick = { onThemeChange(ThemeMode.SYSTEM) }, label = { Text(strings.themeSystem) })
                            FilterChip(selected = state.prefs.themeMode == ThemeMode.LIGHT, onClick = { onThemeChange(ThemeMode.LIGHT) }, label = { Text(strings.themeLight) })
                            FilterChip(selected = state.prefs.themeMode == ThemeMode.DARK, onClick = { onThemeChange(ThemeMode.DARK) }, label = { Text(strings.themeDark) })
                        }

                        Text(strings.currencySetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SupportedCurrency.entries.forEach { c ->
                                FilterChip(
                                    selected = state.prefs.currencyCode == c.code,
                                    onClick = { onCurrencyChange(c.code) },
                                    label = { Text("${c.code} (${c.symbol})") }
                                )
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.businessModeSetting, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = state.prefs.showBusinessAccounts, onCheckedChange = onBusinessModeChange)
                        }
                    }
                }
            }

            // Security & Notifications
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.securityTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showPinSetupDialog = true },
                                modifier = Modifier.testTag("settings_pin_button")
                            ) {
                                Text(if (state.prefs.isPinEnabled) strings.changePin else strings.enablePinLock)
                            }
                            if (state.prefs.isPinEnabled) {
                                OutlinedButton(onClick = onDisablePin) {
                                    Text(strings.disablePin)
                                }
                            }
                        }
                        if (state.prefs.isPinEnabled) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.enableBiometric, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Switch(checked = state.prefs.biometricEnabled, onCheckedChange = onBiometricChange)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(strings.autoLockImmediate, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Switch(checked = state.prefs.autoLockImmediate, onCheckedChange = onAutoLockChange)
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                            OutlinedButton(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                Text(strings.notificationsPermissionHint)
                            }
                        }
                    }
                }
            }

            if (onOpenAccounts != null) {
                item {
                    OutlinedButton(
                        onClick = onOpenAccounts,
                        modifier = Modifier.fillMaxWidth().testTag("settings_manage_accounts_button")
                    ) {
                        Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.redesign.manageAccounts)
                    }
                }
            }

            // Local Backup & Restore — Unified Single Export & Single Import Button
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.backupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showExportChoiceDialog = true },
                                modifier = Modifier.weight(1f).testTag("settings_export_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.redesign.exportData, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    importUnifiedLauncher.launch(
                                        arrayOf("application/json", "text/csv", "text/comma-separated-values", "*/*")
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("settings_import_button")
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.redesign.importData, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // About Aadi-ERP & In-App Updates
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.aboutAppTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${strings.appTitle} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            strings.offlinePrivacySummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.prefs.lastUpdateCheckAtMillis > 0L) {
                            Text(
                                text = "${strings.updater.lastCheckedLabel}: ${DateFormatUtil.formatDateTime(state.prefs.lastUpdateCheckAtMillis, state.prefs.language.isUrdu)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.updater.autoUpdateChecksLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = state.prefs.autoUpdateCheckEnabled,
                                onCheckedChange = onAutoUpdateCheckChange,
                                modifier = Modifier.testTag("settings_auto_update_switch")
                            )
                        }
                        val avail = state.updateState.availability
                        Button(
                            onClick = onCheckForUpdates,
                            modifier = Modifier.fillMaxWidth().testTag("settings_check_updates_button")
                        ) {
                            val label = when (avail) {
                                is UpdateAvailability.UpdateAvailable -> "${strings.updater.updateNow} (v${avail.release.versionName})"
                                is UpdateAvailability.Checking -> strings.updater.checkingForUpdates
                                else -> strings.updater.checkForUpdates
                            }
                            Text(label)
                        }
                    }
                }
            }
        }
    }

    if (showPinSetupDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text(strings.createPinPrompt) },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                    label = { Text("4-digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = newPin.length == 4,
                    onClick = {
                        onSetupPin(newPin)
                        showPinSetupDialog = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPinSetupDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showExportChoiceDialog) {
        AlertDialog(
            onDismissRequest = { showExportChoiceDialog = false },
            title = { Text(strings.redesign.chooseExportFormat) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        strings.redesign.exportFormatSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showExportChoiceDialog = false
                            exportJsonLauncher.launch("aadi_erp_backup.json")
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_format_json")
                    ) {
                        Text(strings.redesign.backupJsonOption)
                    }
                    OutlinedButton(
                        onClick = {
                            showExportChoiceDialog = false
                            showEncryptedExportDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_format_encrypted")
                    ) {
                        Text(strings.redesign.backupEncryptedOption)
                    }
                    OutlinedButton(
                        onClick = {
                            showExportChoiceDialog = false
                            exportCsvLauncher.launch("aadi_erp_transactions.csv")
                        },
                        modifier = Modifier.fillMaxWidth().testTag("export_format_csv")
                    ) {
                        Text(strings.redesign.backupCsvOption)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportChoiceDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showEncryptedExportDialog) {
        AlertDialog(
            onDismissRequest = { showEncryptedExportDialog = false },
            title = { Text(strings.exportEncrypted) },
            text = {
                OutlinedTextField(
                    value = exportPassphrase,
                    onValueChange = { exportPassphrase = it },
                    label = { Text(strings.passphraseLabel) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    enabled = exportPassphrase.isNotBlank(),
                    onClick = {
                        showEncryptedExportDialog = false
                        exportEncLauncher.launch("aadi_erp_secure.ffbak")
                    }
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showEncryptedExportDialog = false }) { Text(strings.cancel) } }
        )
    }

    state.pendingImport?.let { pending ->
        AlertDialog(
            onDismissRequest = onDismissImport,
            title = { Text(strings.importConfirmTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.importConfirmBody, style = MaterialTheme.typography.bodyMedium)
                    if (pending.isEncrypted) {
                        OutlinedTextField(
                            value = importPassphrase,
                            onValueChange = { importPassphrase = it },
                            label = { Text(strings.passphraseLabel) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !pending.isEncrypted || importPassphrase.isNotBlank(),
                    onClick = {
                        val pass = importPassphrase
                        importPassphrase = ""
                        onConfirmImport(false, pass)
                    }
                ) { Text(strings.mergeSkipDuplicates) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pending.isJson) {
                        TextButton(
                            enabled = !pending.isEncrypted || importPassphrase.isNotBlank(),
                            onClick = {
                                val pass = importPassphrase
                                importPassphrase = ""
                                onConfirmImport(true, pass)
                            }
                        ) { Text(strings.replaceAllData) }
                    }
                    TextButton(onClick = onDismissImport) { Text(strings.cancel) }
                }
            }
        )
    }
}
