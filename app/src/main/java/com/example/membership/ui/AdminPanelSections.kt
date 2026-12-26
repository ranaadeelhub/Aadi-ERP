package com.example.membership.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.membership.AdminAnalyticsSummary
import com.example.membership.AdminLogEntry
import com.example.membership.ImageProofCompressor
import com.example.membership.MembershipPlan
import com.example.membership.PaymentRequest
import com.example.membership.PaymentRequestStatus
import com.example.membership.PaymentSettings
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors
import java.util.Locale

@Composable
fun AdminDashboardSection(analytics: AdminAnalyticsSummary) {
    val fin = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard("Total Users", "${analytics.totalUsers}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            KpiCard("Active (7d)", "${analytics.activeLast7Days}", fin.income, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard("Premium", "${analytics.premiumUsers}", Color(0xFF0F766E), Modifier.weight(1f))
            KpiCard("Pending Req", "${analytics.pendingRequests}", Color(0xFFB45309), Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard("Verified Revenue", formatPkr(analytics.totalRevenuePkr), fin.income, Modifier.weight(1f))
            KpiCard(
                "Conversion",
                String.format(Locale.US, "%.1f%%", analytics.conversionRatePercent),
                MaterialTheme.colorScheme.primary,
                Modifier.weight(1f),
            )
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("New Registrations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("Today", "${analytics.newToday}")
                    MiniStat("This Week", "${analytics.newThisWeek}")
                    MiniStat("This Month", "${analytics.newThisMonth}")
                    MiniStat("Approved Pay", "${analytics.approvedPayments}")
                }
            }
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Membership Distribution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                DistributionBarRow("Free Users", analytics.freeUsers, analytics.totalUsers, MaterialTheme.colorScheme.primary)
                DistributionBarRow("Pending Payment", analytics.pendingUsers, analytics.totalUsers, Color(0xFFD97706))
                DistributionBarRow("Premium Active (${analytics.lifetimeUsers} Lifetime)", analytics.premiumUsers, analytics.totalUsers, fin.income)
                DistributionBarRow("Expired", analytics.expiredUsers, analytics.totalUsers, fin.expense)
                DistributionBarRow("Suspended", analytics.suspendedUsers, analytics.totalUsers, MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    GlassCard(cornerRadius = 18.dp, modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = accent)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun AdminPaymentRequestCard(
    request: PaymentRequest,
    isBusy: Boolean,
    onViewScreenshot: () -> Unit,
    onViewUser: () -> Unit,
    onApprove: () -> Unit,
    onReject: (String) -> Unit,
) {
    val fin = LocalFinanceColors.current
    var showRejectDialog by remember { mutableStateOf(false) }
    var rejectReason by remember { mutableStateOf("") }

    GlassCard(cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = request.batvioUserId,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.primary,
                )
                RequestStatusBadge(request.statusEnum)
            }
            Text(
                text = "${request.planName} • ${formatPkr(request.amountPkr)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${request.methodEnum.label} • Ref: ${request.transactionRef}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "${request.userName} (${request.userEmail})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Submitted: ${formatMembershipDate(request.createdAt?.toDate()?.time ?: 0L)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (request.reviewedBy.isNotBlank()) {
                Text(
                    text = "Reviewed by ${request.reviewedBy}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (request.rejectReason.isNotBlank()) {
                Text("Reason: ${request.rejectReason}", style = MaterialTheme.typography.bodySmall, color = fin.expense)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (request.hasScreenshot) {
                    OutlinedButton(onClick = onViewScreenshot, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Screenshot")
                    }
                }
                OutlinedButton(onClick = onViewUser, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Profile")
                }
            }

            if (request.statusEnum == PaymentRequestStatus.PENDING) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = fin.income),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("approve_req_${request.docId}"),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Approve")
                    }
                    OutlinedButton(
                        onClick = { showRejectDialog = true },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = fin.expense),
                        border = BorderStroke(1.dp, fin.expense.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reject_req_${request.docId}"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Reject")
                    }
                }
            }
        }
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            title = { Text("Reject Payment Request") },
            text = {
                OutlinedTextField(
                    value = rejectReason,
                    onValueChange = { rejectReason = it.take(300) },
                    label = { Text("Reason (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRejectDialog = false
                    onReject(rejectReason)
                }) { Text("Reject", color = fin.expense) }
            },
            dismissButton = {
                TextButton(onClick = { showRejectDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
fun AdminPlansSection(
    plans: List<MembershipPlan>,
    isBusy: Boolean,
    onSeedDefaults: () -> Unit,
    onSavePlan: (MembershipPlan) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (plans.isEmpty()) {
            GlassCard(cornerRadius = 20.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("No Membership Plans Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Initialize Monthly, Yearly, and Lifetime templates with PKR 0 so you can set your real prices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onSeedDefaults,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("seed_default_plans_button"),
                    ) { Text("Create Default Plan Templates") }
                }
            }
        } else {
            plans.forEach { plan ->
                PlanEditorCard(plan = plan, isBusy = isBusy, onSave = onSavePlan)
            }
        }
    }
}

@Composable
private fun PlanEditorCard(
    plan: MembershipPlan,
    isBusy: Boolean,
    onSave: (MembershipPlan) -> Unit,
) {
    var name by remember(plan.planId, plan.name) { mutableStateOf(plan.name) }
    var description by remember(plan.planId, plan.description) { mutableStateOf(plan.description) }
    var priceStr by remember(plan.planId, plan.pricePkr) { mutableStateOf(plan.pricePkr.toString()) }
    var daysStr by remember(plan.planId, plan.durationDays) { mutableStateOf(plan.durationDays.toString()) }
    var lifetime by remember(plan.planId, plan.lifetime) { mutableStateOf(plan.lifetime) }
    var active by remember(plan.planId, plan.active) { mutableStateOf(plan.active) }
    var featuresText by remember(plan.planId, plan.features) { mutableStateOf(plan.features.joinToString("\n")) }

    GlassCard(cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Plan: ${plan.planId.uppercase()}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Active", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Plan Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = description, onValueChange = { description = it.take(240) }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it.filter(Char::isDigit).take(7) },
                    label = { Text("Price (PKR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = if (lifetime) "0" else daysStr,
                    onValueChange = { daysStr = it.filter(Char::isDigit).take(5) },
                    label = { Text("Days") },
                    enabled = !lifetime,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Lifetime (No Expiry)", style = MaterialTheme.typography.bodySmall)
                Switch(checked = lifetime, onCheckedChange = { lifetime = it })
            }
            OutlinedTextField(
                value = featuresText,
                onValueChange = { featuresText = it },
                label = { Text("Features (one per line)") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 5,
            )
            Button(
                onClick = {
                    onSave(
                        plan.copy(
                            name = name.ifBlank { plan.name },
                            description = description,
                            pricePkr = priceStr.toLongOrNull() ?: 0L,
                            durationDays = if (lifetime) 0L else (daysStr.toLongOrNull() ?: 30L).coerceAtLeast(1L),
                            lifetime = lifetime,
                            active = active,
                            features = featuresText.lines().map { it.trim() }.filter { it.isNotBlank() }.take(12),
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Save ${plan.name}")
            }
        }
    }
}

@Composable
fun AdminPaymentSettingsSection(
    settings: PaymentSettings,
    isBusy: Boolean,
    onSave: (PaymentSettings) -> Unit,
) {
    var bankName by remember(settings.bankName) { mutableStateOf(settings.bankName) }
    var accountTitle by remember(settings.accountTitle) { mutableStateOf(settings.accountTitle) }
    var accountIban by remember(settings.accountNumberIban) { mutableStateOf(settings.accountNumberIban) }
    var jazzCash by remember(settings.jazzCashNumber) { mutableStateOf(settings.jazzCashNumber) }
    var easypaisa by remember(settings.easypaisaNumber) { mutableStateOf(settings.easypaisaNumber) }
    var instructions by remember(settings.instructions) { mutableStateOf(settings.instructions) }
    var contactPhone by remember(settings.contactPhone) { mutableStateOf(settings.contactPhone) }
    var contactEmail by remember(settings.contactEmail) { mutableStateOf(settings.contactEmail) }
    var contactNote by remember(settings.contactNote) { mutableStateOf(settings.contactNote) }

    GlassCard(cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Pakistani Payment Accounts", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Enter your real receiving accounts below. Nothing is pre-filled with fake numbers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(value = bankName, onValueChange = { bankName = it.take(100) }, label = { Text("Bank Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = accountTitle, onValueChange = { accountTitle = it.take(100) }, label = { Text("Account Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = accountIban, onValueChange = { accountIban = it.take(64) }, label = { Text("Account Number / IBAN") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = jazzCash, onValueChange = { jazzCash = it.take(40) }, label = { Text("JazzCash Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = easypaisa, onValueChange = { easypaisa = it.take(40) }, label = { Text("Easypaisa Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = instructions, onValueChange = { instructions = it.take(800) }, label = { Text("Payment Instructions") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
            OutlinedTextField(value = contactPhone, onValueChange = { contactPhone = it.take(40) }, label = { Text("Admin Phone / WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = contactEmail, onValueChange = { contactEmail = it.take(160) }, label = { Text("Admin Support Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = contactNote, onValueChange = { contactNote = it.take(300) }, label = { Text("Support Note") }, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            bankName = bankName,
                            accountTitle = accountTitle,
                            accountNumberIban = accountIban,
                            jazzCashNumber = jazzCash,
                            easypaisaNumber = easypaisa,
                            instructions = instructions,
                            contactPhone = contactPhone,
                            contactEmail = contactEmail,
                            contactNote = contactNote,
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_payment_settings_button"),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text("Save Payment Settings")
            }
        }
    }
}

@Composable
fun AdminLogsSection(logs: List<AdminLogEntry>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (logs.isEmpty()) {
            GlassCard(cornerRadius = 18.dp) {
                Text("No admin actions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            logs.forEach { log ->
                GlassCard(cornerRadius = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action.replace('_', ' '), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            if (log.targetBatvioId.isNotBlank()) {
                                Text(log.targetBatvioId, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                            }
                        }
                        Text(log.details, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = "${log.adminEmail} • ${formatMembershipDate(log.createdAt?.toDate()?.time ?: 0L)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProofViewerDialog(
    base64Data: String?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
) {
    val bmp = remember(base64Data) { base64Data?.let { ImageProofCompressor.decodeBase64(it)?.asImageBitmap() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Payment Screenshot") },
        text = {
            Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
                when {
                    isLoading -> CircularProgressIndicator()
                    bmp != null -> Image(
                        bitmap = bmp,
                        contentDescription = "Submitted payment screenshot",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                    )
                    else -> Text("Screenshot could not be loaded.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
