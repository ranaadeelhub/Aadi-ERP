package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupImportSummary
import com.example.data.backup.BackupManager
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
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceRepository
import com.example.data.repo.SplitInput
import com.example.data.security.SecurityManager
import com.example.i18n.AppLanguage
import com.example.notifications.LocalNotificationHelper
import com.example.ui.theme.ThemeMode
import com.example.util.DateFormatUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BudgetAlertLevel {
    NONE, WARN_75, WARN_90, OVER_100
}

data class BudgetStatus(
    val budget: BudgetEntity,
    val label: String,
    val spentMinor: Long,
    val remainingMinor: Long,
    val percent: Int,
    val alertLevel: BudgetAlertLevel,
)

data class PendingImportPayload(
    val content: String,
    val isJson: Boolean,
    val isEncrypted: Boolean,
)

data class FinanceUiState(
    val isReady: Boolean = false,
    val prefs: UserPreferences = UserPreferences(),
    val isUnlocked: Boolean = false,
    val accounts: List<AccountEntity> = emptyList(),
    val accountBalances: Map<Long, Long> = emptyMap(),
    val totalBalanceMinor: Long = 0L,
    val todayIncomeMinor: Long = 0L,
    val todayExpenseMinor: Long = 0L,
    val monthlyIncomeMinor: Long = 0L,
    val monthlyExpenseMinor: Long = 0L,
    val monthlyRemainingMinor: Long = 0L,
    val members: List<FamilyMemberEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val deletedTransactions: List<TransactionEntity> = emptyList(),
    val splitsByTxId: Map<Long, List<TransactionSplitEntity>> = emptyMap(),
    val attachmentsByTxId: Map<Long, List<AttachmentEntity>> = emptyMap(),
    val auditLog: List<TransactionAuditEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val budgetStatuses: List<BudgetStatus> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val repayments: List<LoanRepaymentEntity> = emptyList(),
    val bills: List<BillEntity> = emptyList(),
    val installments: List<InstallmentEntity> = emptyList(),
    val committees: List<CommitteeEntity> = emptyList(),
    val committeePayments: List<CommitteePaymentEntity> = emptyList(),
    val recurringRules: List<RecurringRuleEntity> = emptyList(),
    val assetsLiabilities: List<AssetLiabilityEntity> = emptyList(),
    val memberMonthlySpending: Map<Long, Long> = emptyMap(),
    val totalAssetsMinor: Long = 0L,
    val totalLiabilitiesMinor: Long = 0L,
    val netWorthMinor: Long = 0L,
    val currentMonthKey: String = DateFormatUtil.monthKey(),
    val snackbarMessage: String? = null,
    val pendingImport: PendingImportPayload? = null,
)

private data class CoreBundle(
    val prefs: UserPreferences,
    val accounts: List<AccountEntity>,
    val members: List<FamilyMemberEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val deletedTransactions: List<TransactionEntity>,
    val splits: List<TransactionSplitEntity>,
    val attachments: List<AttachmentEntity>,
    val auditLog: List<TransactionAuditEntity>,
)

private data class PlanningBundle(
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val loans: List<LoanEntity>,
    val repayments: List<LoanRepaymentEntity>,
    val bills: List<BillEntity>,
    val installments: List<InstallmentEntity>,
    val committees: List<CommitteeEntity>,
    val committeePayments: List<CommitteePaymentEntity>,
    val recurringRules: List<RecurringRuleEntity>,
    val assetsLiabilities: List<AssetLiabilityEntity>,
)

class FinanceViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)
    private val repo = FinanceRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)
    private val backupManager = BackupManager(db)

    private val isReadyFlow = MutableStateFlow(false)
    private val isUnlockedFlow = MutableStateFlow(false)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val pendingImportFlow = MutableStateFlow<PendingImportPayload?>(null)

    private val coreBundleFlow = combine(
        prefsRepo.preferencesFlow,
        repo.accountsFlow,
        repo.membersFlow,
        repo.categoriesFlow,
        repo.activeTransactionsFlow,
        repo.deletedTransactionsFlow,
        repo.splitsFlow,
        repo.attachmentsFlow,
        repo.auditLogFlow,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreBundle(
            prefs = arr[0] as UserPreferences,
            accounts = arr[1] as List<AccountEntity>,
            members = arr[2] as List<FamilyMemberEntity>,
            categories = arr[3] as List<CategoryEntity>,
            transactions = arr[4] as List<TransactionEntity>,
            deletedTransactions = arr[5] as List<TransactionEntity>,
            splits = arr[6] as List<TransactionSplitEntity>,
            attachments = arr[7] as List<AttachmentEntity>,
            auditLog = arr[8] as List<TransactionAuditEntity>,
        )
    }

    private val planningBundleFlow = combine(
        repo.budgetsFlow,
        repo.goalsFlow,
        repo.loansFlow,
        repo.repaymentsFlow,
        repo.billsFlow,
        repo.installmentsFlow,
        repo.committeesFlow,
        repo.committeePaymentsFlow,
        repo.recurringRulesFlow,
        repo.assetsLiabilitiesFlow,
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        PlanningBundle(
            budgets = arr[0] as List<BudgetEntity>,
            goals = arr[1] as List<SavingsGoalEntity>,
            loans = arr[2] as List<LoanEntity>,
            repayments = arr[3] as List<LoanRepaymentEntity>,
            bills = arr[4] as List<BillEntity>,
            installments = arr[5] as List<InstallmentEntity>,
            committees = arr[6] as List<CommitteeEntity>,
            committeePayments = arr[7] as List<CommitteePaymentEntity>,
            recurringRules = arr[8] as List<RecurringRuleEntity>,
            assetsLiabilities = arr[9] as List<AssetLiabilityEntity>,
        )
    }

    val uiState: StateFlow<FinanceUiState> = combine(
        isReadyFlow,
        isUnlockedFlow,
        coreBundleFlow,
        planningBundleFlow,
        snackbarFlow,
        pendingImportFlow,
    ) { arr ->
        val ready = arr[0] as Boolean
        val unlocked = arr[1] as Boolean
        val core = arr[2] as CoreBundle
        val plan = arr[3] as PlanningBundle
        val snackbar = arr[4] as String?
        val pendingImport = arr[5] as PendingImportPayload?

        val visibleAccounts = if (core.prefs.showBusinessAccounts) {
            core.accounts
        } else {
            core.accounts.filter { it.scope == AccountScope.PERSONAL }
        }
        val balances = FinanceRepository.computeAccountBalances(core.accounts, core.transactions, plan.loans)
        val totalBalance = visibleAccounts.filter { !it.isArchived }.sumOf { balances[it.id] ?: 0L }

        val now = System.currentTimeMillis()
        val todayStart = DateFormatUtil.startOfTodayMillis(now)
        val monthKey = DateFormatUtil.monthKey(now)
        val (monthStart, monthEnd) = DateFormatUtil.monthBoundsMillis(monthKey)

        val todayIncome = core.transactions
            .filter { it.type == TransactionType.INCOME && it.timestamp >= todayStart }
            .sumOf { it.amountMinor }
        val todayExpense = core.transactions
            .filter { it.type == TransactionType.EXPENSE && it.timestamp >= todayStart }
            .sumOf { it.amountMinor }

        val monthlyTx = core.transactions.filter { it.timestamp in monthStart until monthEnd }
        val monthlyIncome = monthlyTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amountMinor }
        val monthlyExpense = monthlyTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountMinor }

        val memberSpending = FinanceRepository.computeMemberMonthlySpending(monthKey, core.transactions, core.splits)
        val categoryMap = core.categories.associateBy { it.id }
        val memberMap = core.members.associateBy { it.id }

        val budgetStatuses = plan.budgets.filter { it.monthKey == monthKey }.map { b ->
            val spent = when (b.scope) {
                BudgetScope.OVERALL -> monthlyExpense
                BudgetScope.CATEGORY -> monthlyTx
                    .filter { it.type == TransactionType.EXPENSE && it.categoryId == b.targetId }
                    .sumOf { it.amountMinor }
                BudgetScope.MEMBER -> b.targetId?.let { memberSpending[it] ?: 0L } ?: 0L
            }
            val label = when (b.scope) {
                BudgetScope.OVERALL -> "Overall"
                BudgetScope.CATEGORY -> categoryMap[b.targetId]?.let {
                    if (core.prefs.language == AppLanguage.UR) it.nameUrdu else it.name
                } ?: "Category"
                BudgetScope.MEMBER -> memberMap[b.targetId]?.name ?: "Member"
            }
            val pct = if (b.limitMinor > 0L) ((spent * 100L) / b.limitMinor).toInt() else 0
            val level = when {
                pct >= 100 -> BudgetAlertLevel.OVER_100
                pct >= 90 -> BudgetAlertLevel.WARN_90
                pct >= 75 -> BudgetAlertLevel.WARN_75
                else -> BudgetAlertLevel.NONE
            }
            BudgetStatus(
                budget = b,
                label = label,
                spentMinor = spent,
                remainingMinor = b.limitMinor - spent,
                percent = pct,
                alertLevel = level
            )
        }

        val lentOutstanding = plan.loans
            .filter { it.direction == LoanDirection.LENT }
            .sumOf { (it.principalMinor - it.paidMinor).coerceAtLeast(0L) }
        val borrowedOutstanding = plan.loans
            .filter { it.direction == LoanDirection.BORROWED }
            .sumOf { (it.principalMinor - it.paidMinor).coerceAtLeast(0L) }
        val manualAssets = plan.assetsLiabilities
            .filter { it.kind == AssetLiabilityKind.ASSET }
            .sumOf { it.valueMinor }
        val manualLiabilities = plan.assetsLiabilities
            .filter { it.kind == AssetLiabilityKind.LIABILITY }
            .sumOf { it.valueMinor }
        val goalsSaved = plan.goals.sumOf { it.currentMinor }

        val totalAssets = totalBalance + goalsSaved + lentOutstanding + manualAssets
        val totalLiabilities = borrowedOutstanding + manualLiabilities

        FinanceUiState(
            isReady = ready,
            prefs = core.prefs,
            isUnlocked = unlocked || !core.prefs.isPinEnabled,
            accounts = visibleAccounts,
            accountBalances = balances,
            totalBalanceMinor = totalBalance,
            todayIncomeMinor = todayIncome,
            todayExpenseMinor = todayExpense,
            monthlyIncomeMinor = monthlyIncome,
            monthlyExpenseMinor = monthlyExpense,
            monthlyRemainingMinor = monthlyIncome - monthlyExpense,
            members = core.members,
            categories = core.categories,
            transactions = core.transactions,
            deletedTransactions = core.deletedTransactions,
            splitsByTxId = core.splits.groupBy { it.transactionId },
            attachmentsByTxId = core.attachments.groupBy { it.transactionId },
            auditLog = core.auditLog,
            budgets = plan.budgets,
            budgetStatuses = budgetStatuses,
            goals = plan.goals,
            loans = plan.loans,
            repayments = plan.repayments,
            bills = plan.bills,
            installments = plan.installments,
            committees = plan.committees,
            committeePayments = plan.committeePayments,
            recurringRules = plan.recurringRules,
            assetsLiabilities = plan.assetsLiabilities,
            memberMonthlySpending = memberSpending,
            totalAssetsMinor = totalAssets,
            totalLiabilitiesMinor = totalLiabilities,
            netWorthMinor = totalAssets - totalLiabilities,
            currentMonthKey = monthKey,
            snackbarMessage = snackbar,
            pendingImport = pendingImport,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FinanceUiState()
    )

    init {
        viewModelScope.launch {
            repo.ensureSeeded()
            val generated = repo.processDueRecurringRules()
            val prefs = prefsRepo.preferencesFlow.first()
            if (!prefs.isPinEnabled) {
                isUnlockedFlow.value = true
            }
            checkDueBillsNotification()
            if (generated > 0) {
                showMessage("$generated scheduled transaction(s) auto-posted")
            }
            isReadyFlow.value = true
        }
    }

    private suspend fun checkDueBillsNotification() {
        val bills = db.phase2Dao().getAllBillsOnce()
        val now = System.currentTimeMillis()
        val upcoming = bills.filter { !it.isPaid && it.reminderEnabled && it.dueDateMillis <= now + 3L * 86_400_000L }
        if (upcoming.isNotEmpty()) {
            LocalNotificationHelper.showReminder(
                getApplication(),
                1001,
                "Upcoming Bills (${upcoming.size})",
                upcoming.joinToString(", ") { it.title }
            )
        }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun showMessage(msg: String) {
        snackbarFlow.value = msg
    }

    // Security & App Lock
    fun verifyAndUnlockPin(pin: String): Boolean {
        val prefs = uiState.value.prefs
        val hash = prefs.pinHash ?: return true
        val salt = prefs.pinSalt ?: return true
        val ok = SecurityManager.verifyPin(pin, hash, salt)
        if (ok) isUnlockedFlow.value = true
        return ok
    }

    fun unlockWithBiometricSuccess() {
        isUnlockedFlow.value = true
    }

    fun onAppBackgrounded() {
        if (uiState.value.prefs.isPinEnabled && uiState.value.prefs.autoLockImmediate) {
            isUnlockedFlow.value = false
        }
    }

    fun setupPin(pin: String) {
        viewModelScope.launch {
            val salt = SecurityManager.generateSaltBase64()
            val hash = SecurityManager.hashPin(pin, salt)
            prefsRepo.setPinCredentials(hash, salt)
            SecurityManager.getOrCreateKeystoreSecretKey()
            isUnlockedFlow.value = true
            showMessage("PIN lock enabled")
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            prefsRepo.setPinCredentials(null, null)
            isUnlockedFlow.value = true
            showMessage("PIN lock disabled")
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBiometricEnabled(enabled) }
    }

    fun setAutoLockImmediate(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoLockImmediate(enabled) }
    }

    // Onboarding & Settings
    fun completeOnboarding(
        language: AppLanguage,
        currency: String,
        userName: String,
        firstAccountName: String?,
        firstAccountType: AccountType,
        openingBalanceMinor: Long,
        initialMembers: List<Pair<String, String>>,
    ) {
        viewModelScope.launch {
            repo.ensureSeeded()
            if (!firstAccountName.isNullOrBlank()) {
                repo.createAccount(firstAccountName, firstAccountType, AccountScope.PERSONAL, currency, openingBalanceMinor)
            } else {
                repo.seedDefaultAccountsIfEmpty(currency)
            }
            for ((mName, rel) in initialMembers) {
                if (mName.isNotBlank()) {
                    repo.saveFamilyMember(FamilyMemberEntity(name = mName, relationship = rel.ifBlank { "Family" }))
                }
            }
            prefsRepo.completeOnboarding(language, currency, userName)
            isUnlockedFlow.value = true
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { prefsRepo.setCurrency(code) }
    }

    fun setShowBusinessAccounts(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowBusinessAccounts(show) }
    }

    // Accounts
    fun saveAccount(
        existing: AccountEntity?,
        name: String,
        type: AccountType,
        scope: AccountScope,
        openingBalanceMinor: Long,
    ) {
        viewModelScope.launch {
            val currency = uiState.value.prefs.currencyCode
            if (existing == null) {
                repo.createAccount(name, type, scope, currency, openingBalanceMinor)
            } else {
                repo.updateAccount(
                    existing.copy(
                        name = name,
                        type = type,
                        scope = scope,
                        openingBalanceMinor = openingBalanceMinor
                    )
                )
            }
        }
    }

    fun toggleArchiveAccount(account: AccountEntity) {
        viewModelScope.launch {
            repo.setAccountArchived(account.id, !account.isArchived)
        }
    }

    // Family Members
    fun saveFamilyMember(existing: FamilyMemberEntity?, name: String, relationship: String, photoUri: String?, budgetMinor: Long) {
        viewModelScope.launch {
            repo.saveFamilyMember(
                FamilyMemberEntity(
                    id = existing?.id ?: 0L,
                    name = name,
                    relationship = relationship.ifBlank { "Family" },
                    photoUri = photoUri,
                    monthlyBudgetMinor = budgetMinor,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
            )
            if (budgetMinor > 0L) {
                // Keep member monthly budget synced for current month
                val savedMembers = db.familyMemberDao().getAllOnce()
                val target = savedMembers.lastOrNull { it.name.equals(name.trim(), ignoreCase = true) }
                if (target != null) {
                    repo.saveBudget(DateFormatUtil.monthKey(), BudgetScope.MEMBER, target.id, budgetMinor)
                }
            }
        }
    }

    fun deleteFamilyMember(member: FamilyMemberEntity) {
        viewModelScope.launch { repo.deleteFamilyMember(member) }
    }

    // Categories
    fun addCustomCategory(name: String, type: CategoryType) {
        viewModelScope.launch { repo.createCustomCategory(name, type) }
    }

    // Transactions
    fun saveTransaction(
        existing: TransactionEntity?,
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long?,
        memberId: Long?,
        note: String,
        timestamp: Long,
        transferFeeMinor: Long,
        splits: List<SplitInput>,
        receiptUri: String?,
    ) {
        viewModelScope.launch {
            runCatching {
                if (existing == null) {
                    repo.recordTransaction(
                        type = type,
                        amountMinor = amountMinor,
                        accountId = accountId,
                        toAccountId = toAccountId,
                        categoryId = categoryId,
                        memberId = memberId,
                        note = note,
                        timestamp = timestamp,
                        transferFeeMinor = transferFeeMinor,
                        splits = splits,
                        receiptUri = receiptUri
                    )
                } else {
                    repo.updateTransaction(
                        existing = existing,
                        newType = type,
                        newAmountMinor = amountMinor,
                        newAccountId = accountId,
                        newToAccountId = toAccountId,
                        newCategoryId = categoryId,
                        newMemberId = memberId,
                        newNote = note,
                        newTimestamp = timestamp,
                        newSplits = splits,
                        newReceiptUri = receiptUri
                    )
                }
            }.onFailure { e ->
                showMessage(e.message ?: "Could not save transaction")
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.softDeleteTransaction(tx)
            showMessage("Moved to trash")
        }
    }

    fun restoreTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.restoreTransaction(tx)
            showMessage("Transaction restored")
        }
    }

    fun purgeTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.purgeTransaction(tx)
        }
    }

    // Budgets & Goals
    fun saveBudget(scope: BudgetScope, targetId: Long?, limitMinor: Long) {
        viewModelScope.launch {
            repo.saveBudget(DateFormatUtil.monthKey(), scope, targetId, limitMinor)
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch { repo.deleteBudget(id) }
    }

    fun addSavingsGoal(name: String, targetMinor: Long, initialMinor: Long, targetDateMillis: Long?, isEmergency: Boolean) {
        viewModelScope.launch {
            repo.createSavingsGoal(name, targetMinor, initialMinor, targetDateMillis, isEmergency)
        }
    }

    fun contributeGoal(goalId: Long, amountMinor: Long, accountId: Long, note: String) {
        viewModelScope.launch {
            repo.contributeToSavingsGoal(goalId, amountMinor, accountId, note)
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch { repo.deleteGoal(id) }
    }

    // Phase 2: Loans, Bills, Installments, Committees, Recurring, Assets
    fun addLoan(personName: String, direction: LoanDirection, principalMinor: Long, accountId: Long, dueDateMillis: Long?, note: String) {
        viewModelScope.launch {
            repo.createLoan(personName, direction, principalMinor, accountId, dueDateMillis, note)
        }
    }

    fun recordLoanRepayment(loanId: Long, amountMinor: Long, accountId: Long, note: String) {
        viewModelScope.launch {
            runCatching {
                repo.recordLoanRepayment(loanId, amountMinor, accountId, note)
            }.onFailure { showMessage(it.message ?: "Repayment failed") }
        }
    }

    fun addBill(title: String, billType: String, amountMinor: Long, dueDateMillis: Long, reminder: Boolean) {
        viewModelScope.launch {
            repo.addBill(title, billType, amountMinor, dueDateMillis, reminder)
        }
    }

    fun payBill(billId: Long, accountId: Long) {
        viewModelScope.launch {
            repo.payBill(billId, accountId)
            showMessage("Bill paid")
        }
    }

    fun deleteBill(billId: Long) {
        viewModelScope.launch { repo.deleteBill(billId) }
    }

    fun addInstallment(title: String, totalMinor: Long, downMinor: Long, monthlyMinor: Long, totalMonths: Int, nextDate: Long, accountId: Long) {
        viewModelScope.launch {
            repo.addInstallment(title, totalMinor, downMinor, monthlyMinor, totalMonths, nextDate, accountId)
        }
    }

    fun payNextInstallment(id: Long, accountId: Long) {
        viewModelScope.launch {
            repo.payNextInstallment(id, accountId)
            showMessage("Installment paid")
        }
    }

    fun addCommittee(name: String, monthlyMinor: Long, members: Int, turn: Int, membersSummary: String) {
        viewModelScope.launch {
            repo.addCommittee(name, monthlyMinor, members, turn, membersSummary)
        }
    }

    fun payCommitteeMonth(committeeId: Long, accountId: Long) {
        viewModelScope.launch {
            repo.payCommitteeContribution(committeeId, accountId)
            showMessage("Committee payment recorded")
        }
    }

    fun receiveCommitteePayout(committeeId: Long, accountId: Long) {
        viewModelScope.launch {
            repo.receiveCommitteePayout(committeeId, accountId)
            showMessage("Committee payout received")
        }
    }

    fun addRecurringRule(title: String, type: TransactionType, amountMinor: Long, accountId: Long, categoryId: Long, memberId: Long?, freq: RecurrenceFrequency) {
        viewModelScope.launch {
            repo.addRecurringRule(title, type, amountMinor, accountId, categoryId, memberId, freq, System.currentTimeMillis())
        }
    }

    fun deleteRecurringRule(id: Long) {
        viewModelScope.launch { repo.deleteRecurringRule(id) }
    }

    fun runDueRecurringNow() {
        viewModelScope.launch {
            val count = repo.processDueRecurringRules()
            showMessage("Processed $count recurring transaction(s)")
        }
    }

    fun addAssetLiability(name: String, kind: AssetLiabilityKind, categoryLabel: String, valueMinor: Long, note: String) {
        viewModelScope.launch {
            repo.addAssetLiability(name, kind, categoryLabel, valueMinor, note)
        }
    }

    fun deleteAssetLiability(id: Long) {
        viewModelScope.launch { repo.deleteAssetLiability(id) }
    }

    // Backup & Restore (SAF Uri I/O)
    fun exportToUri(uri: Uri, mode: String, passphrase: String = "") {
        viewModelScope.launch {
            runCatching {
                val payload = when (mode) {
                    "JSON" -> backupManager.exportFullJson()
                    "ENCRYPTED" -> backupManager.exportEncrypted(passphrase)
                    else -> backupManager.exportTransactionsCsv()
                }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot open destination file")
                }
            }.onSuccess {
                showMessage("Backup exported successfully")
            }.onFailure {
                showMessage("Export failed: ${it.message}")
            }
        }
    }

    fun prepareImportFromUri(uri: Uri, isJson: Boolean, isEncrypted: Boolean) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: error("Cannot read file")
                }
            }.onSuccess { content ->
                pendingImportFlow.value = PendingImportPayload(content, isJson, isEncrypted)
            }.onFailure {
                showMessage("Read failed: ${it.message}")
            }
        }
    }

    fun dismissPendingImport() {
        pendingImportFlow.value = null
    }

    fun executePendingImport(replaceExisting: Boolean, passphrase: String = "") {
        val pending = pendingImportFlow.value ?: return
        pendingImportFlow.value = null
        viewModelScope.launch {
            runCatching {
                val summary: BackupImportSummary = when {
                    pending.isEncrypted -> backupManager.importEncrypted(pending.content, passphrase, replaceExisting)
                    pending.isJson -> backupManager.importFullJson(pending.content, replaceExisting)
                    else -> backupManager.importTransactionsCsv(pending.content, uiState.value.prefs.currencyCode)
                }
                summary
            }.onSuccess { s ->
                showMessage("Imported ${s.transactionsImported} tx, skipped ${s.duplicatesSkipped} duplicates")
            }.onFailure {
                showMessage("Import failed: ${it.message}")
            }
        }
    }
}
