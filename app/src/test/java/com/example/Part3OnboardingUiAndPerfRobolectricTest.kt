package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontWeight
import com.example.i18n.AppLanguage
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.ui.components.BatvioActionButton
import com.example.ui.components.BatvioActionState
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.buildAppTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h915dp-xxhdpi")
class Part3OnboardingUiAndPerfRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun sixScreenOnboardingWalksThroughRequiredCopyAndCompletesOnce() {
        var completionCount = 0
        var lastCurrency = ""

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    OnboardingScreen(
                        currentLanguage = AppLanguage.EN,
                        onLanguageChange = {},
                        onComplete = { _, currency, _, _, _, _, _ ->
                            completionCount++
                            lastCurrency = currency
                        },
                        isGoogleSignedIn = true,
                        googleAccountEmail = "member@example.com",
                    )
                }
            }
        }

        // Screen 1 — Welcome to BATVIO
        composeRule.onNodeWithText("Welcome to BATVIO").assertIsDisplayed()
        composeRule.onNodeWithText("Take Control of Your Money. Take Control of Your Future.").assertIsDisplayed()
        composeRule.onNodeWithTag("lang_en_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("lang_ur_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        // Screen 2 — Complete Financial Control
        composeRule.onNodeWithText("Complete Financial Control").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cash, Bank, JazzCash and Easypaisa").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        // Screen 3 — Personal Offline Assistant
        composeRule.onNodeWithText("Your Personal Offline Assistant").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        // Screen 4 — Privacy Comes First (truthful disclosures)
        composeRule.onNodeWithText("Your Money. Your Data. Your Control.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Designed with Offline-First Privacy.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Authentication and subscription services use Firebase.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        // Screen 5 — Business Management
        composeRule.onNodeWithText("Business Management").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cash In").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cash Out").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Receivables").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Payables").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()

        // Screen 6 — Get Started
        composeRule.onNodeWithText("Everything You Need to Manage Your Money. One Powerful App.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_finish_button").performScrollTo().performClick()
        // Duplicate rapid tap must be ignored once busy/complete
        composeRule.onNodeWithTag("onboarding_finish_button").performClick()

        assertEquals(1, completionCount)
        assertEquals("PKR", lastCurrency)
    }

    @Test
    fun actionButtonSupportsAllFourStatesAndBlocksDuplicateClicksWhileProcessing() {
        var clicks by mutableIntStateOf(0)
        var actionState by mutableStateOf(BatvioActionState.IDLE)

        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
                FamilyFinanceTheme {
                    BatvioActionButton(
                        text = "Save Entry",
                        processingText = "Saving...",
                        successText = "Saved",
                        errorText = "Failed",
                        actionState = actionState,
                        onClick = { clicks++ },
                    )
                }
            }
        }

        // IDLE accepts click
        composeRule.onNodeWithText("Save Entry").performClick()
        assertEquals(1, clicks)

        // PROCESSING blocks duplicate click
        actionState = BatvioActionState.PROCESSING
        composeRule.onNodeWithText("Saving...").assertIsDisplayed().performClick()
        assertEquals(1, clicks)

        // SUCCESS renders confirmation label
        actionState = BatvioActionState.SUCCESS
        composeRule.onNodeWithText("Saved").assertIsDisplayed()

        // ERROR renders retry label and allows click
        actionState = BatvioActionState.ERROR
        composeRule.onNodeWithText("Failed").assertIsDisplayed().performClick()
        assertEquals(2, clicks)
    }

    @Test
    fun typographyEnforcesStrictThreeWeightsAcrossEnglishAndUrdu() {
        val allowed = setOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold)
        listOf(false, true).forEach { isUrdu ->
            val typo = buildAppTypography(isUrdu = isUrdu)
            val weights = setOfNotNull(
                typo.displaySmall.fontWeight,
                typo.headlineMedium.fontWeight,
                typo.headlineSmall.fontWeight,
                typo.titleLarge.fontWeight,
                typo.titleMedium.fontWeight,
                typo.titleSmall.fontWeight,
                typo.bodyLarge.fontWeight,
                typo.bodyMedium.fontWeight,
                typo.bodySmall.fontWeight,
                typo.labelLarge.fontWeight,
                typo.labelMedium.fontWeight,
                typo.labelSmall.fontWeight,
            )
            assertTrue("Unexpected font weights found for isUrdu=$isUrdu: $weights", allowed.containsAll(weights))
            assertTrue("Expected <= 3 font weights for isUrdu=$isUrdu, got ${weights.size}", weights.size <= 3)
        }
    }
}
