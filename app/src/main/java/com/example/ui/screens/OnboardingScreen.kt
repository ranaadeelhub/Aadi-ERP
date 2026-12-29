package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.AccountType
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.AnimatedGlassProgressBar
import com.example.ui.components.BatvioActionButton
import com.example.ui.components.BatvioActionState
import com.example.ui.components.BatvioOutlinedActionButton
import com.example.util.MoneyFormat
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onComplete: (
        language: AppLanguage,
        currency: String,
        userName: String,
        firstAccountName: String?,
        firstAccountType: AccountType,
        openingBalanceMinor: Long,
        members: List<Pair<String, String>>,
    ) -> Unit,
    isGoogleSignedIn: Boolean = false,
    googleAccountEmail: String = "",
    isAuthLoading: Boolean = false,
    authErrorMessage: String? = null,
    onContinueWithGoogle: (() -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { ONBOARDING_PAGE_COUNT })

    var selectedCurrency by remember { mutableStateOf("PKR") }
    var userName by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("Cash") }
    var accountType by remember { mutableStateOf(AccountType.CASH) }
    var openingBalanceText by remember { mutableStateOf("0") }
    var finishState by remember { mutableStateOf(BatvioActionState.IDLE) }

    val finishOnboarding: (Boolean) -> Unit = { skipSetup ->
        if (finishState != BatvioActionState.PROCESSING && finishState != BatvioActionState.SUCCESS) {
            finishState = BatvioActionState.PROCESSING
            val balance = if (skipSetup) 0L else (MoneyFormat.parseToMinor(openingBalanceText) ?: 0L)
            val chosenName = if (skipSetup) null else accountName.trim().takeIf { it.isNotBlank() }
            onComplete(
                currentLanguage,
                selectedCurrency,
                if (skipSetup) "" else userName.trim(),
                chosenName,
                accountType,
                balance,
                emptyList(),
            )
            finishState = BatvioActionState.SUCCESS
        }
    }

    // Wrapped in a scrollable column so every primary onboarding control (including
    // lang_en_chip, lang_ur_chip, and onboarding_skip_all) stays scrollable & accessible
    // on compact screens and in Compose UI tests.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
            AnimatedGlassProgressBar(
                progress = (pagerState.currentPage + 1).toFloat() / ONBOARDING_PAGE_COUNT.toFloat(),
                height = 6.dp,
            )
            Spacer(modifier = Modifier.height(14.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                pageSpacing = 12.dp,
            ) { page ->
                when (page) {
                    0 -> OnboardingWelcomePage(
                        currentLanguage = currentLanguage,
                        onLanguageChange = onLanguageChange,
                        selectedCurrency = selectedCurrency,
                        onCurrencyChange = { selectedCurrency = it },
                    )

                    1 -> OnboardingFinanceControlPage(isUrdu = currentLanguage.isUrdu)
                    2 -> OnboardingAssistantPage(isUrdu = currentLanguage.isUrdu)
                    3 -> OnboardingPrivacyPage(isUrdu = currentLanguage.isUrdu)
                    4 -> OnboardingBusinessPage(isUrdu = currentLanguage.isUrdu)
                    else -> OnboardingGetStartedPage(
                        currentLanguage = currentLanguage,
                        selectedCurrency = selectedCurrency,
                        userName = userName,
                        onUserNameChange = { userName = it },
                        accountName = accountName,
                        onAccountNameChange = { accountName = it },
                        accountType = accountType,
                        onAccountTypeSelect = { type ->
                            accountType = type
                            accountName = if (currentLanguage.isUrdu) type.labelUr else type.labelEn
                        },
                        openingBalanceText = openingBalanceText,
                        onOpeningBalanceChange = { openingBalanceText = it },
                        isGoogleSignedIn = isGoogleSignedIn,
                        googleAccountEmail = googleAccountEmail,
                        isAuthLoading = isAuthLoading,
                        authErrorMessage = authErrorMessage,
                        onContinueWithGoogle = onContinueWithGoogle,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Animated dot / pill page indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(ONBOARDING_PAGE_COUNT) { idx ->
                    val selected = pagerState.currentPage == idx
                    val width by animateDpAsState(
                        targetValue = if (selected) 24.dp else 8.dp,
                        animationSpec = tween(220),
                        label = "dot_width_$idx",
                    )
                    val color by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        animationSpec = tween(220),
                        label = "dot_color_$idx",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color),
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            val isLastPage = pagerState.currentPage == ONBOARDING_PAGE_COUNT - 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (pagerState.currentPage > 0) {
                    BatvioOutlinedActionButton(
                        text = strings.back,
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        },
                        modifier = Modifier.testTag("onboarding_back_button"),
                    )
                } else {
                    TextButton(
                        onClick = { finishOnboarding(true) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_skip_all"),
                    ) {
                        Text(
                            text = strings.skip,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                if (!isLastPage) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (pagerState.currentPage > 0) {
                            TextButton(
                                onClick = { finishOnboarding(true) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_skip_all"),
                            ) {
                                Text(
                                    text = strings.skip,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                        BatvioActionButton(
                            text = if (currentLanguage.isUrdu) "جاری رکھیں" else "Continue",
                            leadingIcon = Icons.AutoMirrored.Outlined.ArrowForward,
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        (pagerState.currentPage + 1).coerceAtMost(ONBOARDING_PAGE_COUNT - 1)
                                    )
                                }
                            },
                            modifier = Modifier.testTag("onboarding_next_button"),
                        )
                    }
                } else {
                    BatvioActionButton(
                        text = if (currentLanguage.isUrdu) "شروع کریں" else "GET STARTED",
                        processingText = if (currentLanguage.isUrdu) "تیار ہو رہا ہے..." else "Starting...",
                        successText = if (currentLanguage.isUrdu) "تیار!" else "Ready!",
                        actionState = finishState,
                        onClick = { finishOnboarding(false) },
                        modifier = Modifier.testTag("onboarding_finish_button"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
