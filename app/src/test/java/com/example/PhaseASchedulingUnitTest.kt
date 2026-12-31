package com.example

import com.example.core.data.PostPilotRepository
import com.example.core.data.UserErrorCategory
import com.example.core.data.UserFacingErrorMapper
import com.example.core.data.UserFriendlyErrorMessages
import com.example.core.firebase.OperationType
import com.example.core.firebase.buildPayloadSchemaSummary
import com.example.core.firebase.buildSanitizedFirestoreErrorJson
import com.example.core.firebase.sanitizeFirestorePath
import com.example.core.localization.AppLocale
import com.example.core.localization.stringsFor
import com.example.core.localization.studioStringsFor
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhaseASchedulingUnitTest {

    @Test
    fun sanitizeFirestorePath_redactsUidsAndDocumentIds() {
        assertEquals(
            "users/<uid>/calendarPosts/<id>",
            sanitizeFirestorePath("users/secretUid12345/calendarPosts/plan_abcdef123456")
        )
        assertEquals(
            "users/<uid>/generatedContent/<id>",
            sanitizeFirestorePath("/users/user_999/generatedContent/content_xyz/")
        )
        assertEquals(
            "users/<uid>/calendarPosts",
            sanitizeFirestorePath("users/user_999/calendarPosts")
        )
        assertEquals("<unknown>", sanitizeFirestorePath(null))
        assertEquals("<unknown>", sanitizeFirestorePath("   "))
    }

    @Test
    fun buildPayloadSchemaSummary_recordsTypesOnlyWithoutPrivateValues() {
        val secretCaption = "Private launch offer caption for VIP clients"
        val secretUid = "uid_super_secret_789"
        val payload = mapOf<String, Any?>(
            "userId" to secretUid,
            "brandId" to "brand_alpha",
            "title" to "Sales",
            "caption" to secretCaption,
            "platform" to "instagram",
            "plannedDate" to "2027-01-14",
            "status" to "planned",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "optionalNull" to null
        )

        val summary = buildPayloadSchemaSummary(payload)
        assertEquals("string", summary["userId"])
        assertEquals("string", summary["title"])
        assertEquals("string", summary["caption"])
        assertEquals("fieldValue", summary["createdAt"])
        assertEquals("null", summary["optionalNull"])

        val serialized = summary.toString()
        assertFalse(serialized.contains(secretCaption))
        assertFalse(serialized.contains(secretUid))
        assertFalse(serialized.contains("Sales"))
        assertFalse(serialized.contains("brand_alpha"))
    }

    @Test
    fun buildSanitizedFirestoreErrorJson_omitsAllPrivateDataAndKeepsDiagnostics() {
        val rawUid = "private_firebase_uid_456"
        val rawEmail = "owner@example.com"
        val rawToken = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9"
        val exception = FirebaseFirestoreException(
            "PERMISSION_DENIED for $rawUid ($rawEmail) token=$rawToken",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )

        val jsonText = buildSanitizedFirestoreErrorJson(
            exception = exception,
            operationType = OperationType.WRITE,
            path = "users/$rawUid/calendarPosts/plan_abc123",
            hasCurrentUser = true,
            targetUidMatchesAuth = true,
            payloadSchema = mapOf("title" to "string", "createdAt" to "fieldValue")
        )

        assertFalse("Must not leak UID", jsonText.contains(rawUid))
        assertFalse("Must not leak email", jsonText.contains(rawEmail))
        assertFalse("Must not leak token", jsonText.contains(rawToken))
        assertFalse("Must not leak doc ID", jsonText.contains("plan_abc123"))

        val json = JSONObject(jsonText)
        assertEquals("write", json.getString("operationType"))
        assertEquals("users/<uid>/calendarPosts/<id>", json.getString("path"))
        assertEquals("FirebaseFirestoreException", json.getString("exceptionClass"))
        assertEquals("PERMISSION_DENIED", json.getString("firestoreCode"))
        assertTrue(json.getBoolean("hasCurrentUser"))
        assertTrue(json.getBoolean("uidMatchesPath"))
        assertEquals("string", json.getJSONObject("payloadSchema").getString("title"))
        assertEquals("fieldValue", json.getJSONObject("payloadSchema").getString("createdAt"))
    }

    @Test
    fun generatePendingPostId_matchesFirestoreIdRuleAndIsUnique() {
        val validIdRegex = Regex("^[a-zA-Z0-9_\\-]+$")
        val generated = (1..20).map { PostPilotRepository.generatePendingPostId() }
        assertEquals(20, generated.toSet().size)
        generated.forEach { id ->
            assertTrue("Expected ID length in 1..128: $id", id.length in 1..128)
            assertTrue("Expected valid Firestore ID chars: $id", validIdRegex.matches(id))
        }
    }

    @Test
    fun errorMapper_separatesAuthValidationAndPermissionCategories() {
        assertEquals(
            UserErrorCategory.VALIDATION,
            UserFacingErrorMapper.classify(IllegalArgumentException("Title is required"))
        )
        assertEquals(
            UserErrorCategory.VALIDATION,
            UserFacingErrorMapper.classify(
                FirebaseFirestoreException("Invalid field", FirebaseFirestoreException.Code.INVALID_ARGUMENT)
            )
        )
        assertEquals(
            UserErrorCategory.SESSION_EXPIRED,
            UserFacingErrorMapper.classify(
                IllegalStateException("User must be signed in with Google before accessing Firestore.")
            )
        )

        AppLocale.entries.forEach { locale ->
            val app = stringsFor(locale)
            val studio = studioStringsFor(locale)
            val messages = UserFriendlyErrorMessages(
                permissionDenied = app.errPermissionDenied,
                sessionExpired = app.errSessionExpired,
                networkUnavailable = app.errNetworkUnavailable,
                timeout = app.errRequestTimedOut,
                serviceBusy = app.errServiceBusy,
                serviceUnavailable = app.errServiceUnavailable,
                validationError = app.errInvalidInput
            )
            assertEquals(
                app.errInvalidInput,
                UserFacingErrorMapper.resolve(IllegalArgumentException("bad"), messages, "fallback")
            )
            assertFalse(UserFacingErrorMapper.containsTechnicalLeak(app.errInvalidInput))
            assertFalse(UserFacingErrorMapper.containsTechnicalLeak(app.errPermissionDenied))
            assertFalse(UserFacingErrorMapper.containsTechnicalLeak(studio.errPermissionDenied))
            // Permission denied copy must not tell a signed-in user to sign in again.
            assertFalse(
                "EN/FR/ES/AR permission error should not blame sign-in: ${app.errPermissionDenied}",
                app.errPermissionDenied.contains("sign in again", ignoreCase = true) ||
                    app.errPermissionDenied.contains("reconnectez-vous", ignoreCase = true) ||
                    app.errPermissionDenied.contains("inicia sesión", ignoreCase = true) ||
                    app.errPermissionDenied.contains("تسجيل الدخول", ignoreCase = true)
            )
        }
    }

    @Test
    fun buildCalendarCreatePayload_matchesFirestoreCreateRuleKeys() {
        val requiredCreateKeys = setOf(
            "userId", "title", "caption", "platform", "plannedDate", "status", "createdAt", "updatedAt"
        )
        val allowedCreateKeys = requiredCreateKeys + setOf("brandId", "linkedContentId", "linkedCampaignId")
        val ts = FieldValue.serverTimestamp()

        val minimal = PostPilotRepository.buildCalendarCreatePayload(
            userId = "uid_123",
            brandId = null,
            title = "Launch Post",
            caption = "Hello world",
            platform = "instagram",
            plannedDate = "2027-02-01",
            status = "planned",
            linkedContentId = null,
            linkedCampaignId = null,
            createdAt = ts,
            updatedAt = ts
        )
        assertTrue(minimal.keys.containsAll(requiredCreateKeys))
        assertTrue(allowedCreateKeys.containsAll(minimal.keys))
        assertFalse(minimal.containsKey("brandId"))
        assertFalse(minimal.containsKey("linkedContentId"))
        assertFalse(minimal.containsKey("linkedCampaignId"))

        val full = PostPilotRepository.buildCalendarCreatePayload(
            userId = "uid_123",
            brandId = "brand_1",
            title = "Launch Post",
            caption = "Hello world",
            platform = "linkedin",
            plannedDate = "2027-02-01",
            status = "planned",
            linkedContentId = "content_1",
            linkedCampaignId = "campaign_1",
            createdAt = ts,
            updatedAt = ts
        )
        assertTrue(full.keys.containsAll(requiredCreateKeys))
        assertTrue(allowedCreateKeys.containsAll(full.keys))
        assertEquals("brand_1", full["brandId"])
        assertEquals("content_1", full["linkedContentId"])
        assertEquals("campaign_1", full["linkedCampaignId"])
    }

    @Test
    fun buildCalendarRetryUpdatePayload_excludesImmutableFieldsAndMatchesUpdateRuleKeys() {
        val allowedUpdateKeys = setOf(
            "brandId", "title", "caption", "platform", "plannedDate",
            "status", "linkedContentId", "linkedCampaignId", "updatedAt"
        )
        val ts = FieldValue.serverTimestamp()

        val retryPayload = PostPilotRepository.buildCalendarRetryUpdatePayload(
            brandId = null,
            title = "Launch Post",
            caption = "Updated caption on retry",
            platform = "instagram",
            plannedDate = "2027-02-02",
            status = "planned",
            linkedContentId = "content_1",
            linkedCampaignId = null,
            updatedAt = ts
        )

        assertFalse("Retry update must NEVER include createdAt", retryPayload.containsKey("createdAt"))
        assertFalse("Retry update must NEVER include userId", retryPayload.containsKey("userId"))
        assertTrue("Retry update must include updatedAt", retryPayload.containsKey("updatedAt"))
        assertTrue(
            "Retry update keys must stay within firestore.rules affectedKeys().hasOnly",
            allowedUpdateKeys.containsAll(retryPayload.keys)
        )
        assertEquals(allowedUpdateKeys, retryPayload.keys)
        assertEquals(null, retryPayload["brandId"])
        assertEquals("content_1", retryPayload["linkedContentId"])
        assertEquals(null, retryPayload["linkedCampaignId"])
    }
}
