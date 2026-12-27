package com.example.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.config.AiModelConfig
import com.example.core.config.GeminiModelSpec
import com.example.core.model.BrandColorUtils
import com.example.core.model.BrandProfile
import com.example.core.model.CampaignDayPlan
import com.example.core.model.CampaignRequest
import com.example.core.model.ContentRequest
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.GeneratedPostResult
import com.example.core.model.PhotoAnalysisResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "PostPilotAi"

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val MODEL_NOT_FOUND_HTTP_STATUS_REGEX = Regex("\\b404\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val MODEL_NOT_FOUND_PHRASES = listOf(
    "not found",
    "not_found",
    "does not exist",
    "no longer available",
    "is not supported for",
    "model is not supported",
    "unknown model"
)
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Pure failover classifier exposed internally so JVM unit tests can verify fallback behavior
 * without making live Firebase AI Logic network calls.
 */
object AiFallbackPolicy {
    fun shouldFallback(error: Throwable): Boolean {
        val causes = generateSequence(error) { it.cause }.take(6).toList()
        if (causes.any { it is TimeoutCancellationException || it is RequestTimeoutException || it is QuotaExceededException }) {
            return true
        }
        val combinedMessage = causes.mapNotNull { it.message }.joinToString(" ").lowercase()
        if ("app check" in combinedMessage || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage)) {
            return false
        }
        if (MODEL_NOT_FOUND_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage) ||
            MODEL_NOT_FOUND_PHRASES.any { phrase -> phrase in combinedMessage }
        ) {
            return true
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(combinedMessage) ||
            TRANSIENT_PHRASES.any { phrase -> phrase in combinedMessage }
    }
}

interface PostPilotAiService {
    suspend fun generatePost(
        request: ContentRequest,
        brand: BrandProfile?
    ): GeneratedPostResult

    suspend fun analyzeProductPhoto(
        bitmap: Bitmap,
        contextNote: String,
        languageCode: String,
        brand: BrandProfile?
    ): PhotoAnalysisResult

    suspend fun generateCampaign(
        request: CampaignRequest,
        brand: BrandProfile?
    ): GeneratedCampaignResult
}

/**
 * Pure JSON parsers exposed internally so JVM unit tests can validate schema parsing directly.
 */
object AiResponseParser {
    fun parsePost(rawJson: String): GeneratedPostResult {
        val json = JSONObject(rawJson)
        return GeneratedPostResult(
            hook = json.optString("hook").trim(),
            mainCaption = json.optString("mainCaption").trim(),
            alternativeCaption = json.optString("alternativeCaption").trim(),
            callToAction = json.optString("callToAction").trim(),
            hashtags = json.optJSONArray("hashtags").toStringList(limit = 30),
            visualConcept = json.optString("visualConcept").trim()
        )
    }

    fun parsePhotoAnalysis(rawJson: String): PhotoAnalysisResult {
        val json = JSONObject(rawJson)
        return PhotoAnalysisResult(
            visibleCharacteristics = json.optJSONArray("visibleCharacteristics").toStringList(limit = 15),
            productDescriptions = json.optJSONArray("productDescriptions").toStringList(limit = 6),
            advertisingConcepts = json.optJSONArray("advertisingConcepts").toStringList(limit = 6),
            promotionalCaptions = json.optJSONArray("promotionalCaptions").toStringList(limit = 6),
            contentIdeas = json.optJSONArray("contentIdeas").toStringList(limit = 8),
            shortVideoScript = json.optString("shortVideoScript").trim(),
            visualShotList = json.optJSONArray("visualShotList").toStringList(limit = 10)
        )
    }

    fun parseCampaign(rawJson: String, fallbackDuration: Int): GeneratedCampaignResult {
        val json = JSONObject(rawJson)
        val daysArr = json.optJSONArray("dailyPlan") ?: JSONArray()
        val days = (0 until daysArr.length()).mapNotNull { idx ->
            val item = daysArr.optJSONObject(idx) ?: return@mapNotNull null
            CampaignDayPlan(
                day = item.optInt("day", idx + 1),
                title = item.optString("title").trim(),
                platform = item.optString("platform", "instagram").trim().lowercase(),
                idea = item.optString("idea").trim(),
                caption = item.optString("caption").trim(),
                callToAction = item.optString("callToAction").trim(),
                visualDirection = item.optString("visualDirection").trim()
            )
        }
        return GeneratedCampaignResult(
            name = json.optString("name").trim(),
            concept = json.optString("concept").trim(),
            durationDays = json.optInt("durationDays", days.size.ifZero(fallbackDuration)).coerceIn(1, 30),
            dailyPlan = days
        )
    }

