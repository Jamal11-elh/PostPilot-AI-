package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.core.ai.AiFallbackPolicy
import com.example.core.ai.AiResponseParser
import com.example.core.config.AiModelConfig
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.localization.profileStringsFor
import com.example.core.localization.stringsFor
import com.example.core.localization.studioStringsFor
import com.example.core.model.BrandProfile
import com.example.core.model.ContentFormat
import com.example.core.model.ContentLibraryHelper
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.SocialPlatform
import com.example.ui.profile.DeleteAccountDialog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PostPilotTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CriticalJourneysTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // ---------- Task 2: AI model IDs & fallback policy ----------

    @Test
    fun aiFallbackPolicy_triggersOnModelNotFoundAndTransientErrors() {
        assertEquals("gemini-4-hydrogen", AiModelConfig.PRIMARY_GENERAL.modelName)
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.FALLBACK_FAST.modelName)

        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 404: Model not found")))
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("NOT_FOUND: publishers/google/models/gemini-4-hydrogen")))
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("This model does not exist or is no longer available.")))
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("model is not supported for generateContent")))
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("Unknown model requested")))
        assertTrue(
            AiFallbackPolicy.shouldFallback(
                RuntimeException("wrapper failure", IllegalStateException("models/x is not found"))
            )
        )
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 429 Too Many Requests")))
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 503 Service Unavailable")))
        assertTrue(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 504 Deadline Exceeded")))

        val timeoutError = runCatching {
            runBlocking {
                withTimeout(1) {
                    kotlinx.coroutines.delay(500)
                }
            }
        }.exceptionOrNull()!!
        assertTrue(AiFallbackPolicy.shouldFallback(timeoutError))
    }

    @Test
    fun aiFallbackPolicy_doesNotFallbackOnAuthOrAppCheckOrBadRequest() {
        assertFalse(AiFallbackPolicy.shouldFallback(RuntimeException("App Check token invalid")))
        assertFalse(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 400 Bad Request: invalid JSON schema")))
        assertFalse(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 401 Unauthorized")))
        assertFalse(AiFallbackPolicy.shouldFallback(RuntimeException("HTTP 403 Forbidden: API key rejected")))
        assertFalse(AiFallbackPolicy.shouldFallback(RuntimeException("Unexpected client parsing exception")))
    }

    // ---------- Task 3: Brand -> Generate Post -> Save -> Reopen in Library ----------

    @Test
    fun brandToLibraryRoundTrip_parsesSavesAndReopensGeneratedPost() {
        val brand = BrandProfile(
            id = "brand_aurora_1",
            userId = "user_123",
            businessName = "Aurora Roasters",
            description = "Specialty coffee roastery",
            audience = "Remote creatives",
            toneOfVoice = "Warm, concise, premium",
            preferredLanguage = "en"
        )
        val rawAiJson = """
            {
              "hook": "Your morning pour-over just got simpler.",
              "mainCaption": "Meet Aurora Single-Origin Ethiopian roast — floral notes, bright finish.",
              "alternativeCaption": "Small-batch roasted every Tuesday for crisp, balanced cups.",
              "callToAction": "Order yours from the link in bio.",
              "hashtags": ["#AuroraRoasters", "#SpecialtyCoffee", "#PourOver"],
              "visualConcept": "Warm sunlight hitting a matte ceramic cup on travertine."
            }
        """.trimIndent()

        val parsed = AiResponseParser.parsePost(rawAiJson)
        val savedRecord = GeneratedContentRecord(
            id = "content_001",
            userId = brand.userId,
            brandId = brand.id,
            platform = SocialPlatform.INSTAGRAM.key,
            format = ContentFormat.PROMOTIONAL.key,
            topic = "Ethiopian Single-Origin Launch",
            hook = parsed.hook,
            mainCaption = parsed.mainCaption,
            alternativeCaption = parsed.alternativeCaption,
            callToAction = parsed.callToAction,
            hashtags = parsed.hashtags,
            visualConcept = parsed.visualConcept,
            language = brand.preferredLanguage,
            status = ContentStatus.DRAFT.key
        )
        val otherBrandPost = savedRecord.copy(
            id = "content_002",
            brandId = "brand_other",
            platform = SocialPlatform.LINKEDIN.key,
            topic = "Quarterly Hiring Update",
            hashtags = listOf("#Hiring"),
            status = ContentStatus.READY.key
        )

        val library = listOf(savedRecord, otherBrandPost)

        val byTopic = ContentLibraryHelper.filterPosts(
            posts = library,
            query = "ethiopian",
            platformFilter = SocialPlatform.INSTAGRAM,
            statusFilter = ContentStatus.DRAFT,
            brandIdFilter = brand.id
        )
        assertEquals(1, byTopic.size)
        assertEquals("content_001", byTopic.first().id)

        val byHashtag = ContentLibraryHelper.filterPosts(
            posts = library,
            query = "#pourover",
            platformFilter = null,
            statusFilter = null,
            brandIdFilter = null
        )
        assertEquals(1, byHashtag.size)
        assertEquals("content_001", byHashtag.first().id)

        val exportText = ContentLibraryHelper.formatPostExport(byTopic.first())
        assertTrue(exportText.contains(parsed.hook))
        assertTrue(exportText.contains(parsed.mainCaption))
        assertTrue(exportText.contains(parsed.callToAction))
        assertTrue(exportText.contains("#SpecialtyCoffee"))
    }

    // ---------- Task 4: DeleteAccountDialog confirmation gating ----------

    @Test
    fun deleteAccountDialog_requiresAcknowledgmentBeforeConfirm() {
        var confirmedCount = 0

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides stringsFor(AppLocale.EN),
                LocalProfileStrings provides profileStringsFor(AppLocale.EN)
            ) {
                PostPilotTheme(locale = AppLocale.EN, themeMode = AppThemeMode.DARK) {
                    DeleteAccountDialog(
                        email = "owner@example.com",
                        isDeleting = false,
                        errorMessage = null,
                        onConfirmDelete = { confirmedCount++ },
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_account_button").assertIsNotEnabled()

        composeTestRule.onNodeWithTag("delete_account_ack_row").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_delete_account_button")
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, confirmedCount)
    }

    @Test
    fun deleteAccountDialog_showsErrorMessageWhenProvided() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides stringsFor(AppLocale.EN),
                LocalProfileStrings provides profileStringsFor(AppLocale.EN)
            ) {
                PostPilotTheme(locale = AppLocale.EN, themeMode = AppThemeMode.LIGHT) {
                    DeleteAccountDialog(
                        email = "owner@example.com",
                        isDeleting = false,
                        errorMessage = "Account deletion cancelled.",
                        onConfirmDelete = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("delete_account_error_text").assertIsDisplayed()
    }

    // ---------- Task 5: Localization completeness across EN, FR, ES, AR ----------

    @Test
    fun allLocalizations_haveNonBlankFieldsAndMatchingFormatPlaceholders() {
        val formatTokenRegex = Regex("%(?:\\d+\\$)?[sd]")

        fun checkBundle(name: String, english: Any, localized: Any, locale: AppLocale) {
            val fields = english::class.java.declaredFields
                .filter { it.type == String::class.java }
            for (field in fields) {
                field.isAccessible = true
                val enVal = field.get(english) as String
                val locVal = field.get(localized) as String
                assertTrue(
                    "$name.${field.name} is blank for ${locale.code}",
                    locVal.isNotBlank()
                )
                val enTokens = formatTokenRegex.findAll(enVal).map { it.value }.sorted().toList()
                val locTokens = formatTokenRegex.findAll(locVal).map { it.value }.sorted().toList()
                assertEquals(
                    "$name.${field.name} format tokens mismatch for ${locale.code}: en='$enVal' loc='$locVal'",
                    enTokens,
                    locTokens
                )
            }
        }

        val enApp = stringsFor(AppLocale.EN)
        val enStudio = studioStringsFor(AppLocale.EN)
        val enProfile = profileStringsFor(AppLocale.EN)

        for (locale in AppLocale.entries) {
            checkBundle("AppStrings", enApp, stringsFor(locale), locale)
            checkBundle("StudioStrings", enStudio, studioStringsFor(locale), locale)
            checkBundle("ProfileStrings", enProfile, profileStringsFor(locale), locale)
        }
    }
}
