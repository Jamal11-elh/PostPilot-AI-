package com.example.core.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Silent startup credential check using a dedicated GetGoogleIdOption request.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * One-tap sign-in for a previously remembered Google account.
 * Tries authorized silent/auto-select credential first, then gracefully falls back
 * to the interactive Google Sign-In picker if no authorized credential is cached.
 */
fun attemptQuickGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    noActivityError: String,
    missingConfigError: String,
    unexpectedCredentialError: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope
) {
    val activity = context.findActivity() ?: run {
        onAuthError(noActivityError)
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError(missingConfigError)
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    noActivityError = noActivityError,
                    missingConfigError = missingConfigError,
                    unexpectedCredentialError = unexpectedCredentialError,
                    onAuthSuccess = onAuthSuccess,
                    onAuthError = onAuthError,
                    onAuthCancelled = onAuthCancelled,
                    scope = scope
                )
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Quick Google Sign-In cancelled: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d(AUTH_TAG, "No cached authorized credential; falling back to Google Sign-In picker.")
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                noActivityError = noActivityError,
                missingConfigError = missingConfigError,
                unexpectedCredentialError = unexpectedCredentialError,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                onAuthCancelled = onAuthCancelled,
                scope = scope
            )
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Quick Google Sign-In failed, falling back to interactive picker: ${e.message}")
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                noActivityError = noActivityError,
                missingConfigError = missingConfigError,
                unexpectedCredentialError = unexpectedCredentialError,
                onAuthSuccess = onAuthSuccess,
                onAuthError = onAuthError,
                onAuthCancelled = onAuthCancelled,
                scope = scope
            )
        }
    }
}

/**
 * Interactive Google Sign-In using a dedicated GetSignInWithGoogleOption request
 * (one credential option per request for responsive API 36 bottom sheets).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    noActivityError: String,
    missingConfigError: String,
    unexpectedCredentialError: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit,
    scope: CoroutineScope
) {
    val activity = context.findActivity() ?: run {
        onAuthError(noActivityError)
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError(missingConfigError)
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError(unexpectedCredentialError)
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: unexpectedCredentialError)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    clearCredentialState: Boolean = true,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                if (clearCredentialState) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

fun clearSavedCredentialState(
    credentialManager: CredentialManager,
    scope: CoroutineScope
) {
    scope.launch {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(AUTH_TAG, "Failed to clear credential state: ${e.message}")
        }
    }
}

/**
 * Re-authenticates the currently signed-in Google user via Credential Manager,
 * verifies the selected Google account matches the signed-in email, runs
 * [onReauthenticatedDeleteData] to remove Firestore documents & local avatar,
 * and finally deletes the Firebase Auth user and clears saved credential state.
 */
fun reauthenticateAndDeleteUser(
    context: Context,
    credentialManager: CredentialManager,
    expectedEmail: String?,
    noActivityError: String,
    missingConfigError: String,
    unexpectedCredentialError: String,
    emailMismatchError: String,
    deleteFailedError: String,
    onReauthenticatedDeleteData: suspend () -> Result<Unit>,
    onSuccess: () -> Unit,
    onCancelled: () -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val currentUser = Firebase.auth.currentUser ?: run {
        onError(deleteFailedError)
        return
    }
    val activity = context.findActivity() ?: run {
        onError(noActivityError)
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onError(missingConfigError)
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential !is CustomCredential || credential.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                onError(unexpectedCredentialError)
                return@launch
            }
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val targetEmail = expectedEmail?.trim()?.takeIf { it.isNotEmpty() }
            if (targetEmail != null && !googleCred.id.equals(targetEmail, ignoreCase = true)) {
                onError(emailMismatchError)
                return@launch
            }
            val authCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            currentUser.reauthenticate(authCred).await()

            val dataResult = withContext(NonCancellable) {
                onReauthenticatedDeleteData()
            }
            if (dataResult.isFailure) {
                val err = dataResult.exceptionOrNull()
                Log.e(AUTH_TAG, "Failed to delete user data before auth deletion", err)
                onError(err?.localizedMessage ?: deleteFailedError)
                return@launch
            }

            withContext(NonCancellable) {
                currentUser.delete().await()
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(AUTH_TAG, "Failed to clear credential state after deletion: ${e.message}")
                }
            }
            onSuccess()
        } catch (e: GetCredentialCancellationException) {
            Log.w(AUTH_TAG, "Re-auth cancelled before account deletion: ${e.message}")
            onCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AUTH_TAG, "Account deletion failed", e)
            onError(e.localizedMessage ?: deleteFailedError)
        }
    }
}

