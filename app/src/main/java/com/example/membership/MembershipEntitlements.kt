package com.example.membership

import kotlin.math.ceil

data class EffectiveMembershipResult(
    val status: MembershipStatus,
    val hasPremiumAccess: Boolean,
    val isLifetime: Boolean,
    val isExpiringSoon: Boolean,
    val remainingDays: Long?,
    val needsOnlineVerification: Boolean,
    val clockTamperDetected: Boolean,
    val offlineNotice: String?,
    val isTrial: Boolean = false,
)

/**
 * Pure domain entitlement and anti-clock-tamper engine.
 * CRITICAL: Never locks, deletes, or hides existing user financial records on expiry or Free tier.
 */
object MembershipEntitlements {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val CLOCK_BACKWARD_TOLERANCE_MS = 10L * 60L * 1000L // 10 minutes tolerance for NTP drift

    /**
     * Estimates trusted "now" using the server-verified timestamp anchored to monotonic elapsedRealtime.
     * Detects backward wall-clock tampering cleanly.
     */
    fun evaluateTrustedTime(
        snapshot: CachedMembershipSnapshot,
        wallNowMillis: Long,
        elapsedNowMillis: Long,
    ): Pair<Long, Boolean> {
        val lastServer = snapshot.lastVerifiedServerMillis
        val lastElapsed = snapshot.lastVerifiedElapsedMillis
        if (lastServer <= 0L) {
            return wallNowMillis to false
        }
        // Only apply monotonic delta if device hasn't rebooted (elapsedNow >= lastElapsed)
        if (elapsedNowMillis >= lastElapsed && lastElapsed > 0L) {
            val monotonicEstimate = lastServer + (elapsedNowMillis - lastElapsed)
            if (wallNowMillis + CLOCK_BACKWARD_TOLERANCE_MS < monotonicEstimate) {
                return monotonicEstimate to true
            }
            return maxOf(wallNowMillis, monotonicEstimate) to false
        }
        // Device rebooted: check if wall clock jumped before last verified server time
        if (wallNowMillis + CLOCK_BACKWARD_TOLERANCE_MS < lastServer) {
            return lastServer to true
        }
        return wallNowMillis to false
    }

