package com.example

import com.example.membership.CachedMembershipSnapshot
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUser
import com.example.membership.PaymentRequest
import com.example.membership.PaymentRequestStatus
import com.example.membership.formatBatvioUserId
import com.example.membership.normalizeTransactionRef
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatvioMembershipRobolectricTest {

    private val dayMs = 24L * 60L * 60L * 1000L

    @Test
    fun userIdAndTransactionRefFormattingWork() {
        assertEquals("BAT-100001", formatBatvioUserId(1L))
        assertEquals("BAT-100042", formatBatvioUserId(100042L))
        assertEquals("jc987654321", normalizeTransactionRef("JC-987 654-321!"))
    }

    @Test
    fun lifetimePremiumNeverExpiresAndGrantsAccess() {
        val now = 1_800_000_000_000L
        val snap = CachedMembershipSnapshot(
            uid = "u1",
            batvioUserId = "BAT-100001",
            membershipStatus = MembershipStatus.PREMIUM,
            lifetime = true,
            lastVerifiedServerMillis = now,
            lastVerifiedElapsedMillis = 10_000L,
        )
        val result = MembershipEntitlements.evaluate(snap, wallNowMillis = now + 400L * dayMs, elapsedNowMillis = 10_000L + 400L * dayMs, isOnline = true)
        assertEquals(MembershipStatus.PREMIUM, result.status)
        assertTrue(result.hasPremiumAccess)
        assertTrue(result.isLifetime)
        assertNull(result.remainingDays)
    }

    @Test
    fun expiredMembershipRevertsWithoutLockingExistingBusinessProfiles() {
        val now = 1_800_000_000_000L
        val snap = CachedMembershipSnapshot(
            uid = "u2",
            batvioUserId = "BAT-100002",
            membershipStatus = MembershipStatus.PREMIUM,
            lifetime = false,
            expiryAtMillis = now - dayMs,
            lastVerifiedServerMillis = now - 5L * dayMs,
            lastVerifiedElapsedMillis = 1000L,
        )
        val result = MembershipEntitlements.evaluate(snap, wallNowMillis = now, elapsedNowMillis = 1000L + 5L * dayMs, isOnline = true)
        assertEquals(MembershipStatus.EXPIRED, result.status)
        assertFalse(result.hasPremiumAccess)
        // Soft creation check allows first 2 profiles, blocks 3rd creation without deleting existing records
        assertTrue(MembershipEntitlements.canCreateAdditionalBusinessProfile(1, result))
        assertFalse(MembershipEntitlements.canCreateAdditionalBusinessProfile(2, result))
    }

    @Test
    fun backwardClockTamperIsDetectedAgainstServerAnchor() {
        val serverNow = 1_800_000_000_000L
        val expiry = serverNow + 5L * dayMs
        val snap = CachedMembershipSnapshot(
            uid = "u3",
            batvioUserId = "BAT-100003",
            membershipStatus = MembershipStatus.PREMIUM,
            lifetime = false,
            expiryAtMillis = expiry,
            lastVerifiedServerMillis = serverNow,
            lastVerifiedElapsedMillis = 50_000L,
        )
        // User turned device clock backward by 30 days, while monotonic clock advanced 10 days (past expiry!)
        val result = MembershipEntitlements.evaluate(
            snapshot = snap,
            wallNowMillis = serverNow - 30L * dayMs,
            elapsedNowMillis = 50_000L + 10L * dayMs,
            isOnline = false,
        )
        assertTrue(result.clockTamperDetected)
        assertEquals(MembershipStatus.EXPIRED, result.status)
        assertFalse(result.hasPremiumAccess)
    }

    @Test
    fun offlineGracePeriodRequestsOnlineCheckAfterSevenDays() {
        val serverNow = 1_800_000_000_000L
        val snap = CachedMembershipSnapshot(
            uid = "u4",
            batvioUserId = "BAT-100004",
            membershipStatus = MembershipStatus.PREMIUM,
            lifetime = false,
            expiryAtMillis = serverNow + 30L * dayMs,
            lastVerifiedServerMillis = serverNow,
            lastVerifiedElapsedMillis = 1_000L,
        )
        val result = MembershipEntitlements.evaluate(
            snapshot = snap,
            wallNowMillis = serverNow + 8L * dayMs,
            elapsedNowMillis = 1_000L + 8L * dayMs,
            isOnline = false,
        )
        assertEquals(MembershipStatus.PREMIUM, result.status)
        assertTrue(result.needsOnlineVerification)
        assertTrue(result.offlineNotice != null)
    }

    @Test
    fun renewalExtendsFromExistingFutureExpiryAndComputesAnalytics() {
        val now = 1_800_000_000_000L
        val futureExpiry = now + 10L * dayMs
        val extended = MembershipEntitlements.computeNewExpiryMillis(futureExpiry, 30L, false, now)
        assertEquals(futureExpiry + 30L * dayMs, extended)
        assertNull(MembershipEntitlements.computeNewExpiryMillis(futureExpiry, 0L, true, now))

        val users = listOf(
            MembershipUser(
                uid = "a",
                batvioUserId = "BAT-100001",
                membershipStatus = MembershipStatus.PREMIUM.name,
                lifetime = true,
                registrationDate = Timestamp(Date(now - 2 * 60 * 60 * 1000L)),
                lastActiveAt = Timestamp(Date(now)),
            ),
            MembershipUser(
                uid = "b",
                batvioUserId = "BAT-100002",
                membershipStatus = MembershipStatus.FREE.name,
                registrationDate = Timestamp(Date(now - 40L * dayMs)),
                lastActiveAt = Timestamp(Date(now - 20L * dayMs)),
            ),
        )
        val requests = listOf(
            PaymentRequest(docId = "r1", amountPkr = 1500L, status = PaymentRequestStatus.APPROVED.name),
            PaymentRequest(docId = "r2", amountPkr = 500L, status = PaymentRequestStatus.PENDING.name),
        )
        val stats = MembershipEntitlements.computeAnalytics(users, requests, nowMillis = now)
        assertEquals(2, stats.totalUsers)
        assertEquals(1, stats.newToday)
        assertEquals(1, stats.activeLast7Days)
        assertEquals(1, stats.premiumUsers)
        assertEquals(1, stats.lifetimeUsers)
        assertEquals(1, stats.pendingRequests)
        assertEquals(1500L, stats.totalRevenuePkr)
        assertEquals(50.0, stats.conversionRatePercent, 0.01)
    }
}
