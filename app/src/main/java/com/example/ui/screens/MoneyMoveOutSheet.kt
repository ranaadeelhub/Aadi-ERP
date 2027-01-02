package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.repo.MoneyMoveOutResult
import com.example.i18n.LocalAppStrings
import com.example.ui.FinanceUiState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinanceColors
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

private enum class MoveOutStep {
    FORM, CONFIRM, SUCCESS
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoneyMoveOutSheet(
    state: FinanceUiState,
    onExecuteTransfer: (
        fromAccountId: Long,
        toAccountId: Long,
        amountMinor: Long,
        feeMinor: Long,
        note: String,
        timestamp: Long,
        onSuccess: (MoneyMoveOutResult, TransactionEntity?) -> Unit,
        onError: (String) -> Unit,
    ) -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val finColors = LocalFinanceColors.current
    val sound = com.example.util.LocalAppSound.current
    val isUrdu = state.prefs.language.isUrdu
    val currency = state.prefs.currencyCode
    val activeAccounts = remember(state.accounts) { state.accounts.filter { !it.isArchived } }

    var step by remember { mutableStateOf(MoveOutStep.FORM) }
    var sourceAccountId by remember { mutableLongStateOf(activeAccounts.firstOrNull()?.id ?: 0L) }
    var focusedMoveAccountId by remember { mutableStateOf<Long?>(null) }
    var destAccountId by remember {
        mutableLongStateOf(activeAccounts.firstOrNull { it.id != sourceAccountId }?.id ?: 0L)
    }
    var amountText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("") }
    var reasonText by remember { mutableStateOf("") }
    var timestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    var successResult by remember { mutableStateOf<MoneyMoveOutResult?>(null) }
    var createdTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val sourceAccount = activeAccounts.firstOrNull { it.id == sourceAccountId }
    val destAccount = activeAccounts.firstOrNull { it.id == destAccountId }
    val sourceBalance = state.accountBalances[sourceAccountId] ?: (sourceAccount?.openingBalanceMinor ?: 0L)
    val destBalance = state.accountBalances[destAccountId] ?: (destAccount?.openingBalanceMinor ?: 0L)
    val glassStr = strings.redesign.glass

    val priorToDestTxs = remember(state.transactions, destAccountId) {
        if (destAccountId == 0L) emptyList()
        else state.transactions.filter {
            !it.isDeleted && it.type == TransactionType.TRANSFER && it.toAccountId == destAccountId
        }
    }
    val priorToDestTotal = remember(priorToDestTxs) { priorToDestTxs.sumOf { it.amountMinor } }
    val priorFromPairTotal = remember(priorToDestTxs, sourceAccountId) {
        priorToDestTxs.filter { it.accountId == sourceAccountId }.sumOf { it.amountMinor }
    }

