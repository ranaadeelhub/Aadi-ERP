package com.example.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.AccountType
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.ui.components.BatvioActionState
import com.example.ui.components.BatvioOutlinedActionButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPillChip
import com.example.ui.theme.LocalFinanceColors
import com.example.util.SupportedCurrency

internal const val ONBOARDING_PAGE_COUNT = 6

@Composable
internal fun OnboardingArtworkCard(
    @DrawableRes imageRes: Int,
    contentDescription: String,
    badgeText: String,
    modifier: Modifier = Modifier,
) {
    val fin = LocalFinanceColors.current
    val previewPainter = if (LocalInspectionMode.current) painterResource(imageRes) else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        fin.bgBottom,
                    )
                )
            ),
    ) {
        AsyncImage(
            model = imageRes,
            contentDescription = contentDescription,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f),
        )
        Surface(
            color = fin.glassSurface.copy(alpha = 0.90f),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp),
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
internal fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingWelcomePage(
    currentLanguage: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    selectedCurrency: String,
    onCurrencyChange: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val isUrdu = currentLanguage.isUrdu
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OnboardingArtworkCard(
            imageRes = R.drawable.img_batvio_hero_1798033759321,
            contentDescription = "Welcome to BATVIO",
            badgeText = if (isUrdu) "بیٹویو • 1/6" else "BATVIO • 1/6",
        )
        GlassCard(cornerRadius = 22.dp, contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isUrdu) "BATVIO میں خوش آمدید" else "Welcome to BATVIO",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (isUrdu) {
                        "اپنے پیسے پر قابو پائیں۔ اپنے مستقبل پر قابو پائیں۔"
                    } else {
                        "Take Control of Your Money. Take Control of Your Future."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isUrdu) {
                        "ذاتی مالیات اور کاروباری حساب کتاب کا ایک آسان، تیز اور آف لائن فرسٹ پلیٹ فارم۔"
                    } else {
                        "Your unified personal finance and business management platform — built to stay simple, calm, and fast."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.chooseLanguage,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassPillChip(
                        label = "English",
                        selected = currentLanguage == AppLanguage.EN,
                        onClick = { onLanguageChange(AppLanguage.EN) },
                        modifier = Modifier.testTag("lang_en_chip"),
                    )
                    GlassPillChip(
                        label = "اردو (RTL)",
                        selected = currentLanguage == AppLanguage.UR,
                        onClick = { onLanguageChange(AppLanguage.UR) },
                        modifier = Modifier.testTag("lang_ur_chip"),
                    )
                }
                Text(
                    text = strings.chooseCurrency,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SupportedCurrency.entries.forEach { cur ->
                        GlassPillChip(
                            label = "${cur.code} (${cur.symbol})",
                            selected = selectedCurrency == cur.code,
                            onClick = { onCurrencyChange(cur.code) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun OnboardingFinanceControlPage(isUrdu: Boolean) {
    val fin = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OnboardingArtworkCard(
            imageRes = R.drawable.img_onboard_finance_1798551797972,
            contentDescription = "Complete Financial Control",
            badgeText = if (isUrdu) "ذاتی مالیات • 2/6" else "PERSONAL FINANCE • 2/6",
        )
        GlassCard(cornerRadius = 22.dp, contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "مکمل مالی کنٹرول" else "Complete Financial Control",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isUrdu) {
                        "اپنی روزمرہ آمدنی اور اخراجات ایک صاف جگہ پر سنبھالیں۔"
                    } else {
                        "Track every rupee across all your accounts with clear budgets and instant summaries."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OnboardingFeatureRow(Icons.Outlined.SwapHoriz, if (isUrdu) "آمدنی اور اخراجات کا انتظام" else "Income and expense management", fin.income)
                OnboardingFeatureRow(Icons.Outlined.AccountBalanceWallet, if (isUrdu) "کیش، بینک، جیز کیش اور ایزی پیسہ" else "Cash, Bank, JazzCash and Easypaisa")
                OnboardingFeatureRow(Icons.Outlined.PieChart, if (isUrdu) "ماہانہ بجٹ اور الرٹس" else "Monthly budgets")
                OnboardingFeatureRow(Icons.Outlined.Analytics, if (isUrdu) "واضح مالی رپورٹس" else "Financial reports")
                OnboardingFeatureRow(Icons.Outlined.History, if (isUrdu) "مکمل لین دین ہسٹری" else "Transaction history")
            }
        }
    }
}

@Composable
internal fun OnboardingAssistantPage(isUrdu: Boolean) {
    val fin = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OnboardingArtworkCard(
            imageRes = R.drawable.img_onboard_assistant_1798551799031,
            contentDescription = "Your Personal Offline Assistant",
            badgeText = if (isUrdu) "آف لائن اسسٹنٹ • 3/6" else "OFFLINE ASSISTANT • 3/6",
        )
        GlassCard(cornerRadius = 22.dp, contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isUrdu) "آپ کا ذاتی آف لائن اسسٹنٹ" else "Your Personal Offline Assistant",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isUrdu) {
                        "BATVIO میں ایک بلٹ اِن آف لائن اسسٹنٹ شامل ہے جو آپ کے مالی ریکارڈ کو سمجھنے اور عام زبان میں معاون کام انجام دینے میں مدد کرتا ہے۔"
                    } else {
                        "BATVIO includes a built-in personal offline assistant that helps you understand your financial records and perform supported operations through natural-language interaction."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OnboardingFeatureRow(Icons.Outlined.AutoAwesome, if (isUrdu) "انٹرنیٹ کے بغیر سوال پوچھیں" else "Ask questions in English, Urdu, or Roman Urdu", MaterialTheme.colorScheme.primary)
                OnboardingFeatureRow(Icons.AutoMirrored.Outlined.ReceiptLong, if (isUrdu) "کیٹیگری اور وجہ کی بنیاد پر فوری تجزیہ" else "Instant insights by category, account, and reason", fin.chartTeal)
                OnboardingFeatureRow(Icons.Outlined.CheckCircle, if (isUrdu) "تصدیق کے ساتھ محفوظ ایکشنز" else "Confirm supported actions right inside chat", fin.income)
            }
        }
    }
}

