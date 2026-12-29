package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AssistantMessage
import com.example.assistant.BatvioAssistantHistoryStore
import com.example.membership.CachedMembershipSnapshot
import com.example.membership.MembershipConstants
import com.example.membership.MembershipEntitlements
import com.example.membership.MembershipPrefsStore
import com.example.membership.MembershipStatus
import com.example.membership.MembershipUser
import com.example.util.deduplicateByStableId
import com.example.util.indexedStableKey
import com.example.util.withUniqueStableKeys
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class Part1FixesAndTrialRobolectricTest {

    @Test
    fun duplicateNumericIdsProduceUniqueStableKeys() {
        val rawIds = listOf(1L, 2L, 2L, 3L, 2L)
        val keyed = rawIds.withUniqueStableKeys("tx") { it.toString() }
        val keys = keyed.map { it.stableKey }

        assertEquals(rawIds.size, keys.toSet().size)
        assertEquals(listOf("tx_1", "tx_2", "tx_2_dup_1", "tx_3", "tx_2_dup_2"), keys)

        val deduped = rawIds.deduplicateByStableId { it }
        assertEquals(listOf(1L, 2L, 3L), deduped)
    }

    @Test
    fun blankAndDuplicateDocIdsProduceUniqueIndexedKeys() {
        val docIds = listOf("", "", "req_abc", "req_abc")
        val keys = docIds.mapIndexed { idx, id -> indexedStableKey("req", id, idx) }

        assertEquals(docIds.size, keys.toSet().size)
        assertEquals(listOf("req_idx_0", "req_idx_1", "req_req_abc_2", "req_req_abc_3"), keys)
    }

    @Test
    fun assistantHistoryStoreDeduplicatesCollidingIdsOnLoad() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val key = "test_dup_keys"
        BatvioAssistantHistoryStore.clear(app, key)

        val messages = listOf(
            AssistantMessage(id = 2L, isUser = false, text = "First reply"),
            AssistantMessage(id = 2L, isUser = false, text = "Colliding reply"),
            AssistantMessage(id = 2L, isUser = true, text = "Another colliding msg"),
        )
        BatvioAssistantHistoryStore.save(app, key, messages)
        val reloaded = BatvioAssistantHistoryStore.load(app, key)

        assertEquals(3, reloaded.size)
        assertEquals(3, reloaded.map { it.id }.toSet().size)
        BatvioAssistantHistoryStore.clear(app, key)
    }

    @Test
    fun trialEntitlementIsActiveExpiringSoonAndExpiresCleanly() {
        val dayMs = 24L * 60L * 60L * 1000L
        val start = 1_700_000_000_000L
        val expiry = start + MembershipConstants.TRIAL_DURATION_MILLIS
        val snapshot = CachedMembershipSnapshot(
            uid = "uid_trial_1",
            batvioUserId = "BAT-100001",
            email = "trial@example.com",
            membershipStatus = MembershipStatus.TRIAL,
            trialUsed = true,
            trialStartAtMillis = start,
            trialExpiryAtMillis = expiry,
            lastVerifiedServerMillis = start,
            lastVerifiedElapsedMillis = 10_000L,
        )

        // Day 0: full access, 14 days remaining
        val active = MembershipEntitlements.evaluate(snapshot, wallNowMillis = start, elapsedNowMillis = 10_000L, isOnline = true)
        assertEquals(MembershipStatus.TRIAL, active.status)
        assertTrue(active.isTrial)
        assertTrue(active.hasPremiumAccess)
        assertFalse(active.isExpiringSoon)
        assertEquals(14L, active.remainingDays)
        assertTrue(MembershipEntitlements.canCreateAdditionalBusinessProfile(5, active))

        // Day 12: expiring soon, 2 days left
        val day12 = start + 12L * dayMs
        val soon = MembershipEntitlements.evaluate(snapshot, wallNowMillis = day12, elapsedNowMillis = 10_000L + 12L * dayMs, isOnline = false)
        assertEquals(MembershipStatus.TRIAL, soon.status)
        assertTrue(soon.isTrial)
        assertTrue(soon.hasPremiumAccess)
        assertTrue(soon.isExpiringSoon)
        assertEquals(2L, soon.remainingDays)

        // Day 15: expired, no premium access, safe offline notice
        val day15 = start + 15L * dayMs
        val expired = MembershipEntitlements.evaluate(snapshot, wallNowMillis = day15, elapsedNowMillis = 10_000L + 15L * dayMs, isOnline = false)
        assertEquals(MembershipStatus.EXPIRED, expired.status)
        assertFalse(expired.isTrial)
        assertFalse(expired.hasPremiumAccess)
        assertEquals(0L, expired.remainingDays)
        assertTrue(expired.offlineNotice.orEmpty().contains("safe", ignoreCase = true))
        assertFalse(MembershipEntitlements.canCreateAdditionalBusinessProfile(2, expired))

        // Anti-clock-tamper: wall clock rolled back to day 1 while monotonic elapsed is day 15 -> STILL EXPIRED
        val tampered = MembershipEntitlements.evaluate(
            snapshot = snapshot,
            wallNowMillis = start + dayMs,
            elapsedNowMillis = 10_000L + 15L * dayMs,
            isOnline = false,
        )
        assertTrue(tampered.clockTamperDetected)
        assertEquals(MembershipStatus.EXPIRED, tampered.status)
        assertFalse(tampered.hasPremiumAccess)
    }

    @Test
    fun analyticsCountsActiveAndExpiredTrialUsersCorrectly() {
        val now = 1_700_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val users = listOf(
            MembershipUser(
                uid = "u1",
                membershipStatus = MembershipStatus.TRIAL.name,
                trialUsed = true,
                trialExpiryAt = Timestamp(Date(now + 10L * dayMs)),
                registrationDate = Timestamp(Date(now)),
                lastActiveAt = Timestamp(Date(now)),
            ),
            MembershipUser(
                uid = "u2",
                membershipStatus = MembershipStatus.TRIAL.name,
                trialUsed = true,
                trialExpiryAt = Timestamp(Date(now - 2L * dayMs)),
                registrationDate = Timestamp(Date(now - 16L * dayMs)),
                lastActiveAt = Timestamp(Date(now - 3L * dayMs)),
            ),
        )
        val summary = MembershipEntitlements.computeAnalytics(users, emptyList(), nowMillis = now)
        assertEquals(2, summary.totalUsers)
        assertEquals(1, summary.trialUsers)
        assertEquals(1, summary.expiredUsers)
    }

    @Test
    fun membershipPrefsStorePersistsPhotoUrlAndTrialMetadataAcrossReloadAndClearsOnLogout() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val store = MembershipPrefsStore(app)
        val now = 1_700_000_000_000L
        val expiry = now + MembershipConstants.TRIAL_DURATION_MILLIS
        val user = MembershipUser(
            uid = "firebase_uid_99",
            batvioUserId = "BAT-100099",
            email = "member@example.com",
            displayName = "Ali",
            photoUrl = "https://example.com/avatar.png",
            membershipStatus = MembershipStatus.TRIAL.name,
            planName = "14-Day Free Trial",
            trialUsed = true,
            trialStartAt = Timestamp(Date(now)),
            trialExpiryAt = Timestamp(Date(expiry)),
            registrationDate = Timestamp(Date(now)),
        )

        store.saveFromRemote(user, serverVerifiedMillis = now, elapsedRealtimeMillis = 5000L)
        val restored = store.snapshotFlow.first()
        assertEquals("firebase_uid_99", restored.uid)
        assertEquals("BAT-100099", restored.batvioUserId)
        assertEquals("https://example.com/avatar.png", restored.photoUrl)
        assertEquals(MembershipStatus.TRIAL, restored.membershipStatus)
        assertTrue(restored.trialUsed)
        assertEquals(now, restored.trialStartAtMillis)
        assertEquals(expiry, restored.trialExpiryAtMillis)

        store.clearSessionMetadata()
        val cleared = store.snapshotFlow.first()
        assertEquals("", cleared.uid)
        assertEquals("", cleared.photoUrl)
        assertEquals(MembershipStatus.FREE, cleared.membershipStatus)
        assertFalse(cleared.trialUsed)
    }
}
