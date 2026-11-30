package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Family Finance", appName)
    }

    @Test
    fun `onboarding skip navigates to dashboard and supports urdu toggle`() {
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodes(hasTestTag("lang_ur_chip")).fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("lang_ur_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("lang_en_chip").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_skip_all").performScrollTo().performClick()
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule
                .onAllNodes(hasTestTag("dashboard_total_balance"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithTag("dashboard_total_balance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("quick_money_in"))
        composeTestRule.onNodeWithTag("quick_money_in").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_money_out").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_transfer").assertIsDisplayed()
    }
}
