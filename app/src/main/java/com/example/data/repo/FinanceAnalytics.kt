package com.example.data.repo

import com.example.data.db.AccountEntity
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.LoanDirection
import com.example.data.db.LoanEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSplitEntity
import com.example.data.db.TransactionType

data class BalanceSnapshot(
    val accountId: Long,
    val previousBalanceMinor: Long,
    val updatedBalanceMinor: Long,
    val destAccountId: Long? = null,
    val destPreviousBalanceMinor: Long? = null,
    val destUpdatedBalanceMinor: Long? = null,
)

data class MemberStatementEntry(
    val transaction: TransactionEntity,
    val dateTimeMillis: Long,
    val txId: Long,
    val typeLabelEn: String,
    val typeLabelUr: String,
    val description: String,
    val accountName: String,
    val moneyInMinor: Long,
    val moneyOutMinor: Long,
    val runningBalanceMinor: Long,
)

data class MemberStatementReport(
    val member: FamilyMemberEntity,
    val startMillis: Long?,
    val endMillis: Long?,
    val generatedAtMillis: Long,
    val openingBalanceMinor: Long,
    val totalIncomeMinor: Long,
    val totalExpensesMinor: Long,
    val totalReceivedMinor: Long,
    val totalPaidMinor: Long,
    val closingBalanceMinor: Long,
    val entries: List<MemberStatementEntry>,
)

data class AccountLedgerEntry(
    val transaction: TransactionEntity,
    val moneyInMinor: Long,
    val moneyOutMinor: Long,
    val runningBalanceMinor: Long,
    val typeLabelEn: String,
    val typeLabelUr: String,
    val description: String,
)

data class AccountLedgerSummary(
    val totalInflowMinor: Long,
    val totalOutflowMinor: Long,
    val closingBalanceMinor: Long,
    val entries: List<AccountLedgerEntry>,
)

object FinanceAnalytics {

    fun computeBalanceSnapshotForTransaction(
        txId: Long,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        loans: List<LoanEntity>,
    ): BalanceSnapshot? {
        val target = transactions.firstOrNull { it.id == txId && !it.isDeleted } ?: return null
        val balances = accounts.associate { it.id to it.openingBalanceMinor }.toMutableMap()
        val loanById = loans.associateBy { it.id }

        val sorted = transactions
            .filter { !it.isDeleted }
            .sortedWith(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })

