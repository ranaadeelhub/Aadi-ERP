package com.example.membership.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.membership.CompressedProof
import com.example.membership.MembershipPlan
import com.example.membership.MembershipUiState
import com.example.membership.PaymentMethod
import com.example.membership.normalizeTransactionRef
import com.example.ui.components.BatvioStatusBanner
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors
import com.example.util.indexedStableKey
import kotlinx.coroutines.launch

@Composable
fun UpgradePremiumScreen(
    state: MembershipUiState,
    onCompressScreenshot: suspend (android.content.Context, android.net.Uri) -> Result<CompressedProof>,
    onSubmitRequest: (MembershipPlan, PaymentMethod, String, CompressedProof?) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fin = LocalFinanceColors.current

    val activePlans = remember(state.plans) { state.plans.filter { it.active } }
    var selectedPlanId by remember(activePlans) { mutableStateOf(activePlans.firstOrNull()?.planId.orEmpty()) }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.JAZZCASH) }
    var txRef by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf<CompressedProof?>(null) }
    var compressing by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val selectedPlan = activePlans.firstOrNull { it.planId == selectedPlanId }
    val previewBitmap = remember(proof) {
        proof?.previewBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            compressing = true
            localError = null
            scope.launch {
                onCompressScreenshot(context, uri).fold(
                    onSuccess = { proof = it },
                    onFailure = { localError = it.localizedMessage ?: "Failed to attach screenshot." },
                )
                compressing = false
            }
        }
    }

    val ps = state.paymentSettings

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("upgrade_premium_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("upgrade_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Upgrade to Premium",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (state.isTrialExpired) {
                item(key = "trial_expired_banner") {
                    BatvioStatusBanner(
                        title = "Your 14-Day Free Trial Has Ended",
                        message = "Choose a plan below to continue using Premium features. All your existing local finance records remain completely safe.",
                        icon = Icons.Filled.ErrorOutline,
                        tint = fin.expense,
                        containerColor = fin.expenseContainer,
                    )
                }
            }

            if (activePlans.isEmpty()) {
                item {
                    GlassCard(cornerRadius = 22.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Plans Coming Soon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "The Admin has not published active membership plans yet. Please check back soon or contact Admin from My Membership.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                item {
                    Text("1. Choose a Plan", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                itemsIndexed(activePlans, key = { idx, it -> indexedStableKey("plan", it.planId, idx) }) { _, plan ->
                    val isSelected = plan.planId == selectedPlan?.planId
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else fin.glassHighlight,
                        ),
                        onClick = { selectedPlanId = plan.planId },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_card_${plan.planId}"),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(plan.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = formatPkr(plan.pricePkr),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = if (plan.lifetime) "One-time payment • No expiry" else "${plan.durationDays} days validity",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (plan.description.isNotBlank()) {
                                Text(plan.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            plan.features.forEach { feature ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = fin.income, modifier = Modifier.size(15.dp))
                                    Text(feature, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }

                item {
                    Text("2. Select Pakistani Payment Method", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = selectedMethod == method,
                                onClick = { selectedMethod = method },
                                label = { Text(method.shortLabel) },
                                modifier = Modifier.testTag("payment_method_${method.name}"),
                            )
                        }
                    }
                }

                item {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${selectedMethod.label} Instructions",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            when (selectedMethod) {
                                PaymentMethod.BANK_TRANSFER -> {
                                    if (!ps.hasBankConfigured) {
                                        Text(
                                            "Bank details have not been configured by Admin yet. Please choose another method or contact Admin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        CopyableDetailRow("Bank", ps.bankName, context)
                                        CopyableDetailRow("Account Title", ps.accountTitle, context)
                                        CopyableDetailRow("Account / IBAN", ps.accountNumberIban, context)
                                    }
                                }
                                PaymentMethod.JAZZCASH -> {
                                    if (!ps.hasJazzCashConfigured) {
                                        Text(
                                            "JazzCash number has not been configured by Admin yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        CopyableDetailRow("JazzCash Number", ps.jazzCashNumber, context)
                                    }
                                }
                                PaymentMethod.EASYPAISA -> {
                                    if (!ps.hasEasypaisaConfigured) {
                                        Text(
                                            "Easypaisa number has not been configured by Admin yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        CopyableDetailRow("Easypaisa Number", ps.easypaisaNumber, context)
                                    }
                                }
                            }
                            if (ps.instructions.isNotBlank()) {
                                Text(
                                    text = ps.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            state.userProfile?.batvioUserId?.takeIf { it.isNotBlank() }?.let { id ->
                                Text(
                                    text = "Include your User ID ($id) in payment notes for faster approval.",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }

                item {
                    GlassCard(cornerRadius = 20.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("3. Submit Payment Proof", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = txRef,
                                onValueChange = { txRef = it.take(80) },
                                label = { Text("Transaction Reference / TID") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payment_tx_ref_input"),
                            )

                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !compressing && !state.isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("attach_screenshot_button"),
                            ) {
                                if (compressing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(if (proof == null) "Attach Payment Screenshot" else "Change Screenshot (${proof!!.approxSizeKb} KB)")
                            }

                            previewBitmap?.let { bmp ->
                                Image(
                                    bitmap = bmp,
                                    contentDescription = "Selected payment proof",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                )
                            }

                            if (localError != null) {
                                BatvioStatusBanner(
                                    title = "Input Issue",
                                    message = localError!!,
                                    icon = Icons.Filled.ErrorOutline,
                                    tint = fin.expense,
                                    containerColor = fin.expenseContainer,
                                )
                            }
                            if (state.errorMessage != null) {
                                BatvioStatusBanner(
                                    title = "Request Failed",
                                    message = state.errorMessage,
                                    icon = Icons.Filled.ErrorOutline,
                                    tint = fin.expense,
                                    containerColor = fin.expenseContainer,
                                )
                            }

                            Text(
                                text = "Uploading a screenshot does not automatically activate Premium. Admin will verify your payment manually before activation.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Button(
                                onClick = {
                                    val plan = selectedPlan ?: return@Button
                                    if (normalizeTransactionRef(txRef).length < 4) {
                                        localError = "Enter a valid transaction reference (at least 4 letters/digits)."
                                        return@Button
                                    }
                                    localError = null
                                    onSubmitRequest(plan, selectedMethod, txRef, proof)
                                },
                                enabled = selectedPlan != null && !state.isBusy && !compressing && state.isOnline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("submit_payment_request_button"),
                            ) {
                                if (state.isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Submit Payment Request")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CopyableDetailRow(
    label: String,
    value: String,
    context: android.content.Context,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = { copyTextToClipboard(context, label, value) }) {
            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy $label", modifier = Modifier.size(18.dp))
        }
    }
}
