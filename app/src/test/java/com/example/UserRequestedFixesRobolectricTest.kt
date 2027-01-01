package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.security.SecurityManager
import com.example.i18n.AppLanguage
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.membership.AppSettingsConfig
import com.example.membership.CachedMembershipSnapshot
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipStatus
import com.example.membership.ui.AdminAppSettingsSection
import com.example.membership.ui.DailyTrialPopupDialog
import com.example.membership.ui.MandatoryGoogleAuthScreen
import com.example.membership.ui.PlanExpiredLockDialog
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.FamilyFinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h915dp-xxhdpi")
class UserRequestedFixesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `decryptWithPassphrase handles BOM line wraps urlsafe unpadded percent encoding and space mangling`() {
        val sampleJson = """{"backupScope":"PERSONAL","schemaVersion":2,"accounts":[],"transactions":[]}"""
        val pass = "TestPass123!"
        val encrypted = SecurityManager.encryptWithPassphrase(sampleJson, pass)
        val parts = encrypted.split(":")

        // 1. Standard round-trip
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(encrypted, pass))

        // 2. Leading UTF-8 BOM + whitespace + zero-width characters + newlines inside cipher
        val wrappedCipher = parts[3].chunked(12).joinToString("\r\n ")
        val bomVariant = "\uFEFF  ${parts[0]} : ${parts[1]}\u200B : ${parts[2]} : $wrappedCipher  \u0000"
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(bomVariant, pass))

        // 3. URL-safe alphabet + stripped '=' padding
        val urlSafeUnpadded = parts.mapIndexed { idx, p ->
            if (idx == 0) p else p.replace('+', '-').replace('/', '_').replace("=", "")
        }.joinToString(":")
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(urlSafeUnpadded, pass))

        // 4. Percent-encoded special chars (%2B, %2F, %3D)
        val percentEncoded = parts.mapIndexed { idx, p ->
            if (idx == 0) p else p.replace("+", "%2B").replace("/", "%2F").replace("=", "%3D")
        }.joinToString(":")
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(percentEncoded, pass))

        // 5. Space-for-'+' mangling (common in form/transport copies)
        val spaceMangled = parts.mapIndexed { idx, p ->
            if (idx == 0) p else p.replace('+', ' ')
        }.joinToString(":")
        assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(spaceMangled, pass))

        // 5b. Trailing whitespace with wrong passphrase still reports passphrase error, not invalid Base64
        try {
            SecurityManager.decryptWithPassphrase("$encrypted  ", "WrongPass")
            fail("Expected IllegalArgumentException for wrong passphrase with trailing spaces")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true))
        }

        // 5c. Deterministic leading/trailing '+' -> ' ' mangling on salt/IV/cipher recovers cleanly
        var testedEdgePlus = false
        for (attempt in 0 until 200) {
            val candidateEnc = SecurityManager.encryptWithPassphrase(sampleJson, pass)
            val cParts = candidateEnc.split(":")
            if (cParts[1].startsWith('+') || cParts[2].startsWith('+') || cParts[2].endsWith('+') ||
                cParts[3].startsWith('+') || cParts[3].endsWith('+')
            ) {
                val edgeMangled = cParts.mapIndexed { idx, p ->
                    if (idx == 0) p else p.replace('+', ' ')
                }.joinToString(":")
                assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(edgeMangled, pass))
                testedEdgePlus = true
                break
            }
        }
        assertTrue("Expected to find at least one payload with leading/trailing '+'", testedEdgePlus)

        // 6. Wrong passphrase gives a clear message instead of raw crypto error
        try {
            SecurityManager.decryptWithPassphrase(encrypted, "WrongPass")
            fail("Expected IllegalArgumentException for wrong passphrase")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true))
        }

        // 7. Truncated Base64 (length % 4 == 1) gives a clear corruption message, never raw "bad base-64"
        val badTruncated = "FFBAK1:${parts[1]}:${parts[2]}:A"
        try {
            SecurityManager.decryptWithPassphrase(badTruncated, pass)
            fail("Expected IllegalArgumentException for truncated Base64")
        } catch (e: IllegalArgumentException) {
            assertFalse(e.message.orEmpty().equals("bad base-64", ignoreCase = true))
            assertTrue(e.message.orEmpty().contains("corrupted", ignoreCase = true))
        }
    }

    @Test
    fun `onboarding blocks completion until Google signed in and has no Skip button`() {
        var completed = false
        var signInClicks = 0

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    OnboardingScreen(
                        currentLanguage = AppLanguage.EN,
                        onLanguageChange = {},
                        onComplete = { _, _, _, _, _, _, _ -> completed = true },
                        isGoogleSignedIn = false,
                        trialDurationDays = 7L,
                        onContinueWithGoogle = { signInClicks++ },
                    )
                }
            }
        }

        assertEquals(0, composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("onboarding_skip_all")).fetchSemanticsNodes().size)
        repeat(5) {
            composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        }
        composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()
        assertFalse(completed)
        assertTrue(signInClicks >= 1)
    }

    @Test
    fun `mandatory Google auth gate has no skip button and triggers sign in`() {
        var clicks = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    MandatoryGoogleAuthScreen(
                        isUrdu = false,
                        trialDurationDays = 10L,
                        isLoading = false,
                        errorMessage = null,
                        onSignInWithGoogle = { clicks++ },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Welcome to BATVIO").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_gate_google_sign_in_button").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun `daily trial popup shows once per day and suppresses repeat on same day`() {
        val now = 1_750_000_000_000L
        val trialSnap = CachedMembershipSnapshot(
            uid = "u1",
            membershipStatus = MembershipStatus.TRIAL,
            trialUsed = true,
            trialExpiryAtMillis = now + 5L * 86_400_000L,
        )
        val eval = MembershipEntitlements.evaluate(trialSnap, wallNowMillis = now)

        assertTrue(
            MembershipEntitlements.shouldShowDailyTrialPopup(
                isSignedIn = true,
                isAdmin = false,
                entitlement = eval,
                lastPopupDay = "2026-12-29",
                todayDayKey = "2026-12-30",
            )
        )
        assertFalse(
            MembershipEntitlements.shouldShowDailyTrialPopup(
                isSignedIn = true,
                isAdmin = false,
                entitlement = eval,
                lastPopupDay = "2026-12-30",
                todayDayKey = "2026-12-30",
            )
        )

        var dismissed = false
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    DailyTrialPopupDialog(
                        isUrdu = false,
                        remainingDays = 5L,
                        paidPlansComingSoon = true,
                        paidPlanDurationDays = 30L,
                        onDismiss = { dismissed = true },
                    )
                }
            }
        }
        composeRule.onNodeWithTag("daily_trial_popup_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Paid Plan is Coming Soon!", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("daily_trial_popup_dismiss_button").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `expired trial and paid plans lock new entries while keeping active plans unlocked`() {
        val now = 1_750_000_000_000L
        val activeTrial = MembershipEntitlements.evaluate(
            CachedMembershipSnapshot(
                membershipStatus = MembershipStatus.TRIAL,
                trialUsed = true,
                trialExpiryAtMillis = now + 3L * 86_400_000L,
            ),
            wallNowMillis = now,
        )
        val expiredTrial = MembershipEntitlements.evaluate(
            CachedMembershipSnapshot(
                membershipStatus = MembershipStatus.TRIAL,
                trialUsed = true,
                trialExpiryAtMillis = now - 1000L,
            ),
            wallNowMillis = now,
        )
        val expiredPaid = MembershipEntitlements.evaluate(
            CachedMembershipSnapshot(
                membershipStatus = MembershipStatus.PREMIUM,
                planId = "monthly",
                expiryAtMillis = now - 1000L,
            ),
            wallNowMillis = now,
        )
        val activePaid = MembershipEntitlements.evaluate(
            CachedMembershipSnapshot(
                membershipStatus = MembershipStatus.PREMIUM,
                planId = "monthly",
                expiryAtMillis = now + 15L * 86_400_000L,
            ),
            wallNowMillis = now,
        )

        assertTrue(MembershipEntitlements.canCreateNewEntry(activeTrial, isAdmin = false, trialUsed = true))
        assertTrue(MembershipEntitlements.canCreateNewEntry(activePaid, isAdmin = false))
        assertFalse(MembershipEntitlements.canCreateNewEntry(expiredTrial, isAdmin = false, trialUsed = true))
        assertFalse(MembershipEntitlements.canCreateNewEntry(expiredPaid, isAdmin = false))
        assertTrue(MembershipEntitlements.canCreateNewEntry(expiredPaid, isAdmin = true))

        var openedMembership = false
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    PlanExpiredLockDialog(
                        isUrdu = false,
                        paidPlansComingSoon = true,
                        paidPlanDurationDays = 45L,
                        onOpenMembership = { openedMembership = true },
                        onDismiss = {},
                    )
                }
            }
        }
        composeRule.onNodeWithTag("plan_expired_lock_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("45 days", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("plan_expired_open_membership_button").performClick()
        assertTrue(openedMembership)
    }

    @Test
    fun `admin app settings lets admin set trial days paid plan days and coming soon flag`() {
        var saved: AppSettingsConfig? = null
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    AdminAppSettingsSection(
                        config = AppSettingsConfig(
                            trialDurationDays = 14L,
                            paidPlanDurationDays = 30L,
                            paidPlansComingSoon = true,
                        ),
                        isBusy = false,
                        onSave = { saved = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("admin_trial_days_input").performTextClearance()
        composeRule.onNodeWithTag("admin_trial_days_input").performTextInput("7")
        composeRule.onNodeWithTag("admin_paid_plan_days_input").performTextClearance()
        composeRule.onNodeWithTag("admin_paid_plan_days_input").performTextInput("90")
        composeRule.onNodeWithTag("admin_coming_soon_switch").performClick()
        composeRule.onNodeWithTag("save_app_settings_button").performClick()

        assertEquals(7L, saved?.trialDurationDays)
        assertEquals(90L, saved?.paidPlanDurationDays)
        assertEquals(false, saved?.paidPlansComingSoon)
    }

    @Test
    fun `backup export import round trip preserves UTF8 Urdu data and distinguishes wrong password from Base64 corruption`() {
        val sampleJson = """{"backupScope":"UNIFIED_AADI_ERP","schemaVersion":3,"note":"بچت اور کاروبار — Test 2026!","accounts":[],"transactions":[]}"""
        val pass = "MySecret#2026!"
        val encrypted = SecurityManager.encryptWithPassphrase(sampleJson, pass)
        val parts = encrypted.split(":")

        // 1. Export -> write UTF-8 file -> read back -> decrypt (exact round trip)
        val tmpFile = java.io.File.createTempFile("batvio_roundtrip_", ".ffbak")
        try {
            tmpFile.outputStream().buffered().use { out ->
                out.write(encrypted.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val readBack = tmpFile.inputStream().buffered().use { String(it.readBytes(), Charsets.UTF_8) }
            assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(readBack, pass))
            // Keyboard trailing space fallback still succeeds when exact match fails
            assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(readBack, " $pass "))

            // 2. Wrong password ALWAYS reports passphrase error, never Base64 error
            try {
                SecurityManager.decryptWithPassphrase(readBack, "CompletelyWrong99")
                fail("Expected IllegalArgumentException for wrong passphrase")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true))
                assertFalse(e.message.orEmpty().contains("base64", ignoreCase = true))
            }

            // 3. Double-Base64 wrapped FFBAK1 payload unwraps cleanly
            val doubleWrapped = android.util.Base64.encodeToString(
                encrypted.toByteArray(Charsets.UTF_8),
                android.util.Base64.NO_WRAP,
            )
            assertEquals(encrypted, SecurityManager.unwrapEncodedBackupPayload(doubleWrapped))
            assertEquals(sampleJson, SecurityManager.decryptWithPassphrase(doubleWrapped, pass))
            try {
                SecurityManager.decryptWithPassphrase(doubleWrapped, "WrongPassForWrapped")
                fail("Expected passphrase error for double-wrapped backup")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true))
            }

            // 4. Space-mangled salt/iv/cipher with WRONG password still reports passphrase error
            val spaceMangled = parts.mapIndexed { idx, p -> if (idx == 0) p else p.replace('+', ' ') }.joinToString(":")
            try {
                SecurityManager.decryptWithPassphrase(spaceMangled, "WrongPass")
                fail("Expected passphrase error for space-mangled backup")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("passphrase", ignoreCase = true))
            }

            // 5. Invalid Base64 characters (e.g., symbol/binary corruption) report invalid Base64 data
            val invalidChars = "FFBAK1:${parts[1]}:${parts[2]}:ABCD!!!@@@EFGH"
            try {
                SecurityManager.decryptWithPassphrase(invalidChars, pass)
                fail("Expected invalid Base64 error")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("invalid Base64", ignoreCase = true))
            }

            // 6. Internal '=' padding corruption reports invalid Base64 data
            val internalPad = "FFBAK1:${parts[1]}:${parts[2]}:AB=CD=EF"
            try {
                SecurityManager.decryptWithPassphrase(internalPad, pass)
                fail("Expected invalid Base64 error for internal padding")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("invalid Base64", ignoreCase = true))
            }

            // 7. Extra colon/header mismatch reports invalid encrypted backup format
            try {
                SecurityManager.decryptWithPassphrase("$encrypted:extra", pass)
                fail("Expected format error for extra colon")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("Invalid encrypted backup format", ignoreCase = true))
            }

            // 8. Truncating write ("wt") over an older larger backup leaves zero trailing bytes
            val largerOldPayload = encrypted + "EXTRA_OLD_TRAILING_BYTES_12345"
            tmpFile.writeText(largerOldPayload, Charsets.UTF_8)
            val shorterNew = SecurityManager.encryptWithPassphrase("""{"backupScope":"PERSONAL","schemaVersion":2,"accounts":[],"transactions":[]}""", pass)
            java.io.FileOutputStream(tmpFile, /* append = */ false).buffered().use { out ->
                out.write(shorterNew.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            val overwritten = tmpFile.readText(Charsets.UTF_8)
            assertEquals(shorterNew, overwritten)
            assertEquals(
                """{"backupScope":"PERSONAL","schemaVersion":2,"accounts":[],"transactions":[]}""",
                SecurityManager.decryptWithPassphrase(overwritten, pass),
            )

            // 9. Modified valid-Base64 ciphertext byte triggers GCM auth failure (not Base64 error)
            val cipherChars = parts[3].toCharArray()
            cipherChars[0] = if (cipherChars[0] == 'A') 'B' else 'A'
            val tampered = "FFBAK1:${parts[1]}:${parts[2]}:${String(cipherChars)}"
            try {
                SecurityManager.decryptWithPassphrase(tampered, pass)
                fail("Expected passphrase/modified error for tampered ciphertext")
            } catch (e: IllegalArgumentException) {
                assertTrue(e.message.orEmpty().contains("modified", ignoreCase = true) || e.message.orEmpty().contains("passphrase", ignoreCase = true))
                assertFalse(e.message.orEmpty().contains("base64", ignoreCase = true))
            }
        } finally {
            tmpFile.delete()
        }
    }
}

