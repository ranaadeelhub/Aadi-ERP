package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.diagnostics.BatvioCrashLogger
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.membership.AdminAccessStatus
import com.example.membership.MembershipStatus
import com.example.membership.ui.MembershipStatusBadge
import com.example.notifications.LocalNotificationHelper
import com.example.ui.FinanceUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.BatvioAppIcon
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ThemeMode
import com.example.updater.UpdateAvailability
import com.example.util.AppSoundEffect
import com.example.util.DateFormatUtil
import com.example.util.LocalAppSound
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
    onUpdateUserName: ((String) -> Unit)? = null,
    onSetupPinWithRecovery: ((String, String, String) -> Unit)? = null,
    onAutoBackupEnabledChange: (Boolean) -> Unit = {},
    onRunAutoBackupNow: () -> Unit = {},
    onRestoreLatestAutoBackup: (Boolean) -> Unit = {},
    onOpenAppearance: () -> Unit = {},
    membershipUserId: String = "",
    membershipStatus: MembershipStatus = MembershipStatus.FREE,
    membershipLifetime: Boolean = false,
    membershipRemainingDays: Long? = null,
    isGoogleSignedIn: Boolean = false,
    googleAccountEmail: String = "",
    onSignOutGoogle: (() -> Unit)? = null,
    isAuthorizedAdmin: Boolean = false,
    adminRole: String = "",
    adminAccessStatus: AdminAccessStatus = AdminAccessStatus.IDLE,
    onVerifyAdmin: () -> Unit = {},
    pendingAdminRequests: Int = 0,
    onOpenMembership: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    onImportRecoveredJson: ((String) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
    onOpenTrashFolder: (() -> Unit)? = null,
    trashCount: Int = 0,
    onSoundEnabledChange: ((Boolean) -> Unit)? = null,
    onSelectedSoundChange: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val glassStr = strings.redesign.glass
    val fin = LocalFinanceColors.current
    val sound = LocalAppSound.current
    val context = LocalContext.current
    val isUrdu = state.prefs.language.isUrdu

    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showAutoRestoreConfirmDialog by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedName by remember(state.prefs.userName) { mutableStateOf(state.prefs.userName) }
    var importPassphrase by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var showReplaceConfirmDialog by remember { mutableStateOf(false) }
    var pendingReplacePassphrase by remember { mutableStateOf("") }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var showBackupRecoveryDialog by remember { mutableStateOf(false) }
    var hasNotifPerm by remember { mutableStateOf(LocalNotificationHelper.hasPermission(context)) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasNotifPerm = granted
    }

    val exportDirectJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            sound.playSuccess()
            onExportUri(it, "JSON", "")
        }
    }

    val importUnifiedLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { picked ->
            sound.playTap()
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = strings.settingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // Profile Glass Card
            item {
                val displayName = state.prefs.userName.ifBlank { strings.helloUser }
                GlassCard(
                    cornerRadius = 22.dp,
                    modifier = Modifier.testTag("settings_profile_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, fin.deepBlue))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = glassStr.editProfile,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = glassStr.editProfile,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("settings_profile_name")
                            )
                            Text(
                                text = "${glassStr.brandTitle} • ${state.prefs.currencyCode}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (onUpdateUserName != null) {
                            IconButton(
                                onClick = {
                                    editedName = state.prefs.userName
                                    showEditNameDialog = true
                                },
                                modifier = Modifier.testTag("settings_edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = glassStr.editProfile,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // My Membership Entry Card (Cloud ID & Manual Premium)
            item {
                GlassCard(
                    cornerRadius = 22.dp,
                    onClick = onOpenMembership,
                    modifier = Modifier.testTag("settings_open_membership_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, fin.deepBlue)
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = "My Membership",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "My Membership",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = when {
                                    membershipUserId.isNotBlank() && googleAccountEmail.isNotBlank() ->
                                        "ID: $membershipUserId • $googleAccountEmail"
                                    membershipUserId.isNotBlank() -> "ID: $membershipUserId"
                                    googleAccountEmail.isNotBlank() -> googleAccountEmail
                                    else -> "Tap to sign in with Google or start 14-day trial"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MembershipStatusBadge(
                                    status = membershipStatus,
                                    lifetime = membershipLifetime,
                                )
                                if (membershipStatus == MembershipStatus.TRIAL && membershipRemainingDays != null) {
                                    Text(
                                        text = "${membershipRemainingDays}d left",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isGoogleSignedIn && onSignOutGoogle != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { showSignOutConfirmDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_logout_button"),
                        ) {
                            Text("Sign out of Google")
                        }
                    }
                }
            }

            if (showSignOutConfirmDialog) {
                item(key = "sign_out_dialog_anchor") {
                    AlertDialog(
                        onDismissRequest = { showSignOutConfirmDialog = false },
                        title = { Text("Sign out?") },
                        text = {
                            Text("You will be signed out of your Google membership account. All your Personal & Business financial data stored on this device will remain completely safe.")
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showSignOutConfirmDialog = false
                                    onSignOutGoogle?.invoke()
                                },
                                modifier = Modifier.testTag("confirm_settings_logout_button"),
                            ) {
                                Text("Sign Out")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showSignOutConfirmDialog = false }) {
                                Text(strings.cancel)
                            }
                        },
                    )
                }
            }

            // Transparent Admin Panel Entry Card
            if (isAuthorizedAdmin) {
                item {
                    GlassCard(
                        cornerRadius = 22.dp,
                        onClick = onOpenAdminPanel,
                        modifier = Modifier.testTag("settings_open_admin_panel_button"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(fin.incomeContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Admin Panel",
                                    tint = fin.income,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Admin Panel",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = fin.incomeContainer,
                                    ) {
                                        Text(
                                            text = adminRole.ifBlank { "ADMIN" },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = fin.income,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (pendingAdminRequests > 0) "$pendingAdminRequests pending payment request(s)" else "Manage users, plans & payments",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (isGoogleSignedIn && adminAccessStatus == AdminAccessStatus.CHECKING) {
                item {
                    GlassCard(cornerRadius = 20.dp, secondary = true) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Text(
                                text = "Verifying Admin role access…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else if (isGoogleSignedIn && adminAccessStatus in setOf(
                    AdminAccessStatus.NETWORK_ERROR,
                    AdminAccessStatus.PERMISSION_DENIED,
                    AdminAccessStatus.INACTIVE,
                    AdminAccessStatus.INVALID_ROLE,
                    AdminAccessStatus.CONFIG_ERROR,
                )
            ) {
                item {
                    GlassCard(
                        cornerRadius = 20.dp,
                        onClick = onOpenAdminPanel,
                        modifier = Modifier.testTag("settings_admin_error_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(fin.warningContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Admin status",
                                    tint = fin.warning,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Admin Check: ${adminAccessStatus.label}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Tap for diagnostics or retry verification",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = onVerifyAdmin) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // Appearance & Themes Entry Card
            item {
                val activeIcon = remember(state.prefs.selectedAppIconId) {
                    BatvioAppIcon.fromId(state.prefs.selectedAppIconId)
                }
                val activeThemeLabel = if (isUrdu) {
                    state.prefs.themePreset.labelUr
                } else {
                    state.prefs.themePreset.labelEn
                }
                val modeLabel = when (state.prefs.themeMode) {
                    ThemeMode.SYSTEM -> strings.themeSystem
                    ThemeMode.LIGHT -> strings.themeLight
                    ThemeMode.DARK -> strings.themeDark
                }
                val iconLabel = if (isUrdu) activeIcon.labelUr else activeIcon.labelEn
                val ledgerLabel = if (isUrdu) state.prefs.ledgerDesign.preset.labelUr else state.prefs.ledgerDesign.preset.labelEn
                GlassCard(
                    cornerRadius = 22.dp,
                    onClick = onOpenAppearance,
                    modifier = Modifier.testTag("settings_open_appearance_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Palette,
                                contentDescription = if (isUrdu) "ظاہری شکل" else "Appearance",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isUrdu) "ظاہری شکل اور تھیمز" else "Appearance",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$activeThemeLabel • $modeLabel • $iconLabel • $ledgerLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.ChevronRight,
                            contentDescription = if (isUrdu) "کھولیں" else "Open",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Localization, Theme, Currency, Business Scope
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(strings.languageSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillChip(
                                label = "English",
                                selected = state.prefs.language == AppLanguage.EN,
                                onClick = { onLanguageChange(AppLanguage.EN) },
                                modifier = Modifier.testTag("settings_lang_en")
                            )
                            GlassPillChip(
                                label = "اردو (RTL)",
                                selected = state.prefs.language == AppLanguage.UR,
                                onClick = { onLanguageChange(AppLanguage.UR) },
                                modifier = Modifier.testTag("settings_lang_ur")
                            )
                        }

                        Text(strings.themeSetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassPillChip(
                                label = strings.themeSystem,
                                selected = state.prefs.themeMode == ThemeMode.SYSTEM,
                                onClick = { onThemeChange(ThemeMode.SYSTEM) }
                            )
                            GlassPillChip(
                                label = strings.themeLight,
                                selected = state.prefs.themeMode == ThemeMode.LIGHT,
                                onClick = { onThemeChange(ThemeMode.LIGHT) }
                            )
                            GlassPillChip(
                                label = strings.themeDark,
                                selected = state.prefs.themeMode == ThemeMode.DARK,
                                onClick = { onThemeChange(ThemeMode.DARK) }
                            )
                        }

                        Text(strings.currencySetting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SupportedCurrency.entries.forEach { c ->
                                GlassPillChip(
                                    label = "${c.code} (${c.symbol})",
                                    selected = state.prefs.currencyCode == c.code,
                                    onClick = { onCurrencyChange(c.code) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.businessModeSetting, style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = state.prefs.showBusinessAccounts, onCheckedChange = onBusinessModeChange)
                        }
                    }
                }
            }

            // Security & Notifications
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.securityTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showPinSetupDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp).testTag("settings_pin_button")
                            ) {
                                Text(if (state.prefs.isPinEnabled) strings.changePin else strings.enablePinLock)
                            }
                            if (state.prefs.isPinEnabled) {
                                OutlinedButton(
                                    onClick = onDisablePin,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(strings.disablePin)
                                }
                            }
                        }
                        if (state.prefs.isPinEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.enableBiometric, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Switch(checked = state.prefs.biometricEnabled, onCheckedChange = onBiometricChange)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(strings.autoLockImmediate, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Switch(checked = state.prefs.autoLockImmediate, onCheckedChange = onAutoLockChange)
                            }
                            if (state.prefs.hasPinRecovery) {
                                Text(
                                    text = if (isUrdu) {
                                        "بحالی سوال محفوظ ہے: ${state.prefs.pinRecoveryQuestion}"
                                    } else {
                                        "Recovery question active: ${state.prefs.pinRecoveryQuestion}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                            OutlinedButton(
                                onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(strings.notificationsPermissionHint)
                            }
                        }
                    }
                }
            }

            if (onOpenAccounts != null) {
                item {
                    GlassCard(
                        cornerRadius = 18.dp,
                        onClick = onOpenAccounts,
                        modifier = Modifier.testTag("settings_manage_accounts_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = strings.redesign.manageAccounts,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = glassStr.walletTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Sound & Button Effects Card with Selectable Sound List & Live Preview
            if (onSoundEnabledChange != null || onSelectedSoundChange != null) {
                item {
                    val activeEffect = AppSoundEffect.fromId(state.prefs.selectedSoundId)
                    GlassCard(
                        cornerRadius = 22.dp,
                        modifier = Modifier.testTag("settings_sound_card"),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = if (state.prefs.soundEnabled && activeEffect != AppSoundEffect.OFF) {
                                                Icons.AutoMirrored.Filled.VolumeUp
                                            } else {
                                                Icons.AutoMirrored.Filled.VolumeOff
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = if (isUrdu) "بٹن ساؤنڈ اور ایفیکٹس" else "Sound & Button Effects",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (isUrdu) {
                                                "اپنی پسند کی آواز منتخب کریں اور سنیں"
                                            } else {
                                                "Pick a tap & action sound from the list"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = state.prefs.soundEnabled && activeEffect != AppSoundEffect.OFF,
                                    onCheckedChange = { enabled ->
                                        if (enabled && activeEffect == AppSoundEffect.OFF) {
                                            onSelectedSoundChange?.invoke(AppSoundEffect.SOFT_POP.id)
                                            sound.preview(AppSoundEffect.SOFT_POP)
                                        } else {
                                            onSoundEnabledChange?.invoke(enabled)
                                            if (enabled) sound.preview(activeEffect)
                                        }
                                    },
                                    modifier = Modifier.testTag("settings_sound_enabled_switch"),
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AppSoundEffect.selectablePresets.forEach { preset ->
                                    val isSelected = activeEffect == preset
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        },
                                        border = if (isSelected) {
                                            BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            onSelectedSoundChange?.invoke(preset.id)
                                            sound.preview(preset)
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("settings_sound_item_${preset.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Icon(
                                                imageVector = when {
                                                    isSelected -> Icons.Outlined.CheckCircle
                                                    preset == AppSoundEffect.OFF -> Icons.AutoMirrored.Filled.VolumeOff
                                                    else -> Icons.Filled.MusicNote
                                                },
                                                contentDescription = null,
                                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = if (isUrdu) preset.labelUr else preset.labelEn,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                )
                                                Text(
                                                    text = if (isUrdu) preset.descUr else preset.descEn,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (preset != AppSoundEffect.OFF) {
                                                IconButton(
                                                    onClick = { sound.preview(preset) },
                                                    modifier = Modifier.testTag("settings_sound_preview_${preset.id}"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.PlayArrow,
                                                        contentDescription = if (isUrdu) "آواز چلائیں" else "Preview sound",
                                                        tint = MaterialTheme.colorScheme.primary,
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

            // Trash Folder Card — Recover or Permanently Delete Items
            if (onOpenTrashFolder != null) {
                item {
                    GlassCard(
                        cornerRadius = 22.dp,
                        onClick = {
                            sound.playTap()
                            onOpenTrashFolder()
                        },
                        modifier = Modifier.testTag("settings_trash_folder_button"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.errorContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoDelete,
                                    contentDescription = if (isUrdu) "ٹریش فولڈر" else "Trash Folder",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isUrdu) "ٹریش فولڈر (بحالی اور مستقل حذف)" else "Trash Folder",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (isUrdu) {
                                        "حذف شدہ ٹرانزیکشنز، ممبرز اور بزنس ریکارڈز وجہ کے ساتھ"
                                    } else {
                                        "Recover or permanently delete removed items with reasons"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (trashCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.error,
                                ) {
                                    Text(
                                        text = trashCount.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                            .testTag("settings_trash_count_badge"),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Local Backup & Restore — Direct One-Tap Export & Import (NO Passphrase Required!)
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.backupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (isUrdu) {
                                "اب ڈیٹا ایکسپورٹ اور امپورٹ کے لیے کوئی کوڈ یا پاس ورڈ لگانے کی ضرورت نہیں۔ صرف ایک کلک پر محفوظ کریں یا واپس لائیں۔ (پرانی انکرپٹڈ .ffbak فائلیں بھی سپورٹڈ ہیں)"
                            } else {
                                "No passphrase or code required — export and import your full Personal & Business backup in one tap. Legacy encrypted .ffbak files remain supported."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    sound.playTap()
                                    val stamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US)
                                        .format(java.util.Date())
                                    exportDirectJsonLauncher.launch("batvio_backup_$stamp.json")
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("settings_export_button")
                            ) {
                                Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.redesign.exportData, maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    sound.playTap()
                                    importUnifiedLauncher.launch(
                                        arrayOf("application/json", "text/csv", "text/comma-separated-values", "application/octet-stream", "*/*")
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("settings_import_button")
                            ) {
                                Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.redesign.importData, maxLines = 1, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (onImportRecoveredJson != null) {
                            TextButton(
                                onClick = {
                                    sound.playTap()
                                    showBackupRecoveryDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_recover_backup_button")
                            ) {
                                Text(
                                    text = if (isUrdu) "پرانا انکرپٹڈ (.ffbak) بیک اپ ریکوری ٹول" else "Old Encrypted (.ffbak) Recovery Tool",
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Scheduled Encrypted Local Auto-Backup Snapshots
            item {
                GlassCard(cornerRadius = 22.dp, modifier = Modifier.testTag("settings_auto_backup_card")) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (isUrdu) "روزانہ خودکار بیک اپ" else "Scheduled Auto-Backups",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Switch(
                                checked = state.prefs.autoBackupEnabled,
                                onCheckedChange = onAutoBackupEnabledChange,
                                modifier = Modifier.testTag("settings_auto_backup_switch")
                            )
                        }
                        Text(
                            text = if (isUrdu) {
                                "ذاتی اور کاروباری ڈیٹا روزانہ محفوظ انکرپٹڈ اسنیپ شاٹ میں خودکار طور پر محفوظ ہوتا ہے۔"
                            } else {
                                "Automatically saves a Keystore-encrypted local snapshot of Personal & Business ledgers every 24 hours."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val snapshotTimeText = if (state.prefs.lastAutoBackupAtMillis > 0L) {
                            val formatted = DateFormatUtil.formatDateTime(state.prefs.lastAutoBackupAtMillis, isUrdu)
                            if (isUrdu) "آخری اسنیپ شاٹ: $formatted" else "Last snapshot: $formatted"
                        } else {
                            if (isUrdu) "ابھی تک کوئی مقامی اسنیپ شاٹ نہیں" else "No local snapshot saved yet"
                        }
                        Text(
                            text = snapshotTimeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("settings_auto_backup_status")
                        )
                        if (state.prefs.lastAutoBackupError.isNotBlank()) {
                            Text(
                                text = state.prefs.lastAutoBackupError,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onRunAutoBackupNow,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_run_auto_backup_button")
                            ) {
                                Text(if (isUrdu) "ابھی محفوظ کریں" else "Backup Now", maxLines = 1)
                            }
                            OutlinedButton(
                                enabled = state.prefs.lastAutoBackupAtMillis > 0L,
                                onClick = { showAutoRestoreConfirmDialog = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_restore_auto_backup_button")
                            ) {
                                Text(if (isUrdu) "اسنیپ شاٹ بحال" else "Restore Snapshot", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // About Aadi-ERP & In-App Updates
            item {
                GlassCard(cornerRadius = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(strings.aboutAppTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            "${glassStr.brandTitle} v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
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
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_check_updates_button")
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

            // Offline Crash Diagnostics (no financial data, no cloud upload)
            item {
                var crashReport by remember { mutableStateOf(BatvioCrashLogger.readLastCrash(context)) }
                var copiedNotice by remember { mutableStateOf(false) }
                GlassCard(cornerRadius = 22.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (isUrdu) "ایپ ڈائیگنوسٹکس (آف لائن)" else "App Diagnostics (Offline)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = if (isUrdu) {
                                "ورژن ${BuildConfig.VERSION_NAME} • اینڈرائیڈ API ${Build.VERSION.SDK_INT} (${Build.MODEL})"
                            } else {
                                "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Android API ${Build.VERSION.SDK_INT} (${Build.MODEL})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (crashReport == null) {
                            Text(
                                text = if (isUrdu) {
                                    "کوئی کریش ریکارڈ نہیں ملا۔ صرف تکنیکی ایرر محفوظ ہوتے ہیں، مالی ڈیٹا نہیں۔"
                                } else {
                                    "No crashes recorded. Only technical error logs are stored locally — never financial data."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("settings_diagnostics_status"),
                            )
                        } else {
                            Text(
                                text = if (isUrdu) {
                                    "آخری کریش رپورٹ محفوظ ہے۔ سپورٹ کو بھیجنے کے لیے کاپی کریں۔"
                                } else {
                                    "A recent crash report was captured locally. Copy it to share with support."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("settings_diagnostics_status"),
                            )
                            if (copiedNotice) {
                                Text(
                                    text = if (isUrdu) "رپورٹ کاپی ہو گئی۔" else "Crash report copied to clipboard.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("BATVIO Crash Report", crashReport))
                                        copiedNotice = true
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_copy_crash_button"),
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isUrdu) "کاپی" else "Copy", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "BATVIO Diagnostic Report v${BuildConfig.VERSION_NAME}")
                                            putExtra(Intent.EXTRA_TEXT, crashReport)
                                        }
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(
                                                    shareIntent,
                                                    if (isUrdu) "رپورٹ شیئر کریں" else "Share Crash Report"
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_share_crash_button"),
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isUrdu) "شیئر" else "Share", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        BatvioCrashLogger.clearLastCrash(context)
                                        crashReport = null
                                        copiedNotice = false
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("settings_clear_crash_button"),
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isUrdu) "صاف کریں" else "Clear", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditNameDialog && onUpdateUserName != null) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text(glassStr.editProfile) },
            text = {
                OutlinedTextField(
                    value = editedName,
                    onValueChange = { editedName = it },
                    label = { Text(strings.yourNameOptional) },
                    placeholder = { Text(strings.nameHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("settings_profile_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateUserName(editedName.trim())
                        showEditNameDialog = false
                    },
                    modifier = Modifier.testTag("settings_profile_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showPinSetupDialog) {
        var newPin by remember { mutableStateOf("") }
        var recoveryQuestion by remember { mutableStateOf(state.prefs.pinRecoveryQuestion) }
        var recoveryAnswer by remember { mutableStateOf("") }
        val suggestedQuestions = if (isUrdu) {
            listOf("بچپن کا نام", "پہلے اسکول کا نام", "پسندیدہ شہر")
        } else {
            listOf("Childhood nickname", "First school name", "Favorite city")
        }
        val answerValidIfQuestionSet = recoveryQuestion.isBlank() || recoveryAnswer.trim().isNotEmpty()
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            title = { Text(strings.createPinPrompt) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) newPin = it },
                        label = { Text(if (isUrdu) "4 ہندسوں کا پن" else "4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pin_setup_input")
                    )
                    Text(
                        text = if (isUrdu) "حفاظتی سوال (پن بھولنے کی صورت میں، اختیاری)" else "PIN Recovery Question (optional)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        suggestedQuestions.forEach { suggestion ->
                            GlassPillChip(
                                label = suggestion,
                                selected = recoveryQuestion == suggestion,
                                onClick = { recoveryQuestion = suggestion }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = recoveryQuestion,
                        onValueChange = { recoveryQuestion = it },
                        label = { Text(if (isUrdu) "بحالی سوال" else "Security Question") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pin_recovery_question_input")
                    )
                    if (recoveryQuestion.isNotBlank()) {
                        OutlinedTextField(
                            value = recoveryAnswer,
                            onValueChange = { recoveryAnswer = it },
                            label = { Text(if (isUrdu) "بحالی جواب" else "Recovery Answer") },
                            supportingText = {
                                Text(if (isUrdu) "چھوٹے بڑے حروف کی قید نہیں" else "Case-insensitive; stored salted & hashed")
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("pin_recovery_answer_input")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = newPin.length == 4 && answerValidIfQuestionSet,
                    onClick = {
                        if (onSetupPinWithRecovery != null) {
                            onSetupPinWithRecovery(newPin, recoveryQuestion, recoveryAnswer)
                        } else {
                            onSetupPin(newPin)
                        }
                        showPinSetupDialog = false
                    },
                    modifier = Modifier.testTag("pin_setup_save_button")
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showPinSetupDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showAutoRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showAutoRestoreConfirmDialog = false },
            title = { Text(if (isUrdu) "محفوظ اسنیپ شاٹ بحال کریں" else "Restore Auto-Backup Snapshot") },
            text = {
                Text(
                    if (isUrdu) {
                        "آخری مقامی محفوظ اسنیپ شاٹ سے ذاتی اور کاروباری ڈیٹا بحال کریں۔"
                    } else {
                        "Restore your Personal & Business data from the latest Keystore-encrypted local snapshot."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAutoRestoreConfirmDialog = false
                        onRestoreLatestAutoBackup(false)
                    }
                ) { Text(strings.mergeSkipDuplicates) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showAutoRestoreConfirmDialog = false
                            onRestoreLatestAutoBackup(true)
                        }
                    ) { Text(strings.replaceAllData) }
                    TextButton(onClick = { showAutoRestoreConfirmDialog = false }) { Text(strings.cancel) }
                }
            }
        )
    }



    androidx.compose.runtime.LaunchedEffect(state.pendingImport == null) {
        if (state.pendingImport == null) {
            importPassphrase = ""
            pendingReplacePassphrase = ""
            showReplaceConfirmDialog = false
        }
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
                        onConfirmImport(false, importPassphrase)
                    }
                ) { Text(strings.mergeSkipDuplicates) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (pending.isJson) {
                        TextButton(
                            enabled = !pending.isEncrypted || importPassphrase.isNotBlank(),
                            onClick = {
                                pendingReplacePassphrase = importPassphrase
                                showReplaceConfirmDialog = true
                            }
                        ) { Text(strings.replaceAllData) }
                    }
                    TextButton(
                        onClick = {
                            importPassphrase = ""
                            onDismissImport()
                        }
                    ) { Text(strings.cancel) }
                }
            }
        )
    }

    if (showReplaceConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showReplaceConfirmDialog = false },
            title = { Text(strings.replaceAllData) },
            text = {
                Text(
                    if (state.prefs.language.isUrdu) {
                        "تمام موجودہ ذاتی اور کاروباری ڈیٹا اس بیک اپ سے تبدیل ہو جائے گا۔ کیا آپ واقعی آگے بڑھنا چاہتے ہیں؟"
                    } else {
                        "All current Personal and Business records will be replaced by this backup archive. This cannot be undone unless you exported a backup first."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val pass = pendingReplacePassphrase
                        pendingReplacePassphrase = ""
                        showReplaceConfirmDialog = false
                        onConfirmImport(true, pass)
                    }
                ) { Text(strings.replaceAllData) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingReplacePassphrase = ""
                        showReplaceConfirmDialog = false
                    }
                ) { Text(strings.cancel) }
            }
        )
    }

    if (showBackupRecoveryDialog && onImportRecoveredJson != null) {
        BackupRecoveryDialog(
            isUrdu = isUrdu,
            onImportRecoveredJson = onImportRecoveredJson,
            onMessage = { msg -> onShowMessage?.invoke(msg) },
            onDismiss = { showBackupRecoveryDialog = false },
        )
    }
}
