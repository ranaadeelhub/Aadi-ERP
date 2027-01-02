package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.assistant.configureAppCheck
import com.example.business.db.BusinessProfileEntity
import com.example.business.ui.BusinessViewModel
import com.example.business.ui.screens.BusinessShell
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.AppSection
import com.example.ui.theme.ProfileAppearanceKeys
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.util.AndroidAppSoundController
import com.example.util.AppSoundEffect
import com.example.util.LocalAppSound
import com.example.i18n.UrduStrings
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipViewModel
import com.example.membership.ui.AdminPanelScreen
import com.example.membership.ui.DailyTrialPopupDialog
import com.example.membership.ui.MandatoryGoogleAuthScreen
import com.example.membership.ui.MyMembershipScreen
import com.example.membership.ui.PlanExpiredLockDialog
import com.example.membership.ui.ReadOnlyPlanExpiredBanner
import com.example.membership.ui.UpgradePremiumScreen
import com.example.ui.BudgetAlertLevel
import com.example.ui.FinanceUiState
import com.example.ui.FinanceViewModel
import com.example.ui.components.AadiGlassBackground
import com.example.ui.components.CategoryManagerDialog
import com.example.ui.components.GlassCard
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AppUpdateSheet
import com.example.ui.screens.AppearanceSettingsScreen
import com.example.ui.screens.CategoryLedgerScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LockScreen
import com.example.ui.screens.ModuleHostSheet
import com.example.ui.screens.ModuleSheetType
import com.example.ui.screens.MoneyMoveOutSheet
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ReportsTab
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartAssistantScreen
import com.example.ui.screens.TransactionEntrySheet
import com.example.ui.components.AddEntryActionSheet
import com.example.ui.screens.TransactionReceiptSheet
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.TrashFolderScreen
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.updater.UpdateNotificationHelper
import com.example.util.DateFormatUtil
import com.example.util.MoneyFormat

enum class AppTab {
    HOME, ANALYTICS, WALLET, SETTINGS
}

class MainActivity : FragmentActivity() {
    private val pendingUpdateIntentTrigger = mutableStateOf<Pair<Boolean, Boolean>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: FinanceViewModel = viewModel()
            val trigger = pendingUpdateIntentTrigger.value
            LaunchedEffect(trigger) {
                trigger?.let { (openSheet, startNow) ->
                    if (openSheet) {
                        viewModel.openUpdateSheet(startDownloadImmediately = startNow)
                    }
                    pendingUpdateIntentTrigger.value = null
                }
            }
            FamilyFinanceApp(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val openSheet = intent.getBooleanExtra(UpdateNotificationHelper.EXTRA_OPEN_UPDATE_SHEET, false)
        val startNow = intent.getBooleanExtra(UpdateNotificationHelper.EXTRA_START_UPDATE_NOW, false)
        if (openSheet) {
            pendingUpdateIntentTrigger.value = openSheet to startNow
            intent.removeExtra(UpdateNotificationHelper.EXTRA_OPEN_UPDATE_SHEET)
            intent.removeExtra(UpdateNotificationHelper.EXTRA_START_UPDATE_NOW)
        }
    }
}

