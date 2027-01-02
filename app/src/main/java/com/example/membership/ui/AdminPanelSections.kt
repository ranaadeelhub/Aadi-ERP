package com.example.membership.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.membership.AdminAnalyticsSummary
import com.example.membership.AdminAuditLogEntry
import com.example.membership.AdminLogEntry
import com.example.membership.AppSettingsConfig
import com.example.membership.ImageProofCompressor
import com.example.membership.MembershipHistoryEntry
import com.example.membership.MembershipPlan
import com.example.membership.PaymentProviderType
import com.example.membership.PaymentRequest
import com.example.membership.PaymentRequestStatus
import com.example.membership.PaymentSettings
import com.example.ui.components.BatvioActionButton
import com.example.ui.components.BatvioActionState
import com.example.ui.components.BatvioEmptyState
import com.example.ui.components.BatvioMetricTile
import com.example.ui.components.BatvioOutlinedActionButton
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors
import java.util.Locale

@Composable
fun AdminDashboardSection(analytics: AdminAnalyticsSummary) {
    val fin = LocalFinanceColors.current
    val primary = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BatvioMetricTile(
                label = "Total Users",
                value = "${analytics.totalUsers}",
                icon = Icons.Filled.Group,
                accent = primary,
                containerColor = fin.softBlue,
                modifier = Modifier.weight(1f),
            )
            BatvioMetricTile(
                label = "Active (7d)",
                value = "${analytics.activeLast7Days}",
                icon = Icons.Filled.VerifiedUser,
                accent = fin.income,
                containerColor = fin.incomeContainer,
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BatvioMetricTile(
                label = "Active Trials",
                value = "${analytics.trialUsers}",
                icon = Icons.Filled.HourglassTop,
                accent = fin.chartTeal,
                containerColor = fin.chartTeal.copy(alpha = 0.14f),
                modifier = Modifier.weight(1f),
            )
            BatvioMetricTile(
                label = "Expired Trials",
                value = "${analytics.expiredTrialUsers}",
                icon = Icons.Filled.ErrorOutline,
                accent = fin.warning,
                containerColor = fin.warningContainer,
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BatvioMetricTile(
                label = "Premium Active",
                value = "${analytics.premiumUsers}",
                subtitle = if (analytics.lifetimeUsers > 0) "${analytics.lifetimeUsers} lifetime" else null,
                icon = Icons.Filled.WorkspacePremium,
                accent = fin.income,
                containerColor = fin.incomeContainer,
                modifier = Modifier.weight(1f),
            )
            BatvioMetricTile(
                label = "Pending Req",
                value = "${analytics.pendingRequests}",
                icon = Icons.Filled.HourglassTop,
                accent = primary,
                containerColor = fin.softBlue,
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BatvioMetricTile(
                label = "Expired Paid",
                value = "${analytics.expiredPremiumUsers}",
                icon = Icons.Filled.ErrorOutline,
                accent = fin.expense,
                containerColor = fin.expenseContainer,
                modifier = Modifier.weight(1f),
            )
            BatvioMetricTile(
                label = "Suspended",
                value = "${analytics.suspendedUsers}",
                icon = Icons.Filled.Close,
                accent = errorColor,
                containerColor = fin.expenseContainer,
                modifier = Modifier.weight(1f),
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BatvioMetricTile(
                label = "Verified Revenue",
                value = formatPkr(analytics.totalRevenuePkr),
                subtitle = "${analytics.approvedPayments} approved",
                icon = Icons.Filled.AccountBalanceWallet,
                accent = fin.income,
                containerColor = fin.incomeContainer,
                modifier = Modifier.weight(1f),
            )
            BatvioMetricTile(
                label = "Conversion",
                value = String.format(Locale.US, "%.1f%%", analytics.conversionRatePercent),
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                accent = primary,
                containerColor = fin.softBlue,
                modifier = Modifier.weight(1f),
            )
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("New Registrations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("Today", "${analytics.newToday}")
                    MiniStat("This Week", "${analytics.newThisWeek}")
                    MiniStat("This Month", "${analytics.newThisMonth}")
                    MiniStat("Approved", "${analytics.approvedPayments}")
                }
                AdminBarChart(
                    bars = listOf(
                        "Today" to analytics.newToday.toFloat(),
                        "Week" to analytics.newThisWeek.toFloat(),
                        "Month" to analytics.newThisMonth.toFloat(),
                        "Active7d" to analytics.activeLast7Days.toFloat(),
                    ),
                    color = primary,
                )
            }
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Privacy-Safe Usage Analytics", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Aggregate counts only. Zero transaction amounts, notes, receipts, or Assistant messages are collected.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("Biz Profiles", "${analytics.totalBusinessProfiles}")
                    MiniStat("Finance Evts", "${analytics.financeEntryEvents}")
                    MiniStat("Biz Evts", "${analytics.businessEntryEvents}")
                    MiniStat("AI Events", "${analytics.assistantUsageEvents}")
                }
                AdminBarChart(
                    bars = listOf(
                        "Profiles" to analytics.totalBusinessProfiles.toFloat(),
                        "Finance" to analytics.financeEntryEvents.toFloat(),
                        "Business" to analytics.businessEntryEvents.toFloat(),
                        "Assistant" to analytics.assistantUsageEvents.toFloat(),
                    ),
                    color = fin.income,
                )
            }
        }

        GlassCard(cornerRadius = 20.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Subscription Distribution", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                DistributionBarRow("Free Trials Active", analytics.trialUsers, analytics.totalUsers, fin.chartTeal)
                DistributionBarRow("Expired Trials", analytics.expiredTrialUsers, analytics.totalUsers, fin.warning)
                DistributionBarRow("Free Users", analytics.freeUsers, analytics.totalUsers, primary)
                DistributionBarRow("Pending Payment", analytics.pendingUsers, analytics.totalUsers, fin.deepBlue)
                DistributionBarRow("Premium Active (${analytics.lifetimeUsers} Lifetime)", analytics.premiumUsers, analytics.totalUsers, fin.income)
                DistributionBarRow("Expired Premium", analytics.expiredPremiumUsers, analytics.totalUsers, fin.expense)
                DistributionBarRow("Suspended", analytics.suspendedUsers, analytics.totalUsers, errorColor)
            }
        }
    }
}

