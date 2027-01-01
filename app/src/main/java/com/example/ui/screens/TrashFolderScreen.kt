package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.outlined.AutoDelete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.business.db.BusinessAuditLogEntity
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.PurchaseEntity
import com.example.business.db.SaleEntity
import com.example.business.ui.BusinessUiState
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionAuditEntity
import com.example.data.db.TransactionEntity
import com.example.ui.FinanceUiState
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.LocalAppSound
import com.example.util.MoneyFormat

private sealed interface PermanentDeleteTarget {
    val label: String
    data class PersonalTx(val tx: TransactionEntity, override val label: String) : PermanentDeleteTarget
    data class Member(val member: FamilyMemberEntity, override val label: String) : PermanentDeleteTarget
    data class BizSale(val sale: SaleEntity, override val label: String) : PermanentDeleteTarget
    data class BizPurchase(val purchase: PurchaseEntity, override val label: String) : PermanentDeleteTarget
    data class BizLedger(val entry: BusinessLedgerEntryEntity, override val label: String) : PermanentDeleteTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashFolderScreen(
    state: FinanceUiState,
    bizState: BusinessUiState,
    onRestoreTransaction: (TransactionEntity) -> Unit,
    onPurgeTransaction: (TransactionEntity) -> Unit,
    onRestoreMember: (FamilyMemberEntity) -> Unit,
    onPurgeMember: (FamilyMemberEntity) -> Unit,
    onRestoreBizSale: (Long) -> Unit,
    onPurgeBizSale: (Long) -> Unit,
    onRestoreBizPurchase: (Long) -> Unit,
    onPurgeBizPurchase: (Long) -> Unit,
    onRestoreBizLedger: (Long) -> Unit,
    onPurgeBizLedger: (Long) -> Unit,
    onEmptyAllTrash: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val fin = LocalFinanceColors.current
    val sound = LocalAppSound.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode

    val voidedSaleIds = remember(bizState.voidedSales) { bizState.voidedSales.map { it.id }.toSet() }
    val voidedPurchaseIds = remember(bizState.voidedPurchases) { bizState.voidedPurchases.map { it.id }.toSet() }
    val standaloneVoidedLedger = remember(bizState.voidedLedgerEntries, voidedSaleIds, voidedPurchaseIds) {
        bizState.voidedLedgerEntries.filter { entry ->
            val tiedToVoidedSale = entry.linkedSaleId != null && entry.linkedSaleId in voidedSaleIds
            val tiedToVoidedPurchase = entry.linkedPurchaseId != null && entry.linkedPurchaseId in voidedPurchaseIds
            !tiedToVoidedSale && !tiedToVoidedPurchase
        }
    }

    val txCount = state.deletedTransactions.size
    val memberCount = state.deletedMembers.size
    val bizCount = bizState.voidedSales.size + bizState.voidedPurchases.size + standaloneVoidedLedger.size
    val totalCount = txCount + memberCount + bizCount

    var selectedTab by remember { mutableIntStateOf(0) }
    var confirmPurgeTarget by remember { mutableStateOf<PermanentDeleteTarget?>(null) }
    var showEmptyConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("trash_folder_screen"),
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = if (isUrdu) "ٹریش فولڈر" else "Trash Folder",
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (isUrdu) {
                            "$totalCount حذف شدہ ریکارڈز"
                        } else {
                            "$totalCount deleted item${if (totalCount == 1) "" else "s"}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = {
                        sound.playTap()
                        onBack()
                    },
                    modifier = Modifier.testTag("trash_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = if (isUrdu) "واپس" else "Back",
                    )
                }
            },
            actions = {
                if (totalCount > 0) {
                    IconButton(
                        onClick = {
                            sound.playTap()
                            showEmptyConfirm = true
                        },
                        modifier = Modifier.testTag("trash_empty_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = if (isUrdu) "سب خالی کریں" else "Empty Trash",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = fin.glassSurface,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
            ),
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = fin.glassSurface,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = {
                    sound.playTap()
                    selectedTab = 0
                },
                text = {
                    Text(
                        text = if (isUrdu) "لین دین ($txCount)" else "Entries ($txCount)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("trash_tab_transactions"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = {
                    sound.playTap()
                    selectedTab = 1
                },
                text = {
                    Text(
                        text = if (isUrdu) "ممبرز ($memberCount)" else "Members ($memberCount)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                icon = { Icon(Icons.Filled.Group, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("trash_tab_members"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = {
                    sound.playTap()
                    selectedTab = 2
                },
                text = {
                    Text(
                        text = if (isUrdu) "بزنس ($bizCount)" else "Business ($bizCount)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium,
                    )
                },
                icon = { Icon(Icons.Filled.BusinessCenter, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("trash_tab_business"),
            )
        }

        AnimatedContent(
            targetState = selectedTab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "trash_tab_content",
            modifier = Modifier.fillMaxSize(),
        ) { tab ->
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                when (tab) {
                    0 -> {
                        if (state.deletedTransactions.isEmpty()) {
                            EmptyTrashState(
                                title = if (isUrdu) "کوئی حذف شدہ ٹرانزیکشن نہیں" else "No deleted transactions",
                                subtitle = if (isUrdu) {
                                    "جب بھی آپ کوئی انٹری حذف کریں گے تو وہ وجہ کے ساتھ یہاں نظر آئے گی۔"
                                } else {
                                    "Deleted personal transactions appear here with their reason so you can restore or purge them."
                                },
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.deletedTransactions, key = { "tx_${it.id}" }) { tx ->
                                    val reason = remember(tx.id, state.auditLog) {
                                        extractTxDeleteReason(tx.id, state.auditLog)
                                    }
                                    TrashItemCard(
                                        badge = tx.type.name,
                                        title = tx.note.ifBlank { tx.type.name },
                                        amountText = MoneyFormat.format(tx.amountMinor, currency),
                                        dateText = DateFormatUtil.formatDateTime(tx.deletedAt ?: tx.timestamp, isUrdu),
                                        reason = reason,
                                        isUrdu = isUrdu,
                                        restoreTag = "trash_restore_tx_${tx.id}",
                                        purgeTag = "trash_purge_tx_${tx.id}",
                                        onRestore = {
                                            sound.playRestore()
                                            onRestoreTransaction(tx)
                                        },
                                        onPermanentDelete = {
                                            sound.playTap()
                                            confirmPurgeTarget = PermanentDeleteTarget.PersonalTx(
                                                tx = tx,
                                                label = tx.note.ifBlank { "${tx.type.name} (${MoneyFormat.format(tx.amountMinor, currency)})" },
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        if (state.deletedMembers.isEmpty()) {
                            EmptyTrashState(
                                title = if (isUrdu) "کوئی حذف شدہ ممبر نہیں" else "No deleted family members",
                                subtitle = if (isUrdu) {
                                    "حذف کیے گئے فیملی ممبرز یہاں سے بحال یا مستقل حذف کیے جا سکتے ہیں۔"
                                } else {
                                    "Removed family members appear here with their deletion reason."
                                },
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.deletedMembers, key = { "member_${it.id}" }) { member ->
                                    TrashItemCard(
                                        badge = if (isUrdu) "ممبر" else "MEMBER",
                                        title = member.name,
                                        amountText = member.relationship.ifBlank { if (isUrdu) "فیملی ممبر" else "Family Member" },
                                        dateText = DateFormatUtil.formatDateTime(member.deletedAt ?: System.currentTimeMillis(), isUrdu),
                                        reason = member.deletionReason.orEmpty().ifBlank { null },
                                        isUrdu = isUrdu,
                                        restoreTag = "trash_restore_member_${member.id}",
                                        purgeTag = "trash_purge_member_${member.id}",
                                        onRestore = {
                                            sound.playRestore()
                                            onRestoreMember(member)
                                        },
                                        onPermanentDelete = {
                                            sound.playTap()
                                            confirmPurgeTarget = PermanentDeleteTarget.Member(member, member.name)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        if (bizCount == 0) {
                            EmptyTrashState(
                                title = if (isUrdu) "کوئی حذف شدہ بزنس ریکارڈ نہیں" else "No deleted business records",
                                subtitle = if (isUrdu) {
                                    "بزنس کی سیلز، خریداریاں اور کیش انٹریاں حذف ہونے پر یہاں آ جائیں گی۔"
                                } else {
                                    "Voided sales, purchases, and cash entries appear here for recovery or permanent deletion."
                                },
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(bizState.voidedSales, key = { "sale_${it.id}" }) { sale ->
                                    val reason = remember(sale.id, bizState.auditLog) {
                                        extractBizDeleteReason("SALE", sale.id, null, bizState.auditLog)
                                    }
                                    TrashItemCard(
                                        badge = if (isUrdu) "سیل" else "SALE",
                                        title = "${sale.invoiceNumber} • ${sale.customerNameSnapshot}",
                                        amountText = MoneyFormat.format(sale.totalAmountMinor, currency),
                                        dateText = DateFormatUtil.formatDateTime(sale.saleDateMillis, isUrdu),
                                        reason = reason,
                                        isUrdu = isUrdu,
                                        restoreTag = "trash_restore_sale_${sale.id}",
                                        purgeTag = "trash_purge_sale_${sale.id}",
                                        onRestore = {
                                            sound.playRestore()
                                            onRestoreBizSale(sale.id)
                                        },
                                        onPermanentDelete = {
                                            sound.playTap()
                                            confirmPurgeTarget = PermanentDeleteTarget.BizSale(sale, "${sale.invoiceNumber} • ${sale.customerNameSnapshot}")
                                        },
                                    )
                                }
                                items(bizState.voidedPurchases, key = { "pur_${it.id}" }) { pur ->
                                    val reason = remember(pur.id, bizState.auditLog) {
                                        extractBizDeleteReason("PURCHASE", pur.id, null, bizState.auditLog)
                                    }
                                    TrashItemCard(
                                        badge = if (isUrdu) "خریداری" else "PURCHASE",
                                        title = "${pur.invoiceNumber} • ${pur.supplierNameSnapshot}",
                                        amountText = MoneyFormat.format(pur.totalAmountMinor, currency),
                                        dateText = DateFormatUtil.formatDateTime(pur.purchaseDateMillis, isUrdu),
                                        reason = reason,
                                        isUrdu = isUrdu,
                                        restoreTag = "trash_restore_purchase_${pur.id}",
                                        purgeTag = "trash_purge_purchase_${pur.id}",
                                        onRestore = {
                                            sound.playRestore()
                                            onRestoreBizPurchase(pur.id)
                                        },
                                        onPermanentDelete = {
                                            sound.playTap()
                                            confirmPurgeTarget = PermanentDeleteTarget.BizPurchase(pur, "${pur.invoiceNumber} • ${pur.supplierNameSnapshot}")
                                        },
                                    )
                                }
                                items(standaloneVoidedLedger, key = { "ledger_${it.id}" }) { entry ->
                                    val reason = remember(entry.id, entry.description, bizState.auditLog) {
                                        extractBizDeleteReason(entry.type.name, entry.id, entry.description, bizState.auditLog)
                                    }
                                    val cleanTitle = entry.description.replace(Regex("""\s*\[VOID: [^\]]*\]$"""), "").trim()
                                    TrashItemCard(
                                        badge = entry.type.labelEn.uppercase(),
                                        title = cleanTitle.ifBlank { entry.type.labelEn },
                                        amountText = MoneyFormat.format(entry.amountMinor, currency),
                                        dateText = DateFormatUtil.formatDateTime(entry.updatedAt, isUrdu),
                                        reason = reason,
                                        isUrdu = isUrdu,
                                        restoreTag = "trash_restore_ledger_${entry.id}",
                                        purgeTag = "trash_purge_ledger_${entry.id}",
                                        onRestore = {
                                            sound.playRestore()
                                            onRestoreBizLedger(entry.id)
                                        },
                                        onPermanentDelete = {
                                            sound.playTap()
                                            confirmPurgeTarget = PermanentDeleteTarget.BizLedger(entry, cleanTitle.ifBlank { entry.type.labelEn })
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmPurgeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmPurgeTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    if (isUrdu) "مستقل حذف کریں؟" else "Delete Permanently?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    if (isUrdu) {
                        "\"${target.label}\" ہمیشہ کے لیے حذف ہو جائے گا۔ اس عمل کو واپس نہیں کیا جا سکتا۔"
                    } else {
                        "\"${target.label}\" will be permanently erased and cannot be recovered."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        sound.playDelete()
                        when (target) {
                            is PermanentDeleteTarget.PersonalTx -> onPurgeTransaction(target.tx)
                            is PermanentDeleteTarget.Member -> onPurgeMember(target.member)
                            is PermanentDeleteTarget.BizSale -> onPurgeBizSale(target.sale.id)
                            is PermanentDeleteTarget.BizPurchase -> onPurgeBizPurchase(target.purchase.id)
                            is PermanentDeleteTarget.BizLedger -> onPurgeBizLedger(target.entry.id)
                        }
                        confirmPurgeTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("trash_confirm_purge_button"),
                ) {
                    Text(if (isUrdu) "ہمیشہ حذف کریں" else "Delete Forever", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmPurgeTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (isUrdu) "منسوخ" else "Cancel")
                }
            },
        )
    }

    if (showEmptyConfirm) {
        AlertDialog(
            onDismissRequest = { showEmptyConfirm = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = {
                Text(
                    if (isUrdu) "پورا ٹریش خالی کریں؟" else "Empty Entire Trash?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    if (isUrdu) {
                        "تمام $totalCount حذف شدہ ریکارڈز مستقل حذف ہو جائیں گے۔"
                    } else {
                        "All $totalCount deleted records across Personal, Members, and Business will be permanently erased."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        sound.playDelete()
                        showEmptyConfirm = false
                        onEmptyAllTrash()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("trash_confirm_empty_button"),
                ) {
                    Text(if (isUrdu) "سب حذف کریں" else "Empty All", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEmptyConfirm = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(if (isUrdu) "منسوخ" else "Cancel")
                }
            },
        )
    }
}

@Composable
private fun TrashItemCard(
    badge: String,
    title: String,
    amountText: String,
    dateText: String,
    reason: String?,
    isUrdu: Boolean,
    restoreTag: String,
    purgeTag: String,
    onRestore: () -> Unit,
    onPermanentDelete: () -> Unit,
) {
    GlassCard(cornerRadius = 20.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isUrdu) "حذف تاریخ: $dateText" else "Deleted: $dateText",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!reason.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isUrdu) "وجہ: $reason" else "Reason: $reason",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onRestore,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(restoreTag),
                ) {
                    Icon(Icons.Filled.RestoreFromTrash, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isUrdu) "بحال کریں" else "Restore", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onPermanentDelete,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(purgeTag),
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isUrdu) "مستقل حذف" else "Delete", maxLines = 1, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun EmptyTrashState(
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoDelete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun extractTxDeleteReason(txId: Long, auditLog: List<TransactionAuditEntity>): String? {
    val audit = auditLog.firstOrNull { it.transactionId == txId && it.action == "SOFT_DELETE" }
        ?: return null
    val marker = "Reason:"
    val idx = audit.summary.indexOf(marker, ignoreCase = true)
    return if (idx >= 0) {
        audit.summary.substring(idx + marker.length).trim().takeIf { it.isNotBlank() }
    } else {
        audit.summary.takeIf { it.isNotBlank() }
    }
}

private fun extractBizDeleteReason(
    entityType: String,
    entityId: Long,
    description: String?,
    auditLog: List<BusinessAuditLogEntity>,
): String? {
    val auditReason = auditLog.firstOrNull {
        it.entityType.equals(entityType, ignoreCase = true) &&
            it.entityId == entityId &&
            it.action.equals("DELETE", ignoreCase = true)
    }?.reason?.trim()
    if (!auditReason.isNullOrBlank()) return auditReason
    if (!description.isNullOrBlank()) {
        val match = Regex("""\[VOID:\s*([^\]]*)\]$""").find(description)
        if (match != null) return match.groupValues[1].trim().takeIf { it.isNotBlank() }
    }
    return null
}
