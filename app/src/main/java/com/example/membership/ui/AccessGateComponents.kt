package com.example.membership.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.BatvioActionButton
import com.example.ui.components.BatvioActionState
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors

/**
 * Mandatory Google Sign-In gate shown whenever the user is not signed in.
 * No Skip or offline bypass is provided: users must sign in with a Google account
 * to start or verify their Free Trial / Paid Plan before accessing BATVIO.
 */
@Composable
fun MandatoryGoogleAuthScreen(
    isUrdu: Boolean,
    trialDurationDays: Long,
    isLoading: Boolean,
    errorMessage: String?,
    onSignInWithGoogle: () -> Unit,
) {
    val fin = LocalFinanceColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(MaterialTheme.colorScheme.primary, fin.deepBlue)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccountCircle,
                    contentDescription = "BATVIO Google Sign-In",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(46.dp),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = if (isUrdu) "BATVIO میں خوش آمدید" else "Welcome to BATVIO",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (isUrdu) {
                        "ایپ استعمال کرنے اور اپنا $trialDurationDays دن کا فری ٹرائل شروع کرنے کے لیے گوگل اکاؤنٹ سے سائن ان کرنا لازمی ہے۔"
                    } else {
                        "Sign in with your Google account to access BATVIO and start your $trialDurationDays-day free trial."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            GlassCard(cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = if (isUrdu) {
                                "آپ کا مالیاتی ڈیٹا آپ کے موبائل میں محفوظ رہتا ہے۔ گوگل سائن ان صرف اکاؤنٹ اور پلان کی تصدیق کے لیے استعمال ہوتا ہے۔"
                            } else {
                                "Your financial records stay stored locally on your device. Google Sign-In is used only for account identity and plan verification."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    BatvioActionButton(
                        text = if (isUrdu) "گوگل کے ساتھ سائن ان کریں" else "Continue with Google",
                        processingText = if (isUrdu) "سائن ان ہو رہا ہے..." else "Signing in...",
                        errorText = if (isUrdu) "دوبارہ کوشش کریں" else "Retry Google Sign-In",
                        actionState = when {
                            isLoading -> BatvioActionState.PROCESSING
                            !errorMessage.isNullOrBlank() -> BatvioActionState.ERROR
                            else -> BatvioActionState.IDLE
                        },
                        onClick = onSignInWithGoogle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_gate_google_sign_in_button"),
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_gate_error_text"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isUrdu) {
                    "اکاؤنٹ سائن ان کے بغیر ایپ کھولی نہیں جا سکتی۔"
                } else {
                    "A Google account is required to continue."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Once-per-day popup shown to active Free Trial users informing them their trial
 * is running and that Paid Plans are Coming Soon.
 */
@Composable
fun DailyTrialPopupDialog(
    isUrdu: Boolean,
    remainingDays: Long?,
    paidPlansComingSoon: Boolean,
    paidPlanDurationDays: Long,
    onDismiss: () -> Unit,
) {
    val days = (remainingDays ?: 0L).coerceAtLeast(0L)
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("daily_trial_popup_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Outlined.AccessTime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = if (isUrdu) "فری ٹرائل جاری ہے" else "Free Trial Active",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isUrdu) {
                        "آپ کا فری ٹرائل پلان چل رہا ہے ($days دن باقی ہیں)۔"
                    } else {
                        "Your Free Trial plan is currently running ($days day${if (days == 1L) "" else "s"} remaining)."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = if (paidPlansComingSoon) {
                        if (isUrdu) {
                            "پیڈ پلان جلد آ رہا ہے (Coming Soon)۔ ابھی آپ مکمل ایپ استعمال کر سکتے ہیں اور آپ کا سارا ڈیٹا محفوظ رہے گا۔"
                        } else {
                            "Paid Plan is Coming Soon! Enjoy full access during your trial — all your financial records stay completely safe."
                        }
                    } else {
                        if (isUrdu) {
                            "پیڈ پلان کی مدت $paidPlanDurationDays دن ہے جسے آپ مائی ممبرشپ سے چیک کر سکتے ہیں۔"
                        } else {
                            "Standard Paid Plan duration is $paidPlanDurationDays days. Check My Membership anytime for details."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("daily_trial_popup_dismiss_button"),
            ) {
                Text(if (isUrdu) "ٹھیک ہے" else "Got It")
            }
        },
    )
}

/**
 * Slim read-only notice banner shown at the top of Personal & Business screens
 * when a Trial or Paid Plan has expired. Existing data stays fully viewable.
 */
@Composable
fun ReadOnlyPlanExpiredBanner(
    isUrdu: Boolean,
    paidPlansComingSoon: Boolean,
    onViewPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clickable(onClick = onViewPlan)
            .testTag("plan_expired_readonly_banner"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = "New entries locked",
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isUrdu) {
                        "پلان ختم ہو گیا — نئی انٹری بند ہے"
                    } else {
                        "Plan Expired — New Entries Locked"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = if (paidPlansComingSoon) {
                        if (isUrdu) "آپ پرانا ڈیٹا دیکھ سکتے ہیں۔ پیڈ پلان جلد آ رہا ہے۔" else "You can view all existing data. Paid Plan coming soon."
                    } else {
                        if (isUrdu) "آپ پرانا ڈیٹا دیکھ سکتے ہیں۔ نئی انٹری کے لیے پیڈ پلان فعال کریں۔" else "You can view all existing data. Activate a Paid Plan to add entries."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                )
            }
            Text(
                text = if (isUrdu) "پلان" else "Plan",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

/**
 * Dialog shown whenever an expired user tries to create a new Personal or Business entry.
 * Existing records are never deleted or hidden.
 */
@Composable
fun PlanExpiredLockDialog(
    isUrdu: Boolean,
    paidPlansComingSoon: Boolean,
    paidPlanDurationDays: Long,
    onOpenMembership: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("plan_expired_lock_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
        },
        title = {
            Text(
                text = if (isUrdu) "نئی انٹری لاک ہے" else "New Entries Locked",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isUrdu) {
                        "آپ کا ٹرائل یا پیڈ پلان مکمل ہو چکا ہے۔ آپ اپنا تمام پرانا ذاتی اور کاروباری ڈیٹا محفوظ طریقے سے دیکھ سکتے ہیں۔"
                    } else {
                        "Your Trial or Paid Plan has expired. All your existing Personal and Business records remain safe and viewable."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = if (paidPlansComingSoon) {
                        if (isUrdu) {
                            "نئی انٹری شامل کرنے کے لیے پیڈ پلان درکار ہے (Paid Plan جلد آ رہا ہے — یا ایڈمن سے رابطہ کریں)۔"
                        } else {
                            "A Paid Plan ($paidPlanDurationDays days) is required to add new entries. Paid Plans are Coming Soon — or contact Admin for manual activation."
                        }
                    } else {
                        if (isUrdu) {
                            "نئی انٹری دوبارہ شروع کرنے کے لیے پیڈ پلان ($paidPlanDurationDays دن) فعال کریں۔"
                        } else {
                            "Activate a Paid Plan ($paidPlanDurationDays days) from My Membership to unlock new entries."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenMembership,
                modifier = Modifier.testTag("plan_expired_open_membership_button"),
            ) {
                Text(if (isUrdu) "مائی ممبرشپ" else "View Membership")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isUrdu) "بند کریں" else "Close")
            }
        },
    )
}
