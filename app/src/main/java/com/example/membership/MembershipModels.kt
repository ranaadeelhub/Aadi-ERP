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
}

enum class MembershipStatus(val label: String) {
    FREE("Free Member"),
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

@Keep
@IgnoreExtraProperties
data class MembershipUser(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val batvioUserId: String = "",
    val email: String = "",
    val displayName: String = "",
    val membershipStatus: String = MembershipStatus.FREE.name,
    val planId: String = "",
    val planName: String = "",
    val lifetime: Boolean = false,
    val suspended: Boolean = false,
    val activatedAt: Timestamp? = null,
    val expiryAt: Timestamp? = null,
    val latestRequestId: String = "",
    val latestRequestStatus: String = "",
    val registrationDate: Timestamp? = null,
    val lastActiveAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val statusEnum: MembershipStatus get() = MembershipStatus.fromRaw(membershipStatus)
}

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
    val membershipStatus: MembershipStatus = MembershipStatus.FREE,
    val planId: String = "",
    val planName: String = "",
    val lifetime: Boolean = false,
    val suspended: Boolean = false,
    val registrationDateMillis: Long = 0L,
    val activatedAtMillis: Long = 0L,
    val expiryAtMillis: Long = 0L,
    val latestRequestStatus: String = "",
    val lastVerifiedServerMillis: Long = 0L,
    val lastVerifiedElapsedMillis: Long = 0L,
    val lastExpiryNotifiedKey: String = "",
)

data class AdminAnalyticsSummary(
    val totalUsers: Int = 0,
    val newToday: Int = 0,
    val newThisWeek: Int = 0,
    val newThisMonth: Int = 0,
    val activeLast7Days: Int = 0,
    val freeUsers: Int = 0,
    val pendingUsers: Int = 0,
    val premiumUsers: Int = 0,
    val lifetimeUsers: Int = 0,
    val expiredUsers: Int = 0,
    val suspendedUsers: Int = 0,
    val pendingRequests: Int = 0,
    val approvedPayments: Int = 0,
    val totalRevenuePkr: Long = 0L,
    val conversionRatePercent: Double = 0.0,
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