    val parsedAmount = MoneyFormat.parseToMinor(amountText) ?: 0L
    val parsedFee = MoneyFormat.parseToMinor(feeText) ?: 0L
    val totalDeduction = parsedAmount + parsedFee
    val remainingAfter = sourceBalance - totalDeduction
    val exceedsBalance = totalDeduction > 0L && totalDeduction > sourceBalance

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
        ) {
            when (step) {
                MoveOutStep.FORM -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(finColors.softBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(strings.moneyMoveOutTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(strings.redesign.glass.brandTitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(strings.fromAccountLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeAccounts.forEach { acc ->
                            val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                            AccountSelectCard(
                                account = acc,
                                balanceLabel = "${glassStr.availableShort} ${MoneyFormat.format(bal, currency)}",
                                isNegative = bal < 0L,
                                selected = sourceAccountId == acc.id,
                                isUrdu = isUrdu,
                                onClick = {
                                    sound.playSwitch()
                                    sourceAccountId = acc.id
                                    focusedMoveAccountId = acc.id
                                    if (destAccountId == acc.id) {
                                        destAccountId = activeAccounts.firstOrNull { it.id != acc.id }?.id ?: 0L
                                    }
                                    errorMessage = null
                                },
                                balanceTag = "move_out_src_balance_${acc.id}",
                                modifier = Modifier.testTag("move_out_src_${acc.id}")
                            )
                        }
                    }

                    // Visual transfer direction badge
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = finColors.softBlue,
                            border = BorderStroke(1.dp, finColors.glassBorder)
                        ) {
                            Icon(
                                Icons.Filled.ArrowDownward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(6.dp).size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))

                    Text(strings.toAccountLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeAccounts.forEach { acc ->
                            val bal = state.accountBalances[acc.id] ?: acc.openingBalanceMinor
                            AccountSelectCard(
                                account = acc,
                                balanceLabel = "${glassStr.availableShort} ${MoneyFormat.format(bal, currency)}",
                                isNegative = bal < 0L,
                                selected = destAccountId == acc.id,
                                isUrdu = isUrdu,
                                enabled = acc.id != sourceAccountId,
                                onClick = {
                                    sound.playSwitch()
                                    destAccountId = acc.id
                                    focusedMoveAccountId = acc.id
                                    errorMessage = null
                                },
                                balanceTag = "move_out_dst_balance_${acc.id}",
                                modifier = Modifier.testTag("move_out_dst_${acc.id}")
                            )
                        }
                    }

                    val moveMonthKey = remember { DateFormatUtil.monthKey() }
                    val focusedMoveAcc = activeAccounts.firstOrNull { it.id == focusedMoveAccountId }
                    AnimatedVisibility(
                        visible = focusedMoveAcc != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        if (focusedMoveAcc != null) {
                            val monthTransfers = remember(state.transactions, focusedMoveAcc.id, moveMonthKey) {
                                state.transactions.filter {
                                    !it.isDeleted &&
                                        it.type == TransactionType.TRANSFER &&
                                        DateFormatUtil.monthKey(it.timestamp) == moveMonthKey &&
                                        (it.toAccountId == focusedMoveAcc.id || it.accountId == focusedMoveAcc.id)
                                }
                            }
                            val monthIn = monthTransfers.filter { it.toAccountId == focusedMoveAcc.id }.sumOf { it.amountMinor }
                            val monthOut = monthTransfers.filter { it.accountId == focusedMoveAcc.id }.sumOf { it.amountMinor + it.transferFeeMinor }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFF4F46E5).copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, Color(0xFF4F46E5).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("move_out_focused_month_stats"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "${focusedMoveAcc.name} • ${if (isUrdu) "اس ماہ ٹرانسفر" else "This Month Transfers"}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF4F46E5),
                                        )
                                        Text(
                                            text = "${monthTransfers.size} ${if (isUrdu) "اندراجات" else "entries"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "+${MoneyFormat.format(monthIn, currency)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = Color(0xFF059669),
                                        )
                                        Text(
                                            text = "-${MoneyFormat.format(monthOut, currency)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = Color(0xFFDC2626),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (destAccount != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = finColors.softBlue,
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().testTag("move_out_recipient_highlight")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${glassStr.goingToLabel}: ${destAccount.name}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val sub = if (priorToDestTxs.isEmpty()) {
                                        glassStr.firstTimeRecipientHint
                                    } else {
                                        val baseCount = "${priorToDestTxs.size} ${glassStr.entriesCountSuffix}"
                                        if (priorFromPairTotal > 0L && priorFromPairTotal != priorToDestTotal && sourceAccount != null) {
                                            "$baseCount • ${sourceAccount.name}: ${MoneyFormat.format(priorFromPairTotal, currency)}"
                                        } else {
                                            baseCount
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.End
                                    ) {
                                        Text(
                                            text = glassStr.previouslySentLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = MoneyFormat.format(priorToDestTotal, currency),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    // Available Balance & Amount Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = finColors.glassSurface),
                        border = BorderStroke(1.dp, finColors.glassBorder)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.availableBalanceLabel, style = MaterialTheme.typography.labelMedium)
                                Text(
                                    MoneyFormat.format(sourceBalance, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (sourceBalance < 0) finColors.expense else MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = amountText,
                                onValueChange = { amountText = it; errorMessage = null },
                                label = { Text("${strings.amountLabel} ($currency)") },
                                textStyle = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("move_out_amount_input")
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1000, 5000, 10000).forEach { q ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val cur = amountText.toDoubleOrNull() ?: 0.0
                                            amountText = (cur.toLong() + q).toString()
                                            errorMessage = null
                                        },
                                        label = { Text("+$q") }
                                    )
                                }
                            }
                            if (parsedAmount > 0L) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.remainingAfterTransfer, style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        MoneyFormat.format(remainingAfter, currency),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (exceedsBalance) finColors.expense else finColors.income
                                    )
                                }
                            }
                        }
                    }

                    if (exceedsBalance) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(8.dp))
                                Text(strings.insufficientBalanceError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it; errorMessage = null },
                        label = { Text(strings.transferFeeLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("move_out_fee_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reasonText,
                        onValueChange = { reasonText = it; errorMessage = null },
                        label = { Text(strings.mandatoryNoteLabel) },
                        modifier = Modifier.fillMaxWidth().testTag("move_out_reason_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CalendarToday, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("${strings.dateLabel}: ${DateFormatUtil.formatDate(timestamp, isUrdu)}")
                    }

                    errorMessage?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text(strings.cancel)
                        }
                        Button(
                            onClick = {
                                when {
                                    activeAccounts.size < 2 || sourceAccountId == 0L || destAccountId == 0L ->
                                        errorMessage = strings.sameAccountError
                                    sourceAccountId == destAccountId ->
                                        errorMessage = strings.sameAccountError
                                    parsedAmount <= 0L ->
                                        errorMessage = strings.invalidAmountError
                                    exceedsBalance ->
                                        errorMessage = strings.insufficientBalanceError
                                    reasonText.isBlank() ->
                                        errorMessage = strings.noteRequiredError
                                    else -> {
                                        errorMessage = null
                                        step = MoveOutStep.CONFIRM
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("move_out_review_button")
                        ) {
                            Text(strings.reviewTransfer)
                        }
                    }
                }

                MoveOutStep.CONFIRM -> {
                    Text(strings.confirmTransferTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(strings.fromAccountLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(sourceAccount?.name ?: "", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(strings.toAccountLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(destAccount?.name ?: "", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            HorizontalDivider()
                            ConfirmLine(strings.amountLabel, MoneyFormat.format(parsedAmount, currency))
                            if (parsedFee > 0L) {
                                ConfirmLine(strings.transferFeeLabel, MoneyFormat.format(parsedFee, currency))
                            }
                            ConfirmLine(strings.dateLabel, DateFormatUtil.formatDate(timestamp, isUrdu))
                            ConfirmLine(strings.mandatoryNoteLabel, reasonText.trim())
                            if (destAccount != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = finColors.softBlue,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "${glassStr.previouslySentLabel} (${destAccount.name})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            MoneyFormat.format(priorToDestTotal, currency),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            HorizontalDivider()
                            ConfirmLine(
                                "${sourceAccount?.name ?: ""} (${strings.remainingAfterTransfer})",
                                MoneyFormat.format(remainingAfter, currency)
                            )
                            ConfirmLine(
                                "${destAccount?.name ?: ""} (${strings.updatedBalanceLabel})",
                                MoneyFormat.format(destBalance + parsedAmount, currency)
                            )
                        }
                    }

                    errorMessage?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { step = MoveOutStep.FORM }, modifier = Modifier.weight(1f)) {
                            Text(strings.back)
                        }
                        Button(
                            onClick = {
                                sound.playTransfer()
                                onExecuteTransfer(
                                    sourceAccountId,
                                    destAccountId,
                                    parsedAmount,
                                    parsedFee,
                                    reasonText.trim(),
                                    timestamp,
                                    { res, tx ->
                                        successResult = res
                                        createdTx = tx
                                        step = MoveOutStep.SUCCESS
                                    },
                                    { err ->
                                        errorMessage = err
                                    }
                                )
                            },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4F46E5),
                                contentColor = Color.White,
                            ),
                            modifier = Modifier.weight(1f).testTag("move_out_confirm_button")
                        ) {
                            Text(strings.confirmAndMoveMoney, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                MoveOutStep.SUCCESS -> {
                    val res = successResult
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(finColors.incomeContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = finColors.income,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(strings.transferSuccessTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            MoneyFormat.format(parsedAmount, currency),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (res != null) {
                            Spacer(Modifier.height(12.dp))
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ConfirmLine(strings.transferReferenceLabel, res.transferReference)
                                    ConfirmLine(strings.dateLabel, DateFormatUtil.formatDateTime(res.timestamp, isUrdu))
                                    ConfirmLine("${sourceAccount?.name ?: ""} ${strings.updatedBalanceLabel}", MoneyFormat.format(res.sourceAfterMinor, currency))
                                    ConfirmLine("${destAccount?.name ?: ""} ${strings.updatedBalanceLabel}", MoneyFormat.format(res.destAfterMinor, currency))
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            createdTx?.let { tx ->
                                OutlinedButton(
                                    onClick = {
                                        onDismiss()
                                        onOpenReceipt(tx)
                                    },
                                    modifier = Modifier.weight(1f).testTag("move_out_receipt_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.pdfTransferReceipt, maxLines = 1)
                                }
                            }
                            Button(
                                onClick = onDismiss,
                                modifier = Modifier.weight(1f).testTag("move_out_done_button")
                            ) {
                                Text(strings.done)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { timestamp = it }
                    showDatePicker = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun AccountSelectCard(
    account: AccountEntity,
    balanceLabel: String,
    isNegative: Boolean,
    selected: Boolean,
    isUrdu: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    balanceTag: String? = null,
    modifier: Modifier = Modifier,
) {
    val finColors = LocalFinanceColors.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = when {
            !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = account.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            if (account.bankName.isNotBlank()) {
                Text(account.bankName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(if (isUrdu) account.type.labelUr else account.type.labelEn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = balanceLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                    isNegative -> finColors.expense
                    else -> MaterialTheme.colorScheme.primary
                },
                modifier = if (balanceTag != null) Modifier.testTag(balanceTag) else Modifier
            )
        }
    }
}

@Composable
private fun ConfirmLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
