package com.example.membership

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

object MembershipConstants {
    const val ADMIN_EMAIL = "ranaadeelhub@gmail.com"
    const val FIRST_USER_SEQ = 100001L
    const val MAX_PROOF_BASE64_CHARS = 340_000
    const val OFFLINE_GRACE_MILLIS = 7L * 24L * 60L * 60L * 1000L
    const val EXPIRING_SOON_DAYS = 3L
    const val PAYMENT_SETTINGS_DOC = "paymentSettings"
    const val USER_COUNTER_DOC = "users"
    const val FREE_MAX_BUSINESS_PROFILES = 2
    const val TRIAL_DURATION_DAYS = 14L
    const val TRIAL_DURATION_MILLIS = TRIAL_DURATION_DAYS * 24L * 60L * 60L * 1000L
    const val APP_SETTINGS_DOC = "global"
}

enum class SubscriptionSource(val label: String) {
    FREE("Free"),
    TRIAL("Free Trial"),
    PAYMENT_VERIFIED("Payment Verified"),
    ADMIN_ACTIVATED("Admin Activated Premium"),
    ADMIN_REVOKED("Admin Revoked Premium"),
    COMPLIMENTARY("Complimentary Access");

    companion object {
        fun fromRaw(raw: String?): SubscriptionSource =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FREE
    }
}

enum class PaymentProviderType(val label: String) {
    MANUAL_VERIFICATION("Manual Verification (Bank / JazzCash / Easypaisa)"),
    GOOGLE_PLAY_FUTURE("Google Play Billing (Future Integration)"),
    GATEWAY_FUTURE("External Payment Gateway (Future Integration)");

    companion object {
        fun fromRaw(raw: String?): PaymentProviderType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MANUAL_VERIFICATION
    }
}

enum class MembershipStatus(val label: String) {
    FREE("Free Member"),
    TRIAL("Free Trial"),
    PENDING("Payment Pending"),
    PREMIUM("Premium Active"),
    EXPIRED("Premium Expired"),
    REJECTED("Payment Rejected"),
    SUSPENDED("Account Suspended");

    companion object {
        fun fromRaw(raw: String?): MembershipStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FREE
    }
}

enum class PaymentMethod(val label: String, val shortLabel: String) {
    BANK_TRANSFER("Bank Transfer", "Bank"),
    JAZZCASH("JazzCash", "JazzCash"),
    EASYPAISA("Easypaisa", "Easypaisa");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BANK_TRANSFER
    }
}

enum class PaymentRequestStatus(val label: String) {
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): PaymentRequestStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class AdminAccessStatus(val label: String) {
    IDLE("Not Checked"),
    CHECKING("Verifying Access"),
    AUTHORIZED("Authorized"),
    NOT_FOUND("Not Assigned"),
    INACTIVE("Role Inactive"),
    INVALID_ROLE("Unsupported Role"),
    PERMISSION_DENIED("Permission Denied"),
    NETWORK_ERROR("Connection Error"),
    CONFIG_ERROR("Configuration Error"),
}

data class AdminAccessCheckResult(
    val isAdmin: Boolean = false,
    val role: String = "",
    val status: AdminAccessStatus = AdminAccessStatus.IDLE,
    val message: String = "",
    val checkedUid: String = "",
    val projectId: String = "",
    val databaseId: String = "",
)

