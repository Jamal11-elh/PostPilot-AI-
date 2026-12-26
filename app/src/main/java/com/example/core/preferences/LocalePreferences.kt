package com.example.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLocale
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal val Context.postPilotDataStore by preferencesDataStore(name = "postpilot_prefs")

/**
 * Non-sensitive local session preferences for remembering the last signed-in Google account email.
 * Never stores passwords, ID tokens, or OAuth secrets.
 */
data class RememberedAccountState(
    val rememberEmail: Boolean = true,
    val lastEmail: String? = null,
    val lastDisplayName: String? = null,
    val lastUid: String? = null,
    val lastAvatarUrl: String? = null,
    val explicitlySignedOut: Boolean = false,
    val isLoaded: Boolean = false
)

class ThemePreferences(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val themeModeFlow: Flow<AppThemeMode> = context.postPilotDataStore.data.map { prefs ->
        AppThemeMode.fromCode(prefs[themeModeKey])
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.postPilotDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.code
        }
    }
}

class LocalePreferences(private val context: Context) {
    private val localeKey = stringPreferencesKey("preferred_locale")

    val localeFlow: Flow<AppLocale> = context.postPilotDataStore.data.map { prefs ->
        AppLocale.fromCode(prefs[localeKey])
    }

    suspend fun setLocale(locale: AppLocale) {
        context.postPilotDataStore.edit { prefs ->
            prefs[localeKey] = locale.code
        }
    }
}

class AuthSessionPreferences(private val context: Context) {
    private val rememberEmailKey = booleanPreferencesKey("remember_email")
    private val lastEmailKey = stringPreferencesKey("last_signed_in_email")
    private val lastDisplayNameKey = stringPreferencesKey("last_signed_in_name")
    private val lastUidKey = stringPreferencesKey("last_signed_in_uid")
    private val lastAvatarUrlKey = stringPreferencesKey("last_signed_in_avatar_url")
    private val explicitlySignedOutKey = booleanPreferencesKey("explicitly_signed_out")

    val stateFlow: Flow<RememberedAccountState> = context.postPilotDataStore.data.map { prefs ->
        val remember = prefs[rememberEmailKey] ?: true
        RememberedAccountState(
            rememberEmail = remember,
            lastEmail = if (remember) prefs[lastEmailKey]?.takeIf { it.isNotBlank() } else null,
            lastDisplayName = if (remember) prefs[lastDisplayNameKey]?.takeIf { it.isNotBlank() } else null,
            lastUid = if (remember) prefs[lastUidKey]?.takeIf { it.isNotBlank() } else null,
            lastAvatarUrl = if (remember) prefs[lastAvatarUrlKey]?.takeIf { it.isNotBlank() } else null,
            explicitlySignedOut = prefs[explicitlySignedOutKey] ?: false,
            isLoaded = true
        )
    }

    suspend fun setRememberEmail(enabled: Boolean) {
        context.postPilotDataStore.edit { prefs ->
            prefs[rememberEmailKey] = enabled
            if (!enabled) {
                prefs.remove(lastEmailKey)
                prefs.remove(lastDisplayNameKey)
                prefs.remove(lastUidKey)
                prefs.remove(lastAvatarUrlKey)
            }
        }
    }

    suspend fun recordSignIn(
        email: String?,
        displayName: String?,
        uid: String? = null,
        avatarUrl: String? = null
    ) {
        context.postPilotDataStore.edit { prefs ->
            prefs[explicitlySignedOutKey] = false
            val remember = prefs[rememberEmailKey] ?: true
            if (remember && !email.isNullOrBlank()) {
                prefs[lastEmailKey] = email.trim()
                if (!displayName.isNullOrBlank()) {
                    prefs[lastDisplayNameKey] = displayName.trim()
                } else {
                    prefs.remove(lastDisplayNameKey)
                }
                if (!uid.isNullOrBlank()) {
                    prefs[lastUidKey] = uid.trim()
                } else {
                    prefs.remove(lastUidKey)
                }
                val safeAvatar = avatarUrl?.trim()?.takeIf { it.startsWith("https://") }
                if (safeAvatar != null) {
                    prefs[lastAvatarUrlKey] = safeAvatar
                }
            }
        }
    }

    suspend fun updateDisplayName(displayName: String) {
        val trimmed = displayName.trim()
        if (trimmed.isEmpty()) return
        context.postPilotDataStore.edit { prefs ->
            val remember = prefs[rememberEmailKey] ?: true
            if (remember && !prefs[lastEmailKey].isNullOrBlank()) {
                prefs[lastDisplayNameKey] = trimmed
            }
        }
    }

    suspend fun updateAvatarUrl(avatarUrl: String?) {
        context.postPilotDataStore.edit { prefs ->
            val remember = prefs[rememberEmailKey] ?: true
            if (remember && !prefs[lastEmailKey].isNullOrBlank()) {
                val safeAvatar = avatarUrl?.trim()?.takeIf { it.startsWith("https://") }
                if (safeAvatar != null) {
                    prefs[lastAvatarUrlKey] = safeAvatar
                } else {
                    prefs.remove(lastAvatarUrlKey)
                }
            }
        }
    }

    suspend fun recordExplicitSignOut(keepRememberedEmail: Boolean) {
        context.postPilotDataStore.edit { prefs ->
            prefs[explicitlySignedOutKey] = true
            if (!keepRememberedEmail) {
                prefs.remove(lastEmailKey)
                prefs.remove(lastDisplayNameKey)
                prefs.remove(lastUidKey)
                prefs.remove(lastAvatarUrlKey)
            }
        }
    }

    suspend fun forgetRememberedAccount() {
        context.postPilotDataStore.edit { prefs ->
            prefs.remove(lastEmailKey)
            prefs.remove(lastDisplayNameKey)
            prefs.remove(lastUidKey)
            prefs.remove(lastAvatarUrlKey)
        }
    }
}
