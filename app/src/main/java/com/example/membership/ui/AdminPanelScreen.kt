package com.example.membership.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.membership.AccountActivityEntry
import com.example.membership.AdminAccessStatus
import com.example.membership.AppSettingsConfig
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipHistoryEntry
import com.example.membership.MembershipPlan
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUiState
import com.example.membership.MembershipUser
import com.example.membership.PaymentRequest
import com.example.membership.PaymentRequestStatus
import com.example.membership.PaymentSettings
import com.example.membership.SubscriptionSource
import com.example.ui.components.BatvioActionButton
import com.example.ui.components.BatvioIconBadge
import com.example.ui.components.BatvioOutlinedActionButton
import com.example.ui.components.BatvioStatusBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.LocalFinanceColors
import com.example.util.indexedStableKey
import kotlin.math.ceil

enum class AdminSection(val label: String) {
    DASHBOARD("Overview"),
    ALL_USERS("All Users"),
    TRIAL_USERS("Trials"),
    FREE_USERS("Free"),
    PREMIUM_USERS("Premium"),
    PAYMENT_REQUESTS("Requests"),
    HISTORY("History"),
    EXPIRED("Expired"),
    SUSPENDED("Suspended"),
    PLANS("Plans"),
    PAYMENT_SETTINGS("Payment"),
    APP_SETTINGS("App Settings"),
    LOGS("Audit Logs"),
}

private data class PendingAdminAction(
    val title: String,
    val description: String,
    val isDestructive: Boolean = false,
    val onConfirm: (reason: String) -> Unit,
)

