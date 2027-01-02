package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.assistant.AssistantActionStatus
import com.example.assistant.AssistantConversationContext
import com.example.assistant.AssistantLanguage
import com.example.assistant.AssistantLedgerSnapshot
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantPendingAction
import com.example.assistant.AssistantProfileType
import com.example.assistant.BatvioAssistantHistoryStore
import com.example.assistant.BatvioGeminiAdvisor
import com.example.assistant.BatvioSmartAssistantEngine
import com.example.assistant.ParsedAssistantQuery
import com.example.assistant.SmartQueryParser
import com.example.business.db.BusinessDatabase
import com.example.data.backup.AutoBackupManager
import com.example.data.backup.AutoBackupWorkScheduler
import com.example.data.backup.BackupImportSummary
import com.example.data.backup.BackupManager
import com.example.data.backup.UnifiedAppBackupManager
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
import com.example.data.prefs.AppSection
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repo.FinanceRepository
import com.example.data.repo.MoneyMoveOutResult
import com.example.data.repo.SplitInput
import com.example.data.security.SecurityManager
import com.example.data.prefs.CategoryAuditRecord
import com.example.i18n.AppLanguage
import com.example.notifications.FinanceAlertNotifier
import com.example.notifications.LocalNotificationHelper
import com.example.ui.theme.AppIconManager
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BatvioAppIcon
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.ThemeMode
import com.example.updater.ApkDownloadAndVerifyManager
import com.example.updater.AppUpdateUiState
import com.example.updater.GitHubReleaseClient
import com.example.updater.ReleaseFetchResult
import com.example.updater.UpdateAvailability
import com.example.updater.UpdateDownloadState
import com.example.updater.UpdateErrorReason
import com.example.updater.UpdateNotificationActionReceiver
import com.example.updater.UpdateNotificationHelper
import com.example.updater.UpdateWorkScheduler
import com.example.updater.VersionComparator
import com.example.util.DateFormatUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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
    val iconKey: String? = null,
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
    val deletedMembers: List<FamilyMemberEntity> = emptyList(),
    val allMembersById: Map<Long, FamilyMemberEntity> = emptyMap(),
    val categories: List<CategoryEntity> = emptyList(),
    val hiddenCategoryIds: Set<Long> = emptySet(),
    val activeCategories: List<CategoryEntity> = emptyList(),
    val categoryAuditHistory: List<CategoryAuditRecord> = emptyList(),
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
    val updateState: AppUpdateUiState = AppUpdateUiState(),
)