@Composable
internal fun OnboardingPrivacyPage(isUrdu: Boolean) {
    val fin = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OnboardingArtworkCard(
            imageRes = R.drawable.img_onboard_privacy_1798551799673,
            contentDescription = "Privacy Comes First",
            badgeText = if (isUrdu) "رازداری • 4/6" else "PRIVACY FIRST • 4/6",
        )
        GlassCard(cornerRadius = 22.dp, contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isUrdu) "آپ کا پیسہ۔ آپ کا ڈیٹا۔ آپ کا کنٹرول۔" else "Your Money. Your Data. Your Control.",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isUrdu) {
                        "آف لائن فرسٹ پرائیویسی کے ساتھ تیار کیا گیا۔"
                    } else {
                        "Designed with Offline-First Privacy."
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                OnboardingFeatureRow(Icons.Outlined.Lock, if (isUrdu) "ذاتی مالی ریکارڈ بطور ڈیفالٹ مقامی طور پر محفوظ ہوتے ہیں۔" else "Personal financial records are stored locally by default.", fin.income)
                OnboardingFeatureRow(Icons.Outlined.WifiOff, if (isUrdu) "بنیادی فنانس فیچرز آف لائن کام کرتے ہیں۔" else "Core finance features work offline.")
                OnboardingFeatureRow(Icons.Outlined.Backup, if (isUrdu) "اختیاری بیک اپ اور سنکرونائزیشن صارف کے کنٹرول میں ہے۔" else "Users control optional backup and synchronization.")
                OnboardingFeatureRow(Icons.Outlined.Security, if (isUrdu) "آتھنٹیکیشن اور سبسکرپشن سروسز Firebase استعمال کرتی ہیں۔" else "Authentication and subscription services use Firebase.")
                OnboardingFeatureRow(Icons.Outlined.VerifiedUser, if (isUrdu) "مالی معلومات خودکار طور پر دوسرے صارفین کے ساتھ شیئر نہیں ہوتیں۔" else "Financial information is not automatically shared with other users.", fin.chartTeal)
            }
        }
    }
}

@Composable
internal fun OnboardingBusinessPage(isUrdu: Boolean) {
    val fin = LocalFinanceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OnboardingArtworkCard(
            imageRes = R.drawable.img_onboard_business_1798551801661,
            contentDescription = "Business Management",
            badgeText = if (isUrdu) "کاروباری حساب • 5/6" else "BUSINESS MODULE • 5/6",
        )
        GlassCard(cornerRadius = 22.dp, contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text(
                    text = if (isUrdu) "کاروباری انتظام" else "Business Management",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (isUrdu) {
                        "ذاتی حساب سے الگ، صاف اور تیز کاروباری لیجر۔"
                    } else {
                        "Keep your shop or business finances cleanly separated with real-time cash clarity."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    BusinessMiniPill(Icons.Outlined.ArrowDownward, if (isUrdu) "کیش ان" else "Cash In", fin.income, Modifier.weight(1f))
                    BusinessMiniPill(Icons.Outlined.ArrowUpward, if (isUrdu) "کیش آؤٹ" else "Cash Out", fin.expense, Modifier.weight(1f))
                }
                OnboardingFeatureRow(Icons.Outlined.Payments, if (isUrdu) "وصولیاں (Receivables)" else "Receivables", fin.income)
                OnboardingFeatureRow(Icons.Outlined.CloudOff, if (isUrdu) "ادائیگیاں (Payables)" else "Payables", fin.warning)
                OnboardingFeatureRow(Icons.Outlined.AccountBalanceWallet, if (isUrdu) "موجودہ بیلنس" else "Current Balance")
                OnboardingFeatureRow(Icons.Outlined.Storefront, if (isUrdu) "کاروباری مالی ریکارڈ اور رپورٹس" else "Business financial records")
            }
        }
    }
}

