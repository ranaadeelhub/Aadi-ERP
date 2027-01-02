package com.example.membership

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.notifications.LocalNotificationHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MembershipUiState(
    val isSignedIn: Boolean = false,
    val authUid: String = "",
    val authEmail: String = "",
    val authPhotoUrl: String = "",
    val isAdmin: Boolean = false,
    val adminAccessStatus: AdminAccessStatus = AdminAccessStatus.IDLE,
    val adminRole: String = "",
    val adminAccessMessage: String = "",
    val firebaseProjectId: String = "",
    val firebaseDatabaseId: String = "",
    val isTrialExpired: Boolean = false,
    val isOnline: Boolean = true,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val userProfile: MembershipUser? = null,
    val cachedSnapshot: CachedMembershipSnapshot = CachedMembershipSnapshot(),
    val entitlement: EffectiveMembershipResult = MembershipEntitlements.evaluate(CachedMembershipSnapshot()),
    val plans: List<MembershipPlan> = emptyList(),
    val paymentSettings: PaymentSettings = PaymentSettings(),
    val ownRequests: List<PaymentRequest> = emptyList(),
    val ownHistory: List<MembershipHistoryEntry> = emptyList(),
    val ownNotifications: List<AppNotificationEntry> = emptyList(),
    val appSettings: AppSettingsConfig = AppSettingsConfig(),
    val subscriptionSummary: SubscriptionStateSummary = SubscriptionManager.evaluateSummary(CachedMembershipSnapshot()),
    // Admin-only datasets (empty when non-admin)
    val allUsers: List<MembershipUser> = emptyList(),
    val allRequests: List<PaymentRequest> = emptyList(),
    val allMembershipHistory: List<MembershipHistoryEntry> = emptyList(),
    val adminLogs: List<AdminLogEntry> = emptyList(),
    val adminAuditLogs: List<AdminAuditLogEntry> = emptyList(),
    val selectedUserActivity: List<AccountActivityEntry> = emptyList(),
    val selectedUserHistory: List<MembershipHistoryEntry> = emptyList(),
    val adminDataLoading: Boolean = false,
    val adminDataError: String? = null,
    val adminLastRefreshMillis: Long = 0L,
    val analytics: AdminAnalyticsSummary = AdminAnalyticsSummary(),
    val proofImageBase64: String? = null,
    val isLoadingProof: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val shouldShowDailyTrialPopup: Boolean = false,
    val isNewEntryLocked: Boolean = false,
)