        for (tx in sorted) {
            if (tx.id == txId) {
                val prevSrc = balances[tx.accountId] ?: 0L
                val prevDst = tx.toAccountId?.let { balances[it] ?: 0L }
                applyTransactionToBalances(tx, balances, loanById)
                val updSrc = balances[tx.accountId] ?: 0L
                val updDst = tx.toAccountId?.let { balances[it] ?: 0L }
                return BalanceSnapshot(
                    accountId = tx.accountId,
                    previousBalanceMinor = prevSrc,
                    updatedBalanceMinor = updSrc,
                    destAccountId = tx.toAccountId,
                    destPreviousBalanceMinor = prevDst,
                    destUpdatedBalanceMinor = updDst,
                )
            }
            applyTransactionToBalances(tx, balances, loanById)
        }
        return null
    }

    internal fun applyTransactionToBalances(
        tx: TransactionEntity,
        balances: MutableMap<Long, Long>,
        loanById: Map<Long, LoanEntity>,
    ) {
        when (tx.type) {
            TransactionType.INCOME,
            TransactionType.BALANCE_ADJUSTMENT,
            TransactionType.LOAN_RECEIVED,
            TransactionType.COMMITTEE_PAYOUT -> {
                balances[tx.accountId] = (balances[tx.accountId] ?: 0L) + tx.amountMinor
            }
            TransactionType.EXPENSE,
            TransactionType.LOAN_GIVEN,
            TransactionType.SAVINGS_CONTRIBUTION,
            TransactionType.COMMITTEE_CONTRIBUTION -> {
                balances[tx.accountId] = (balances[tx.accountId] ?: 0L) - tx.amountMinor
            }
            TransactionType.TRANSFER -> {
                balances[tx.accountId] = (balances[tx.accountId] ?: 0L) - tx.amountMinor
                tx.toAccountId?.let { dest ->
                    balances[dest] = (balances[dest] ?: 0L) + tx.amountMinor
                }
            }
            TransactionType.LOAN_REPAYMENT -> {
                val loan = tx.linkedEntityId?.let { loanById[it] }
                val delta = if (loan?.direction == LoanDirection.LENT) tx.amountMinor else -tx.amountMinor
                balances[tx.accountId] = (balances[tx.accountId] ?: 0L) + delta
            }
        }
    }

    fun computeMemberStatement(
        member: FamilyMemberEntity,
        startMillis: Long?,
        endMillis: Long?,
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        splits: List<TransactionSplitEntity>,
        loans: List<LoanEntity>,
        generatedAtMillis: Long = System.currentTimeMillis(),
    ): MemberStatementReport {
        val accountMap = accounts.associateBy { it.id }
        val splitsByTx = splits.groupBy { it.transactionId }
        val loanById = loans.associateBy { it.id }

        val sorted = transactions
            .filter { !it.isDeleted }
            .sortedWith(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })

        var openingBalance = 0L
        var runningBalance = 0L
        var totalIncome = 0L
        var totalExpenses = 0L
        var totalReceived = 0L
        var totalPaid = 0L
        val entries = mutableListOf<MemberStatementEntry>()

        for (tx in sorted) {
            val txSplits = splitsByTx[tx.id]
            val attributedAmount: Long? = if (!txSplits.isNullOrEmpty()) {
                txSplits.firstOrNull { it.memberId == member.id }?.amountMinor
            } else if (tx.memberId == member.id) {
                tx.amountMinor
            } else {
                null
            }
            if (attributedAmount == null || attributedAmount <= 0L) continue

            val (inMinor, outMinor) = when (tx.type) {
                TransactionType.INCOME -> attributedAmount to 0L
                TransactionType.BALANCE_ADJUSTMENT,
                TransactionType.LOAN_RECEIVED,
                TransactionType.COMMITTEE_PAYOUT -> attributedAmount to 0L
                TransactionType.EXPENSE,
                TransactionType.LOAN_GIVEN,
                TransactionType.SAVINGS_CONTRIBUTION,
                TransactionType.COMMITTEE_CONTRIBUTION -> 0L to attributedAmount
                TransactionType.LOAN_REPAYMENT -> {
                    val loan = tx.linkedEntityId?.let { loanById[it] }
                    if (loan?.direction == LoanDirection.LENT) attributedAmount to 0L else 0L to attributedAmount
                }
                TransactionType.TRANSFER -> 0L to 0L
            }

            if (startMillis != null && tx.timestamp < startMillis) {
                openingBalance += (inMinor - outMinor)
                runningBalance = openingBalance
                continue
            }
            if (endMillis != null && tx.timestamp > endMillis) {
                continue
            }

            if (tx.type == TransactionType.INCOME) {
                totalIncome += attributedAmount
            }
            if (tx.type == TransactionType.EXPENSE) {
                totalExpenses += attributedAmount
            }
            totalReceived += inMinor
            totalPaid += outMinor
            runningBalance += (inMinor - outMinor)

            val (typeEn, typeUr) = transactionTypeLabels(tx.type)
            val srcName = accountMap[tx.accountId]?.name ?: "Account #${tx.accountId}"
            val dstName = tx.toAccountId?.let { accountMap[it]?.name ?: "Account #$it" }
            val accDisplay = if (tx.type == TransactionType.TRANSFER && dstName != null) {
                "$srcName -> $dstName"
            } else {
                srcName
            }

            entries.add(
                MemberStatementEntry(
                    transaction = tx,
                    dateTimeMillis = tx.timestamp,
                    txId = tx.id,
                    typeLabelEn = typeEn,
                    typeLabelUr = typeUr,
                    description = tx.note.ifBlank { typeEn },
                    accountName = accDisplay,
                    moneyInMinor = inMinor,
                    moneyOutMinor = outMinor,
                    runningBalanceMinor = runningBalance,
                )
            )
        }

        return MemberStatementReport(
            member = member,
            startMillis = startMillis,
            endMillis = endMillis,
            generatedAtMillis = generatedAtMillis,
            openingBalanceMinor = openingBalance,
            totalIncomeMinor = totalIncome,
            totalExpensesMinor = totalExpenses,
            totalReceivedMinor = totalReceived,
            totalPaidMinor = totalPaid,
            closingBalanceMinor = runningBalance,
            entries = entries,
        )
    }

    fun computeAccountLedger(
        account: AccountEntity,
        transactions: List<TransactionEntity>,
        loans: List<LoanEntity>,
    ): AccountLedgerSummary {
        val loanById = loans.associateBy { it.id }
        val sorted = transactions
            .filter { !it.isDeleted && (it.accountId == account.id || it.toAccountId == account.id) }
            .sortedWith(compareBy<TransactionEntity> { it.timestamp }.thenBy { it.id })

        var running = account.openingBalanceMinor
        var totalIn = 0L
        var totalOut = 0L
        val entries = mutableListOf<AccountLedgerEntry>()

        for (tx in sorted) {
            val (inMinor, outMinor) = when (tx.type) {
                TransactionType.INCOME,
                TransactionType.BALANCE_ADJUSTMENT,
                TransactionType.LOAN_RECEIVED,
                TransactionType.COMMITTEE_PAYOUT -> {
                    if (tx.accountId == account.id) tx.amountMinor to 0L else 0L to 0L
                }
                TransactionType.EXPENSE,
                TransactionType.LOAN_GIVEN,
                TransactionType.SAVINGS_CONTRIBUTION,
                TransactionType.COMMITTEE_CONTRIBUTION -> {
                    if (tx.accountId == account.id) 0L to tx.amountMinor else 0L to 0L
                }
                TransactionType.TRANSFER -> {
                    val mIn = if (tx.toAccountId == account.id) tx.amountMinor else 0L
                    val mOut = if (tx.accountId == account.id) tx.amountMinor else 0L
                    mIn to mOut
                }
                TransactionType.LOAN_REPAYMENT -> {
                    if (tx.accountId == account.id) {
                        val loan = tx.linkedEntityId?.let { loanById[it] }
                        if (loan?.direction == LoanDirection.LENT) tx.amountMinor to 0L else 0L to tx.amountMinor
                    } else 0L to 0L
                }
            }
            if (inMinor == 0L && outMinor == 0L) continue
            totalIn += inMinor
            totalOut += outMinor
            running += (inMinor - outMinor)
            val (typeEn, typeUr) = transactionTypeLabels(tx.type)
            entries.add(
                AccountLedgerEntry(
                    transaction = tx,
                    moneyInMinor = inMinor,
                    moneyOutMinor = outMinor,
                    runningBalanceMinor = running,
                    typeLabelEn = typeEn,
                    typeLabelUr = typeUr,
                    description = tx.note.ifBlank { typeEn },
                )
            )
        }
        return AccountLedgerSummary(
            totalInflowMinor = totalIn,
            totalOutflowMinor = totalOut,
            closingBalanceMinor = running,
            entries = entries,
        )
    }

    fun transactionTypeLabels(type: TransactionType): Pair<String, String> = when (type) {
        TransactionType.INCOME -> "Income" to "آمدنی"
        TransactionType.EXPENSE -> "Expense" to "اخراجات"
        TransactionType.TRANSFER -> "Money Move Out / Transfer" to "رقم منتقلی"
        TransactionType.BALANCE_ADJUSTMENT -> "Balance Adjustment" to "بیلنس ایڈجسٹمنٹ"
        TransactionType.LOAN_GIVEN -> "Loan Given" to "دیا گیا قرض"
        TransactionType.LOAN_RECEIVED -> "Loan Received" to "لیا گیا قرض"
        TransactionType.LOAN_REPAYMENT -> "Loan Repayment" to "قرض واپسی"
        TransactionType.SAVINGS_CONTRIBUTION -> "Savings Contribution" to "بچت"
        TransactionType.COMMITTEE_CONTRIBUTION -> "Committee Payment" to "کمیٹی قسط"
        TransactionType.COMMITTEE_PAYOUT -> "Committee Payout" to "کمیٹی وصولی"
    }
}
