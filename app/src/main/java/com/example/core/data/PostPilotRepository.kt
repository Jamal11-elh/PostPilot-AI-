package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.buildPayloadSchemaSummary
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.BrandColorUtils
import com.example.core.model.BrandProfile
import com.example.core.model.BrandProfileInput
import com.example.core.model.CalendarDateUtils
import com.example.core.model.CalendarPostInput
import com.example.core.model.CalendarPostRecord
import com.example.core.model.CampaignRecord
import com.example.core.model.CampaignRequest
import com.example.core.model.ContentRequest
import com.example.core.model.ContentStatus
import com.example.core.model.GeneratedCampaignResult
import com.example.core.model.GeneratedContentRecord
import com.example.core.model.GeneratedPostResult
import com.example.core.model.OnboardingDraft
import com.example.core.model.SocialPlatform
import com.example.core.model.SubscriptionRecord
import com.example.core.model.SubscriptionTier
import com.example.core.model.UsageRecord
import com.example.core.model.UserAccount
import com.example.core.model.UserProfileInput
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class PostPilotRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentPeriodKey(): String {
        val formatter = SimpleDateFormat("yyyy-MM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(Date())
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeUserAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, uid, OperationType.GET, path) }
        )
    }

    fun observeBrandProfiles(uid: String): Flow<List<BrandProfile>> = flow {
        val path = "users/$uid/brandProfiles"
        emitAll(
            userDoc(uid).collection("brandProfiles").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BrandProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    fun observeSubscription(uid: String): Flow<SubscriptionRecord?> = flow {
        val path = "users/$uid/subscriptions/current"
        emitAll(
            userDoc(uid).collection("subscriptions").document("current").snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        SubscriptionRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, uid, OperationType.GET, path) }
        )
    }

    fun observeCurrentUsage(uid: String): Flow<UsageRecord?> = flow {
        val period = currentPeriodKey()
        val path = "users/$uid/usageRecords/$period"
        emitAll(
            userDoc(uid).collection("usageRecords").document(period).snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UsageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error -> logFlowError(error, uid, OperationType.GET, path) }
        )
    }

    suspend fun ensureUserAccountInitialized(
        displayName: String,
        email: String?,
        defaultLocale: String,
        photoUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Unauthenticated"))
        val path = "users/$uid"
        return try {
            val docRef = userDoc(uid)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifEmpty { "Creator" }.take(120)
                val safePhotoUrl = photoUrl?.trim()
                    ?.takeIf { it.startsWith("https://") && it.length <= 1000 }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(200),
                    "avatarUrl" to safePhotoUrl,
                    "preferredLocale" to normalizeLocale(defaultLocale),
                    "onboardingCompleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }

            // Bootstrap FREE preview entitlement document if absent.
            // Security rules block client upgrades; trusted backend handles paid tiers.
            val subRef = userDoc(uid).collection("subscriptions").document("current")
            if (!subRef.get().await().exists()) {
                subRef.set(
                    mapOf(
                        "userId" to uid,
                        "tier" to SubscriptionTier.FREE.key,
                        "billingMode" to "dev_preview",
                        "monthlyQuota" to SubscriptionTier.FREE.monthlyQuota,
                        "brandLimit" to SubscriptionTier.FREE.brandLimit,
                        "periodKey" to currentPeriodKey(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLocale(localeCode: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "preferredLocale" to normalizeLocale(localeCode),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(input: UserProfileInput): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeName = input.displayName.trim().take(120)
            require(safeName.isNotEmpty()) { "Display name is required." }

            val updates = mapOf<String, Any?>(
                "displayName" to safeName,
                "jobTitle" to input.jobTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "companyName" to input.companyName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                "bio" to input.bio?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "website" to input.website?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                "socialHandle" to input.socialHandle?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
                "location" to input.location?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserAvatar(
        avatarUrl: String?,
        avatarStoragePath: String?
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val safeUrl = avatarUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)
            val safePath = avatarStoragePath?.trim()?.takeIf { it.isNotEmpty() }?.take(400)
            if (safeUrl != null) {
                require(safeUrl.startsWith("https://")) { "Avatar URL must use HTTPS." }
            }
            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(
                mapOf<String, Any?>(
                    "avatarUrl" to safeUrl,
                    "avatarStoragePath" to safePath,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveBrand(brandId: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            require(brandId.matches(VALID_ID_REGEX)) { "Invalid brand ID" }
            val docRef = userDoc(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "activeBrandId" to brandId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit> {
        var path = "users/unauthenticated/businesses/primary"
        return try {
            val uid = requireUserId()
            val businessName = draft.businessName.trim().take(120)
            val category = draft.category.trim().take(80)
            val audience = draft.targetAudience.trim().take(400)
            val country = draft.targetCountry.trim().take(80)
            val personality = draft.brandPersonality.trim().take(200)
            val locale = normalizeLocale(draft.preferredLanguage)
            val goals = draft.marketingGoals.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
            val platforms = draft.platforms.map { it.lowercase(Locale.US) }.filter { it in ALLOWED_PLATFORMS }.take(10)

            require(businessName.isNotEmpty()) { "Business name is required" }
            require(category.isNotEmpty()) { "Category is required" }
            require(audience.isNotEmpty()) { "Target audience is required" }
            require(country.isNotEmpty()) { "Target country is required" }
            require(personality.isNotEmpty()) { "Brand personality is required" }

            val businessRef = userDoc(uid).collection("businesses").document("primary")
            val brandRef = userDoc(uid).collection("brandProfiles").document("primary_brand")
            val subRef = userDoc(uid).collection("subscriptions").document("current")
            val accountRef = userDoc(uid)
            path = businessRef.path

            val subExists = subRef.get().await().exists()
            val businessExists = businessRef.get().await().exists()
            val brandExists = brandRef.get().await().exists()

            val batch = db.batch()
            val websiteValue = draft.website.trim().takeIf { it.isNotEmpty() }?.take(300)

            if (!businessExists) {
                val payload = mapOf(
                    "userId" to uid,
                    "businessName" to businessName,
                    "category" to category,
                    "website" to websiteValue,
                    "targetAudience" to audience,
                    "targetCountry" to country,
                    "preferredLanguage" to locale,
                    "brandPersonality" to personality,
                    "marketingGoals" to goals,
                    "platforms" to platforms,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(businessRef, payload)
            } else {
                val updateMap = mutableMapOf<String, Any>(
                    "businessName" to businessName,
                    "category" to category,
                    "targetAudience" to audience,
                    "targetCountry" to country,
                    "preferredLanguage" to locale,
                    "brandPersonality" to personality,
                    "marketingGoals" to goals,
                    "platforms" to platforms,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (websiteValue != null) updateMap["website"] = websiteValue
                batch.update(businessRef, updateMap)
            }

            if (!brandExists) {
                batch.set(
                    brandRef,
                    mapOf(
                        "userId" to uid,
                        "businessName" to businessName,
                        "description" to "$category serving $country.",
                        "audience" to audience,
                        "toneOfVoice" to personality.take(160),
                        "preferredLanguage" to locale,
                        "guidelines" to "Goals: ${goals.joinToString(", ")}.".take(1500),
                        "wordsToUse" to emptyList<String>(),
                        "wordsToAvoid" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (!subExists) {
                batch.set(
                    subRef,
                    mapOf(
                        "userId" to uid,
                        "tier" to SubscriptionTier.FREE.key,
                        "billingMode" to "dev_preview",
                        "monthlyQuota" to SubscriptionTier.FREE.monthlyQuota,
                        "brandLimit" to SubscriptionTier.FREE.brandLimit,
                        "periodKey" to currentPeriodKey(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.update(
                accountRef,
                mapOf(
                    "onboardingCompleted" to true,
                    "activeBrandId" to "primary_brand",
                    "preferredLocale" to locale,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createBrandProfile(input: BrandProfileInput): Result<String> {
        var path = "users/unauthenticated/brandProfiles"
        return try {
            val uid = requireUserId()
            val name = input.businessName.trim().take(120)
            val tone = input.toneOfVoice.trim().take(160)
            require(name.isNotEmpty()) { "Brand name is required" }
            require(tone.isNotEmpty()) { "Tone of voice is required" }

            val docRef = userDoc(uid).collection("brandProfiles").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "businessName" to name,
                "description" to input.description.trim().take(1000),
                "audience" to input.audience.trim().take(500),
                "toneOfVoice" to tone,
                "preferredLanguage" to normalizeLocale(input.preferredLanguage),
                "guidelines" to input.guidelines.trim().take(1500),
                "wordsToUse" to sanitizeChipList(input.wordsToUse, 30),
                "wordsToAvoid" to sanitizeChipList(input.wordsToAvoid, 30),
                "visualReferenceNote" to input.visualReferenceNote?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "primaryColorHex" to BrandColorUtils.normalizeHex(input.primaryColorHex),
                "secondaryColorHex" to BrandColorUtils.normalizeHex(input.secondaryColorHex),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBrandProfile(brandId: String, input: BrandProfileInput): Result<Unit> {
        var path = "users/unauthenticated/brandProfiles/$brandId"
        return try {
            val uid = requireUserId()
            require(brandId.matches(VALID_ID_REGEX)) { "Invalid brand ID" }
            val name = input.businessName.trim().take(120)
            val tone = input.toneOfVoice.trim().take(160)
            require(name.isNotEmpty()) { "Brand name is required" }
            require(tone.isNotEmpty()) { "Tone of voice is required" }

            val docRef = userDoc(uid).collection("brandProfiles").document(brandId)
            path = docRef.path
            val updateMap = mutableMapOf<String, Any?>(
                "businessName" to name,
                "description" to input.description.trim().take(1000),
                "audience" to input.audience.trim().take(500),
                "toneOfVoice" to tone,
                "preferredLanguage" to normalizeLocale(input.preferredLanguage),
                "guidelines" to input.guidelines.trim().take(1500),
                "wordsToUse" to sanitizeChipList(input.wordsToUse, 30),
                "wordsToAvoid" to sanitizeChipList(input.wordsToAvoid, 30),
                "primaryColorHex" to BrandColorUtils.normalizeHex(input.primaryColorHex),
                "secondaryColorHex" to BrandColorUtils.normalizeHex(input.secondaryColorHex),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val visualNote = input.visualReferenceNote?.trim()?.take(500)
            if (!visualNote.isNullOrEmpty()) {
                updateMap["visualReferenceNote"] = visualNote
            }
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBrandLogo(
        brandId: String,
        logoUrl: String?,
        logoStoragePath: String?
    ): Result<Unit> {
        var path = "users/unauthenticated/brandProfiles/$brandId"
        return try {
            val uid = requireUserId()
            require(brandId.matches(VALID_ID_REGEX)) { "Invalid brand ID" }
            val safeUrl = logoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)
            val safePath = logoStoragePath?.trim()?.takeIf { it.isNotEmpty() }?.take(400)
            if (safeUrl != null) {
                require(safeUrl.startsWith("https://")) { "Brand logo URL must use HTTPS." }
            }
            val docRef = userDoc(uid).collection("brandProfiles").document(brandId)
            path = docRef.path
            docRef.update(
                mapOf<String, Any?>(
                    "logoUrl" to safeUrl,
                    "logoStoragePath" to safePath,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun listBrandIds(targetUid: String): List<String> {
        return try {
            val uid = requireUserId()
            require(uid == targetUid) { "Authenticated user mismatch." }
            userDoc(uid).collection("brandProfiles").get().await().documents.map { it.id }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun deleteBrandProfile(brandId: String): Result<Unit> {
        var path = "users/unauthenticated/brandProfiles/$brandId"
        return try {
            val uid = requireUserId()
            require(brandId.matches(VALID_ID_REGEX)) { "Invalid brand ID" }
            val docRef = userDoc(uid).collection("brandProfiles").document(brandId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveGeneratedContent(
        brandId: String?,
        request: ContentRequest,
        result: GeneratedPostResult,
        status: String = "draft",
        campaignId: String? = null
    ): Result<String> {
        var path = "users/unauthenticated/generatedContent"
        return try {
            val uid = requireUserId()
            val safeBrandId = brandId?.takeIf { it.matches(VALID_ID_REGEX) }
            val safeCampaignId = campaignId?.takeIf { it.matches(VALID_ID_REGEX) }
            val safePlatform = request.platform.key.lowercase(Locale.US)
                .takeIf { it in ALLOWED_PLATFORMS } ?: "instagram"
            val safeFormat = request.format.key.trim().ifEmpty { "promotional" }.take(60)
            val safeTopic = request.topic.trim().ifEmpty { request.productOrService.trim() }
                .ifEmpty { "Social Post" }.take(300)
            val safeStatus = status.lowercase(Locale.US)
                .takeIf { it in ALLOWED_CONTENT_STATUSES } ?: "draft"

            val docRef = userDoc(uid).collection("generatedContent").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "brandId" to safeBrandId,
                "campaignId" to safeCampaignId,
                "platform" to safePlatform,
                "format" to safeFormat,
                "topic" to safeTopic,
                "hook" to result.hook.trim().take(500),
                "mainCaption" to result.mainCaption.trim().take(4000),
                "alternativeCaption" to result.alternativeCaption.trim().take(4000),
                "callToAction" to result.callToAction.trim().take(500),
                "hashtags" to sanitizeChipList(result.hashtags, 30),
                "visualConcept" to result.visualConcept.trim().take(1500),
                "language" to normalizeLocale(request.language),
                "status" to safeStatus,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCampaign(
        brandId: String?,
        request: CampaignRequest,
        result: GeneratedCampaignResult
    ): Result<String> {
        var path = "users/unauthenticated/campaigns"
        return try {
            val uid = requireUserId()
            val safeBrandId = brandId?.takeIf { it.matches(VALID_ID_REGEX) }
            val safeName = result.name.trim().ifEmpty { "${request.durationDays}-Day Campaign" }.take(160)
            val safeObjective = request.objective.trim().ifEmpty { "Brand Growth" }.take(300)
            val safeProduct = request.productOrService.trim().ifEmpty { "Core Offer" }.take(300)
            val safeDays = result.durationDays.coerceIn(1, 30)
            val mappedPlan = result.dailyPlan.take(30).map { it.toFirestoreMap() }

            val docRef = userDoc(uid).collection("campaigns").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "brandId" to safeBrandId,
                "name" to safeName,
                "objective" to safeObjective,
                "productOrService" to safeProduct,
                "audience" to request.audience.trim().take(500),
                "tone" to request.tone.trim().take(120),
                "concept" to result.concept.trim().take(2000),
                "durationDays" to safeDays,
                "dailyPlan" to mappedPlan,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Phase 3: Real-time Library & Calendar Streams + CRUD ---

    fun observeGeneratedContent(uid: String): Flow<List<GeneratedContentRecord>> = flow {
        val path = "users/$uid/generatedContent"
        emitAll(
            userDoc(uid).collection("generatedContent").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GeneratedContentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun updateGeneratedContent(
        contentId: String,
        hook: String,
        mainCaption: String,
        alternativeCaption: String,
        callToAction: String,
        hashtags: List<String>,
        visualConcept: String,
        status: ContentStatus
    ): Result<Unit> {
        var path = "users/unauthenticated/generatedContent/$contentId"
        return try {
            val uid = requireUserId()
            require(contentId.matches(VALID_ID_REGEX)) { "Invalid content ID" }
            val docRef = userDoc(uid).collection("generatedContent").document(contentId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "hook" to hook.trim().take(500),
                    "mainCaption" to mainCaption.trim().take(4000),
                    "alternativeCaption" to alternativeCaption.trim().take(4000),
                    "callToAction" to callToAction.trim().take(500),
                    "hashtags" to sanitizeChipList(hashtags, 30),
                    "visualConcept" to visualConcept.trim().take(1500),
                    "status" to status.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGeneratedContentStatus(contentId: String, status: ContentStatus): Result<Unit> {
        var path = "users/unauthenticated/generatedContent/$contentId"
        return try {
            val uid = requireUserId()
            require(contentId.matches(VALID_ID_REGEX)) { "Invalid content ID" }
            val docRef = userDoc(uid).collection("generatedContent").document(contentId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.key,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGeneratedContent(contentId: String): Result<Unit> {
        var path = "users/unauthenticated/generatedContent/$contentId"
        return try {
            val uid = requireUserId()
            require(contentId.matches(VALID_ID_REGEX)) { "Invalid content ID" }
            val docRef = userDoc(uid).collection("generatedContent").document(contentId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCampaigns(uid: String): Flow<List<CampaignRecord>> = flow {
        val path = "users/$uid/campaigns"
        emitAll(
            userDoc(uid).collection("campaigns").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CampaignRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun deleteCampaign(campaignId: String): Result<Unit> {
        var path = "users/unauthenticated/campaigns/$campaignId"
        return try {
            val uid = requireUserId()
            require(campaignId.matches(VALID_ID_REGEX)) { "Invalid campaign ID" }
            val docRef = userDoc(uid).collection("campaigns").document(campaignId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCalendarPosts(uid: String): Flow<List<CalendarPostRecord>> = flow {
        val path = "users/$uid/calendarPosts"
        emitAll(
            userDoc(uid).collection("calendarPosts").snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CalendarPostRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.plannedDate }
                }
                .catch { error -> logFlowError(error, uid, OperationType.LIST, path) }
        )
    }

    suspend fun createCalendarPost(input: CalendarPostInput): Result<String> {
        var path = "users/unauthenticated/calendarPosts"
        var targetUid: String? = null
        var payloadSchema: Map<String, String> = emptyMap()
        var operationType = if (input.linkedContentId != null) OperationType.WRITE else OperationType.CREATE
        return try {
            val uid = requireUserId()
            targetUid = uid
            val safeTitle = input.title.trim().take(160)
            require(safeTitle.isNotEmpty()) { "Title is required" }
            val safeCaption = input.caption.trim().take(4000)
            val safeDate = input.plannedDate.trim()
            require(CalendarDateUtils.isValidIsoDate(safeDate)) { "Date must use YYYY-MM-DD format" }
            val safePlatform = input.platform.key.lowercase(Locale.US)
                .takeIf { it in ALLOWED_PLATFORMS } ?: SocialPlatform.INSTAGRAM.key
            val safeStatus = input.status.key.lowercase(Locale.US)
                .takeIf { it in ALLOWED_CONTENT_STATUSES } ?: ContentStatus.PLANNED.key
            val safeBrandId = input.brandId?.takeIf { it.matches(VALID_ID_REGEX) }
            val safeLinkedContent = input.linkedContentId?.takeIf { it.matches(VALID_ID_REGEX) }
            val safeLinkedCampaign = input.linkedCampaignId?.takeIf { it.matches(VALID_ID_REGEX) }
            val safePendingId = input.pendingPostId?.trim()?.takeIf {
                it.length in 1..128 && it.matches(VALID_ID_REGEX)
            }

            val colRef = userDoc(uid).collection("calendarPosts")
            val docRef = if (safePendingId != null) colRef.document(safePendingId) else colRef.document()
            val contentRef = safeLinkedContent?.let {
                userDoc(uid).collection("generatedContent").document(it)
            }
            path = docRef.path

            val createPayload = buildCalendarCreatePayload(
                userId = uid,
                brandId = safeBrandId,
                title = safeTitle,
                caption = safeCaption,
                platform = safePlatform,
                plannedDate = safeDate,
                status = safeStatus,
                linkedContentId = safeLinkedContent,
                linkedCampaignId = safeLinkedCampaign,
                createdAt = FieldValue.serverTimestamp(),
                updatedAt = FieldValue.serverTimestamp()
            )
            payloadSchema = buildPayloadSchemaSummary(createPayload)

            if (safePendingId != null) {
                // Idempotent transaction for retries after an uncertain write acknowledgement:
                // reads must execute before any writes. If the document already exists on the
                // server, update only rule-allowed mutable fields so createdAt and userId stay
                // untouched and firestore.rules allow update passes.
                val retryUpdatePayload = buildCalendarRetryUpdatePayload(
                    brandId = safeBrandId,
                    title = safeTitle,
                    caption = safeCaption,
                    platform = safePlatform,
                    plannedDate = safeDate,
                    status = safeStatus,
                    linkedContentId = safeLinkedContent,
                    linkedCampaignId = safeLinkedCampaign,
                    updatedAt = FieldValue.serverTimestamp()
                )
                db.runTransaction { tx ->
                    val existingPost = tx.get(docRef)
                    val contentSnap = contentRef?.let { tx.get(it) }

                    if (existingPost.exists()) {
                        val existingOwner = existingPost.getString("userId")
                        if (existingOwner != null && existingOwner != uid) {
                            throw SecurityException("Calendar post belongs to a different user.")
                        }
                        operationType = OperationType.UPDATE
                        payloadSchema = buildPayloadSchemaSummary(retryUpdatePayload)
                        tx.update(docRef, retryUpdatePayload)
                    } else {
                        operationType = if (contentRef != null) OperationType.WRITE else OperationType.CREATE
                        payloadSchema = buildPayloadSchemaSummary(createPayload)
                        tx.set(docRef, createPayload)
                    }

                    if (contentRef != null) {
                        if (contentSnap == null || !contentSnap.exists()) {
                            throw IllegalStateException("Linked Library draft no longer exists.")
                        }
                        val contentOwner = contentSnap.getString("userId")
                        if (contentOwner != null && contentOwner != uid) {
                            throw SecurityException("Linked Library draft belongs to a different user.")
                        }
                        if (contentSnap.getString("status") != ContentStatus.PLANNED.key) {
                            tx.update(
                                contentRef,
                                mapOf(
                                    "status" to ContentStatus.PLANNED.key,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    null
                }.await()
            } else if (contentRef != null) {
                // Atomic batch for freshly generated document IDs paired with a linked Library draft.
                val batch = db.batch()
                batch.set(docRef, createPayload)
                batch.update(
                    contentRef,
                    mapOf(
                        "status" to ContentStatus.PLANNED.key,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                docRef.set(createPayload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                exception = e,
                operationType = operationType,
                path = path,
                targetUid = targetUid,
                payloadSchema = payloadSchema
            )
            Result.failure(e)
        }
    }

    suspend fun createCalendarPostsBatch(inputs: List<CalendarPostInput>): Result<Int> {
        var path = "users/unauthenticated/calendarPosts"
        return try {
            val uid = requireUserId()
            val bounded = inputs.take(30)
            require(bounded.isNotEmpty()) { "Campaign has no days to schedule" }

            val colRef = userDoc(uid).collection("calendarPosts")
            path = colRef.path
            val batch = db.batch()
            bounded.forEach { input ->
                val safeTitle = input.title.trim().take(160)
                require(safeTitle.isNotEmpty()) { "Title is required" }
                val safeDate = input.plannedDate.trim()
                require(CalendarDateUtils.isValidIsoDate(safeDate)) { "Date must use YYYY-MM-DD format" }
                val safePlatform = input.platform.key.lowercase(Locale.US)
                    .takeIf { it in ALLOWED_PLATFORMS } ?: SocialPlatform.INSTAGRAM.key
                val safeBrandId = input.brandId?.takeIf { it.matches(VALID_ID_REGEX) }
                val safeLinkedContent = input.linkedContentId?.takeIf { it.matches(VALID_ID_REGEX) }
                val safeLinkedCampaign = input.linkedCampaignId?.takeIf { it.matches(VALID_ID_REGEX) }

                val docRef = colRef.document()
                val payload = mapOf(
                    "userId" to uid,
                    "brandId" to safeBrandId,
                    "title" to safeTitle,
                    "caption" to input.caption.trim().take(4000),
                    "platform" to safePlatform,
                    "plannedDate" to safeDate,
                    "status" to input.status.key,
                    "linkedContentId" to safeLinkedContent,
                    "linkedCampaignId" to safeLinkedCampaign,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(bounded.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCalendarPost(
        postId: String,
        title: String,
        caption: String,
        platform: SocialPlatform,
        plannedDate: String,
        status: ContentStatus,
        brandId: String? = null,
        updateBrandId: Boolean = false
    ): Result<Unit> {
        var path = "users/unauthenticated/calendarPosts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.matches(VALID_ID_REGEX)) { "Invalid post ID" }
            val safeTitle = title.trim().take(160)
            require(safeTitle.isNotEmpty()) { "Title is required" }
            val safeDate = plannedDate.trim()
            require(CalendarDateUtils.isValidIsoDate(safeDate)) { "Date must use YYYY-MM-DD format" }

            val docRef = userDoc(uid).collection("calendarPosts").document(postId)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "title" to safeTitle,
                "caption" to caption.trim().take(4000),
                "platform" to platform.key,
                "plannedDate" to safeDate,
                "status" to status.key,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (updateBrandId) {
                updates["brandId"] = brandId?.takeIf { it.matches(VALID_ID_REGEX) }
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCalendarPost(postId: String): Result<Unit> {
        var path = "users/unauthenticated/calendarPosts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.matches(VALID_ID_REGEX)) { "Invalid post ID" }
            val docRef = userDoc(uid).collection("calendarPosts").document(postId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAllUserOwnedData(targetUid: String): Result<Unit> {
        var path = "users/$targetUid"
        return try {
            val uid = requireUserId()
            require(uid == targetUid) { "Authenticated user mismatch." }

            val userRef = userDoc(uid)
            val deletableCollections = listOf(
                "businesses",
                "brandProfiles",
                "generatedContent",
                "campaigns",
                "calendarPosts",
                "subscriptions"
            )
            // usageRecords stays non-writable and non-deletable by clients per security rules;
            // it must be removed server-side via Admin SDK / Cloud Function.
            val refsToDelete = mutableListOf<com.google.firebase.firestore.DocumentReference>()
            for (collectionName in deletableCollections) {
                path = "users/$uid/$collectionName"
                val snapshot = userRef.collection(collectionName).get().await()
                snapshot.documents.forEach { doc ->
                    refsToDelete.add(doc.reference)
                }
            }
            refsToDelete.add(userRef)

            path = "users/$uid"
            refsToDelete.chunked(MAX_DELETE_BATCH_OPS).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    private fun normalizeLocale(raw: String): String =
        when (raw.lowercase(Locale.US)) {
            "fr", "es", "ar" -> raw.lowercase(Locale.US)
            else -> "en"
        }

    private fun sanitizeChipList(raw: List<String>, maxCount: Int): List<String> =
        raw.map { it.trim().take(60) }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxCount)

    companion object {
        private const val MAX_DELETE_BATCH_OPS = 400
        private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
        private val ALLOWED_PLATFORMS = setOf("instagram", "facebook", "tiktok", "linkedin", "x", "pinterest")
        private val ALLOWED_CONTENT_STATUSES = setOf("draft", "ready", "planned")

        /**
         * Generates a Firestore-safe client document ID matching security rules (`^[a-zA-Z0-9_\-]+$`, <= 128 chars)
         * so retries of the same scheduling session stay idempotent.
         */
        fun generatePendingPostId(): String =
            "plan_${java.util.UUID.randomUUID().toString().replace("-", "").take(24)}"

        /**
         * Builds the Firestore payload for creating a new `calendarPosts/{postId}` document.
         * Optional nullable IDs are omitted on initial create to keep documents compact.
         */
        fun buildCalendarCreatePayload(
            userId: String,
            brandId: String?,
            title: String,
            caption: String,
            platform: String,
            plannedDate: String,
            status: String,
            linkedContentId: String?,
            linkedCampaignId: String?,
            createdAt: Any,
            updatedAt: Any
        ): Map<String, Any> = buildMap {
            put("userId", userId)
            if (brandId != null) put("brandId", brandId)
            put("title", title)
            put("caption", caption)
            put("platform", platform)
            put("plannedDate", plannedDate)
            put("status", status)
            if (linkedContentId != null) put("linkedContentId", linkedContentId)
            if (linkedCampaignId != null) put("linkedCampaignId", linkedCampaignId)
            put("createdAt", createdAt)
            put("updatedAt", updatedAt)
        }

        /**
         * Builds the Firestore update payload used when retrying an existing `pendingPostId`.
         * Strictly omits immutable `createdAt` and `userId` so `firestore.rules` allow update passes.
         */
        fun buildCalendarRetryUpdatePayload(
            brandId: String?,
            title: String,
            caption: String,
            platform: String,
            plannedDate: String,
            status: String,
            linkedContentId: String?,
            linkedCampaignId: String?,
            updatedAt: Any
        ): Map<String, Any?> = linkedMapOf(
            "brandId" to brandId,
            "title" to title,
            "caption" to caption,
            "platform" to platform,
            "plannedDate" to plannedDate,
            "status" to status,
            "linkedContentId" to linkedContentId,
            "linkedCampaignId" to linkedCampaignId,
            "updatedAt" to updatedAt
        )
    }
}
