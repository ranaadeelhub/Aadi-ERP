package com.example.data.repo

import androidx.room.withTransaction
import com.example.data.db.AccountEntity
import com.example.data.db.AccountScope
import com.example.data.db.AccountType
import com.example.data.db.AppDatabase
import com.example.data.db.AssetLiabilityEntity
import com.example.data.db.AssetLiabilityKind
import com.example.data.db.AttachmentEntity
import com.example.data.db.BillEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.CommitteeEntity
import com.example.data.db.CommitteePaymentEntity
import com.example.data.db.DefaultSeedData
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.InstallmentEntity
import com.example.data.db.LoanDirection
import com.example.data.db.LoanEntity
import com.example.data.db.LoanRepaymentEntity
import com.example.data.db.RecurrenceFrequency
import com.example.data.db.RecurringRuleEntity
import com.example.data.db.SavingsGoalEntity
import com.example.data.db.TransactionAuditEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSplitEntity
import com.example.data.db.TransactionType
import com.example.util.DateFormatUtil
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class SplitInput(
    val memberId: Long,
    val amountMinor: Long,
)

data class MoneyMoveOutResult(
    val transferTxId: Long,
    val transferReference: String,
    val sourceBeforeMinor: Long,
    val sourceAfterMinor: Long,
    val destBeforeMinor: Long,
    val destAfterMinor: Long,
    val timestamp: Long,
)

class FinanceRepository(private val db: AppDatabase) {
    private val accountDao = db.accountDao()
    private val memberDao = db.familyMemberDao()
    private val categoryDao = db.categoryDao()
    private val txDao = db.transactionDao()
    private val budgetGoalDao = db.budgetGoalDao()
    private val phase2Dao = db.phase2Dao()

    val accountsFlow: Flow<List<AccountEntity>> = accountDao.observeAll()
    val membersFlow: Flow<List<FamilyMemberEntity>> = memberDao.observeActive()
    val deletedMembersFlow: Flow<List<FamilyMemberEntity>> = memberDao.observeDeleted()
    val allMembersFlow: Flow<List<FamilyMemberEntity>> = memberDao.observeAll()
    val categoriesFlow: Flow<List<CategoryEntity>> = categoryDao.observeAll()
    val activeTransactionsFlow: Flow<List<TransactionEntity>> = txDao.observeActive()
    val deletedTransactionsFlow: Flow<List<TransactionEntity>> = txDao.observeDeleted()
    val splitsFlow: Flow<List<TransactionSplitEntity>> = txDao.observeAllSplits()
    val auditLogFlow: Flow<List<TransactionAuditEntity>> = txDao.observeAuditLog()
    val attachmentsFlow: Flow<List<AttachmentEntity>> = txDao.observeAllAttachments()
    val budgetsFlow: Flow<List<BudgetEntity>> = budgetGoalDao.observeBudgets()
    val goalsFlow: Flow<List<SavingsGoalEntity>> = budgetGoalDao.observeGoals()
    val loansFlow: Flow<List<LoanEntity>> = phase2Dao.observeLoans()
    val repaymentsFlow: Flow<List<LoanRepaymentEntity>> = phase2Dao.observeRepayments()
    val billsFlow: Flow<List<BillEntity>> = phase2Dao.observeBills()
    val installmentsFlow: Flow<List<InstallmentEntity>> = phase2Dao.observeInstallments()
    val committeesFlow: Flow<List<CommitteeEntity>> = phase2Dao.observeCommittees()
    val committeePaymentsFlow: Flow<List<CommitteePaymentEntity>> = phase2Dao.observeCommitteePayments()
    val recurringRulesFlow: Flow<List<RecurringRuleEntity>> = phase2Dao.observeRecurringRules()
    val assetsLiabilitiesFlow: Flow<List<AssetLiabilityEntity>> = phase2Dao.observeAssetsLiabilities()

    suspend fun ensureSeeded() {
        val existingCats = categoryDao.getAllOnce()
        if (existingCats.isEmpty()) {
            categoryDao.insertAll(DefaultSeedData.allDefaultCategories)
        }
    }

    suspend fun seedDefaultAccountsIfEmpty(currency: String) {
        if (accountDao.getAllOnce().isEmpty()) {
            accountDao.insert(AccountEntity(name = "Cash", type = AccountType.CASH, currency = currency))
            accountDao.insert(AccountEntity(name = "Bank", type = AccountType.BANK, currency = currency))
            accountDao.insert(AccountEntity(name = "JazzCash", type = AccountType.JAZZCASH, currency = currency))
            accountDao.insert(AccountEntity(name = "Easypaisa", type = AccountType.EASYPAISA, currency = currency))
        }
    }

    // Accounts
    suspend fun createAccount(
        name: String,
        type: AccountType,
        scope: AccountScope,
        currency: String,
        openingBalanceMinor: Long,
        bankName: String = "",
    ): Long {
        require(name.isNotBlank()) { "Account name cannot be blank" }
        return accountDao.insert(
            AccountEntity(
                name = name.trim(),
                type = type,
                scope = scope,
                currency = currency,
                openingBalanceMinor = openingBalanceMinor,
                bankName = bankName.trim()
            )
        )
    }

