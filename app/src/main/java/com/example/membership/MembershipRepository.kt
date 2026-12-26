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
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class MembershipRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUser(): FirebaseUser =
        auth.currentUser ?: error("Please sign in with Google first.")

    fun isVerifiedAdmin(user: FirebaseUser?): Boolean {
        val email = user?.email ?: return false
        return user.isEmailVerified && email.equals(MembershipConstants.ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun checkIsAdmin(user: FirebaseUser?): Boolean {
        if (user == null) return false
        if (isVerifiedAdmin(user)) return true
        return try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (_: Exception) {
            false
        }
    }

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
                userRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "email" to safeEmail,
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
                            "membershipStatus" to MembershipStatus.FREE.name,
                            "planId" to "",
                            "planName" to "",
                            "lifetime" to false,
                            "suspended" to false,
                            "latestRequestId" to "",
                            "latestRequestStatus" to "",
                            "registrationDate" to FieldValue.serverTimestamp(),
                            "lastActiveAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    MembershipUser(
                        docId = user.uid,
                        uid = user.uid,
                        batvioUserId = batvioId,
                        email = safeEmail,
                        displayName = safeName,
                        membershipStatus = MembershipStatus.FREE.name,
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

    suspend fun syncExpiredStatusIfPast(user: MembershipUser): Result<Unit> {
        val expiryMs = user.expiryAt?.toDate()?.time ?: return Result.success(Unit)
        if (user.statusEnum != MembershipStatus.PREMIUM || user.lifetime) return Result.success(Unit)
        if (System.currentTimeMillis() < expiryMs) return Result.success(Unit)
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
                    "previousStatus" to MembershipStatus.PREMIUM.name,
                    "newStatus" to MembershipStatus.EXPIRED.name,
                    "planName" to user.planName,
                    "note" to "Premium expiry date reached.",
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
            val histRef = db.collection("membershipHistory").document()
            val logRef = db.collection("adminLogs").document()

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
                        "details" to "Approved ${request.planName} (PKR ${request.amountPkr}, Ref ${request.transactionRef}).".take(400),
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
            val histRef = db.collection("membershipHistory").document()
            val logRef = db.collection("adminLogs").document()

            db.runTransaction { tx ->
                val reqSnap = tx.get(reqRef)
                val currentStatus = reqSnap.getString("status").orEmpty()
                if (currentStatus != PaymentRequestStatus.PENDING.name) {
                    throw IllegalStateException("This payment request has already been processed.")
                }
                val userSnap = tx.get(userRef)
                val prevStatus = userSnap.getString("membershipStatus") ?: MembershipStatus.PENDING.name
                val existingExpiryMs = userSnap.getTimestamp("expiryAt")?.toDate()?.time ?: 0L
                val isStillActivePremium = prevStatus == MembershipStatus.PREMIUM.name &&
                    ((userSnap.getBoolean("lifetime") == true) || existingExpiryMs > System.currentTimeMillis())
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
                        "details" to "Rejected ${request.planName} (Ref ${request.transactionRef}): $safeReason".take(400),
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
    ): Result<Unit> {
        val path = "users/${targetUser.uid}"
        return try {
            val admin = requireUser()
            val adminEmail = admin.email.orEmpty().take(160)
            val batch = db.batch()
            val userRef = db.collection("users").document(targetUser.uid)

            val update = mutableMapOf<String, Any>(
                "membershipStatus" to newStatus.name,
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
            batch.update(userRef, update)

            batch.set(
                db.collection("membershipHistory").document(),
                mapOf(
                    "uid" to targetUser.uid,
                    "batvioUserId" to targetUser.batvioUserId,
                    "action" to actionLabel.take(60),
                    "previousStatus" to targetUser.statusEnum.name,
                    "newStatus" to newStatus.name,
                    "planName" to planName.take(60),
                    "note" to note.take(300),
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
                    "details" to note.ifBlank { "${targetUser.batvioUserId}: $actionLabel -> ${newStatus.name}" }.take(400),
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
