package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.business.ui.components.FullScreenReceiptDialog
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceAnalytics
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfReportGenerator
import com.example.pdf.TransactionReceiptData
import com.example.ui.FinanceUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val presetDeleteReasonsEn = listOf(
    "Incorrect transaction",
    "Duplicate entry",
    "Wrong amount",
    "Entered by mistake",
    "Other",
)

private val presetDeleteReasonsUr = listOf(
    "غلط لین دین",
    "ڈپلیکیٹ اندراج",
    "غلط رقم",
    "غلطی سے درج ہوا",
    "دیگر (Other)",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionReceiptSheet(
    tx: TransactionEntity,
    state: FinanceUiState,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit = {},
    onEditTransaction: ((TransactionEntity) -> Unit)? = null,
    onDeleteTransactionWithReason: ((TransactionEntity, String) -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val fin = LocalFinanceColors.current
    val context = LocalContext.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode

    // Always resolve latest live entity from state in case it was edited
    val liveTx = remember(tx, state.transactions) {
        state.transactions.firstOrNull { it.id == tx.id } ?: tx
    }

    val attachedUri = remember(liveTx.id, state.attachmentsByTxId) {
        state.attachmentsByTxId[liveTx.id]?.firstOrNull()?.uri
    }
    var showFullScreenPhoto by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val receiptData = remember(
        liveTx, state.accounts, state.categories, state.allMembersById,
        state.transactions, state.loans, state.splitsByTxId, attachedUri, isUrdu, currency
    ) {
        val accountMap = state.accounts.associateBy { it.id }
        val catMap = state.categories.associateBy { it.id }
        val splits = state.splitsByTxId[liveTx.id].orEmpty()
        val memberNames = if (splits.isNotEmpty()) {
            splits.mapNotNull { s ->
                state.allMembersById[s.memberId]?.let { "${it.name} (${MoneyFormat.format(s.amountMinor, currency)})" }
            }
        } else {
            liveTx.memberId?.let { state.allMembersById[it]?.name }?.let { listOf(it) }.orEmpty()
        }
        val snapshot = FinanceAnalytics.computeBalanceSnapshotForTransaction(
            txId = liveTx.id,
            accounts = state.accounts,
            transactions = state.transactions,
            loans = state.loans
        )
        TransactionReceiptData(
            transaction = liveTx,
            receiptNumber = TransactionReceiptData.buildReceiptNumber(liveTx),
            account = accountMap[liveTx.accountId],
            toAccount = liveTx.toAccountId?.let { accountMap[it] },
            category = liveTx.categoryId?.let { catMap[it] },
            memberNames = memberNames,
            balanceSnapshot = snapshot,
            currencyCode = currency,
            isUrdu = isUrdu,
            attachmentUri = attachedUri,
        )
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri ->
        if (destUri != null) {
            runCatching {
                val pdfFile = PdfReportGenerator.generateTransactionReceiptPdf(context, receiptData)
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    FileInputStream(pdfFile).use { input -> input.copyTo(out) }
                }
                onMessage(if (isUrdu) "رسید PDF محفوظ ہوگئی" else "Receipt PDF saved")
            }.onFailure {
                onMessage(it.message ?: "Failed to save PDF")
            }
        }
    }

    val (typeEn, typeUr) = FinanceAnalytics.transactionTypeLabels(liveTx.type)
    val typeLabel = if (isUrdu) typeUr else typeEn
    val txTimeFormatted = remember(liveTx.timestamp) {
        SimpleDateFormat("hh:mm a", Locale.US).format(Date(liveTx.timestamp))
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val cardBg = if (fin.isDark) MaterialTheme.colorScheme.surface else Color.White
    val highlightBg = if (fin.isDark) MaterialTheme.colorScheme.primaryContainer else Color(0xFFEAF1FF)
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isUrdu) "اصل رسید اور تفصیل" else "Transaction Receipt",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = onDismiss) { Text(strings.done) }
            }
            Spacer(Modifier.height(10.dp))

            // Premium Digital Receipt Card (Theme-aware)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth().testTag("receipt_preview_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // BATVIO Brand Header Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(listOf(fin.heroStart, fin.heroEnd))
                            )
                            .padding(16.dp)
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
                                Image(
                                    painter = painterResource(id = R.drawable.batvio_logo_icon_1798033758691),
                                    contentDescription = "BATVIO",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Column {
                                    Text(
                                        "BATVIO",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        if (isUrdu) "سرکاری ڈیجیٹل رسید" else "OFFICIAL DIGITAL RECEIPT",
                                        color = Color.White.copy(alpha = 0.85f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    receiptData.receiptNumber,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                                )
                                Text(
                                    "#TX-${liveTx.id}",
                                    color = Color.White.copy(alpha = 0.82f),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                        }
                    }

                    // Amount Highlight Band
                    Surface(color = highlightBg, modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = fin.income,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    typeLabel.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                MoneyFormat.format(liveTx.amountMinor, currency),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = when (liveTx.type) {
                                    TransactionType.INCOME -> fin.income
                                    TransactionType.TRANSFER -> fin.transfer
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.testTag("receipt_amount_text")
                            )
                            if (liveTx.transferFeeMinor > 0L) {
                                Text(
                                    "Fee: ${MoneyFormat.format(liveTx.transferFeeMinor, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Detailed Fields
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        ReceiptFieldRow(strings.receiptNumberLabel, receiptData.receiptNumber)
                        ReceiptFieldRow(strings.transactionIdLabel, "#TX-${liveTx.id}")
                        ReceiptFieldRow(
                            strings.categoryLabel,
                            receiptData.category?.let { if (isUrdu) it.nameUrdu else it.name } ?: typeLabel
                        )
                        ReceiptFieldRow(
                            if (isUrdu) "تاریخ" else "Date",
                            DateFormatUtil.formatDate(liveTx.timestamp, isUrdu)
                        )
                        ReceiptFieldRow(
                            if (isUrdu) "وقت" else "Time",
                            txTimeFormatted
                        )
                        if (liveTx.transferReference.isNotBlank()) {
                            ReceiptFieldRow(strings.transferReferenceLabel, liveTx.transferReference)
                        } else if (liveTx.reference.isNotBlank()) {
                            ReceiptFieldRow(if (isUrdu) "حوالہ نمبر" else "Reference No", liveTx.reference)
                        }
                        ReceiptFieldRow(
                            if (liveTx.type == TransactionType.TRANSFER) strings.fromAccountLabel else strings.accountLabel,
                            buildString {
                                append(receiptData.account?.name ?: "Account #${liveTx.accountId}")
                                val b = receiptData.account?.bankName.orEmpty()
                                if (b.isNotBlank()) append(" ($b)")
                            }
                        )
                        receiptData.toAccount?.let { dest ->
                            ReceiptFieldRow(
                                strings.toAccountLabel,
                                buildString {
                                    append(dest.name)
                                    if (dest.bankName.isNotBlank()) append(" (${dest.bankName})")
                                }
                            )
                        }
                        if (receiptData.memberNames.isNotEmpty()) {
                            ReceiptFieldRow(strings.familyMembersTitle, receiptData.memberNames.joinToString(", "))
                        }
                        ReceiptFieldRow(
                            strings.paymentMethodLabel,
                            liveTx.paymentMethod.ifBlank {
                                receiptData.account?.type?.let { if (isUrdu) it.labelUr else it.labelEn } ?: "Account"
                            }
                        )
                        receiptData.balanceSnapshot?.let { snap ->
                            HorizontalDivider(color = borderColor)
                            ReceiptFieldRow(strings.previousBalanceLabel, MoneyFormat.format(snap.previousBalanceMinor, currency))
                            ReceiptFieldRow(strings.updatedBalanceLabel, MoneyFormat.format(snap.updatedBalanceMinor, currency))
                        }

                        HorizontalDivider(color = borderColor)
                        Text(
                            if (isUrdu) "تفصیل / نوٹس" else "Description / Notes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            liveTx.note.ifBlank { "-" },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("receipt_note_text")
                        )

                        // Original Attached Receipt Image (with Full-Screen Tap Preview)
                        if (!attachedUri.isNullOrBlank()) {
                            HorizontalDivider(color = borderColor)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (isUrdu) "اصل منسلک رسید تصویر" else "Original Receipt Attachment",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = { showFullScreenPhoto = true },
                                    modifier = Modifier.testTag("receipt_fullscreen_btn")
                                ) {
                                    Icon(Icons.Outlined.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isUrdu) "بڑی تصویر" else "Full Screen")
                                }
                            }
                            AsyncImage(
                                model = attachedUri,
                                contentDescription = if (isUrdu) "اصل رسید تصویر" else "Original receipt photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { showFullScreenPhoto = true }
                                    .testTag("receipt_attachment_preview")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary Actions: Edit & Delete (with mandatory reason)
            if (onEditTransaction != null || onDeleteTransactionWithReason != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (onEditTransaction != null) {
                        Button(
                            onClick = { onEditTransaction(liveTx) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("receipt_edit_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isUrdu) "ترمیم کریں" else "Edit", maxLines = 1)
                        }
                    }
                    if (onDeleteTransactionWithReason != null) {
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("receipt_delete_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isUrdu) "حذف کریں" else "Delete", maxLines = 1)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Share / Export Row: Share PDF, Save PDF, Share Image, Print
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val file = PdfReportGenerator.generateTransactionReceiptPdf(context, receiptData)
                            PdfReportGenerator.sharePdfFile(context, file, strings.pdfReceipt)
                        }.onFailure { onMessage(it.message ?: "PDF share failed") }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("receipt_share_pdf_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isUrdu) "PDF شیئر" else "Share PDF", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        savePdfLauncher.launch("BATVIO_${receiptData.receiptNumber}.pdf")
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("receipt_save_pdf_button")
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isUrdu) "PDF محفوظ" else "Save PDF", maxLines = 1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val imgFile = PdfReportGenerator.generateTransactionReceiptImage(context, receiptData)
                            PdfReportGenerator.shareImageFile(
                                context,
                                imgFile,
                                if (isUrdu) "رسید تصویر شیئر کریں" else "Share Receipt Image"
                            )
                        }.onFailure { onMessage(it.message ?: "Image share failed") }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("receipt_share_image_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (isUrdu) "تصویر شیئر" else "Share Image", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val file = PdfReportGenerator.generateTransactionReceiptPdf(context, receiptData)
                            PdfReportGenerator.printPdfFile(context, file, "BATVIO Receipt ${receiptData.receiptNumber}")
                        }.onFailure { onMessage(it.message ?: "PDF print failed") }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("receipt_print_pdf_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.printPdf, maxLines = 1)
                }
            }

            Spacer(Modifier.height(22.dp))
        }
    }

    if (showFullScreenPhoto && !attachedUri.isNullOrBlank()) {
        FullScreenReceiptDialog(
            receiptUri = attachedUri,
            isUrdu = isUrdu,
            onDismiss = { showFullScreenPhoto = false }
        )
    }

    if (showDeleteDialog && onDeleteTransactionWithReason != null) {
        DeleteTransactionWithReasonDialog(
            tx = liveTx,
            currencyCode = currency,
            isUrdu = isUrdu,
            onConfirmDelete = { reason ->
                showDeleteDialog = false
                onDeleteTransactionWithReason(liveTx, reason)
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeleteTransactionWithReasonDialog(
    tx: TransactionEntity,
    currencyCode: String,
    isUrdu: Boolean,
    onConfirmDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val reasons = if (isUrdu) presetDeleteReasonsUr else presetDeleteReasonsEn
    var selectedReason by remember { mutableStateOf("") }
    var otherExplanation by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }

    val isOther = selectedReason == reasons.last()
    val effectiveReason = if (isOther) otherExplanation.trim() else selectedReason
    val canDelete = effectiveReason.length >= 3 && confirmed

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                if (isUrdu) "لین دین حذف کریں" else "Delete Transaction",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            "#TX-${tx.id} • ${MoneyFormat.format(tx.amountMinor, currencyCode)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            if (isUrdu) {
                                "حذف شدہ اندراج فعال بیلنس سے نکل جائے گا اور آڈٹ ریکارڈ محفوظ رہے گا۔"
                            } else {
                                "Removing this entry updates all balances and category totals while preserving an audit record."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                Text(
                    if (isUrdu) "حذف کرنے کی وجہ منتخب کریں *" else "Select deletion reason *",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasons.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason, maxLines = 1) },
                            modifier = Modifier.testTag("delete_reason_chip_${reason.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                if (isOther) {
                    OutlinedTextField(
                        value = otherExplanation,
                        onValueChange = { otherExplanation = it },
                        label = { Text(if (isUrdu) "تحریری وضاحت *" else "Written explanation *") },
                        supportingText = {
                            Text(if (isUrdu) "کم از کم 3 حروف لکھیں" else "Required (min 3 characters)")
                        },
                        isError = otherExplanation.isNotEmpty() && otherExplanation.trim().length < 3,
                        modifier = Modifier.fillMaxWidth().testTag("delete_other_reason_input")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { confirmed = !confirmed },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = confirmed,
                        onCheckedChange = { confirmed = it },
                        modifier = Modifier.testTag("delete_confirm_checkbox")
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (isUrdu) "میں تصدیق کرتا ہوں کہ میں یہ لین دین حذف کرنا چاہتا ہوں۔" else "I confirm deleting this transaction.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDelete(effectiveReason) },
                enabled = canDelete,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp).testTag("delete_confirm_button")
            ) {
                Text(if (isUrdu) "حذف کی تصدیق" else "Confirm Delete")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isUrdu) "منسوخ" else "Cancel")
            }
        }
    )
}

@Composable
private fun ReceiptFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.56f)
        )
    }
}
