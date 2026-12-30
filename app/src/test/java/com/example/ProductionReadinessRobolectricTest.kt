package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.diagnostics.BatvioCrashLogger
import com.example.membership.MembershipUiState
import com.example.membership.MembershipUser
import com.example.membership.ui.MyMembershipScreen
import com.example.ui.screens.OnboardingAssistantPage
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.ThemeMode
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ProductionReadinessRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `signed in membership screen shows delete cloud account confirmation and invokes callback`() {
        var deleteConfirmed = 0
        val signedInState = MembershipUiState(
            isSignedIn = true,
            authUid = "uid_test_123",
            authEmail = "user@example.com",
            userProfile = MembershipUser(
                uid = "uid_test_123",
                batvioUserId = "BAT-100042",
                email = "user@example.com",
                displayName = "Test User",
                membershipStatus = "TRIAL",
                planName = "14-Day Free Trial",
            ),
        )

        composeRule.setContent {
            FamilyFinanceTheme(themeMode = ThemeMode.LIGHT, isUrdu = false) {
                MyMembershipScreen(
                    state = signedInState,
                    onSignInClick = {},
                    onSignOutClick = {},
                    onRefreshClick = {},
                    onOpenUpgrade = {},
                    onOpenAdminPanel = {},
                    onDeleteAccountClick = { deleteConfirmed++ },
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("delete_cloud_account_button", useUnmergedTree = true)
            .let {
                composeRule.onAllNodes(hasTestTag("delete_cloud_account_button"))
                    .fetchSemanticsNodes()
            }
        // Scroll LazyColumn down if needed, then tap Delete Cloud Account.
        composeRule.onNode(hasTestTag("delete_cloud_account_button")).assertExists().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete Cloud Account?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_cloud_account_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, deleteConfirmed)
    }

    @Test
    fun `onboarding assistant page renders cleanly with AutoMirrored ReceiptLong icon`() {
        composeRule.setContent {
            FamilyFinanceTheme(themeMode = ThemeMode.LIGHT, isUrdu = true) {
                OnboardingAssistantPage(isUrdu = true)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `crash logger truncates oversized stack traces and keeps version header`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        BatvioCrashLogger.clearLastCrash(context)
        val hugeMessage = "X".repeat(20_000)
        BatvioCrashLogger.recordCrash(context, "main", RuntimeException(hugeMessage))
        val report = BatvioCrashLogger.readLastCrash(context)
        assertNotNull(report)
        assertTrue(report!!.contains("App Version:"))
        assertTrue(report.contains("...[truncated]"))
        assertTrue(report.length < 13_000)
        BatvioCrashLogger.clearLastCrash(context)
    }
}
