package com.example

import android.app.NotificationManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AccountEntity
import com.example.data.db.AccountType
import com.example.data.db.BudgetEntity
import com.example.data.db.BudgetScope
import com.example.data.db.CategoryEntity
import com.example.data.db.CategoryType
import com.example.data.db.FamilyMemberEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionType
import com.example.data.prefs.AccountLowBalanceLimit
import com.example.data.prefs.CategoryAuditRecord
import com.example.data.prefs.PrefCollectionCodec
import com.example.membership.CachedMembershipSnapshot
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUiState
import com.example.membership.MembershipUser
import com.example.membership.MembershipViewModel
import com.example.membership.SubscriptionSource
import com.example.membership.ui.MyMembershipScreen
import com.example.notifications.FinanceAlertNotifier
import com.example.notifications.FinancePhoneAlert
import com.example.notifications.LocalNotificationHelper
import com.example.ui.FinanceUiState
import com.example.ui.components.BatvioActionButton
import com.example.ui.screens.CategoryLedgerScreen
import com.example.ui.screens.MoneyMoveOutSheet
import com.example.ui.screens.TransactionEntrySheet
import com.example.ui.theme.ButtonAnimationStyle
import com.example.ui.theme.ButtonDesignStyle
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.InteractionStyleState
import com.example.ui.theme.LocalInteractionStyle
import com.example.util.AppSoundEffect
import com.example.util.AppSoundEvent
import com.example.util.DateFormatUtil
import com.example.util.SoundEffectsEngine
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioAdminAlertsAndMotionRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun unsuspendPreservesLifetimeMonthlyAndTrialPlans() {
        val now = 1_760_000_000_000L
        val future = now + 20L * 24L * 60L * 60L * 1000L
        val past = now - 2L * 24L * 60L * 60L * 1000L

        val lifetimeUser = MembershipUser(
            uid = "u1",
            membershipStatus = MembershipStatus.SUSPENDED.name,
            planId = "lifetime",
            planName = "Lifetime Premium",
            lifetime = true,
            suspended = true,
            subscriptionSource = SubscriptionSource.ADMIN_ACTIVATED.name,
        )
        val restoredLifetime = MembershipViewModel.MembershipAccessHelpers.resolveMembershipAfterUnsuspend(lifetimeUser, now)
        assertEquals(MembershipStatus.PREMIUM, restoredLifetime.status)
        assertTrue(restoredLifetime.lifetime)
        assertEquals("Lifetime Premium", restoredLifetime.planName)

        val monthlyUser = MembershipUser(
            uid = "u2",
            membershipStatus = MembershipStatus.SUSPENDED.name,
            planId = "monthly",
            planName = "Monthly Premium",
            lifetime = false,
            expiryAt = Timestamp(Date(future)),
            suspended = true,
            subscriptionSource = SubscriptionSource.PAYMENT_VERIFIED.name,
        )
        val restoredMonthly = MembershipViewModel.MembershipAccessHelpers.resolveMembershipAfterUnsuspend(monthlyUser, now)
        assertEquals(MembershipStatus.PREMIUM, restoredMonthly.status)
        assertEquals(future, restoredMonthly.expiryMillis)

        val expiredUser = MembershipUser(
            uid = "u3",
            membershipStatus = MembershipStatus.SUSPENDED.name,
            planId = "monthly",
            planName = "Monthly Premium",
            lifetime = false,
            expiryAt = Timestamp(Date(past)),
            suspended = true,
        )
        val restoredExpired = MembershipViewModel.MembershipAccessHelpers.resolveMembershipAfterUnsuspend(expiredUser, now)
        assertEquals(MembershipStatus.EXPIRED, restoredExpired.status)

        val trialUser = MembershipUser(
            uid = "u4",
            membershipStatus = MembershipStatus.SUSPENDED.name,
            planId = "trial",
            planName = "14-Day Free Trial",
            trialExpiryAt = Timestamp(Date(future)),
            suspended = true,
            subscriptionSource = SubscriptionSource.TRIAL.name,
        )
        val restoredTrial = MembershipViewModel.MembershipAccessHelpers.resolveMembershipAfterUnsuspend(trialUser, now)
        assertEquals(MembershipStatus.TRIAL, restoredTrial.status)
    }

    @Test
    fun alertNotifierFiresEmptyLowBalanceAndBudgetAlertsWithDedupeAndReArm() {
        val monthKey = "2027-01"
        val cash = AccountEntity(id = 1L, name = "Cash", type = AccountType.CASH, openingBalanceMinor = 0L)
        val bank = AccountEntity(id = 2L, name = "Bank", type = AccountType.BANK, openingBalanceMinor = 500_000L)
        val food = CategoryEntity(id = 10L, name = "Food", nameUrdu = "کھانا", type = CategoryType.EXPENSE)
        val budget = BudgetEntity(id = 100L, monthKey = monthKey, scope = BudgetScope.CATEGORY, targetId = 10L, limitMinor = 100_000L)

        val limits = mapOf(2L to AccountLowBalanceLimit(accountId = 2L, thresholdMinor = 400_000L, enabled = true))

        val firstEval = FinanceAlertNotifier.evaluateAlerts(
            accounts = listOf(cash, bank),
            accountBalances = mapOf(1L to 0L, 2L to 350_000L),
            lowBalanceLimits = limits,
            budgets = listOf(budget),
            categories = listOf(food),
            categorySpendThisMonth = mapOf(10L to 105_000L),
            monthKey = monthKey,
            currencyCode = "PKR",
            existingDedupeKeys = emptySet(),
            balanceAlertsEnabled = true,
            budgetAlertsEnabled = true,
        )
        assertEquals(3, firstEval.alertsToFire.size)
        assertTrue(firstEval.alertsToFire.any { it is FinancePhoneAlert.AccountEmpty })
        assertTrue(firstEval.alertsToFire.any { it is FinancePhoneAlert.LowBalance })
        assertTrue(firstEval.alertsToFire.any { it is FinancePhoneAlert.BudgetLimit && it.percent >= 100 })

        // Re-evaluating with updated dedupe keys fires nothing
        val secondEval = FinanceAlertNotifier.evaluateAlerts(
            accounts = listOf(cash, bank),
            accountBalances = mapOf(1L to 0L, 2L to 350_000L),
            lowBalanceLimits = limits,
            budgets = listOf(budget),
            categories = listOf(food),
            categorySpendThisMonth = mapOf(10L to 105_000L),
            monthKey = monthKey,
            currencyCode = "PKR",
            existingDedupeKeys = firstEval.updatedDedupeKeys,
            balanceAlertsEnabled = true,
            budgetAlertsEnabled = true,
        )
        assertTrue(secondEval.alertsToFire.isEmpty())

        // Recovering bank balance re-arms its low-balance alert
        val recoveredEval = FinanceAlertNotifier.evaluateAlerts(
            accounts = listOf(cash, bank),
            accountBalances = mapOf(1L to 100_000L, 2L to 600_000L),
            lowBalanceLimits = limits,
            budgets = listOf(budget),
            categories = listOf(food),
            categorySpendThisMonth = mapOf(10L to 105_000L),
            monthKey = monthKey,
            currencyCode = "PKR",
            existingDedupeKeys = firstEval.updatedDedupeKeys,
            balanceAlertsEnabled = true,
            budgetAlertsEnabled = true,
        )
        assertTrue(recoveredEval.updatedDedupeKeys.none { it.startsWith("acc_empty_1") })
        assertTrue(recoveredEval.updatedDedupeKeys.none { it.startsWith("acc_low_2") })
    }

    @Test
    fun notificationChannelsAndSerializationCodecsWork() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        LocalNotificationHelper.ensureAllChannels(ctx)
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(nm.getNotificationChannel(LocalNotificationHelper.CHANNEL_BALANCE_ALERTS))
        assertNotNull(nm.getNotificationChannel(LocalNotificationHelper.CHANNEL_BUDGET_ALERTS))

        val limits = mapOf(1L to AccountLowBalanceLimit(1L, 500_000L, true))
        val roundTripLimits = AccountLowBalanceLimit.deserializeMap(AccountLowBalanceLimit.serializeMap(limits))
        assertEquals(limits, roundTripLimits)

        val records = listOf(
            CategoryAuditRecord(
                id = "r1",
                categoryId = 7L,
                action = "EDITED",
                previousName = "Food",
                previousNameUrdu = "کھانا",
                newName = "Dining",
                newNameUrdu = "کھانا پینا",
                reason = "Clearer label",
                timestampMillis = 123456L,
                isCustom = false,
            ),
        )
        val roundTripRecords = CategoryAuditRecord.deserializeList(CategoryAuditRecord.serializeList(records))
        assertEquals(records, roundTripRecords)

        assertEquals(setOf(2L, 5L), PrefCollectionCodec.deserializeLongSet(PrefCollectionCodec.serializeLongSet(setOf(5L, 2L))))
        assertEquals(7, AppSoundEffect.selectablePresets.size)
        assertEquals(ButtonAnimationStyle.PULSE_GLOW, ButtonAnimationStyle.fromId("pulse_glow"))
        assertEquals(ButtonDesignStyle.NEON_GLOW, ButtonDesignStyle.fromId("neon_glow"))
        assertTrue(SoundEffectsEngine.synthesize(AppSoundEffect.SOFT_POP, AppSoundEvent.MONEY_IN).isNotEmpty())
        assertTrue(SoundEffectsEngine.synthesize(AppSoundEffect.SOFT_POP, AppSoundEvent.MONEY_OUT).isNotEmpty())
        assertTrue(SoundEffectsEngine.synthesize(AppSoundEffect.SOFT_POP, AppSoundEvent.TRANSFER).isNotEmpty())
    }

    @Test
    fun myMembershipScreenDisplaysBuyOrRequestPaidPlanButton() {
        composeRule.setContent {
            FamilyFinanceTheme {
                MyMembershipScreen(
                    state = MembershipUiState(isSignedIn = true, authEmail = "user@example.com"),
                    onSignInClick = {},
                    onSignOutClick = {},
                    onRefreshClick = {},
                    onOpenUpgrade = {},
                    onOpenAdminPanel = {},
                    onVerifyAdmin = {},
                    onMarkNotificationRead = {},
                    onDeleteAccountClick = {},
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.onNodeWithText("Buy / Request Paid Plan").assertIsDisplayed()
    }

    @Test
    fun transactionEntryShowsFocusedCurrentMonthStatsOnlyAfterClicking() {
        val acc = AccountEntity(id = 1L, name = "Cash Wallet", type = AccountType.CASH, openingBalanceMinor = 500_000L)
        val cat = CategoryEntity(id = 10L, name = "Groceries", nameUrdu = "راشن", type = CategoryType.EXPENSE)
        val tx = TransactionEntity(
            id = 55L,
            type = TransactionType.EXPENSE,
            amountMinor = 25_000L,
            accountId = 1L,
            categoryId = 10L,
            note = "Market run",
            timestamp = System.currentTimeMillis(),
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                TransactionEntrySheet(
                    initialType = TransactionType.EXPENSE,
                    editingTransaction = null,
                    existingSplits = emptyList(),
                    existingReceiptUri = null,
                    accounts = listOf(acc),
                    categories = listOf(cat),
                    members = emptyList(),
                    currencyCode = "PKR",
                    isUrdu = false,
                    onAddCustomCategory = { _, _ -> },
                    onSave = { _, _, _, _, _, _, _, _, _, _, _ -> },
                    onDismiss = {},
                    accountBalances = mapOf(1L to 475_000L),
                    transactions = listOf(tx),
                )
            }
        }
        // Before clicking, focused summary cards are NOT shown
        assertEquals(0, composeRule.onAllNodesWithTag("tx_focused_account_stats").fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithTag("tx_focused_category_stats").fetchSemanticsNodes().size)

        // Clicking account shows ONLY that account's current-month summary card
        composeRule.onNodeWithTag("tx_account_card_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("tx_focused_account_stats").performScrollTo().assertIsDisplayed()

        // Clicking category shows ONLY that category's current-month summary card
        composeRule.onNodeWithTag("tx_category_chip_10").performScrollTo().performClick()
        composeRule.onNodeWithTag("tx_focused_category_stats").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun scheduledSuspendAutoEnforcesOfflineAndInAnalytics() {
        val now = 1_760_000_000_000L
        val pastSuspend = now - 60_000L
        val futureSuspend = now + 5L * 24L * 60L * 60L * 1000L

        val dueSnapshot = CachedMembershipSnapshot(
            uid = "u_due",
            membershipStatus = MembershipStatus.PREMIUM,
            lifetime = true,
            suspended = false,
            scheduledSuspendAtMillis = pastSuspend,
        )
        val dueEval = MembershipEntitlements.evaluate(dueSnapshot, wallNowMillis = now, isOnline = false)
        assertEquals(MembershipStatus.SUSPENDED, dueEval.status)
        assertFalse(dueEval.hasPremiumAccess)

        val futureSnapshot = dueSnapshot.copy(scheduledSuspendAtMillis = futureSuspend)
        val futureEval = MembershipEntitlements.evaluate(futureSnapshot, wallNowMillis = now, isOnline = false)
        assertEquals(MembershipStatus.PREMIUM, futureEval.status)
        assertTrue(futureEval.hasPremiumAccess)

        val dueUser = MembershipUser(
            uid = "u_due",
            membershipStatus = MembershipStatus.PREMIUM.name,
            lifetime = true,
            suspended = false,
            scheduledSuspendAt = Timestamp(Date(pastSuspend)),
        )
        val futureUser = MembershipUser(
            uid = "u_future",
            membershipStatus = MembershipStatus.PREMIUM.name,
            lifetime = true,
            suspended = false,
            scheduledSuspendAt = Timestamp(Date(futureSuspend)),
        )
        assertTrue(MembershipEntitlements.isScheduledSuspendDue(dueUser, now))
        assertFalse(MembershipEntitlements.isScheduledSuspendDue(futureUser, now))
        val analytics = MembershipEntitlements.computeAnalytics(listOf(dueUser, futureUser), emptyList(), nowMillis = now)
        assertEquals(1, analytics.suspendedUsers)
        assertEquals(1, analytics.premiumUsers)
    }

    @Test
    fun memberBudgetAlertsFireWithMemberNameAndDedupe() {
        val monthKey = "2027-01"
        val member = FamilyMemberEntity(id = 7L, name = "Amina", relationship = "Sister")
        val memberBudget = BudgetEntity(
            id = 200L,
            monthKey = monthKey,
            scope = BudgetScope.MEMBER,
            targetId = 7L,
            limitMinor = 100_000L,
        )
        val eval = FinanceAlertNotifier.evaluateAlerts(
            accounts = emptyList(),
            accountBalances = emptyMap(),
            lowBalanceLimits = emptyMap(),
            budgets = listOf(memberBudget),
            categories = emptyList(),
            categorySpendThisMonth = emptyMap(),
            monthKey = monthKey,
            currencyCode = "PKR",
            existingDedupeKeys = emptySet(),
            balanceAlertsEnabled = false,
            budgetAlertsEnabled = true,
            members = listOf(member),
            memberSpendThisMonth = mapOf(7L to 92_000L),
        )
        assertEquals(1, eval.alertsToFire.size)
        val alert = eval.alertsToFire.first() as FinancePhoneAlert.BudgetLimit
        assertEquals(92, alert.percent)
        assertTrue(alert.title.contains("Amina"))
        assertTrue(alert.body.contains("Amina"))

        val reEval = FinanceAlertNotifier.evaluateAlerts(
            accounts = emptyList(),
            accountBalances = emptyMap(),
            lowBalanceLimits = emptyMap(),
            budgets = listOf(memberBudget),
            categories = emptyList(),
            categorySpendThisMonth = emptyMap(),
            monthKey = monthKey,
            currencyCode = "PKR",
            existingDedupeKeys = eval.updatedDedupeKeys,
            balanceAlertsEnabled = false,
            budgetAlertsEnabled = true,
            members = listOf(member),
            memberSpendThisMonth = mapOf(7L to 92_000L),
        )
        assertTrue(reEval.alertsToFire.isEmpty())
    }

    @Test
    fun moneyMoveOutShowsFocusedStatsOnSourceAccountClick() {
        val src = AccountEntity(id = 1L, name = "Bank Main", type = AccountType.BANK, openingBalanceMinor = 800_000L)
        val dst = AccountEntity(id = 2L, name = "Cash Pocket", type = AccountType.CASH, openingBalanceMinor = 100_000L)
        val transfer = TransactionEntity(
            id = 99L,
            type = TransactionType.TRANSFER,
            amountMinor = 50_000L,
            accountId = 1L,
            toAccountId = 2L,
            note = "ATM withdrawal",
            timestamp = System.currentTimeMillis(),
        )
        val uiState = FinanceUiState(
            accounts = listOf(src, dst),
            accountBalances = mapOf(1L to 750_000L, 2L to 150_000L),
            transactions = listOf(transfer),
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                MoneyMoveOutSheet(
                    state = uiState,
                    onExecuteTransfer = { _, _, _, _, _, _, _, _ -> },
                    onOpenReceipt = {},
                    onDismiss = {},
                )
            }
        }
        assertEquals(0, composeRule.onAllNodesWithTag("move_out_focused_month_stats").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("move_out_src_1").performScrollTo().performClick()
        composeRule.onNodeWithTag("move_out_focused_month_stats").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun categoryLedgerManageCategoriesButtonTriggersCallback() {
        var opened = false
        val cat = CategoryEntity(id = 10L, name = "Food", nameUrdu = "کھانا", type = CategoryType.EXPENSE)
        composeRule.setContent {
            FamilyFinanceTheme {
                CategoryLedgerScreen(
                    category = cat,
                    state = FinanceUiState(categories = listOf(cat)),
                    onOpenReceipt = {},
                    onAddInCategory = {},
                    onOpenLedgerDesign = {},
                    onBack = {},
                    onManageCategories = { opened = true },
                )
            }
        }
        composeRule.onNodeWithTag("category_ledger_manage_categories_button").assertIsDisplayed().performClick()
        assertTrue(opened)
    }

    @Test
    fun batvioActionButtonRendersAcrossAllInteractionStyles() {
        composeRule.setContent {
            FamilyFinanceTheme {
                Column {
                    ButtonDesignStyle.entries.forEach { design ->
                        ButtonAnimationStyle.entries.forEach { anim ->
                            CompositionLocalProvider(
                                LocalInteractionStyle provides InteractionStyleState(
                                    animationStyle = anim,
                                    buttonDesignStyle = design,
                                ),
                            ) {
                                BatvioActionButton(
                                    text = "${design.name}_${anim.name}",
                                    onClick = {},
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.onNodeWithText("VIBRANT_GRADIENT_SPRING_BOUNCE").assertIsDisplayed()
    }
}
