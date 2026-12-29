package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AssistantActionStatus
import com.example.assistant.AssistantChartBar
import com.example.assistant.AssistantConversationContext
import com.example.assistant.AssistantLedgerSnapshot
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantPdfExporter
import com.example.assistant.AssistantPendingAction
import com.example.assistant.AssistantProfileType
import com.example.assistant.AssistantRelatedTx
import com.example.assistant.AssistantSummaryLine
import com.example.assistant.AssistantTone
import com.example.assistant.BatvioAssistantHistoryStore
import com.example.assistant.SmartQueryParser
import com.example.business.ui.BusinessUiState
import com.example.business.ui.screens.BusinessDashboardScreen
import com.example.ui.FinanceUiState
import com.example.ui.components.AadiGlassBackground
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.SmartAssistantScreen
import com.example.ui.theme.FamilyFinanceTheme
import com.example.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartAssistantCrashRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `smart assistant empty state renders and interacts without crashing`() {
        var cloud = false
        var asked = ""
        composeRule.setContent {
            FamilyFinanceTheme(themeMode = ThemeMode.LIGHT, isUrdu = false) {
                AadiGlassBackground {
                    SmartAssistantScreen(
                        messages = emptyList(),
                        isUrdu = true,
                        onAskQuestion = { asked = it },
                        onClearConversation = {},
                        onViewAllTransactions = {},
                        onBack = {},
                        isProcessing = false,
                        profileBadge = "Personal Finance",
                        isBusinessMode = false,
                        useCloudAi = cloud,
                        onToggleCloudAi = { cloud = it },
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_mode_gemini").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_suggestion_chip_0").performClick()
        composeRule.waitForIdle()
        assertTrue(asked.isNotBlank())
        assertTrue(cloud)
    }

    @Test
    fun `smart assistant renders all rich cards duplicate ids nan infinity bars processing and saved filter without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val richMessages = listOf(
            AssistantMessage(id = 1L, isUser = true, text = "500 rupay food add kar do", profileBadge = "Personal Finance"),
            AssistantMessage(
                id = 1L, // intentionally duplicate ID to verify key safety
                isUser = false,
                title = "Confirm Entry",
                text = "Preview",
                summaryLines = listOf(
                    AssistantSummaryLine("Amount", "Rs. 500", AssistantTone.EXPENSE),
                    AssistantSummaryLine("Account", "Cash", AssistantTone.BALANCE),
                ),
                chartBars = listOf(
                    AssistantChartBar("Food", "Rs. 500", 0.5f, AssistantTone.EXPENSE),
                    AssistantChartBar("NaN Guard", "0%", Float.NaN, AssistantTone.WARNING),
                    AssistantChartBar("Inf Guard", "100%", Float.POSITIVE_INFINITY, AssistantTone.INCOME),
                ),
                relatedTransactions = listOf(
                    AssistantRelatedTx(null, "Today", "Lunch", "Cash", "Food", "Rs. 500", false, false),
                ),
                clarificationOptions = listOf("Yes", "No"),
                followUpSuggestions = listOf("Show more"),
                pendingAction = AssistantPendingAction.AddTransaction(
                    typeName = "EXPENSE",
                    amountMinor = 50_000L,
                    accountId = 1L,
                    accountName = "Cash",
                    categoryId = 10L,
                    categoryName = "Food",
                    note = "Food",
                    currencyCode = "PKR",
                ),
                actionStatus = AssistantActionStatus.PENDING,
                isBookmarked = true,
                isCloudAi = true,
                offerCloudAiPrompt = "How to save more?",
                profileBadge = "Personal Finance",
            ),
        )

        composeRule.setContent {
            FamilyFinanceTheme(themeMode = ThemeMode.DARK, isUrdu = true) {
                AadiGlassBackground {
                    SmartAssistantScreen(
                        messages = richMessages,
                        isUrdu = true,
                        onAskQuestion = {},
                        onClearConversation = {},
                        onViewAllTransactions = {},
                        onBack = {},
                        isProcessing = true,
                        profileBadge = "Business • Alpha Mart",
                        isBusinessMode = true,
                        useCloudAi = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_copy_button_1").performClick()
        composeRule.onNodeWithTag("assistant_filter_saved").performClick()
        composeRule.waitForIdle()

        // Verify PDF export fails gracefully (returns Result.failure instead of crashing) when PdfDocument is unavailable.
        val pdfResult = AssistantPdfExporter.exportAndShare(context, richMessages[1])
        pdfResult.getOrNull()?.delete()
    }

    @Test
    @Config(sdk = [24])
    fun `smart assistant renders safely on minimum supported android api 24`() {
        composeRule.setContent {
            FamilyFinanceTheme(themeMode = ThemeMode.LIGHT, isUrdu = false) {
                AadiGlassBackground {
                    SmartAssistantScreen(
                        messages = listOf(
                            AssistantMessage(id = 10L, isUser = false, title = "Hello", text = "API 24 test")
                        ),
                        isUrdu = false,
                        onAskQuestion = {},
                        onClearConversation = {},
                        onViewAllTransactions = {},
                        onBack = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_input_field").performTextInput("total expense")
        composeRule.onNodeWithTag("assistant_send_button").assertIsDisplayed()
    }

    @Test
    fun `history store sanitizes nan chart bars and preserves valid messages alongside malformed json`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val key = "crash_test_profile"
        BatvioAssistantHistoryStore.clear(context, key)

        val msgs = listOf(
            AssistantMessage(
                id = 42L,
                isUser = false,
                title = "Forecast",
                text = "Safe save test",
                chartBars = listOf(
                    AssistantChartBar("NaN", "0%", Float.NaN, AssistantTone.WARNING),
                    AssistantChartBar("Inf", "100%", Float.POSITIVE_INFINITY, AssistantTone.INCOME),
                    AssistantChartBar("Valid", "40%", 0.4f, AssistantTone.BALANCE),
                ),
            )
        )
        BatvioAssistantHistoryStore.save(context, key, msgs)
        val loaded = BatvioAssistantHistoryStore.load(context, key)
        assertEquals(1, loaded.size)
        assertEquals(0f, loaded[0].chartBars[0].fraction, 0.001f)
        assertEquals(0f, loaded[0].chartBars[1].fraction, 0.001f)
        assertEquals(0.4f, loaded[0].chartBars[2].fraction, 0.001f)

        // Inject a mixed array with an invalid element and verify valid entry still loads.
        val file = File(File(context.filesDir, "assistant_history"), "$key.json")
        file.writeText(
            """["not_an_object", {"id": 99, "isUser": false, "text": "Survived", "chartBars": [{"label":"X","valueText":"1","fraction":null}]}]""",
            Charsets.UTF_8,
        )
        val resilient = BatvioAssistantHistoryStore.load(context, key)
        assertEquals(1, resilient.size)
        assertEquals(99L, resilient[0].id)
        assertEquals("Survived", resilient[0].text)
        BatvioAssistantHistoryStore.clear(context, key)
    }

    @Test
    fun `smart query parser handles follow up context safely without non null crashes`() {
        val snapshot = AssistantLedgerSnapshot(
            accounts = emptyList(),
            transactions = emptyList(),
            categories = emptyList(),
            members = emptyList(),
            splits = emptyList(),
            loans = emptyList(),
            repayments = emptyList(),
            defaultCurrencyCode = "PKR",
            nowMillis = System.currentTimeMillis(),
        )
        val ctx = AssistantConversationContext(
            lastProfile = AssistantProfileType.PERSONAL,
            lastIntentKey = "top_expense",
            lastCategoryId = 7L,
            lastTopCategoryId = null,
            lastCategoryName = "Food",
        )
        val parsed = SmartQueryParser.parse(
            rawQuery = "aur detail se samjhao",
            snapshot = snapshot,
            isUrduPreferred = false,
            context = ctx,
            activeProfile = AssistantProfileType.PERSONAL,
        )
        assertEquals(7L, (parsed as com.example.assistant.ParsedAssistantQuery.CategorySummary).categoryId)
    }

    @Test
    fun `opening and closing assistant from personal and business dashboards never crashes`() {
        var openPersonal by mutableStateOf(false)
        var isBusiness by mutableStateOf(false)
        var openBusiness by mutableStateOf(false)
        composeRule.setContent {
            FamilyFinanceTheme(themeMode = ThemeMode.LIGHT, isUrdu = false) {
                AadiGlassBackground {
                    when {
                        !isBusiness && !openPersonal -> HomeDashboardScreen(
                            state = FinanceUiState(isReady = true),
                            onQuickAction = {},
                            onOpenAllTransactions = {},
                            onOpenAccounts = {},
                            onEditTransaction = {},
                            onOpenModule = {},
                            onOpenAssistant = { openPersonal = true },
                        )
                        !isBusiness && openPersonal -> SmartAssistantScreen(
                            messages = emptyList(),
                            isUrdu = false,
                            onAskQuestion = {},
                            onClearConversation = {},
                            onViewAllTransactions = {},
                            onBack = {
                                openPersonal = false
                                isBusiness = true
                            },
                        )
                        isBusiness && !openBusiness -> BusinessDashboardScreen(
                            state = BusinessUiState(),
                            onSelectDateFilter = { _, _, _ -> },
                            onQuickAction = {},
                            onUpdateBusinessName = {},
                            onOpenLedger = {},
                            onOpenParties = {},
                            onOpenAccounts = {},
                            onInspectEntry = {},
                            onViewReceipt = {},
                            onOpenAssistant = { openBusiness = true },
                        )
                        else -> SmartAssistantScreen(
                            messages = emptyList(),
                            isUrdu = false,
                            onAskQuestion = {},
                            onClearConversation = {},
                            onViewAllTransactions = {},
                            onBack = { openBusiness = false },
                            profileBadge = "My Business",
                            isBusinessMode = true,
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_open_assistant_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_profile_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("business_assistant_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_profile_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_back_button").performClick()
        composeRule.waitForIdle()
    }
}