    fun buildBrandContext(brand: BrandProfile?): String {
        if (brand == null) return "Brand Profile: None provided yet. Write clean, modern, versatile marketing copy."
        return buildString {
            appendLine("Active Brand Identity:")
            appendLine("- Business Name: ${brand.businessName}")
            if (brand.description.isNotBlank()) appendLine("- Description: ${brand.description}")
            if (brand.audience.isNotBlank()) appendLine("- Audience: ${brand.audience}")
            appendLine("- Tone of Voice: ${brand.toneOfVoice}")
            appendLine("- Preferred Language: ${brand.preferredLanguage}")
            if (brand.guidelines.isNotBlank()) appendLine("- Brand Guidelines: ${brand.guidelines}")
            if (brand.wordsToUse.isNotEmpty()) appendLine("- Words to USE when natural: ${brand.wordsToUse.joinToString(", ")}")
            if (brand.wordsToAvoid.isNotEmpty()) appendLine("- Words to STRICTLY AVOID: ${brand.wordsToAvoid.joinToString(", ")}")
            if (!brand.visualReferenceNote.isNullOrBlank()) appendLine("- Visual Direction: ${brand.visualReferenceNote}")
            val primaryHex = BrandColorUtils.normalizeHex(brand.primaryColorHex)
            val secondaryHex = BrandColorUtils.normalizeHex(brand.secondaryColorHex)
            val colorParts = buildList {
                if (primaryHex != null) add("Primary $primaryHex")
                if (secondaryHex != null) add("Secondary $secondaryHex")
            }
            if (colorParts.isNotEmpty()) {
                appendLine("- Brand Colors: ${colorParts.joinToString(", ")}")
            }
        }.trim()
    }

    private fun JSONArray?.toStringList(limit: Int): List<String> {
        if (this == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until length().coerceAtMost(limit)) {
            val value = optString(i).trim()
            if (value.isNotEmpty()) result.add(value)
        }
        return result
    }

    private fun Int.ifZero(fallback: Int): Int = if (this == 0) fallback else this
}

/**
 * Firebase AI Logic implementation reading model IDs, thinking levels, and split-timeout
 * windows exclusively from [AiModelConfig] (zero hardcoded API keys, App Check required).
 */
class FirebasePostPilotAiService : PostPilotAiService {

    private val postSchema = Schema.obj(
        properties = mapOf(
            "hook" to Schema.string(description = "Attention-grabbing opening line tailored to the platform"),
            "mainCaption" to Schema.string(description = "Primary ready-to-post caption"),
            "alternativeCaption" to Schema.string(description = "Distinct A/B alternative caption"),
            "callToAction" to Schema.string(description = "Clear action-oriented closing CTA"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 12 relevant hashtags including # prefix"
            ),
            "visualConcept" to Schema.string(description = "Concrete visual or filming concept matching brand style")
        )
    )

