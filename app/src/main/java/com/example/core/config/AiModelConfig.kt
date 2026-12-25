package com.example.core.config

/**
 * Centralized, configurable Gemini model identifiers for Firebase AI Logic.
 * Update model names or thinking levels here without modifying feature screens or ViewModels.
 *
 * Verified supported Firebase AI Logic models:
 * - Primary: gemini-4-hydrogen (ThinkingLevel.LOW — MINIMAL is unsupported on Gemini 4 Hydrogen)
 * - Fallback: gemini-3.5-flash-lite (ThinkingLevel.MINIMAL)
 *
 * Production note: When trusted Cloud Functions are deployed (see docs/BACKEND_CLOUD_FUNCTIONS_CONTRACT.md),
 * move authoritative model selection to Remote Config / backend environment variables.
 */
data class GeminiModelSpec(
    val modelName: String,
    val thinkingLevelName: String,
    val timeoutMs: Long
)

object AiModelConfig {
    val PRIMARY_GENERAL = GeminiModelSpec(
        modelName = "gemini-4-hydrogen",
        thinkingLevelName = "LOW",
        timeoutMs = 25_000L
    )

    val FALLBACK_FAST = GeminiModelSpec(
        modelName = "gemini-3.5-flash-lite",
        thinkingLevelName = "MINIMAL",
        timeoutMs = 35_000L
    )

    const val STRUCTURED_JSON_MAX_OUTPUT_TOKENS: Int = 4096
    const val CAMPAIGN_MAX_OUTPUT_TOKENS: Int = 8192
    const val MAX_INLINE_IMAGE_BYTES: Long = 18L * 1024L * 1024L
}
