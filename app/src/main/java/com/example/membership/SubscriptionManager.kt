package com.example.membership

/**
 * Centralized Subscription Manager for BATVIO.
 * Single source of truth for plan display labels, provider configuration,
 * deduplicated expiration/payment reminder specs, and non-destructive entitlement checks.
 *
 * CRITICAL: Never deletes, hides, or locks existing user financial data when expired or free.
 */
data class SubscriptionStateSummary(
    val effective: EffectiveMembershipResult,
    val displayLabel: String,
    val source: SubscriptionSource,
    val billingCycle: String,
    val paymentProvider: PaymentProviderType,
    val planName: String,
    val expiryMillis: Long,
)

data class DueNotificationSpec(
    val dedupeKey: String,
    val notificationId: Int,
    val type: String,
    val title: String,
    val body: String,
)

object SubscriptionManager {

    const val EVENT_FINANCE_ENTRY = "FINANCE_ENTRY"
    const val EVENT_BUSINESS_ENTRY = "BUSINESS_ENTRY"
    const val EVENT_ASSISTANT_USAGE = "ASSISTANT_USAGE"
    const val EVENT_BUSINESS_PROFILE_CREATED = "BUSINESS_PROFILE_CREATED"

    const val ACTIVITY_LOGIN = "LOGIN"
    const val ACTIVITY_SESSION_RESTORE = "SESSION_RESTORE"
    const val ACTIVITY_LOGOUT = "LOGOUT"
    const val ACTIVITY_SUBSCRIPTION_CHANGE = "SUBSCRIPTION_CHANGE"
    const val ACTIVITY_TRIAL_START = "TRIAL_START"

    fun resolveBillingCycle(planId: String, lifetime: Boolean, isTrial: Boolean): String = when {
        isTrial -> "TRIAL"
        lifetime -> "LIFETIME"
        planId.contains("year", ignoreCase = true) -> "YEARLY"
        planId.contains("month", ignoreCase = true) -> "MONTHLY"
        planId.isNotBlank() -> "CUSTOM"
        else -> "NONE"
    }

    fun resolveDisplayLabel(
        effective: EffectiveMembershipResult,
        source: SubscriptionSource,
        latestRequestStatus: String,
    ): String = when {
        effective.status == MembershipStatus.SUSPENDED -> "Account Suspended"
        effective.isTrial -> "Free Trial"
        effective.status == MembershipStatus.PREMIUM && source == SubscriptionSource.ADMIN_ACTIVATED ->
            "Admin Activated Premium"
        effective.status == MembershipStatus.PREMIUM && source == SubscriptionSource.COMPLIMENTARY ->
            "Admin Activated Premium"
        effective.status == MembershipStatus.PREMIUM -> "Premium Active"
        effective.status == MembershipStatus.PENDING || latestRequestStatus.equals("PENDING", true) ->
            "Payment Pending"
        effective.status == MembershipStatus.REJECTED || latestRequestStatus.equals("REJECTED", true) ->
            "Payment Rejected"
        source == SubscriptionSource.ADMIN_REVOKED -> "Admin Revoked Premium"
        effective.status == MembershipStatus.EXPIRED -> "Premium Expired"
        else -> "Free Member"
    }

    fun evaluateSummary(
        snapshot: CachedMembershipSnapshot,
        sourceRaw: String? = null,
        providerRaw: String? = null,
        wallNowMillis: Long = System.currentTimeMillis(),
        elapsedNowMillis: Long = 0L,
        isOnline: Boolean = true,
    ): SubscriptionStateSummary {
        val effective = MembershipEntitlements.evaluate(
            snapshot = snapshot,
            wallNowMillis = wallNowMillis,
            elapsedNowMillis = elapsedNowMillis,
            isOnline = isOnline,
        )
        val source = when {
            effective.isTrial -> SubscriptionSource.TRIAL
            !sourceRaw.isNullOrBlank() -> SubscriptionSource.fromRaw(sourceRaw)
            effective.status == MembershipStatus.PREMIUM -> SubscriptionSource.PAYMENT_VERIFIED
            else -> SubscriptionSource.FREE
        }
        val billingCycle = resolveBillingCycle(snapshot.planId, effective.isLifetime, effective.isTrial)
        val expiryMillis = if (effective.isTrial || (snapshot.trialUsed && snapshot.planId.isBlank())) {
            snapshot.trialExpiryAtMillis
        } else {
            snapshot.expiryAtMillis
        }
        return SubscriptionStateSummary(
            effective = effective,
            displayLabel = resolveDisplayLabel(effective, source, snapshot.latestRequestStatus),
            source = source,
            billingCycle = billingCycle,
            paymentProvider = PaymentProviderType.fromRaw(providerRaw),
            planName = snapshot.planName.ifBlank {
                if (effective.isTrial) "14-Day Free Trial" else "Free Plan"
            },
            expiryMillis = expiryMillis,
        )
    }