    fun evaluate(
        snapshot: CachedMembershipSnapshot,
        wallNowMillis: Long = System.currentTimeMillis(),
        elapsedNowMillis: Long = 0L,
        isOnline: Boolean = true,
    ): EffectiveMembershipResult {
        val (trustedNow, tamperDetected) = evaluateTrustedTime(snapshot, wallNowMillis, elapsedNowMillis)

        val isScheduledSuspendDue = snapshot.scheduledSuspendAtMillis in 1L..trustedNow
        if (snapshot.suspended || snapshot.membershipStatus == MembershipStatus.SUSPENDED || isScheduledSuspendDue) {
            return EffectiveMembershipResult(
                status = MembershipStatus.SUSPENDED,
                hasPremiumAccess = false,
                isLifetime = false,
                isExpiringSoon = false,
                remainingDays = null,
                needsOnlineVerification = false,
                clockTamperDetected = tamperDetected,
                offlineNotice = when {
                    !isOnline && isScheduledSuspendDue -> "Scheduled suspension date reached. All local records remain safe."
                    !isOnline -> "Offline mode: showing last verified status."
                    else -> null
                },
            )
        }

        val offlineElapsed = if (snapshot.lastVerifiedServerMillis > 0L) {
            (trustedNow - snapshot.lastVerifiedServerMillis).coerceAtLeast(0L)
        } else {
            Long.MAX_VALUE
        }
        val graceExceeded = !isOnline && snapshot.lastVerifiedServerMillis > 0L &&
            offlineElapsed > MembershipConstants.OFFLINE_GRACE_MILLIS

        if (snapshot.membershipStatus == MembershipStatus.PREMIUM) {
            if (snapshot.lifetime) {
                return EffectiveMembershipResult(
                    status = MembershipStatus.PREMIUM,
                    hasPremiumAccess = true,
                    isLifetime = true,
                    isExpiringSoon = false,
                    remainingDays = null,
                    needsOnlineVerification = graceExceeded,
                    clockTamperDetected = tamperDetected,
                    offlineNotice = when {
                        tamperDetected -> "Device clock change detected. Reconnect to verify membership."
                        graceExceeded -> "Offline for over 7 days. Reconnect when convenient to verify membership."
                        !isOnline -> "Offline mode: showing cached Lifetime Premium status."
                        else -> null
                    },
                )
            }

            if (snapshot.expiryAtMillis > 0L && trustedNow >= snapshot.expiryAtMillis) {
                return EffectiveMembershipResult(
                    status = MembershipStatus.EXPIRED,
                    hasPremiumAccess = false,
                    isLifetime = false,
                    isExpiringSoon = false,
                    remainingDays = 0L,
                    needsOnlineVerification = !isOnline,
                    clockTamperDetected = tamperDetected,
                    offlineNotice = if (tamperDetected) {
                        "Membership expired based on last verified server time."
                    } else if (!isOnline) {
                        "Premium expired. Reconnect to renew; all your existing records remain safe."
                    } else null,
                )
            }

            val remainingDays = if (snapshot.expiryAtMillis > 0L) {
                val diff = (snapshot.expiryAtMillis - trustedNow).coerceAtLeast(0L)
                ceil(diff.toDouble() / DAY_MS.toDouble()).toLong()
            } else null

            val expiringSoon = remainingDays != null && remainingDays in 1L..MembershipConstants.EXPIRING_SOON_DAYS

            return EffectiveMembershipResult(
                status = MembershipStatus.PREMIUM,
                hasPremiumAccess = !tamperDetected || (snapshot.expiryAtMillis > trustedNow),
                isLifetime = false,
                isExpiringSoon = expiringSoon,
                remainingDays = remainingDays,
                needsOnlineVerification = graceExceeded || tamperDetected,
                clockTamperDetected = tamperDetected,
                offlineNotice = when {
                    tamperDetected -> "Device date looks inaccurate. Reconnect to verify Premium status."
                    graceExceeded -> "Offline verification overdue. Reconnect to refresh Premium status."
                    !isOnline -> "Offline mode: showing cached Premium status."
                    else -> null
                },
            )
        }

        if (snapshot.membershipStatus == MembershipStatus.TRIAL) {
            if (snapshot.trialExpiryAtMillis > 0L && trustedNow >= snapshot.trialExpiryAtMillis) {
                return EffectiveMembershipResult(
                    status = MembershipStatus.EXPIRED,
                    hasPremiumAccess = false,
                    isLifetime = false,
                    isExpiringSoon = false,
                    remainingDays = 0L,
                    needsOnlineVerification = !isOnline,
                    clockTamperDetected = tamperDetected,
                    offlineNotice = if (tamperDetected) {
                        "Your 14-day free trial has ended based on last verified server time."
                    } else if (!isOnline) {
                        "Your 14-day free trial has ended. Your saved records remain completely safe."
                    } else null,
                    isTrial = false,
                )
            }

            val remainingDays = if (snapshot.trialExpiryAtMillis > 0L) {
                val diff = (snapshot.trialExpiryAtMillis - trustedNow).coerceAtLeast(0L)
                ceil(diff.toDouble() / DAY_MS.toDouble()).toLong()
            } else MembershipConstants.TRIAL_DURATION_DAYS

            val expiringSoon = remainingDays in 1L..MembershipConstants.EXPIRING_SOON_DAYS

            return EffectiveMembershipResult(
                status = MembershipStatus.TRIAL,
                hasPremiumAccess = !tamperDetected || (snapshot.trialExpiryAtMillis > trustedNow),
                isLifetime = false,
                isExpiringSoon = expiringSoon,
                remainingDays = remainingDays,
                needsOnlineVerification = graceExceeded || tamperDetected,
                clockTamperDetected = tamperDetected,
                offlineNotice = when {
                    tamperDetected -> "Device date looks inaccurate. Reconnect to verify your free trial."
                    graceExceeded -> "Offline verification overdue. Reconnect to refresh your free trial."
                    !isOnline -> "Offline mode: showing your active 14-day free trial."
                    else -> null
                },
                isTrial = true,
            )
        }

        val offlineMsg = if (!isOnline && snapshot.batvioUserId.isNotBlank()) {
            "Offline mode: showing last known status."
        } else null

        return EffectiveMembershipResult(
            status = snapshot.membershipStatus,
            hasPremiumAccess = false,
            isLifetime = false,
            isExpiringSoon = false,
            remainingDays = null,
            needsOnlineVerification = !isOnline,
            clockTamperDetected = tamperDetected,
            offlineNotice = offlineMsg,
        )
    }

