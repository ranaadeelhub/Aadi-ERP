package com.example.membership

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }
    val currentUser = auth?.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun friendlyMembershipError(error: Throwable): String {
    val fsErr = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    val raw = (fsErr?.message ?: error.message).orEmpty()
    return when {
        fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "You do not have permission for this action."
        fsErr?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            raw.contains("offline", ignoreCase = true) ||
            raw.contains("network", ignoreCase = true) ->
            "No internet connection. Your offline finance data remains completely safe."
        fsErr?.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ||
            raw.contains("Quota exceeded", ignoreCase = true) ->
            "Daily free cloud quota reached. Please try again tomorrow."
        raw.contains("duplicate", ignoreCase = true) ||
            raw.contains("already been submitted", ignoreCase = true) ->
            "This transaction reference has already been submitted."
        raw.contains("already been processed", ignoreCase = true) ->
            "This payment request has already been processed."
        raw.isNotBlank() -> raw
        else -> "Unable to complete the request right now. Please try again."
    }
}
