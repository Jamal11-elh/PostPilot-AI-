package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ContentFormat(val key: String, val label: String) {
    PROMOTIONAL("promotional", "Promotional Post"),
    EDUCATIONAL("educational", "Educational Post"),
    ANNOUNCEMENT("announcement", "Product Launch"),
    STORYTELLING("storytelling", "Brand Story"),
    ENGAGEMENT("engagement", "Engagement Post"),
    SEASONAL("seasonal", "Seasonal Campaign"),
    VIDEO_SCRIPT("video_script", "Short Video Script"),
    PRODUCT_DESCRIPTION("product_description", "Product Description");

    companion object {
        fun fromKey(key: String?): ContentFormat =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: PROMOTIONAL
    }
}

data class ContentRequest(
    val platform: SocialPlatform,
    val format: ContentFormat,
    val topic: String,
    val productOrService: String,
    val audience: String,
    val tone: String,
    val language: String,
    val objective: String,
    val callToAction: String
)

data class GeneratedPostResult(
    val hook: String,
    val mainCaption: String,
    val alternativeCaption: String,
    val callToAction: String,
    val hashtags: List<String>,
    val visualConcept: String
)

@Keep
@IgnoreExtraProperties
data class GeneratedContentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brandId: String? = null,
    val campaignId: String? = null,
    val platform: String = SocialPlatform.INSTAGRAM.key,
    val format: String = ContentFormat.PROMOTIONAL.key,
    val topic: String = "",
    val hook: String = "",
    val mainCaption: String = "",
    val alternativeCaption: String = "",
    val callToAction: String = "",
    val hashtags: List<String> = emptyList(),
    val visualConcept: String = "",
    val language: String = "en",
    val status: String = "draft",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PhotoAnalysisResult(
    val visibleCharacteristics: List<String>,
    val productDescriptions: List<String>,
    val advertisingConcepts: List<String>,
    val promotionalCaptions: List<String>,
    val contentIdeas: List<String>,
    val shortVideoScript: String,
    val visualShotList: List<String>
)

data class CampaignRequest(
    val objective: String,
    val productOrService: String,
    val durationDays: Int = 7,
    val audience: String,
    val tone: String,
    val language: String
)

data class CampaignDayPlan(
    val day: Int,
    val title: String,
    val platform: String,
    val idea: String,
    val caption: String,
    val callToAction: String,
    val visualDirection: String
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "day" to day,
        "title" to title.trim().take(160),
        "platform" to platform.lowercase().take(30),
        "idea" to idea.trim().take(500),
        "caption" to caption.trim().take(2000),
        "callToAction" to callToAction.trim().take(300),
        "visualDirection" to visualDirection.trim().take(500)
    )
}

data class GeneratedCampaignResult(
    val name: String,
    val concept: String,
    val durationDays: Int,
    val dailyPlan: List<CampaignDayPlan>
)

@Keep
@IgnoreExtraProperties
data class CampaignRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brandId: String? = null,
    val name: String = "",
    val objective: String = "",
    val productOrService: String = "",
    val audience: String = "",
    val tone: String = "",
    val concept: String = "",
    val durationDays: Long = 7L,
    val dailyPlan: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