    /**
     * Soft business-profile creation entitlement check:
     * NEVER blocks opening, editing, or viewing any existing Business profiles.
     */
    fun canCreateAdditionalBusinessProfile(
        existingProfileCount: Int,
        entitlement: EffectiveMembershipResult,
    ): Boolean {
        if (entitlement.hasPremiumAccess) return true
        return existingProfileCount < MembershipConstants.FREE_MAX_BUSINESS_PROFILES
    }

    /**
     * Centralized write-lock policy:
     * - Viewing existing Personal & Business data is ALWAYS allowed.
     * - Creating new entries is allowed during active Trial, active Paid Plan, or for Admin.
     * - Creating new entries is LOCKED when Trial or Paid Plan has expired, or account is suspended,
     *   or a user has used their trial and has no active paid plan.
     */
    fun canCreateNewEntry(
        entitlement: EffectiveMembershipResult,
        isAdmin: Boolean = false,
        trialUsed: Boolean = false,
        isProfileLoading: Boolean = false,
    ): Boolean {
        if (isAdmin) return true
        if (entitlement.hasPremiumAccess) return true
        if (isProfileLoading) return true
        return when (entitlement.status) {
            MembershipStatus.EXPIRED,
            MembershipStatus.SUSPENDED,
            MembershipStatus.REJECTED -> false
            MembershipStatus.FREE -> !trialUsed
            MembershipStatus.PENDING -> false
            MembershipStatus.PREMIUM,
            MembershipStatus.TRIAL -> true
        }
    }

    /**
     * Returns true when a user should see the once-per-day Free Trial popup.
     */
    fun shouldShowDailyTrialPopup(
        isSignedIn: Boolean,
        isAdmin: Boolean,
        entitlement: EffectiveMembershipResult,
        lastPopupDay: String,
        todayDayKey: String,
    ): Boolean {
        if (!isSignedIn || isAdmin) return false
        if (!entitlement.isTrial || !entitlement.hasPremiumAccess) return false
        return lastPopupDay != todayDayKey
    }

    fun isScheduledSuspendDue(user: MembershipUser, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val schedMs = user.scheduledSuspendAt?.toDate()?.time ?: 0L
        return !user.suspended && user.statusEnum != MembershipStatus.SUSPENDED && schedMs in 1L..nowMillis
    }

    fun isEffectivelySuspended(user: MembershipUser, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return user.suspended ||
            user.statusEnum == MembershipStatus.SUSPENDED ||
            isScheduledSuspendDue(user, nowMillis)
    }