@Keep
@IgnoreExtraProperties
data class MembershipUser(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val batvioUserId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val membershipStatus: String = MembershipStatus.FREE.name,
    val planId: String = "",
    val planName: String = "",
    val lifetime: Boolean = false,
    val suspended: Boolean = false,
    val suspendReason: String = "",
    val scheduledSuspendAt: Timestamp? = null,
    val trialUsed: Boolean = false,
    val trialStartAt: Timestamp? = null,
    val trialExpiryAt: Timestamp? = null,
    val activatedAt: Timestamp? = null,
    val expiryAt: Timestamp? = null,
    val latestRequestId: String = "",
    val latestRequestStatus: String = "",
    val subscriptionSource: String = SubscriptionSource.FREE.name,
    val financeEntryCount: Long = 0L,
    val businessEntryCount: Long = 0L,
    val businessProfileCount: Long = 0L,
    val assistantUsageCount: Long = 0L,
    val lastActivityDate: Timestamp? = null,
    val registrationDate: Timestamp? = null,
    val lastActiveAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val statusEnum: MembershipStatus get() = MembershipStatus.fromRaw(membershipStatus)
    val sourceEnum: SubscriptionSource get() = SubscriptionSource.fromRaw(subscriptionSource)
}

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val batvioUserId: String = "",
    val status: String = MembershipStatus.FREE.name,
    val source: String = SubscriptionSource.FREE.name,
    val planId: String = "",
    val planName: String = "",
    val billingCycle: String = "NONE", // TRIAL, MONTHLY, YEARLY, LIFETIME, CUSTOM, NONE
    val paymentProvider: String = PaymentProviderType.MANUAL_VERIFICATION.name,
    val lifetime: Boolean = false,
    val trialStartAt: Timestamp? = null,
    val trialExpiryAt: Timestamp? = null,
    val activatedAt: Timestamp? = null,
    val expiryAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UsageEventEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val eventType: String = "", // FINANCE_ENTRY, BUSINESS_ENTRY, ASSISTANT_USAGE, BUSINESS_PROFILE_CREATED
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AccountActivityEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val eventType: String = "", // LOGIN, SESSION_RESTORE, LOGOUT, SUBSCRIPTION_CHANGE, TRIAL_START
    val detail: String = "",
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppNotificationEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val dedupeKey: String = "",
    val type: String = "",
    val title: String = "",
    val body: String = "",
    val read: Boolean = false,
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminRoleEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val role: String = "ADMIN", // OWNER, ADMIN
    val active: Boolean = false,
    val grantedBy: String = "",
    val grantedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminAuditLogEntry(
    @DocumentId val docId: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val targetUid: String = "",
    val targetBatvioId: String = "",
    val action: String = "",
    val previousStatus: String = "",
    val newStatus: String = "",
    val reason: String = "",
    val details: String = "",
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppSettingsConfig(
    @DocumentId val docId: String = "",
    val paymentProvider: String = PaymentProviderType.MANUAL_VERIFICATION.name,
    val trialDurationDays: Long = MembershipConstants.TRIAL_DURATION_DAYS,
    val paidPlanDurationDays: Long = 30L,
    val paidPlansComingSoon: Boolean = true,
    val manualVerificationEnabled: Boolean = true,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MembershipPlan(
    @DocumentId val docId: String = "",
    val planId: String = "",
    val name: String = "",
    val description: String = "",
    val pricePkr: Long = 0L,
    val durationDays: Long = 30L,
    val lifetime: Boolean = false,
    val features: List<String> = emptyList(),
    val active: Boolean = true,
    val sortOrder: Long = 0L,
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PaymentSettings(
    @DocumentId val docId: String = "",
    val bankName: String = "",
    val accountTitle: String = "",
    val accountNumberIban: String = "",
    val jazzCashNumber: String = "",
    val easypaisaNumber: String = "",
    val instructions: String = "",
    val contactPhone: String = "",
    val contactEmail: String = MembershipConstants.ADMIN_EMAIL,
    val contactNote: String = "Share your BATVIO User ID when contacting Admin for payment verification.",
    val updatedBy: String = "",
    val updatedAt: Timestamp? = null,
) {
    val hasBankConfigured: Boolean
        get() = bankName.isNotBlank() && accountTitle.isNotBlank() && accountNumberIban.isNotBlank()
    val hasJazzCashConfigured: Boolean
        get() = jazzCashNumber.isNotBlank()
    val hasEasypaisaConfigured: Boolean
        get() = easypaisaNumber.isNotBlank()
}

@Keep
@IgnoreExtraProperties
data class PaymentRequest(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val batvioUserId: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val planId: String = "",
    val planName: String = "",
    val amountPkr: Long = 0L,
    val method: String = PaymentMethod.BANK_TRANSFER.name,
    val transactionRef: String = "",
    val normalizedRef: String = "",
    val hasScreenshot: Boolean = false,
    val status: String = PaymentRequestStatus.PENDING.name,
    val reviewedBy: String = "",
    val rejectReason: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val reviewedAt: Timestamp? = null,
) {
    val methodEnum: PaymentMethod get() = PaymentMethod.fromRaw(method)
    val statusEnum: PaymentRequestStatus get() = PaymentRequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class MembershipHistoryEntry(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val batvioUserId: String = "",
    val action: String = "",
    val previousStatus: String = "",
    val newStatus: String = "",
    val planName: String = "",
    val note: String = "",
    val actorEmail: String = "",
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminLogEntry(
    @DocumentId val docId: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetUid: String = "",
    val targetBatvioId: String = "",
    val details: String = "",
    val createdAt: Timestamp? = null,
)

data class CachedMembershipSnapshot(
    val uid: String = "",
    val batvioUserId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val membershipStatus: MembershipStatus = MembershipStatus.FREE,
    val planId: String = "",
    val planName: String = "",
    val lifetime: Boolean = false,
    val suspended: Boolean = false,
    val scheduledSuspendAtMillis: Long = 0L,
    val trialUsed: Boolean = false,
    val trialStartAtMillis: Long = 0L,
    val trialExpiryAtMillis: Long = 0L,
    val registrationDateMillis: Long = 0L,
    val activatedAtMillis: Long = 0L,
    val expiryAtMillis: Long = 0L,
    val latestRequestStatus: String = "",
    val lastVerifiedServerMillis: Long = 0L,
    val lastVerifiedElapsedMillis: Long = 0L,
    val lastExpiryNotifiedKey: String = "",
    val lastTrialPopupDay: String = "",
)

data class AdminAnalyticsSummary(
    val totalUsers: Int = 0,
    val newToday: Int = 0,
    val newThisWeek: Int = 0,
    val newThisMonth: Int = 0,
    val activeLast7Days: Int = 0,
    val freeUsers: Int = 0,
    val trialUsers: Int = 0,
    val expiredTrialUsers: Int = 0,
    val pendingUsers: Int = 0,
    val premiumUsers: Int = 0,
    val lifetimeUsers: Int = 0,
    val expiredUsers: Int = 0,
    val expiredPremiumUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val pendingRequests: Int = 0,
    val approvedPayments: Int = 0,
    val totalRevenuePkr: Long = 0L,
    val conversionRatePercent: Double = 0.0,
    val totalBusinessProfiles: Long = 0L,
    val assistantUsageEvents: Long = 0L,
    val financeEntryEvents: Long = 0L,
    val businessEntryEvents: Long = 0L,
)

fun normalizeTransactionRef(raw: String): String =
    raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

fun formatBatvioUserId(seq: Long): String = "BAT-${seq.coerceAtLeast(MembershipConstants.FIRST_USER_SEQ)}"

fun defaultPlanTemplates(adminEmail: String = MembershipConstants.ADMIN_EMAIL): List<MembershipPlan> = listOf(
    MembershipPlan(
        planId = "monthly",
        name = "Monthly Premium",
        description = "Flexible 30-day Premium access for Personal & Business finance.",
        pricePkr = 0L,
        durationDays = 30L,
        lifetime = false,
        features = listOf(
            "Unlimited Business profiles",
            "Advanced reports & premium themes",
            "Priority manual support",
        ),
        active = true,
        sortOrder = 1L,
        updatedBy = adminEmail,
    ),
    MembershipPlan(
        planId = "yearly",
        name = "Yearly Premium",
        description = "Best value 365-day Premium access with annual savings.",
        pricePkr = 0L,
        durationDays = 365L,
        lifetime = false,
        features = listOf(
            "Everything in Monthly Premium",
            "Unlimited Business profiles",
            "Annual renewal reminder",
        ),
        active = true,
        sortOrder = 2L,
        updatedBy = adminEmail,
    ),
    MembershipPlan(
        planId = "lifetime",
        name = "Lifetime Premium",
        description = "One-time payment with no expiry date.",
        pricePkr = 0L,
        durationDays = 0L,
        lifetime = true,
        features = listOf(
            "All Premium features permanently",
            "No recurring renewals",
            "Priority APK update support",
        ),
        active = true,
        sortOrder = 3L,
        updatedBy = adminEmail,
    ),
)