    private val photoAnalysisSchema = Schema.obj(
        properties = mapOf(
            "visibleCharacteristics" to Schema.array(
                items = Schema.string(),
                description = "Strictly visible physical traits only; never invent specs, prices, or materials not clearly observable"
            ),
            "productDescriptions" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 honest, grounded product descriptions"
            ),
            "advertisingConcepts" to Schema.array(
                items = Schema.string(),
                description = "3 creative ad concepts respecting the unaltered product"
            ),
            "promotionalCaptions" to Schema.array(
                items = Schema.string(),
                description = "3 ready-to-use social captions"
            ),
            "contentIdeas" to Schema.array(
                items = Schema.string(),
                description = "4 to 5 social media post ideas"
            ),
            "shortVideoScript" to Schema.string(description = "Concise 15-30 second vertical video script with scene beats"),
            "visualShotList" to Schema.array(
                items = Schema.string(),
                description = "4 to 6 honest photography/video shots to capture"
            )
        )
    )

    private val campaignSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Memorable campaign name"),
            "concept" to Schema.string(description = "Cohesive overarching campaign concept"),
            "durationDays" to Schema.integer(description = "Number of campaign days"),
            "dailyPlan" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "day" to Schema.integer(description = "1-based day number"),
                        "title" to Schema.string(description = "Short day theme title"),
                        "platform" to Schema.enumeration(
                            values = listOf("instagram", "facebook", "tiktok", "linkedin", "x", "pinterest"),
                            description = "Primary social platform for this day"
                        ),
                        "idea" to Schema.string(description = "Post concept or angle"),
                        "caption" to Schema.string(description = "Platform-tailored ready-to-use caption"),
                        "callToAction" to Schema.string(description = "Suggested CTA"),
                        "visualDirection" to Schema.string(description = "Suggested visual direction")
                    )
                ),
                description = "Sequential daily plan entries matching durationDays"
            )
        )
    )

    private val primaryPostModel by lazy {
        buildModel(AiModelConfig.PRIMARY_GENERAL, postSchema, AiModelConfig.STRUCTURED_JSON_MAX_OUTPUT_TOKENS, POST_SYSTEM_INSTRUCTION)
    }
    private val fallbackPostModel by lazy {
        buildModel(AiModelConfig.FALLBACK_FAST, postSchema, AiModelConfig.STRUCTURED_JSON_MAX_OUTPUT_TOKENS, POST_SYSTEM_INSTRUCTION)
    }

    private val primaryPhotoModel by lazy {
        buildModel(AiModelConfig.PRIMARY_GENERAL, photoAnalysisSchema, AiModelConfig.STRUCTURED_JSON_MAX_OUTPUT_TOKENS, PHOTO_SYSTEM_INSTRUCTION)
    }
    private val fallbackPhotoModel by lazy {
        buildModel(AiModelConfig.FALLBACK_FAST, photoAnalysisSchema, AiModelConfig.STRUCTURED_JSON_MAX_OUTPUT_TOKENS, PHOTO_SYSTEM_INSTRUCTION)
    }

    private val primaryCampaignModel by lazy {
        buildModel(AiModelConfig.PRIMARY_GENERAL, campaignSchema, AiModelConfig.CAMPAIGN_MAX_OUTPUT_TOKENS, CAMPAIGN_SYSTEM_INSTRUCTION)
    }
    private val fallbackCampaignModel by lazy {
        buildModel(AiModelConfig.FALLBACK_FAST, campaignSchema, AiModelConfig.CAMPAIGN_MAX_OUTPUT_TOKENS, CAMPAIGN_SYSTEM_INSTRUCTION)
    }

    private fun buildModel(
        spec: GeminiModelSpec,
        schema: Schema,
        maxTokens: Int,
        systemPrompt: String
    ): GenerativeModel {
        val level = resolveThinkingLevel(spec.thinkingLevelName)
        return Firebase.ai.generativeModel(
            modelName = spec.modelName,
            systemInstruction = content { text(systemPrompt) },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    private fun resolveThinkingLevel(name: String): ThinkingLevel = when (name.uppercase()) {
        "MINIMAL" -> ThinkingLevel.MINIMAL
        "MEDIUM" -> ThinkingLevel.MEDIUM
        "HIGH" -> ThinkingLevel.HIGH
        else -> ThinkingLevel.LOW
    }

    override suspend fun generatePost(
        request: ContentRequest,
        brand: BrandProfile?
    ): GeneratedPostResult {
        val promptText = buildString {
            appendLine(AiResponseParser.buildBrandContext(brand))
            appendLine()
            appendLine("Create a high-converting social media post in language code '${request.language}'.")
            appendLine("Platform: ${request.platform.label} (respect native tone, length, and formatting conventions).")
            appendLine("Content Format: ${request.format.label}")
            appendLine("Topic: ${request.topic}")
            if (request.productOrService.isNotBlank()) appendLine("Product/Service: ${request.productOrService}")
            if (request.audience.isNotBlank()) appendLine("Target Audience: ${request.audience}")
            if (request.tone.isNotBlank()) appendLine("Desired Tone: ${request.tone}")
            if (request.objective.isNotBlank()) appendLine("Marketing Objective: ${request.objective}")
            if (request.callToAction.isNotBlank()) appendLine("Preferred Call to Action: ${request.callToAction}")
            appendLine()
            appendLine("Accuracy reminder: Only mention discounts, percentages, prices, deadlines, stock limits, guarantees, warranties, certifications, specs, or business claims if explicitly written above. If missing, write neutral promotional wording instead.")
        }

        val jsonString = streamWithFallback(primaryPostModel, fallbackPostModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        check(jsonString.isNotBlank()) { "AI returned an empty response." }
        return AiResponseParser.parsePost(jsonString)
    }

    override suspend fun analyzeProductPhoto(
        bitmap: Bitmap,
        contextNote: String,
        languageCode: String,
        brand: BrandProfile?
    ): PhotoAnalysisResult {
        val promptContent = content {
            image(bitmap)
            text(
                buildString {
                    appendLine(AiResponseParser.buildBrandContext(brand))
                    appendLine()
                    appendLine("Output language code: '$languageCode'.")
                    if (contextNote.isNotBlank()) {
                        appendLine("User context (verify visually, do not fabricate hidden specs): $contextNote")
                    }
                    appendLine("Analyze strictly what is visibly present in this photograph and produce grounded marketing assets.")
                    appendLine("Accuracy reminder: Do NOT invent discounts, prices, promo deadlines, stock limits, guarantees, warranties, certifications, hidden dimensions, or unverified claims.")
                }
            )
        }

        val jsonString = streamWithFallback(primaryPhotoModel, fallbackPhotoModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        check(jsonString.isNotBlank()) { "AI returned an empty photo analysis." }
        return AiResponseParser.parsePhotoAnalysis(jsonString)
    }

    override suspend fun generateCampaign(
        request: CampaignRequest,
        brand: BrandProfile?
    ): GeneratedCampaignResult {
        val safeDays = request.durationDays.coerceIn(3, 14)
        val promptText = buildString {
            appendLine(AiResponseParser.buildBrandContext(brand))
            appendLine()
            appendLine("Create a complete $safeDays-day multi-platform social media campaign in language code '${request.language}'.")
            appendLine("Objective: ${request.objective}")
            appendLine("Product/Service: ${request.productOrService}")
            appendLine("Target Audience: ${request.audience}")
            appendLine("Tone: ${request.tone}")
            appendLine("Return exactly $safeDays sequential dailyPlan items covering varied social platforms.")
            appendLine("Accuracy reminder: Do NOT invent discounts, percentages, prices, promo codes, deadlines, stock limits, guarantees, warranties, certifications, specs, or business claims not explicitly written above. Use neutral promotional wording whenever details are missing.")
        }

        val jsonString = streamWithFallback(primaryCampaignModel, fallbackCampaignModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        check(jsonString.isNotBlank()) { "AI returned an empty campaign." }
        return AiResponseParser.parseCampaign(jsonString, safeDays)
    }

    private suspend fun <T> streamWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(AiModelConfig.PRIMARY_GENERAL.timeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to ${AiModelConfig.FALLBACK_FAST.modelName}", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!AiFallbackPolicy.shouldFallback(e)) {
                throw e
            }
            Log.w(TAG, "Primary model (${AiModelConfig.PRIMARY_GENERAL.modelName}) unavailable or not found; failing over to ${AiModelConfig.FALLBACK_FAST.modelName}", e)
        }
        return withTimeout(AiModelConfig.FALLBACK_FAST.timeoutMs) { block(fallback) }
    }

    companion object {
        private const val ACCURACY_GUARDRAIL =
            "CRITICAL ACCURACY RULES: NEVER invent, assume, or fabricate discounts, percentages, prices, promo codes, free shipping, deadlines, limited-time offers, stock limitations, scarcity counts, guarantees, warranties, certifications, product specifications, materials, or unverified business claims. " +
                "Only include commercial details explicitly provided in the user input, brand profile, or directly observable source data. " +
                "When important commercial details are missing, write clear, neutral, engaging promotional wording without inventing specifics."

        private const val POST_SYSTEM_INSTRUCTION =
            "You are a senior international social media marketing copywriter. " +
                "Write authentic, concise, high-converting copy tailored strictly to the brand voice, banned/preferred vocabulary, target language, and platform. " +
                ACCURACY_GUARDRAIL + " " +
                "Return raw JSON matching the required schema."

        private const val PHOTO_SYSTEM_INSTRUCTION =
            "You are an ethical ecommerce product marketing analyst. " +
                "Report ONLY characteristics clearly visible in the photograph. NEVER invent technical specifications, certifications, dimensions, prices, or materials not directly observable. " +
                ACCURACY_GUARDRAIL + " " +
                "Never suggest digitally altering or misrepresenting the actual product. Return raw JSON matching the required schema."

        private const val CAMPAIGN_SYSTEM_INSTRUCTION =
            "You are a senior brand campaign strategist. " +
                "Build cohesive multi-day campaigns with clear progression (teaser, value, proof, launch, engagement, CTA) matching the active brand voice and requested language. " +
                ACCURACY_GUARDRAIL + " " +
                "Return raw JSON matching the required schema."
    }
}