@Composable
private fun BusinessMiniPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnboardingGetStartedPage(
    currentLanguage: AppLanguage,
    selectedCurrency: String,
    userName: String,
    onUserNameChange: (String) -> Unit,
    accountName: String,
    onAccountNameChange: (String) -> Unit,
    accountType: AccountType,
    onAccountTypeSelect: (AccountType) -> Unit,
    openingBalanceText: String,
    onOpeningBalanceChange: (String) -> Unit,
    isGoogleSignedIn: Boolean,
    googleAccountEmail: String,
    isAuthLoading: Boolean,
    authErrorMessage: String?,
    trialDurationDays: Long = 14L,
    onContinueWithGoogle: (() -> Unit)?,
) {
    val strings = LocalAppStrings.current
    val isUrdu = currentLanguage.isUrdu
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        OnboardingArtworkCard(
            imageRes = R.drawable.img_onboard_start_1798551800907,
            contentDescription = "Get Started with BATVIO",
            badgeText = if (isUrdu) "شروع کریں • 6/6" else "GET STARTED • 6/6",
        )
        GlassCard(cornerRadius = 22.dp, contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isUrdu) {
                        "اپنے پیسے کو سنبھالنے کے لیے جو کچھ آپ کو چاہیے۔ ایک طاقتور ایپ۔"
                    } else {
                        "Everything You Need to Manage Your Money. One Powerful App."
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = userName,
                    onValueChange = onUserNameChange,
                    label = { Text(strings.yourNameOptional) },
                    placeholder = { Text(strings.nameHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input"),
                )
                Text(
                    text = if (isUrdu) "پہلا اکاؤنٹ (اختیاری)" else "First Account (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AccountType.entries.forEach { type ->
                        GlassPillChip(
                            label = if (isUrdu) type.labelUr else type.labelEn,
                            selected = accountType == type,
                            onClick = { onAccountTypeSelect(type) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = accountName,
                        onValueChange = onAccountNameChange,
                        label = { Text(strings.accountNameLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("onboarding_account_name"),
                    )
                    OutlinedTextField(
                        value = openingBalanceText,
                        onValueChange = onOpeningBalanceChange,
                        label = { Text(selectedCurrency) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.8f).testTag("onboarding_opening_balance"),
                    )
                }
            }
        }
        if (onContinueWithGoogle != null || isGoogleSignedIn) {
            GlassCard(cornerRadius = 20.dp, secondary = true, contentPadding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isGoogleSignedIn) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Google connected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isUrdu) {
                                        "گوگل کنیکٹڈ • $trialDurationDays دن کا فری ٹرائل"
                                    } else {
                                        "Google Connected • $trialDurationDays-Day Free Trial"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (googleAccountEmail.isNotBlank()) {
                                    Text(
                                        text = googleAccountEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (isUrdu) {
                                "گوگل سائن ان لازمی ہے — $trialDurationDays دن کا فری ٹرائل"
                            } else {
                                "Google Sign-In Required • $trialDurationDays-Day Free Trial"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (isUrdu) {
                                "BATVIO تک رسائی حاصل کرنے اور اپنا $trialDurationDays دن کا فری ٹرائل شروع کرنے کے لیے گوگل اکاؤنٹ سے سائن ان کریں۔ آپ کا مالیاتی ڈیٹا آپ کے موبائل میں محفوظ رہتا ہے۔"
                            } else {
                                "Sign in with Google to unlock BATVIO and start your $trialDurationDays-day free trial. Your financial records stay stored locally on your device."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BatvioOutlinedActionButton(
                            text = "Continue with Google",
                            processingText = "Signing in...",
                            errorText = "Retry Google Sign-In",
                            actionState = when {
                                isAuthLoading -> BatvioActionState.PROCESSING
                                !authErrorMessage.isNullOrBlank() -> BatvioActionState.ERROR
                                else -> BatvioActionState.IDLE
                            },
                            onClick = { onContinueWithGoogle?.invoke() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_google_sign_in_button"),
                        )
                        if (!authErrorMessage.isNullOrBlank()) {
                            Text(
                                text = authErrorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}
