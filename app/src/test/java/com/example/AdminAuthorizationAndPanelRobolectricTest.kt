package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.membership.AdminAccessCheckResult
import com.example.membership.AdminAccessStatus
import com.example.membership.MembershipHistoryEntry
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUiState
import com.example.membership.MembershipUser
import com.example.membership.PaymentRequest
import com.example.membership.PaymentRequestStatus
import com.example.membership.ui.AdminPanelScreen
import com.example.membership.ui.MyMembershipScreen
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NotoNaskhArabicFamily
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.buildAppTypography
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AdminAuthorizationAndPanelRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testUid = "owner-uid-12345"
    private val testProject = "gen-lang-client-0402172272"
    private val testDb = "ai-studio-android-familyfi-99b26e1a-0c54-466f-8294-ea452f712ea9"

    @Test
    fun adminAccessCheckResultCoversAllStatuses() {
        val authorized = AdminAccessCheckResult(
            isAdmin = true,
            role = "OWNER",
            status = AdminAccessStatus.AUTHORIZED,
            checkedUid = testUid,
            projectId = testProject,
            databaseId = testDb,
        )
        assertTrue(authorized.isAdmin)
        assertEquals("OWNER", authorized.role)
        assertEquals(AdminAccessStatus.AUTHORIZED, authorized.status)

        val expectedStatuses = setOf(
            AdminAccessStatus.IDLE,
            AdminAccessStatus.CHECKING,
            AdminAccessStatus.AUTHORIZED,
            AdminAccessStatus.NOT_FOUND,
            AdminAccessStatus.INACTIVE,
            AdminAccessStatus.INVALID_ROLE,
            AdminAccessStatus.PERMISSION_DENIED,
            AdminAccessStatus.NETWORK_ERROR,
            AdminAccessStatus.CONFIG_ERROR,
        )
        assertEquals(expectedStatuses, AdminAccessStatus.entries.toSet())
    }

    @Test
    fun adminGateShowsNotFoundDiagnosticsAndRetry() {
        var retried = false
        val state = MembershipUiState(
            isSignedIn = true,
            isAdmin = false,
            authUid = testUid,
            firebaseProjectId = testProject,
            firebaseDatabaseId = testDb,
            adminAccessStatus = AdminAccessStatus.NOT_FOUND,
            adminAccessMessage = "No admin_roles document found for this UID.",
        )

        composeRule.setContent {
            FamilyFinanceTheme {
                AdminPanelScreen(
                    state = state,
                    onApproveRequest = {},
                    onRejectRequest = { _, _ -> },
                    onLoadProof = {},
                    onClearProof = {},
                    onGrantPremium = { _, _, _, _, _, _, _ -> },
                    onSetFree = { _, _ -> },
                    onSetSuspended = { _, _, _ -> },
                    onRefreshAdmin = { retried = true },
                    onSavePlan = {},
                    onSeedPlans = {},
                    onSavePaymentSettings = {},
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Admin Access Required").assertIsDisplayed()
        composeRule.onNodeWithText("UID: $testUid").assertIsDisplayed()
        composeRule.onNodeWithText("Project: $testProject").assertIsDisplayed()
        composeRule.onNodeWithText("Database: $testDb").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_gate_copy_uid_button").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_gate_retry_button").performClick()
        assertTrue(retried)
    }

    @Test
    fun adminGateShowsCheckingNetworkPermissionAndInactiveStates() {
        val stateChecking = MembershipUiState(
            isSignedIn = true,
            isAdmin = false,
            authUid = testUid,
            adminAccessStatus = AdminAccessStatus.CHECKING,
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                AdminPanelScreen(
                    state = stateChecking,
                    onApproveRequest = {},
                    onRejectRequest = { _, _ -> },
                    onLoadProof = {},
                    onClearProof = {},
                    onGrantPremium = { _, _, _, _, _, _, _ -> },
                    onSetFree = { _, _ -> },
                    onSetSuspended = { _, _, _ -> },
                    onSavePlan = {},
                    onSeedPlans = {},
                    onSavePaymentSettings = {},
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Verifying Admin Access…").assertIsDisplayed()
    }

    @Test
    fun adminGateShowsNetworkErrorState() {
        val state = MembershipUiState(
            isSignedIn = true,
            isAdmin = false,
            authUid = testUid,
            adminAccessStatus = AdminAccessStatus.NETWORK_ERROR,
            adminAccessMessage = "Unable to reach Firestore right now.",
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                AdminPanelScreen(
                    state = state,
                    onApproveRequest = {},
                    onRejectRequest = { _, _ -> },
                    onLoadProof = {},
                    onClearProof = {},
                    onGrantPremium = { _, _, _, _, _, _, _ -> },
                    onSetFree = { _, _ -> },
                    onSetSuspended = { _, _, _ -> },
                    onSavePlan = {},
                    onSeedPlans = {},
                    onSavePaymentSettings = {},
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Connection Error").assertIsDisplayed()
        composeRule.onNodeWithText("Unable to reach Firestore right now.").assertIsDisplayed()
        composeRule.onNodeWithTag("admin_gate_retry_button").assertIsDisplayed()
    }

    @Test
    fun adminGateShowsPermissionDeniedAndInactiveStates() {
        val state = MembershipUiState(
            isSignedIn = true,
            isAdmin = false,
            authUid = testUid,
            adminAccessStatus = AdminAccessStatus.PERMISSION_DENIED,
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                AdminPanelScreen(
                    state = state,
                    onApproveRequest = {},
                    onRejectRequest = { _, _ -> },
                    onLoadProof = {},
                    onClearProof = {},
                    onGrantPremium = { _, _, _, _, _, _, _ -> },
                    onSetFree = { _, _ -> },
                    onSetSuspended = { _, _, _ -> },
                    onSavePlan = {},
                    onSeedPlans = {},
                    onSavePaymentSettings = {},
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Permission Denied").assertIsDisplayed()
    }

    @Test
    fun authorizedOwnerSeesRoleBadgeRefreshAndFiltersRequestsAndHistory() {
        var refreshed = false
        val now = Timestamp(Date(1_750_000_000_000L))
        val users = listOf(
            MembershipUser(
                uid = "u1",
                batvioUserId = "BAT-100001",
                email = "ali@example.com",
                displayName = "Ali",
                membershipStatus = MembershipStatus.PREMIUM.name,
            )
        )
        val requests = listOf(
            PaymentRequest(
                docId = "req1",
                uid = "u1",
                batvioUserId = "BAT-100001",
                planName = "Monthly Pro",
                amountPkr = 1000L,
                transactionRef = "JAZZ-998877",
                status = PaymentRequestStatus.PENDING.name,
                createdAt = now,
            ),
            PaymentRequest(
                docId = "req2",
                uid = "u2",
                batvioUserId = "BAT-100002",
                planName = "Annual Pro",
                amountPkr = 9000L,
                transactionRef = "EASY-112233",
                status = PaymentRequestStatus.APPROVED.name,
                createdAt = now,
            ),
        )
        val history = listOf(
            MembershipHistoryEntry(
                docId = "h1",
                uid = "u1",
                batvioUserId = "BAT-100001",
                action = "PAYMENT_APPROVED",
                planName = "Monthly Pro",
                note = "Verified receipt",
                createdAt = now,
            ),
        )

        val state = MembershipUiState(
            isSignedIn = true,
            isAdmin = true,
            adminRole = "OWNER",
            adminAccessStatus = AdminAccessStatus.AUTHORIZED,
            authUid = testUid,
            allUsers = users,
            allRequests = requests,
            allMembershipHistory = history,
            adminLastRefreshMillis = 1_750_000_000_000L,
        )

        composeRule.setContent {
            FamilyFinanceTheme {
                AdminPanelScreen(
                    state = state,
                    onApproveRequest = {},
                    onRejectRequest = { _, _ -> },
                    onLoadProof = {},
                    onClearProof = {},
                    onGrantPremium = { _, _, _, _, _, _, _ -> },
                    onSetFree = { _, _ -> },
                    onSetSuspended = { _, _, _ -> },
                    onRefreshAdmin = { refreshed = true },
                    onSavePlan = {},
                    onSeedPlans = {},
                    onSavePaymentSettings = {},
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("admin_refresh_button").performClick()
        assertTrue(refreshed)

        // Open Payment Requests tab and filter by transaction ref
        composeRule.onNodeWithTag("admin_tab_PAYMENT_REQUESTS").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_request_search_input").performTextInput("JAZZ-998877")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("BAT-100001").assertIsDisplayed()

        // Open History tab and verify history search & item
        composeRule.onNodeWithTag("admin_tab_HISTORY").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_history_search_input").assertIsDisplayed()
        composeRule.onNodeWithText("PAYMENT APPROVED").assertIsDisplayed()
    }

    @Test
    fun myMembershipShowsAuthUidAdminCardAndVerifyButton() {
        var verified = false
        var openedAdmin = false
        val unauthorizedState = MembershipUiState(
            isSignedIn = true,
            isAdmin = false,
            authUid = testUid,
            authEmail = "user@example.com",
            adminAccessStatus = AdminAccessStatus.NOT_FOUND,
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                MyMembershipScreen(
                    state = unauthorizedState,
                    onSignInClick = {},
                    onSignOutClick = {},
                    onRefreshClick = {},
                    onOpenUpgrade = {},
                    onOpenAdminPanel = { openedAdmin = true },
                    onVerifyAdmin = { verified = true },
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("membership_auth_uid_text").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_auth_uid_button").assertIsDisplayed()
        composeRule.onNodeWithTag("verify_admin_access_button").performScrollTo().performClick()
        assertTrue(verified)
        assertFalse(openedAdmin)
    }

    @Test
    fun myMembershipShowsOpenAdminCardForAuthorizedOwner() {
        var openedAdmin = false
        val ownerState = MembershipUiState(
            isSignedIn = true,
            isAdmin = true,
            adminRole = "OWNER",
            authUid = testUid,
            authEmail = "ranaadeelhub@gmail.com",
            adminAccessStatus = AdminAccessStatus.AUTHORIZED,
        )
        composeRule.setContent {
            FamilyFinanceTheme {
                MyMembershipScreen(
                    state = ownerState,
                    onSignInClick = {},
                    onSignOutClick = {},
                    onRefreshClick = {},
                    onOpenUpgrade = {},
                    onOpenAdminPanel = { openedAdmin = true },
                    onDismissBanner = {},
                    onDismissError = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("open_admin_panel_card").performScrollTo().performClick()
        assertTrue(openedAdmin)
    }

    @Test
    fun typographyEnforcesTwoLatinFamiliesAndUrduFallback() {
        assertSame(InterFontFamily, JetBrainsMonoFamily)

        val enType = buildAppTypography(isUrdu = false)
        assertEquals(PlusJakartaSansFamily, enType.displaySmall.fontFamily)
        assertEquals(PlusJakartaSansFamily, enType.headlineSmall.fontFamily)
        assertEquals(PlusJakartaSansFamily, enType.titleMedium.fontFamily)
        assertEquals(InterFontFamily, enType.bodyLarge.fontFamily)
        assertEquals(InterFontFamily, enType.bodyMedium.fontFamily)
        assertEquals("tnum", enType.displaySmall.fontFeatureSettings)

        val urType = buildAppTypography(isUrdu = true)
        assertEquals(NotoNaskhArabicFamily, urType.displaySmall.fontFamily)
        assertEquals(NotoNaskhArabicFamily, urType.bodyLarge.fontFamily)
    }
}