class MembershipViewModel(
    private var repository: MembershipRepository?,
    private val prefsStore: MembershipPrefsStore,
    private val appContext: Context,
    private var auth: FirebaseAuth? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MembershipUiState(
            isOnline = checkIsOnline(),
            firebaseProjectId = repository?.projectId.orEmpty(),
            firebaseDatabaseId = repository?.databaseId.orEmpty().ifBlank {
                runCatching { appContext.getString(R.string.firestore_database_id) }.getOrDefault("")
            },
        )
    )
    val uiState: StateFlow<MembershipUiState> = _uiState.asStateFlow()

    private val userJobs = mutableListOf<Job>()
    private val adminJobs = mutableListOf<Job>()
    private var selectedUserActivityJob: Job? = null
    private var selectedUserHistoryJob: Job? = null
    private var activeUid: String? = null
    private var authListenerAttached = false
    private var silentSignInAttempted = false
    private var lastCloudInitError: String? = null

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        handleAuthChange(user)
    }

    init {
        viewModelScope.launch {
            prefsStore.snapshotFlow.collect { cached ->
                val online = checkIsOnline()
                val entitlement = MembershipEntitlements.evaluate(
                    snapshot = cached,
                    wallNowMillis = System.currentTimeMillis(),
                    elapsedNowMillis = SystemClock.elapsedRealtime(),
                    isOnline = online,
                )
                val trialEnded = cached.trialUsed &&
                    cached.planId.isBlank() &&
                    entitlement.status == MembershipStatus.EXPIRED
                _uiState.update { state ->
                    val summary = SubscriptionManager.evaluateSummary(
                        snapshot = cached,
                        sourceRaw = state.userProfile?.subscriptionSource,
                        providerRaw = state.appSettings.paymentProvider,
                        wallNowMillis = System.currentTimeMillis(),
                        elapsedNowMillis = SystemClock.elapsedRealtime(),
                        isOnline = online,
                    )
                    val todayKey = currentDayKey()
                    val showPopup = MembershipEntitlements.shouldShowDailyTrialPopup(
                        isSignedIn = state.isSignedIn,
                        isAdmin = state.isAdmin,
                        entitlement = entitlement,
                        lastPopupDay = cached.lastTrialPopupDay,
                        todayDayKey = todayKey,
                    )
                    val locked = state.isSignedIn && !MembershipEntitlements.canCreateNewEntry(
                        entitlement = entitlement,
                        isAdmin = state.isAdmin,
                        trialUsed = cached.trialUsed,
                        isProfileLoading = state.isLoading && state.userProfile == null,
                    )
                    state.copy(
                        isOnline = online,
                        cachedSnapshot = cached,
                        entitlement = entitlement,
                        subscriptionSummary = summary,
                        isTrialExpired = trialEnded,
                        shouldShowDailyTrialPopup = showPopup,
                        isNewEntryLocked = locked,
                    )
                }
                maybeNotifyExpiry(cached, entitlement)
            }
        }
        auth?.let { firebaseAuth ->
            firebaseAuth.addAuthStateListener(authListener)
            authListenerAttached = true
        }
    }

    private fun ensureCloudInitialized(): Boolean {
        if (repository != null && auth != null) {
            if (!authListenerAttached) {
                auth?.addAuthStateListener(authListener)
                authListenerAttached = true
            }
            return true
        }
        val result = initFirebaseServices(appContext, allowAutoInit = true)
        if (result.auth != null && result.repository != null) {
            auth = result.auth
            repository = result.repository
            lastCloudInitError = null
            if (!authListenerAttached) {
                result.auth.addAuthStateListener(authListener)
                authListenerAttached = true
            }
            return true
        }
        lastCloudInitError = result.errorMessage ?: CLOUD_UNAVAILABLE_MESSAGE
        return false
    }

    private fun checkIsOnline(): Boolean {
        val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun handleAuthChange(user: FirebaseUser?) {
        if (user == null) {
            stopAllListeners()
            activeUid = null
            _uiState.update {
                it.copy(
                    isSignedIn = false,
                    authUid = "",
                    authEmail = "",
                    authPhotoUrl = "",
                    isAdmin = false,
                    adminAccessStatus = AdminAccessStatus.IDLE,
                    adminRole = "",
                    adminAccessMessage = "",
                    isTrialExpired = false,
                    isLoading = false,
                    userProfile = null,
                    ownRequests = emptyList(),
                    ownHistory = emptyList(),
                    ownNotifications = emptyList(),
                    allUsers = emptyList(),
                    allRequests = emptyList(),
                    allMembershipHistory = emptyList(),
                    adminLogs = emptyList(),
                    adminAuditLogs = emptyList(),
                    selectedUserActivity = emptyList(),
                    selectedUserHistory = emptyList(),
                    adminDataLoading = false,
                    adminDataError = null,
                    adminLastRefreshMillis = 0L,
                    analytics = AdminAnalyticsSummary(),
                    isOnline = checkIsOnline(),
                    shouldShowDailyTrialPopup = false,
                    isNewEntryLocked = false,
                )
            }
            return
        }

        val repo = repository ?: return
        if (activeUid == user.uid && userJobs.isNotEmpty()) return
        stopAllListeners()
        activeUid = user.uid
        val online = checkIsOnline()
        // Strict role-based admin check: never assume admin from email address
        _uiState.update {
            it.copy(
                isSignedIn = true,
                authUid = user.uid,
                authEmail = user.email.orEmpty(),
                authPhotoUrl = user.photoUrl?.toString().orEmpty(),
                isAdmin = false,
                adminAccessStatus = AdminAccessStatus.CHECKING,
                adminRole = "",
                adminAccessMessage = "Verifying role in admin_roles/${user.uid}…",
                firebaseProjectId = repo.projectId,
                firebaseDatabaseId = repo.databaseId.ifBlank { it.firebaseDatabaseId },
                isOnline = online,
                isLoading = online,
                errorMessage = null,
            )
        }

        viewModelScope.launch {
            val check = repo.verifyAdminRole(user)
            applyAdminCheckResult(check)
            if (online) {
                repo.registerOrLoadUser(user).fold(
                    onSuccess = { profile ->
                        prefsStore.saveFromRemote(profile)
                        _uiState.update { state ->
                            val updatedSnapshot = state.cachedSnapshot.copy(
                                membershipStatus = profile.statusEnum,
                                planId = profile.planId,
                                planName = profile.planName,
                                lifetime = profile.lifetime,
                                suspended = profile.suspended,
                                scheduledSuspendAtMillis = profile.scheduledSuspendAt?.toDate()?.time ?: 0L,
                                trialUsed = profile.trialUsed,
                                trialStartAtMillis = profile.trialStartAt?.toDate()?.time ?: state.cachedSnapshot.trialStartAtMillis,
                                trialExpiryAtMillis = profile.trialExpiryAt?.toDate()?.time ?: state.cachedSnapshot.trialExpiryAtMillis,
                                expiryAtMillis = profile.expiryAt?.toDate()?.time ?: state.cachedSnapshot.expiryAtMillis,
                                latestRequestStatus = profile.latestRequestStatus,
                            )
                            val eval = MembershipEntitlements.evaluate(
                                snapshot = updatedSnapshot,
                                wallNowMillis = System.currentTimeMillis(),
                                elapsedNowMillis = SystemClock.elapsedRealtime(),
                                isOnline = online,
                            )
                            state.copy(
                                userProfile = profile,
                                isLoading = false,
                                entitlement = eval,
                                isNewEntryLocked = !MembershipEntitlements.canCreateNewEntry(
                                    entitlement = eval,
                                    isAdmin = state.isAdmin,
                                    trialUsed = updatedSnapshot.trialUsed,
                                    isProfileLoading = false,
                                ),
                                shouldShowDailyTrialPopup = MembershipEntitlements.shouldShowDailyTrialPopup(
                                    isSignedIn = true,
                                    isAdmin = state.isAdmin,
                                    entitlement = eval,
                                    lastPopupDay = state.cachedSnapshot.lastTrialPopupDay,
                                    todayDayKey = currentDayKey(),
                                ),
                                subscriptionSummary = SubscriptionManager.evaluateSummary(
                                    snapshot = updatedSnapshot,
                                    sourceRaw = profile.subscriptionSource,
                                    providerRaw = state.appSettings.paymentProvider,
                                    isOnline = online,
                                ),
                            )
                        }
                        repo.syncExpiredStatusIfPast(profile)
                        runCatching {
                            repo.recordAccountActivity(
                                SubscriptionManager.ACTIVITY_SESSION_RESTORE,
                                "Session active on Android device",
                            )
                        }
                    },
                    onFailure = { err ->
                        val isAuthRevoked = err is FirebaseAuthInvalidUserException ||
                            err is FirebaseAuthInvalidCredentialsException
                        if (isAuthRevoked) {
                            stopAllListeners()
                            prefsStore.clearSessionMetadata()
                            runCatching { auth?.signOut() }
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = "Your Google session expired. Please sign in again. Your local data is safe.",
                                )
                            }
                            return@launch
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = friendlyMembershipError(err),
                            )
                        }
                    }
                )
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
            startUserListeners(user.uid)
        }
    }

    private fun applyAdminCheckResult(check: AdminAccessCheckResult) {
        _uiState.update { state ->
            val locked = state.isSignedIn && !MembershipEntitlements.canCreateNewEntry(
                entitlement = state.entitlement,
                isAdmin = check.isAdmin,
                trialUsed = state.cachedSnapshot.trialUsed,
                isProfileLoading = state.isLoading && state.userProfile == null,
            )
            val showPopup = MembershipEntitlements.shouldShowDailyTrialPopup(
                isSignedIn = state.isSignedIn,
                isAdmin = check.isAdmin,
                entitlement = state.entitlement,
                lastPopupDay = state.cachedSnapshot.lastTrialPopupDay,
                todayDayKey = currentDayKey(),
            )
            state.copy(
                isAdmin = check.isAdmin,
                adminAccessStatus = check.status,
                adminRole = check.role,
                adminAccessMessage = check.message,
                firebaseProjectId = check.projectId.ifBlank { state.firebaseProjectId },
                firebaseDatabaseId = check.databaseId.ifBlank { state.firebaseDatabaseId },
                isNewEntryLocked = locked,
                shouldShowDailyTrialPopup = showPopup,
                allUsers = if (check.isAdmin) state.allUsers else emptyList(),
                allRequests = if (check.isAdmin) state.allRequests else emptyList(),
                allMembershipHistory = if (check.isAdmin) state.allMembershipHistory else emptyList(),
                adminLogs = if (check.isAdmin) state.adminLogs else emptyList(),
                adminAuditLogs = if (check.isAdmin) state.adminAuditLogs else emptyList(),
                adminDataError = if (check.isAdmin) state.adminDataError else null,
            )
        }
        if (check.isAdmin) {
            startAdminListeners()
        } else {
            stopAdminListeners()
        }
    }

    private fun startUserListeners(uid: String) {
        val repo = repository ?: return
        userJobs += viewModelScope.launch {
            repo.observeUserProfile(uid)
                .catch { handleStreamError("observeUserProfile", it) }
                .collect { profile ->
                    if (profile != null) {
                        prefsStore.saveFromRemote(profile)
                        _uiState.update { it.copy(userProfile = profile, isLoading = false) }
                    }
                }
        }
        userJobs += viewModelScope.launch {
            repo.observePlans()
                .catch { handleStreamError("observePlans", it) }
                .collect { plans ->
                    _uiState.update { it.copy(plans = plans) }
                }
        }
        userJobs += viewModelScope.launch {
            repo.observePaymentSettings()
                .catch { handleStreamError("observePaymentSettings", it) }
                .collect { settings ->
                    _uiState.update { it.copy(paymentSettings = settings) }
                }
        }
        userJobs += viewModelScope.launch {
            repo.observeOwnRequests(uid)
                .catch { handleStreamError("observeOwnRequests", it) }
                .collect { list ->
                    _uiState.update { it.copy(ownRequests = list) }
                }
        }
        userJobs += viewModelScope.launch {
            repo.observeOwnHistory(uid)
                .catch { handleStreamError("observeOwnHistory", it) }
                .collect { hist ->
                    _uiState.update { it.copy(ownHistory = hist) }
                }
        }
        userJobs += viewModelScope.launch {
            repo.observeOwnNotifications(uid)
                .catch { handleStreamError("observeOwnNotifications", it) }
                .collect { notifs ->
                    _uiState.update { it.copy(ownNotifications = notifs) }
                }
        }
        userJobs += viewModelScope.launch {
            repo.observeAppSettings()
                .catch { handleStreamError("observeAppSettings", it) }
                .collect { cfg ->
                    _uiState.update { state ->
                        state.copy(
                            appSettings = cfg,
                            subscriptionSummary = SubscriptionManager.evaluateSummary(
                                snapshot = state.cachedSnapshot,
                                sourceRaw = state.userProfile?.subscriptionSource,
                                providerRaw = cfg.paymentProvider,
                                isOnline = state.isOnline,
                            ),
                        )
                    }
                }
        }
    }

    private fun stopAdminListeners() {
        adminJobs.forEach { it.cancel() }
        adminJobs.clear()
        selectedUserActivityJob?.cancel()
        selectedUserActivityJob = null
        selectedUserHistoryJob?.cancel()
        selectedUserHistoryJob = null
    }

    private fun startAdminListeners() {
        val repo = repository ?: return
        stopAdminListeners()
        _uiState.update { it.copy(adminDataLoading = true, adminDataError = null) }

        adminJobs += viewModelScope.launch {
            repo.observeAllUsers()
                .catch { handleStreamError("observeAllUsers", it, isAdminStream = true) }
                .collect { users ->
                    _uiState.update { state ->
                        state.copy(
                            allUsers = users,
                            adminDataLoading = false,
                            adminLastRefreshMillis = System.currentTimeMillis(),
                            analytics = MembershipEntitlements.computeAnalytics(users, state.allRequests),
                        )
                    }
                }
        }
        adminJobs += viewModelScope.launch {
            repo.observeAllRequests()
                .catch { handleStreamError("observeAllRequests", it, isAdminStream = true) }
                .collect { reqs ->
                    _uiState.update { state ->
                        state.copy(
                            allRequests = reqs,
                            adminDataLoading = false,
                            adminLastRefreshMillis = System.currentTimeMillis(),
                            analytics = MembershipEntitlements.computeAnalytics(state.allUsers, reqs),
                        )
                    }
                }
        }
        adminJobs += viewModelScope.launch {
            repo.observeAllMembershipHistory()
                .catch { handleStreamError("observeAllMembershipHistory", it, isAdminStream = true) }
                .collect { history ->
                    _uiState.update {
                        it.copy(
                            allMembershipHistory = history,
                            adminLastRefreshMillis = System.currentTimeMillis(),
                        )
                    }
                }
        }
        adminJobs += viewModelScope.launch {
            repo.observeAdminLogs()
                .catch { handleStreamError("observeAdminLogs", it, isAdminStream = true) }
                .collect { logs ->
                    _uiState.update { it.copy(adminLogs = logs) }
                }
        }
        adminJobs += viewModelScope.launch {
            repo.observeAdminAuditLogs()
                .catch { handleStreamError("observeAdminAuditLogs", it, isAdminStream = true) }
                .collect { logs ->
                    _uiState.update { it.copy(adminAuditLogs = logs) }
                }
        }
    }

    private fun handleStreamError(label: String, error: Throwable, isAdminStream: Boolean = false) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) throw error
        val root = fsErr ?: error
        Log.w(TAG, "Stream error in $label", root)
        handleFirestoreError(root, OperationType.LIST, label)
        val friendly = friendlyMembershipError(root)
        _uiState.update { state ->
            if (isAdminStream) {
                state.copy(
                    adminDataLoading = false,
                    adminDataError = friendly,
                    errorMessage = friendly,
                )
            } else {
                state.copy(errorMessage = friendly)
            }
        }
    }

    private fun stopAllListeners() {
        userJobs.forEach { it.cancel() }
        userJobs.clear()
        stopAdminListeners()
    }

    fun verifyAdminAccessAndRefresh(showBanner: Boolean = true) {
        val online = checkIsOnline()
        _uiState.update { it.copy(isOnline = online, errorMessage = null, adminDataError = null) }
        if (!ensureCloudInitialized()) {
            _uiState.update {
                it.copy(
                    adminAccessStatus = AdminAccessStatus.CONFIG_ERROR,
                    adminAccessMessage = lastCloudInitError ?: CLOUD_UNAVAILABLE_MESSAGE,
                    errorMessage = lastCloudInitError ?: CLOUD_UNAVAILABLE_MESSAGE,
                )
            }
            return
        }
        val repo = repository ?: return
        val user = auth?.currentUser ?: run {
            _uiState.update {
                it.copy(
                    isAdmin = false,
                    adminAccessStatus = AdminAccessStatus.IDLE,
                    adminAccessMessage = "Sign in with Google to verify Admin access.",
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                adminAccessStatus = AdminAccessStatus.CHECKING,
                adminAccessMessage = "Verifying role in admin_roles/${user.uid}…",
                adminDataLoading = true,
                firebaseProjectId = repo.projectId,
                firebaseDatabaseId = repo.databaseId.ifBlank { it.firebaseDatabaseId },
            )
        }
        viewModelScope.launch {
            val check = repo.verifyAdminRole(user)
            applyAdminCheckResult(check)
            _uiState.update { state ->
                state.copy(
                    adminDataLoading = if (check.isAdmin) state.adminDataLoading else false,
                    bannerMessage = when {
                        !showBanner -> state.bannerMessage
                        check.isAdmin -> "Admin access verified (${check.role}). Data refreshed."
                        else -> null
                    },
                )
            }
        }
    }

    fun refreshConnectionAndSync() {
        val online = checkIsOnline()
        _uiState.update { it.copy(isOnline = online, errorMessage = null) }
        if (!ensureCloudInitialized()) {
            _uiState.update {
                it.copy(
                    adminAccessStatus = AdminAccessStatus.CONFIG_ERROR,
                    adminAccessMessage = lastCloudInitError ?: CLOUD_UNAVAILABLE_MESSAGE,
                    errorMessage = lastCloudInitError ?: CLOUD_UNAVAILABLE_MESSAGE,
                )
            }
            return
        }
        val repo = repository ?: return
        val user = auth?.currentUser ?: return
        if (!online) {
            _uiState.update { it.copy(bannerMessage = "Offline mode. Connect to refresh membership status.") }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    adminAccessStatus = AdminAccessStatus.CHECKING,
                    adminAccessMessage = "Verifying role in admin_roles/${user.uid}…",
                    firebaseProjectId = repo.projectId,
                    firebaseDatabaseId = repo.databaseId.ifBlank { it.firebaseDatabaseId },
                )
            }
            val check = repo.verifyAdminRole(user)
            applyAdminCheckResult(check)
            repo.registerOrLoadUser(user).fold(
                onSuccess = { profile ->
                    prefsStore.saveFromRemote(profile)
                    repo.syncExpiredStatusIfPast(profile)
                    _uiState.update {
                        it.copy(
                            userProfile = profile,
                            isLoading = false,
                            bannerMessage = if (check.isAdmin) {
                                "Membership synced • ${check.role} active."
                            } else {
                                "Membership synced."
                            },
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun signInWithGoogle(context: Context) {
        if (!ensureCloudInitialized()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = lastCloudInitError ?: CLOUD_UNAVAILABLE_MESSAGE,
                )
            }
            return
        }
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        GoogleAuthHelper.signInWithGoogle(
            context = context,
            scope = viewModelScope,
            onSuccess = {
                _uiState.update { it.copy(bannerMessage = "Signed in securely.") }
            },
            onError = { msg ->
                _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
            },
            onCancelled = {
                _uiState.update { it.copy(isLoading = false) }
            },
        )
    }

    fun attemptSilentSignInIfNeeded(context: Context) {
        if (silentSignInAttempted) return
        silentSignInAttempted = true
        if (!checkIsOnline()) return
        if (!ensureCloudInitialized()) return
        if (auth?.currentUser != null) return
        GoogleAuthHelper.attemptSilentSignIn(
            context = context,
            scope = viewModelScope,
            onSuccess = { /* AuthStateListener handles session restoration automatically */ },
            onUnavailable = { /* User stays cleanly in offline/local mode until they choose Google Sign-In */ },
        )
    }

    fun signOut(context: Context) {
        if (auth == null) {
            viewModelScope.launch {
                stopAllListeners()
                prefsStore.clearSessionMetadata()
                _uiState.update { it.copy(bannerMessage = "Signed out. Your offline financial data is untouched.") }
            }
            return
        }
        GoogleAuthHelper.signOut(
            context = context,
            scope = viewModelScope,
            beforeAuthSignOut = {
                stopAllListeners()
                prefsStore.clearSessionMetadata()
            },
            onComplete = {
                _uiState.update { it.copy(bannerMessage = "Signed out. Your offline financial data is untouched.") }
            },
        )
    }

    /**
     * Google Play account-deletion compliance: permanently deletes the user's Firebase Auth
     * sign-in identity and clears local membership cache while strictly preserving all offline
     * Personal Finance and Business Room databases on this device.
     */
    fun deleteCloudAccount(context: Context) {
        val currentUser = auth?.currentUser
        if (auth == null || currentUser == null) {
            _uiState.update { it.copy(errorMessage = "Please sign in with Google before deleting your cloud account.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, bannerMessage = null) }
            try {
                stopAllListeners()
                currentUser.delete().await()
                prefsStore.clearSessionMetadata()
                GoogleAuthHelper.signOut(
                    context = context,
                    scope = viewModelScope,
                    onComplete = {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isSignedIn = false,
                                authUid = "",
                                authEmail = "",
                                authPhotoUrl = "",
                                userProfile = null,
                                bannerMessage = "Your cloud sign-in account has been deleted. All offline Personal Finance and Business records remain untouched on this device.",
                            )
                        }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "For security, please sign out and sign in with Google again before deleting your cloud account.",
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete cloud auth account", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Could not delete cloud account (${e.localizedMessage ?: e.javaClass.simpleName}). Your offline data is untouched.",
                    )
                }
            }
        }
    }

    suspend fun compressScreenshot(context: Context, uri: Uri): Result<CompressedProof> =
        ImageProofCompressor.compressFromUri(context, uri)

    fun submitPaymentRequest(
        plan: MembershipPlan,
        method: PaymentMethod,
        transactionRef: String,
        compressedProof: CompressedProof?,
        onSuccess: () -> Unit = {},
    ) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val profile = _uiState.value.userProfile
        if (profile == null) {
            _uiState.update { it.copy(errorMessage = "Please sign in and wait for your User ID to load.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.submitPaymentRequest(profile, plan, method, transactionRef, compressedProof).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            bannerMessage = "Payment request submitted! Waiting for Admin verification.",
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun loadProofScreenshot(requestId: String) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingProof = true, proofImageBase64 = null) }
            repo.loadPaymentProof(requestId).fold(
                onSuccess = { b64 ->
                    _uiState.update { it.copy(isLoadingProof = false, proofImageBase64 = b64) }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isLoadingProof = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun clearProofScreenshot() {
        _uiState.update { it.copy(proofImageBase64 = null, isLoadingProof = false) }
    }

    fun approveRequest(request: PaymentRequest) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val plan = _uiState.value.plans.firstOrNull { it.planId == request.planId }
        val durationDays = plan?.durationDays ?: when {
            request.planId.contains("year", ignoreCase = true) -> 365L
            request.planId.contains("life", ignoreCase = true) -> 0L
            else -> 30L
        }
        val lifetime = plan?.lifetime ?: request.planId.contains("life", ignoreCase = true)
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.approvePaymentRequest(request, durationDays, lifetime).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            bannerMessage = "Approved ${request.batvioUserId} for ${request.planName}.",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun rejectRequest(request: PaymentRequest, reason: String) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.rejectPaymentRequest(request, reason).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Request rejected.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun adminGrantPremium(
        user: MembershipUser,
        planName: String,
        planId: String,
        days: Long,
        lifetime: Boolean,
        reason: String = "",
        source: SubscriptionSource = SubscriptionSource.ADMIN_ACTIVATED,
    ) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val existingExpiry = user.expiryAt?.toDate()?.time ?: 0L
        val newExpiry = MembershipEntitlements.computeNewExpiryMillis(existingExpiry, days, lifetime)
        val note = reason.trim().ifBlank {
            if (lifetime) "Granted Lifetime Premium manually." else "Activated/extended for $days days."
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.adminUpdateUserMembership(
                targetUser = user,
                actionLabel = when {
                    source == SubscriptionSource.COMPLIMENTARY -> "GRANT_COMPLIMENTARY"
                    lifetime -> "GRANT_LIFETIME"
                    else -> "MANUAL_ACTIVATE"
                },
                newStatus = MembershipStatus.PREMIUM,
                planId = planId,
                planName = planName,
                lifetime = lifetime,
                suspended = false,
                expiryMillis = newExpiry,
                note = note,
                source = source,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Updated ${user.batvioUserId} to $planName.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun adminGrantComplimentary(user: MembershipUser, days: Long, lifetime: Boolean, reason: String) {
        adminGrantPremium(
            user = user,
            planName = if (lifetime) "Complimentary Lifetime" else "Complimentary ($days d)",
            planId = if (lifetime) "lifetime_comp" else "comp_${days}d",
            days = days,
            lifetime = lifetime,
            reason = reason.ifBlank { "Complimentary access granted by Admin." },
            source = SubscriptionSource.COMPLIMENTARY,
        )
    }

    fun adminSetExpiryDate(user: MembershipUser, expiryMillis: Long, reason: String) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val isFuture = expiryMillis > System.currentTimeMillis()
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.adminUpdateUserMembership(
                targetUser = user,
                actionLabel = "CHANGE_EXPIRY_DATE",
                newStatus = if (isFuture) MembershipStatus.PREMIUM else MembershipStatus.EXPIRED,
                planId = user.planId.ifBlank { "custom" },
                planName = user.planName.ifBlank { "Custom Premium" },
                lifetime = false,
                suspended = user.suspended,
                expiryMillis = expiryMillis,
                note = reason.ifBlank { "Updated subscription expiration date." },
                source = SubscriptionSource.ADMIN_ACTIVATED,
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Updated expiration date for ${user.batvioUserId}.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun adminSetFree(user: MembershipUser, reason: String) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.adminUpdateUserMembership(
                targetUser = user,
                actionLabel = "REVOKE_TO_FREE",
                newStatus = MembershipStatus.FREE,
                planId = "",
                planName = "",
                lifetime = false,
                suspended = false,
                expiryMillis = null,
                note = reason.ifBlank { "Reverted to Free plan by Admin." },
            ).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "${user.batvioUserId} reverted to Free.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun adminSetSuspended(user: MembershipUser, suspend: Boolean, reason: String) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val restored = MembershipAccessHelpers.resolveMembershipAfterUnsuspend(user, System.currentTimeMillis())
        val targetStatus = if (suspend) MembershipStatus.SUSPENDED else restored.status
        val targetPlanId = if (suspend) user.planId else restored.planId
        val targetPlanName = if (suspend) user.planName else restored.planName
        val targetLifetime = if (suspend) user.lifetime else restored.lifetime
        val targetExpiryMillis = if (suspend) user.expiryAt?.toDate()?.time else restored.expiryMillis
        val cleanReason = reason.trim().ifBlank {
            if (suspend) "Suspended by Admin." else "Suspension lifted by Admin."
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.adminUpdateUserMembership(
                targetUser = user,
                actionLabel = if (suspend) "SUSPEND_ACCOUNT" else "UNSUSPEND_ACCOUNT",
                newStatus = targetStatus,
                planId = targetPlanId,
                planName = targetPlanName,
                lifetime = targetLifetime,
                suspended = suspend,
                expiryMillis = targetExpiryMillis,
                note = cleanReason,
                source = if (suspend) user.sourceEnum else restored.source,
                suspendReason = if (suspend) cleanReason else "",
                clearScheduledSuspend = !suspend,
            ).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            bannerMessage = if (suspend) {
                                "${user.batvioUserId} suspended."
                            } else {
                                "${user.batvioUserId} reactivated (${targetStatus.label})."
                            },
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun adminEnforceDueSuspensions() {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val now = System.currentTimeMillis()
        val dueUsers = _uiState.value.allUsers.filter { MembershipEntitlements.isScheduledSuspendDue(it, now) }
        if (dueUsers.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "No due scheduled suspensions found.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            var enforced = 0
            var failed = 0
            for (user in dueUsers) {
                val note = user.suspendReason.trim().ifBlank { "Scheduled suspension date reached (auto-enforced)." }
                val res = repo.adminUpdateUserMembership(
                    targetUser = user,
                    actionLabel = "AUTO_SUSPEND_SCHEDULED",
                    newStatus = MembershipStatus.SUSPENDED,
                    planId = user.planId,
                    planName = user.planName,
                    lifetime = user.lifetime,
                    suspended = true,
                    expiryMillis = user.expiryAt?.toDate()?.time,
                    note = note,
                    source = user.sourceEnum,
                    suspendReason = note,
                    clearScheduledSuspend = true,
                )
                if (res.isSuccess) enforced++ else failed++
            }
            _uiState.update {
                it.copy(
                    isBusy = false,
                    bannerMessage = if (failed == 0) {
                        "Enforced $enforced due scheduled suspension(s)."
                    } else {
                        "Enforced $enforced suspension(s), $failed failed."
                    },
                )
            }
        }
    }

    /**
     * Full admin customization for any user (after Lifetime, Monthly, Yearly, Trial, or Free).
     * Allows changing plan type, exact expiry date, scheduled suspend date, immediate suspend/reactivate,
     * and preserving plan details across suspensions.
     */
    fun adminCustomizeUserAccess(
        user: MembershipUser,
        newStatus: MembershipStatus,
        planId: String,
        planName: String,
        lifetime: Boolean,
        expiryMillis: Long?,
        suspended: Boolean,
        scheduledSuspendAtMillis: Long?,
        clearScheduledSuspend: Boolean,
        reason: String,
        source: SubscriptionSource = SubscriptionSource.ADMIN_ACTIVATED,
    ) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        val cleanReason = reason.trim().ifBlank { "Admin updated access to $planName." }
        val resolvedStatus = when {
            suspended -> MembershipStatus.SUSPENDED
            !lifetime && newStatus == MembershipStatus.PREMIUM && expiryMillis != null && expiryMillis <= System.currentTimeMillis() -> MembershipStatus.EXPIRED
            else -> newStatus
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.adminUpdateUserMembership(
                targetUser = user,
                actionLabel = "CUSTOMIZE_ACCESS",
                newStatus = resolvedStatus,
                planId = planId,
                planName = planName,
                lifetime = lifetime,
                suspended = suspended,
                expiryMillis = if (lifetime) null else expiryMillis,
                note = cleanReason,
                source = source,
                suspendReason = if (suspended || scheduledSuspendAtMillis != null) cleanReason else "",
                scheduledSuspendAtMillis = scheduledSuspendAtMillis,
                clearScheduledSuspend = clearScheduledSuspend,
            ).fold(
                onSuccess = {
                    val scheduleMsg = if (scheduledSuspendAtMillis != null) " • Scheduled suspend saved" else ""
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            bannerMessage = "Updated ${user.batvioUserId}: $planName (${resolvedStatus.label})$scheduleMsg",
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    object MembershipAccessHelpers {
        data class RestoredAccessState(
            val status: MembershipStatus,
            val planId: String,
            val planName: String,
            val lifetime: Boolean,
            val expiryMillis: Long?,
            val source: SubscriptionSource,
        )

        /**
         * Resolves the user's true plan when lifting a suspension so Lifetime, Monthly, Yearly,
         * and active Trial users are NOT accidentally wiped back to FREE.
         */
        fun resolveMembershipAfterUnsuspend(
            user: MembershipUser,
            nowMillis: Long,
        ): RestoredAccessState {
            val premiumExpiry = user.expiryAt?.toDate()?.time
            val trialExpiry = user.trialExpiryAt?.toDate()?.time
            val hasPaidPlanHistory = user.lifetime ||
                (premiumExpiry != null && premiumExpiry > 0L) ||
                user.planId.equals("monthly", ignoreCase = true) ||
                user.planId.equals("yearly", ignoreCase = true) ||
                user.planId.equals("lifetime", ignoreCase = true) ||
                user.planId.startsWith("comp", ignoreCase = true) ||
                user.planId.equals("custom", ignoreCase = true) ||
                user.planName.contains("Premium", ignoreCase = true) ||
                user.planName.contains("Lifetime", ignoreCase = true)

            return when {
                user.lifetime -> RestoredAccessState(
                    status = MembershipStatus.PREMIUM,
                    planId = user.planId.ifBlank { "lifetime" },
                    planName = user.planName.ifBlank { "Lifetime Premium" },
                    lifetime = true,
                    expiryMillis = null,
                    source = if (user.sourceEnum == SubscriptionSource.FREE) SubscriptionSource.ADMIN_ACTIVATED else user.sourceEnum,
                )
                premiumExpiry != null && premiumExpiry > nowMillis -> RestoredAccessState(
                    status = MembershipStatus.PREMIUM,
                    planId = user.planId.ifBlank { "custom" },
                    planName = user.planName.ifBlank { "Custom Premium" },
                    lifetime = false,
                    expiryMillis = premiumExpiry,
                    source = if (user.sourceEnum == SubscriptionSource.FREE) SubscriptionSource.ADMIN_ACTIVATED else user.sourceEnum,
                )
                hasPaidPlanHistory && premiumExpiry != null && premiumExpiry <= nowMillis -> RestoredAccessState(
                    status = MembershipStatus.EXPIRED,
                    planId = user.planId,
                    planName = user.planName,
                    lifetime = false,
                    expiryMillis = premiumExpiry,
                    source = user.sourceEnum,
                )
                trialExpiry != null && trialExpiry > nowMillis -> RestoredAccessState(
                    status = MembershipStatus.TRIAL,
                    planId = "",
                    planName = user.planName.ifBlank { "Free Trial" },
                    lifetime = false,
                    expiryMillis = null,
                    source = SubscriptionSource.TRIAL,
                )
                trialExpiry != null && trialExpiry <= nowMillis -> RestoredAccessState(
                    status = MembershipStatus.EXPIRED,
                    planId = "",
                    planName = user.planName.ifBlank { "Free Trial" },
                    lifetime = false,
                    expiryMillis = null,
                    source = SubscriptionSource.TRIAL,
                )
                else -> RestoredAccessState(
                    status = MembershipStatus.FREE,
                    planId = "",
                    planName = "",
                    lifetime = false,
                    expiryMillis = null,
                    source = SubscriptionSource.FREE,
                )
            }
        }
    }

    fun savePlan(plan: MembershipPlan) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.savePlan(plan).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Saved ${plan.name}.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun seedDefaultPlans() {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.seedDefaultPlansIfEmpty().fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Default plans ready for editing.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun savePaymentSettings(settings: PaymentSettings) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.savePaymentSettings(settings).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "Payment settings updated.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    fun loadUserActivity(uid: String) {
        val repo = repository ?: return
        selectedUserActivityJob?.cancel()
        selectedUserActivityJob = viewModelScope.launch {
            repo.observeUserActivity(uid)
                .catch { handleStreamError("observeUserActivity", it, isAdminStream = true) }
                .collect { items ->
                    _uiState.update { it.copy(selectedUserActivity = items) }
                }
        }
    }

    fun clearSelectedUserActivity() {
        selectedUserActivityJob?.cancel()
        selectedUserActivityJob = null
        _uiState.update { it.copy(selectedUserActivity = emptyList()) }
    }

    fun loadUserHistory(uid: String) {
        val repo = repository ?: return
        selectedUserHistoryJob?.cancel()
        selectedUserHistoryJob = viewModelScope.launch {
            repo.observeUserHistory(uid)
                .catch { handleStreamError("observeUserHistory", it, isAdminStream = true) }
                .collect { items ->
                    _uiState.update { it.copy(selectedUserHistory = items) }
                }
        }
    }

    fun clearSelectedUserHistory() {
        selectedUserHistoryJob?.cancel()
        selectedUserHistoryJob = null
        _uiState.update { it.copy(selectedUserHistory = emptyList()) }
    }

    fun markNotificationRead(notifId: String) {
        val repo = repository ?: return
        viewModelScope.launch {
            repo.markNotificationRead(notifId)
        }
    }

    fun saveAppSettings(config: AppSettingsConfig) {
        val repo = repository ?: run {
            _uiState.update { it.copy(errorMessage = CLOUD_UNAVAILABLE_MESSAGE) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            repo.saveAppSettings(config).fold(
                onSuccess = {
                    _uiState.update { it.copy(isBusy = false, bannerMessage = "App subscription settings saved.") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isBusy = false, errorMessage = friendlyMembershipError(err)) }
                }
            )
        }
    }

    /**
     * Records strictly privacy-safe event type counts only.
     * NEVER sends amounts, descriptions, receipts, or Assistant conversation contents.
     */
    fun recordUsageEvent(eventType: String) {
        val repo = repository ?: return
        if (!_uiState.value.isSignedIn || !checkIsOnline()) return
        viewModelScope.launch {
            runCatching { repo.recordUsageEvent(eventType) }
        }
    }

    fun dismissDailyTrialPopup() {
        val today = currentDayKey()
        _uiState.update { it.copy(shouldShowDailyTrialPopup = false) }
        viewModelScope.launch {
            prefsStore.markTrialPopupShownToday(today)
        }
    }

    fun clearBanner() = _uiState.update { it.copy(bannerMessage = null) }
    fun clearError() = _uiState.update { it.copy(errorMessage = null) }

    private fun currentDayKey(): String {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return fmt.format(java.util.Date())
    }

    private fun maybeNotifyExpiry(
        snapshot: CachedMembershipSnapshot,
        entitlement: EffectiveMembershipResult,
    ) {
        val latestReq = _uiState.value.ownRequests.firstOrNull()
        val specs = SubscriptionManager.buildDueNotificationSpecs(
            snapshot = snapshot,
            entitlement = entitlement,
            latestRequestId = latestReq?.docId.orEmpty(),
            latestRequestStatus = latestReq?.status ?: snapshot.latestRequestStatus,
        )
        if (specs.isEmpty()) return

        val uid = activeUid
        val repo = repository
        if (uid != null && repo != null && checkIsOnline()) {
            viewModelScope.launch {
                specs.forEach { spec ->
                    runCatching { repo.saveInAppNotificationIfAbsent(uid, spec) }
                }
            }
        }

        val primary = specs.first()
        if (snapshot.lastExpiryNotifiedKey == primary.dedupeKey) return
        if (!LocalNotificationHelper.hasPermission(appContext)) return
        viewModelScope.launch {
            prefsStore.markExpiryNotified(primary.dedupeKey)
            LocalNotificationHelper.showReminder(appContext, primary.notificationId, primary.title, primary.body)
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (authListenerAttached) {
            auth?.removeAuthStateListener(authListener)
            authListenerAttached = false
        }
        stopAllListeners()
    }

    private data class FirebaseInitResult(
        val auth: FirebaseAuth? = null,
        val repository: MembershipRepository? = null,
        val errorMessage: String? = null,
    )

    companion object {
        private const val TAG = "MembershipVM"
        private const val CLOUD_UNAVAILABLE_MESSAGE =
            "Membership cloud service is unavailable right now. Your offline finance data remains completely safe."
        private const val MISSING_CONFIG_MESSAGE =
            "Google Sign-In is disabled in this APK because google-services.json was not included in the build. Install the Firebase-configured APK (or add GOOGLE_SERVICES_JSON_BASE64 in GitHub Secrets) to access the Admin Panel. Your offline finance data remains completely safe."

        private fun hasGoogleAppIdResource(context: Context): Boolean {
            val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
            return resId != 0 && runCatching { context.getString(resId).isNotBlank() }.getOrDefault(false)
        }

        private fun initFirebaseServices(context: Context, allowAutoInit: Boolean): FirebaseInitResult {
            val existingApp = try {
                FirebaseApp.getApps(context).firstOrNull()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to inspect initialized FirebaseApps", t)
                null
            }
            val firebaseApp = existingApp ?: if (allowAutoInit && hasGoogleAppIdResource(context)) {
                try {
                    FirebaseApp.initializeApp(context)
                } catch (t: Throwable) {
                    Log.e(TAG, "FirebaseApp.initializeApp failed", t)
                    return FirebaseInitResult(
                        errorMessage = "Could not start Firebase Sign-In (${t.localizedMessage ?: t.javaClass.simpleName})."
                    )
                }
            } else {
                val msg = if (!hasGoogleAppIdResource(context)) MISSING_CONFIG_MESSAGE else CLOUD_UNAVAILABLE_MESSAGE
                return FirebaseInitResult(errorMessage = msg)
            }

            if (firebaseApp == null) {
                val msg = if (!hasGoogleAppIdResource(context)) MISSING_CONFIG_MESSAGE else CLOUD_UNAVAILABLE_MESSAGE
                return FirebaseInitResult(errorMessage = msg)
            }

            val firebaseAuth = try {
                FirebaseAuth.getInstance(firebaseApp)
            } catch (t: Throwable) {
                Log.e(TAG, "FirebaseAuth.getInstance failed", t)
                return FirebaseInitResult(
                    errorMessage = "Could not initialize Google Sign-In (${t.localizedMessage ?: t.javaClass.simpleName})."
                )
            }

            val repository = try {
                val databaseId = context.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(firebaseApp, databaseId)
                MembershipRepository(db = db, auth = firebaseAuth, databaseId = databaseId)
            } catch (t: Throwable) {
                Log.e(TAG, "FirebaseFirestore.getInstance failed", t)
                return FirebaseInitResult(
                    errorMessage = "Could not connect to Membership database (${t.localizedMessage ?: t.javaClass.simpleName})."
                )
            }

            return FirebaseInitResult(auth = firebaseAuth, repository = repository)
        }

        fun factory(): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val context = app.applicationContext
                val result = initFirebaseServices(context = context, allowAutoInit = false)
                MembershipViewModel(
                    repository = result.repository,
                    prefsStore = MembershipPrefsStore(context),
                    appContext = context,
                    auth = result.auth,
                ).apply {
                    lastCloudInitError = result.errorMessage
                }
            }
        }
    }
}
