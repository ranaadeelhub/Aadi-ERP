package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.business.ui.components.FullScreenReceiptDialog
import com.example.business.ui.components.ReceiptThumbnailBadge
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.FinanceAnalytics
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfReportGenerator
import com.example.pdf.TransactionReceiptData
import com.example.ui.FinanceUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionReceiptSheet(
    tx: TransactionEntity,
    state: FinanceUiState,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode

    val attachedUri = remember(tx.id, state.attachmentsByTxId) {
        state.attachmentsByTxId[tx.id]?.firstOrNull()?.uri
    }
    var showFullScreenPhoto by remember { mutableStateOf(false) }

    val receiptData = remember(tx, state.accounts, state.categories, state.allMembersById, state.transactions, state.loans, state.splitsByTxId, attachedUri, isUrdu, currency) {
        val accountMap = state.accounts.associateBy { it.id }
        val catMap = state.categories.associateBy { it.id }
        val splits = state.splitsByTxId[tx.id].orEmpty()
        val memberNames = if (splits.isNotEmpty()) {
            splits.mapNotNull { s ->
                state.allMembersById[s.memberId]?.let { "${it.name} (${MoneyFormat.format(s.amountMinor, currency)})" }
            }
        } else {
            tx.memberId?.let { state.allMembersById[it]?.name }?.let { listOf(it) }.orEmpty()
        }
        val snapshot = FinanceAnalytics.computeBalanceSnapshotForTransaction(
            txId = tx.id,
            accounts = state.accounts,
            transactions = state.transactions,
            loans = state.loans
        )
        TransactionReceiptData(
            transaction = tx,
            receiptNumber = TransactionReceiptData.buildReceiptNumber(tx),
            account = accountMap[tx.accountId],
            toAccount = tx.toAccountId?.let { accountMap[it] },
            category = tx.categoryId?.let { catMap[it] },
            memberNames = memberNames,
            balanceSnapshot = snapshot,
            currencyCode = currency,
            isUrdu = isUrdu,
            attachmentUri = attachedUri,
        )
    }

    val (typeEn, typeUr) = FinanceAnalytics.transactionTypeLabels(tx.type)
    val typeLabel = if (isUrdu) typeUr else typeEn
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.pdfReceipt, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss) { Text(strings.done) }
            }
            Spacer(Modifier.height(10.dp))

            // Clean Glassmorphism Soft-Blue Receipt Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFDCE6FA)),
                modifier = Modifier.fillMaxWidth().testTag("receipt_preview_card")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header Banner
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(com.example.ui.theme.DeepBlue, com.example.ui.theme.PrimaryBlue)
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(strings.redesign.glass.brandTitle, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    if (isUrdu) "سرکاری لین دین کی رسید" else "OFFICIAL TRANSACTION RECEIPT",
                                    color = Color(0xFFDCE8FF),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    receiptData.receiptNumber,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily)
                                )
                                Text(
                                    "#TX-${tx.id}",
                                    color = Color(0xFFDCE8FF),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily)
                                )
                            }
                        }
                    }

                    // Amount Highlight
                    Surface(
                        color = Color(0xFFE7EEFF),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                typeLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF647494),
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                MoneyFormat.format(tx.amountMinor, currency),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = com.example.ui.theme.PrimaryBlue
                            )
                            if (tx.transferFeeMinor > 0L) {
                                Text(
                                    "Fee: ${MoneyFormat.format(tx.transferFeeMinor, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF647494)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReceiptFieldRow(strings.receiptNumberLabel, receiptData.receiptNumber)
                        ReceiptFieldRow(strings.transactionIdLabel, "#TX-${tx.id}")
                        ReceiptFieldRow(
                            strings.categoryLabel,
                            receiptData.category?.let { if (isUrdu) it.nameUrdu else it.name } ?: typeLabel
                        )
                        if (tx.transferReference.isNotBlank()) {
                            ReceiptFieldRow(strings.transferReferenceLabel, tx.transferReference)
                        } else if (tx.reference.isNotBlank()) {
                            ReceiptFieldRow("Reference", tx.reference)
                        }
                        ReceiptFieldRow(strings.dateLabel, DateFormatUtil.formatDateTime(tx.timestamp, isUrdu))
                        ReceiptFieldRow(
                            if (tx.type == TransactionType.TRANSFER) strings.fromAccountLabel else strings.accountLabel,
                            buildString {
                                append(receiptData.account?.name ?: "Account #${tx.accountId}")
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
                            tx.paymentMethod.ifBlank {
                                receiptData.account?.type?.let { if (isUrdu) it.labelUr else it.labelEn } ?: "Account"
                            }
                        )
                        receiptData.balanceSnapshot?.let { snap ->
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            ReceiptFieldRow(
                                strings.previousBalanceLabel,
                                MoneyFormat.format(snap.previousBalanceMinor, currency)
                            )
                            ReceiptFieldRow(
                                strings.updatedBalanceLabel,
                                MoneyFormat.format(snap.updatedBalanceMinor, currency)
                            )
                        }
                        HorizontalDivider(color = Color(0xFFE2E8F0))
                        Text(
                            strings.mandatoryNoteLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B)
                        )
                        Text(
                            tx.note.ifBlank { "-" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF0F172A)
                        )
                        if (!attachedUri.isNullOrBlank()) {
                            HorizontalDivider(color = Color(0xFFE2E8F0))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    strings.receiptAttached,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF64748B)
                                )
                                ReceiptThumbnailBadge(
                                    receiptUri = attachedUri,
                                    onClick = { showFullScreenPhoto = true },
                                    size = 56.dp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val file = PdfReportGenerator.generateTransactionReceiptPdf(context, receiptData)
                            PdfReportGenerator.printPdfFile(context, file, "Aadi-ERP Receipt ${receiptData.receiptNumber}")
                        }.onFailure { onMessage(it.message ?: "PDF print failed") }
                    },
                    modifier = Modifier.weight(1f).testTag("receipt_print_pdf_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.printPdf, maxLines = 1)
                }
                Button(
                    onClick = {
                        runCatching {
                            val file = PdfReportGenerator.generateTransactionReceiptPdf(context, receiptData)
                            PdfReportGenerator.sharePdfFile(context, file, strings.pdfReceipt)
                        }.onFailure { onMessage(it.message ?: "PDF share failed") }
                    },
                    modifier = Modifier.weight(1f).testTag("receipt_share_pdf_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(strings.sharePdf, maxLines = 1)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showFullScreenPhoto && !attachedUri.isNullOrBlank()) {
        FullScreenReceiptDialog(
            receiptUri = attachedUri,
            isUrdu = isUrdu,
            onDismiss = { showFullScreenPhoto = false }
        )
    }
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
            color = Color(0xFF64748B),
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF0F172A),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.55f)
        )
    }
}