    suspend fun updateAccount(account: AccountEntity) {
        require(account.name.isNotBlank()) { "Account name cannot be blank" }
        val existing = accountDao.getById(account.id)
        // Original opening balance cannot be altered once account is created
        val preservedOpening = existing?.openingBalanceMinor ?: account.openingBalanceMinor
        accountDao.update(
            account.copy(
                name = account.name.trim(),
                bankName = account.bankName.trim(),
                openingBalanceMinor = preservedOpening
            )
        )
    }

    suspend fun addBalanceAdjustment(
        accountId: Long,
        amountMinor: Long,
        timestamp: Long = System.currentTimeMillis(),
        reason: String,
        reference: String = "",
    ): Long {
        require(amountMinor > 0L) { "Adjustment amount must be greater than zero" }
        require(reason.isNotBlank()) { "Adjustment reason is required" }
        return db.withTransaction {
            val acc = accountDao.getById(accountId) ?: error("Account not found")
            val refValue = reference.trim().ifBlank {
                val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(timestamp))
                "ADJ-$datePart-${(System.currentTimeMillis() % 100000L).toString().padStart(5, '0')}"
            }
            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.BALANCE_ADJUSTMENT,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    note = reason.trim(),
                    timestamp = timestamp,
                    reference = refValue,
                    paymentMethod = "Balance Adjustment",
                )
            )
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "BALANCE_ADJUSTMENT",
                    summary = "${acc.name}: ${reason.trim()}",
                    previousAmountMinor = null,
                    newAmountMinor = amountMinor
                )
            )
            txId
        }
    }

    suspend fun setAccountArchived(accountId: Long, archived: Boolean) {
        accountDao.setArchived(accountId, archived)
    }

    // Family members
    suspend fun saveFamilyMember(member: FamilyMemberEntity): Long {
        require(member.name.isNotBlank()) { "Member name cannot be blank" }
        return memberDao.insert(member.copy(name = member.name.trim(), relationship = member.relationship.trim()))
    }

    suspend fun softDeleteFamilyMember(memberId: Long, reason: String) {
        val trimmed = reason.trim()
        require(trimmed.length >= 5) { "Deletion reason must be at least 5 characters" }
        memberDao.softDelete(memberId, System.currentTimeMillis(), trimmed)
    }

    suspend fun deleteFamilyMember(member: FamilyMemberEntity) {
        softDeleteFamilyMember(member.id, "Archived by user")
    }

    suspend fun restoreFamilyMember(member: FamilyMemberEntity) {
        memberDao.restore(member.id)
    }

    suspend fun purgeFamilyMember(member: FamilyMemberEntity) {
        memberDao.purge(member.id)
    }

    suspend fun emptyPersonalTrash() {
        db.withTransaction {
            val deletedTxs = txDao.getAllOnce().filter { it.isDeleted }
            deletedTxs.forEach { tx ->
                txDao.insertAudit(
                    TransactionAuditEntity(
                        transactionId = tx.id,
                        action = "PURGE",
                        summary = "Emptied from Trash • ${tx.type.name}: ${tx.note}",
                        previousAmountMinor = tx.amountMinor,
                        newAmountMinor = null,
                    )
                )
                txDao.purge(tx.id)
            }
            val deletedMembers = memberDao.getAllOnce().filter { it.isDeleted }
            deletedMembers.forEach { member ->
                memberDao.purge(member.id)
            }
        }
    }

    // Categories
    suspend fun createCustomCategory(
        name: String,
        type: CategoryType,
        iconKey: String = "custom",
    ): Long {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Category name cannot be blank" }
        val existing = categoryDao.getAllOnce().any {
            it.type == type && it.name.trim().equals(trimmed, ignoreCase = true)
        }
        require(!existing) { "Category \"$trimmed\" already exists" }
        val normalizedIcon = iconKey.trim().ifBlank { "custom" }
        return categoryDao.insert(
            CategoryEntity(
                name = trimmed,
                nameUrdu = trimmed,
                type = type,
                iconKey = normalizedIcon,
                isCustom = true
            )
        )
    }

    suspend fun updateCustomCategory(category: CategoryEntity, newName: String) {
        require(category.isCustom) { "Built-in categories cannot be renamed" }
        require(newName.isNotBlank()) { "Category name cannot be blank" }
        val trimmed = newName.trim()
        categoryDao.update(category.copy(name = trimmed, nameUrdu = trimmed))
    }

    suspend fun updateAnyCategory(category: CategoryEntity, newName: String, newNameUrdu: String) {
        val trimmed = newName.trim()
        require(trimmed.isNotBlank()) { "Category name cannot be blank" }
        val trimmedUrdu = newNameUrdu.trim().ifBlank { trimmed }
        categoryDao.update(category.copy(name = trimmed, nameUrdu = trimmedUrdu))
    }

    suspend fun deleteCustomCategory(categoryId: Long) {
        categoryDao.deleteCustom(categoryId)
    }

    // Transactions (Income, Expense, Transfer with optional fee, Splits, Receipt)
    suspend fun recordTransaction(
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        toAccountId: Long? = null,
        categoryId: Long? = null,
        memberId: Long? = null,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
        transferFeeMinor: Long = 0L,
        splits: List<SplitInput> = emptyList(),
        receiptUri: String? = null,
        dedupeKey: String? = null,
        reference: String = "",
        paymentMethod: String = "",
        transferReference: String = "",
    ): Long {
        require(amountMinor > 0L) { "Amount must be greater than zero" }
        require(note.isNotBlank()) { "Mandatory note/reason is required" }
        if (type == TransactionType.TRANSFER) {
            require(toAccountId != null && toAccountId != accountId) {
                "Transfer requires a distinct destination account"
            }
        }
        if (splits.isNotEmpty()) {
            val splitSum = splits.sumOf { it.amountMinor }
            require(splitSum == amountMinor) { "Split amounts must equal total amount" }
            require(splits.all { it.amountMinor > 0L }) { "Each split must be positive" }
        }

        return db.withTransaction {
            if (!dedupeKey.isNullOrBlank()) {
                val dup = txDao.findByDedupeKey(dedupeKey)
                if (dup != null) return@withTransaction dup.id
            }

            val resolvedTransferRef = if (type == TransactionType.TRANSFER) {
                transferReference.trim().ifBlank { generateTransferReference(timestamp) }
            } else transferReference.trim()

            val resolvedMethod = paymentMethod.trim().ifBlank {
                defaultPaymentMethodFor(accountDao.getById(accountId)?.type, type)
            }

            val txId = txDao.insert(
                TransactionEntity(
                    type = type,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    toAccountId = toAccountId,
                    categoryId = categoryId,
                    memberId = if (splits.isNotEmpty()) null else memberId,
                    note = note.trim(),
                    timestamp = timestamp,
                    transferFeeMinor = if (type == TransactionType.TRANSFER) transferFeeMinor else 0L,
                    dedupeKey = dedupeKey,
                    reference = reference.trim(),
                    paymentMethod = resolvedMethod,
                    transferReference = resolvedTransferRef,
                )
            )

            if (splits.isNotEmpty()) {
                txDao.insertSplits(
                    splits.map {
                        TransactionSplitEntity(
                            transactionId = txId,
                            memberId = it.memberId,
                            amountMinor = it.amountMinor
                        )
                    }
                )
            }

            if (!receiptUri.isNullOrBlank()) {
                txDao.insertAttachment(
                    AttachmentEntity(transactionId = txId, uri = receiptUri, caption = note.trim())
                )
            }

            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "${type.name}: ${note.trim()}",
                    previousAmountMinor = null,
                    newAmountMinor = amountMinor
                )
            )

            // Transfer fee recorded separately as an expense so transfers themselves stay neutral
            if (type == TransactionType.TRANSFER && transferFeeMinor > 0L) {
                val otherCatId = categoryDao.getAllOnce()
                    .firstOrNull { it.type == CategoryType.EXPENSE && it.name.equals("Other", ignoreCase = true) }?.id
                val feeId = txDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE,
                        amountMinor = transferFeeMinor,
                        accountId = accountId,
                        categoryId = otherCatId,
                        note = "Transfer fee: ${note.trim()}",
                        timestamp = timestamp,
                        linkedEntityId = txId,
                        reference = resolvedTransferRef,
                        paymentMethod = resolvedMethod,
                        transferReference = resolvedTransferRef,
                    )
                )
                txDao.insertAudit(
                    TransactionAuditEntity(
                        transactionId = feeId,
                        action = "CREATE",
                        summary = "Transfer fee for tx #$txId ($resolvedTransferRef)",
                        newAmountMinor = transferFeeMinor
                    )
                )
            }

            txId
        }
    }

    suspend fun executeMoneyMoveOut(
        fromAccountId: Long,
        toAccountId: Long,
        amountMinor: Long,
        transferFeeMinor: Long = 0L,
        note: String,
        timestamp: Long = System.currentTimeMillis(),
    ): MoneyMoveOutResult {
        require(amountMinor > 0L) { "Transfer amount must be greater than zero" }
        require(transferFeeMinor >= 0L) { "Transfer fee cannot be negative" }
        require(fromAccountId != toAccountId) { "Source and destination accounts must differ" }
        require(note.isNotBlank()) { "Transfer description or reason is required" }

        return db.withTransaction {
            val allAccounts = accountDao.getAllOnce()
            val allTxs = txDao.getAllOnce()
            val allLoans = phase2Dao.getAllLoansOnce()
            val balances = computeAccountBalances(allAccounts, allTxs, allLoans)

            val sourceBefore = balances[fromAccountId] ?: error("Source account not found")
            val destBefore = balances[toAccountId] ?: error("Destination account not found")
            val totalDeduction = amountMinor + transferFeeMinor
            require(sourceBefore >= totalDeduction) {
                "Insufficient available balance in source account"
            }

            val transferRef = generateTransferReference(timestamp)
            val srcAcc = allAccounts.firstOrNull { it.id == fromAccountId }
            val resolvedMethod = defaultPaymentMethodFor(srcAcc?.type, TransactionType.TRANSFER)

            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.TRANSFER,
                    amountMinor = amountMinor,
                    accountId = fromAccountId,
                    toAccountId = toAccountId,
                    note = note.trim(),
                    timestamp = timestamp,
                    transferFeeMinor = transferFeeMinor,
                    reference = transferRef,
                    paymentMethod = resolvedMethod,
                    transferReference = transferRef,
                )
            )

            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "TRANSFER ($transferRef): ${note.trim()}",
                    previousAmountMinor = null,
                    newAmountMinor = amountMinor
                )
            )

            if (transferFeeMinor > 0L) {
                val otherCatId = categoryDao.getAllOnce()
                    .firstOrNull { it.type == CategoryType.EXPENSE && it.name.equals("Other", ignoreCase = true) }?.id
                val feeId = txDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE,
                        amountMinor = transferFeeMinor,
                        accountId = fromAccountId,
                        categoryId = otherCatId,
                        note = "Transfer fee: ${note.trim()}",
                        timestamp = timestamp,
                        linkedEntityId = txId,
                        reference = transferRef,
                        paymentMethod = resolvedMethod,
                        transferReference = transferRef,
                    )
                )
                txDao.insertAudit(
                    TransactionAuditEntity(
                        transactionId = feeId,
                        action = "CREATE",
                        summary = "Transfer fee for $transferRef",
                        newAmountMinor = transferFeeMinor
                    )
                )
            }

            MoneyMoveOutResult(
                transferTxId = txId,
                transferReference = transferRef,
                sourceBeforeMinor = sourceBefore,
                sourceAfterMinor = sourceBefore - totalDeduction,
                destBeforeMinor = destBefore,
                destAfterMinor = destBefore + amountMinor,
                timestamp = timestamp,
            )
        }
    }

    private fun generateTransferReference(timestamp: Long): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(timestamp))
        val randPart = ((System.nanoTime() / 1000L) % 100000L).let { if (it < 0) -it else it }
            .toString()
            .padStart(5, '0')
        return "TRF-$datePart-$randPart"
    }

    private fun defaultPaymentMethodFor(accountType: AccountType?, txType: TransactionType): String {
        if (txType == TransactionType.BALANCE_ADJUSTMENT) return "Balance Adjustment"
        return when (accountType) {
            AccountType.CASH -> "Cash"
            AccountType.BANK -> "Bank Transfer"
            AccountType.JAZZCASH -> "JazzCash"
            AccountType.EASYPAISA -> "Easypaisa"
            AccountType.OTHER, null -> if (txType == TransactionType.TRANSFER) "Internal Transfer" else "Account"
        }
    }

    suspend fun updateTransaction(
        existing: TransactionEntity,
        newType: TransactionType,
        newAmountMinor: Long,
        newAccountId: Long,
        newToAccountId: Long?,
        newCategoryId: Long?,
        newMemberId: Long?,
        newNote: String,
        newTimestamp: Long,
        newSplits: List<SplitInput> = emptyList(),
        newReceiptUri: String? = null,
    ) {
        require(newAmountMinor > 0L) { "Amount must be greater than zero" }
        require(newNote.isNotBlank()) { "Mandatory note/reason is required" }
        if (newType == TransactionType.TRANSFER) {
            require(newToAccountId != null && newToAccountId != newAccountId) {
                "Transfer requires a distinct destination account"
            }
        }
        if (newSplits.isNotEmpty()) {
            require(newSplits.sumOf { it.amountMinor } == newAmountMinor) {
                "Split amounts must equal total amount"
            }
        }

        db.withTransaction {
            val updated = existing.copy(
                type = newType,
                amountMinor = newAmountMinor,
                accountId = newAccountId,
                toAccountId = newToAccountId,
                categoryId = newCategoryId,
                memberId = if (newSplits.isNotEmpty()) null else newMemberId,
                note = newNote.trim(),
                timestamp = newTimestamp,
            )
            txDao.update(updated)
            txDao.deleteSplitsForTransaction(existing.id)
            if (newSplits.isNotEmpty()) {
                txDao.insertSplits(
                    newSplits.map {
                        TransactionSplitEntity(
                            transactionId = existing.id,
                            memberId = it.memberId,
                            amountMinor = it.amountMinor
                        )
                    }
                )
            }
            txDao.deleteAttachmentsForTransaction(existing.id)
            if (!newReceiptUri.isNullOrBlank()) {
                txDao.insertAttachment(
                    AttachmentEntity(transactionId = existing.id, uri = newReceiptUri, caption = newNote.trim())
                )
            }
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = existing.id,
                    action = "UPDATE",
                    summary = "Updated ${newType.name}: ${newNote.trim()}",
                    previousAmountMinor = existing.amountMinor,
                    newAmountMinor = newAmountMinor,
                )
            )
        }
    }

    suspend fun softDeleteTransaction(tx: TransactionEntity) {
        softDeleteTransactionWithReason(tx, reason = "Moved to trash")
    }

    suspend fun softDeleteTransactionWithReason(tx: TransactionEntity, reason: String) {
        val cleanReason = reason.trim()
        require(cleanReason.length >= 3) { "A valid deletion reason is required." }
        db.withTransaction {
            val now = System.currentTimeMillis()
            txDao.softDelete(tx.id, now)
            val refText = buildString {
                append("#TX-${tx.id}")
                if (tx.reference.isNotBlank()) append(" (Ref: ${tx.reference})")
                if (tx.transferReference.isNotBlank()) append(" (Transfer: ${tx.transferReference})")
            }
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = tx.id,
                    action = "SOFT_DELETE",
                    summary = "Deleted $refText • ${tx.type.name}: ${tx.note} • Reason: $cleanReason",
                    previousAmountMinor = tx.amountMinor,
                    newAmountMinor = 0L,
                    timestamp = now,
                )
            )
        }
    }

    suspend fun restoreTransaction(tx: TransactionEntity) {
        db.withTransaction {
            txDao.restore(tx.id)
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = tx.id,
                    action = "RESTORE",
                    summary = "Restored ${tx.type.name}: ${tx.note}",
                    previousAmountMinor = 0L,
                    newAmountMinor = tx.amountMinor
                )
            )
        }
    }

    suspend fun purgeTransaction(tx: TransactionEntity) {
        db.withTransaction {
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = tx.id,
                    action = "PURGE",
                    summary = "Permanently purged ${tx.type.name}: ${tx.note}",
                    previousAmountMinor = tx.amountMinor,
                    newAmountMinor = null
                )
            )
            txDao.purge(tx.id)
        }
    }

    // Budgets
    suspend fun saveBudget(monthKey: String, scope: BudgetScope, targetId: Long?, limitMinor: Long) {
        require(limitMinor > 0L) { "Budget limit must be positive" }
        budgetGoalDao.upsertBudget(
            BudgetEntity(
                monthKey = monthKey,
                scope = scope,
                targetId = targetId,
                limitMinor = limitMinor
            )
        )
    }

    suspend fun deleteBudget(id: Long) = budgetGoalDao.deleteBudget(id)

    // Savings Goals
    suspend fun createSavingsGoal(
        name: String,
        targetMinor: Long,
        initialMinor: Long = 0L,
        targetDateMillis: Long? = null,
        isEmergencyFund: Boolean = false,
    ): Long {
        require(name.isNotBlank()) { "Goal name required" }
        require(targetMinor > 0L) { "Target amount must be positive" }
        return budgetGoalDao.insertGoal(
            SavingsGoalEntity(
                name = name.trim(),
                targetMinor = targetMinor,
                currentMinor = initialMinor,
                targetDateMillis = targetDateMillis,
                isEmergencyFund = isEmergencyFund
            )
        )
    }

    suspend fun contributeToSavingsGoal(goalId: Long, amountMinor: Long, accountId: Long, note: String) {
        require(amountMinor > 0L) { "Contribution must be positive" }
        db.withTransaction {
            val goal = budgetGoalDao.getGoalById(goalId) ?: error("Goal not found")
            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.SAVINGS_CONTRIBUTION,
                    amountMinor = amountMinor,
                    accountId = accountId,
                    note = note.ifBlank { "Savings: ${goal.name}" },
                    linkedEntityId = goalId
                )
            )
            budgetGoalDao.updateGoal(goal.copy(currentMinor = goal.currentMinor + amountMinor))
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Savings contribution to ${goal.name}",
                    newAmountMinor = amountMinor
                )
            )
        }
    }

    suspend fun updateSavingsGoal(goal: SavingsGoalEntity) {
        require(goal.name.isNotBlank()) { "Goal name required" }
        require(goal.targetMinor > 0L) { "Target amount must be positive" }
        budgetGoalDao.updateGoal(goal.copy(name = goal.name.trim()))
    }

    suspend fun withdrawFromSavingsGoal(goalId: Long, amountMinor: Long, accountId: Long, note: String) {
        require(amountMinor > 0L) { "Withdrawal must be positive" }
        db.withTransaction {
            val goal = budgetGoalDao.getGoalById(goalId) ?: error("Goal not found")
            val applied = amountMinor.coerceAtMost(goal.currentMinor)
            require(applied > 0L) { "No saved funds available to withdraw" }
            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.BALANCE_ADJUSTMENT,
                    amountMinor = applied,
                    accountId = accountId,
                    note = note.ifBlank { "Savings withdrawal: ${goal.name}" },
                    linkedEntityId = goalId,
                    paymentMethod = "Savings Withdrawal"
                )
            )
            budgetGoalDao.updateGoal(goal.copy(currentMinor = (goal.currentMinor - applied).coerceAtLeast(0L)))
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Savings withdrawal from ${goal.name}",
                    newAmountMinor = applied
                )
            )
        }
    }

    suspend fun deleteGoal(id: Long) = budgetGoalDao.deleteGoal(id)

    // Loans
    suspend fun createLoan(
        personName: String,
        direction: LoanDirection,
        principalMinor: Long,
        accountId: Long,
        dueDateMillis: Long?,
        note: String,
    ): Long {
        require(personName.isNotBlank()) { "Person name required" }
        require(principalMinor > 0L) { "Principal must be positive" }
        return db.withTransaction {
            val loanId = phase2Dao.insertLoan(
                LoanEntity(
                    personName = personName.trim(),
                    direction = direction,
                    principalMinor = principalMinor,
                    paidMinor = 0L,
                    accountId = accountId,
                    dueDateMillis = dueDateMillis,
                    note = note.trim()
                )
            )
            val txType = if (direction == LoanDirection.LENT) TransactionType.LOAN_GIVEN else TransactionType.LOAN_RECEIVED
            val txId = txDao.insert(
                TransactionEntity(
                    type = txType,
                    amountMinor = principalMinor,
                    accountId = accountId,
                    note = note.ifBlank { "${direction.name}: ${personName.trim()}" },
                    linkedEntityId = loanId
                )
            )
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Loan ${direction.name} (${personName.trim()})",
                    newAmountMinor = principalMinor
                )
            )
            loanId
        }
    }

    suspend fun recordLoanRepayment(loanId: Long, amountMinor: Long, accountId: Long, note: String) {
        require(amountMinor > 0L) { "Repayment must be positive" }
        db.withTransaction {
            val loan = phase2Dao.getLoanById(loanId) ?: error("Loan not found")
            val remaining = max(0L, loan.principalMinor - loan.paidMinor)
            val applied = amountMinor.coerceAtMost(remaining)
            require(applied > 0L) { "Loan is already fully settled" }

            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.LOAN_REPAYMENT,
                    amountMinor = applied,
                    accountId = accountId,
                    note = note.ifBlank { "Loan repayment: ${loan.personName}" },
                    linkedEntityId = loanId
                )
            )
            phase2Dao.insertRepayment(
                LoanRepaymentEntity(
                    loanId = loanId,
                    amountMinor = applied,
                    accountId = accountId,
                    transactionId = txId,
                    note = note.trim()
                )
            )
            phase2Dao.updateLoan(loan.copy(paidMinor = loan.paidMinor + applied))
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Loan repayment (${loan.personName})",
                    newAmountMinor = applied
                )
            )
        }
    }

    suspend fun updateLoan(loan: LoanEntity) {
        require(loan.personName.isNotBlank()) { "Person name required" }
        require(loan.principalMinor > 0L) { "Principal must be positive" }
        db.withTransaction {
            val existing = phase2Dao.getLoanById(loan.id) ?: error("Loan not found")
            phase2Dao.updateLoan(
                existing.copy(
                    personName = loan.personName.trim(),
                    principalMinor = loan.principalMinor.coerceAtLeast(existing.paidMinor),
                    dueDateMillis = loan.dueDateMillis,
                    note = loan.note.trim(),
                )
            )
        }
    }

    suspend fun deleteLoan(loanId: Long) {
        db.withTransaction {
            val loan = phase2Dao.getLoanById(loanId) ?: return@withTransaction
            val linkedTxs = txDao.getAllOnce().filter { tx ->
                !tx.isDeleted && tx.linkedEntityId == loanId && (
                    tx.type == TransactionType.LOAN_GIVEN ||
                        tx.type == TransactionType.LOAN_RECEIVED ||
                        tx.type == TransactionType.LOAN_REPAYMENT
                    )
            }
            val now = System.currentTimeMillis()
            for (tx in linkedTxs) {
                txDao.softDelete(tx.id, now)
                txDao.insertAudit(
                    TransactionAuditEntity(
                        transactionId = tx.id,
                        action = "SOFT_DELETE",
                        summary = "Loan deleted (${loan.personName}): ${tx.note}",
                        previousAmountMinor = tx.amountMinor,
                        newAmountMinor = 0L
                    )
                )
            }
            phase2Dao.deleteLoanById(loanId)
        }
    }

    // Bills
    suspend fun addBill(
        title: String,
        billType: String,
        amountMinor: Long,
        dueDateMillis: Long,
        reminderEnabled: Boolean,
    ): Long {
        require(title.isNotBlank()) { "Bill title required" }
        require(amountMinor > 0L) { "Amount must be positive" }
        return phase2Dao.insertBill(
            BillEntity(
                title = title.trim(),
                billType = billType,
                amountMinor = amountMinor,
                dueDateMillis = dueDateMillis,
                reminderEnabled = reminderEnabled
            )
        )
    }

    suspend fun payBill(billId: Long, accountId: Long) {
        db.withTransaction {
            val bill = phase2Dao.getBillById(billId) ?: error("Bill not found")
            if (bill.isPaid) return@withTransaction
            val catId = categoryDao.getAllOnce().firstOrNull {
                it.type == CategoryType.EXPENSE && it.name.contains(bill.billType, ignoreCase = true)
            }?.id ?: categoryDao.getAllOnce().firstOrNull { it.type == CategoryType.EXPENSE }?.id

            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amountMinor = bill.amountMinor,
                    accountId = accountId,
                    categoryId = catId,
                    note = "Bill paid: ${bill.title}",
                    linkedEntityId = billId
                )
            )
            phase2Dao.updateBill(
                bill.copy(isPaid = true, paidAtMillis = System.currentTimeMillis(), accountId = accountId)
            )
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Paid bill ${bill.title}",
                    newAmountMinor = bill.amountMinor
                )
            )
        }
    }

    suspend fun updateBill(bill: BillEntity) {
        require(bill.title.isNotBlank()) { "Bill title required" }
        require(bill.amountMinor > 0L) { "Amount must be positive" }
        phase2Dao.updateBill(bill.copy(title = bill.title.trim()))
    }

    suspend fun deleteBill(id: Long) = phase2Dao.deleteBill(id)

    // Installments
    suspend fun addInstallment(
        title: String,
        totalPurchaseMinor: Long,
        downPaymentMinor: Long,
        monthlyInstallmentMinor: Long,
        totalInstallments: Int,
        nextPaymentDateMillis: Long,
        accountId: Long,
    ): Long {
        require(title.isNotBlank()) { "Title required" }
        require(monthlyInstallmentMinor > 0L && totalInstallments > 0) { "Invalid installment plan" }
        return db.withTransaction {
            val id = phase2Dao.insertInstallment(
                InstallmentEntity(
                    title = title.trim(),
                    totalPurchaseMinor = totalPurchaseMinor,
                    downPaymentMinor = downPaymentMinor,
                    monthlyInstallmentMinor = monthlyInstallmentMinor,
                    totalInstallments = totalInstallments,
                    paidInstallments = 0,
                    nextPaymentDateMillis = nextPaymentDateMillis,
                    accountId = accountId
                )
            )
            if (downPaymentMinor > 0L) {
                val otherCat = categoryDao.getAllOnce().firstOrNull { it.type == CategoryType.EXPENSE }?.id
                txDao.insert(
                    TransactionEntity(
                        type = TransactionType.EXPENSE,
                        amountMinor = downPaymentMinor,
                        accountId = accountId,
                        categoryId = otherCat,
                        note = "Down payment: ${title.trim()}",
                        linkedEntityId = id
                    )
                )
            }
            id
        }
    }

    suspend fun payNextInstallment(installmentId: Long, accountId: Long) {
        db.withTransaction {
            val item = phase2Dao.getInstallmentById(installmentId) ?: error("Installment not found")
            if (item.paidInstallments >= item.totalInstallments) return@withTransaction
            val catId = categoryDao.getAllOnce().firstOrNull { it.type == CategoryType.EXPENSE }?.id
            val nextNumber = item.paidInstallments + 1
            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.EXPENSE,
                    amountMinor = item.monthlyInstallmentMinor,
                    accountId = accountId,
                    categoryId = catId,
                    note = "${item.title} - Installment $nextNumber/${item.totalInstallments}",
                    linkedEntityId = installmentId
                )
            )
            val nextCal = Calendar.getInstance().apply {
                timeInMillis = item.nextPaymentDateMillis
                add(Calendar.MONTH, 1)
            }
            phase2Dao.updateInstallment(
                item.copy(
                    paidInstallments = nextNumber,
                    nextPaymentDateMillis = nextCal.timeInMillis
                )
            )
            txDao.insertAudit(
                TransactionAuditEntity(
                    transactionId = txId,
                    action = "CREATE",
                    summary = "Installment $nextNumber/${item.totalInstallments}: ${item.title}",
                    newAmountMinor = item.monthlyInstallmentMinor
                )
            )
        }
    }

    suspend fun updateInstallment(item: InstallmentEntity) {
        require(item.title.isNotBlank()) { "Title required" }
        require(item.monthlyInstallmentMinor > 0L && item.totalInstallments > 0) { "Invalid installment plan" }
        phase2Dao.updateInstallment(item.copy(title = item.title.trim()))
    }

    suspend fun deleteInstallment(id: Long) = phase2Dao.deleteInstallmentById(id)

    // Pakistani Rotating Committees
    suspend fun addCommittee(
        name: String,
        monthlyContributionMinor: Long,
        totalMembers: Int,
        receivingTurn: Int,
        membersSummary: String,
    ): Long {
        require(name.isNotBlank()) { "Committee name required" }
        require(monthlyContributionMinor > 0L && totalMembers > 1) { "Invalid committee values" }
        val total = monthlyContributionMinor * totalMembers
        return phase2Dao.insertCommittee(
            CommitteeEntity(
                name = name.trim(),
                totalAmountMinor = total,
                monthlyContributionMinor = monthlyContributionMinor,
                totalMembers = totalMembers,
                receivingTurn = receivingTurn.coerceIn(1, totalMembers),
                membersSummary = membersSummary.trim()
            )
        )
    }

    suspend fun payCommitteeContribution(committeeId: Long, accountId: Long) {
        db.withTransaction {
            val c = phase2Dao.getCommitteeById(committeeId) ?: error("Committee not found")
            if (c.paidMonths >= c.totalMembers) return@withTransaction
            val nextMonth = c.paidMonths + 1
            val txId = txDao.insert(
                TransactionEntity(
                    type = TransactionType.COMMITTEE_CONTRIBUTION,
                    amountMinor = c.monthlyContributionMinor,
                    accountId = accountId,
                    note = "${c.name} - Month $nextMonth/${c.totalMembers}",
                    linkedEntityId = committeeId
                )
            )
            phase2Dao.insertCommitteePayment(
                CommitteePaymentEntity(
                    committeeId = committeeId,
                    monthNumber = nextMonth,
                    amountMinor = c.monthlyContributionMinor,
                    accountId = accountId,
                    transactionId = txId
                )
            )
            phase2Dao.updateCommittee(c.copy(paidMonths = nextMonth))
        }
    }

    suspend fun receiveCommitteePayout(committeeId: Long, accountId: Long) {
        db.withTransaction {
            val c = phase2Dao.getCommitteeById(committeeId) ?: error("Committee not found")
            if (c.hasReceivedPayout) return@withTransaction
            txDao.insert(
                TransactionEntity(
                    type = TransactionType.COMMITTEE_PAYOUT,
                    amountMinor = c.totalAmountMinor,
                    accountId = accountId,
                    note = "Committee payout received: ${c.name}",
                    linkedEntityId = committeeId
                )
            )
            phase2Dao.updateCommittee(c.copy(hasReceivedPayout = true))
        }
    }

    suspend fun updateCommittee(committee: CommitteeEntity) {
        require(committee.name.isNotBlank()) { "Committee name required" }
        require(committee.monthlyContributionMinor > 0L && committee.totalMembers > 1) { "Invalid committee values" }
        val total = committee.monthlyContributionMinor * committee.totalMembers
        phase2Dao.updateCommittee(
            committee.copy(
                name = committee.name.trim(),
                totalAmountMinor = total,
                receivingTurn = committee.receivingTurn.coerceIn(1, committee.totalMembers),
                membersSummary = committee.membersSummary.trim(),
            )
        )
    }

    suspend fun deleteCommittee(id: Long) = phase2Dao.deleteCommitteeById(id)

    // Recurring Rules (auto-generation without duplicates via dedupeKey)
    suspend fun addRecurringRule(
        title: String,
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        categoryId: Long,
        memberId: Long?,
        frequency: RecurrenceFrequency,
        firstRunMillis: Long,
    ): Long {
        require(title.isNotBlank()) { "Title required" }
        require(amountMinor > 0L) { "Amount must be positive" }
        return phase2Dao.insertRecurringRule(
            RecurringRuleEntity(
                title = title.trim(),
                type = type,
                amountMinor = amountMinor,
                accountId = accountId,
                categoryId = categoryId,
                memberId = memberId,
                frequency = frequency,
                nextRunMillis = firstRunMillis
            )
        )
    }

    suspend fun updateRecurringRule(rule: RecurringRuleEntity) {
        require(rule.title.isNotBlank()) { "Title required" }
        require(rule.amountMinor > 0L) { "Amount must be positive" }
        phase2Dao.updateRecurringRule(rule.copy(title = rule.title.trim()))
    }

    suspend fun setRecurringRuleActive(id: Long, active: Boolean) {
        val current = phase2Dao.getAllRecurringOnce().firstOrNull { it.id == id } ?: return
        phase2Dao.updateRecurringRule(current.copy(isActive = active))
    }

    suspend fun deleteRecurringRule(id: Long) = phase2Dao.deleteRecurringRule(id)

    suspend fun processDueRecurringRules(nowMillis: Long = System.currentTimeMillis()): Int {
        var generated = 0
        db.withTransaction {
            val dueRules = phase2Dao.getDueRecurringRules(nowMillis)
            for (rule in dueRules) {
                var nextRun = rule.nextRunMillis
                var guard = 0
                while (nextRun <= nowMillis && guard < 24) {
                    val dedupe = "rec_${rule.id}_$nextRun"
                    if (txDao.findByDedupeKey(dedupe) == null) {
                        val txId = txDao.insert(
                            TransactionEntity(
                                type = rule.type,
                                amountMinor = rule.amountMinor,
                                accountId = rule.accountId,
                                categoryId = rule.categoryId,
                                memberId = rule.memberId,
                                note = "${rule.title} (Auto)",
                                timestamp = nextRun,
                                dedupeKey = dedupe
                            )
                        )
                        txDao.insertAudit(
                            TransactionAuditEntity(
                                transactionId = txId,
                                action = "CREATE",
                                summary = "Recurring auto-entry: ${rule.title}",
                                newAmountMinor = rule.amountMinor
                            )
                        )
                        generated++
                    }
                    nextRun = advanceTimestamp(nextRun, rule.frequency)
                    guard++
                }
                phase2Dao.updateRecurringRule(
                    rule.copy(nextRunMillis = nextRun, lastRunMillis = nowMillis)
                )
            }
        }
        return generated
    }

    private fun advanceTimestamp(fromMillis: Long, freq: RecurrenceFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = fromMillis }
        when (freq) {
            RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_MONTH, 1)
            RecurrenceFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }

    // Assets & Liabilities
    suspend fun addAssetLiability(
        name: String,
        kind: AssetLiabilityKind,
        categoryLabel: String,
        valueMinor: Long,
        note: String,
    ): Long {
        require(name.isNotBlank()) { "Name required" }
        require(valueMinor >= 0L) { "Value must be non-negative" }
        return phase2Dao.insertAssetLiability(
            AssetLiabilityEntity(
                name = name.trim(),
                kind = kind,
                categoryLabel = categoryLabel.trim(),
                valueMinor = valueMinor,
                note = note.trim()
            )
        )
    }

    suspend fun updateAssetLiability(item: AssetLiabilityEntity) {
        require(item.name.isNotBlank()) { "Name required" }
        require(item.valueMinor >= 0L) { "Value must be non-negative" }
        phase2Dao.updateAssetLiability(
            item.copy(
                name = item.name.trim(),
                categoryLabel = item.categoryLabel.trim(),
                note = item.note.trim(),
            )
        )
    }

    suspend fun deleteAssetLiability(id: Long) = phase2Dao.deleteAssetLiability(id)

    companion object {
        fun computeAccountBalances(
            accounts: List<AccountEntity>,
            transactions: List<TransactionEntity>,
            loans: List<LoanEntity>,
        ): Map<Long, Long> {
            val balances = accounts.associate { it.id to it.openingBalanceMinor }.toMutableMap()
            val loanById = loans.associateBy { it.id }

            for (tx in transactions) {
                if (tx.isDeleted) continue
                FinanceAnalytics.applyTransactionToBalances(tx, balances, loanById)
            }
            return balances
        }

        fun computeMemberMonthlySpending(
            monthKey: String,
            transactions: List<TransactionEntity>,
            splits: List<TransactionSplitEntity>,
        ): Map<Long, Long> {
            val (start, end) = DateFormatUtil.monthBoundsMillis(monthKey)
            val splitsByTx = splits.groupBy { it.transactionId }
            val result = mutableMapOf<Long, Long>()
            for (tx in transactions) {
                if (tx.isDeleted || tx.type != TransactionType.EXPENSE) continue
                if (tx.timestamp < start || tx.timestamp >= end) continue
                val txSplits = splitsByTx[tx.id]
                if (!txSplits.isNullOrEmpty()) {
                    for (s in txSplits) {
                        result[s.memberId] = (result[s.memberId] ?: 0L) + s.amountMinor
                    }
                } else if (tx.memberId != null) {
                    result[tx.memberId] = (result[tx.memberId] ?: 0L) + tx.amountMinor
                }
            }
            return result
        }
    }
}
