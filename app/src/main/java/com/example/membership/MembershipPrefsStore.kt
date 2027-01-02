package com.example.membership

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.membershipDataStore by preferencesDataStore(name = "batvio_membership_cache")

/**
 * Local DataStore cache storing ONLY membership metadata (never private financial records)
 * so offline Personal Finance and Business usage stays instant and uninterrupted.
 */
class MembershipPrefsStore(private val context: Context) {

    private object Keys {
        val UID = stringPreferencesKey("uid")
        val BATVIO_ID = stringPreferencesKey("batvio_user_id")
        val EMAIL = stringPreferencesKey("email")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val PHOTO_URL = stringPreferencesKey("photo_url")
        val STATUS = stringPreferencesKey("membership_status")
        val PLAN_ID = stringPreferencesKey("plan_id")
        val PLAN_NAME = stringPreferencesKey("plan_name")
        val LIFETIME = booleanPreferencesKey("lifetime")
        val SUSPENDED = booleanPreferencesKey("suspended")
        val SCHEDULED_SUSPEND_AT = longPreferencesKey("scheduled_suspend_at_millis")
        val TRIAL_USED = booleanPreferencesKey("trial_used")
        val TRIAL_START_AT = longPreferencesKey("trial_start_at_millis")
        val TRIAL_EXPIRY_AT = longPreferencesKey("trial_expiry_at_millis")
        val REG_DATE = longPreferencesKey("registration_date_millis")
        val ACTIVATED_AT = longPreferencesKey("activated_at_millis")
        val EXPIRY_AT = longPreferencesKey("expiry_at_millis")
        val LATEST_REQ_STATUS = stringPreferencesKey("latest_request_status")
        val LAST_VERIFIED_SERVER = longPreferencesKey("last_verified_server_millis")
        val LAST_VERIFIED_ELAPSED = longPreferencesKey("last_verified_elapsed_millis")
        val LAST_EXPIRY_NOTIFIED = stringPreferencesKey("last_expiry_notified_key")
        val LAST_TRIAL_POPUP_DAY = stringPreferencesKey("last_trial_popup_day")
    }

    val snapshotFlow: Flow<CachedMembershipSnapshot> = context.membershipDataStore.data.map { prefs ->
        CachedMembershipSnapshot(
            uid = prefs[Keys.UID].orEmpty(),
            batvioUserId = prefs[Keys.BATVIO_ID].orEmpty(),
            email = prefs[Keys.EMAIL].orEmpty(),
            displayName = prefs[Keys.DISPLAY_NAME].orEmpty(),
            photoUrl = prefs[Keys.PHOTO_URL].orEmpty(),
            membershipStatus = MembershipStatus.fromRaw(prefs[Keys.STATUS]),
            planId = prefs[Keys.PLAN_ID].orEmpty(),
            planName = prefs[Keys.PLAN_NAME].orEmpty(),
            lifetime = prefs[Keys.LIFETIME] ?: false,
            suspended = prefs[Keys.SUSPENDED] ?: false,
            scheduledSuspendAtMillis = prefs[Keys.SCHEDULED_SUSPEND_AT] ?: 0L,
            trialUsed = prefs[Keys.TRIAL_USED] ?: false,
            trialStartAtMillis = prefs[Keys.TRIAL_START_AT] ?: 0L,
            trialExpiryAtMillis = prefs[Keys.TRIAL_EXPIRY_AT] ?: 0L,
            registrationDateMillis = prefs[Keys.REG_DATE] ?: 0L,
            activatedAtMillis = prefs[Keys.ACTIVATED_AT] ?: 0L,
            expiryAtMillis = prefs[Keys.EXPIRY_AT] ?: 0L,
            latestRequestStatus = prefs[Keys.LATEST_REQ_STATUS].orEmpty(),
            lastVerifiedServerMillis = prefs[Keys.LAST_VERIFIED_SERVER] ?: 0L,
            lastVerifiedElapsedMillis = prefs[Keys.LAST_VERIFIED_ELAPSED] ?: 0L,
            lastExpiryNotifiedKey = prefs[Keys.LAST_EXPIRY_NOTIFIED].orEmpty(),
            lastTrialPopupDay = prefs[Keys.LAST_TRIAL_POPUP_DAY].orEmpty(),
        )
    }

    suspend fun saveFromRemote(
        user: MembershipUser,
        serverVerifiedMillis: Long = System.currentTimeMillis(),
        elapsedRealtimeMillis: Long = SystemClock.elapsedRealtime(),
    ) {
        context.membershipDataStore.edit { prefs ->
            prefs[Keys.UID] = user.uid
            prefs[Keys.BATVIO_ID] = user.batvioUserId
            prefs[Keys.EMAIL] = user.email
            prefs[Keys.DISPLAY_NAME] = user.displayName
            prefs[Keys.PHOTO_URL] = user.photoUrl
            prefs[Keys.STATUS] = user.statusEnum.name
            prefs[Keys.PLAN_ID] = user.planId
            prefs[Keys.PLAN_NAME] = user.planName
            prefs[Keys.LIFETIME] = user.lifetime
            prefs[Keys.SUSPENDED] = user.suspended
            prefs[Keys.SCHEDULED_SUSPEND_AT] = user.scheduledSuspendAt?.toDate()?.time ?: 0L
            prefs[Keys.TRIAL_USED] = user.trialUsed
            prefs[Keys.TRIAL_START_AT] = user.trialStartAt?.toDate()?.time ?: 0L
            prefs[Keys.TRIAL_EXPIRY_AT] = user.trialExpiryAt?.toDate()?.time ?: 0L
            prefs[Keys.REG_DATE] = user.registrationDate?.toDate()?.time ?: 0L
            prefs[Keys.ACTIVATED_AT] = user.activatedAt?.toDate()?.time ?: 0L
            prefs[Keys.EXPIRY_AT] = user.expiryAt?.toDate()?.time ?: 0L
            prefs[Keys.LATEST_REQ_STATUS] = user.latestRequestStatus
            prefs[Keys.LAST_VERIFIED_SERVER] = serverVerifiedMillis
            prefs[Keys.LAST_VERIFIED_ELAPSED] = elapsedRealtimeMillis
        }
    }

    suspend fun markExpiryNotified(key: String) {
        context.membershipDataStore.edit { prefs ->
            prefs[Keys.LAST_EXPIRY_NOTIFIED] = key
        }
    }

    suspend fun markTrialPopupShownToday(dayKey: String) {
        context.membershipDataStore.edit { prefs ->
            prefs[Keys.LAST_TRIAL_POPUP_DAY] = dayKey
        }
    }

    suspend fun clearSessionMetadata() {
        context.membershipDataStore.edit { prefs ->
            val notified = prefs[Keys.LAST_EXPIRY_NOTIFIED]
            val popupDay = prefs[Keys.LAST_TRIAL_POPUP_DAY]
            prefs.clear()
            if (!notified.isNullOrBlank()) {
                prefs[Keys.LAST_EXPIRY_NOTIFIED] = notified
            }
            if (!popupDay.isNullOrBlank()) {
                prefs[Keys.LAST_TRIAL_POPUP_DAY] = popupDay
            }
        }
    }
}
