package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.i18n.LocalAppStrings
import com.example.i18n.UrduStrings
import com.example.ui.theme.LocalFinanceColors
import com.example.updater.AppUpdateUiState
import com.example.updater.UpdateAvailability
import com.example.updater.UpdateDownloadState
import com.example.updater.UpdateErrorReason
import com.example.updater.UpdateFormatters
import com.example.util.DateFormatUtil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateSheet(
    updateState: AppUpdateUiState,
    onCheckAgain: () -> Unit,
    onUpdateNow: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemindLater: () -> Unit,
    onLaunchInstall: () -> Intent?,
    onBuildUnknownSourcesIntent: () -> Intent,
    onPermissionReturned: () -> Unit,
    onInstallLaunchFailed: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val triggerInstaller = {
        val intent = onLaunchInstall()
        if (intent != null) {
            runCatching {
                context.startActivity(intent)
            }.onFailure { e ->
                onInstallLaunchFailed(e.message ?: "Unable to open Android package installer.")
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onUpdateNow()
    }

    val requestDownloadWithNotification = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
            !com.example.updater.UpdateNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onUpdateNow()
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        onPermissionReturned()
        val intent = onLaunchInstall()
        if (intent != null) {
            runCatching {
                context.startActivity(intent)
            }.onFailure { e ->
                onInstallLaunchFailed(e.message ?: "Unable to open Android package installer.")
            }
        }
    }

    var autoLaunchedPath by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(updateState.downloadState) {
        val dl = updateState.downloadState
        if (dl is UpdateDownloadState.Idle || dl is UpdateDownloadState.Downloading) {
            autoLaunchedPath = null
        } else if (dl is UpdateDownloadState.ReadyToInstall && autoLaunchedPath != dl.apkFilePath) {
            autoLaunchedPath = dl.apkFilePath
            triggerInstaller()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        AppUpdateContent(
            updateState = updateState,
            onCheckAgain = onCheckAgain,
            onUpdateNow = requestDownloadWithNotification,
            onCancelDownload = onCancelDownload,
            onRemindLater = onRemindLater,
            onInstallClick = triggerInstaller,
            onRequestUnknownSourcesClick = {
                runCatching {
                    unknownSourcesLauncher.launch(onBuildUnknownSourcesIntent())
                }.onFailure { e ->
                    onInstallLaunchFailed(e.message ?: "Cannot open app install settings.")
                }
            },
            onDismiss = onDismiss,
        )
    }
}

@Composable
fun AppUpdateContent(
    updateState: AppUpdateUiState,
    onCheckAgain: () -> Unit,
    onUpdateNow: () -> Unit,
    onCancelDownload: () -> Unit,
    onRemindLater: () -> Unit,
    onInstallClick: () -> Unit,
    onRequestUnknownSourcesClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val upd = strings.updater
    val finColors = LocalFinanceColors.current
    val scroll = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scroll)
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
            .testTag("app_update_sheet_content"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Branded Blue Glassmorphism Header Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(finColors.heroStart, finColors.heroEnd)))
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.batvio_logo_icon_1798033758691),
                        contentDescription = strings.redesign.glass.brandTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(50.dp).clip(CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.redesign.glass.brandTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (updateState.availability) {
                            is UpdateAvailability.UpdateAvailable -> upd.updateAvailableTitle
                            is UpdateAvailability.UpToDate -> upd.upToDateTitle
                            is UpdateAvailability.Checking -> upd.checkingForUpdates
                            else -> upd.checkForUpdates
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
                Icon(
                    imageVector = Icons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        when (val avail = updateState.availability) {
            is UpdateAvailability.Idle,
            is UpdateAvailability.Checking -> {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(upd.checkingForUpdates, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            is UpdateAvailability.UpToDate -> {
                Surface(
                    color = finColors.incomeContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = finColors.income,
                            modifier = Modifier.size(32.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = upd.upToDateTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("update_up_to_date_title")
                            )
                            Text(upd.upToDateSubtitle, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${upd.currentVersionLabel}: v${avail.currentVersionName} (${avail.currentVersionCode})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${upd.lastCheckedLabel}: ${DateFormatUtil.formatDateTime(avail.checkedAtMillis, strings == UrduStrings)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCheckAgain,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("check_again_button")
                    ) {
                        Text(upd.checkForUpdates)
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(strings.done)
                    }
                }
            }

            is UpdateAvailability.CheckFailed -> {
                val icon = if (avail.reason == UpdateErrorReason.OFFLINE) {
                    Icons.Filled.WifiOff
                } else {
                    Icons.Filled.ErrorOutline
                }
                Surface(
                    color = finColors.expenseContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = finColors.expense, modifier = Modifier.size(28.dp))
                        Text(
                            text = avail.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("update_check_error_text")
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(strings.cancel)
                    }
                    Button(
                        onClick = onCheckAgain,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("retry_check_button")
                    ) {
                        Text(upd.retryDownload)
                    }
                }
            }

            is UpdateAvailability.UpdateAvailable -> {
                val release = avail.release
                // Version Comparison Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = upd.currentVersionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "v${avail.currentVersionName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("update_current_version")
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = upd.newVersionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "v${release.versionName}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("update_new_version")
                            )
                        }
                    }
                }

                // Release Metadata Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(upd.releaseDateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = release.publishedAtFormatted.ifBlank { "-" },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("update_release_date")
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(upd.apkSizeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = UpdateFormatters.formatFileSize(release.apkSizeBytes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("update_apk_size")
                            )
                        }
                    }
                }

                // Release Notes Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = upd.whatsNewLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("update_release_notes")
                        )
                    }
                }

                // Download / Verify / Install / Error Area
                when (val dl = updateState.downloadState) {
                    is UpdateDownloadState.Idle -> {
                        Button(
                            onClick = onUpdateNow,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("update_now_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(upd.updateNow)
                        }
                        TextButton(
                            onClick = onRemindLater,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("remind_later_button")
                        ) {
                            Text(upd.remindMeLater)
                        }
                    }

                    is UpdateDownloadState.Downloading -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = upd.downloadingUpdate,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${dl.progressPercent}%",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("update_progress_percent")
                                    )
                                }

                                if (dl.totalBytes > 0L) {
                                    LinearProgressIndicator(
                                        progress = { (dl.progressPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).testTag("update_progress_bar")
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).testTag("update_progress_bar")
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val sizeProgress = if (dl.totalBytes > 0L) {
                                        "${UpdateFormatters.formatFileSize(dl.bytesDownloaded)} / ${UpdateFormatters.formatFileSize(dl.totalBytes)}"
                                    } else {
                                        UpdateFormatters.formatFileSize(dl.bytesDownloaded)
                                    }
                                    Text(
                                        text = sizeProgress,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${upd.downloadSpeedLabel}: ${UpdateFormatters.formatSpeed(dl.speedBytesPerSec)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("update_download_speed")
                                    )
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cancel_download_button")
                        ) {
                            Text(strings.cancel)
                        }
                    }

                    is UpdateDownloadState.Verifying -> {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                    Text(upd.verifyingApkSecurity, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    is UpdateDownloadState.PermissionRequired -> {
                        Surface(
                            color = finColors.warning.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = upd.installPermissionTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = finColors.warning
                                )
                                Text(upd.installPermissionBody, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Button(
                            onClick = onRequestUnknownSourcesClick,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("allow_install_permission_button")
                        ) {
                            Icon(Icons.Filled.InstallMobile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(upd.allowAndInstall)
                        }
                        TextButton(
                            onClick = onRemindLater,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(upd.remindMeLater)
                        }
                    }

                    is UpdateDownloadState.ReadyToInstall,
                    is UpdateDownloadState.Installing -> {
                        val sha = when (dl) {
                            is UpdateDownloadState.ReadyToInstall -> dl.verifiedSha256
                            is UpdateDownloadState.Installing -> dl.verifiedSha256
                        }
                        Surface(
                            color = finColors.incomeContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = finColors.income)
                                Column {
                                    Text(
                                        text = upd.checksumVerifiedLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = finColors.income
                                    )
                                    if (!sha.isNullOrBlank()) {
                                        Text(
                                            text = "SHA-256: ${sha.take(16)}…${sha.takeLast(8)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        Button(
                            onClick = onInstallClick,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("install_update_button")
                        ) {
                            Icon(Icons.Filled.InstallMobile, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(upd.installUpdate)
                        }
                        TextButton(
                            onClick = onRemindLater,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(upd.remindMeLater)
                        }
                    }

                    is UpdateDownloadState.Failed -> {
                        Surface(
                            color = finColors.expenseContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = finColors.expense)
                                Text(
                                    text = dl.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag("update_download_error_text")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(strings.cancel)
                            }
                            Button(
                                onClick = onUpdateNow,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("retry_update_button")
                            ) {
                                Text(upd.retryDownload)
                            }
                        }
                    }
                }
            }
        }
    }
}
