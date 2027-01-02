package com.example.membership

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class MembershipRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    val databaseId: String = "",
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        databaseId = context.applicationContext.getString(R.string.firestore_database_id),
    )

    val projectId: String
        get() = runCatching { db.app.options.projectId.orEmpty() }.getOrDefault("")

    private fun requireUser(): FirebaseUser =
        auth.currentUser ?: error("Please sign in with Google first.")

    /**
     * Strict role-based admin verification with full diagnostics.
     * Queries SERVER first so freshly created admin_roles/{uid} docs are never masked by stale cache.
     * NEVER grants admin access purely from email address or Google registration.
     */
    suspend fun verifyAdminRole(user: FirebaseUser?): AdminAccessCheckResult {
        val dbId = databaseId.ifBlank { "(default)" }
        val projId = projectId
        if (user == null) {
            return AdminAccessCheckResult(
                isAdmin = false,
                status = AdminAccessStatus.IDLE,
                message = "Sign in with Google to verify Admin access.",
                projectId = projId,
                databaseId = dbId,
            )
        }
        val uid = user.uid
        return try {
            val roleDoc = try {
                db.collection("admin_roles").document(uid).get(Source.SERVER).await()
            } catch (serverErr: FirebaseFirestoreException) {
                if (serverErr.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    val cached = runCatching {
                        db.collection("admin_roles").document(uid).get(Source.CACHE).await()
                    }.getOrNull()
                    if (cached != null && cached.exists()) {
                        cached
                    } else {
                        throw serverErr
                    }
                } else {
                    throw serverErr
                }
            }

            if (roleDoc.exists()) {
                val active = roleDoc.getBoolean("active") == true
                val role = roleDoc.getString("role")?.trim()?.uppercase().orEmpty()
                return when {
                    !active -> AdminAccessCheckResult(
                        isAdmin = false,
                        role = role,
                        status = AdminAccessStatus.INACTIVE,
                        message = "admin_roles/$uid exists, but active is not true.",
                        checkedUid = uid,
                        projectId = projId,
                        databaseId = dbId,
                    )
                    role !in setOf("OWNER", "ADMIN") -> AdminAccessCheckResult(
                        isAdmin = false,
                        role = role,
                        status = AdminAccessStatus.INVALID_ROLE,
                        message = "admin_roles/$uid has unsupported role '${role.ifBlank { "(empty)" }}'. Expected OWNER or ADMIN.",
                        checkedUid = uid,
                        projectId = projId,
                        databaseId = dbId,
                    )
                    else -> AdminAccessCheckResult(
                        isAdmin = true,
                        role = role,
                        status = AdminAccessStatus.AUTHORIZED,
                        message = "Verified $role access.",
                        checkedUid = uid,
                        projectId = projId,
                        databaseId = dbId,
                    )
                }
            }

            // Legacy admins/{uid} fallback only if admin_roles/{uid} does not exist
            val legacyDoc = runCatching {
                db.collection("admins").document(uid).get(Source.SERVER).await()
            }.getOrElse { err ->
                val fsErr = err as? FirebaseFirestoreException
                if (fsErr?.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                    runCatching { db.collection("admins").document(uid).get(Source.CACHE).await() }.getOrNull()
                } else {
                    null
                }
            }
            if (legacyDoc != null && legacyDoc.exists()) {
                AdminAccessCheckResult(
                    isAdmin = true,
                    role = "ADMIN",
                    status = AdminAccessStatus.AUTHORIZED,
                    message = "Verified legacy ADMIN access.",
                    checkedUid = uid,
                    projectId = projId,
                    databaseId = dbId,
                )
            } else {
                AdminAccessCheckResult(
                    isAdmin = false,
                    status = AdminAccessStatus.NOT_FOUND,
                    message = "No admin_roles/$uid document found in database '$dbId'.",
                    checkedUid = uid,
                    projectId = projId,
                    databaseId = dbId,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val status = when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> AdminAccessStatus.PERMISSION_DENIED
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> AdminAccessStatus.NETWORK_ERROR
                FirebaseFirestoreException.Code.NOT_FOUND,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION -> AdminAccessStatus.CONFIG_ERROR
                else -> AdminAccessStatus.CONFIG_ERROR
            }
            AdminAccessCheckResult(
                isAdmin = false,
                status = status,
                message = "${e.code.name}: ${e.localizedMessage ?: "Unable to verify admin role."}",
                checkedUid = uid,
                projectId = projId,
                databaseId = dbId,
            )
        } catch (e: Exception) {
            AdminAccessCheckResult(
                isAdmin = false,
                status = AdminAccessStatus.CONFIG_ERROR,
                message = e.localizedMessage ?: e.javaClass.simpleName,
                checkedUid = uid,
                projectId = projId,
                databaseId = dbId,
            )
        }
    }

    suspend fun checkIsAdmin(user: FirebaseUser?): Boolean = verifyAdminRole(user).isAdmin

    /**
     * Atomically loads existing user profile (preserving BATVIO User ID across reinstalls/devices)
     * or registers a new FREE user with a server-enforced unique sequential ID (BAT-100001+).
     */
    suspend fun registerOrLoadUser(user: FirebaseUser): Result<MembershipUser> {
        val userRef = db.collection("users").document(user.uid)
        val counterRef = db.collection("counters").document(MembershipConstants.USER_COUNTER_DOC)
        return try {
            val existingSnap = userRef.get().await()
            if (existingSnap.exists()) {
                val safeName = (user.displayName ?: existingSnap.getString("displayName").orEmpty())
                    .ifBlank { "BATVIO Member" }
                    .take(80)
                val safeEmail = user.email.orEmpty().take(160)
                val safePhoto = user.photoUrl?.toString().orEmpty()
                    .ifBlank { existingSnap.getString("photoUrl").orEmpty() }
                    .take(500)
                userRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "email" to safeEmail,
                        "photoUrl" to safePhoto,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                val loaded = userRef.get().await().toObject(
                    MembershipUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                return if (loaded != null) Result.success(loaded)
                else Result.failure(IllegalStateException("Could not load user profile."))
            }

            val created = db.runTransaction { tx ->
                val txUser = tx.get(userRef)
                if (txUser.exists()) {
                    txUser.toObject(
                        MembershipUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    val counterSnap = tx.get(counterRef)
                    val appSettingsSnap = tx.get(db.collection("app_settings").document(MembershipConstants.APP_SETTINGS_DOC))
                    val configuredTrialDays = (appSettingsSnap.getLong("trialDurationDays")
                        ?: MembershipConstants.TRIAL_DURATION_DAYS).coerceIn(1L, 90L)
                    val trialLabel = "${configuredTrialDays}-Day Free Trial"
                    val assignedSeq = if (counterSnap.exists()) {
                        (counterSnap.getLong("nextSeq") ?: (MembershipConstants.FIRST_USER_SEQ + 1L))
                    } else {
                        MembershipConstants.FIRST_USER_SEQ
                    }
                    val batvioId = formatBatvioUserId(assignedSeq)
                    val nextSeq = assignedSeq + 1L
                    val indexRef = db.collection("userIdIndex").document(batvioId)

                    val safeName = user.displayName.orEmpty().ifBlank { "BATVIO Member" }.take(80)
                    val safeEmail = user.email.orEmpty().take(160)
                    val safePhoto = user.photoUrl?.toString().orEmpty().take(500)
                    val nowMillis = System.currentTimeMillis()
                    val trialExpiryTs = Timestamp(Date(nowMillis + configuredTrialDays * 24L * 60L * 60L * 1000L))

                    val counterPayload = mapOf(
                        "nextSeq" to nextSeq,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    tx.set(counterRef, counterPayload)

                    tx.set(
                        indexRef,
                        mapOf(
                            "uid" to user.uid,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )

                    tx.set(
                        userRef,
                        mapOf(
                            "uid" to user.uid,
                            "batvioUserId" to batvioId,
                            "email" to safeEmail,
                            "displayName" to safeName,
                            "photoUrl" to safePhoto,
                            "membershipStatus" to MembershipStatus.TRIAL.name,
                            "planId" to "",
                            "planName" to trialLabel,
                            "lifetime" to false,
                            "suspended" to false,
                            "trialUsed" to true,
                            "trialStartAt" to FieldValue.serverTimestamp(),
                            "trialExpiryAt" to trialExpiryTs,
                            "latestRequestId" to "",
                            "latestRequestStatus" to "",
                            "registrationDate" to FieldValue.serverTimestamp(),
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    tx.set(
                        db.collection("subscriptions").document(user.uid),
                        mapOf(
                            "uid" to user.uid,
                            "batvioUserId" to batvioId,
                            "status" to MembershipStatus.TRIAL.name,
                            "source" to SubscriptionSource.TRIAL.name,
                            "planId" to "",
                            "planName" to trialLabel,
                            "billingCycle" to "TRIAL",
                            "paymentProvider" to PaymentProviderType.MANUAL_VERIFICATION.name,
                            "lifetime" to false,
                            "trialStartAt" to FieldValue.serverTimestamp(),
                            "trialExpiryAt" to trialExpiryTs,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    MembershipUser(
                        docId = user.uid,
                        uid = user.uid,
                        batvioUserId = batvioId,
                        email = safeEmail,
                        displayName = safeName,
                        photoUrl = safePhoto,
                        membershipStatus = MembershipStatus.TRIAL.name,
                        planName = trialLabel,
                        trialUsed = true,
                        trialStartAt = Timestamp(Date(nowMillis)),
                        trialExpiryAt = trialExpiryTs,
                    )
                }
            }.await()

            val fresh = userRef.get().await().toObject(
                MembershipUser::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: created
            if (fresh != null) Result.success(fresh)
            else Result.failure(IllegalStateException("Registration did not return a user record."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<MembershipUser?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(MembershipUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observePlans(): Flow<List<MembershipPlan>> =
        db.collection("membershipPlans")
            .snapshots()
            .map { qs ->
                qs.toObjects(MembershipPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }

    fun observePaymentSettings(): Flow<PaymentSettings> =
        db.collection("appConfig").document(MembershipConstants.PAYMENT_SETTINGS_DOC)
            .snapshots()
            .map { snap ->
                snap.toObject(PaymentSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: PaymentSettings()
            }

    fun observeOwnRequests(uid: String): Flow<List<PaymentRequest>> =
        db.collection("paymentRequests")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { qs ->
                qs.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeOwnHistory(uid: String): Flow<List<MembershipHistoryEntry>> =
        db.collection("membershipHistory")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { qs ->
                qs.toObjects(MembershipHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    // --- Admin-only real-time streams ---

    fun observeAllUsers(): Flow<List<MembershipUser>> =
        db.collection("users")
            .snapshots()
            .map { qs ->
                qs.toObjects(MembershipUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.registrationDate ?: Timestamp(0, 0) }
            }

    fun observeAllRequests(): Flow<List<PaymentRequest>> =
        db.collection("paymentRequests")
            .snapshots()
            .map { qs ->
                qs.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeAdminLogs(): Flow<List<AdminLogEntry>> =
        db.collection("adminLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(120)
            .snapshots()
            .map { qs ->
                qs.toObjects(AdminLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAdminAuditLogs(): Flow<List<AdminAuditLogEntry>> =
        db.collection("admin_audit_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(150)
            .snapshots()
            .map { qs ->
                qs.toObjects(AdminAuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeAllMembershipHistory(): Flow<List<MembershipHistoryEntry>> =
        db.collection("membershipHistory")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(200)
            .snapshots()
            .map { qs ->
                qs.toObjects(MembershipHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observeUserHistory(uid: String): Flow<List<MembershipHistoryEntry>> =
        db.collection("membershipHistory")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { qs ->
                qs.toObjects(MembershipHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(60)
            }

    fun observeAppSettings(): Flow<AppSettingsConfig> =
        db.collection("app_settings").document(MembershipConstants.APP_SETTINGS_DOC)
            .snapshots()
            .map { snap ->
                snap.toObject(AppSettingsConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AppSettingsConfig()
            }

    fun observeOwnNotifications(uid: String): Flow<List<AppNotificationEntry>> =
        db.collection("notifications")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { qs ->
                qs.toObjects(AppNotificationEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }

    fun observeUserActivity(uid: String): Flow<List<AccountActivityEntry>> =
        db.collection("account_activity")
            .whereEqualTo("uid", uid)
            .snapshots()
            .map { qs ->
                qs.toObjects(AccountActivityEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    .take(40)
            }

    suspend fun recordUsageEvent(eventType: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        val counterField = when (eventType) {
            SubscriptionManager.EVENT_FINANCE_ENTRY -> "financeEntryCount"
            SubscriptionManager.EVENT_BUSINESS_ENTRY -> "businessEntryCount"
            SubscriptionManager.EVENT_ASSISTANT_USAGE -> "assistantUsageCount"
            SubscriptionManager.EVENT_BUSINESS_PROFILE_CREATED -> "businessProfileCount"
            else -> return Result.success(Unit)
        }
        return try {
            val batch = db.batch()
            batch.set(
                db.collection("usage_events").document(),
                mapOf(
                    "uid" to user.uid,
                    "eventType" to eventType,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                db.collection("users").document(user.uid),
                mapOf(
                    counterField to FieldValue.increment(1L),
                    "lastActivityDate" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking best-effort telemetry; never interrupt offline finance actions
            Result.success(Unit)
        }
    }

    suspend fun recordAccountActivity(eventType: String, detail: String = ""): Result<Unit> {
        val user = auth.currentUser ?: return Result.success(Unit)
        return try {
            db.collection("account_activity").document().set(
                mapOf(
                    "uid" to user.uid,
                    "eventType" to eventType,
                    "detail" to detail.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun saveInAppNotificationIfAbsent(uid: String, spec: DueNotificationSpec): Result<Unit> {
        if (uid.isBlank() || spec.dedupeKey.isBlank()) return Result.success(Unit)
        val safeDocId = "${uid.take(24)}_${spec.dedupeKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(90)}"
        val ref = db.collection("notifications").document(safeDocId)
        return try {
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "uid" to uid,
                        "dedupeKey" to spec.dedupeKey.take(120),
                        "type" to spec.type.take(60),
                        "title" to spec.title.take(120),
                        "body" to spec.body.take(400),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        if (notifId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("notifications").document(notifId).update("read", true).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notifId")
            Result.failure(e)
        }
    }

    suspend fun saveAppSettings(config: AppSettingsConfig): Result<Unit> {
        val path = "app_settings/${MembershipConstants.APP_SETTINGS_DOC}"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val batch = db.batch()
            batch.set(
                db.collection("app_settings").document(MembershipConstants.APP_SETTINGS_DOC),
                mapOf(
                    "paymentProvider" to PaymentProviderType.fromRaw(config.paymentProvider).name,
                    "trialDurationDays" to config.trialDurationDays.coerceIn(1L, 90L),
                    "paidPlanDurationDays" to config.paidPlanDurationDays.coerceIn(1L, 3650L),
                    "paidPlansComingSoon" to config.paidPlansComingSoon,
                    "manualVerificationEnabled" to config.manualVerificationEnabled,
                    "updatedBy" to adminEmail,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("admin_audit_logs").document(),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail,
                    "targetUid" to "",
                    "targetBatvioId" to "",
                    "action" to "UPDATE_APP_SETTINGS",
                    "previousStatus" to "",
                    "newStatus" to config.paymentProvider,
                    "reason" to "Updated global subscription settings",
                    "details" to "Provider=${config.paymentProvider}, Trial=${config.trialDurationDays}d, Paid=${config.paidPlanDurationDays}d, ComingSoon=${config.paidPlansComingSoon}, Manual=${config.manualVerificationEnabled}".take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncExpiredStatusIfPast(user: MembershipUser): Result<Unit> {
        val isTrialPast = user.statusEnum == MembershipStatus.TRIAL &&
            (user.trialExpiryAt?.toDate()?.time?.let { System.currentTimeMillis() >= it } == true)
        val isPremiumPast = user.statusEnum == MembershipStatus.PREMIUM && !user.lifetime &&
            (user.expiryAt?.toDate()?.time?.let { System.currentTimeMillis() >= it } == true)
        if (!isTrialPast && !isPremiumPast) return Result.success(Unit)
        val previousStatus = if (isTrialPast) MembershipStatus.TRIAL.name else MembershipStatus.PREMIUM.name
        val noteText = if (isTrialPast) "Free trial period ended." else "Premium expiry date reached."
        val path = "users/${user.uid}"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(user.uid),
                mapOf(
                    "membershipStatus" to MembershipStatus.EXPIRED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val histRef = db.collection("membershipHistory").document()
            batch.set(
                histRef,
                mapOf(
                    "uid" to user.uid,
                    "batvioUserId" to user.batvioUserId,
                    "action" to "AUTO_EXPIRED",
                    "previousStatus" to previousStatus,
                    "newStatus" to MembershipStatus.EXPIRED.name,
                    "planName" to user.planName,
                    "note" to noteText,
                    "actorEmail" to user.email.take(160),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Submits a manual Pakistani payment request atomically.
     * NEVER auto-activates Premium; marks user status PENDING until Admin verifies.
     */
    suspend fun submitPaymentRequest(
        userProfile: MembershipUser,
        plan: MembershipPlan,
        method: PaymentMethod,
        transactionRef: String,
        compressedProof: CompressedProof?,
    ): Result<String> {
        val path = "paymentRequests"
        return try {
            val authUser = requireUser()
            check(authUser.uid == userProfile.uid) { "User session changed. Please retry." }
            val trimmedRef = transactionRef.trim().take(80)
            val normRef = normalizeTransactionRef(trimmedRef)
            require(trimmedRef.length >= 4 && normRef.length >= 4) {
                "Please enter a valid transaction reference (at least 4 characters)."
            }
            val txRefDoc = db.collection("txRefs").document(normRef)
            val existingLock = txRefDoc.get().await()
            if (existingLock.exists()) {
                return Result.failure(
                    IllegalStateException("This transaction reference has already been submitted.")
                )
            }

            val reqRef = db.collection("paymentRequests").document()
            val reqId = reqRef.id
            val batch = db.batch()

            batch.set(
                reqRef,
                mapOf(
                    "uid" to authUser.uid,
                    "batvioUserId" to userProfile.batvioUserId,
                    "userEmail" to userProfile.email.take(160),
                    "userName" to userProfile.displayName.take(80),
                    "planId" to plan.planId,
                    "planName" to plan.name.take(60),
                    "amountPkr" to plan.pricePkr,
                    "method" to method.name,
                    "transactionRef" to trimmedRef,
                    "normalizedRef" to normRef,
                    "hasScreenshot" to (compressedProof != null),
                    "status" to PaymentRequestStatus.PENDING.name,
                    "reviewedBy" to "",
                    "rejectReason" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                txRefDoc,
                mapOf(
                    "uid" to authUser.uid,
                    "requestId" to reqId,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            if (compressedProof != null) {
                batch.set(
                    db.collection("paymentProofs").document(reqId),
                    mapOf(
                        "uid" to authUser.uid,
                        "contentType" to "image/jpeg",
                        "base64Data" to compressedProof.base64Data,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.update(
                db.collection("users").document(authUser.uid),
                mapOf(
                    "membershipStatus" to MembershipStatus.PENDING.name,
                    "latestRequestId" to reqId,
                    "latestRequestStatus" to PaymentRequestStatus.PENDING.name,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(reqId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun loadPaymentProof(requestId: String): Result<String?> {
        val path = "paymentProofs/$requestId"
        return try {
            val snap = db.collection("paymentProofs").document(requestId).get().await()
            Result.success(snap.getString("base64Data"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Atomic Admin payment approval: verifies request is still PENDING (prevents duplicate approval),
     * computes expiry from server/current UTC, updates user status, records membership history & admin log.
     */
    suspend fun approvePaymentRequest(
        request: PaymentRequest,
        planDurationDays: Long,
        isLifetime: Boolean,
    ): Result<Unit> {
        val reqId = request.docId
        val path = "paymentRequests/$reqId"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            require(reqId.isNotBlank()) { "Missing payment request ID." }

            val reqRef = db.collection("paymentRequests").document(reqId)
            val userRef = db.collection("users").document(request.uid)
            val subRef = db.collection("subscriptions").document(request.uid)
            val histRef = db.collection("membershipHistory").document()
            val logRef = db.collection("adminLogs").document()
            val auditRef = db.collection("admin_audit_logs").document()

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                val currentStatus = reqSnap.getString("status").orEmpty()
                if (currentStatus != PaymentRequestStatus.PENDING.name) {
                    throw IllegalStateException("This payment request has already been processed.")
                }
                val userSnap = tx.get(userRef)
                val prevStatus = userSnap.getString("membershipStatus") ?: MembershipStatus.FREE.name
                val existingExpiryMs = userSnap.getTimestamp("expiryAt")?.toDate()?.time ?: 0L
                val newExpiryMs = MembershipEntitlements.computeNewExpiryMillis(
                    currentExpiryMillis = existingExpiryMs,
                    durationDays = planDurationDays,
                    lifetime = isLifetime,
                )

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to PaymentRequestStatus.APPROVED.name,
                        "reviewedBy" to adminEmail,
                        "rejectReason" to "",
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val userUpdate = mutableMapOf<String, Any>(
                    "membershipStatus" to MembershipStatus.PREMIUM.name,
                    "subscriptionSource" to SubscriptionSource.PAYMENT_VERIFIED.name,
                    "planId" to request.planId,
                    "planName" to request.planName,
                    "lifetime" to isLifetime,
                    "suspended" to false,
                    "activatedAt" to FieldValue.serverTimestamp(),
                    "latestRequestId" to reqId,
                    "latestRequestStatus" to PaymentRequestStatus.APPROVED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (newExpiryMs != null) {
                    userUpdate["expiryAt"] = Timestamp(Date(newExpiryMs))
                } else {
                    userUpdate["expiryAt"] = FieldValue.delete()
                }
                tx.update(userRef, userUpdate)

                val subPayload = mutableMapOf<String, Any>(
                    "uid" to request.uid,
                    "batvioUserId" to request.batvioUserId,
                    "status" to MembershipStatus.PREMIUM.name,
                    "source" to SubscriptionSource.PAYMENT_VERIFIED.name,
                    "planId" to request.planId.take(40),
                    "planName" to request.planName.take(60),
                    "billingCycle" to SubscriptionManager.resolveBillingCycle(request.planId, isLifetime, false),
                    "paymentProvider" to PaymentProviderType.MANUAL_VERIFICATION.name,
                    "lifetime" to isLifetime,
                    "activatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (newExpiryMs != null) {
                    subPayload["expiryAt"] = Timestamp(Date(newExpiryMs))
                }
                tx.set(subRef, subPayload)

                val detailsText = "Approved ${request.planName} (PKR ${request.amountPkr}, Ref ${request.transactionRef}).".take(400)
                tx.set(
                    histRef,
                    mapOf(
                        "uid" to request.uid,
                        "batvioUserId" to request.batvioUserId,
                        "action" to "PAYMENT_APPROVED",
                        "previousStatus" to prevStatus,
                        "newStatus" to MembershipStatus.PREMIUM.name,
                        "planName" to request.planName,
                        "note" to "Ref: ${request.transactionRef} (${request.methodEnum.label}, PKR ${request.amountPkr})",
                        "actorEmail" to adminEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "adminUid" to admin.uid,
                        "adminEmail" to adminEmail,
                        "action" to "APPROVE_PAYMENT",
                        "targetUid" to request.uid,
                        "targetBatvioId" to request.batvioUserId,
                        "details" to detailsText,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    auditRef,
                    mapOf(
                        "adminUid" to admin.uid,
                        "adminEmail" to adminEmail,
                        "targetUid" to request.uid,
                        "targetBatvioId" to request.batvioUserId,
                        "action" to "APPROVE_PAYMENT",
                        "previousStatus" to prevStatus,
                        "newStatus" to MembershipStatus.PREMIUM.name,
                        "reason" to "Payment verified (${request.methodEnum.label})".take(300),
                        "details" to detailsText,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectPaymentRequest(
        request: PaymentRequest,
        reason: String,
    ): Result<Unit> {
        val reqId = request.docId
        val path = "paymentRequests/$reqId"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val safeReason = reason.trim().ifBlank { "Payment could not be verified." }.take(300)
            val reqRef = db.collection("paymentRequests").document(reqId)
            val userRef = db.collection("users").document(request.uid)
            val subRef = db.collection("subscriptions").document(request.uid)
            val histRef = db.collection("membershipHistory").document()
            val logRef = db.collection("adminLogs").document()
            val auditRef = db.collection("admin_audit_logs").document()

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                val currentStatus = reqSnap.getString("status").orEmpty()
                if (currentStatus != PaymentRequestStatus.PENDING.name) {
                    throw IllegalStateException("This payment request has already been processed.")
                }
                val userSnap = tx.get(userRef)
                val prevStatus = userSnap.getString("membershipStatus") ?: MembershipStatus.PENDING.name
                val existingExpiryMs = userSnap.getTimestamp("expiryAt")?.toDate()?.time ?: 0L
                val existingLifetime = userSnap.getBoolean("lifetime") == true
                val isStillActivePremium = prevStatus == MembershipStatus.PREMIUM.name &&
                    (existingLifetime || existingExpiryMs > System.currentTimeMillis())
                val nextUserStatus = if (isStillActivePremium) {
                    MembershipStatus.PREMIUM.name
                } else {
                    MembershipStatus.REJECTED.name
                }

                tx.update(
                    reqRef,
                    mapOf(
                        "status" to PaymentRequestStatus.REJECTED.name,
                        "reviewedBy" to adminEmail,
                        "rejectReason" to safeReason,
                        "reviewedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "membershipStatus" to nextUserStatus,
                        "latestRequestId" to reqId,
                        "latestRequestStatus" to PaymentRequestStatus.REJECTED.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                if (!isStillActivePremium) {
                    tx.set(
                        subRef,
                        mapOf(
                            "uid" to request.uid,
                            "batvioUserId" to request.batvioUserId,
                            "status" to nextUserStatus,
                            "source" to SubscriptionSource.FREE.name,
                            "planId" to request.planId.take(40),
                            "planName" to request.planName.take(60),
                            "billingCycle" to "NONE",
                            "paymentProvider" to PaymentProviderType.MANUAL_VERIFICATION.name,
                            "lifetime" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                val detailsText = "Rejected ${request.planName} (Ref ${request.transactionRef}): $safeReason".take(400)
                tx.set(
                    histRef,
                    mapOf(
                        "uid" to request.uid,
                        "batvioUserId" to request.batvioUserId,
                        "action" to "PAYMENT_REJECTED",
                        "previousStatus" to prevStatus,
                        "newStatus" to nextUserStatus,
                        "planName" to request.planName,
                        "note" to safeReason,
                        "actorEmail" to adminEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    logRef,
                    mapOf(
                        "adminUid" to admin.uid,
                        "adminEmail" to adminEmail,
                        "action" to "REJECT_PAYMENT",
                        "targetUid" to request.uid,
                        "targetBatvioId" to request.batvioUserId,
                        "details" to detailsText,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                tx.set(
                    auditRef,
                    mapOf(
                        "adminUid" to admin.uid,
                        "adminEmail" to adminEmail,
                        "targetUid" to request.uid,
                        "targetBatvioId" to request.batvioUserId,
                        "action" to "REJECT_PAYMENT",
                        "previousStatus" to prevStatus,
                        "newStatus" to nextUserStatus,
                        "reason" to safeReason,
                        "details" to detailsText,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserMembership(
        targetUser: MembershipUser,
        actionLabel: String,
        newStatus: MembershipStatus,
        planId: String,
        planName: String,
        lifetime: Boolean,
        suspended: Boolean,
        expiryMillis: Long?,
        note: String,
        source: SubscriptionSource = when {
            newStatus == MembershipStatus.PREMIUM -> SubscriptionSource.ADMIN_ACTIVATED
            actionLabel.contains("REVOKE", true) || newStatus == MembershipStatus.FREE -> SubscriptionSource.ADMIN_REVOKED
            else -> targetUser.sourceEnum
        },
        suspendReason: String? = null,
        scheduledSuspendAtMillis: Long? = null,
        clearScheduledSuspend: Boolean = false,
    ): Result<Unit> {
        val path = "users/${targetUser.uid}"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val batch = db.batch()
            val userRef = db.collection("users").document(targetUser.uid)

            val update = mutableMapOf<String, Any>(
                "membershipStatus" to newStatus.name,
                "subscriptionSource" to source.name,
                "planId" to planId.take(40),
                "planName" to planName.take(60),
                "lifetime" to lifetime,
                "suspended" to suspended,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newStatus == MembershipStatus.PREMIUM) {
                update["activatedAt"] = FieldValue.serverTimestamp()
            }
            if (expiryMillis != null && !lifetime) {
                update["expiryAt"] = Timestamp(Date(expiryMillis))
            } else {
                update["expiryAt"] = FieldValue.delete()
            }
            when {
                suspended && suspendReason != null -> update["suspendReason"] = suspendReason.trim().take(300)
                !suspended -> update["suspendReason"] = ""
            }
            when {
                clearScheduledSuspend -> update["scheduledSuspendAt"] = FieldValue.delete()
                scheduledSuspendAtMillis != null -> update["scheduledSuspendAt"] = Timestamp(Date(scheduledSuspendAtMillis))
            }
            batch.update(userRef, update)

            val subMap = mutableMapOf<String, Any>(
                "uid" to targetUser.uid,
                "batvioUserId" to targetUser.batvioUserId,
                "status" to newStatus.name,
                "source" to source.name,
                "planId" to planId.take(40),
                "planName" to planName.take(60),
                "billingCycle" to SubscriptionManager.resolveBillingCycle(planId, lifetime, newStatus == MembershipStatus.TRIAL),
                "paymentProvider" to PaymentProviderType.MANUAL_VERIFICATION.name,
                "lifetime" to lifetime,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (newStatus == MembershipStatus.PREMIUM) {
                subMap["activatedAt"] = FieldValue.serverTimestamp()
            }
            if (expiryMillis != null && !lifetime) {
                subMap["expiryAt"] = Timestamp(Date(expiryMillis))
            }
            batch.set(db.collection("subscriptions").document(targetUser.uid), subMap)

            val cleanNote = note.trim().ifBlank { "$actionLabel -> ${newStatus.name}" }.take(300)
            batch.set(
                db.collection("membershipHistory").document(),
                mapOf(
                    "uid" to targetUser.uid,
                    "batvioUserId" to targetUser.batvioUserId,
                    "action" to actionLabel.take(60),
                    "previousStatus" to targetUser.statusEnum.name,
                    "newStatus" to newStatus.name,
                    "planName" to planName.take(60),
                    "note" to cleanNote,
                    "actorEmail" to adminEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail,
                    "action" to actionLabel.take(60),
                    "targetUid" to targetUser.uid,
                    "targetBatvioId" to targetUser.batvioUserId,
                    "details" to cleanNote.take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("admin_audit_logs").document(),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail,
                    "targetUid" to targetUser.uid,
                    "targetBatvioId" to targetUser.batvioUserId,
                    "action" to actionLabel.take(60),
                    "previousStatus" to targetUser.statusEnum.name,
                    "newStatus" to newStatus.name,
                    "reason" to cleanNote,
                    "details" to "${targetUser.batvioUserId}: ${targetUser.statusEnum.name} -> ${newStatus.name} ($planName)".take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun savePlan(plan: MembershipPlan): Result<Unit> {
        val path = "membershipPlans/${plan.planId}"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val cleanFeatures = plan.features.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(12)
            val batch = db.batch()
            batch.set(
                db.collection("membershipPlans").document(plan.planId),
                mapOf(
                    "planId" to plan.planId,
                    "name" to plan.name.trim().take(60),
                    "description" to plan.description.trim().take(240),
                    "pricePkr" to plan.pricePkr.coerceIn(0L, 10_000_000L),
                    "durationDays" to if (plan.lifetime) 0L else plan.durationDays.coerceIn(1L, 36_500L),
                    "lifetime" to plan.lifetime,
                    "features" to cleanFeatures,
                    "active" to plan.active,
                    "sortOrder" to plan.sortOrder.coerceIn(0L, 100L),
                    "updatedBy" to adminEmail,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail,
                    "action" to "UPDATE_PLAN",
                    "targetUid" to "",
                    "targetBatvioId" to plan.planId,
                    "details" to "Saved ${plan.name} (PKR ${plan.pricePkr}, ${if (plan.lifetime) "Lifetime" else "${plan.durationDays}d"})".take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun seedDefaultPlansIfEmpty(): Result<Unit> {
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val existing = db.collection("membershipPlans").get().await()
            if (!existing.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            defaultPlanTemplates(adminEmail).forEach { plan ->
                batch.set(
                    db.collection("membershipPlans").document(plan.planId),
                    mapOf(
                        "planId" to plan.planId,
                        "name" to plan.name,
                        "description" to plan.description,
                        "pricePkr" to plan.pricePkr,
                        "durationDays" to plan.durationDays,
                        "lifetime" to plan.lifetime,
                        "features" to plan.features,
                        "active" to plan.active,
                        "sortOrder" to plan.sortOrder,
                        "updatedBy" to adminEmail,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail,
                    "action" to "SEED_PLANS",
                    "targetUid" to "",
                    "targetBatvioId" to "",
                    "details" to "Initialized Monthly, Yearly, and Lifetime plan templates.",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "membershipPlans")
            Result.failure(e)
        }
    }

    suspend fun savePaymentSettings(settings: PaymentSettings): Result<Unit> {
        val path = "appConfig/${MembershipConstants.PAYMENT_SETTINGS_DOC}"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val batch = db.batch()
            batch.set(
                db.collection("appConfig").document(MembershipConstants.PAYMENT_SETTINGS_DOC),
                mapOf(
                    "bankName" to settings.bankName.trim().take(100),
                    "accountTitle" to settings.accountTitle.trim().take(100),
                    "accountNumberIban" to settings.accountNumberIban.trim().take(64),
                    "jazzCashNumber" to settings.jazzCashNumber.trim().take(40),
                    "easypaisaNumber" to settings.easypaisaNumber.trim().take(40),
                    "instructions" to settings.instructions.trim().take(800),
                    "contactPhone" to settings.contactPhone.trim().take(40),
                    "contactEmail" to settings.contactEmail.trim().take(160),
                    "contactNote" to settings.contactNote.trim().take(300),
                    "updatedBy" to adminEmail,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                db.collection("adminLogs").document(),
                mapOf(
                    "adminUid" to admin.uid,
                    "adminEmail" to adminEmail,
                    "action" to "UPDATE_PAYMENT_SETTINGS",
                    "targetUid" to "",
                    "targetBatvioId" to "",
                    "details" to "Updated Pakistani payment accounts and contact instructions.",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