@Composable
private fun AdminBarChart(
    bars: List<Pair<String, Float>>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    val maxVal = (bars.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp),
        ) {
            val count = bars.size.coerceAtLeast(1)
            val gap = size.width * 0.08f
            val totalGap = gap * (count + 1)
            val barWidth = ((size.width - totalGap) / count).coerceAtLeast(12f)
            bars.forEachIndexed { idx, (_, value) ->
                val left = gap + idx * (barWidth + gap)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f),
                )
                val fraction = (value / maxVal).coerceIn(0f, 1f)
                val barHeight = (size.height * fraction).coerceAtLeast(if (value > 0f) 10f else 0f)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(left, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12f, 12f),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            bars.forEach { (label, _) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
                    Button(
                        onClick = onViewScreenshot,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0D9488),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("Screenshot", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                Button(
                    onClick = onViewUser,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF4F46E5),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(4.dp))
                    Text("Edit User", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            if (request.statusEnum == PaymentRequestStatus.PENDING) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF059669),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("approve_req_${request.docId}"),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (isBusy) "Approving…" else "Approve", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Button(
                        onClick = { showRejectDialog = true },
                        enabled = !isBusy,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("reject_req_${request.docId}"),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Reject", fontWeight = FontWeight.Bold, maxLines = 1)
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
            BatvioActionButton(
                text = "Save ${plan.name}",
                processingText = "Saving…",
                actionState = if (isBusy) BatvioActionState.PROCESSING else BatvioActionState.IDLE,
                leadingIcon = Icons.Filled.Save,
                enabled = !isBusy,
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
                modifier = Modifier.fillMaxWidth(),
            )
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
            BatvioActionButton(
                text = "Save Payment Settings",
                processingText = "Saving…",
                actionState = if (isBusy) BatvioActionState.PROCESSING else BatvioActionState.IDLE,
                leadingIcon = Icons.Filled.Save,
                enabled = !isBusy,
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
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_payment_settings_button"),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AdminAppSettingsSection(
    config: AppSettingsConfig,
    isBusy: Boolean,
    onSave: (AppSettingsConfig) -> Unit,
) {
    var selectedProvider by remember(config.paymentProvider) {
        mutableStateOf(PaymentProviderType.fromRaw(config.paymentProvider))
    }
    var trialDaysStr by remember(config.trialDurationDays) {
        mutableStateOf(config.trialDurationDays.toString())
    }
    var paidDaysStr by remember(config.paidPlanDurationDays) {
        mutableStateOf(config.paidPlanDurationDays.toString())
    }
    var paidPlansComingSoon by remember(config.paidPlansComingSoon) {
        mutableStateOf(config.paidPlansComingSoon)
    }
    var manualVerificationEnabled by remember(config.manualVerificationEnabled) {
        mutableStateOf(config.manualVerificationEnabled)
    }

    GlassCard(cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Plan Duration & Provider Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Control Free Trial length, Paid Plan duration (days), Coming Soon banner, and active billing provider.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PaymentProviderType.entries.forEach { provider ->
                FilterChip(
                    selected = selectedProvider == provider,
                    onClick = { selectedProvider = provider },
                    label = { Text(provider.label) },
                    modifier = Modifier.fillMaxWidth().testTag("provider_chip_${provider.name}"),
                )
            }
            OutlinedTextField(
                value = trialDaysStr,
                onValueChange = { trialDaysStr = it.filter(Char::isDigit).take(2) },
                label = { Text("Default Free Trial (days)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_trial_days_input"),
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(3L, 7L, 14L, 30L).forEach { preset ->
                    FilterChip(
                        selected = trialDaysStr == preset.toString(),
                        onClick = { trialDaysStr = preset.toString() },
                        label = { Text("${preset}d") },
                    )
                }
            }
            OutlinedTextField(
                value = paidDaysStr,
                onValueChange = { paidDaysStr = it.filter(Char::isDigit).take(4) },
                label = { Text("Default Paid Plan Duration (days)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_paid_plan_days_input"),
            )
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(7L, 15L, 30L, 90L, 365L).forEach { preset ->
                    FilterChip(
                        selected = paidDaysStr == preset.toString(),
                        onClick = { paidDaysStr = preset.toString() },
                        label = { Text("${preset}d") },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Show \"Paid Plans Coming Soon\" Banner", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = paidPlansComingSoon,
                    onCheckedChange = { paidPlansComingSoon = it },
                    modifier = Modifier.testTag("admin_coming_soon_switch"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Manual Payment Verification Enabled", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = manualVerificationEnabled,
                    onCheckedChange = { manualVerificationEnabled = it },
                )
            }
            BatvioActionButton(
                text = "Save App Settings",
                processingText = "Saving…",
                actionState = if (isBusy) BatvioActionState.PROCESSING else BatvioActionState.IDLE,
                leadingIcon = Icons.Filled.Save,
                enabled = !isBusy,
                onClick = {
                    val trialDays = (trialDaysStr.toLongOrNull() ?: 14L).coerceIn(1L, 90L)
                    val paidDays = (paidDaysStr.toLongOrNull() ?: 30L).coerceIn(1L, 3650L)
                    onSave(
                        config.copy(
                            paymentProvider = selectedProvider.name,
                            trialDurationDays = trialDays,
                            paidPlanDurationDays = paidDays,
                            paidPlansComingSoon = paidPlansComingSoon,
                            manualVerificationEnabled = manualVerificationEnabled,
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_app_settings_button"),
            )
        }
    }
}

@Composable
fun AdminHistorySection(
    history: List<MembershipHistoryEntry>,
    query: String,
) {
    val fin = LocalFinanceColors.current
    val filtered = remember(history, query) {
        val q = query.trim().lowercase()
        if (q.isBlank()) history else history.filter {
            it.batvioUserId.lowercase().contains(q) ||
                it.uid.lowercase().contains(q) ||
                it.action.lowercase().contains(q) ||
                it.planName.lowercase().contains(q) ||
                it.note.lowercase().contains(q) ||
                it.actorEmail.lowercase().contains(q)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (filtered.isEmpty()) {
            BatvioEmptyState(
                icon = Icons.Filled.History,
                title = "No Membership History",
                subtitle = if (query.isBlank()) {
                    "Subscription upgrades, trial expirations, and admin changes will appear here."
                } else {
                    "No history records match \"$query\"."
                },
            )
        } else {
            filtered.forEach { entry ->
                GlassCard(cornerRadius = 18.dp, contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = entry.action.replace('_', ' '),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = entry.batvioUserId.ifBlank { entry.uid.take(8) },
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (entry.previousStatus.isNotBlank() || entry.newStatus.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = fin.softBlue,
                            ) {
                                Text(
                                    text = "${entry.previousStatus.ifBlank { "NONE" }} → ${entry.newStatus.ifBlank { "NONE" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (entry.planName.isNotBlank()) {
                            Text(
                                text = "Plan: ${entry.planName}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (entry.note.isNotBlank()) {
                            Text(
                                text = entry.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${entry.actorEmail.ifBlank { "System" }} • ${formatMembershipDate(entry.createdAt?.toDate()?.time ?: 0L)}",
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
fun AdminLogsSection(
    auditLogs: List<AdminAuditLogEntry>,
    legacyLogs: List<AdminLogEntry>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (auditLogs.isEmpty() && legacyLogs.isEmpty()) {
            GlassCard(cornerRadius = 18.dp) {
                Text("No admin actions recorded yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            if (auditLogs.isNotEmpty()) {
                Text("Structured Audit Trail", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                auditLogs.forEach { log ->
                    GlassCard(cornerRadius = 16.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.action.replace('_', ' '), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                if (log.targetBatvioId.isNotBlank()) {
                                    Text(log.targetBatvioId, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                                }
                            }
                            if (log.previousStatus.isNotBlank() || log.newStatus.isNotBlank()) {
                                Text(
                                    text = "${log.previousStatus} → ${log.newStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Text(log.reason.ifBlank { log.details }, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = "${log.adminEmail.ifBlank { log.adminUid }} • ${formatMembershipDate(log.createdAt?.toDate()?.time ?: 0L)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (legacyLogs.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Action Log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                legacyLogs.forEach { log ->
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
