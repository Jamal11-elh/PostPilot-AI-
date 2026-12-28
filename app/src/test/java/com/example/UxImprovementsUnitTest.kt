package com.example

import com.example.core.ai.AccuracyWarningCategory
import com.example.core.ai.AiClaimValidator
import com.example.core.data.UserErrorCategory
import com.example.core.data.UserFacingErrorMapper
import com.example.core.data.UserFriendlyErrorMessages
import com.example.core.localization.AppLocale
import com.example.core.localization.profileStringsFor
import com.example.core.localization.stringsFor
import com.example.core.localization.studioStringsFor
import com.example.core.model.BrandProfile
import com.example.core.model.CampaignDayPlan
import com.example.core.model.ContentFormat
import com.example.core.model.ContentRequest
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.GeneratedPostResult
import com.example.core.model.PhotoAnalysisResult
import com.example.core.model.SocialPlatform
import com.example.ui.components.PlannedDatePickerUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UxImprovementsUnitTest {

    // -------------------------------------------------------------------------
    // PlannedDatePickerUtils (UTC date-only conversion, zero timezone drift)
    // -------------------------------------------------------------------------

    @Test
    fun datePickerUtils_roundTripsIsoDatesAcrossTimeZonesWithoutShift() {
        val originalTz = TimeZone.getDefault()
        val testTimeZones = listOf(
            "UTC",
            "America/Los_Angeles",
            "Pacific/Honolulu",
            "Asia/Tokyo",
            "Pacific/Auckland"
        )
        val dates = listOf("2024-02-29", "2025-12-31", "2026-01-01", "2026-07-15", "2026-12-27")

        try {
            testTimeZones.forEach { tzId ->
                TimeZone.setDefault(TimeZone.getTimeZone(tzId))
                dates.forEach { iso ->
                    val millis = PlannedDatePickerUtils.isoDateToUtcMillis(iso)
                    assertTrue("Expected non-null millis for $iso in $tzId", millis != null)
                    assertEquals(
                        "Date shifted for $iso in $tzId",
                        iso,
                        PlannedDatePickerUtils.utcMillisToIsoDate(millis!!)
                    )
                }
            }
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun datePickerUtils_invalidDatesReturnNullAndFallbackToTodayIso() {
        assertNull(PlannedDatePickerUtils.isoDateToUtcMillis(""))
        assertNull(PlannedDatePickerUtils.isoDateToUtcMillis("2026-13-01"))
        assertNull(PlannedDatePickerUtils.isoDateToUtcMillis("2025-02-29"))
        assertNull(PlannedDatePickerUtils.isoDateToUtcMillis("27/12/2026"))

        val fallbackIso = "2026-12-27"
        val resolved = PlannedDatePickerUtils.initialPickerMillis("invalid-date", todayIso = fallbackIso)
        assertEquals(fallbackIso, PlannedDatePickerUtils.utcMillisToIsoDate(resolved))

        val valid = PlannedDatePickerUtils.initialPickerMillis("2027-03-14", todayIso = fallbackIso)
        assertEquals("2027-03-14", PlannedDatePickerUtils.utcMillisToIsoDate(valid))
    }

    // -------------------------------------------------------------------------
    // AiClaimValidator (multilingual ungrounded commercial claim safeguards)
    // -------------------------------------------------------------------------

    @Test
    fun claimValidator_flagsUngroundedCommercialClaimsAcrossLocales() {
        assertTrue(
            AiClaimValidator.validateText("Grab 20% off your first order!", "Organic skincare launch")
                .contains(AccuracyWarningCategory.DISCOUNT)
        )
        assertTrue(
            AiClaimValidator.validateText("Profitez d'une remise exceptionnelle", "Nouvelle collection")
                .contains(AccuracyWarningCategory.DISCOUNT)
        )
        assertTrue(
            AiClaimValidator.validateText("Aprovecha este descuento hoy", "Lanzamiento de producto")
                .contains(AccuracyWarningCategory.DISCOUNT)
        )
        assertTrue(
            AiClaimValidator.validateText("احصل على خصم رائع الآن", "إطلاق منتج جديد")
                .contains(AccuracyWarningCategory.DISCOUNT)
        )

        assertTrue(
            AiClaimValidator.validateText("Now starting at $49!", "Handmade leather bag")
                .contains(AccuracyWarningCategory.PRICE)
        )
        assertTrue(
            AiClaimValidator.validateText("Seulement 150 MAD en boutique", "Sac artisanal")
                .contains(AccuracyWarningCategory.PRICE)
        )

        assertTrue(
            AiClaimValidator.validateText("Hurry, offer ends tonight!", "Weekend café event")
                .contains(AccuracyWarningCategory.DEADLINE)
        )
        assertTrue(
            AiClaimValidator.validateText("Dernier jour pour réserver", "Atelier de céramique")
                .contains(AccuracyWarningCategory.DEADLINE)
        )
        assertTrue(
            AiClaimValidator.validateText("Solo hoy en tienda", "Colección de verano")
                .contains(AccuracyWarningCategory.DEADLINE)
        )
        assertTrue(
            AiClaimValidator.validateText("عرض لفترة محدودة", "عطر جديد")
                .contains(AccuracyWarningCategory.DEADLINE)
        )

        assertTrue(
            AiClaimValidator.validateText("Only 3 left in stock!", "Ceramic mug")
                .contains(AccuracyWarningCategory.STOCK)
        )
        assertTrue(
            AiClaimValidator.validateText("Stock limité en magasin", "Café de spécialité")
                .contains(AccuracyWarningCategory.STOCK)
        )

        assertTrue(
            AiClaimValidator.validateText("Backed by a money-back guarantee.", "Daily planner")
                .contains(AccuracyWarningCategory.GUARANTEE)
        )
        assertTrue(
            AiClaimValidator.validateText("ضمان استرجاع كامل", "منتج للعناية")
                .contains(AccuracyWarningCategory.GUARANTEE)
        )
    }

    @Test
    fun claimValidator_allowsExplicitlyProvidedClaimsAndNeutralCopy() {
        val brand = BrandProfile(
            businessName = "Atelier Sol",
            description = "Handcrafted ceramics with lifetime warranty.",
            audience = "Home decor lovers"
        )
        val request = ContentRequest(
            platform = SocialPlatform.INSTAGRAM,
            format = ContentFormat.PROMOTIONAL,
            topic = "Autumn pop-up event with 15% off select bowls",
            productOrService = "Stoneware set priced at €29",
            audience = "Design enthusiasts",
            tone = "Warm",
            language = "en",
            objective = "Drive visits",
            callToAction = "Visit our studio"
        )
        val sourceText = AiClaimValidator.buildSourceTextForPost(request, brand)

        val groundedPost = GeneratedPostResult(
            hook = "Meet our stoneware set.",
            mainCaption = "Drop by our pop-up for 15% off select bowls and explore our stoneware set at €29, backed by our lifetime warranty.",
            alternativeCaption = "Crafted for slow mornings and warm tables.",
            hashtags = listOf("#ceramics"),
            callToAction = "Visit our studio",
            visualConcept = "Natural sunlight on a wooden table"
        )
        assertTrue(AiClaimValidator.validatePost(groundedPost, sourceText).isEmpty())

        val neutralPost = GeneratedPostResult(
            hook = "Crafted with care for everyday rituals.",
            mainCaption = "Discover the texture and calm simplicity of our latest collection. Reach out to learn more or schedule a visit.",
            alternativeCaption = "Quiet design made to be enjoyed every day.",
            hashtags = listOf("#handmade"),
            callToAction = "Send us a message for details",
            visualConcept = "Close-up texture shot"
        )
        assertTrue(AiClaimValidator.validatePost(neutralPost, "New homeware collection").isEmpty())
    }

    @Test
    fun claimValidator_checksPhotoAndCampaignOutputs() {
        val photo = PhotoAnalysisResult(
            visibleCharacteristics = listOf("Glass bottle"),
            productDescriptions = listOf("Minimalist serum"),
            advertisingConcepts = listOf("Studio lighting"),
            promotionalCaptions = listOf("Save $20 with our flash sale!"),
            contentIdeas = listOf("Morning routine"),
            shortVideoScript = "Hold bottle in soft light",
            visualShotList = listOf("Wide shot")
        )
        val photoWarnings = AiClaimValidator.validatePhotoAnalysis(photo, "New serum photo")
        assertTrue(photoWarnings.contains(AccuracyWarningCategory.DISCOUNT))
        assertTrue(photoWarnings.contains(AccuracyWarningCategory.PRICE))

        val campaign = GeneratedCampaignResult(
            name = "Launch Week",
            concept = "Showcase craftsmanship",
            durationDays = 1,
            dailyPlan = listOf(
                CampaignDayPlan(
                    day = 1,
                    title = "Day 1",
                    platform = SocialPlatform.INSTAGRAM.key,
                    idea = "Intro",
                    caption = "Almost sold out — get yours while supplies last!",
                    callToAction = "DM us",
                    visualDirection = "Flatlay"
                )
            )
        )
        val campaignWarnings = AiClaimValidator.validateCampaign(campaign, "Artisan bakery")
        assertEquals(listOf(AccuracyWarningCategory.STOCK), campaignWarnings)
    }

    // -------------------------------------------------------------------------
    // UserFacingErrorMapper & leak-free localization across EN / FR / ES / AR
    // -------------------------------------------------------------------------

    @Test
    fun errorMapper_classifiesSdkAndMessageErrorsCorrectly() {
        val fsPermDenied = FirebaseFirestoreException(
            "PERMISSION_DENIED: Missing or insufficient permissions.",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        assertEquals(UserErrorCategory.PERMISSION_DENIED, UserFacingErrorMapper.classify(fsPermDenied))

        val fsUnauth = FirebaseFirestoreException(
            "UNAUTHENTICATED",
            FirebaseFirestoreException.Code.UNAUTHENTICATED
        )
        assertEquals(UserErrorCategory.SESSION_EXPIRED, UserFacingErrorMapper.classify(fsUnauth))

        val fsUnavailable = FirebaseFirestoreException(
            "UNAVAILABLE",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
        assertEquals(UserErrorCategory.NETWORK_UNAVAILABLE, UserFacingErrorMapper.classify(fsUnavailable))

        val fsTimeout = FirebaseFirestoreException(
            "DEADLINE_EXCEEDED",
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        )
        assertEquals(UserErrorCategory.TIMEOUT, UserFacingErrorMapper.classify(fsTimeout))

        val fsQuota = FirebaseFirestoreException(
            "RESOURCE_EXHAUSTED",
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
        )
        assertEquals(UserErrorCategory.SERVICE_BUSY, UserFacingErrorMapper.classify(fsQuota))

        assertEquals(UserErrorCategory.TIMEOUT, UserFacingErrorMapper.classify(SocketTimeoutException("read timed out")))
        assertEquals(UserErrorCategory.NETWORK_UNAVAILABLE, UserFacingErrorMapper.classify(UnknownHostException("offline")))
        assertEquals(UserErrorCategory.NETWORK_UNAVAILABLE, UserFacingErrorMapper.classify(IOException("broken pipe")))
        assertEquals(
            UserErrorCategory.SERVICE_UNAVAILABLE,
            UserFacingErrorMapper.classify(IllegalStateException("App Check token rejected with 403"))
        )
        assertEquals(
            UserErrorCategory.SERVICE_BUSY,
            UserFacingErrorMapper.classify(RuntimeException("HTTP 429 too many requests"))
        )
        assertEquals(
            UserErrorCategory.TIMEOUT,
            UserFacingErrorMapper.classify(RuntimeException("Gateway timeout 504"))
        )
        assertEquals(
            UserErrorCategory.VALIDATION,
            UserFacingErrorMapper.classify(IllegalArgumentException("unexpected invalid field"))
        )
        assertEquals(
            UserErrorCategory.GENERIC,
            UserFacingErrorMapper.classify(IllegalStateException("unexpected internal state"))
        )
    }

    @Test
    fun errorMapper_andAllLocalizedErrorStrings_doNotLeakTechnicalDetails() {
        val sampleErrors = listOf(
            FirebaseFirestoreException("Missing or insufficient permissions.", FirebaseFirestoreException.Code.PERMISSION_DENIED),
            FirebaseFirestoreException("UNAUTHENTICATED", FirebaseFirestoreException.Code.UNAUTHENTICATED),
            FirebaseFirestoreException("UNAVAILABLE", FirebaseFirestoreException.Code.UNAVAILABLE),
            FirebaseFirestoreException("DEADLINE_EXCEEDED", FirebaseFirestoreException.Code.DEADLINE_EXCEEDED),
            FirebaseFirestoreException("RESOURCE_EXHAUSTED", FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED),
            IllegalStateException("App Check error 403 on gemini-4-hydrogen"),
            IllegalArgumentException("unexpected failure")
        )

        AppLocale.entries.forEach { locale ->
            val app = stringsFor(locale)
            val studio = studioStringsFor(locale)
            val profile = profileStringsFor(locale)

            val appMessages = UserFriendlyErrorMessages(
                permissionDenied = app.errPermissionDenied,
                sessionExpired = app.errSessionExpired,
                networkUnavailable = app.errNetworkUnavailable,
                timeout = app.errRequestTimedOut,
                serviceBusy = app.errServiceBusy,
                serviceUnavailable = app.errServiceUnavailable
            )
            sampleErrors.forEach { err ->
                val resolved = UserFacingErrorMapper.resolve(err, appMessages, fallback = app.errUpdateCalendar)
                assertTrue("Blank resolved error for $locale", resolved.isNotBlank())
                assertFalse("Technical leak in [$locale]: $resolved", UserFacingErrorMapper.containsTechnicalLeak(resolved))
            }

            val stringsToCheck = listOf(
                app.errPermissionDenied,
                app.errSessionExpired,
                app.errNetworkUnavailable,
                app.errRequestTimedOut,
                app.errServiceBusy,
                app.errServiceUnavailable,
                app.errInvalidDate,
                app.errScheduleDraft,
                app.errScheduleCampaign,
                app.errMoveDraft,
                app.errUpdateCalendar,
                app.errDeleteCalendar,
                studio.errPermissionDenied,
                studio.errSessionExpired,
                studio.errNetworkUnavailable,
                studio.errServiceUnavailable,
                studio.errAppCheckBlocked,
                studio.errQuotaReached,
                studio.errAiFailedGenericFmt.format("draft"),
                studio.errAiTimeoutFmt.format(30),
                studio.errSavePostFmt.format(app.errPermissionDenied),
                studio.errSaveCampaignFmt.format(app.errPermissionDenied),
                studio.saveDraft,
                studio.savedToFirestore,
                studio.saveCampaign,
                studio.campaignSaved,
                studio.moreOptionsLabel,
                studio.fewerOptionsLabel,
                studio.pickerOkLabel,
                studio.accuracyWarningTitle,
                studio.accuracyWarningBodyFmt.format(studio.accuracyCatDiscount),
                profile.errUploadPermissionDenied,
                profile.errUploadBucketNotConfigured,
                profile.errUploadNetwork,
                profile.errUploadQuotaExceeded
            )

            stringsToCheck.forEach { value ->
                assertTrue("Blank localized string in $locale", value.isNotBlank())
                assertFalse(
                    "Technical term leaked in [$locale]: $value",
                    UserFacingErrorMapper.containsTechnicalLeak(value)
                )
            }
        }
    }
}