    fun computeAnalytics(
        users: List<MembershipUser>,
        requests: List<PaymentRequest>,
        nowMillis: Long = System.currentTimeMillis(),
    ): AdminAnalyticsSummary {
        val dayAgo = nowMillis - DAY_MS
        val weekAgo = nowMillis - 7L * DAY_MS
        val monthAgo = nowMillis - 30L * DAY_MS

        var newToday = 0
        var newWeek = 0
        var newMonth = 0
        var active7 = 0
        var freeCount = 0
        var trialCount = 0
        var expiredTrialCount = 0
        var pendingCount = 0
        var premiumCount = 0
        var lifetimeCount = 0
        var expiredCount = 0
        var expiredPremiumCount = 0
        var suspendedCount = 0
        var totalBusinessProfiles = 0L
        var totalAssistantEvents = 0L
        var totalFinanceEvents = 0L
        var totalBusinessEvents = 0L

        users.forEach { user ->
            val regMs = user.registrationDate?.toDate()?.time ?: 0L
            val activeMs = (user.lastActivityDate ?: user.lastActiveAt)?.toDate()?.time ?: 0L
            if (regMs >= dayAgo) newToday++
            if (regMs >= weekAgo) newWeek++
            if (regMs >= monthAgo) newMonth++
            if (activeMs >= weekAgo) active7++

            totalBusinessProfiles += user.businessProfileCount.coerceAtLeast(0L)
            totalAssistantEvents += user.assistantUsageCount.coerceAtLeast(0L)
            totalFinanceEvents += user.financeEntryCount.coerceAtLeast(0L)
            totalBusinessEvents += user.businessEntryCount.coerceAtLeast(0L)

            val expiryMs = user.expiryAt?.toDate()?.time ?: 0L
            val trialExpiryMs = user.trialExpiryAt?.toDate()?.time ?: 0L
            when {
                isEffectivelySuspended(user, nowMillis) -> suspendedCount++
                user.statusEnum == MembershipStatus.PREMIUM && !user.lifetime && expiryMs in 1..nowMillis -> {
                    expiredCount++
                    expiredPremiumCount++
                }
                user.statusEnum == MembershipStatus.PREMIUM -> {
                    premiumCount++
                    if (user.lifetime) lifetimeCount++
                }
                user.statusEnum == MembershipStatus.TRIAL && trialExpiryMs in 1..nowMillis -> {
                    expiredCount++
                    expiredTrialCount++
                }
                user.statusEnum == MembershipStatus.TRIAL -> trialCount++
                user.statusEnum == MembershipStatus.PENDING -> pendingCount++
                user.statusEnum == MembershipStatus.EXPIRED -> {
                    expiredCount++
                    if (user.trialUsed && user.planId.isBlank()) expiredTrialCount++
                    else expiredPremiumCount++
                }
                else -> freeCount++
            }
        }

        val pendingReqCount = requests.count { it.statusEnum == PaymentRequestStatus.PENDING }
        val approvedReqs = requests.filter { it.statusEnum == PaymentRequestStatus.APPROVED }
        val totalRevenue = approvedReqs.sumOf { it.amountPkr }
        val conversion = if (users.isEmpty()) 0.0 else (premiumCount.toDouble() / users.size.toDouble()) * 100.0

        return AdminAnalyticsSummary(
            totalUsers = users.size,
            newToday = newToday,
            newThisWeek = newWeek,
            newThisMonth = newMonth,
            activeLast7Days = active7,
            freeUsers = freeCount,
            trialUsers = trialCount,
            expiredTrialUsers = expiredTrialCount,
            pendingUsers = pendingCount,
            premiumUsers = premiumCount,
            lifetimeUsers = lifetimeCount,
            expiredUsers = expiredCount,
            expiredPremiumUsers = expiredPremiumCount,
            suspendedUsers = suspendedCount,
            pendingRequests = pendingReqCount,
            approvedPayments = approvedReqs.size,
            totalRevenuePkr = totalRevenue,
            conversionRatePercent = conversion,
            totalBusinessProfiles = totalBusinessProfiles,
            assistantUsageEvents = totalAssistantEvents,
            financeEntryEvents = totalFinanceEvents,
            businessEntryEvents = totalBusinessEvents,
        )
    }

    /**
     * Computes expiry timestamp for an approved or manually activated plan.
     * Extends from existing future expiry when renewing an active non-lifetime membership.
     */
    fun computeNewExpiryMillis(
        currentExpiryMillis: Long,
        durationDays: Long,
        lifetime: Boolean,
        nowMillis: Long = System.currentTimeMillis(),
    ): Long? {
        if (lifetime || durationDays <= 0L) return null
        val base = if (currentExpiryMillis > nowMillis) currentExpiryMillis else nowMillis
        return base + durationDays * DAY_MS
    }
}
