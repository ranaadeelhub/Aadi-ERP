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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUiState
import com.example.membership.MembershipUser
import com.example.membership.PaymentRequest
import com.example.membership.PaymentRequestStatus
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors

enum class AdminSection(val label: String) {
    DASHBOARD("Dashboard"),
    ALL_USERS("All Users"),
    FREE_USERS("Free Users"),
    PREMIUM_USERS("Premium"),
    PAYMENT_REQUESTS("Requests"),
    EXPIRED("Expired"),
    PLANS("Plans"),
    PAYMENT_SETTINGS("Payment"),
    LOGS("Logs"),
}

@Composable
fun AdminPanelScreen(
    state: MembershipUiState,
    onApproveRequest: (PaymentRequest) -> Unit,
    onRejectRequest: (PaymentRequest, String) -> Unit,
    onLoadProof: (String) -> Unit,
    onClearProof: () -> Unit,
    onGrantPremium: (MembershipUser, String, String, Long, Boolean) -> Unit,
    onSetFree: (MembershipUser, String) -> Unit,
    onSetSuspended: (MembershipUser, Boolean, String) -> Unit,
    onSavePlan: (com.example.membership.MembershipPlan) -> Unit,
    onSeedPlans: () -> Unit,
    onSavePaymentSettings: (com.example.membership.PaymentSettings) -> Unit,
    onDismissBanner: () -> Unit,
    onDismissError: () -> Unit,
    onBack: () -> Unit,
) {
    // Defense-in-depth UI gate (Firestore security rules enforce the real authorization server-side)
    if (!state.isAdmin) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            GlassCard(cornerRadius = 22.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Admin Access Required", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("This section is restricted to the authorized BATVIO Admin account.", style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onBack) { Text("Back") }
                }
            }
        }
        return
    }

    val fin = LocalFinanceColors.current
    var activeSection by remember { mutableStateOf(AdminSection.DASHBOARD) }
    var searchQuery by remember { mutableStateOf("") }
    var requestFilter by remember { mutableStateOf<PaymentRequestStatus?>(PaymentRequestStatus.PENDING) }
    var selectedUser by remember { mutableStateOf<MembershipUser?>(null) }
    var showProofDialog by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val filteredUsers = remember(state.allUsers, activeSection, searchQuery) {
        val base = when (activeSection) {
            AdminSection.FREE_USERS -> state.allUsers.filter {
                !it.suspended && it.statusEnum in setOf(MembershipStatus.FREE, MembershipStatus.PENDING, MembershipStatus.REJECTED)
            }
            AdminSection.PREMIUM_USERS -> state.allUsers.filter {
                val exp = it.expiryAt?.toDate()?.time ?: 0L
                !it.suspended && it.statusEnum == MembershipStatus.PREMIUM && (it.lifetime || exp == 0L || exp > now)
            }
            AdminSection.EXPIRED -> state.allUsers.filter {
                val exp = it.expiryAt?.toDate()?.time ?: 0L
                it.statusEnum == MembershipStatus.EXPIRED ||
                    (it.statusEnum == MembershipStatus.PREMIUM && !it.lifetime && exp in 1..now)
            }
            else -> state.allUsers
        }
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) base else base.filter {
            it.batvioUserId.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.displayName.lowercase().contains(q)
        }
    }

    val filteredRequests = remember(state.allRequests, requestFilter) {
        if (requestFilter == null) state.allRequests else state.allRequests.filter { it.statusEnum == requestFilter }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text("BATVIO Admin Panel", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${state.authEmail} • Verified Admin",
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.income,
                        )
                    }
                }
            }

            if (state.bannerMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = fin.income.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, fin.income.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(state.bannerMessage, style = MaterialTheme.typography.bodySmall, color = fin.income, modifier = Modifier.weight(1f))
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
                        border = BorderStroke(1.dp, fin.expense.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(state.errorMessage, style = MaterialTheme.typography.bodySmall, color = fin.expense, modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismissError) { Text("Dismiss") }
                        }
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AdminSection.entries) { section ->
                        val badge = if (section == AdminSection.PAYMENT_REQUESTS && state.analytics.pendingRequests > 0) {
                            " (${state.analytics.pendingRequests})"
                        } else ""
                        FilterChip(
                            selected = activeSection == section,
                            onClick = { activeSection = section },
                            label = { Text("${section.label}$badge") },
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
                AdminSection.FREE_USERS,
                AdminSection.PREMIUM_USERS,
                AdminSection.EXPIRED -> {
                    item {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            placeholder = { Text("Search by BAT-100001, name, or email") },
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
                        items(filteredUsers, key = { it.uid }) { user ->
                            GlassCard(
                                cornerRadius = 18.dp,
                                onClick = { selectedUser = user },
                                modifier = Modifier.testTag("admin_user_card_${user.batvioUserId}"),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = user.batvioUserId,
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
                                        text = "Plan: ${user.planName.ifBlank { "Free" }} • Reg: ${formatMembershipDateShort(user.registrationDate?.toDate()?.time ?: 0L)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                AdminSection.PAYMENT_REQUESTS -> {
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
                        items(filteredRequests, key = { it.docId }) { req ->
                            AdminPaymentRequestCard(
                                request = req,
                                isBusy = state.isBusy,
                                onViewScreenshot = {
                                    onLoadProof(req.docId)
                                    showProofDialog = true
                                },
                                onViewUser = {
                                    selectedUser = state.allUsers.firstOrNull { it.uid == req.uid }
                                },
                                onApprove = { onApproveRequest(req) },
                                onReject = { reason -> onRejectRequest(req, reason) },
                            )
                        }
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

                AdminSection.LOGS -> item {
                    AdminLogsSection(state.adminLogs)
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
            isBusy = state.isBusy,
            onGrantPremium = { planName, planId, days, lifetime ->
                onGrantPremium(user, planName, planId, days, lifetime)
                selectedUser = null
            },
            onSetFree = {
                onSetFree(user, "Reverted to Free by Admin")
                selectedUser = null
            },
            onToggleSuspend = { suspend ->
                onSetSuspended(user, suspend, if (suspend) "Suspended by Admin" else "Restored by Admin")
                selectedUser = null
            },
            onDismiss = { selectedUser = null },
        )
    }
}

@Composable
private fun AdminUserDetailDialog(
    user: MembershipUser,
    userRequests: List<PaymentRequest>,
    isBusy: Boolean,
    onGrantPremium: (String, String, Long, Boolean) -> Unit,
    onSetFree: () -> Unit,
    onToggleSuspend: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    var customDays by remember { mutableStateOf("30") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(user.batvioUserId, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                Text(user.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MembershipStatusBadge(user.statusEnum, lifetime = user.lifetime)
                Text("Plan: ${user.planName.ifBlank { "Free" }}", style = MaterialTheme.typography.bodySmall)
                Text("Registered: ${formatMembershipDate(user.registrationDate?.toDate()?.time ?: 0L)}", style = MaterialTheme.typography.labelSmall)
                Text("Last Active: ${formatMembershipDate(user.lastActiveAt?.toDate()?.time ?: 0L)}", style = MaterialTheme.typography.labelSmall)
                if (!user.lifetime && user.expiryAt != null) {
                    Text("Expires: ${formatMembershipDateShort(user.expiryAt.toDate().time)}", style = MaterialTheme.typography.labelSmall)
                }
                Text("Payments Submitted: ${userRequests.size}", style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.size(4.dp))
                Text("Manual Membership Controls", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customDays,
                        onValueChange = { customDays = it.filter(Char::isDigit).take(4) },
                        label = { Text("Days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val d = (customDays.toLongOrNull() ?: 30L).coerceAtLeast(1L)
                            onGrantPremium("Custom Premium ($d d)", "custom", d, false)
                        },
                        enabled = !isBusy,
                    ) { Text("Grant/Extend") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { onGrantPremium("Monthly Premium", "monthly", 30L, false) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text("+30d") }
                    OutlinedButton(onClick = { onGrantPremium("Yearly Premium", "yearly", 365L, false) }, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text("+365d") }
                }
                Button(
                    onClick = { onGrantPremium("Lifetime Premium", "lifetime", 0L, true) },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Grant Lifetime Premium") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onSetFree, enabled = !isBusy, modifier = Modifier.weight(1f)) { Text("Set Free") }
                    OutlinedButton(
                        onClick = { onToggleSuspend(!user.suspended) },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = fin.expense),
                        modifier = Modifier.weight(1f),
                    ) { Text(if (user.suspended) "Unsuspend" else "Suspend") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
