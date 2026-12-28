package com.example.core.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

private val FIRESTORE_COLLECTION_NAMES = setOf(
    "users",
    "businesses",
    "brandProfiles",
    "generatedContent",
    "campaigns",
    "calendarPosts",
    "subscriptions",
    "usageRecords"
)

/**
 * Replaces actual user IDs and document IDs in a Firestore path with placeholders
 * so developer logs never record private identifiers.
 *
 * Example: `users/abc123/calendarPosts/xyz789` -> `users/<uid>/calendarPosts/<id>`
 */
fun sanitizeFirestorePath(rawPath: String?): String {
    if (rawPath.isNullOrBlank()) return "<unknown>"
    val segments = rawPath.trim().trim('/').split('/').filter { it.isNotEmpty() }
    if (segments.isEmpty()) return "<unknown>"
    return segments.mapIndexed { index, segment ->
        when {
            index % 2 == 0 && segment in FIRESTORE_COLLECTION_NAMES -> segment
            index == 1 && segments[0] == "users" -> "<uid>"
            index % 2 == 1 -> "<id>"
            else -> "<segment>"
        }
    }.joinToString("/")
}

/**
 * Summarizes a Firestore write payload using ONLY field names and coarse runtime types.
 * Never records actual field values, captions, titles, emails, tokens, or UIDs.
 */
fun buildPayloadSchemaSummary(payload: Map<String, Any?>?): Map<String, String> {
    if (payload.isNullOrEmpty()) return emptyMap()
    return payload.mapValues { (_, value) ->
        when (value) {
            null -> "null"
            is FieldValue -> "fieldValue"
            is String -> "string"
            is Boolean -> "boolean"
            is Int, is Long -> "int"
            is Float, is Double -> "number"
            is List<*> -> "list"
            is Map<*, *> -> "map"
            else -> value.javaClass.simpleName.ifEmpty { "object" }
        }
    }
}

/**
 * Formats a privacy-safe JSON diagnostic record for Firestore failures.
 * Strictly omits UIDs, email addresses, auth tokens, provider info, captions,
 * and raw document content while preserving error class, Firestore code,
 * sanitized path, boolean auth/UID-match flags, and optional payload schema types.
 */
fun buildSanitizedFirestoreErrorJson(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
    hasCurrentUser: Boolean,
    targetUidMatchesAuth: Boolean?,
    payloadSchema: Map<String, String> = emptyMap()
): String {
    val causes = generateSequence(exception) { it.cause }.take(6).toList()
    val fsError = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val rootError = fsError
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    return JSONObject().apply {
        put("operationType", operationType.value)
        put("path", sanitizeFirestorePath(path))
        put("exceptionClass", rootError.javaClass.simpleName.ifEmpty { "Throwable" })
        if (fsError != null) {
            put("firestoreCode", fsError.code.name)
        }
        put("hasCurrentUser", hasCurrentUser)
        if (targetUidMatchesAuth != null) {
            put("uidMatchesPath", targetUidMatchesAuth)
        }
        if (payloadSchema.isNotEmpty()) {
            put("payloadSchema", JSONObject(payloadSchema))
        }
    }.toString()
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
    targetUid: String? = null,
    payloadSchema: Map<String, String> = emptyMap()
): String {
    val currentUserUid = try {
        FirebaseAuth.getInstance().currentUser?.uid
    } catch (_: Exception) {
        null
    }

    val inferredPathUid = path
        ?.trim()
        ?.trim('/')
        ?.split('/')
        ?.takeIf { it.size >= 2 && it[0] == "users" }
        ?.getOrNull(1)
        ?.takeIf { it.isNotBlank() && it != "unauthenticated" }

    val expectedUid = targetUid ?: inferredPathUid
    val hasCurrentUser = !currentUserUid.isNullOrBlank()
    val uidMatchesPath = if (hasCurrentUser && !expectedUid.isNullOrBlank()) {
        currentUserUid == expectedUid
    } else if (!expectedUid.isNullOrBlank()) {
        false
    } else {
        null
    }

    val jsonString = buildSanitizedFirestoreErrorJson(
        exception = exception,
        operationType = operationType,
        path = path,
        hasCurrentUser = hasCurrentUser,
        targetUidMatchesAuth = uidMatchesPath,
        payloadSchema = payloadSchema
    )
    try {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    } catch (_: RuntimeException) {
        // Safe no-op in plain JVM unit tests where android.util.Log is stubbed.
    }
    return jsonString
}
