package com.example.core.data

import android.util.Log
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * High-level user-safe error category that hides backend/SDK implementation details
 * (Firestore, Firebase AI Logic, App Check, model IDs, raw HTTP/error codes) from users
 * while preserving complete diagnostics in developer logs.
 */
enum class UserErrorCategory {
    PERMISSION_DENIED,
    SESSION_EXPIRED,
    VALIDATION,
    NETWORK_UNAVAILABLE,
    TIMEOUT,
    SERVICE_BUSY,
    SERVICE_UNAVAILABLE,
    GENERIC
}

data class UserFriendlyErrorMessages(
    val permissionDenied: String,
    val sessionExpired: String,
    val networkUnavailable: String,
    val timeout: String,
    val serviceBusy: String,
    val serviceUnavailable: String,
    val validationError: String = ""
)

object UserFacingErrorMapper {

    private val INTERNAL_TERM_REGEX = Regex(
        "firestore|firebase|app\\s*check|gemini-[a-z0-9.\\-]+|permission_denied|resource_exhausted|deadline_exceeded|unauthenticated|http\\s*error|\\b(?:400|401|403|404|429|500|503|504)\\b",
        RegexOption.IGNORE_CASE
    )

    fun classify(error: Throwable): UserErrorCategory {
        val causes = generateSequence(error) { it.cause }.take(6).toList()

        val firestoreException = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (firestoreException != null) {
            return when (firestoreException.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED -> UserErrorCategory.PERMISSION_DENIED
                FirebaseFirestoreException.Code.UNAUTHENTICATED -> UserErrorCategory.SESSION_EXPIRED
                FirebaseFirestoreException.Code.INVALID_ARGUMENT -> UserErrorCategory.VALIDATION
                FirebaseFirestoreException.Code.UNAVAILABLE -> UserErrorCategory.NETWORK_UNAVAILABLE
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> UserErrorCategory.TIMEOUT
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> UserErrorCategory.SERVICE_BUSY
                else -> UserErrorCategory.GENERIC
            }
        }

        if (causes.any {
                it is TimeoutCancellationException ||
                    it is RequestTimeoutException ||
                    it is SocketTimeoutException
            }
        ) {
            return UserErrorCategory.TIMEOUT
        }

        if (causes.any { it is QuotaExceededException }) {
            return UserErrorCategory.SERVICE_BUSY
        }

        if (causes.any { it is UnknownHostException || it is IOException }) {
            return UserErrorCategory.NETWORK_UNAVAILABLE
        }

        if (causes.any { it is IllegalArgumentException }) {
            return UserErrorCategory.VALIDATION
        }

        val combined = causes.mapNotNull { it.message }.joinToString(" ").lowercase()
        return when {
            combined.contains("must be signed in") ||
                combined.contains("unauthenticated") ||
                combined.contains("auth token") ||
                combined.contains("session expired") ->
                UserErrorCategory.SESSION_EXPIRED
            combined.contains("permission_denied") || combined.contains("missing or insufficient permissions") ->
                UserErrorCategory.PERMISSION_DENIED
            combined.contains("title is required") ||
                combined.contains("invalid") && combined.contains("date") ||
                combined.contains("yyyy-mm-dd") ||
                combined.contains("no days to schedule") ->
                UserErrorCategory.VALIDATION
            combined.contains("app check") ||
                combined.contains("403") ||
                combined.contains("401") ||
                combined.contains("not found") ||
                combined.contains("model is not supported") ->
                UserErrorCategory.SERVICE_UNAVAILABLE
            combined.contains("quota") ||
                combined.contains("rate limit") ||
                combined.contains("too many requests") ||
                combined.contains("resource_exhausted") ||
                combined.contains("429") ->
                UserErrorCategory.SERVICE_BUSY
            combined.contains("timeout") ||
                combined.contains("timed out") ||
                combined.contains("deadline exceeded") ||
                combined.contains("504") ->
                UserErrorCategory.TIMEOUT
            combined.contains("unable to resolve host") ||
                combined.contains("network") ||
                combined.contains("offline") ||
                combined.contains("failed to connect") ||
                combined.contains("unavailable") ||
                combined.contains("503") ->
                UserErrorCategory.NETWORK_UNAVAILABLE
            else -> UserErrorCategory.GENERIC
        }
    }

    fun resolve(
        error: Throwable,
        messages: UserFriendlyErrorMessages,
        fallback: String,
        logTag: String? = null,
        logOperation: String? = null
    ): String {
        if (logTag != null) {
            logDiagnostic(logTag, logOperation ?: "operation", error)
        }
        return when (classify(error)) {
            UserErrorCategory.PERMISSION_DENIED -> messages.permissionDenied
            UserErrorCategory.SESSION_EXPIRED -> messages.sessionExpired
            UserErrorCategory.VALIDATION -> messages.validationError.takeIf { it.isNotBlank() } ?: sanitizeFallback(fallback)
            UserErrorCategory.NETWORK_UNAVAILABLE -> messages.networkUnavailable
            UserErrorCategory.TIMEOUT -> messages.timeout
            UserErrorCategory.SERVICE_BUSY -> messages.serviceBusy
            UserErrorCategory.SERVICE_UNAVAILABLE -> messages.serviceUnavailable
            UserErrorCategory.GENERIC -> sanitizeFallback(fallback)
        }
    }

    /**
     * Ensures even fallback text never accidentally leaks technical backend identifiers.
     */
    fun containsTechnicalLeak(text: String): Boolean = INTERNAL_TERM_REGEX.containsMatchIn(text)

    private fun sanitizeFallback(fallback: String): String =
        fallback.trim().ifEmpty { "Something went wrong. Please try again." }

    private fun logDiagnostic(tag: String, operation: String, error: Throwable) {
        try {
            val fsCode = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()?.code?.name
            val detail = if (fsCode != null) "code=$fsCode" else error.javaClass.simpleName
            Log.e(tag, "Failed during $operation ($detail): ${error.message}", error)
        } catch (_: RuntimeException) {
            // Safe no-op in plain JVM unit tests where android.util.Log is stubbed.
        }
    }
}