    /**
     * Produces deduplicated reminder specs for ALL Part 2 milestones:
     * - Trial ending in 3 days / tomorrow / expired
     * - Premium expiring in 7 days / 3 days / expired
     * - Payment pending / verification completed
     */
    fun buildDueNotificationSpecs(
        snapshot: CachedMembershipSnapshot,
        entitlement: EffectiveMembershipResult,
        latestRequestId: String = "",
        latestRequestStatus: String = snapshot.latestRequestStatus,
    ): List<DueNotificationSpec> {
        val specs = mutableListOf<DueNotificationSpec>()
        val isTrialLifecycle = entitlement.isTrial || (snapshot.trialUsed && snapshot.planId.isBlank())
        val days = entitlement.remainingDays

        if (isTrialLifecycle && snapshot.trialExpiryAtMillis > 0L) {
            when {
                entitlement.status == MembershipStatus.EXPIRED -> specs += DueNotificationSpec(
                    dedupeKey = "trial_expired_${snapshot.trialExpiryAtMillis}",
                    notificationId = 9401,
                    type = "TRIAL_EXPIRED",
                    title = "Trial Expired",
                    body = "Your 14-day free trial has ended. All your Personal & Business records remain completely safe.",
                )
                entitlement.isTrial && days == 1L -> specs += DueNotificationSpec(
                    dedupeKey = "trial_1d_${snapshot.trialExpiryAtMillis}",
                    notificationId = 9402,
                    type = "TRIAL_ENDING_TOMORROW",
                    title = "Trial Ending Tomorrow",
                    body = "Your 14-day free trial ends tomorrow. Upgrade anytime from My Membership.",
                )
                entitlement.isTrial && days != null && days in 2L..3L -> specs += DueNotificationSpec(
                    dedupeKey = "trial_3d_${snapshot.trialExpiryAtMillis}",
                    notificationId = 9403,
                    type = "TRIAL_ENDING_3D",
                    title = "Trial Ending in $days Days",
                    body = "Upgrade anytime from My Membership to keep unlimited Premium access.",
                )
            }
        } else if (snapshot.expiryAtMillis > 0L && !entitlement.isLifetime) {
            when {
                entitlement.status == MembershipStatus.EXPIRED -> specs += DueNotificationSpec(
                    dedupeKey = "prem_expired_${snapshot.expiryAtMillis}",
                    notificationId = 9404,
                    type = "PREMIUM_EXPIRED",
                    title = "Premium Expired",
                    body = "Your Premium plan has expired. Your saved finance records remain completely safe.",
                )
                entitlement.status == MembershipStatus.PREMIUM && days != null && days in 1L..3L -> specs += DueNotificationSpec(
                    dedupeKey = "prem_3d_${snapshot.expiryAtMillis}",
                    notificationId = 9405,
                    type = "PREMIUM_ENDING_3D",
                    title = "Premium Expiring in $days Day(s)",
                    body = "Renew from My Membership to continue uninterrupted Premium access.",
                )
                entitlement.status == MembershipStatus.PREMIUM && days != null && days in 4L..7L -> specs += DueNotificationSpec(
                    dedupeKey = "prem_7d_${snapshot.expiryAtMillis}",
                    notificationId = 9406,
                    type = "PREMIUM_ENDING_7D",
                    title = "Premium Expiring in $days Days",
                    body = "Your Premium subscription renews manually. Visit My Membership when ready.",
                )
            }
        }

        if (latestRequestId.isNotBlank()) {
            when {
                latestRequestStatus.equals(PaymentRequestStatus.PENDING.name, ignoreCase = true) -> {
                    specs += DueNotificationSpec(
                        dedupeKey = "pay_pending_$latestRequestId",
                        notificationId = 9407,
                        type = "PAYMENT_PENDING",
                        title = "Payment Verification Pending",
                        body = "Your payment request is waiting for Admin verification.",
                    )
                }
                latestRequestStatus.equals(PaymentRequestStatus.APPROVED.name, ignoreCase = true) -> {
                    specs += DueNotificationSpec(
                        dedupeKey = "pay_verified_$latestRequestId",
                        notificationId = 9408,
                        type = "PAYMENT_VERIFIED",
                        title = "Payment Verified",
                        body = "Your payment was verified and Premium access is now active.",
                    )
                }
            }
        }
        return specs
    }

    /**
     * Soft centralized entitlement check: never blocks viewing/editing existing records.
     */
    fun canCreateBusinessProfile(existingCount: Int, entitlement: EffectiveMembershipResult): Boolean =
        MembershipEntitlements.canCreateAdditionalBusinessProfile(existingCount, entitlement)
}
