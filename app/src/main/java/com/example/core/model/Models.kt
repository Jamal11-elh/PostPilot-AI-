package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ImageUploadState {
    data object Idle : ImageUploadState
    data class Uploading(val progress: Float = 0f) : ImageUploadState
    data object Success : ImageUploadState
    data class Error(val message: String) : ImageUploadState
}

enum class SocialPlatform(val key: String, val label: String) {
    INSTAGRAM("instagram", "Instagram"),
    FACEBOOK("facebook", "Facebook"),
    TIKTOK("tiktok", "TikTok"),
    LINKEDIN("linkedin", "LinkedIn"),
    X("x", "X"),
    PINTEREST("pinterest", "Pinterest");

    companion object {
        fun fromKey(key: String?): SocialPlatform? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class SubscriptionTier(
    val key: String,
    val displayName: String,
    val monthlyPriceUsd: Int,
    val monthlyQuota: Int,
    val brandLimit: Int
) {
    FREE("free", "Free", 0, 10, 1),
    CREATOR("creator", "Creator", 12, 100, 3),
    GROWTH("growth", "Growth", 29, 300, 10),
    AGENCY("agency", "Agency", 59, 1000, 25);

    companion object {
        fun fromKey(key: String?): SubscriptionTier =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: FREE
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val preferredLocale: String = "en",
    val activeBrandId: String? = null,
    val onboardingCompleted: Boolean = false,
    val jobTitle: String? = null,
    val companyName: String? = null,
    val bio: String? = null,
    val website: String? = null,
    val socialHandle: String? = null,
    val location: String? = null,
    val avatarUrl: String? = null,
    val avatarStoragePath: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class UserProfileInput(
    val displayName: String,
    val jobTitle: String?,
    val companyName: String?,
    val bio: String?,
    val website: String?,
    val socialHandle: String?,
    val location: String?
)

@Keep
@IgnoreExtraProperties
data class Business(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val category: String = "",
    val website: String? = null,
    val targetAudience: String = "",
    val targetCountry: String = "",
    val preferredLanguage: String = "en",
    val brandPersonality: String = "",
    val marketingGoals: List<String> = emptyList(),
    val platforms: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BrandProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val businessName: String = "",
    val description: String = "",
    val audience: String = "",
    val toneOfVoice: String = "",
    val preferredLanguage: String = "en",
    val guidelines: String = "",
    val wordsToUse: List<String> = emptyList(),
    val wordsToAvoid: List<String> = emptyList(),
    val logoStoragePath: String? = null,
    val logoUrl: String? = null,
    val visualReferenceNote: String? = null,
    val primaryColorHex: String? = null,
    val secondaryColorHex: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tier: String = SubscriptionTier.FREE.key,
    val billingMode: String = "dev_preview",
    val monthlyQuota: Long = 10L,
    val brandLimit: Long = 1L,
    val periodKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedTier: SubscriptionTier
        get() = SubscriptionTier.fromKey(tier)
}

@Keep
@IgnoreExtraProperties
data class UsageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val periodKey: String = "",
    val generationsUsed: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OnboardingDraft(
    val businessName: String = "",
    val category: String = "",
    val website: String = "",
    val targetAudience: String = "",
    val targetCountry: String = "",
    val preferredLanguage: String = "en",
    val brandPersonality: String = "",
    val marketingGoals: List<String> = emptyList(),
    val platforms: List<String> = emptyList()
)

data class BrandProfileInput(
    val businessName: String,
    val description: String,
    val audience: String,
    val toneOfVoice: String,
    val preferredLanguage: String,
    val guidelines: String,
    val wordsToUse: List<String>,
    val wordsToAvoid: List<String>,
    val visualReferenceNote: String?,
    val primaryColorHex: String? = null,
    val secondaryColorHex: String? = null
)

object BrandColorUtils {
    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

    val PRESET_SWATCHES: List<String> = listOf(
        "#0F766E",
        "#0284C7",
        "#1D4ED8",
        "#4F46E5",
        "#15803D",
        "#CA8A04",
        "#C2410C",
        "#BE123C",
        "#475569",
        "#111827"
    )

    fun isValidHex(value: String?): Boolean =
        value != null && HEX_COLOR_REGEX.matches(value.trim())

    fun normalizeHex(value: String?): String? {
        val trimmed = value?.trim() ?: return null
        return if (HEX_COLOR_REGEX.matches(trimmed)) trimmed.uppercase() else null
    }
}