private data class CoreBundle(
    val prefs: UserPreferences,
    val accounts: List<AccountEntity>,
    val members: List<FamilyMemberEntity>,
    val allMembers: List<FamilyMemberEntity>,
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
    private val businessDb = BusinessDatabase.getInstance(application)
    private val repo = FinanceRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)
    private val backupManager = BackupManager(db)
    private val unifiedBackupManager = UnifiedAppBackupManager(application, db, businessDb, prefsRepo)
    private val autoBackupManager = AutoBackupManager(application, db, businessDb, prefsRepo)
    private val releaseClient = GitHubReleaseClient()
    private val downloadManager = ApkDownloadAndVerifyManager(application)

    private val isReadyFlow = MutableStateFlow(false)
    private val isUnlockedFlow = MutableStateFlow(false)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val pendingImportFlow = MutableStateFlow<PendingImportPayload?>(null)
    private val updateFlow = MutableStateFlow(AppUpdateUiState())
    private val assistantMessagesFlow = MutableStateFlow<List<AssistantMessage>>(emptyList())
    val assistantMessages: StateFlow<List<AssistantMessage>> = assistantMessagesFlow
    private val isAssistantProcessingFlow = MutableStateFlow(false)
    val isAssistantProcessing: StateFlow<Boolean> = isAssistantProcessingFlow
    private val useCloudAiFlow = MutableStateFlow(false)
    val useCloudAi: StateFlow<Boolean> = useCloudAiFlow
    private val assistantErrorFlow = MutableStateFlow<String?>(null)
    val assistantError: StateFlow<String?> = assistantErrorFlow
    @Volatile
    private var lastFailedAssistantQuery: String? = null
    @Volatile
    private var assistantContext = AssistantConversationContext(lastProfile = AssistantProfileType.PERSONAL)
    private var assistantQueryJob: Job? = null
    private var geminiStreamJob: Job? = null
    private val nextUserMsgId = java.util.concurrent.atomic.AtomicLong(-1L)
    private var downloadJob: Job? = null
    private var pendingAutoDownloadAfterCheck = false

    private val coreBundleFlow = combine(
        prefsRepo.preferencesFlow,
        repo.accountsFlow,
        repo.membersFlow,
        repo.allMembersFlow,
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
            allMembers = arr[3] as List<FamilyMemberEntity>,
            categories = arr[4] as List<CategoryEntity>,
            transactions = arr[5] as List<TransactionEntity>,
            deletedTransactions = arr[6] as List<TransactionEntity>,
            splits = arr[7] as List<TransactionSplitEntity>,
            attachments = arr[8] as List<AttachmentEntity>,
            auditLog = arr[9] as List<TransactionAuditEntity>,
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
        updateFlow,
    ) { arr ->
        val ready = arr[0] as Boolean
        val unlocked = arr[1] as Boolean
        val core = arr[2] as CoreBundle
        val plan = arr[3] as PlanningBundle
        val snackbar = arr[4] as String?
        val pendingImport = arr[5] as PendingImportPayload?
        val updateState = arr[6] as AppUpdateUiState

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

        var todayIncome = 0L
        var todayExpense = 0L
        var monthlyIncome = 0L
        var monthlyExpense = 0L
        val monthlyExpenseByCategory = HashMap<Long, Long>()
        for (tx in core.transactions) {
            val ts = tx.timestamp
            if (ts >= todayStart) {
                when (tx.type) {
                    TransactionType.INCOME -> todayIncome += tx.amountMinor
                    TransactionType.EXPENSE -> todayExpense += tx.amountMinor
                    else -> Unit
                }
            }
            if (ts in monthStart until monthEnd) {
                when (tx.type) {
                    TransactionType.INCOME -> monthlyIncome += tx.amountMinor
                    TransactionType.EXPENSE -> {
                        monthlyExpense += tx.amountMinor
                        val cid = tx.categoryId
                        if (cid != null) {
                            monthlyExpenseByCategory[cid] = (monthlyExpenseByCategory[cid] ?: 0L) + tx.amountMinor
                        }
                    }
                    else -> Unit
                }
            }
        }

        val memberSpending = FinanceRepository.computeMemberMonthlySpending(monthKey, core.transactions, core.splits)
        val categoryMap = core.categories.associateBy { it.id }
        val memberMap = core.allMembers.associateBy { it.id }
        val deletedMembers = core.allMembers.filter { it.isDeleted }.sortedByDescending { it.deletedAt ?: 0L }

        val budgetStatuses = plan.budgets.filter { it.monthKey == monthKey }.map { b ->
            val spent = when (b.scope) {
                BudgetScope.OVERALL -> monthlyExpense
                BudgetScope.CATEGORY -> b.targetId?.let { monthlyExpenseByCategory[it] ?: 0L } ?: 0L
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
            val iconKey = when (b.scope) {
                BudgetScope.OVERALL -> "overall"
                BudgetScope.CATEGORY -> categoryMap[b.targetId]?.iconKey
                BudgetScope.MEMBER -> "member"
            }
            BudgetStatus(
                budget = b,
                label = label,
                spentMinor = spent,
                remainingMinor = b.limitMinor - spent,
                percent = pct,
                alertLevel = level,
                iconKey = iconKey,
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
            deletedMembers = deletedMembers,
            allMembersById = memberMap,
            categories = core.categories,
            hiddenCategoryIds = core.prefs.hiddenCategoryIds,
            activeCategories = core.categories.filterNot { it.id in core.prefs.hiddenCategoryIds },
            categoryAuditHistory = core.prefs.categoryAuditHistory,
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
            updateState = updateState,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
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
            evaluateAndDispatchAlerts()
            launch(Dispatchers.IO) {
                runCatching {
                    val saved = BatvioAssistantHistoryStore.load(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY)
                    val savedCtx = BatvioAssistantHistoryStore.loadContext(
                        getApplication(),
                        BatvioAssistantHistoryStore.PERSONAL_KEY,
                        AssistantProfileType.PERSONAL,
                    )
                    val maxSavedId = saved.maxOfOrNull { it.id } ?: 0L
                    BatvioSmartAssistantEngine.ensureIdAbove(maxSavedId)
                    val minUserId = saved.filter { it.isUser }.minOfOrNull { it.id } ?: 0L
                    nextUserMsgId.updateAndGet { current -> minOf(current, minUserId - 1L) }
                    assistantContext = savedCtx
                    if (saved.isNotEmpty() && assistantMessagesFlow.value.isEmpty()) {
                        assistantMessagesFlow.value = saved
                    }
                }
            }
            if (generated > 0) {
                showMessage("$generated scheduled transaction(s) auto-posted")
            }
            isReadyFlow.value = true
            UpdateWorkScheduler.syncPeriodicChecks(getApplication(), prefs.autoUpdateCheckEnabled)
            AutoBackupWorkScheduler.syncPeriodicBackups(getApplication(), prefs.autoBackupEnabled)
            if (prefs.autoBackupEnabled &&
                prefs.onboardingCompleted &&
                (System.currentTimeMillis() - prefs.lastAutoBackupAtMillis) >= 24L * 60L * 60L * 1000L
            ) {
                launch(Dispatchers.IO) {
                    runCatching { autoBackupManager.createSnapshotNow() }
                }
            }
            if (prefs.autoUpdateCheckEnabled) {
                checkForUpdates(manual = false, openSheetOnManual = false)
            }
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

    fun setupPin(pin: String) = setupPinWithRecovery(pin, "", "")

    fun setupPinWithRecovery(pin: String, recoveryQuestion: String, recoveryAnswer: String) {
        viewModelScope.launch {
            val salt = SecurityManager.generateSaltBase64()
            val hash = SecurityManager.hashPin(pin, salt)
            prefsRepo.setPinCredentials(hash, salt)
            val cleanQ = recoveryQuestion.trim()
            val normalizedAns = SecurityManager.normalizeRecoveryAnswer(recoveryAnswer)
            if (cleanQ.isNotBlank() && normalizedAns.isNotBlank()) {
                val rSalt = SecurityManager.generateSaltBase64()
                val rHash = SecurityManager.hashPin(normalizedAns, rSalt)
                prefsRepo.setPinRecovery(cleanQ, rHash, rSalt)
            } else {
                prefsRepo.setPinRecovery(null, null, null)
            }
            SecurityManager.getOrCreateKeystoreSecretKey()
            isUnlockedFlow.value = true
            showMessage(if (uiState.value.prefs.language.isUrdu) "پن لاک محفوظ ہو گیا" else "PIN lock enabled")
        }
    }

    fun recoverAndResetPin(answer: String): Boolean {
        val prefs = uiState.value.prefs
        if (!prefs.hasPinRecovery) return false
        val expectedHash = prefs.pinRecoveryAnswerHash ?: return false
        val expectedSalt = prefs.pinRecoveryAnswerSalt ?: return false
        val normalized = SecurityManager.normalizeRecoveryAnswer(answer)
        if (normalized.isEmpty()) return false
        val ok = SecurityManager.verifyPin(normalized, expectedHash, expectedSalt)
        if (ok) {
            viewModelScope.launch {
                prefsRepo.setPinCredentials(null, null)
                isUnlockedFlow.value = true
                showMessage(
                    if (prefs.language.isUrdu) {
                        "بحالی جواب درست ہے — پن ہٹا دیا گیا، آپ سیٹنگز سے نیا پن لگا سکتے ہیں"
                    } else {
                        "PIN reset via recovery answer. Set a new PIN in Settings anytime."
                    }
                )
            }
        }
        return ok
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

    fun setActiveAppSection(section: AppSection) {
        viewModelScope.launch { prefsRepo.setActiveAppSection(section) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefsRepo.setLanguage(lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setThemeSelection(preset: AppThemePreset, mode: ThemeMode, customThemeId: String?) {
        viewModelScope.launch {
            prefsRepo.setThemeSelection(preset, mode, customThemeId)
        }
    }

    fun setDashboardColorAccent(accent: com.example.ui.theme.DashboardColorAccent, customHex: String? = null) {
        viewModelScope.launch {
            prefsRepo.setDashboardColorAccent(accent, customHex)
            showMessage("Dashboard color updated")
        }
    }

    fun resetDashboardColorAccent() {
        viewModelScope.launch {
            prefsRepo.resetDashboardColorAccent()
            showMessage("Dashboard color reset to default")
        }
    }

    fun saveCustomTheme(config: CustomThemeConfig) {
        viewModelScope.launch {
            prefsRepo.saveCustomTheme(config, applyImmediately = true)
            showMessage("Theme saved")
        }
    }

    fun deleteCustomTheme(id: String) {
        viewModelScope.launch {
            prefsRepo.deleteCustomTheme(id)
        }
    }

    fun selectCustomTheme(id: String) {
        viewModelScope.launch {
            prefsRepo.selectCustomTheme(id)
        }
    }

    fun setLedgerDesign(config: LedgerDesignConfig) {
        viewModelScope.launch {
            prefsRepo.setLedgerDesign(config)
            showMessage("Ledger design applied")
        }
    }

    fun resetLedgerDesign() {
        viewModelScope.launch {
            prefsRepo.resetLedgerDesign()
            showMessage("Ledger design reset to default")
        }
    }

    fun updatePersonalAppearance(config: com.example.ui.theme.ProfileAppearanceConfig) {
        viewModelScope.launch {
            prefsRepo.setProfileAppearance(com.example.ui.theme.ProfileAppearanceKeys.PERSONAL, config)
        }
    }

    fun applyAppIcon(icon: BatvioAppIcon) {
        viewModelScope.launch {
            val applied = AppIconManager.applyLauncherIcon(getApplication(), icon)
            prefsRepo.setSelectedAppIcon(icon.id)
            if (applied) {
                showMessage("Launcher icon updated to ${icon.labelEn}. Your launcher may take a moment to refresh.")
            } else {
                showMessage("Icon preference saved. Launcher switching is restricted on this device.")
            }
        }
    }

    fun toggleCloudAiMode(enabled: Boolean) {
        useCloudAiFlow.value = enabled
    }

    private fun buildPersonalSnapshot(currentState: FinanceUiState): AssistantLedgerSnapshot =
        AssistantLedgerSnapshot(
            accounts = currentState.accounts,
            transactions = currentState.transactions,
            categories = currentState.categories,
            members = currentState.allMembersById.values.toList(),
            splits = currentState.splitsByTxId.values.flatten(),
            loans = currentState.loans,
            repayments = currentState.repayments,
            defaultCurrencyCode = currentState.prefs.currencyCode,
            nowMillis = System.currentTimeMillis(),
            budgets = currentState.budgets,
            currentMonthKey = currentState.currentMonthKey,
            goals = currentState.goals,
            bills = currentState.bills,
            profileName = "Personal Finance",
        )

    private fun resolveAssistantLang(rawQuery: String, isUrdu: Boolean): AssistantLanguage =
        if (isUrdu) AssistantLanguage.URDU_SCRIPT
        else SmartQueryParser.detectLanguage(rawQuery, isUrdu)

    fun askSmartAssistant(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        val currentState = uiState.value
        assistantErrorFlow.value = null
        assistantQueryJob?.cancel()
        geminiStreamJob?.cancel()
        val userMsg = AssistantMessage(
            id = nextUserMsgId.getAndDecrement(),
            isUser = true,
            text = clean,
            profileBadge = "Personal Finance",
        )
        assistantMessagesFlow.update { it + userMsg }
        isAssistantProcessingFlow.value = true
        assistantQueryJob = viewModelScope.launch {
            try {
                val snapshot = buildPersonalSnapshot(currentState)
                val parsed = withContext(Dispatchers.Default) {
                    SmartQueryParser.parse(
                        rawQuery = clean,
                        snapshot = snapshot,
                        isUrduPreferred = currentState.prefs.language.isUrdu,
                        context = assistantContext,
                        activeProfile = AssistantProfileType.PERSONAL,
                    )
                }
                val shouldStreamGemini = useCloudAiFlow.value &&
                    (parsed is ParsedAssistantQuery.OpenEndedAdvisor || parsed is ParsedAssistantQuery.Unknown)
                if (shouldStreamGemini) {
                    streamGeminiPersonalInternal(clean, currentState, snapshot)
                    lastFailedAssistantQuery = null
                    return@launch
                }
                val result = withContext(Dispatchers.Default) {
                    BatvioSmartAssistantEngine.answerWithContext(
                        rawQuery = clean,
                        snapshot = snapshot,
                        isUrdu = currentState.prefs.language.isUrdu,
                        context = assistantContext,
                        activeProfile = AssistantProfileType.PERSONAL,
                    )
                }
                assistantContext = result.updatedContext
                lastFailedAssistantQuery = null
                val updated = assistantMessagesFlow.value + result.message
                assistantMessagesFlow.value = updated
                withContext(Dispatchers.IO) {
                    BatvioAssistantHistoryStore.save(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, updated)
                    BatvioAssistantHistoryStore.saveContext(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, assistantContext)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val errDetail = t.message?.take(180)?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
                lastFailedAssistantQuery = clean
                assistantErrorFlow.value = "Could not process question: $errDetail"
                val errMsg = AssistantMessage(
                    id = BatvioSmartAssistantEngine.nextUniqueId(),
                    isUser = false,
                    title = "Assistant Error",
                    text = "Is sawal ka jawab process karte waqt masla aaya: $errDetail",
                    profileBadge = "Personal Finance",
                    noDataFound = true,
                )
                assistantMessagesFlow.update { it + errMsg }
            } finally {
                isAssistantProcessingFlow.value = false
            }
        }
    }

    fun retryLastAssistantQuery() {
        val q = lastFailedAssistantQuery?.takeIf { it.isNotBlank() } ?: return
        assistantErrorFlow.value = null
        askSmartAssistant(q)
    }

    fun dismissAssistantError() {
        assistantErrorFlow.value = null
    }

    fun askGeminiCloud(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        val currentState = uiState.value
        val snapshot = buildPersonalSnapshot(currentState)
        geminiStreamJob?.cancel()
        isAssistantProcessingFlow.value = true
        geminiStreamJob = viewModelScope.launch {
            try {
                streamGeminiPersonalInternal(clean, currentState, snapshot)
            } finally {
                isAssistantProcessingFlow.value = false
            }
        }
    }

    private suspend fun streamGeminiPersonalInternal(
        clean: String,
        currentState: FinanceUiState,
        snapshot: AssistantLedgerSnapshot,
    ) {
        val lang = resolveAssistantLang(clean, currentState.prefs.language.isUrdu)
        val placeholderId = BatvioSmartAssistantEngine.nextUniqueId()
        val placeholder = AssistantMessage(
            id = placeholderId,
            isUser = false,
            title = "Gemini AI Advisor",
            text = "...",
            profileBadge = "Personal Finance",
            responseLanguage = lang,
            isCloudAi = true,
        )
        assistantMessagesFlow.update { it + placeholder }
        try {
            val historyBefore = assistantMessagesFlow.value.filter { it.id != placeholderId }
            val finalText = BatvioGeminiAdvisor.streamAdvice(
                userQuery = clean,
                snapshot = snapshot,
                recentMessages = historyBefore,
                lang = lang,
                onChunk = { accumulated ->
                    assistantMessagesFlow.update { list ->
                        list.map { if (it.id == placeholderId) it.copy(text = accumulated) else it }
                    }
                }
            )
            val resolved = if (finalText.isBlank()) {
                "Gemini AI se koi jawab wapis nahi aaya. Dobara koshish karein."
            } else finalText
            val updated = assistantMessagesFlow.value.map {
                if (it.id == placeholderId) it.copy(text = resolved) else it
            }
            assistantMessagesFlow.value = updated
            withContext(Dispatchers.IO) {
                BatvioAssistantHistoryStore.save(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, updated)
                BatvioAssistantHistoryStore.saveContext(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, assistantContext)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            val updated = assistantMessagesFlow.value.map {
                if (it.id == placeholderId) it.copy(
                    title = "Gemini AI Timeout",
                    text = "Gemini AI request timeout ho gayi. Internet check karein ya dobara try karein.",
                    noDataFound = true,
                ) else it
            }
            assistantMessagesFlow.value = updated
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val errDetail = t.message?.take(180)?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            val updated = assistantMessagesFlow.value.map {
                if (it.id == placeholderId) it.copy(
                    title = "Gemini AI Error",
                    text = "Gemini AI se connect nahi ho saka: $errDetail",
                    noDataFound = true,
                ) else it
            }
            assistantMessagesFlow.value = updated
        }
    }

    fun toggleBookmark(messageId: Long) {
        val updated = assistantMessagesFlow.value.map { msg ->
            if (msg.id == messageId) msg.copy(isBookmarked = !msg.isBookmarked) else msg
        }
        assistantMessagesFlow.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BatvioAssistantHistoryStore.save(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, updated)
        }
    }

    fun confirmPendingAction(messageId: Long) {
        val target = assistantMessagesFlow.value.firstOrNull { it.id == messageId } ?: return
        val action = target.pendingAction ?: return
        if (target.actionStatus != AssistantActionStatus.PENDING) return
        when (action) {
            is AssistantPendingAction.AddTransaction -> {
                val activeAccounts = uiState.value.accounts.filter { !it.isArchived }
                val targetAccount = activeAccounts.firstOrNull { it.id == action.accountId }
                    ?: activeAccounts.firstOrNull()
                if (targetAccount == null) {
                    showMessage("Please create an active account first.")
                    return
                }
                val txType = if (action.typeName.equals("INCOME", ignoreCase = true)) {
                    TransactionType.INCOME
                } else {
                    TransactionType.EXPENSE
                }
                saveTransaction(
                    existing = null,
                    type = txType,
                    amountMinor = action.amountMinor,
                    accountId = targetAccount.id,
                    toAccountId = null,
                    categoryId = action.categoryId,
                    memberId = null,
                    note = action.note,
                    timestamp = System.currentTimeMillis(),
                    transferFeeMinor = 0L,
                    splits = emptyList(),
                    receiptUri = null,
                )
                showMessage("Entry saved via Assistant ✓")
            }
            is AssistantPendingAction.SetBudget -> {
                saveBudget(
                    scope = if (action.isOverall) BudgetScope.OVERALL else BudgetScope.CATEGORY,
                    targetId = action.targetId,
                    limitMinor = action.limitMinor,
                )
                showMessage("Budget updated via Assistant ✓")
            }
            is AssistantPendingAction.AddBillReminder -> {
                addBill(
                    title = action.title,
                    billType = action.billType,
                    amountMinor = action.amountMinor,
                    dueDateMillis = action.dueDateMillis,
                    reminder = true,
                )
                showMessage("Bill reminder saved via Assistant ✓")
            }
        }
        val updated = assistantMessagesFlow.value.map {
            if (it.id == messageId) it.copy(actionStatus = AssistantActionStatus.CONFIRMED) else it
        }
        assistantMessagesFlow.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BatvioAssistantHistoryStore.save(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, updated)
        }
    }

    fun cancelPendingAction(messageId: Long) {
        val updated = assistantMessagesFlow.value.map {
            if (it.id == messageId && it.actionStatus == AssistantActionStatus.PENDING) {
                it.copy(actionStatus = AssistantActionStatus.CANCELLED)
            } else it
        }
        assistantMessagesFlow.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BatvioAssistantHistoryStore.save(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY, updated)
        }
        showMessage("Action cancelled — nothing saved.")
    }

    fun clearAssistantConversation() {
        assistantQueryJob?.cancel()
        geminiStreamJob?.cancel()
        isAssistantProcessingFlow.value = false
        assistantErrorFlow.value = null
        lastFailedAssistantQuery = null
        assistantMessagesFlow.value = emptyList()
        assistantContext = AssistantConversationContext(lastProfile = AssistantProfileType.PERSONAL)
        viewModelScope.launch(Dispatchers.IO) {
            BatvioAssistantHistoryStore.clear(getApplication(), BatvioAssistantHistoryStore.PERSONAL_KEY)
        }
    }

    fun setCurrency(code: String) {
        viewModelScope.launch { prefsRepo.setCurrency(code) }
    }

    fun setShowBusinessAccounts(show: Boolean) {
        viewModelScope.launch { prefsRepo.setShowBusinessAccounts(show) }
    }

    fun setHideBalances(hide: Boolean) {
        viewModelScope.launch { prefsRepo.setHideBalances(hide) }
    }

    fun setUserName(name: String) {
        viewModelScope.launch {
            prefsRepo.setUserName(name.trim())
            showMessage("Profile updated")
        }
    }

    // Accounts
    fun saveAccount(
        existing: AccountEntity?,
        name: String,
        type: AccountType,
        scope: AccountScope,
        openingBalanceMinor: Long,
        bankName: String = "",
    ) {
        viewModelScope.launch {
            val currency = uiState.value.prefs.currencyCode
            if (existing == null) {
                repo.createAccount(name, type, scope, currency, openingBalanceMinor, bankName)
            } else {
                // Original openingBalanceMinor cannot be altered after creation
                repo.updateAccount(
                    existing.copy(
                        name = name,
                        type = type,
                        scope = scope,
                        bankName = bankName,
                    )
                )
            }
        }
    }

    fun addBalanceAdjustment(
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        reason: String,
        reference: String,
        onCreated: (TransactionEntity?) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                val txId = repo.addBalanceAdjustment(accountId, amountMinor, timestamp, reason, reference)
                db.transactionDao().getById(txId)
            }.onSuccess { tx ->
                showMessage("Balance adjusted successfully")
                evaluateAndDispatchAlerts()
                onCreated(tx)
            }.onFailure { e ->
                showMessage(e.message ?: "Could not adjust balance")
            }
        }
    }

    fun executeMoneyMoveOut(
        fromAccountId: Long,
        toAccountId: Long,
        amountMinor: Long,
        transferFeeMinor: Long,
        note: String,
        timestamp: Long,
        onSuccess: (MoneyMoveOutResult, TransactionEntity?) -> Unit,
        onError: (String) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val res = repo.executeMoneyMoveOut(
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    amountMinor = amountMinor,
                    transferFeeMinor = transferFeeMinor,
                    note = note,
                    timestamp = timestamp,
                )
                val tx = db.transactionDao().getById(res.transferTxId)
                res to tx
            }.onSuccess { (res, tx) ->
                evaluateAndDispatchAlerts()
                onSuccess(res, tx)
            }.onFailure { e ->
                onError(e.message ?: "Transfer failed")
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
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    isDeleted = existing?.isDeleted ?: false,
                    deletedAt = existing?.deletedAt,
                    deletionReason = existing?.deletionReason
                )
            )
            if (budgetMinor > 0L) {
                // Keep member monthly budget synced for current month
                val savedMembers = db.familyMemberDao().getAllOnce().filter { !it.isDeleted }
                val target = if (existing != null) {
                    savedMembers.firstOrNull { it.id == existing.id }
                } else {
                    savedMembers.lastOrNull { it.name.equals(name.trim(), ignoreCase = true) }
                }
                if (target != null) {
                    repo.saveBudget(DateFormatUtil.monthKey(), BudgetScope.MEMBER, target.id, budgetMinor)
                }
            }
        }
    }

    fun softDeleteFamilyMember(member: FamilyMemberEntity, reason: String) {
        viewModelScope.launch {
            runCatching {
                repo.softDeleteFamilyMember(member.id, reason)
            }.onSuccess {
                showMessage("Family member archived")
            }.onFailure { e ->
                showMessage(e.message ?: "Could not delete member")
            }
        }
    }

    fun deleteFamilyMember(member: FamilyMemberEntity) {
        softDeleteFamilyMember(member, "Archived by user")
    }

    fun restoreFamilyMember(member: FamilyMemberEntity) {
        viewModelScope.launch {
            runCatching { repo.restoreFamilyMember(member) }
                .onSuccess { showMessage("Member restored") }
                .onFailure { showMessage(it.message ?: "Could not restore member") }
        }
    }

    fun purgeFamilyMember(member: FamilyMemberEntity) {
        viewModelScope.launch {
            runCatching { repo.purgeFamilyMember(member) }
                .onSuccess { showMessage("Member permanently deleted") }
                .onFailure { showMessage(it.message ?: "Could not permanently delete member") }
        }
    }

    fun emptyPersonalTrash() {
        viewModelScope.launch {
            runCatching { repo.emptyPersonalTrash() }
                .onSuccess { showMessage("Trash cleared") }
                .onFailure { showMessage(it.message ?: "Could not clear trash") }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSoundEnabled(enabled) }
    }

    fun setSelectedSoundId(soundId: String) {
        viewModelScope.launch { prefsRepo.setSelectedSoundId(soundId) }
    }

    fun setAnimationStyleId(styleId: String) {
        viewModelScope.launch { prefsRepo.setAnimationStyleId(styleId) }
    }

    fun setButtonDesignStyleId(styleId: String) {
        viewModelScope.launch { prefsRepo.setButtonDesignStyleId(styleId) }
    }

    fun setBalanceAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBalanceAlertsEnabled(enabled)
            if (enabled) evaluateAndDispatchAlerts()
        }
    }

    fun setBudgetAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setBudgetAlertsEnabled(enabled)
            if (enabled) evaluateAndDispatchAlerts()
        }
    }

    fun setAccountLowBalanceLimit(accountId: Long, thresholdMinor: Long, enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAccountLowBalanceLimit(accountId, thresholdMinor, enabled)
            showMessage(if (enabled && thresholdMinor > 0L) "Low-balance alert saved" else "Low-balance alert turned off")
            if (enabled && thresholdMinor > 0L) evaluateAndDispatchAlerts()
        }
    }

    fun editCategoryWithReason(
        category: CategoryEntity,
        newName: String,
        newNameUrdu: String,
        reason: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        val cleanReason = reason.trim()
        val cleanName = newName.trim()
        val cleanUrdu = newNameUrdu.trim().ifBlank { cleanName }
        if (cleanName.isBlank()) {
            showMessage("Category name cannot be blank")
            onDone(false)
            return
        }
        if (cleanReason.length < 3) {
            showMessage("Please provide a reason (at least 3 characters)")
            onDone(false)
            return
        }
        viewModelScope.launch {
            runCatching {
                repo.updateAnyCategory(category, cleanName, cleanUrdu)
                prefsRepo.appendCategoryAuditRecord(
                    CategoryAuditRecord(
                        id = "cat_${System.currentTimeMillis()}_${category.id}",
                        categoryId = category.id,
                        action = "EDITED",
                        previousName = category.name,
                        previousNameUrdu = category.nameUrdu,
                        newName = cleanName,
                        newNameUrdu = cleanUrdu,
                        reason = cleanReason,
                        timestampMillis = System.currentTimeMillis(),
                        isCustom = category.isCustom,
                    ),
                )
            }.onSuccess {
                showMessage("Category updated & saved to history")
                onDone(true)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not update category")
                onDone(false)
            }
        }
    }

    fun hideCategoryWithReason(
        category: CategoryEntity,
        reason: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            showMessage("Please provide a reason (at least 3 characters)")
            onDone(false)
            return
        }
        viewModelScope.launch {
            runCatching {
                val currentPrefs = prefsRepo.preferencesFlow.first()
                val nextHidden = currentPrefs.hiddenCategoryIds + category.id
                prefsRepo.setHiddenCategoryIds(nextHidden)
                prefsRepo.appendCategoryAuditRecord(
                    CategoryAuditRecord(
                        id = "cat_${System.currentTimeMillis()}_${category.id}",
                        categoryId = category.id,
                        action = "HIDDEN",
                        previousName = category.name,
                        previousNameUrdu = category.nameUrdu,
                        newName = category.name,
                        newNameUrdu = category.nameUrdu,
                        reason = cleanReason,
                        timestampMillis = System.currentTimeMillis(),
                        isCustom = category.isCustom,
                    ),
                )
            }.onSuccess {
                showMessage("Category moved to Hidden / Recovery")
                onDone(true)
            }.onFailure { err ->
                showMessage(err.message ?: "Could not hide category")
                onDone(false)
            }
        }
    }

    fun restoreHiddenCategory(category: CategoryEntity) {
        viewModelScope.launch {
            runCatching {
                val currentPrefs = prefsRepo.preferencesFlow.first()
                prefsRepo.setHiddenCategoryIds(currentPrefs.hiddenCategoryIds - category.id)
                prefsRepo.appendCategoryAuditRecord(
                    CategoryAuditRecord(
                        id = "cat_${System.currentTimeMillis()}_${category.id}",
                        categoryId = category.id,
                        action = "RESTORED",
                        previousName = category.name,
                        previousNameUrdu = category.nameUrdu,
                        newName = category.name,
                        newNameUrdu = category.nameUrdu,
                        reason = "Recovered from Hidden / Recovery",
                        timestampMillis = System.currentTimeMillis(),
                        isCustom = category.isCustom,
                    ),
                )
            }.onSuccess {
                showMessage("Category restored")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not restore category")
            }
        }
    }

    fun revertCategoryAudit(record: CategoryAuditRecord) {
        viewModelScope.launch {
            runCatching {
                val allCats = db.categoryDao().getAllOnce()
                val existing = allCats.firstOrNull { it.id == record.categoryId }
                if (existing != null) {
                    if (record.action == "HIDDEN") {
                        val currentPrefs = prefsRepo.preferencesFlow.first()
                        prefsRepo.setHiddenCategoryIds(currentPrefs.hiddenCategoryIds - existing.id)
                    } else {
                        repo.updateAnyCategory(existing, record.previousName, record.previousNameUrdu)
                    }
                    prefsRepo.appendCategoryAuditRecord(
                        CategoryAuditRecord(
                            id = "cat_${System.currentTimeMillis()}_${existing.id}",
                            categoryId = existing.id,
                            action = "REVERTED",
                            previousName = existing.name,
                            previousNameUrdu = existing.nameUrdu,
                            newName = record.previousName,
                            newNameUrdu = record.previousNameUrdu,
                            reason = "Reverted previous change",
                            timestampMillis = System.currentTimeMillis(),
                            isCustom = existing.isCustom,
                        ),
                    )
                }
            }.onSuccess {
                showMessage("Category reverted to previous state")
            }.onFailure { err ->
                showMessage(err.message ?: "Could not revert category")
            }
        }
    }

    private fun evaluateAndDispatchAlerts() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val currentPrefs = prefsRepo.preferencesFlow.first()
                if (!currentPrefs.balanceAlertsEnabled && !currentPrefs.budgetAlertsEnabled) return@runCatching
                val accounts = db.accountDao().getAllOnce().filter { !it.isArchived }
                val txs = db.transactionDao().getAllOnce().filter { !it.isDeleted }
                val splits = db.transactionDao().getAllSplitsOnce()
                val members = db.familyMemberDao().getAllOnce()
                val loans = db.phase2Dao().getAllLoansOnce()
                val budgets = db.budgetGoalDao().getAllBudgetsOnce()
                val categories = db.categoryDao().getAllOnce()
                val monthKey = DateFormatUtil.monthKey()

                val balances = FinanceRepository.computeAccountBalances(accounts, txs, loans)
                val catSpend = txs
                    .filter { it.type == TransactionType.EXPENSE && DateFormatUtil.monthKey(it.timestamp) == monthKey && it.categoryId != null }
                    .groupBy { it.categoryId!! }
                    .mapValues { (_, list) -> list.sumOf { it.amountMinor } }
                val memberSpend = FinanceRepository.computeMemberMonthlySpending(monthKey, txs, splits)

                val result = FinanceAlertNotifier.evaluateAlerts(
                    accounts = accounts,
                    accountBalances = balances,
                    lowBalanceLimits = currentPrefs.accountLowBalanceLimits,
                    budgets = budgets,
                    categories = categories,
                    categorySpendThisMonth = catSpend,
                    monthKey = monthKey,
                    currencyCode = currentPrefs.currencyCode,
                    existingDedupeKeys = currentPrefs.alertDedupeKeys,
                    balanceAlertsEnabled = currentPrefs.balanceAlertsEnabled,
                    budgetAlertsEnabled = currentPrefs.budgetAlertsEnabled,
                    isUrdu = currentPrefs.language.isUrdu,
                    members = members,
                    memberSpendThisMonth = memberSpend,
                )
                if (result.updatedDedupeKeys != currentPrefs.alertDedupeKeys) {
                    prefsRepo.setAlertDedupeKeys(result.updatedDedupeKeys)
                }
                if (result.alertsToFire.isNotEmpty()) {
                    FinanceAlertNotifier.dispatchAlerts(getApplication(), result.alertsToFire)
                }
            }
        }
    }

    // Categories
    fun addCustomCategory(name: String, type: CategoryType) {
        addCustomCategoryWithIcon(name = name, type = type, iconKey = "custom")
    }

    fun addCustomCategoryWithIcon(
        name: String,
        type: CategoryType,
        iconKey: String = "custom",
        onCreated: (Long?) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching { repo.createCustomCategory(name, type, iconKey) }
                .onSuccess { newId ->
                    onCreated(newId)
                }
                .onFailure { err ->
                    showMessage(err.message ?: "Could not add category")
                    onCreated(null)
                }
        }
    }

    fun updateCustomCategory(category: CategoryEntity, newName: String) {
        viewModelScope.launch {
            runCatching { repo.updateCustomCategory(category, newName) }
                .onFailure { showMessage(it.message ?: "Could not rename category") }
        }
    }

    fun deleteCustomCategory(categoryId: Long) {
        viewModelScope.launch { repo.deleteCustomCategory(categoryId) }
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
        onSaved: (TransactionEntity?) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                if (existing == null) {
                    val txId = repo.recordTransaction(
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
                    db.transactionDao().getById(txId)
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
                    null
                }
            }.onSuccess { createdTx ->
                evaluateAndDispatchAlerts()
                if (createdTx != null) {
                    onSaved(createdTx)
                }
            }.onFailure { e ->
                showMessage(e.message ?: "Could not save transaction")
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.softDeleteTransaction(tx)
            evaluateAndDispatchAlerts()
            showMessage("Moved to trash")
        }
    }

    fun deleteTransactionWithReason(tx: TransactionEntity, reason: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching {
                repo.softDeleteTransactionWithReason(tx, reason)
            }.onSuccess {
                evaluateAndDispatchAlerts()
                showMessage("Transaction deleted & recorded in audit log")
                onDeleted()
            }.onFailure { e ->
                showMessage(e.message ?: "Could not delete transaction")
            }
        }
    }

    fun restoreTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repo.restoreTransaction(tx)
            evaluateAndDispatchAlerts()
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
            evaluateAndDispatchAlerts()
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

    fun updateSavingsGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            runCatching { repo.updateSavingsGoal(goal) }
                .onFailure { showMessage(it.message ?: "Could not update goal") }
        }
    }

    fun contributeGoal(goalId: Long, amountMinor: Long, accountId: Long, note: String) {
        viewModelScope.launch {
            repo.contributeToSavingsGoal(goalId, amountMinor, accountId, note)
            evaluateAndDispatchAlerts()
        }
    }

    fun withdrawGoal(goalId: Long, amountMinor: Long, accountId: Long, note: String) {
        viewModelScope.launch {
            runCatching { repo.withdrawFromSavingsGoal(goalId, amountMinor, accountId, note) }
                .onSuccess {
                    evaluateAndDispatchAlerts()
                    showMessage("Withdrawal recorded")
                }
                .onFailure { showMessage(it.message ?: "Withdrawal failed") }
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch { repo.deleteGoal(id) }
    }

    // Phase 2: Loans, Bills, Installments, Committees, Recurring, Assets
    fun addLoan(personName: String, direction: LoanDirection, principalMinor: Long, accountId: Long, dueDateMillis: Long?, note: String) {
        viewModelScope.launch {
            repo.createLoan(personName, direction, principalMinor, accountId, dueDateMillis, note)
            evaluateAndDispatchAlerts()
        }
    }

    fun updateLoan(loan: LoanEntity) {
        viewModelScope.launch {
            runCatching { repo.updateLoan(loan) }
                .onFailure { showMessage(it.message ?: "Could not update loan") }
        }
    }

    fun deleteLoan(loanId: Long) {
        viewModelScope.launch {
            repo.deleteLoan(loanId)
            showMessage("Loan deleted")
        }
    }

    fun recordLoanRepayment(loanId: Long, amountMinor: Long, accountId: Long, note: String) {
        viewModelScope.launch {
            runCatching {
                repo.recordLoanRepayment(loanId, amountMinor, accountId, note)
            }.onSuccess {
                evaluateAndDispatchAlerts()
            }.onFailure { showMessage(it.message ?: "Repayment failed") }
        }
    }

    fun addBill(title: String, billType: String, amountMinor: Long, dueDateMillis: Long, reminder: Boolean) {
        viewModelScope.launch {
            repo.addBill(title, billType, amountMinor, dueDateMillis, reminder)
        }
    }

    fun updateBill(bill: BillEntity) {
        viewModelScope.launch {
            runCatching { repo.updateBill(bill) }
                .onFailure { showMessage(it.message ?: "Could not update bill") }
        }
    }

    fun payBill(billId: Long, accountId: Long) {
        viewModelScope.launch {
            repo.payBill(billId, accountId)
            evaluateAndDispatchAlerts()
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

    fun updateInstallment(item: InstallmentEntity) {
        viewModelScope.launch {
            runCatching { repo.updateInstallment(item) }
                .onFailure { showMessage(it.message ?: "Could not update installment") }
        }
    }

    fun deleteInstallment(id: Long) {
        viewModelScope.launch { repo.deleteInstallment(id) }
    }

    fun payNextInstallment(id: Long, accountId: Long) {
        viewModelScope.launch {
            repo.payNextInstallment(id, accountId)
            evaluateAndDispatchAlerts()
            showMessage("Installment paid")
        }
    }

    fun addCommittee(name: String, monthlyMinor: Long, members: Int, turn: Int, membersSummary: String) {
        viewModelScope.launch {
            repo.addCommittee(name, monthlyMinor, members, turn, membersSummary)
        }
    }

    fun updateCommittee(committee: CommitteeEntity) {
        viewModelScope.launch {
            runCatching { repo.updateCommittee(committee) }
                .onFailure { showMessage(it.message ?: "Could not update committee") }
        }
    }

    fun deleteCommittee(id: Long) {
        viewModelScope.launch { repo.deleteCommittee(id) }
    }

    fun payCommitteeMonth(committeeId: Long, accountId: Long) {
        viewModelScope.launch {
            repo.payCommitteeContribution(committeeId, accountId)
            evaluateAndDispatchAlerts()
            showMessage("Committee payment recorded")
        }
    }

    fun receiveCommitteePayout(committeeId: Long, accountId: Long) {
        viewModelScope.launch {
            repo.receiveCommitteePayout(committeeId, accountId)
            evaluateAndDispatchAlerts()
            showMessage("Committee payout received")
        }
    }

    fun addRecurringRule(
        title: String,
        type: TransactionType,
        amountMinor: Long,
        accountId: Long,
        categoryId: Long,
        memberId: Long?,
        freq: RecurrenceFrequency,
        firstRunMillis: Long = System.currentTimeMillis(),
    ) {
        viewModelScope.launch {
            repo.addRecurringRule(title, type, amountMinor, accountId, categoryId, memberId, freq, firstRunMillis)
        }
    }

    fun updateRecurringRule(rule: RecurringRuleEntity) {
        viewModelScope.launch {
            runCatching { repo.updateRecurringRule(rule) }
                .onFailure { showMessage(it.message ?: "Could not update schedule") }
        }
    }

    fun setRecurringRuleActive(id: Long, active: Boolean) {
        viewModelScope.launch { repo.setRecurringRuleActive(id, active) }
    }

    fun deleteRecurringRule(id: Long) {
        viewModelScope.launch { repo.deleteRecurringRule(id) }
    }

    fun runDueRecurringNow() {
        viewModelScope.launch {
            val count = repo.processDueRecurringRules()
            if (count > 0) evaluateAndDispatchAlerts()
            showMessage("Processed $count recurring transaction(s)")
        }
    }

    fun addAssetLiability(name: String, kind: AssetLiabilityKind, categoryLabel: String, valueMinor: Long, note: String) {
        viewModelScope.launch {
            repo.addAssetLiability(name, kind, categoryLabel, valueMinor, note)
        }
    }

    fun updateAssetLiability(item: AssetLiabilityEntity) {
        viewModelScope.launch {
            runCatching { repo.updateAssetLiability(item) }
                .onFailure { showMessage(it.message ?: "Could not update item") }
        }
    }

    fun deleteAssetLiability(id: Long) {
        viewModelScope.launch { repo.deleteAssetLiability(id) }
    }

    // Unified Backup & Restore (SAF Uri I/O -> single .ffbak covering Personal + Business + Prefs + Receipts)
    fun exportToUri(uri: Uri, mode: String, passphrase: String = "") {
        viewModelScope.launch {
            runCatching {
                val usePasswordFreeJson = mode == "JSON" || (mode == "ENCRYPTED" && passphrase.isBlank())
                val payload = withContext(Dispatchers.IO) {
                    when {
                        usePasswordFreeJson -> unifiedBackupManager.exportUnifiedJson()
                        mode == "ENCRYPTED" -> {
                            val activeUserId = runCatching {
                                com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                            }.getOrNull().orEmpty().ifBlank { "local" }
                            unifiedBackupManager.exportUnifiedEncrypted(passphrase, userId = activeUserId)
                        }
                        else -> backupManager.exportTransactionsCsv()
                    }
                }
                require(payload.isNotEmpty()) { "Generated backup payload is empty" }
                withContext(Dispatchers.IO) {
                    val cr = getApplication<Application>().contentResolver
                    // Prefer "wt" so overwriting an existing larger backup file never leaves trailing garbage bytes.
                    val stream = runCatching { cr.openOutputStream(uri, "wt") }.getOrNull()
                        ?: cr.openOutputStream(uri)
                        ?: error("Cannot open destination file")
                    stream.buffered().use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                }
                usePasswordFreeJson
            }.onSuccess { exportedPlainJson ->
                val label = when {
                    exportedPlainJson -> "Backup exported successfully (.json — no password)"
                    mode == "ENCRYPTED" -> "Backup exported successfully (.ffbak)"
                    else -> "Backup exported successfully (.csv)"
                }
                showMessage(label)
            }.onFailure {
                showMessage("Export failed: ${it.message}")
            }
        }
    }

    private fun readBackupTextFromUri(uri: Uri): String {
        val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.buffered()?.use {
            it.readBytes()
        } ?: error("Cannot read file")
        require(bytes.isNotEmpty()) { "Selected backup file is empty." }
        val decoded = when {
            bytes.size >= 3 &&
                (bytes[0].toInt() and 0xFF) == 0xEF &&
                (bytes[1].toInt() and 0xFF) == 0xBB &&
                (bytes[2].toInt() and 0xFF) == 0xBF ->
                String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            bytes.size >= 2 &&
                (bytes[0].toInt() and 0xFF) == 0xFF &&
                (bytes[1].toInt() and 0xFF) == 0xFE ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            bytes.size >= 2 &&
                (bytes[0].toInt() and 0xFF) == 0xFE &&
                (bytes[1].toInt() and 0xFF) == 0xFF ->
                String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
            else -> String(bytes, Charsets.UTF_8)
        }
        return com.example.data.security.SecurityManager.stripBomAndInvisible(decoded)
    }

    fun prepareImportFromUri(uri: Uri, isJson: Boolean, isEncrypted: Boolean) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { readBackupTextFromUri(uri) }
            }.onSuccess { content ->
                val prepared = if (isEncrypted) {
                    com.example.data.security.SecurityManager.unwrapEncodedBackupPayload(content)
                } else {
                    content.trim()
                }
                pendingImportFlow.value = PendingImportPayload(prepared, isJson, isEncrypted)
            }.onFailure {
                showMessage("Read failed: ${it.message}")
            }
        }
    }

    fun prepareImportFromUriAuto(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { readBackupTextFromUri(uri) }
            }.onSuccess { rawContent ->
                val finalContent = com.example.data.security.SecurityManager.unwrapEncodedBackupPayload(rawContent)
                val isEncrypted = finalContent.startsWith("FFBAK2:", ignoreCase = true) ||
                    finalContent.startsWith("FFBAK1:", ignoreCase = true)
                val isJson = isEncrypted || finalContent.startsWith("{")
                pendingImportFlow.value = PendingImportPayload(finalContent, isJson, isEncrypted)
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
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    when {
                        pending.isEncrypted -> {
                            val summary = unifiedBackupManager.importUnifiedEncrypted(pending.content, passphrase, replaceExisting)
                            "Restored: Personal (${summary.personal.transactionsImported} tx), Business (${summary.business.purchasesRestored} purchases, ${summary.business.salesRestored} sales), ${summary.receiptsRestored} receipts"
                        }
                        pending.isJson -> {
                            val summary = unifiedBackupManager.importUnifiedJson(pending.content, replaceExisting)
                            "Restored: Personal (${summary.personal.transactionsImported} tx), Business (${summary.business.purchasesRestored} purchases, ${summary.business.salesRestored} sales), ${summary.receiptsRestored} receipts"
                        }
                        else -> {
                            val summary: BackupImportSummary = backupManager.importTransactionsCsv(pending.content, uiState.value.prefs.currencyCode)
                            "Imported ${summary.transactionsImported} tx, skipped ${summary.duplicatesSkipped} duplicates"
                        }
                    }
                }
            }.onSuccess { msg ->
                pendingImportFlow.value = null
                showMessage(msg)
            }.onFailure { err ->
                val isWrongPass = pending.isEncrypted && (
                    err.message?.contains("passphrase", ignoreCase = true) == true ||
                        err.message?.contains("password", ignoreCase = true) == true
                    )
                if (!isWrongPass) {
                    pendingImportFlow.value = null
                }
                showMessage("Import failed: ${err.message}")
            }
        }
    }

    fun importRecoveredJson(jsonString: String, replaceExisting: Boolean = false) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val summary = unifiedBackupManager.importUnifiedJson(jsonString, replaceExisting)
                    "Restored: Personal (${summary.personal.transactionsImported} tx), Business (${summary.business.purchasesRestored} purchases, ${summary.business.salesRestored} sales), ${summary.receiptsRestored} receipts"
                }
            }.onSuccess { msg ->
                showMessage(msg)
            }.onFailure { err ->
                showMessage("Recovery import failed: ${err.message}")
            }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoBackupEnabled(enabled)
            AutoBackupWorkScheduler.syncPeriodicBackups(getApplication(), enabled)
        }
    }

    fun runAutoBackupNow() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { autoBackupManager.createSnapshotNow() }
            }.onSuccess { res ->
                val isUrdu = uiState.value.prefs.language.isUrdu
                showMessage(
                    if (isUrdu) "محفوظ خودکار بیک اپ مکمل ہو گیا"
                    else "Encrypted snapshot saved (${(res.byteSize / 1024L).coerceAtLeast(1L)} KB)"
                )
            }.onFailure { e ->
                showMessage("Auto-backup failed: ${e.message}")
            }
        }
    }

    fun restoreLatestAutoBackup(replaceExisting: Boolean) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { autoBackupManager.restoreLatestSnapshot(replaceExisting) }
            }.onSuccess { summary ->
                showMessage(
                    "Restored snapshot: Personal (${summary.personal.transactionsImported} tx), Business (${summary.business.salesRestored} sales, ${summary.business.purchasesRestored} purchases)"
                )
            }.onFailure { e ->
                showMessage("Restore failed: ${e.message}")
            }
        }
    }

    // In-App Auto Updater
    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setAutoUpdateCheckEnabled(enabled)
            UpdateWorkScheduler.syncPeriodicChecks(getApplication(), enabled)
        }
    }

    fun checkForUpdates(
        manual: Boolean = true,
        openSheetOnManual: Boolean = manual,
    ) {
        viewModelScope.launch {
            updateFlow.update {
                it.copy(
                    availability = UpdateAvailability.Checking,
                    isSheetOpen = it.isSheetOpen || openSheetOnManual
                )
            }
            when (val result = releaseClient.fetchLatestPublishedRelease(getApplication())) {
                is ReleaseFetchResult.Success -> {
                    val now = System.currentTimeMillis()
                    prefsRepo.recordUpdateCheck(now)
                    val release = result.release
                    val installedVer = BuildConfig.VERSION_NAME
                    val installedCode = BuildConfig.VERSION_CODE.toLong()
                    val hasUpdate = VersionComparator.isUpdateAvailable(
                        installedVersionName = installedVer,
                        installedVersionCode = installedCode,
                        release = release
                    )
                    if (hasUpdate) {
                        val prefs = prefsRepo.preferencesFlow.first()
                        updateFlow.update { current ->
                            val keepDismissed = current.dashboardDismissedTag == release.tagName
                            current.copy(
                                availability = UpdateAvailability.UpdateAvailable(
                                    currentVersionName = installedVer,
                                    currentVersionCode = installedCode,
                                    release = release,
                                    checkedAtMillis = now
                                ),
                                dashboardDismissedTag = if (keepDismissed) current.dashboardDismissedTag else null
                            )
                        }
                        val isSnoozed = prefs.snoozedUpdateTag == release.tagName && now < prefs.snoozeUntilMillis
                        if (!manual && !isSnoozed && prefs.lastNotifiedUpdateTag != release.tagName) {
                            val posted = UpdateNotificationHelper.showUpdateAvailableNotification(
                                context = getApplication(),
                                currentVersion = installedVer,
                                release = release,
                                isUrdu = prefs.language.isUrdu
                            )
                            if (posted) {
                                prefsRepo.recordUpdateNotified(release.tagName)
                            }
                        }
                        if (pendingAutoDownloadAfterCheck) {
                            pendingAutoDownloadAfterCheck = false
                            startUpdateDownload()
                        }
                    } else {
                        pendingAutoDownloadAfterCheck = false
                        prefsRepo.clearUpdateSnooze()
                        UpdateNotificationHelper.cancelUpdateNotification(getApplication())
                        updateFlow.update {
                            it.copy(
                                availability = UpdateAvailability.UpToDate(
                                    currentVersionName = installedVer,
                                    currentVersionCode = installedCode,
                                    checkedAtMillis = now
                                ),
                                downloadState = UpdateDownloadState.Idle
                            )
                        }
                    }
                }

                is ReleaseFetchResult.Error -> {
                    pendingAutoDownloadAfterCheck = false
                    val now = System.currentTimeMillis()
                    if (manual || updateFlow.value.isSheetOpen) {
                        updateFlow.update {
                            it.copy(
                                availability = UpdateAvailability.CheckFailed(
                                    reason = result.reason,
                                    message = result.message,
                                    checkedAtMillis = now
                                )
                            )
                        }
                    } else {
                        updateFlow.update { it.copy(availability = UpdateAvailability.Idle) }
                    }
                }
            }
        }
    }

    fun openUpdateSheet(startDownloadImmediately: Boolean = false) {
        val current = updateFlow.value
        updateFlow.update { it.copy(isSheetOpen = true) }
        if (startDownloadImmediately) {
            if (current.availableRelease != null) {
                startUpdateDownload()
            } else {
                pendingAutoDownloadAfterCheck = true
                checkForUpdates(manual = true, openSheetOnManual = true)
            }
        } else if (current.availability is UpdateAvailability.Idle ||
            current.availability is UpdateAvailability.CheckFailed
        ) {
            checkForUpdates(manual = true, openSheetOnManual = true)
        }
    }

    fun closeUpdateSheet() {
        updateFlow.update { it.copy(isSheetOpen = false) }
    }

    fun remindMeLater() {
        val tag = updateFlow.value.availableRelease?.tagName
        if (!tag.isNullOrBlank()) {
            viewModelScope.launch {
                prefsRepo.snoozeUpdate(
                    tagName = tag,
                    snoozeUntilMillis = System.currentTimeMillis() + UpdateNotificationActionReceiver.DEFAULT_SNOOZE_MILLIS
                )
            }
        }
        UpdateNotificationHelper.cancelUpdateNotification(getApplication())
        updateFlow.update {
            it.copy(
                isSheetOpen = false,
                dashboardDismissedTag = tag ?: it.dashboardDismissedTag
            )
        }
    }

    fun startUpdateDownload() {
        val release = updateFlow.value.availableRelease ?: return
        val isUrdu = uiState.value.prefs.language.isUrdu
        UpdateNotificationActionReceiver.onCancelDownloadRequested = { cancelUpdateDownload() }
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            downloadManager.downloadAndVerify(
                release = release,
                notifySystem = true,
                isUrdu = isUrdu,
            ) { dlState ->
                updateFlow.update { it.copy(downloadState = dlState) }
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadManager.cancelDownload()
        downloadJob?.cancel()
        downloadJob = null
        UpdateNotificationActionReceiver.onCancelDownloadRequested = null
        UpdateNotificationHelper.cancelDownloadNotification(getApplication())
        updateFlow.update { it.copy(downloadState = UpdateDownloadState.Idle) }
    }

    fun refreshInstallPermissionState(): UpdateDownloadState? {
        val dl = updateFlow.value.downloadState
        val canInstall = downloadManager.canRequestPackageInstalls()
        val updated = when (dl) {
            is UpdateDownloadState.PermissionRequired -> if (canInstall) {
                UpdateDownloadState.ReadyToInstall(dl.apkFilePath, dl.verifiedSha256, dl.release)
            } else dl
            is UpdateDownloadState.ReadyToInstall -> if (!canInstall) {
                UpdateDownloadState.PermissionRequired(dl.apkFilePath, dl.verifiedSha256, dl.release)
            } else dl
            is UpdateDownloadState.Installing -> if (!canInstall) {
                UpdateDownloadState.PermissionRequired(dl.apkFilePath, dl.verifiedSha256, dl.release)
            } else {
                UpdateDownloadState.ReadyToInstall(dl.apkFilePath, dl.verifiedSha256, dl.release)
            }
            else -> dl
        }
        updateFlow.update { it.copy(downloadState = updated) }
        return updated
    }

    fun buildUnknownSourcesSettingsIntent(): Intent =
        downloadManager.buildUnknownSourcesSettingsIntent()

    fun launchApkInstaller(): Intent? {
        val current = refreshInstallPermissionState()
        val ready = current as? UpdateDownloadState.ReadyToInstall ?: return null
        updateFlow.update {
            it.copy(
                downloadState = UpdateDownloadState.Installing(
                    apkFilePath = ready.apkFilePath,
                    verifiedSha256 = ready.verifiedSha256,
                    release = ready.release
                )
            )
        }
        return downloadManager.buildInstallApkIntent(ready.apkFilePath)
    }

    fun reportInstallLaunchFailed(message: String) {
        updateFlow.update {
            it.copy(
                downloadState = UpdateDownloadState.Failed(
                    reason = UpdateErrorReason.INSTALL_LAUNCH_FAILED,
                    message = message
                )
            )
        }
    }

    override fun onCleared() {
        assistantQueryJob?.cancel()
        geminiStreamJob?.cancel()
        downloadJob?.cancel()
        UpdateNotificationActionReceiver.onCancelDownloadRequested = null
        super.onCleared()
    }
}