@Composable
fun AdminPanelScreen(
    state: MembershipUiState,
    onApproveRequest: (PaymentRequest) -> Unit,
    onRejectRequest: (PaymentRequest, String) -> Unit,
    onLoadProof: (String) -> Unit,
    onClearProof: () -> Unit,
    onGrantPremium: (MembershipUser, String, String, Long, Boolean, String, SubscriptionSource) -> Unit,
    onGrantComplimentary: (MembershipUser, Long, Boolean, String) -> Unit = { _, _, _, _ -> },
    onSetExpiryDate: (MembershipUser, Long, String) -> Unit = { _, _, _ -> },
    onSetFree: (MembershipUser, String) -> Unit,
    onSetSuspended: (MembershipUser, Boolean, String) -> Unit,
    onCustomizeAccess: (
        user: MembershipUser,
        newStatus: MembershipStatus,
        planId: String,
        planName: String,
        lifetime: Boolean,
        expiryMillis: Long?,
        suspended: Boolean,
        scheduledSuspendAtMillis: Long?,
        clearScheduledSuspend: Boolean,
        reason: String,
        source: SubscriptionSource,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onLoadUserActivity: (String) -> Unit = {},
    onClearUserActivity: () -> Unit = {},
    onLoadUserHistory: (String) -> Unit = {},
    onClearUserHistory: () -> Unit = {},
    onRefreshAdmin: () -> Unit = {},
    onEnforceDueSuspensions: () -> Unit = {},
    onSavePlan: (MembershipPlan) -> Unit,
    onSeedPlans: () -> Unit,
    onSavePaymentSettings: (PaymentSettings) -> Unit,
    onSaveAppSettings: (AppSettingsConfig) -> Unit = {},
    onDismissBanner: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val fin = LocalFinanceColors.current

    // Defense-in-depth UI gate (Firestore security rules enforce strict role-based authorization server-side)
    if (!state.isAdmin) {
        val status = state.adminAccessStatus
        val isChecking = status == AdminAccessStatus.CHECKING
        val isNetworkError = status == AdminAccessStatus.NETWORK_ERROR
        val title = when (status) {
            AdminAccessStatus.CHECKING -> "Verifying Admin Access…"
            AdminAccessStatus.NETWORK_ERROR -> "Connection Error"
            AdminAccessStatus.PERMISSION_DENIED -> "Permission Denied"
            AdminAccessStatus.INACTIVE -> "Admin Role Inactive"
            AdminAccessStatus.INVALID_ROLE -> "Unsupported Admin Role"
            AdminAccessStatus.CONFIG_ERROR -> "Configuration Error"
            else -> "Admin Access Required"
        }
        val subtitle = state.adminAccessMessage.ifBlank {
            "Only accounts with an active OWNER or ADMIN document in Firestore /admin_roles may access the Admin Dashboard."
        }
        val accent = when {
            isChecking -> MaterialTheme.colorScheme.primary
            isNetworkError -> fin.warning
            else -> fin.expense
        }
        val accentBg = when {
            isChecking -> fin.softBlue
            isNetworkError -> fin.warningContainer
            else -> fin.expenseContainer
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlassCard(cornerRadius = 26.dp, modifier = Modifier.widthIn(max = 520.dp), contentPadding = 24.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(44.dp), strokeWidth = 3.dp)
                    } else {
                        BatvioIconBadge(
                            icon = if (isNetworkError) Icons.Filled.CloudOff else Icons.Filled.Lock,
                            tint = accent,
                            containerColor = accentBg,
                            size = 58.dp,
                            iconSize = 26.dp,
                            cornerRadius = 20.dp,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (state.authUid.isNotBlank() || state.firebaseDatabaseId.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = fin.glassSurfaceSecondary,
                            border = BorderStroke(1.dp, fin.glassBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Diagnostics",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (state.authUid.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "UID: ${state.authUid}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = FontFamily.Monospace,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { copyTextToClipboard(context, "Firebase UID", state.authUid) },
                                            modifier = Modifier.testTag("admin_gate_copy_uid_button"),
                                        ) {
                                            Icon(
                                                Icons.Filled.ContentCopy,
                                                contentDescription = "Copy Firebase UID",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                if (state.firebaseProjectId.isNotBlank()) {
                                    Text(
                                        text = "Project: ${state.firebaseProjectId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                if (state.firebaseDatabaseId.isNotBlank()) {
                                    Text(
                                        text = "Database: ${state.firebaseDatabaseId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                    )
                                }
                                Text(
                                    text = "Expected doc: admin_roles/${state.authUid.ifBlank { "{uid}" }} (role: \"OWNER\", active: true)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BatvioOutlinedActionButton(
                            text = "Back",
                            onClick = onBack,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_gate_back_button"),
                        )
                        BatvioActionButton(
                            text = "Retry Verify",
                            processingText = "Checking…",
                            actionState = if (isChecking) com.example.ui.components.BatvioActionState.PROCESSING else com.example.ui.components.BatvioActionState.IDLE,
                            enabled = !isChecking,
                            leadingIcon = Icons.Filled.Refresh,
                            onClick = onRefreshAdmin,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_gate_retry_button"),
                        )
                    }
                }
            }
        }
        return
    }

    var activeSection by remember { mutableStateOf(AdminSection.DASHBOARD) }
    var searchQuery by remember { mutableStateOf("") }
    var requestSearchQuery by remember { mutableStateOf("") }
    var historySearchQuery by remember { mutableStateOf("") }
    var requestFilter by remember { mutableStateOf<PaymentRequestStatus?>(PaymentRequestStatus.PENDING) }
    var selectedUserId by remember { mutableStateOf<String?>(null) }
    var showProofDialog by remember { mutableStateOf(false) }

    // Always resolve the live user record from state.allUsers so updates show immediately
    val selectedUser = remember(selectedUserId, state.allUsers) {
        selectedUserId?.let { uid -> state.allUsers.firstOrNull { it.uid == uid } }
    }

    LaunchedEffect(selectedUserId) {
        val uid = selectedUserId
        if (!uid.isNullOrBlank()) {
            onLoadUserActivity(uid)
            onLoadUserHistory(uid)
        } else {
            onClearUserActivity()
            onClearUserHistory()
        }
    }

    val now = System.currentTimeMillis()
    val dueSuspendCount = remember(state.allUsers, now) {
        state.allUsers.count { MembershipEntitlements.isScheduledSuspendDue(it, now) }
    }
    val filteredUsers = remember(state.allUsers, activeSection, searchQuery) {
        val base = when (activeSection) {
            AdminSection.TRIAL_USERS -> state.allUsers.filter {
                val tExp = it.trialExpiryAt?.toDate()?.time ?: 0L
                !MembershipEntitlements.isEffectivelySuspended(it, now) && it.statusEnum == MembershipStatus.TRIAL && (tExp == 0L || tExp > now)
            }
            AdminSection.FREE_USERS -> state.allUsers.filter {
                !MembershipEntitlements.isEffectivelySuspended(it, now) && it.statusEnum in setOf(MembershipStatus.FREE, MembershipStatus.PENDING, MembershipStatus.REJECTED)
            }
            AdminSection.PREMIUM_USERS -> state.allUsers.filter {
                val exp = it.expiryAt?.toDate()?.time ?: 0L
                !MembershipEntitlements.isEffectivelySuspended(it, now) && it.statusEnum == MembershipStatus.PREMIUM && (it.lifetime || exp == 0L || exp > now)
            }
            AdminSection.EXPIRED -> state.allUsers.filter {
                val exp = it.expiryAt?.toDate()?.time ?: 0L
                val tExp = it.trialExpiryAt?.toDate()?.time ?: 0L
                !MembershipEntitlements.isEffectivelySuspended(it, now) && (
                    it.statusEnum == MembershipStatus.EXPIRED ||
                        (it.statusEnum == MembershipStatus.PREMIUM && !it.lifetime && exp in 1..now) ||
                        (it.statusEnum == MembershipStatus.TRIAL && tExp in 1..now)
                    )
            }
            AdminSection.SUSPENDED -> state.allUsers.filter {
                MembershipEntitlements.isEffectivelySuspended(it, now)
            }
            else -> state.allUsers
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) base else base.filter {
            it.batvioUserId.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.displayName.lowercase().contains(q) ||
                it.uid.lowercase().contains(q)
        }
    }

    val filteredRequests = remember(state.allRequests, requestFilter, requestSearchQuery) {
        val byStatus = if (requestFilter == null) state.allRequests else state.allRequests.filter { it.statusEnum == requestFilter }
        val q = requestSearchQuery.trim().lowercase()
        if (q.isBlank()) byStatus else byStatus.filter {
            it.batvioUserId.lowercase().contains(q) ||
                it.transactionRef.lowercase().contains(q) ||
                it.userEmail.lowercase().contains(q) ||
                it.userName.lowercase().contains(q) ||
                it.planName.lowercase().contains(q)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("admin_panel_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Admin Console", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = fin.incomeContainer,
                                ) {
                                    Text(
                                        text = state.adminRole.ifBlank { "ADMIN" },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = fin.income,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                text = state.authEmail.ifBlank { state.authUid.take(12) } +
                                    if (state.adminLastRefreshMillis > 0L) {
                                        " • Synced ${formatMembershipDate(state.adminLastRefreshMillis)}"
                                    } else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefreshAdmin,
                        modifier = Modifier.testTag("admin_refresh_button"),
                    ) {
                        if (state.adminDataLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Admin Data")
                        }
                    }
                }
            }

            if (state.bannerMessage != null) {
                item {
                    BatvioStatusBanner(
                        title = "Updated",
                        message = state.bannerMessage,
                        icon = Icons.Filled.CheckCircle,
                        tint = fin.income,
                        containerColor = fin.incomeContainer,
                        actionLabel = "OK",
                        onAction = onDismissBanner,
                    )
                }
            }

            if (state.adminDataError != null) {
                item {
                    BatvioStatusBanner(
                        title = "Admin Sync Error",
                        message = state.adminDataError,
                        icon = Icons.Filled.ErrorOutline,
                        tint = fin.expense,
                        containerColor = fin.expenseContainer,
                        actionLabel = "Retry",
                        onAction = onRefreshAdmin,
                    )
                }
            } else if (state.errorMessage != null) {
                item {
                    BatvioStatusBanner(
                        title = "Notice",
                        message = state.errorMessage,
                        icon = Icons.Filled.ErrorOutline,
                        tint = fin.expense,
                        containerColor = fin.expenseContainer,
                        actionLabel = "Dismiss",
                        onAction = onDismissError,
                    )
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AdminSection.entries, key = { "admin_sec_${it.name}" }) { section ->
                        val badge = if (section == AdminSection.PAYMENT_REQUESTS && state.analytics.pendingRequests > 0) {
                            " (${state.analytics.pendingRequests})"
                        } else ""
                        GlassPillChip(
                            label = "${section.label}$badge",
                            selected = activeSection == section,
                            onClick = { activeSection = section },
                            modifier = Modifier.testTag("admin_tab_${section.name}"),
                        )
                    }
                }
            }

            when (activeSection) {
                AdminSection.DASHBOARD -> item {
                    AdminDashboardSection(state.analytics)
                }

                AdminSection.ALL_USERS,
                AdminSection.TRIAL_USERS,
                AdminSection.FREE_USERS,
                AdminSection.PREMIUM_USERS,
                AdminSection.EXPIRED,
                AdminSection.SUSPENDED -> {
                    if (dueSuspendCount > 0) {
                        item {
                            Button(
                                onClick = onEnforceDueSuspensions,
                                enabled = !state.isBusy,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFDC2626),
                                    contentColor = Color.White,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("admin_enforce_due_suspensions_button"),
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    text = "Enforce Due Suspensions ($dueSuspendCount)",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            placeholder = { Text("Search by BAT-100001, name, email, or UID") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_user_search_input"),
                        )
                    }
                    if (filteredUsers.isEmpty()) {
                        item {
                            GlassCard(cornerRadius = 18.dp) {
                                Text("No matching users found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        itemsIndexed(filteredUsers, key = { idx, it -> indexedStableKey("admin_user", it.uid, idx) }) { _, user ->
                            val trialDaysLeft = remainingDaysFromMillis(user.trialExpiryAt?.toDate()?.time ?: 0L, now)
                            GlassCard(
                                cornerRadius = 18.dp,
                                onClick = { selectedUserId = user.uid },
                                modifier = Modifier.testTag("admin_user_card_${user.batvioUserId}"),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = user.batvioUserId.ifBlank { user.uid.take(10) },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        MembershipStatusBadge(user.statusEnum, lifetime = user.lifetime)
                                    }
                                    Text(user.displayName.ifBlank { "BATVIO Member" }, fontWeight = FontWeight.SemiBold)
                                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = "UID: ${user.uid}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    val trialPart = if (user.statusEnum == MembershipStatus.TRIAL && trialDaysLeft != null) {
                                        " • Trial left: ${trialDaysLeft}d"
                                    } else ""
                                    Text(
                                        text = "Plan: ${user.planName.ifBlank { "Free" }}$trialPart • Reg: ${formatMembershipDateShort(user.registrationDate?.toDate()?.time ?: 0L)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    user.scheduledSuspendAt?.toDate()?.time?.let { schedMs ->
                                        val isDue = MembershipEntitlements.isScheduledSuspendDue(user, now)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isDue) Color(0xFFDC2626).copy(alpha = 0.16f) else Color(0xFFD97706).copy(alpha = 0.14f),
                                        ) {
                                            Text(
                                                text = if (isDue) {
                                                    "Auto-Suspended (Due): ${formatMembershipDateShort(schedMs)}"
                                                } else {
                                                    "Scheduled suspend: ${formatMembershipDateShort(schedMs)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDue) Color(0xFFB91C1C) else Color(0xFFB45309),
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                                    .testTag(if (isDue) "admin_user_auto_suspended_badge_${user.batvioUserId}" else "admin_user_scheduled_badge_${user.batvioUserId}"),
                                            )
                                        }
                                    }
                                    if (user.suspended && user.suspendReason.isNotBlank()) {
                                        Text(
                                            text = "Suspend reason: ${user.suspendReason}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = fin.expense,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Finance: ${user.financeEntryCount} • Biz: ${user.businessEntryCount} • AI: ${user.assistantUsageCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Color(0xFF4F46E5),
                                        ) {
                                            Text(
                                                text = "Edit Access",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AdminSection.PAYMENT_REQUESTS -> {
                    item {
                        OutlinedTextField(
                            value = requestSearchQuery,
                            onValueChange = { requestSearchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            placeholder = { Text("Search by BAT-ID, reference, email, or name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_request_search_input"),
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = requestFilter == PaymentRequestStatus.PENDING,
                                    onClick = { requestFilter = PaymentRequestStatus.PENDING },
                                    label = { Text("Pending") },
                                )
                            }
                            item {
                                FilterChip(
                                    selected = requestFilter == PaymentRequestStatus.APPROVED,
                                    onClick = { requestFilter = PaymentRequestStatus.APPROVED },
                                    label = { Text("Approved") },
                                )
                            }
                            item {
                                FilterChip(
                                    selected = requestFilter == PaymentRequestStatus.REJECTED,
                                    onClick = { requestFilter = PaymentRequestStatus.REJECTED },
                                    label = { Text("Rejected") },
                                )
                            }
                            item {
                                FilterChip(
                                    selected = requestFilter == null,
                                    onClick = { requestFilter = null },
                                    label = { Text("All") },
                                )
                            }
                        }
                    }
                    if (filteredRequests.isEmpty()) {
                        item {
                            GlassCard(cornerRadius = 18.dp) {
                                Text("No payment requests in this filter.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        itemsIndexed(filteredRequests, key = { idx, it -> indexedStableKey("admin_req", it.docId, idx) }) { _, req ->
                            AdminPaymentRequestCard(
                                request = req,
                                isBusy = state.isBusy,
                                onViewScreenshot = {
                                    onLoadProof(req.docId)
                                    showProofDialog = true
                                },
                                onViewUser = {
                                    selectedUserId = req.uid
                                },
                                onApprove = { onApproveRequest(req) },
                                onReject = { reason -> onRejectRequest(req, reason) },
                            )
                        }
                    }
                }

                AdminSection.HISTORY -> {
                    item {
                        OutlinedTextField(
                            value = historySearchQuery,
                            onValueChange = { historySearchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            placeholder = { Text("Filter history by BAT-ID, action, plan, or email") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_history_search_input"),
                        )
                    }
                    item {
                        AdminHistorySection(
                            history = state.allMembershipHistory,
                            query = historySearchQuery,
                        )
                    }
                }

                AdminSection.PLANS -> item {
                    AdminPlansSection(
                        plans = state.plans,
                        isBusy = state.isBusy,
                        onSeedDefaults = onSeedPlans,
                        onSavePlan = onSavePlan,
                    )
                }

                AdminSection.PAYMENT_SETTINGS -> item {
                    AdminPaymentSettingsSection(
                        settings = state.paymentSettings,
                        isBusy = state.isBusy,
                        onSave = onSavePaymentSettings,
                    )
                }

                AdminSection.APP_SETTINGS -> item {
                    AdminAppSettingsSection(
                        config = state.appSettings,
                        isBusy = state.isBusy,
                        onSave = onSaveAppSettings,
                    )
                }

                AdminSection.LOGS -> item {
                    AdminLogsSection(
                        auditLogs = state.adminAuditLogs,
                        legacyLogs = state.adminLogs,
                    )
                }
            }
        }
    }

    if (showProofDialog) {
        ProofViewerDialog(
            base64Data = state.proofImageBase64,
            isLoading = state.isLoadingProof,
            onDismiss = {
                showProofDialog = false
                onClearProof()
            },
        )
    }

    selectedUser?.let { user ->
        val userRequests = state.allRequests.filter { it.uid == user.uid }
        AdminUserDetailDialog(
            user = user,
            userRequests = userRequests,
            userActivity = state.selectedUserActivity,
            userHistory = state.selectedUserHistory,
            isBusy = state.isBusy,
            onGrantPremium = { planName, planId, days, lifetime, reason, source ->
                onGrantPremium(user, planName, planId, days, lifetime, reason, source)
                selectedUserId = null
            },
            onGrantComplimentary = { days, lifetime, reason ->
                onGrantComplimentary(user, days, lifetime, reason)
                selectedUserId = null
            },
            onSetExpiryDate = { expiryMillis, reason ->
                onSetExpiryDate(user, expiryMillis, reason)
                selectedUserId = null
            },
            onSetFree = { reason ->
                onSetFree(user, reason)
                selectedUserId = null
            },
            onToggleSuspend = { suspend, reason ->
                onSetSuspended(user, suspend, reason)
                selectedUserId = null
            },
            onCustomizeAccess = { newStatus, planId, planName, lifetime, expiryMillis, suspended, schedSuspendMs, clearSched, reason, source ->
                onCustomizeAccess(user, newStatus, planId, planName, lifetime, expiryMillis, suspended, schedSuspendMs, clearSched, reason, source)
                selectedUserId = null
            },
            onDismiss = { selectedUserId = null },
        )
    }
}

private fun remainingDaysFromMillis(expiryMillis: Long, nowMillis: Long): Long? {
    if (expiryMillis <= 0L) return null
    val diff = expiryMillis - nowMillis
    return if (diff <= 0L) 0L else ceil(diff.toDouble() / (24.0 * 60.0 * 60.0 * 1000.0)).toLong()
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AdminUserDetailDialog(
    user: MembershipUser,
    userRequests: List<PaymentRequest>,
    userActivity: List<AccountActivityEntry>,
    userHistory: List<MembershipHistoryEntry>,
    isBusy: Boolean,
    onGrantPremium: (String, String, Long, Boolean, String, SubscriptionSource) -> Unit,
    onGrantComplimentary: (Long, Boolean, String) -> Unit,
    onSetExpiryDate: (Long, String) -> Unit,
    onSetFree: (String) -> Unit,
    onToggleSuspend: (Boolean, String) -> Unit,
    onCustomizeAccess: (
        newStatus: MembershipStatus,
        planId: String,
        planName: String,
        lifetime: Boolean,
        expiryMillis: Long?,
        suspended: Boolean,
        scheduledSuspendAtMillis: Long?,
        clearScheduledSuspend: Boolean,
        reason: String,
        source: SubscriptionSource,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    val emerald = Color(0xFF059669)
    val indigo = Color(0xFF4F46E5)
    val amber = Color(0xFFD97706)
    val crimson = Color(0xFFDC2626)
    val violet = Color(0xFF7C3AED)
    val teal = Color(0xFF0D9488)

    val initialMode = remember(user.uid, user.membershipStatus, user.lifetime, user.planId) {
        when {
            user.lifetime -> "LIFETIME"
            user.statusEnum == MembershipStatus.TRIAL -> "TRIAL"
            user.planId.equals("yearly", ignoreCase = true) -> "YEARLY"
            user.planId.equals("monthly", ignoreCase = true) -> "MONTHLY"
            user.statusEnum == MembershipStatus.PREMIUM || user.statusEnum == MembershipStatus.EXPIRED -> "CUSTOM"
            else -> "FREE"
        }
    }

    var selectedMode by remember(user.uid) { mutableStateOf(initialMode) }
    var customDays by remember(user.uid) { mutableStateOf("30") }
    var selectedExpiryMillis by remember(user.uid) {
        mutableStateOf(
            when {
                user.expiryAt != null -> user.expiryAt.toDate().time
                user.trialExpiryAt != null -> user.trialExpiryAt.toDate().time
                else -> System.currentTimeMillis() + 30L * 24L * 60L * 60L * 1000L
            },
        )
    }
    var scheduledSuspendMillis by remember(user.uid) {
        mutableStateOf(user.scheduledSuspendAt?.toDate()?.time)
    }
    var clearScheduledFlag by remember(user.uid) { mutableStateOf(false) }
    var suspendImmediately by remember(user.uid) { mutableStateOf(user.suspended) }
    var customReason by remember(user.uid) { mutableStateOf(user.suspendReason) }

    var showExpiryPicker by remember { mutableStateOf(false) }
    var showSuspendDatePicker by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<PendingAdminAction?>(null) }
    var actionReason by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()
    val now = System.currentTimeMillis()
    val trialLeft = remainingDaysFromMillis(user.trialExpiryAt?.toDate()?.time ?: 0L, now)
    val dayMs = 24L * 60L * 60L * 1000L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(user.batvioUserId.ifBlank { "BATVIO User" }, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MembershipStatusBadge(user.statusEnum, lifetime = user.lifetime)
                    Text(user.sourceEnum.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("UID: ${user.uid}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                Text("Plan: ${user.planName.ifBlank { "Free" }}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Text("Registered: ${formatMembershipDate(user.registrationDate?.toDate()?.time ?: 0L)}", style = MaterialTheme.typography.labelSmall)
                Text("Last Login/Active: ${formatMembershipDate(user.lastActiveAt?.toDate()?.time ?: 0L)}", style = MaterialTheme.typography.labelSmall)
                user.trialStartAt?.let {
                    Text("Trial Started: ${formatMembershipDateShort(it.toDate().time)}", style = MaterialTheme.typography.labelSmall)
                }
                user.trialExpiryAt?.let {
                    Text("Trial Expires: ${formatMembershipDateShort(it.toDate().time)} (${trialLeft ?: 0}d left)", style = MaterialTheme.typography.labelSmall)
                }
                if (!user.lifetime && user.expiryAt != null) {
                    Text("Premium Expires: ${formatMembershipDateShort(user.expiryAt.toDate().time)}", style = MaterialTheme.typography.labelSmall)
                }
                user.scheduledSuspendAt?.let {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = amber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, amber.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = amber, modifier = Modifier.size(16.dp))
                            Text(
                                "Scheduled Suspend: ${formatMembershipDateShort(it.toDate().time)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = amber,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (user.suspendReason.isNotBlank()) {
                    Text(
                        "Suspend Note: ${user.suspendReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = crimson,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text("Payments Submitted: ${userRequests.size}", style = MaterialTheme.typography.labelSmall)

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Privacy-Safe Usage Analytics", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Finance Entries: ${user.financeEntryCount} • Business Entries: ${user.businessEntryCount}\nBusiness Profiles: ${user.businessProfileCount} • Assistant Events: ${user.assistantUsageCount}",
                    style = MaterialTheme.typography.bodySmall,
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Full Access & Schedule Customizer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = indigo)
                Text(
                    "Edit Lifetime, Monthly, Yearly, Custom Days, Trial, Free, exact expiry date, or schedule suspension on any date.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val modeOptions = listOf(
                    "LIFETIME" to Triple("Lifetime", violet, Icons.Filled.WorkspacePremium),
                    "MONTHLY" to Triple("Monthly", indigo, Icons.Filled.CalendarToday),
                    "YEARLY" to Triple("Yearly", teal, Icons.Filled.CalendarToday),
                    "CUSTOM" to Triple("Custom", emerald, Icons.Filled.Edit),
                    "TRIAL" to Triple("Trial", amber, Icons.Filled.Schedule),
                    "FREE" to Triple("Free", Color(0xFF64748B), Icons.Filled.Block),
                )

                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    modeOptions.forEach { (modeKey, meta) ->
                        val (label, chipColor, chipIcon) = meta
                        val isSelected = selectedMode == modeKey
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedMode = modeKey
                                when (modeKey) {
                                    "MONTHLY" -> {
                                        customDays = "30"
                                        selectedExpiryMillis = now + 30L * dayMs
                                    }
                                    "YEARLY" -> {
                                        customDays = "365"
                                        selectedExpiryMillis = now + 365L * dayMs
                                    }
                                    "TRIAL" -> {
                                        customDays = "14"
                                        selectedExpiryMillis = now + 14L * dayMs
                                    }
                                }
                            },
                            label = {
                                Text(
                                    label,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            leadingIcon = {
                                Icon(chipIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                            ),
                            modifier = Modifier.testTag("admin_mode_chip_${modeKey.lowercase()}"),
                        )
                    }
                }

                if (selectedMode != "LIFETIME" && selectedMode != "FREE") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = indigo.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, indigo.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "Expiry Date: ${formatMembershipDateShort(selectedExpiryMillis)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = indigo,
                            )
                            Button(
                                onClick = { showExpiryPicker = true },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = amber, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("admin_pick_expiry_button"),
                            ) {
                                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Pick Exact Expiry Date", fontWeight = FontWeight.Bold)
                            }
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(7L, 15L, 30L, 90L, 365L).forEach { days ->
                                    Button(
                                        onClick = {
                                            customDays = days.toString()
                                            selectedExpiryMillis = now + days * dayMs
                                        },
                                        enabled = !isBusy,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (days == 365L) teal else indigo,
                                            contentColor = Color.White,
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("+${days}d", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = customDays,
                                    onValueChange = {
                                        val digits = it.filter(Char::isDigit).take(4)
                                        customDays = digits
                                        digits.toLongOrNull()?.takeIf { d -> d > 0L }?.let { d ->
                                            selectedExpiryMillis = now + d * dayMs
                                        }
                                    },
                                    label = { Text("Days from today") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Scheduled Suspension & Immediate Suspend Switch
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = crimson.copy(alpha = 0.06f),
                    border = BorderStroke(1.dp, crimson.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Immediate Suspend", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = crimson)
                                Text(
                                    if (suspendImmediately) "User will be suspended now" else "Account stays active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = suspendImmediately,
                                onCheckedChange = { suspendImmediately = it },
                                modifier = Modifier.testTag("admin_suspend_switch"),
                            )
                        }

                        HorizontalDivider(color = crimson.copy(alpha = 0.16f))

                        Text(
                            text = if (scheduledSuspendMillis != null && !clearScheduledFlag) {
                                "Scheduled Suspend Date: ${formatMembershipDateShort(scheduledSuspendMillis!!)}"
                            } else {
                                "Scheduled Suspend Date: Not scheduled"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = amber,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { showSuspendDatePicker = true },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = amber, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_schedule_suspend_button"),
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Schedule Suspend", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            if (scheduledSuspendMillis != null && !clearScheduledFlag) {
                                Button(
                                    onClick = {
                                        scheduledSuspendMillis = null
                                        clearScheduledFlag = true
                                    },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = Color.White),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Clear", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customReason,
                            onValueChange = { customReason = it.take(300) },
                            label = { Text("Reason / Audit Note") },
                            placeholder = { Text("e.g., Paid monthly plan, or suspend on 15th") },
                            modifier = Modifier.fillMaxWidth().testTag("admin_custom_reason_input"),
                            minLines = 1,
                            maxLines = 2,
                        )
                    }
                }

                val needsSuspendReason = suspendImmediately || (scheduledSuspendMillis != null && !clearScheduledFlag)
                val reasonTooShort = needsSuspendReason && customReason.trim().length < 3
                if (reasonTooShort) {
                    Text(
                        text = "Enter at least 3 characters in Reason / Audit Note to suspend or schedule suspension.",
                        style = MaterialTheme.typography.labelSmall,
                        color = crimson,
                        fontWeight = FontWeight.Medium,
                    )
                }

                // Primary Save Custom Access Button
                Button(
                    onClick = {
                        val status = when {
                            suspendImmediately -> MembershipStatus.SUSPENDED
                            selectedMode == "LIFETIME" -> MembershipStatus.PREMIUM
                            selectedMode == "MONTHLY" || selectedMode == "YEARLY" || selectedMode == "CUSTOM" -> MembershipStatus.PREMIUM
                            selectedMode == "TRIAL" -> MembershipStatus.TRIAL
                            else -> MembershipStatus.FREE
                        }
                        val planId = when (selectedMode) {
                            "LIFETIME" -> "lifetime"
                            "MONTHLY" -> "monthly"
                            "YEARLY" -> "yearly"
                            "CUSTOM" -> "custom"
                            "TRIAL" -> "trial"
                            else -> "free"
                        }
                        val planName = when (selectedMode) {
                            "LIFETIME" -> "Lifetime Premium"
                            "MONTHLY" -> "Monthly Premium"
                            "YEARLY" -> "Yearly Premium"
                            "CUSTOM" -> "Custom Premium"
                            "TRIAL" -> "14-Day Free Trial"
                            else -> "Free"
                        }
                        val isLifetime = selectedMode == "LIFETIME"
                        val exp = when (selectedMode) {
                            "LIFETIME", "FREE" -> null
                            else -> selectedExpiryMillis
                        }
                        val reasonText = customReason.trim().ifBlank { "Updated access to $planName" }
                        onCustomizeAccess(
                            status,
                            planId,
                            planName,
                            isLifetime,
                            exp,
                            suspendImmediately,
                            if (clearScheduledFlag) null else scheduledSuspendMillis,
                            clearScheduledFlag,
                            reasonText,
                            SubscriptionSource.ADMIN_ACTIVATED,
                        )
                    },
                    enabled = !isBusy && !reasonTooShort,
                    colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("admin_save_custom_access_button"),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Save Customized Access", fontWeight = FontWeight.ExtraBold)
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Quick Actions", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            pendingAction = PendingAdminAction(
                                title = "Grant Complimentary (30d)",
                                description = "Grant complimentary 30-day access to ${user.batvioUserId}.",
                                onConfirm = { reason -> onGrantComplimentary(30L, false, reason) },
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = indigo, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Comp +30d", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            pendingAction = PendingAdminAction(
                                title = "Grant Lifetime Premium",
                                description = "Grant permanent Lifetime Premium to ${user.batvioUserId}.",
                                onConfirm = { reason ->
                                    onGrantPremium("Lifetime Premium", "lifetime", 0L, true, reason, SubscriptionSource.ADMIN_ACTIVATED)
                                },
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = violet, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Lifetime", fontWeight = FontWeight.Bold) }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            pendingAction = PendingAdminAction(
                                title = "Revoke Premium",
                                description = "Revoke Premium for ${user.batvioUserId}. Their financial data remains untouched.",
                                isDestructive = true,
                                onConfirm = { reason -> onSetFree(reason) },
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = amber, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Set Free", fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            val suspending = !user.suspended
                            pendingAction = PendingAdminAction(
                                title = if (suspending) "Suspend Account" else "Reactivate Account",
                                description = if (suspending) {
                                    "Suspend ${user.batvioUserId}? Their local financial data will NOT be deleted, and their previous plan will be preserved for reactivation."
                                } else {
                                    "Reactivate ${user.batvioUserId}? Their previous Lifetime/Monthly/Trial plan and expiry will be restored."
                                },
                                isDestructive = suspending,
                                onConfirm = { reason -> onToggleSuspend(suspending, reason) },
                            )
                        },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (user.suspended) emerald else crimson,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_quick_suspend_toggle"),
                    ) { Text(if (user.suspended) "Reactivate" else "Suspend", fontWeight = FontWeight.Bold) }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Membership History", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (userHistory.isEmpty()) {
                    Text(
                        "No membership history entries yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    userHistory.take(8).forEach { entry ->
                        Text(
                            text = "• ${entry.action.replace('_', ' ')} (${entry.previousStatus} → ${entry.newStatus}) — ${formatMembershipDate(entry.createdAt?.toDate()?.time ?: 0L)}" +
                                if (entry.note.isNotBlank()) " • ${entry.note}" else "",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Login & Account Activity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                if (userActivity.isEmpty()) {
                    Text(
                        "No recent cloud activity events recorded yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    userActivity.take(10).forEach { act ->
                        Text(
                            text = "• ${act.eventType.replace('_', ' ')} — ${formatMembershipDate(act.createdAt?.toDate()?.time ?: 0L)}" +
                                if (act.detail.isNotBlank()) " (${act.detail})" else "",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )

    if (showExpiryPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = selectedExpiryMillis)
        DatePickerDialog(
            onDismissRequest = { showExpiryPicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedExpiryMillis = it }
                        showExpiryPicker = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = indigo, contentColor = Color.White),
                ) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showExpiryPicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState, title = { Text("Select Expiry Date", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold) })
        }
    }

    if (showSuspendDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = scheduledSuspendMillis ?: (now + 7L * dayMs),
        )
        DatePickerDialog(
            onDismissRequest = { showSuspendDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            scheduledSuspendMillis = it
                            clearScheduledFlag = false
                        }
                        showSuspendDatePicker = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = amber, contentColor = Color.White),
                ) { Text("Schedule") }
            },
            dismissButton = {
                TextButton(onClick = { showSuspendDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState, title = { Text("Schedule Suspend Date", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold) })
        }
    }

    pendingAction?.let { action ->
        AlertDialog(
            onDismissRequest = {
                pendingAction = null
                actionReason = ""
            },
            title = { Text(action.title, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(action.description, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = actionReason,
                        onValueChange = { actionReason = it.take(300) },
                        label = { Text("Reason (recorded in Audit Log)") },
                        modifier = Modifier.fillMaxWidth().testTag("admin_action_reason_input"),
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                val requiresReason = action.isDestructive && actionReason.trim().length < 3
                Button(
                    onClick = {
                        val r = actionReason.trim().ifBlank { action.title }
                        pendingAction = null
                        actionReason = ""
                        action.onConfirm(r)
                    },
                    enabled = !requiresReason,
                    colors = if (action.isDestructive) {
                        ButtonDefaults.buttonColors(containerColor = fin.expense, contentColor = Color.White)
                    } else {
                        ButtonDefaults.buttonColors(containerColor = emerald, contentColor = Color.White)
                    },
                    modifier = Modifier.testTag("admin_action_confirm_button"),
                ) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingAction = null
                        actionReason = ""
                    }
                ) { Text("Cancel") }
            },
        )
    }
}