@Composable
fun FamilyFinanceApp(
    viewModel: FinanceViewModel = viewModel(),
    businessViewModel: BusinessViewModel = viewModel(),
    membershipViewModel: MembershipViewModel = viewModel(factory = MembershipViewModel.factory()),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bizState by businessViewModel.uiState.collectAsStateWithLifecycle()
    val membershipState by membershipViewModel.uiState.collectAsStateWithLifecycle()
    val isUrdu = state.prefs.language.isUrdu
    val strings = if (isUrdu) UrduStrings else EnglishStrings
    val layoutDir = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
    val lifecycleOwner = LocalLifecycleOwner.current

    // Personal Finance is ALWAYS the default landing page whenever the app starts.
    var activeSection by remember { mutableStateOf(AppSection.PERSONAL) }

    // Part 2 requirement: Business Module automatically inherits the main Personal Profile
    // theme, colors, typography, and appearance settings.
    val activeAppearance = state.prefs.appearanceFor(ProfileAppearanceKeys.PERSONAL)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val appContext = LocalContext.current
    val appSoundController = remember(appContext, state.prefs.soundEnabled, state.prefs.selectedSoundId) {
        AndroidAppSoundController(
            context = appContext,
            enabled = state.prefs.soundEnabled,
            selectedSound = AppSoundEffect.fromId(state.prefs.selectedSoundId),
        )
    }

    val interactionStyle = remember(state.prefs.animationStyleId, state.prefs.buttonDesignStyleId) {
        com.example.ui.theme.InteractionStyleState(
            animationStyle = com.example.ui.theme.ButtonAnimationStyle.fromId(state.prefs.animationStyleId),
            buttonDesignStyle = com.example.ui.theme.ButtonDesignStyle.fromId(state.prefs.buttonDesignStyleId),
        )
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDir,
        LocalAppSound provides appSoundController,
        com.example.ui.theme.LocalInteractionStyle provides interactionStyle,
    ) {
        FamilyFinanceTheme(
            themeMode = activeAppearance.themeMode,
            isUrdu = isUrdu,
            themePreset = activeAppearance.themePreset,
            customTheme = activeAppearance.activeCustomTheme,
            profileAppearance = activeAppearance,
            dashboardAccent = state.prefs.dashboardColorAccent,
            dashboardCustomHex = state.prefs.dashboardCustomHex,
        ) {
            AadiGlassBackground {
                if (!state.isReady) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    return@AadiGlassBackground
                }

                val rootContext = LocalContext.current
                LaunchedEffect(Unit) {
                    membershipViewModel.attemptSilentSignInIfNeeded(rootContext)
                }

                var showPlanExpiredDialogGlobal by remember { mutableStateOf(false) }

                if (!state.prefs.onboardingCompleted) {
                    OnboardingScreen(
                        currentLanguage = state.prefs.language,
                        onLanguageChange = viewModel::setLanguage,
                        onComplete = viewModel::completeOnboarding,
                        isGoogleSignedIn = membershipState.isSignedIn,
                        googleAccountEmail = membershipState.authEmail,
                        isAuthLoading = membershipState.isLoading,
                        authErrorMessage = membershipState.errorMessage,
                        trialDurationDays = membershipState.appSettings.trialDurationDays,
                        onContinueWithGoogle = { membershipViewModel.signInWithGoogle(rootContext) },
                    )
                    return@AadiGlassBackground
                }

                // Mandatory Google Sign-In gate: no Skip or offline bypass into the app.
                if (!membershipState.isSignedIn) {
                    MandatoryGoogleAuthScreen(
                        isUrdu = isUrdu,
                        trialDurationDays = membershipState.appSettings.trialDurationDays,
                        isLoading = membershipState.isLoading,
                        errorMessage = membershipState.errorMessage,
                        onSignInWithGoogle = { membershipViewModel.signInWithGoogle(rootContext) },
                    )
                    return@AadiGlassBackground
                }

                if (!state.isUnlocked && state.prefs.isPinEnabled) {
                    LockScreen(
                        biometricEnabled = state.prefs.biometricEnabled,
                        onVerifyPin = viewModel::verifyAndUnlockPin,
                        onBiometricSuccess = viewModel::unlockWithBiometricSuccess,
                        recoveryQuestion = state.prefs.pinRecoveryQuestion,
                        hasPinRecovery = state.prefs.hasPinRecovery,
                        onRecoverWithAnswer = viewModel::recoverAndResetPin,
                        isUrdu = isUrdu,
                    )
                    return@AadiGlassBackground
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    AnimatedContent(
                        targetState = activeSection to bizState.activeBusinessId,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                        },
                        label = "profile_switch_transition"
                    ) { (section, _) ->
                        when (section) {
                            AppSection.PERSONAL -> MainShell(
                                state = state,
                                viewModel = viewModel,
                                membershipViewModel = membershipViewModel,
                                businessViewModel = businessViewModel,
                                businessProfiles = bizState.profiles,
                                onSwitchToBusiness = { bizId ->
                                    businessViewModel.switchBusinessProfile(bizId)
                                    activeSection = AppSection.BUSINESS
                                },
                                onCreateBusinessProfile = { name ->
                                    val canAdd = MembershipEntitlements.canCreateAdditionalBusinessProfile(
                                        existingProfileCount = bizState.profiles.size,
                                        entitlement = membershipState.entitlement,
                                    )
                                    if (!canAdd) {
                                        viewModel.showMessage(
                                            "Free plan supports up to 2 Business profiles. Open Settings → My Membership to upgrade for unlimited profiles."
                                        )
                                    } else {
                                        businessViewModel.createBusinessProfile(name) {
                                            activeSection = AppSection.BUSINESS
                                        }
                                    }
                                }
                            )
                            AppSection.BUSINESS -> BusinessShell(
                                viewModel = businessViewModel,
                                onBackToPersonal = { activeSection = AppSection.PERSONAL },
                                onSwitchBusinessProfile = { bizId ->
                                    businessViewModel.switchBusinessProfile(bizId)
                                },
                                onCreateBusinessProfile = { name ->
                                    val canAdd = MembershipEntitlements.canCreateAdditionalBusinessProfile(
                                        existingProfileCount = bizState.profiles.size,
                                        entitlement = membershipState.entitlement,
                                    )
                                    if (!canAdd) {
                                        viewModel.showMessage(
                                            "Free plan supports up to 2 Business profiles. Return to Personal → Settings → My Membership to upgrade."
                                        )
                                    } else {
                                        businessViewModel.createBusinessProfile(name)
                                    }
                                },
                                onApplyAppIcon = viewModel::applyAppIcon,
                                isNewEntryLocked = membershipState.isNewEntryLocked,
                                paidPlansComingSoon = membershipState.appSettings.paidPlansComingSoon,
                                onShowPlanLocked = { showPlanExpiredDialogGlobal = true },
                            )
                        }
                    }

                    // Once-per-day Free Trial popup ("Trial Active • Paid Plan Coming Soon")
                    if (membershipState.shouldShowDailyTrialPopup) {
                        DailyTrialPopupDialog(
                            isUrdu = isUrdu,
                            remainingDays = membershipState.entitlement.remainingDays,
                            paidPlansComingSoon = membershipState.appSettings.paidPlansComingSoon,
                            paidPlanDurationDays = membershipState.appSettings.paidPlanDurationDays,
                            onDismiss = membershipViewModel::dismissDailyTrialPopup,
                        )
                    }

                    if (showPlanExpiredDialogGlobal) {
                        PlanExpiredLockDialog(
                            isUrdu = isUrdu,
                            paidPlansComingSoon = membershipState.appSettings.paidPlansComingSoon,
                            paidPlanDurationDays = membershipState.appSettings.paidPlanDurationDays,
                            onOpenMembership = {
                                showPlanExpiredDialogGlobal = false
                                activeSection = AppSection.PERSONAL
                            },
                            onDismiss = { showPlanExpiredDialogGlobal = false },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainShell(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    membershipViewModel: MembershipViewModel,
    businessViewModel: BusinessViewModel,
    businessProfiles: List<BusinessProfileEntity> = emptyList(),
    onSwitchToBusiness: (Long) -> Unit = {},
    onCreateBusinessProfile: (String) -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val glassStr = strings.redesign.glass
    val context = LocalContext.current
    val bizState by businessViewModel.uiState.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val isAssistantProcessing by viewModel.isAssistantProcessing.collectAsStateWithLifecycle()
    val useCloudAi by viewModel.useCloudAi.collectAsStateWithLifecycle()
    val assistantError by viewModel.assistantError.collectAsStateWithLifecycle()
    val membershipState by membershipViewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showTransactionsScreen by remember { mutableStateOf(false) }
    var transactionsInitialFilterType by remember { mutableStateOf<TransactionType?>(null) }
    var showAppearanceScreen by remember { mutableStateOf(false) }
    var openAppearanceOnLedger by remember { mutableStateOf(false) }
    var activeCategoryLedger by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCategoryManagerFromLedger by remember { mutableStateOf(false) }
    var showAssistantScreen by remember { mutableStateOf(false) }
    var showMembershipScreen by remember { mutableStateOf(false) }
    var showUpgradeScreen by remember { mutableStateOf(false) }
    var showAdminScreen by remember { mutableStateOf(false) }
    var showTrashScreen by remember { mutableStateOf(false) }
    var initialReportsTab by remember { mutableStateOf(ReportsTab.OVERVIEW) }
    var showAddActionSheet by remember { mutableStateOf(false) }
    var showEntrySheet by remember { mutableStateOf(false) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var initialCategoryIdForEntry by remember { mutableStateOf<Long?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var activeModuleSheet by remember { mutableStateOf<ModuleSheetType?>(null) }
    var showReceiptForTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showMoneyMoveOutSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val isSubScreenOpen = showTransactionsScreen || showAppearanceScreen || showAssistantScreen ||
        activeCategoryLedger != null || showMembershipScreen || showUpgradeScreen || showAdminScreen ||
        showTrashScreen

    if (showTrashScreen) {
        BackHandler { showTrashScreen = false }
    } else if (showUpgradeScreen) {
        BackHandler { showUpgradeScreen = false }
    } else if (showAdminScreen) {
        BackHandler { showAdminScreen = false }
    } else if (showMembershipScreen) {
        BackHandler { showMembershipScreen = false }
    } else if (showAppearanceScreen) {
        BackHandler {
            showAppearanceScreen = false
            openAppearanceOnLedger = false
        }
    } else if (activeCategoryLedger != null) {
        BackHandler { activeCategoryLedger = null }
    } else if (showAssistantScreen) {
        BackHandler { showAssistantScreen = false }
    } else if (showTransactionsScreen) {
        BackHandler { showTransactionsScreen = false }
    } else if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val navItems = listOf(
        NavDest(AppTab.HOME, strings.navHome, Icons.Filled.Home, Icons.Outlined.Home),
        NavDest(AppTab.ANALYTICS, glassStr.analyticsTitle, Icons.Filled.BarChart, Icons.Outlined.BarChart),
        NavDest(AppTab.WALLET, glassStr.walletTitle, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        NavDest(AppTab.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings),
    )

    var showPlanExpiredDialog by remember { mutableStateOf(false) }
    val isNewEntryLocked = membershipState.isNewEntryLocked
    val guardNewEntry: (() -> Unit) -> Unit = { action ->
        if (isNewEntryLocked) showPlanExpiredDialog = true else action()
    }

    val openAddEntry = {
        guardNewEntry {
            if (state.accounts.any { !it.isArchived }) {
                showAddActionSheet = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding().padding(bottom = 84.dp)
                )
            },
            floatingActionButton = {
                if (useRail && !isSubScreenOpen && currentTab != AppTab.SETTINGS && state.accounts.any { !it.isArchived }) {
                    FloatingActionButton(
                        onClick = openAddEntry,
                        containerColor = LocalFinanceColors.current.buttonColor,
                        contentColor = Color.White,
                        shape = CircleShape,
                        modifier = Modifier.testTag("fab_add_transaction")
                    ) {
                        Icon(
                            imageVector = if (isNewEntryLocked) Icons.Filled.Lock else Icons.Filled.Add,
                            contentDescription = strings.addTransaction
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && !isSubScreenOpen) {
                    FrostedBottomNavBar(
                        currentTab = currentTab,
                        items = navItems,
                        addContentDescription = strings.addTransaction,
                        isAddLocked = isNewEntryLocked,
                        onSelectTab = { tab ->
                            showTransactionsScreen = false
                            showAppearanceScreen = false
                            openAppearanceOnLedger = false
                            activeCategoryLedger = null
                            showAssistantScreen = false
                            showMembershipScreen = false
                            showUpgradeScreen = false
                            showAdminScreen = false
                            if (tab == AppTab.ANALYTICS) initialReportsTab = ReportsTab.OVERVIEW
                            currentTab = tab
                        },
                        onAddClick = openAddEntry
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = LocalFinanceColors.current.navSurface
                    ) {
                        navItems.forEach { dest ->
                            val selected = !isSubScreenOpen && currentTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    showTransactionsScreen = false
                                    showAppearanceScreen = false
                                    openAppearanceOnLedger = false
                                    activeCategoryLedger = null
                                    showAssistantScreen = false
                                    showMembershipScreen = false
                                    showUpgradeScreen = false
                                    showAdminScreen = false
                                    if (dest.tab == AppTab.ANALYTICS) initialReportsTab = ReportsTab.OVERVIEW
                                    currentTab = dest.tab
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${dest.tab.name}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (isNewEntryLocked && !showMembershipScreen && !showUpgradeScreen && !showAdminScreen) {
                        ReadOnlyPlanExpiredBanner(
                            isUrdu = state.prefs.language.isUrdu,
                            paidPlansComingSoon = membershipState.appSettings.paidPlansComingSoon,
                            onViewPlan = { showMembershipScreen = true },
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (showUpgradeScreen) {
                        UpgradePremiumScreen(
                            state = membershipState,
                            onCompressScreenshot = membershipViewModel::compressScreenshot,
                            onSubmitRequest = { plan, method, ref, proof ->
                                membershipViewModel.submitPaymentRequest(plan, method, ref, proof) {
                                    showUpgradeScreen = false
                                }
                            },
                            onBack = { showUpgradeScreen = false },
                        )
                    } else if (showAdminScreen) {
                        AdminPanelScreen(
                            state = membershipState,
                            onApproveRequest = membershipViewModel::approveRequest,
                            onRejectRequest = membershipViewModel::rejectRequest,
                            onLoadProof = membershipViewModel::loadProofScreenshot,
                            onClearProof = membershipViewModel::clearProofScreenshot,
                            onGrantPremium = membershipViewModel::adminGrantPremium,
                            onGrantComplimentary = membershipViewModel::adminGrantComplimentary,
                            onSetExpiryDate = membershipViewModel::adminSetExpiryDate,
                            onSetFree = membershipViewModel::adminSetFree,
                            onSetSuspended = membershipViewModel::adminSetSuspended,
                            onCustomizeAccess = membershipViewModel::adminCustomizeUserAccess,
                            onLoadUserActivity = membershipViewModel::loadUserActivity,
                            onClearUserActivity = membershipViewModel::clearSelectedUserActivity,
                            onLoadUserHistory = membershipViewModel::loadUserHistory,
                            onClearUserHistory = membershipViewModel::clearSelectedUserHistory,
                            onRefreshAdmin = { membershipViewModel.verifyAdminAccessAndRefresh(showBanner = true) },
                            onEnforceDueSuspensions = membershipViewModel::adminEnforceDueSuspensions,
                            onSavePlan = membershipViewModel::savePlan,
                            onSeedPlans = membershipViewModel::seedDefaultPlans,
                            onSavePaymentSettings = membershipViewModel::savePaymentSettings,
                            onSaveAppSettings = membershipViewModel::saveAppSettings,
                            onDismissBanner = membershipViewModel::clearBanner,
                            onDismissError = membershipViewModel::clearError,
                            onBack = { showAdminScreen = false },
                        )
                    } else if (showMembershipScreen) {
                        MyMembershipScreen(
                            state = membershipState,
                            onSignInClick = { membershipViewModel.signInWithGoogle(context) },
                            onSignOutClick = { membershipViewModel.signOut(context) },
                            onRefreshClick = membershipViewModel::refreshConnectionAndSync,
                            onOpenUpgrade = { showUpgradeScreen = true },
                            onOpenAdminPanel = { showAdminScreen = true },
                            onVerifyAdmin = { membershipViewModel.verifyAdminAccessAndRefresh(showBanner = true) },
                            onMarkNotificationRead = membershipViewModel::markNotificationRead,
                            onDeleteAccountClick = { membershipViewModel.deleteCloudAccount(context) },
                            onDismissBanner = membershipViewModel::clearBanner,
                            onDismissError = membershipViewModel::clearError,
                            onBack = { showMembershipScreen = false },
                        )
                    } else if (showTrashScreen) {
                        TrashFolderScreen(
                            state = state,
                            bizState = bizState,
                            onRestoreTransaction = viewModel::restoreTransaction,
                            onPurgeTransaction = viewModel::purgeTransaction,
                            onRestoreMember = viewModel::restoreFamilyMember,
                            onPurgeMember = viewModel::purgeFamilyMember,
                            onRestoreBizSale = businessViewModel::restoreDeletedSale,
                            onPurgeBizSale = businessViewModel::purgeVoidedSale,
                            onRestoreBizPurchase = businessViewModel::restoreDeletedPurchase,
                            onPurgeBizPurchase = businessViewModel::purgeVoidedPurchase,
                            onRestoreBizLedger = businessViewModel::restoreVoidedLedgerEntry,
                            onPurgeBizLedger = businessViewModel::purgeVoidedLedgerEntry,
                            onEmptyAllTrash = {
                                viewModel.emptyPersonalTrash()
                                businessViewModel.emptyBusinessTrash()
                            },
                            onBack = { showTrashScreen = false },
                        )
                    } else if (showAppearanceScreen) {
                        val personalAppearance = state.prefs.appearanceFor(ProfileAppearanceKeys.PERSONAL)
                        AppearanceSettingsScreen(
                            prefs = state.prefs,
                            isUrdu = state.prefs.language.isUrdu,
                            onApplyThemeSelection = viewModel::setThemeSelection,
                            onSaveCustomTheme = viewModel::saveCustomTheme,
                            onDeleteCustomTheme = viewModel::deleteCustomTheme,
                            onSelectCustomTheme = viewModel::selectCustomTheme,
                            onApplyAppIcon = viewModel::applyAppIcon,
                            onBack = {
                                showAppearanceScreen = false
                                openAppearanceOnLedger = false
                            },
                            openLedgerTabInitially = openAppearanceOnLedger,
                            currencyCode = state.prefs.currencyCode,
                            onApplyLedgerDesign = viewModel::setLedgerDesign,
                            onResetLedgerDesign = viewModel::resetLedgerDesign,
                            profileTitle = if (state.prefs.language.isUrdu) "پرسنل فنانس" else "Personal Finance",
                            isBusinessProfile = false,
                            profileAppearance = personalAppearance,
                            onUpdateProfileAppearance = viewModel::updatePersonalAppearance,
                        )
                    } else if (activeCategoryLedger != null) {
                        CategoryLedgerScreen(
                            category = activeCategoryLedger!!,
                            state = state,
                            onOpenReceipt = { tx -> showReceiptForTx = tx },
                            onAddInCategory = { cat ->
                                guardNewEntry {
                                    editingTx = null
                                    initialTxType = if (cat.type == CategoryType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
                                    initialCategoryIdForEntry = cat.id
                                    showEntrySheet = true
                                }
                            },
                            onOpenLedgerDesign = {
                                activeCategoryLedger = null
                                openAppearanceOnLedger = true
                                showAppearanceScreen = true
                            },
                            onManageCategories = { showCategoryManagerFromLedger = true },
                            onBack = { activeCategoryLedger = null }
                        )
                    } else if (showAssistantScreen) {
                        SmartAssistantScreen(
                            messages = assistantMessages,
                            isUrdu = state.prefs.language.isUrdu,
                            onAskQuestion = viewModel::askSmartAssistant,
                            onClearConversation = viewModel::clearAssistantConversation,
                            onViewAllTransactions = {
                                showAssistantScreen = false
                                showTransactionsScreen = true
                            },
                            onBack = { showAssistantScreen = false },
                            isProcessing = isAssistantProcessing,
                            profileBadge = "Personal Finance",
                            isBusinessMode = false,
                            useCloudAi = useCloudAi,
                            onToggleCloudAi = viewModel::toggleCloudAiMode,
                            onAskGemini = viewModel::askGeminiCloud,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onConfirmAction = viewModel::confirmPendingAction,
                            onCancelAction = viewModel::cancelPendingAction,
                            errorMessage = assistantError,
                            onRetryLastQuery = viewModel::retryLastAssistantQuery,
                            onDismissError = viewModel::dismissAssistantError,
                        )
                    } else if (showTransactionsScreen) {
                        TransactionsScreen(
                            state = state,
                            initialFilterType = transactionsInitialFilterType,
                            onAddEntry = { type ->
                                guardNewEntry {
                                    editingTx = null
                                    initialCategoryIdForEntry = null
                                    initialTxType = type
                                    showEntrySheet = true
                                }
                            },
                            onEditTransaction = { tx ->
                                editingTx = tx
                                initialCategoryIdForEntry = null
                                showEntrySheet = true
                            },
                            onOpenReceipt = { tx -> showReceiptForTx = tx },
                            onRestoreTransaction = viewModel::restoreTransaction,
                            onBack = {
                                showTransactionsScreen = false
                                transactionsInitialFilterType = null
                            },
                            onMessage = viewModel::showMessage
                        )
                    } else {
                        val tabAnimStyle = com.example.ui.theme.ButtonAnimationStyle.fromId(state.prefs.animationStyleId)
                        AnimatedContent(
                            targetState = currentTab,
                            transitionSpec = {
                                when (tabAnimStyle) {
                                    com.example.ui.theme.ButtonAnimationStyle.NONE ->
                                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                    com.example.ui.theme.ButtonAnimationStyle.SMOOTH_SLIDE -> {
                                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                        (slideInHorizontally(tween(240)) { it / 6 * dir } + fadeIn(tween(220))) togetherWith
                                            (slideOutHorizontally(tween(180)) { -it / 8 * dir } + fadeOut(tween(160)))
                                    }
                                    com.example.ui.theme.ButtonAnimationStyle.SPRING_BOUNCE ->
                                        (scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.96f) + fadeIn(tween(180))) togetherWith
                                            fadeOut(tween(120))
                                    com.example.ui.theme.ButtonAnimationStyle.PULSE_GLOW ->
                                        (scaleIn(tween(220), initialScale = 0.97f) + fadeIn(tween(220))) togetherWith
                                            (scaleOut(tween(140), targetScale = 1.02f) + fadeOut(tween(140)))
                                    com.example.ui.theme.ButtonAnimationStyle.RIPPLE_POP ->
                                        (scaleIn(spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium), initialScale = 0.94f) + fadeIn(tween(150))) togetherWith
                                            fadeOut(tween(100))
                                }
                            },
                            label = "main_tab_transition",
                        ) { tab ->
                        when (tab) {
                            AppTab.HOME -> HomeDashboardScreen(
                                state = state,
                                onQuickAction = { type ->
                                    guardNewEntry {
                                        if (type == TransactionType.TRANSFER) {
                                            showMoneyMoveOutSheet = true
                                        } else {
                                            editingTx = null
                                            initialCategoryIdForEntry = null
                                            initialTxType = type
                                            showEntrySheet = true
                                        }
                                    }
                                },
                                onOpenAllTransactions = {
                                    transactionsInitialFilterType = null
                                    showTransactionsScreen = true
                                },
                                onOpenIncomeLedger = {
                                    transactionsInitialFilterType = TransactionType.INCOME
                                    showTransactionsScreen = true
                                },
                                onOpenExpenseLedger = {
                                    transactionsInitialFilterType = TransactionType.EXPENSE
                                    showTransactionsScreen = true
                                },
                                onOpenAccounts = { currentTab = AppTab.WALLET },
                                onEditTransaction = { tx ->
                                    editingTx = tx
                                    initialCategoryIdForEntry = null
                                    showEntrySheet = true
                                },
                                onOpenModule = { mod -> activeModuleSheet = mod },
                                onOpenUpdateSheet = { viewModel.openUpdateSheet(startDownloadImmediately = false) },
                                onUpdateNow = { viewModel.openUpdateSheet(startDownloadImmediately = true) },
                                onRemindLaterUpdate = viewModel::remindMeLater,
                                onToggleHideBalances = viewModel::setHideBalances,
                                onQuickCategoryExpense = { catId ->
                                    guardNewEntry {
                                        editingTx = null
                                        initialTxType = TransactionType.EXPENSE
                                        initialCategoryIdForEntry = catId
                                        showEntrySheet = true
                                    }
                                },
                                onOpenSavings = {
                                    initialReportsTab = ReportsTab.GOALS
                                    currentTab = AppTab.ANALYTICS
                                },
                                onOpenProfile = { activeModuleSheet = ModuleSheetType.FAMILY },
                                onOpenBudgets = {
                                    initialReportsTab = ReportsTab.BUDGETS
                                    currentTab = AppTab.ANALYTICS
                                },
                                onOpenNotifications = { showNotificationsSheet = true },
                                onOpenAssistant = { showAssistantScreen = true },
                                onOpenCategoryLedger = { cat -> activeCategoryLedger = cat },
                                onOpenReceipt = { tx -> showReceiptForTx = tx },
                                businessProfiles = businessProfiles,
                                onSwitchToBusiness = onSwitchToBusiness,
                                onCreateBusinessProfile = onCreateBusinessProfile,
                                onOpenAppearance = { showAppearanceScreen = true }
                            )

                            AppTab.ANALYTICS -> ReportsScreen(
                                state = state,
                                onSaveBudget = viewModel::saveBudget,
                                onDeleteBudget = viewModel::deleteBudget,
                                onAddGoal = viewModel::addSavingsGoal,
                                onContributeGoal = viewModel::contributeGoal,
                                onDeleteGoal = viewModel::deleteGoal,
                                onAddAssetLiability = viewModel::addAssetLiability,
                                onDeleteAssetLiability = viewModel::deleteAssetLiability,
                                initialTab = initialReportsTab,
                                onBack = { currentTab = AppTab.HOME },
                                onOpenTransactions = { showTransactionsScreen = true },
                                onUpdateGoal = viewModel::updateSavingsGoal,
                                onWithdrawGoal = viewModel::withdrawGoal,
                                onUpdateAssetLiability = viewModel::updateAssetLiability,
                                onOpenTransaction = { tx -> showReceiptForTx = tx },
                                onAddCustomCategory = viewModel::addCustomCategoryWithIcon,
                                onMessage = viewModel::showMessage
                            )

                            AppTab.WALLET -> AccountsScreen(
                                state = state,
                                onSaveAccount = viewModel::saveAccount,
                                onAddBalanceAdjustment = viewModel::addBalanceAdjustment,
                                onToggleArchive = viewModel::toggleArchiveAccount,
                                onEditTransaction = { tx ->
                                    editingTx = tx
                                    initialCategoryIdForEntry = null
                                    showEntrySheet = true
                                },
                                onOpenReceipt = { tx -> showReceiptForTx = tx },
                                onOpenMoveMoney = { showMoneyMoveOutSheet = true },
                                onSetLowBalanceLimit = viewModel::setAccountLowBalanceLimit,
                                onBack = null,
                                onMessage = viewModel::showMessage
                            )

                            AppTab.SETTINGS -> SettingsScreen(
                                state = state,
                                onLanguageChange = viewModel::setLanguage,
                                onThemeChange = viewModel::setThemeMode,
                                onCurrencyChange = viewModel::setCurrency,
                                onBusinessModeChange = viewModel::setShowBusinessAccounts,
                                onSetupPin = viewModel::setupPin,
                                onDisablePin = viewModel::disablePin,
                                onBiometricChange = viewModel::setBiometricEnabled,
                                onAutoLockChange = viewModel::setAutoLockImmediate,
                                onExportUri = viewModel::exportToUri,
                                onPrepareImportUri = viewModel::prepareImportFromUri,
                                onConfirmImport = viewModel::executePendingImport,
                                onDismissImport = viewModel::dismissPendingImport,
                                onCheckForUpdates = { viewModel.openUpdateSheet(startDownloadImmediately = false) },
                                onAutoUpdateCheckChange = viewModel::setAutoUpdateCheckEnabled,
                                onPrepareAutoImportUri = viewModel::prepareImportFromUriAuto,
                                onOpenAccounts = { currentTab = AppTab.WALLET },
                                onUpdateUserName = viewModel::setUserName,
                                onSetupPinWithRecovery = viewModel::setupPinWithRecovery,
                                onAutoBackupEnabledChange = viewModel::setAutoBackupEnabled,
                                onRunAutoBackupNow = viewModel::runAutoBackupNow,
                                onRestoreLatestAutoBackup = viewModel::restoreLatestAutoBackup,
                                onOpenAppearance = { showAppearanceScreen = true },
                                membershipUserId = membershipState.userProfile?.batvioUserId
                                    ?.takeIf { it.isNotBlank() }
                                    ?: membershipState.cachedSnapshot.batvioUserId,
                                membershipStatus = membershipState.entitlement.status,
                                membershipLifetime = membershipState.entitlement.isLifetime,
                                membershipRemainingDays = membershipState.entitlement.remainingDays,
                                isGoogleSignedIn = membershipState.isSignedIn,
                                googleAccountEmail = membershipState.authEmail.ifBlank { membershipState.cachedSnapshot.email },
                                onSignOutGoogle = { membershipViewModel.signOut(context) },
                                isAuthorizedAdmin = membershipState.isAdmin,
                                adminRole = membershipState.adminRole,
                                adminAccessStatus = membershipState.adminAccessStatus,
                                onVerifyAdmin = { membershipViewModel.verifyAdminAccessAndRefresh(showBanner = true) },
                                pendingAdminRequests = membershipState.analytics.pendingRequests,
                                onOpenMembership = { showMembershipScreen = true },
                                onOpenAdminPanel = { showAdminScreen = true },
                                onImportRecoveredJson = viewModel::importRecoveredJson,
                                onShowMessage = viewModel::showMessage,
                                onOpenTrashFolder = { showTrashScreen = true },
                                trashCount = remember(
                                    state.deletedTransactions,
                                    state.deletedMembers,
                                    bizState.voidedSales,
                                    bizState.voidedPurchases,
                                    bizState.voidedLedgerEntries,
                                ) {
                                    val saleIds = bizState.voidedSales.map { it.id }.toSet()
                                    val purIds = bizState.voidedPurchases.map { it.id }.toSet()
                                    val standaloneBiz = bizState.voidedLedgerEntries.count { e ->
                                        !(e.linkedSaleId != null && e.linkedSaleId in saleIds) &&
                                            !(e.linkedPurchaseId != null && e.linkedPurchaseId in purIds)
                                    }
                                    state.deletedTransactions.size + state.deletedMembers.size +
                                        bizState.voidedSales.size + bizState.voidedPurchases.size + standaloneBiz
                                },
                                onSoundEnabledChange = viewModel::setSoundEnabled,
                                onSelectedSoundChange = viewModel::setSelectedSoundId,
                                onDashboardColorAccentChange = viewModel::setDashboardColorAccent,
                                onResetDashboardColorAccent = viewModel::resetDashboardColorAccent,
                                onBalanceAlertsEnabledChange = viewModel::setBalanceAlertsEnabled,
                                onBudgetAlertsEnabledChange = viewModel::setBudgetAlertsEnabled,
                                onAnimationStyleChange = viewModel::setAnimationStyleId,
                                onButtonDesignStyleChange = viewModel::setButtonDesignStyleId,
                                onEditCategoryWithReason = viewModel::editCategoryWithReason,
                                onHideCategoryWithReason = viewModel::hideCategoryWithReason,
                                onRestoreHiddenCategory = viewModel::restoreHiddenCategory,
                                onRevertCategoryAudit = viewModel::revertCategoryAudit,
                            )
                        }
                        }
                    }
                    }
                }
            }
        }
    }

    if (showAddActionSheet) {
        AddEntryActionSheet(
            isUrdu = state.prefs.language.isUrdu,
            onSelectMoneyIn = {
                showAddActionSheet = false
                guardNewEntry {
                    editingTx = null
                    initialCategoryIdForEntry = null
                    initialTxType = TransactionType.INCOME
                    showEntrySheet = true
                }
            },
            onSelectMoneyOut = {
                showAddActionSheet = false
                guardNewEntry {
                    editingTx = null
                    initialCategoryIdForEntry = null
                    initialTxType = TransactionType.EXPENSE
                    showEntrySheet = true
                }
            },
            onSelectTransfer = {
                showAddActionSheet = false
                guardNewEntry {
                    showMoneyMoveOutSheet = true
                }
            },
            onDismiss = { showAddActionSheet = false },
        )
    }

    if (showNotificationsSheet) {
        NotificationsCenterSheet(
            state = state,
            onOpenUpdateSheet = {
                showNotificationsSheet = false
                viewModel.openUpdateSheet(startDownloadImmediately = false)
            },
            onOpenBills = {
                showNotificationsSheet = false
                activeModuleSheet = ModuleSheetType.BILLS
            },
            onOpenBudgets = {
                showNotificationsSheet = false
                initialReportsTab = ReportsTab.BUDGETS
                currentTab = AppTab.ANALYTICS
            },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showEntrySheet) {
        val tx = editingTx
        TransactionEntrySheet(
            initialType = initialTxType,
            editingTransaction = tx,
            existingSplits = tx?.let { state.splitsByTxId[it.id] }.orEmpty(),
            existingReceiptUri = tx?.let { state.attachmentsByTxId[it.id]?.firstOrNull()?.uri },
            accounts = state.accounts,
            categories = state.activeCategories.ifEmpty { state.categories },
            members = state.members,
            currencyCode = state.prefs.currencyCode,
            isUrdu = state.prefs.language.isUrdu,
            onAddCustomCategory = viewModel::addCustomCategory,
            onSave = { type, amt, accId, toAccId, catId, memId, note, ts, fee, splits, receipt ->
                if (tx == null && isNewEntryLocked) {
                    showEntrySheet = false
                    showPlanExpiredDialog = true
                    return@TransactionEntrySheet
                }
                viewModel.saveTransaction(
                    existing = tx,
                    type = type,
                    amountMinor = amt,
                    accountId = accId,
                    toAccountId = toAccId,
                    categoryId = catId,
                    memberId = memId,
                    note = note,
                    timestamp = ts,
                    transferFeeMinor = fee,
                    splits = splits,
                    receiptUri = receipt,
                    onSaved = { created ->
                        if (created != null) {
                            showReceiptForTx = created
                        }
                    }
                )
            },
            onDismiss = {
                showEntrySheet = false
                editingTx = null
                initialCategoryIdForEntry = null
            },
            accountBalances = state.accountBalances,
            onOpenReceipt = { receiptTx ->
                showEntrySheet = false
                editingTx = null
                initialCategoryIdForEntry = null
                showReceiptForTx = receiptTx
            },
            initialCategoryId = initialCategoryIdForEntry,
            onDelete = viewModel::deleteTransaction,
            onDeleteWithReason = { tx, reason ->
                viewModel.deleteTransactionWithReason(tx, reason)
            },
            transactions = state.transactions,
            splitsByTxId = state.splitsByTxId,
            onUpdateCustomCategory = viewModel::updateCustomCategory,
            onDeleteCustomCategory = viewModel::deleteCustomCategory,
            allCategoriesForManager = state.categories,
            hiddenCategoryIds = state.hiddenCategoryIds,
            categoryAuditHistory = state.categoryAuditHistory,
            onEditCategoryWithReason = viewModel::editCategoryWithReason,
            onHideCategoryWithReason = viewModel::hideCategoryWithReason,
            onRestoreHiddenCategory = viewModel::restoreHiddenCategory,
            onRevertCategoryAudit = viewModel::revertCategoryAudit,
        )
    }

    if (showMoneyMoveOutSheet) {
        MoneyMoveOutSheet(
            state = state,
            onExecuteTransfer = viewModel::executeMoneyMoveOut,
            onOpenReceipt = { tx ->
                showMoneyMoveOutSheet = false
                showReceiptForTx = tx
            },
            onDismiss = { showMoneyMoveOutSheet = false }
        )
    }

    activeModuleSheet?.let { modType ->
        ModuleHostSheet(
            moduleType = modType,
            state = state,
            onDismiss = { activeModuleSheet = null },
            onSaveMember = viewModel::saveFamilyMember,
            onSoftDeleteMember = viewModel::softDeleteFamilyMember,
            onAddLoan = viewModel::addLoan,
            onRepayLoan = viewModel::recordLoanRepayment,
            onAddBill = viewModel::addBill,
            onPayBill = viewModel::payBill,
            onDeleteBill = viewModel::deleteBill,
            onAddInstallment = viewModel::addInstallment,
            onPayInstallment = viewModel::payNextInstallment,
            onAddCommittee = viewModel::addCommittee,
            onPayCommitteeMonth = viewModel::payCommitteeMonth,
            onReceiveCommitteePayout = viewModel::receiveCommitteePayout,
            onAddRecurring = viewModel::addRecurringRule,
            onDeleteRecurring = viewModel::deleteRecurringRule,
            onRunDueRecurring = viewModel::runDueRecurringNow,
            onOpenReceipt = { tx ->
                activeModuleSheet = null
                showReceiptForTx = tx
            },
            onMessage = viewModel::showMessage,
            onUpdateLoan = viewModel::updateLoan,
            onDeleteLoan = viewModel::deleteLoan,
            onUpdateBill = viewModel::updateBill,
            onUpdateInstallment = viewModel::updateInstallment,
            onDeleteInstallment = viewModel::deleteInstallment,
            onUpdateCommittee = viewModel::updateCommittee,
            onDeleteCommittee = viewModel::deleteCommittee,
            onAddRecurringWithDate = viewModel::addRecurringRule,
            onUpdateRecurring = viewModel::updateRecurringRule,
            onSetRecurringActive = viewModel::setRecurringRuleActive
        )
    }

    showReceiptForTx?.let { receiptTx ->
        TransactionReceiptSheet(
            tx = receiptTx,
            state = state,
            onDismiss = { showReceiptForTx = null },
            onMessage = viewModel::showMessage,
            onEditTransaction = { tx ->
                showReceiptForTx = null
                editingTx = tx
                initialCategoryIdForEntry = null
                showEntrySheet = true
            },
            onDeleteTransactionWithReason = { tx, reason ->
                viewModel.deleteTransactionWithReason(tx, reason) {
                    showReceiptForTx = null
                }
            }
        )
    }

    if (showCategoryManagerFromLedger) {
        val currentLedgerCat = activeCategoryLedger
        CategoryManagerDialog(
            allCategories = state.categories,
            hiddenCategoryIds = state.hiddenCategoryIds,
            auditHistory = state.categoryAuditHistory,
            isUrdu = state.prefs.language.isUrdu,
            initialFilterType = currentLedgerCat?.type ?: CategoryType.EXPENSE,
            onEditCategory = { cat, newName, newNameUrdu, reason, onDone ->
                viewModel.editCategoryWithReason(cat, newName, newNameUrdu, reason) { ok ->
                    if (ok && currentLedgerCat?.id == cat.id) {
                        activeCategoryLedger = cat.copy(
                            name = newName.trim(),
                            nameUrdu = newNameUrdu.trim(),
                        )
                    }
                    onDone(ok)
                }
            },
            onHideCategory = viewModel::hideCategoryWithReason,
            onRestoreCategory = viewModel::restoreHiddenCategory,
            onRevertAudit = viewModel::revertCategoryAudit,
            onDismiss = { showCategoryManagerFromLedger = false },
        )
    }

    if (state.updateState.isSheetOpen) {
        AppUpdateSheet(
            updateState = state.updateState,
            onCheckAgain = { viewModel.checkForUpdates(manual = true, openSheetOnManual = true) },
            onUpdateNow = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onRemindLater = viewModel::remindMeLater,
            onLaunchInstall = viewModel::launchApkInstaller,
            onBuildUnknownSourcesIntent = viewModel::buildUnknownSourcesSettingsIntent,
            onPermissionReturned = { viewModel.refreshInstallPermissionState() },
            onInstallLaunchFailed = viewModel::reportInstallLaunchFailed,
            onDismiss = viewModel::closeUpdateSheet
        )
    }

    if (showPlanExpiredDialog) {
        PlanExpiredLockDialog(
            isUrdu = state.prefs.language.isUrdu,
            paidPlansComingSoon = membershipState.appSettings.paidPlansComingSoon,
            paidPlanDurationDays = membershipState.appSettings.paidPlanDurationDays,
            onOpenMembership = {
                showPlanExpiredDialog = false
                showMembershipScreen = true
            },
            onDismiss = { showPlanExpiredDialog = false },
        )
    }
}

private data class NavDest(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
private fun FrostedBottomNavBar(
    currentTab: AppTab,
    items: List<NavDest>,
    addContentDescription: String,
    isAddLocked: Boolean = false,
    onSelectTab: (AppTab) -> Unit,
    onAddClick: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    val navShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(14.dp, navShape, ambientColor = fin.softShadow, spotColor = fin.softShadow, clip = false),
            shape = navShape,
            color = if (fin.isDark) fin.navSurface.copy(alpha = 0.96f) else Color.White.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, fin.glassBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                items.take(2).forEach { dest ->
                    FrostedNavItem(
                        dest = dest,
                        selected = currentTab == dest.tab,
                        onClick = { onSelectTab(dest.tab) },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Spacer for elevated center circular + button
                Spacer(modifier = Modifier.width(68.dp))

                items.drop(2).forEach { dest ->
                    FrostedNavItem(
                        dest = dest,
                        selected = currentTab == dest.tab,
                        onClick = { onSelectTab(dest.tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Center Floating Circular Blue + Button (shows Lock icon when plan expired)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-14).dp)
                .size(58.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        if (isAddLocked) listOf(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
                        else listOf(fin.buttonColor, fin.deepBlue)
                    )
                )
                .clickable(onClick = onAddClick)
                .testTag("fab_add_transaction"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isAddLocked) Icons.Filled.Lock else Icons.Filled.Add,
                contentDescription = addContentDescription,
                tint = Color.White,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun FrostedNavItem(
    dest: NavDest,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant
    val tint = if (selected) activeColor else inactiveColor
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 2.dp)
            .testTag("nav_${dest.tab.name}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(if (selected) fin.softBlue else Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                contentDescription = dest.label,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = dest.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsCenterSheet(
    state: FinanceUiState,
    onOpenUpdateSheet: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenBudgets: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val glassStr = strings.redesign.glass
    val fin = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unpaidBills = state.bills.filter { !it.isPaid }
    val budgetAlerts = state.budgetStatuses.filter { it.alertLevel != BudgetAlertLevel.NONE }
    val rel = state.updateState.availableRelease

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(glassStr.notificationsTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss) { Text(strings.done) }
            }

            if (rel != null) {
                GlassCard(onClick = onOpenUpdateSheet) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).background(fin.softBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.updater.updateAvailableTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("v${rel.versionName} • ${rel.publishedAtFormatted}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = onOpenUpdateSheet, shape = RoundedCornerShape(12.dp)) {
                            Text(strings.updater.updateNow)
                        }
                    }
                }
            }

            if (unpaidBills.isNotEmpty()) {
                GlassCard(onClick = onOpenBills) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${strings.billsTitle} (${unpaidBills.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        unpaidBills.take(4).forEach { bill ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(bill.title, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${MoneyFormat.format(bill.amountMinor, state.prefs.currencyCode)} • ${DateFormatUtil.formatDate(bill.dueDateMillis, state.prefs.language.isUrdu)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = fin.expense
                                )
                            }
                        }
                    }
                }
            }

            if (budgetAlerts.isNotEmpty()) {
                GlassCard(onClick = onOpenBudgets) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "${strings.budgetsTitle} (${budgetAlerts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        budgetAlerts.take(4).forEach { bStatus ->
                            val statusColor = if (bStatus.alertLevel == BudgetAlertLevel.OVER_100) {
                                MaterialTheme.colorScheme.error
                            } else {
                                fin.warning
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(bStatus.label, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${bStatus.percent}% (${MoneyFormat.format(bStatus.spentMinor, state.prefs.currencyCode)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (rel == null && unpaidBills.isEmpty() && budgetAlerts.isEmpty()) {
                GlassCard(secondary = true) {
                    Text(
                        text = glassStr.noNotificationsHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
