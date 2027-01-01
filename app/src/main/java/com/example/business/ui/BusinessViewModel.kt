package com.example.business.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.assistant.AssistantBusinessSnapshot
import com.example.assistant.AssistantConversationContext
import com.example.assistant.AssistantLanguage
import com.example.assistant.AssistantLedgerSnapshot
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantProfileType
import com.example.assistant.BatvioAssistantHistoryStore
import com.example.assistant.BatvioGeminiAdvisor
import com.example.assistant.BatvioSmartAssistantEngine
import com.example.assistant.ParsedAssistantQuery
import com.example.assistant.SmartQueryParser
import com.example.business.db.BusinessAccountEntity
import com.example.business.db.BusinessAccountType
import com.example.business.db.BusinessAuditLogEntity
import com.example.business.db.BusinessCategoryEntity
import com.example.business.db.BusinessCategoryType
import com.example.business.db.BusinessDatabase
import com.example.business.db.BusinessLedgerEntryEntity
import com.example.business.db.BusinessProfileEntity
import com.example.business.db.CustomerEntity
import com.example.business.db.CustomerPaymentEntity
import com.example.business.db.PurchaseEntity
import com.example.business.db.PurchaseItemEntity
import com.example.business.db.SaleEntity
import com.example.business.db.SaleItemEntity
import com.example.business.db.SaleReturnEntity
import com.example.business.db.SupplierEntity
import com.example.business.db.SupplierPaymentEntity
import com.example.business.pdf.BusinessPdfGenerator
import com.example.business.backup.BusinessBackupManager
import com.example.business.repo.BusinessAnalytics
import com.example.business.repo.BusinessDashboardMetrics
import com.example.business.repo.BusinessDateFilter
import com.example.business.repo.BusinessDueReminder
import com.example.business.repo.BusinessFinancialReports
import com.example.business.repo.BusinessRepository
import com.example.business.repo.CustomerStatementReport
import com.example.business.repo.CustomerSummary
import com.example.business.repo.PurchaseItemInput
import com.example.business.repo.SaleItemInput
import com.example.business.repo.SupplierStatementReport
import com.example.business.repo.SupplierSummary
import com.example.business.repo.UnifiedLedgerRow
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.pdf.PdfReportGenerator
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.LedgerDesignConfig
import com.example.ui.theme.ProfileAppearanceConfig
import com.example.ui.theme.ProfileAppearanceKeys
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class BusinessUiState(
    val isReady: Boolean = false,
    val prefs: UserPreferences = UserPreferences(),
    val activeBusinessId: Long = 1L,
    val profiles: List<BusinessProfileEntity> = emptyList(),
    val profile: BusinessProfileEntity = BusinessProfileEntity(),
    val dateFilter: BusinessDateFilter = BusinessDateFilter.MONTHLY,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val accounts: List<BusinessAccountEntity> = emptyList(),
    val accountBalances: Map<Long, Long> = emptyMap(),
    val customers: List<CustomerEntity> = emptyList(),
    val customerSummaries: List<CustomerSummary> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val supplierSummaries: List<SupplierSummary> = emptyList(),
    val categories: List<BusinessCategoryEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItemsBySaleId: Map<Long, List<SaleItemEntity>> = emptyMap(),
    val saleReturns: List<SaleReturnEntity> = emptyList(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val purchaseItemsByPurchaseId: Map<Long, List<PurchaseItemEntity>> = emptyMap(),
    val customerPayments: List<CustomerPaymentEntity> = emptyList(),
    val supplierPayments: List<SupplierPaymentEntity> = emptyList(),
    val unifiedLedger: List<UnifiedLedgerRow> = emptyList(),
    val voidedLedgerEntries: List<BusinessLedgerEntryEntity> = emptyList(),
    val voidedSales: List<SaleEntity> = emptyList(),
    val voidedPurchases: List<PurchaseEntity> = emptyList(),
    val auditLog: List<BusinessAuditLogEntity> = emptyList(),
    val reports: BusinessFinancialReports? = null,
    val dashboard: BusinessDashboardMetrics = BusinessDashboardMetrics(
        todaySalesMinor = 0L,
        monthlySalesMinor = 0L,
        periodSalesMinor = 0L,
        periodOtherIncomeMinor = 0L,
        periodTotalIncomeMinor = 0L,
        periodPurchasesMinor = 0L,
        periodExpensesMinor = 0L,
        totalInvestedSpentMinor = 0L,
        totalMoneyReceivedMinor = 0L,
        totalMoneyPaidMinor = 0L,
        periodCashFlowMinor = 0L,
        customerReceivablesMinor = 0L,
        supplierPayablesMinor = 0L,
        cashBalanceMinor = 0L,
        bankBalanceMinor = 0L,
        digitalWalletBalanceMinor = 0L,
        totalLiquidBalanceMinor = 0L,
    ),
    val dueReminders: List<BusinessDueReminder> = emptyList(),
    val snackbarMessage: String? = null,
)

private data class CoreBusinessData(
    val activeBusinessId: Long,
    val profiles: List<BusinessProfileEntity>,
    val profile: BusinessProfileEntity,
    val accounts: List<BusinessAccountEntity>,
    val customers: List<CustomerEntity>,
    val suppliers: List<SupplierEntity>,
    val categories: List<BusinessCategoryEntity>,
)

private data class DocsBusinessData(
    val sales: List<SaleEntity>,
    val saleReturns: List<SaleReturnEntity>,
    val purchases: List<PurchaseEntity>,
    val customerPayments: List<CustomerPaymentEntity>,
    val supplierPayments: List<SupplierPaymentEntity>,
)

private data class LedgerMetaData(
    val entries: List<BusinessLedgerEntryEntity>,
    val audit: List<BusinessAuditLogEntity>,
    val purchaseItems: List<PurchaseItemEntity>,
    val saleItems: List<SaleItemEntity>,
    val filter: BusinessDateFilter,
    val range: Pair<Long?, Long?>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class BusinessViewModel(application: Application) : AndroidViewModel(application) {
    private val db = BusinessDatabase.getInstance(application)
    private val repo = BusinessRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)

    private val isReadyFlow = MutableStateFlow(false)
    private val activeBusinessIdFlow = MutableStateFlow(1L)
    private val filterFlow = MutableStateFlow(BusinessDateFilter.MONTHLY)
    private val customRangeFlow = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    private val snackbarFlow = MutableStateFlow<String?>(null)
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
    private var assistantContext = AssistantConversationContext(lastProfile = AssistantProfileType.BUSINESS)
    private var assistantQueryJob: Job? = null
    private var geminiStreamJob: Job? = null
    private val nextUserMsgId = java.util.concurrent.atomic.AtomicLong(-1L)

    private val coreFlow = activeBusinessIdFlow.flatMapLatest { bizId ->
        combine(
            db.profileDao().observeAllProfiles(),
            db.profileDao().observeProfileById(bizId),
            db.accountDao().observeAll(bizId),
            db.customerDao().observeAll(bizId),
            db.supplierDao().observeAll(bizId),
            db.categoryDao().observeAll(bizId),
        ) { arr ->
            @Suppress("UNCHECKED_CAST")
            val allProfiles = arr[0] as List<BusinessProfileEntity>
            val activeProfile = arr[1] as BusinessProfileEntity?
            @Suppress("UNCHECKED_CAST")
            val accounts = arr[2] as List<BusinessAccountEntity>
            @Suppress("UNCHECKED_CAST")
            val customers = arr[3] as List<CustomerEntity>
            @Suppress("UNCHECKED_CAST")
            val suppliers = arr[4] as List<SupplierEntity>
            @Suppress("UNCHECKED_CAST")
            val categories = arr[5] as List<BusinessCategoryEntity>
            CoreBusinessData(
                activeBusinessId = bizId,
                profiles = allProfiles.ifEmpty { listOf(BusinessProfileEntity(id = 1L, businessName = "My Business")) },
                profile = activeProfile ?: allProfiles.firstOrNull { it.id == bizId } ?: BusinessProfileEntity(id = bizId),
                accounts = accounts,
                customers = customers,
                suppliers = suppliers,
                categories = categories,
            )
        }
    }

    private val docsFlow = activeBusinessIdFlow.flatMapLatest { bizId ->
        combine(
            db.saleDao().observeAll(bizId),
            db.saleDao().observeReturns(bizId),
            db.purchaseDao().observeAll(bizId),
            db.partyPaymentDao().observeCustomerPayments(bizId),
            db.partyPaymentDao().observeSupplierPayments(bizId),
        ) { sales, returns, purchases, custPays, supPays ->
            DocsBusinessData(
                sales = sales,
                saleReturns = returns,
                purchases = purchases,
                customerPayments = custPays,
                supplierPayments = supPays,
            )
        }
    }

    private val itemsPairFlow = activeBusinessIdFlow.flatMapLatest { bizId ->
        combine(
            db.purchaseDao().observeAllItems(bizId),
            db.saleDao().observeAllItems(bizId),
        ) { purItems, saleItems -> purItems to saleItems }
    }

    private val ledgerMetaFlow = activeBusinessIdFlow.flatMapLatest { bizId ->
        combine(
            db.ledgerDao().observeAll(bizId),
            db.ledgerDao().observeAuditLog(bizId),
            itemsPairFlow,
            filterFlow,
            customRangeFlow,
        ) { entries, audit, itemsPair, filter, range ->
            LedgerMetaData(entries, audit, itemsPair.first, itemsPair.second, filter, range)
        }
    }

    val uiState: StateFlow<BusinessUiState> = combine(
        isReadyFlow,
        prefsRepo.preferencesFlow,
        coreFlow,
        docsFlow,
        ledgerMetaFlow,
        snackbarFlow,
    ) { arr ->
        val ready = arr[0] as Boolean
        val prefs = arr[1] as UserPreferences
        val core = arr[2] as CoreBusinessData
        val docs = arr[3] as DocsBusinessData
        val meta = arr[4] as LedgerMetaData
        val snackbar = arr[5] as String?

        val (startMillis, endMillis) = BusinessAnalytics.periodBounds(
            filter = meta.filter,
            customStartMillis = meta.range.first,
            customEndMillis = meta.range.second,
        )
        val balances = BusinessAnalytics.computeAccountBalances(core.accounts, meta.entries)
        val unified = BusinessAnalytics.computeUnifiedLedgerRows(core.accounts, meta.entries)
        val itemsByPurchaseId = meta.purchaseItems
            .groupBy { it.purchaseId }
            .mapValues { (_, list) -> list.sortedBy { it.sortOrder } }
        val itemsBySaleId = meta.saleItems
            .groupBy { it.saleId }
            .mapValues { (_, list) -> list.sortedBy { it.sortOrder } }
        val customerSummaries = BusinessAnalytics.computeCustomerSummaries(
            core.customers, docs.sales, docs.saleReturns, docs.customerPayments
        )
        val supplierSummaries = BusinessAnalytics.computeSupplierSummaries(
            core.suppliers, docs.purchases, docs.supplierPayments
        )
        val reports = BusinessAnalytics.computeFinancialReports(
            periodStartMillis = startMillis,
            periodEndMillis = endMillis,
            accounts = core.accounts,
            customers = core.customers,
            suppliers = core.suppliers,
            categories = core.categories,
            sales = docs.sales,
            saleReturns = docs.saleReturns,
            purchases = docs.purchases,
            customerPayments = docs.customerPayments,
            supplierPayments = docs.supplierPayments,
            ledgerEntries = meta.entries,
            isUrdu = prefs.language.isUrdu,
        )
        val dashboard = BusinessAnalytics.computeDashboardMetrics(
            accounts = core.accounts,
            accountBalances = balances,
            reports = reports,
            sales = docs.sales,
            saleReturns = docs.saleReturns,
            ledgerEntries = meta.entries,
            purchases = docs.purchases,
        )
        val dueReminders = BusinessAnalytics.computeDueReminders(
            sales = docs.sales,
            purchases = docs.purchases,
        )

        BusinessUiState(
            isReady = ready,
            prefs = prefs,
            activeBusinessId = core.activeBusinessId,
            profiles = core.profiles,
            profile = core.profile,
            dateFilter = meta.filter,
            customStartMillis = meta.range.first ?: startMillis,
            customEndMillis = meta.range.second ?: endMillis,
            accounts = core.accounts,
            accountBalances = balances,
            customers = core.customers,
            customerSummaries = customerSummaries,
            suppliers = core.suppliers,
            supplierSummaries = supplierSummaries,
            categories = core.categories,
            sales = docs.sales,
            saleItemsBySaleId = itemsBySaleId,
            saleReturns = docs.saleReturns,
            purchases = docs.purchases,
            dueReminders = dueReminders,
            purchaseItemsByPurchaseId = itemsByPurchaseId,
            customerPayments = docs.customerPayments,
            supplierPayments = docs.supplierPayments,
            unifiedLedger = unified,
            voidedLedgerEntries = meta.entries.filter { it.isVoided },
            voidedSales = docs.sales.filter { it.isVoided },
            voidedPurchases = docs.purchases.filter { it.isVoided },
            auditLog = meta.audit,
            reports = reports,
            dashboard = dashboard,
            snackbarMessage = snackbar,
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = BusinessUiState()
        )

    init {
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            repo.ensureSeeded(prefs.currencyCode)
            loadAssistantHistory(activeBusinessIdFlow.value)
            isReadyFlow.value = true
        }
    }

    private fun loadAssistantHistory(businessId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val key = BatvioAssistantHistoryStore.businessKey(businessId)
                val saved = BatvioAssistantHistoryStore.load(getApplication(), key)
                val savedCtx = BatvioAssistantHistoryStore.loadContext(getApplication(), key, AssistantProfileType.BUSINESS)
                val maxSavedId = saved.maxOfOrNull { it.id } ?: 0L
                BatvioSmartAssistantEngine.ensureIdAbove(maxSavedId)
                val minUserId = saved.filter { it.isUser }.minOfOrNull { it.id } ?: 0L
                nextUserMsgId.updateAndGet { current -> minOf(current, minUserId - 1L) }
                if (activeBusinessIdFlow.value == businessId) {
                    assistantContext = savedCtx.copy(lastProfile = AssistantProfileType.BUSINESS, lastBusinessId = businessId)
                    assistantMessagesFlow.value = saved
                }
            }
        }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun showMessage(msg: String) {
        snackbarFlow.value = msg
    }

    fun setDateFilter(filter: BusinessDateFilter, customStart: Long? = null, customEnd: Long? = null) {
        filterFlow.value = filter
        if (filter == BusinessDateFilter.CUSTOM_DATE && (customStart != null || customEnd != null)) {
            customRangeFlow.value = customStart to customEnd
        }
    }

    fun switchBusinessProfile(businessId: Long) {
        val changed = repo.activeBusinessId != businessId
        repo.activeBusinessId = businessId
        activeBusinessIdFlow.value = businessId
        if (changed) {
            assistantContext = AssistantConversationContext(
                lastProfile = AssistantProfileType.BUSINESS,
                lastBusinessId = businessId,
            )
            loadAssistantHistory(businessId)
        }
        viewModelScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            repo.ensureSeeded(prefs.currencyCode, businessId)
        }
    }

    fun toggleCloudAiMode(enabled: Boolean) {
        useCloudAiFlow.value = enabled
    }

    private fun buildBusinessLedgerSnapshot(st: BusinessUiState): AssistantLedgerSnapshot {
        val badge = "Business • ${st.profile.businessName}"
        val bizSnapshot = AssistantBusinessSnapshot(
            businessId = st.activeBusinessId,
            businessName = st.profile.businessName,
            currencyCode = st.prefs.currencyCode,
            accounts = st.accounts,
            accountBalances = st.accountBalances,
            customers = st.customers,
            customerSummaries = st.customerSummaries,
            suppliers = st.suppliers,
            supplierSummaries = st.supplierSummaries,
            categories = st.categories,
            sales = st.sales,
            purchases = st.purchases,
            customerPayments = st.customerPayments,
            supplierPayments = st.supplierPayments,
            ledgerEntries = st.unifiedLedger.map { it.entry },
            nowMillis = System.currentTimeMillis(),
        )
        return AssistantLedgerSnapshot(
            accounts = emptyList(),
            transactions = emptyList(),
            categories = emptyList(),
            members = emptyList(),
            splits = emptyList(),
            loans = emptyList(),
            repayments = emptyList(),
            defaultCurrencyCode = st.prefs.currencyCode,
            nowMillis = bizSnapshot.nowMillis,
            profileName = badge,
            businessSnapshot = bizSnapshot,
        )
    }

    fun askSmartAssistant(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        val st = uiState.value
        val badge = "Business • ${st.profile.businessName}"
        assistantErrorFlow.value = null
        assistantQueryJob?.cancel()
        geminiStreamJob?.cancel()
        val userMsg = AssistantMessage(
            id = nextUserMsgId.getAndDecrement(),
            isUser = true,
            text = clean,
            profileBadge = badge,
        )
        assistantMessagesFlow.update { it + userMsg }
        isAssistantProcessingFlow.value = true
        assistantQueryJob = viewModelScope.launch {
            try {
                val snapshot = buildBusinessLedgerSnapshot(st)
                val ctx = assistantContext.copy(lastProfile = AssistantProfileType.BUSINESS, lastBusinessId = st.activeBusinessId)
                val parsed = withContext(Dispatchers.Default) {
                    SmartQueryParser.parse(
                        rawQuery = clean,
                        snapshot = snapshot,
                        isUrduPreferred = st.prefs.language.isUrdu,
                        context = ctx,
                        activeProfile = AssistantProfileType.BUSINESS,
                    )
                }
                val shouldStreamGemini = useCloudAiFlow.value &&
                    (parsed is ParsedAssistantQuery.OpenEndedAdvisor || parsed is ParsedAssistantQuery.Unknown)
                if (shouldStreamGemini) {
                    streamGeminiBusinessInternal(clean, st, snapshot, badge)
                    lastFailedAssistantQuery = null
                    return@launch
                }
                val result = withContext(Dispatchers.Default) {
                    BatvioSmartAssistantEngine.answerWithContext(
                        rawQuery = clean,
                        snapshot = snapshot,
                        isUrdu = st.prefs.language.isUrdu,
                        context = ctx,
                        activeProfile = AssistantProfileType.BUSINESS,
                    )
                }
                assistantContext = result.updatedContext
                lastFailedAssistantQuery = null
                val updated = assistantMessagesFlow.value + result.message
                assistantMessagesFlow.value = updated
                val key = BatvioAssistantHistoryStore.businessKey(st.activeBusinessId)
                withContext(Dispatchers.IO) {
                    BatvioAssistantHistoryStore.save(getApplication(), key, updated)
                    BatvioAssistantHistoryStore.saveContext(getApplication(), key, assistantContext)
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
                    title = "Business Assistant Error",
                    text = "Is sawal ka jawab process karte waqt masla aaya: $errDetail",
                    profileBadge = badge,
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
        val st = uiState.value
        val badge = "Business • ${st.profile.businessName}"
        val snapshot = buildBusinessLedgerSnapshot(st)
        geminiStreamJob?.cancel()
        isAssistantProcessingFlow.value = true
        geminiStreamJob = viewModelScope.launch {
            try {
                streamGeminiBusinessInternal(clean, st, snapshot, badge)
            } finally {
                isAssistantProcessingFlow.value = false
            }
        }
    }

    private suspend fun streamGeminiBusinessInternal(
        clean: String,
        st: BusinessUiState,
        snapshot: AssistantLedgerSnapshot,
        badge: String,
    ) {
        val lang = if (st.prefs.language.isUrdu) AssistantLanguage.URDU_SCRIPT
        else SmartQueryParser.detectLanguage(clean, st.prefs.language.isUrdu)
        val placeholderId = BatvioSmartAssistantEngine.nextUniqueId()
        val placeholder = AssistantMessage(
            id = placeholderId,
            isUser = false,
            title = "Gemini AI Business Advisor",
            text = "...",
            profileBadge = badge,
            responseLanguage = lang,
            isCloudAi = true,
        )
        assistantMessagesFlow.update { it + placeholder }
        val key = BatvioAssistantHistoryStore.businessKey(st.activeBusinessId)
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
                BatvioAssistantHistoryStore.save(getApplication(), key, updated)
                BatvioAssistantHistoryStore.saveContext(getApplication(), key, assistantContext)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            assistantMessagesFlow.update { list ->
                list.map {
                    if (it.id == placeholderId) it.copy(
                        title = "Gemini AI Timeout",
                        text = "Gemini AI request timeout ho gayi. Internet check karein ya dobara try karein.",
                        noDataFound = true,
                    ) else it
                }
            }
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            val errDetail = t.message?.take(180)?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            assistantMessagesFlow.update { list ->
                list.map {
                    if (it.id == placeholderId) it.copy(
                        title = "Gemini AI Error",
                        text = "Gemini AI se connect nahi ho saka: $errDetail",
                        noDataFound = true,
                    ) else it
                }
            }
        }
    }

    fun toggleBookmark(messageId: Long) {
        val bizId = activeBusinessIdFlow.value
        val updated = assistantMessagesFlow.value.map { msg ->
            if (msg.id == messageId) msg.copy(isBookmarked = !msg.isBookmarked) else msg
        }
        assistantMessagesFlow.value = updated
        viewModelScope.launch(Dispatchers.IO) {
            BatvioAssistantHistoryStore.save(getApplication(), BatvioAssistantHistoryStore.businessKey(bizId), updated)
        }
    }

    fun clearAssistantConversation() {
        assistantQueryJob?.cancel()
        geminiStreamJob?.cancel()
        isAssistantProcessingFlow.value = false
        assistantErrorFlow.value = null
        lastFailedAssistantQuery = null
        val bizId = activeBusinessIdFlow.value
        assistantMessagesFlow.value = emptyList()
        assistantContext = AssistantConversationContext(
            lastProfile = AssistantProfileType.BUSINESS,
            lastBusinessId = bizId,
        )
        viewModelScope.launch(Dispatchers.IO) {
            BatvioAssistantHistoryStore.clear(getApplication(), BatvioAssistantHistoryStore.businessKey(bizId))
        }
    }

    fun createBusinessProfile(name: String, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val currency = uiState.value.prefs.currencyCode
            runCatching { repo.createBusinessProfile(name, currency) }
                .onSuccess { profile ->
                    repo.activeBusinessId = profile.id
                    activeBusinessIdFlow.value = profile.id
                    showMessage("Created ${profile.businessName}")
                    onCreated(profile.id)
                }
                .onFailure {
                    showMessage(it.message ?: "Could not create business profile")
                }
        }
    }

    fun updateBusinessName(name: String) {
        val bizId = activeBusinessIdFlow.value
        viewModelScope.launch {
            repo.updateBusinessProfileName(name, uiState.value.prefs.currencyCode, bizId)
            showMessage("Business profile saved")
        }
    }

    fun setBusinessThemeSelection(preset: AppThemePreset, mode: ThemeMode, customThemeId: String?) {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.setProfileThemeSelection(key, preset, mode, customThemeId)
            showMessage("Business theme updated")
        }
    }

    fun saveBusinessCustomTheme(config: CustomThemeConfig) {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.saveProfileCustomTheme(key, config, applyImmediately = true)
            showMessage("Custom business theme saved")
        }
    }

    fun deleteBusinessCustomTheme(id: String) {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.deleteProfileCustomTheme(key, id)
        }
    }

    fun selectBusinessCustomTheme(id: String) {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.selectProfileCustomTheme(key, id)
        }
    }

    fun setBusinessLedgerDesign(config: LedgerDesignConfig) {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.setProfileLedgerDesign(key, config)
            showMessage("Business ledger design applied")
        }
    }

    fun resetBusinessLedgerDesign() {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.resetProfileLedgerDesign(key)
            showMessage("Business ledger design reset")
        }
    }

    fun updateBusinessAppearance(config: ProfileAppearanceConfig) {
        val key = ProfileAppearanceKeys.business(activeBusinessIdFlow.value)
        viewModelScope.launch {
            prefsRepo.setProfileAppearance(key, config)
        }
    }

    fun saveAccount(id: Long, name: String, type: BusinessAccountType, bankName: String, openingBalanceMinor: Long) {
        viewModelScope.launch {
            runCatching {
                repo.saveAccount(
                    BusinessAccountEntity(
                        id = id,
                        name = name,
                        type = type,
                        bankName = bankName,
                        openingBalanceMinor = openingBalanceMinor,
                    )
                )
            }.onSuccess { showMessage("Business account saved") }
                .onFailure { showMessage(it.message ?: "Error saving account") }
        }
    }

    fun toggleArchiveAccount(account: BusinessAccountEntity) {
        viewModelScope.launch {
            repo.setAccountArchived(account.id, !account.isArchived)
            showMessage(if (account.isArchived) "Account restored" else "Account archived")
        }
    }

    fun saveCustomer(
        id: Long,
        name: String,
        phone: String,
        address: String,
        openingBalanceMinor: Long,
        note: String = "",
    ) {
        viewModelScope.launch {
            runCatching {
                repo.saveCustomer(
                    CustomerEntity(
                        id = id,
                        name = name,
                        phone = phone,
                        address = address,
                        openingBalanceMinor = openingBalanceMinor,
                        note = note,
                    )
                )
            }.onSuccess { showMessage("Customer saved") }
                .onFailure { showMessage(it.message ?: "Error saving customer") }
        }
    }

    fun saveSupplier(
        id: Long,
        name: String,
        phone: String,
        address: String,
        openingPayableMinor: Long,
        note: String = "",
    ) {
        viewModelScope.launch {
            runCatching {
                repo.saveSupplier(
                    SupplierEntity(
                        id = id,
                        name = name,
                        phone = phone,
                        address = address,
                        openingPayableMinor = openingPayableMinor,
                        note = note,
                    )
                )
            }.onSuccess { showMessage("Supplier saved") }
                .onFailure { showMessage(it.message ?: "Error saving supplier") }
        }
    }

    fun toggleArchiveCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repo.setCustomerArchived(customer.id, !customer.isArchived)
            showMessage(if (customer.isArchived) "Customer restored" else "Customer archived")
        }
    }

    fun toggleArchiveSupplier(supplier: SupplierEntity) {
        viewModelScope.launch {
            repo.setSupplierArchived(supplier.id, !supplier.isArchived)
            showMessage(if (supplier.isArchived) "Supplier restored" else "Supplier archived")
        }
    }

    fun addCustomCategory(name: String, type: BusinessCategoryType, onCreated: (Long) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { repo.addCustomCategory(name, type) }
                .onSuccess { id ->
                    onCreated(id)
                    showMessage("Category added")
                }
                .onFailure { showMessage(it.message ?: "Error adding category") }
        }
    }

    fun recordSaleWithItems(
        customerId: Long?,
        customerNameOverride: String?,
        saleDateMillis: Long,
        invoiceNumberInput: String?,
        items: List<SaleItemInput>,
        discountMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordSaleWithItems(
                    customerId = customerId,
                    customerNameOverride = customerNameOverride,
                    saleDateMillis = saleDateMillis,
                    invoiceNumberInput = invoiceNumberInput,
                    items = items,
                    discountMinor = discountMinor,
                    cogsMinor = 0L,
                    paidMinor = paidMinor,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    receiptUri = receiptUri,
                    description = description,
                    note = note,
                )
            }.onSuccess { sale -> showMessage("Sale ${sale.invoiceNumber} saved") }
                .onFailure { showMessage(it.message ?: "Could not save sale") }
        }
    }

    fun editSaleWithItems(
        saleId: Long,
        customerId: Long?,
        customerNameOverride: String?,
        saleDateMillis: Long,
        items: List<SaleItemInput>,
        discountMinor: Long,
        paidMinor: Long?,
        accountId: Long?,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
        editReason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.editSaleWithItems(
                    saleId = saleId,
                    customerId = customerId,
                    customerNameOverride = customerNameOverride,
                    saleDateMillis = saleDateMillis,
                    items = items,
                    discountMinor = discountMinor,
                    paidMinor = paidMinor,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    receiptUri = receiptUri,
                    description = description,
                    note = note,
                    editReason = editReason,
                )
            }.onSuccess { sale -> showMessage("Sale ${sale.invoiceNumber} updated & logged") }
                .onFailure { showMessage(it.message ?: "Could not update sale") }
        }
    }

    fun deleteSale(saleId: Long, reason: String) {
        viewModelScope.launch {
            runCatching { repo.deleteSale(saleId, reason) }
                .onSuccess { showMessage("Sale deleted (recoverable in Audit)") }
                .onFailure { showMessage(it.message ?: "Could not delete sale") }
        }
    }

    fun restoreDeletedSale(saleId: Long) {
        viewModelScope.launch {
            runCatching { repo.restoreDeletedSale(saleId) }
                .onSuccess { showMessage("Sale restored") }
                .onFailure { showMessage(it.message ?: "Could not restore sale") }
        }
    }

    fun recordSale(
        customerId: Long?,
        customerNameOverride: String?,
        saleDateMillis: Long,
        invoiceNumberInput: String?,
        description: String,
        quantity: Double,
        unitPriceMinor: Long,
        discountMinor: Long,
        cogsMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        note: String = "",
        onSaved: (SaleEntity) -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordSale(
                    customerId = customerId,
                    customerNameOverride = customerNameOverride,
                    saleDateMillis = saleDateMillis,
                    invoiceNumberInput = invoiceNumberInput,
                    description = description,
                    quantity = quantity,
                    unitPriceMinor = unitPriceMinor,
                    discountMinor = discountMinor,
                    cogsMinor = cogsMinor,
                    paidMinor = paidMinor,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    note = note,
                )
            }.onSuccess { sale ->
                showMessage("Sale ${sale.invoiceNumber} saved")
                onSaved(sale)
            }.onFailure { showMessage(it.message ?: "Could not save sale") }
        }
    }

    fun recordCustomerPayment(
        customerId: Long,
        saleId: Long?,
        accountId: Long,
        amountMinor: Long,
        paymentDateMillis: Long,
        paymentMethod: String,
        reference: String = "",
        note: String = "",
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordCustomerPayment(
                    customerId = customerId,
                    saleId = saleId,
                    accountId = accountId,
                    amountMinor = amountMinor,
                    paymentDateMillis = paymentDateMillis,
                    paymentMethod = paymentMethod,
                    reference = reference,
                    note = note,
                )
            }.onSuccess { showMessage("Customer payment recorded") }
                .onFailure { showMessage(it.message ?: "Failed to record payment") }
        }
    }

    fun recordSaleReturn(
        saleId: Long,
        returnDateMillis: Long,
        returnAmountMinor: Long,
        refundMinor: Long,
        accountId: Long?,
        reason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordSaleReturn(
                    saleId = saleId,
                    returnDateMillis = returnDateMillis,
                    returnAmountMinor = returnAmountMinor,
                    refundMinor = refundMinor,
                    accountId = accountId,
                    reason = reason,
                )
            }.onSuccess { showMessage("Sale return recorded") }
                .onFailure { showMessage(it.message ?: "Could not record return") }
        }
    }

    fun recordPurchaseWithItems(
        supplierId: Long,
        purchaseDateMillis: Long,
        invoiceNumberInput: String?,
        items: List<PurchaseItemInput>,
        additionalExpenseMinor: Long,
        paidMinor: Long,
        accountId: Long?,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordPurchaseWithItems(
                    supplierId = supplierId,
                    purchaseDateMillis = purchaseDateMillis,
                    invoiceNumberInput = invoiceNumberInput,
                    items = items,
                    additionalExpenseMinor = additionalExpenseMinor,
                    paidMinor = paidMinor,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    receiptUri = receiptUri,
                    description = description,
                    note = note,
                )
            }.onSuccess { pur -> showMessage("Purchase ${pur.invoiceNumber} saved") }
                .onFailure { showMessage(it.message ?: "Could not save purchase") }
        }
    }

    fun editPurchaseWithItems(
        purchaseId: Long,
        supplierId: Long,
        purchaseDateMillis: Long,
        items: List<PurchaseItemInput>,
        additionalExpenseMinor: Long,
        paidMinor: Long?,
        accountId: Long?,
        paymentMethod: String,
        receiptUri: String?,
        description: String,
        note: String,
        editReason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.editPurchaseWithItems(
                    purchaseId = purchaseId,
                    supplierId = supplierId,
                    purchaseDateMillis = purchaseDateMillis,
                    items = items,
                    additionalExpenseMinor = additionalExpenseMinor,
                    paidMinor = paidMinor,
                    accountId = accountId,
                    paymentMethod = paymentMethod,
                    receiptUri = receiptUri,
                    description = description,
                    note = note,
                    editReason = editReason,
                )
            }.onSuccess { pur -> showMessage("Purchase ${pur.invoiceNumber} updated & logged") }
                .onFailure { showMessage(it.message ?: "Could not update purchase") }
        }
    }

    fun deletePurchase(purchaseId: Long, reason: String) {
        viewModelScope.launch {
            runCatching { repo.deletePurchase(purchaseId, reason) }
                .onSuccess { showMessage("Purchase deleted (recoverable in Audit)") }
                .onFailure { showMessage(it.message ?: "Could not delete purchase") }
        }
    }

    fun restoreDeletedPurchase(purchaseId: Long) {
        viewModelScope.launch {
            runCatching { repo.restoreDeletedPurchase(purchaseId) }
                .onSuccess { showMessage("Purchase restored") }
                .onFailure { showMessage(it.message ?: "Could not restore purchase") }
        }
    }

    fun recordSupplierPayment(
        supplierId: Long,
        purchaseId: Long?,
        accountId: Long,
        amountMinor: Long,
        paymentDateMillis: Long,
        paymentMethod: String,
        reference: String = "",
        note: String = "",
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordSupplierPayment(
                    supplierId = supplierId,
                    purchaseId = purchaseId,
                    accountId = accountId,
                    amountMinor = amountMinor,
                    paymentDateMillis = paymentDateMillis,
                    paymentMethod = paymentMethod,
                    reference = reference,
                    note = note,
                )
            }.onSuccess { showMessage("Supplier payment recorded") }
                .onFailure { showMessage(it.message ?: "Could not record payment") }
        }
    }

    fun recordExpense(
        categoryId: Long,
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        description: String,
        receiptUri: String? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordBusinessExpense(categoryId, accountId, amountMinor, timestamp, description, receiptUri)
            }.onSuccess { showMessage("Business expense saved") }
                .onFailure { showMessage(it.message ?: "Could not save expense") }
        }
    }

    fun recordOtherIncome(
        categoryId: Long,
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        description: String,
        receiptUri: String? = null,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.recordOtherIncome(categoryId, accountId, amountMinor, timestamp, description, receiptUri)
            }.onSuccess { showMessage("Business income saved") }
                .onFailure { showMessage(it.message ?: "Could not save income") }
        }
    }

    fun editExpenseOrIncome(
        entryId: Long,
        categoryId: Long,
        accountId: Long,
        amountMinor: Long,
        timestamp: Long,
        description: String,
        receiptUri: String?,
        editReason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.editLedgerEntry(
                    entryId = entryId,
                    newDescription = description,
                    newAmountMinor = amountMinor,
                    newTimestamp = timestamp,
                    editReason = editReason,
                    newCategoryId = categoryId,
                    newAccountId = accountId,
                    newReceiptUri = receiptUri,
                    updateReceiptUri = true,
                )
            }.onSuccess { showMessage("Updated & audit logged") }
                .onFailure { showMessage(it.message ?: "Could not update entry") }
        }
    }

    fun transferAccounts(
        fromAccountId: Long,
        toAccountId: Long,
        amountMinor: Long,
        timestamp: Long,
        reason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.transferBetweenAccounts(fromAccountId, toAccountId, amountMinor, timestamp, reason)
            }.onSuccess { showMessage("Transfer completed") }
                .onFailure { showMessage(it.message ?: "Transfer failed") }
        }
    }

    fun adjustAccountBalance(
        accountId: Long,
        deltaAmountMinor: Long,
        timestamp: Long,
        reason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.addBalanceAdjustment(accountId, deltaAmountMinor, timestamp, reason)
            }.onSuccess { showMessage("Balance adjustment recorded") }
                .onFailure { showMessage(it.message ?: "Adjustment failed") }
        }
    }

    fun editLedgerEntry(
        entryId: Long,
        newDescription: String,
        newAmountMinor: Long,
        newTimestamp: Long,
        editReason: String,
    ) {
        viewModelScope.launch {
            runCatching {
                repo.editLedgerEntry(entryId, newDescription, newAmountMinor, newTimestamp, editReason)
            }.onSuccess { showMessage("Entry updated & audit logged") }
                .onFailure { showMessage(it.message ?: "Could not edit entry") }
        }
    }

    fun voidLedgerEntry(entryId: Long, reason: String) {
        viewModelScope.launch {
            runCatching { repo.voidLedgerEntry(entryId, reason) }
                .onSuccess { showMessage("Entry deleted cleanly (recoverable in Audit)") }
                .onFailure { showMessage(it.message ?: "Could not delete entry") }
        }
    }

    fun restoreVoidedLedgerEntry(entryId: Long) {
        viewModelScope.launch {
            runCatching { repo.restoreVoidedLedgerEntry(entryId) }
                .onSuccess { showMessage("Entry restored") }
                .onFailure { showMessage(it.message ?: "Could not restore entry") }
        }
    }

    fun purgeVoidedLedgerEntry(entryId: Long) {
        viewModelScope.launch {
            runCatching { repo.purgeVoidedLedgerEntry(entryId) }
                .onSuccess { showMessage("Entry permanently deleted") }
                .onFailure { showMessage(it.message ?: "Could not permanently delete entry") }
        }
    }

    fun purgeVoidedSale(saleId: Long) {
        viewModelScope.launch {
            runCatching { repo.purgeVoidedSale(saleId) }
                .onSuccess { showMessage("Sale permanently deleted") }
                .onFailure { showMessage(it.message ?: "Could not permanently delete sale") }
        }
    }

    fun purgeVoidedPurchase(purchaseId: Long) {
        viewModelScope.launch {
            runCatching { repo.purgeVoidedPurchase(purchaseId) }
                .onSuccess { showMessage("Purchase permanently deleted") }
                .onFailure { showMessage(it.message ?: "Could not permanently delete purchase") }
        }
    }

    fun emptyBusinessTrash() {
        viewModelScope.launch {
            val bizId = uiState.value.activeBusinessId
            runCatching { repo.emptyBusinessTrash(bizId) }
                .onSuccess { showMessage("Business trash cleared") }
                .onFailure { showMessage(it.message ?: "Could not clear business trash") }
        }
    }

    fun buildCustomerStatement(customer: CustomerEntity): CustomerStatementReport? {
        val st = uiState.value
        val summary = st.customerSummaries.firstOrNull { it.customer.id == customer.id } ?: return null
        return BusinessAnalytics.computeCustomerStatement(
            customer = customer,
            summary = summary,
            sales = st.sales,
            saleReturns = st.saleReturns,
            payments = st.customerPayments,
            accounts = st.accounts,
        )
    }

    fun buildSupplierStatement(supplier: SupplierEntity): SupplierStatementReport? {
        val st = uiState.value
        val summary = st.supplierSummaries.firstOrNull { it.supplier.id == supplier.id } ?: return null
        return BusinessAnalytics.computeSupplierStatement(
            supplier = supplier,
            summary = summary,
            purchases = st.purchases,
            payments = st.supplierPayments,
            accounts = st.accounts,
        )
    }

    fun exportAndShareSaleInvoicePdf(sale: SaleEntity, print: Boolean = false) {
        viewModelScope.launch {
            val st = uiState.value
            val returns = st.saleReturns.filter { it.saleId == sale.id }
            val items = st.saleItemsBySaleId[sale.id].orEmpty()
            val file: File = withContext(Dispatchers.IO) {
                BusinessPdfGenerator.generateSaleInvoicePdf(
                    context = getApplication(),
                    businessName = st.profile.businessName,
                    sale = sale,
                    returns = returns,
                    currencyCode = st.prefs.currencyCode,
                    isUrdu = st.prefs.language.isUrdu,
                    items = items,
                )
            }
            if (print) {
                PdfReportGenerator.printPdfFile(getApplication(), file, "Invoice ${sale.invoiceNumber}")
            } else {
                PdfReportGenerator.sharePdfFile(getApplication(), file, "Share ${sale.invoiceNumber}")
            }
        }
    }

    fun exportAndSharePurchaseInvoicePdf(purchase: PurchaseEntity, print: Boolean = false) {
        viewModelScope.launch {
            val st = uiState.value
            val items = st.purchaseItemsByPurchaseId[purchase.id].orEmpty()
            val file: File = withContext(Dispatchers.IO) {
                BusinessPdfGenerator.generatePurchaseInvoicePdf(
                    context = getApplication(),
                    businessName = st.profile.businessName,
                    purchase = purchase,
                    items = items,
                    currencyCode = st.prefs.currencyCode,
                    isUrdu = st.prefs.language.isUrdu,
                )
            }
            if (print) {
                PdfReportGenerator.printPdfFile(getApplication(), file, "Purchase ${purchase.invoiceNumber}")
            } else {
                PdfReportGenerator.sharePdfFile(getApplication(), file, "Share ${purchase.invoiceNumber}")
            }
        }
    }

    fun exportAndShareCustomerStatementPdf(customer: CustomerEntity, print: Boolean = false) {
        val report = buildCustomerStatement(customer) ?: return
        viewModelScope.launch {
            val st = uiState.value
            val file = withContext(Dispatchers.IO) {
                BusinessPdfGenerator.generateCustomerStatementPdf(
                    context = getApplication(),
                    businessName = st.profile.businessName,
                    report = report,
                    currencyCode = st.prefs.currencyCode,
                    isUrdu = st.prefs.language.isUrdu,
                )
            }
            if (print) {
                PdfReportGenerator.printPdfFile(getApplication(), file, "${customer.name} Statement")
            } else {
                PdfReportGenerator.sharePdfFile(getApplication(), file, "Share ${customer.name} Statement")
            }
        }
    }

    fun exportAndShareSupplierStatementPdf(supplier: SupplierEntity, print: Boolean = false) {
        val report = buildSupplierStatement(supplier) ?: return
        viewModelScope.launch {
            val st = uiState.value
            val file = withContext(Dispatchers.IO) {
                BusinessPdfGenerator.generateSupplierStatementPdf(
                    context = getApplication(),
                    businessName = st.profile.businessName,
                    report = report,
                    currencyCode = st.prefs.currencyCode,
                    isUrdu = st.prefs.language.isUrdu,
                )
            }
            if (print) {
                PdfReportGenerator.printPdfFile(getApplication(), file, "${supplier.name} Statement")
            } else {
                PdfReportGenerator.sharePdfFile(getApplication(), file, "Share ${supplier.name} Statement")
            }
        }
    }

    fun exportAndShareFinancialReportPdf(periodLabel: String, print: Boolean = false) {
        val st = uiState.value
        val rep = st.reports ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                BusinessPdfGenerator.generateBusinessFinancialReportPdf(
                    context = getApplication(),
                    businessName = st.profile.businessName,
                    periodLabel = periodLabel,
                    reports = rep,
                    currencyCode = st.prefs.currencyCode,
                    isUrdu = st.prefs.language.isUrdu,
                )
            }
            if (print) {
                PdfReportGenerator.printPdfFile(getApplication(), file, "Business Financial Report")
            } else {
                PdfReportGenerator.sharePdfFile(getApplication(), file, "Share Business Report")
            }
        }
    }

    suspend fun exportBusinessBackupJson(): String = withContext(Dispatchers.IO) {
        BusinessBackupManager(db).exportBusinessJson()
    }

    fun importBusinessBackupJson(
        json: String,
        replaceExisting: Boolean = false,
        onResult: (Boolean, String) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    BusinessBackupManager(db).importBusinessJson(json, replaceExisting)
                }
            }.fold(
                onSuccess = { summary ->
                    val msg = "Business backup restored: ${summary.ledgerEntriesRestored} ledger rows, ${summary.salesRestored} sales, ${summary.purchasesRestored} purchases."
                    snackbarFlow.value = msg
                    onResult(true, msg)
                },
                onFailure = { err ->
                    val msg = "Restore failed: ${err.localizedMessage ?: "Invalid backup file"}"
                    snackbarFlow.value = msg
                    onResult(false, msg)
                },
            )
        }
    }

    override fun onCleared() {
        assistantQueryJob?.cancel()
        geminiStreamJob?.cancel()
        super.onCleared()
    }
}
