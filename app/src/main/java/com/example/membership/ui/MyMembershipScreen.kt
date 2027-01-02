package com.example.membership.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.membership.AdminAccessStatus
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUiState
import com.example.membership.PaymentRequestStatus
import com.example.ui.components.BatvioActionButton
import com.example.ui.components.BatvioIconBadge
import com.example.ui.components.BatvioOutlinedActionButton
import com.example.ui.components.BatvioStatusBanner
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors
import com.example.util.indexedStableKey

@Composable
fun MyMembershipScreen(
    state: MembershipUiState,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onOpenUpgrade: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onVerifyAdmin: () -> Unit = onRefreshClick,
    onMarkNotificationRead: (String) -> Unit = {},
    onDeleteAccountClick: () -> Unit = {},
    onDismissBanner: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val fin = LocalFinanceColors.current
    var showContactDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    val displayUserId = state.userProfile?.batvioUserId?.takeIf { it.isNotBlank() }
        ?: state.cachedSnapshot.batvioUserId.takeIf { it.isNotBlank() }
    val effectiveStatus = state.entitlement.status
    val planName = state.userProfile?.planName?.takeIf { it.isNotBlank() }
        ?: state.cachedSnapshot.planName.takeIf { it.isNotBlank() }
        ?: if (effectiveStatus == MembershipStatus.FREE) "Free Plan" else "—"
    val regDate = state.userProfile?.registrationDate?.toDate()?.time
        ?: state.cachedSnapshot.registrationDateMillis
    val actDate = state.userProfile?.activatedAt?.toDate()?.time
        ?: state.cachedSnapshot.activatedAtMillis
    val expDate = when {
        state.entitlement.isTrial -> state.userProfile?.trialExpiryAt?.toDate()?.time
            ?: state.cachedSnapshot.trialExpiryAtMillis
        state.isTrialExpired -> state.userProfile?.trialExpiryAt?.toDate()?.time
            ?: state.cachedSnapshot.trialExpiryAtMillis
        else -> state.userProfile?.expiryAt?.toDate()?.time
            ?: state.cachedSnapshot.expiryAtMillis
    }
    val trialStartDate = state.userProfile?.trialStartAt?.toDate()?.time
        ?: state.cachedSnapshot.trialStartAtMillis
    val latestReq = state.ownRequests.firstOrNull()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("my_membership_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("membership_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "My Membership",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onRefreshClick,
                            modifier = Modifier.testTag("membership_refresh_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Sync membership")
                        }
                        if (state.isSignedIn) {
                            IconButton(
                                onClick = onSignOutClick,
                                modifier = Modifier.testTag("membership_sign_out_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out")
                            }
                        }
                    }
                }
            }

            if (state.bannerMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = fin.income.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, fin.income.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.bannerMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = fin.income,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onDismissBanner) { Text("OK") }
                        }
                    }
                }
            }

            if (state.errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = fin.expense.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, fin.expense.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = fin.expense,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onDismissError) { Text("Dismiss") }
                        }
                    }
                }
            }

            if (state.entitlement.offlineNotice != null || !state.isOnline) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFD97706).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = Color(0xFFB45309))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.entitlement.offlineNotice ?: "You are offline. Personal & Business finance work normally.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E),
                                    fontWeight = FontWeight.Medium,
                                )
                                if (state.cachedSnapshot.lastVerifiedServerMillis > 0L) {
                                    Text(
                                        text = "Last verified: ${formatMembershipDate(state.cachedSnapshot.lastVerifiedServerMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF92400E).copy(alpha = 0.85f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!state.isSignedIn) {
                item {
                    GlassCard(cornerRadius = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, fin.deepBlue))),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                            Text(
                                text = "Get Your BATVIO User ID",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Sign in with Google only for membership ID, recovery across devices, and Premium activation. Your Personal Finance and Business records always stay private on your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = onSignInClick,
                                enabled = !state.isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("membership_google_sign_in_button"),
                            ) {
                                if (state.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text("Sign in with Google")
                                }
                            }
                        }
                    }
                }
            } else {
                // Hero User ID + Membership Status Card
                item {
                    GlassCard(cornerRadius = 24.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "BATVIO USER ID",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                                MembershipStatusBadge(
                                    status = effectiveStatus,
                                    lifetime = state.entitlement.isLifetime,
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = displayUserId ?: if (state.isLoading) "Assigning..." else "Sync pending",
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("membership_user_id_text"),
                                    )
                                    if (displayUserId != null) {
                                        IconButton(
                                            onClick = { copyTextToClipboard(context, "BATVIO User ID", displayUserId) },
                                            modifier = Modifier.testTag("copy_user_id_button"),
                                        ) {
                                            Icon(
                                                Icons.Filled.ContentCopy,
                                                contentDescription = "Copy User ID",
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = state.authEmail.ifBlank { state.cachedSnapshot.email },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            if (state.authUid.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = fin.glassSurfaceSecondary,
                                    border = BorderStroke(1.dp, fin.glassBorder),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "FIREBASE AUTH UID",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = state.authUid,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.testTag("membership_auth_uid_text"),
                                            )
                                        }
                                        IconButton(
                                            onClick = { copyTextToClipboard(context, "Firebase Auth UID", state.authUid) },
                                            modifier = Modifier.testTag("copy_auth_uid_button"),
                                        ) {
                                            Icon(
                                                Icons.Filled.ContentCopy,
                                                contentDescription = "Copy Firebase Auth UID",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            InfoRow("Subscription Status", state.subscriptionSummary.displayLabel)
                            InfoRow("Current Plan", planName)
                            if (state.subscriptionSummary.billingCycle != "NONE") {
                                InfoRow("Billing Cycle", state.subscriptionSummary.billingCycle)
                            }
                            InfoRow("Registration Date", formatMembershipDateShort(regDate))
                            if (trialStartDate > 0L) {
                                InfoRow("Trial Started", formatMembershipDateShort(trialStartDate))
                            }
                            if (actDate > 0L) {
                                InfoRow("Activated On", formatMembershipDateShort(actDate))
                            }
                            InfoRow(
                                if (state.entitlement.isTrial || state.isTrialExpired) "Trial Expiry" else "Expiry Date",
                                when {
                                    state.entitlement.isLifetime -> "No Expiry (Lifetime)"
                                    expDate > 0L -> formatMembershipDateShort(expDate)
                                    else -> "—"
                                },
                            )
                            if (state.entitlement.remainingDays != null &&
                                (effectiveStatus == MembershipStatus.PREMIUM || effectiveStatus == MembershipStatus.TRIAL)
                            ) {
                                InfoRow("Days Remaining", "${state.entitlement.remainingDays} day(s)")
                            }
                            if (state.isTrialExpired) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = fin.expense.copy(alpha = 0.1f),
                                    border = BorderStroke(1.dp, fin.expense.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Your 14-day free trial has ended. Your saved Personal & Business financial records remain completely safe and accessible.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fin.expense,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }
                            if (latestReq != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Latest Payment Request",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    RequestStatusBadge(latestReq.statusEnum)
                                }
                                if (latestReq.statusEnum == PaymentRequestStatus.REJECTED && latestReq.rejectReason.isNotBlank()) {
                                    Text(
                                        text = "Reason: ${latestReq.rejectReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fin.expense,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onOpenUpgrade,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (effectiveStatus == MembershipStatus.PREMIUM && state.entitlement.isLifetime) {
                                            Color(0xFF4F46E5)
                                        } else {
                                            Color(0xFF059669)
                                        },
                                        contentColor = Color.White,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("upgrade_premium_button"),
                                ) {
                                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(
                                        text = when {
                                            effectiveStatus == MembershipStatus.PREMIUM && state.entitlement.isLifetime -> "View Plans & Requests"
                                            effectiveStatus == MembershipStatus.PREMIUM -> "Renew / Change Paid Plan"
                                            effectiveStatus == MembershipStatus.EXPIRED -> "Buy / Request Paid Plan"
                                            else -> "Buy / Request Paid Plan"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "Submit your plan request here — it goes directly to the Admin Panel for quick approval.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { showContactDialog = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF4F46E5).copy(alpha = 0.14f),
                                        contentColor = Color(0xFF4F46E5),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("contact_admin_button"),
                                ) {
                                    Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text("Contact Admin", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // Transparent role-based Admin Panel entry & status feedback
                when {
                    state.isAdmin -> item {
                        GlassCard(
                            cornerRadius = 22.dp,
                            onClick = onOpenAdminPanel,
                            modifier = Modifier.testTag("open_admin_panel_card"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(fin.deepBlue, MaterialTheme.colorScheme.primary))),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = Color.White)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "BATVIO Admin Panel",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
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
                                        text = "${state.analytics.totalUsers} users • ${state.analytics.pendingRequests} pending payment(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    state.adminAccessStatus == AdminAccessStatus.CHECKING -> item {
                        GlassCard(cornerRadius = 20.dp, secondary = true) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Verifying Admin Access…", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = "Checking role in ${state.firebaseDatabaseId.ifBlank { "Firestore" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    state.adminAccessStatus in setOf(
                        AdminAccessStatus.NETWORK_ERROR,
                        AdminAccessStatus.PERMISSION_DENIED,
                        AdminAccessStatus.INACTIVE,
                        AdminAccessStatus.INVALID_ROLE,
                        AdminAccessStatus.CONFIG_ERROR,
                    ) -> item {
                        val isNetErr = state.adminAccessStatus == AdminAccessStatus.NETWORK_ERROR
                        val tint = if (isNetErr) fin.warning else fin.expense
                        val bg = if (isNetErr) fin.warningContainer else fin.expenseContainer
                        BatvioStatusBanner(
                            title = "Admin Check: ${state.adminAccessStatus.label}",
                            message = buildString {
                                append(state.adminAccessMessage.ifBlank { "Unable to verify Admin role." })
                                if (state.firebaseDatabaseId.isNotBlank()) {
                                    append("\nDB: ${state.firebaseDatabaseId}")
                                }
                            },
                            icon = if (isNetErr) Icons.Filled.CloudOff else Icons.Filled.AdminPanelSettings,
                            tint = tint,
                            containerColor = bg,
                            actionLabel = "Retry Verify",
                            onAction = onVerifyAdmin,
                        )
                    }

                    else -> item {
                        TextButton(
                            onClick = onVerifyAdmin,
                            modifier = Modifier.testTag("verify_admin_access_button"),
                        ) {
                            Icon(
                                Icons.Filled.AdminPanelSettings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Check Admin Role Access",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }

                if (state.ownNotifications.isNotEmpty()) {
                    item {
                        val unreadCount = state.ownNotifications.count { !it.read }
                        Text(
                            text = if (unreadCount > 0) "Notifications ($unreadCount unread)" else "Notifications",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    itemsIndexed(state.ownNotifications.take(6), key = { idx, it -> indexedStableKey("notif", it.docId, idx) }) { _, notif ->
                        GlassCard(cornerRadius = 16.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = notif.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (notif.read) FontWeight.Medium else FontWeight.Bold,
                                    )
                                    Text(
                                        text = notif.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (!notif.read && notif.docId.isNotBlank()) {
                                    TextButton(
                                        onClick = { onMarkNotificationRead(notif.docId) },
                                        modifier = Modifier.testTag("mark_notif_read_${notif.docId}"),
                                    ) { Text("Read") }
                                }
                            }
                        }
                    }
                }

                if (state.ownRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "My Payment Requests",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    itemsIndexed(state.ownRequests, key = { idx, it -> indexedStableKey("req", it.docId, idx) }) { _, req ->
                        GlassCard(cornerRadius = 18.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(req.planName, fontWeight = FontWeight.Bold)
                                    RequestStatusBadge(req.statusEnum)
                                }
                                Text(
                                    text = "${formatPkr(req.amountPkr)} • ${req.methodEnum.label} • Ref: ${req.transactionRef}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = formatMembershipDate(req.createdAt?.toDate()?.time ?: 0L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (req.rejectReason.isNotBlank()) {
                                    Text(
                                        text = "Admin note: ${req.rejectReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fin.expense,
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.ownHistory.isNotEmpty()) {
                    item {
                        Text(
                            text = "Membership History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    itemsIndexed(state.ownHistory.take(10), key = { idx, it -> indexedStableKey("hist", it.docId, idx) }) { _, entry ->
                        GlassCard(cornerRadius = 16.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${entry.action.replace('_', ' ')} • ${entry.newStatus}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (entry.note.isNotBlank()) {
                                    Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    text = formatMembershipDate(entry.createdAt?.toDate()?.time ?: 0L),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item {
                    GlassCard(cornerRadius = 18.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Account Privacy & Deletion",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Deleting your cloud sign-in removes your Firebase Auth login and local membership cache only. Your offline Personal Finance and Business records stay safely on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(
                                onClick = { showDeleteAccountDialog = true },
                                enabled = !state.isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("delete_cloud_account_button"),
                            ) {
                                Icon(
                                    Icons.Filled.DeleteForever,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Delete Cloud Account", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Cloud Account?") },
            text = {
                Text(
                    "This permanently deletes your Firebase Google Sign-In account and clears membership session cache from this device.\n\n" +
                        "Your offline Personal Finance and Business Room databases will NOT be deleted."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccountClick()
                    },
                    modifier = Modifier.testTag("confirm_delete_cloud_account_button"),
                ) {
                    Text("Delete Account", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showContactDialog) {
        val ps = state.paymentSettings
        AlertDialog(
            onDismissRequest = { showContactDialog = false },
            title = { Text("Contact BATVIO Admin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ps.contactNote.ifBlank { "Share your BATVIO User ID for payment verification or support." })
                    if (displayUserId != null) {
                        Text("Your ID: $displayUserId", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                    if (ps.contactPhone.isNotBlank()) {
                        Text("Phone / WhatsApp: ${ps.contactPhone}", fontWeight = FontWeight.Medium)
                    }
                    if (ps.contactEmail.isNotBlank()) {
                        Text("Email: ${ps.contactEmail}", fontWeight = FontWeight.Medium)
                    }
                }
            },
            confirmButton = {
                if (displayUserId != null) {
                    TextButton(onClick = {
                        copyTextToClipboard(context, "BATVIO User ID", displayUserId)
                        showContactDialog = false
                    }) { Text("Copy My ID") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
