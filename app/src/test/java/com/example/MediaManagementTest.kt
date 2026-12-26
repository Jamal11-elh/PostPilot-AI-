package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.onNodeWithText
import com.example.core.data.MediaStorageError
import com.example.core.data.MediaStorageException
import com.example.core.data.MediaStorageRepository
import com.example.core.data.UploadedImage
import com.example.core.data.classifyMediaStorageError
import com.example.core.localization.AppLocale
import com.example.core.localization.LocalAppStrings
import com.example.core.localization.LocalProfileStrings
import com.example.core.localization.englishProfileStrings
import com.example.core.localization.englishStrings
import com.example.core.localization.profileStringsFor
import android.net.Uri
import com.example.core.media.CropTransform
import com.example.core.media.ImageCropMath
import com.example.core.media.ImageProcessingHelper
import com.example.core.media.ImageValidationError
import com.example.core.model.BrandProfile
import com.example.core.model.UserAccount
import com.example.core.preferences.AuthSessionPreferences
import com.example.core.preferences.ProfileAvatarStore
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.ConfirmRemoveImageDialog
import com.example.ui.components.ImageCropAndPreviewDialog
import com.example.ui.components.ImageCropShape
import com.example.ui.components.UserAvatar
import com.example.ui.profile.DeleteAccountDialog
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.PostPilotTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaManagementTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private class FakeMediaStorageRepository(
        private var currentUserUid: String?
    ) : MediaStorageRepository {
        val objects = linkedMapOf<String, ByteArray>()
        var failNextUploadWith: Exception? = null
        var failNextDeleteWith: Exception? = null

        private fun checkOwner(uid: String) {
            if (currentUserUid == null || currentUserUid != uid) {
                throw SecurityException("Unauthorized media access for uid=$uid")
            }
        }

        override suspend fun uploadUserAvatar(
            uid: String,
            jpegBytes: ByteArray,
            onProgress: (Float) -> Unit
        ): Result<UploadedImage> = runCatching {
            checkOwner(uid)
            failNextUploadWith?.let { err ->
                failNextUploadWith = null
                throw err
            }
            ImageCropMath.validateOutputSize(jpegBytes.size)?.let {
                throw IllegalArgumentException("Invalid upload size: $it")
            }
            val path = ImageCropMath.storageAvatarPath(uid)
            onProgress(0.5f)
            objects[path] = jpegBytes.copyOf()
            onProgress(1f)
            UploadedImage(
                downloadUrl = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/${path.replace("/", "%2F")}?alt=media&v=${objects[path]!!.size}",
                storagePath = path
            )
        }

        override suspend fun deleteUserAvatar(uid: String): Result<Unit> = runCatching {
            checkOwner(uid)
            failNextDeleteWith?.let { err ->
                failNextDeleteWith = null
                throw err
            }
            objects.remove(ImageCropMath.storageAvatarPath(uid))
            Unit
        }

        override suspend fun uploadBrandLogo(
            uid: String,
            brandId: String,
            jpegBytes: ByteArray,
            onProgress: (Float) -> Unit
        ): Result<UploadedImage> = runCatching {
            checkOwner(uid)
            failNextUploadWith?.let { err ->
                failNextUploadWith = null
                throw err
            }
            ImageCropMath.validateOutputSize(jpegBytes.size)?.let {
                throw IllegalArgumentException("Invalid upload size: $it")
            }
            val path = ImageCropMath.storageBrandLogoPath(uid, brandId)
            onProgress(0.5f)
            objects[path] = jpegBytes.copyOf()
            onProgress(1f)
            UploadedImage(
                downloadUrl = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/${path.replace("/", "%2F")}?alt=media&v=${objects[path]!!.size}",
                storagePath = path
            )
        }

        override suspend fun deleteBrandLogo(uid: String, brandId: String): Result<Unit> = runCatching {
            checkOwner(uid)
            failNextDeleteWith?.let { err ->
                failNextDeleteWith = null
                throw err
            }
            objects.remove(ImageCropMath.storageBrandLogoPath(uid, brandId))
            Unit
        }

        override suspend fun deleteAllUserMedia(uid: String, brandIds: List<String>): Result<Unit> = runCatching {
            checkOwner(uid)
            objects.remove(ImageCropMath.storageAvatarPath(uid))
            brandIds.forEach { objects.remove(ImageCropMath.storageBrandLogoPath(uid, it)) }
            Unit
        }
    }

    // ---------- Validation & Crop Math ----------

    @Test
    fun imageValidation_enforcesMimeTypesAndFileSizeLimits() {
        assertNull(ImageCropMath.validateMimeType("image/jpeg"))
        assertNull(ImageCropMath.validateMimeType("image/png"))
        assertNull(ImageCropMath.validateMimeType("image/webp"))
        assertNull(ImageCropMath.validateMimeType("image/heic"))
        assertNull(ImageCropMath.validateMimeType("image/heif"))
        assertNull(ImageCropMath.validateMimeType("image/avif"))
        assertNull(ImageCropMath.validateMimeType("application/octet-stream"))
        assertEquals(ImageValidationError.UNSUPPORTED_FORMAT, ImageCropMath.validateMimeType("image/gif"))
        assertEquals(ImageValidationError.UNSUPPORTED_FORMAT, ImageCropMath.validateMimeType("image/svg+xml"))
        assertEquals(ImageValidationError.UNSUPPORTED_FORMAT, ImageCropMath.validateMimeType("application/pdf"))

        assertNull(ImageCropMath.validateInputSize(5L * 1024 * 1024))
        assertEquals(
            ImageValidationError.INPUT_TOO_LARGE,
            ImageCropMath.validateInputSize(ImageCropMath.MAX_INPUT_BYTES + 1L)
        )

        assertNull(ImageCropMath.validateOutputSize(350 * 1024))
        assertEquals(
            ImageValidationError.OUTPUT_TOO_LARGE,
            ImageCropMath.validateOutputSize(ImageCropMath.MAX_UPLOAD_BYTES + 1)
        )
        assertEquals(ImageValidationError.UNREADABLE_IMAGE, ImageCropMath.validateOutputSize(0))
    }

    @Test
    fun cropMath_clampsZoomAndOffsetsAndComputesValidSquareCropRect() {
        val clampedLow = ImageCropMath.clampTransform(1600, 900, 400f, 0.2f, 9999f, -9999f)
        assertEquals(ImageCropMath.MIN_ZOOM, clampedLow.scale, 0.001f)
        assertEquals(0f, clampedLow.offsetY, 0.5f)
        assertTrue(clampedLow.offsetX > 0f)

        val clampedHigh = ImageCropMath.clampTransform(1000, 1000, 500f, 10f, 0f, 0f)
        assertEquals(ImageCropMath.MAX_ZOOM, clampedHigh.scale, 0.001f)

        // Centered crop on landscape 1600x800 should produce 800x800 at x=400, y=0
        val centerRect = ImageCropMath.computeSquareCropRect(1600, 800, 400f, CropTransform(1f, 0f, 0f))
        assertEquals(800, centerRect.size)
        assertEquals(400, centerRect.left)
        assertEquals(0, centerRect.top)

        // Zoomed 2x crop on 1000x1000 should produce 500x500 within bounds
        val zoomRect = ImageCropMath.computeSquareCropRect(1000, 1000, 500f, CropTransform(2f, 50f, -50f))
        assertEquals(500, zoomRect.size)
        assertTrue(zoomRect.left in 0..500)
        assertTrue(zoomRect.top in 0..500)
    }

    @Test
    fun storagePaths_areDeterministicAndRejectInvalidIds() {
        assertEquals("users/alice_01/profile/avatar.jpg", ImageCropMath.storageAvatarPath("alice_01"))
        assertEquals("brands/alice_01/brand_aurora/logo.jpg", ImageCropMath.storageBrandLogoPath("alice_01", "brand_aurora"))
        assertFalse(ImageCropMath.isValidStorageOwnerId("../evil"))
        assertFalse(ImageCropMath.isValidStorageOwnerId("user/with/slash"))
        assertFalse(ImageCropMath.isValidStorageOwnerId(""))
    }

    // ---------- Avatar Upload, Replace, Remove & Unauthorized Access ----------

    @Test
    fun personalAvatar_uploadReplaceRemove_overwritesDeterministicallyAndPersistsLocally() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "alice_avatar_test"
        val store = ProfileAvatarStore(context)
        val storage = FakeMediaStorageRepository(currentUserUid = uid)

        // 1. First-time upload
        val firstBytes = ByteArray(1024) { 1 }
        val progressEvents = mutableListOf<Float>()
        val uploaded1 = storage.uploadUserAvatar(uid, firstBytes) { progressEvents.add(it) }.getOrThrow()
        assertEquals("users/$uid/profile/avatar.jpg", uploaded1.storagePath)
        assertTrue(progressEvents.contains(1f))
        val cached1 = store.saveAvatarBytes(uid, firstBytes).getOrThrow()
        assertTrue(File(cached1.filePath!!).exists())

        // 2. Replace overwrites same deterministic object path (no orphan!)
        val secondBytes = ByteArray(2048) { 2 }
        val uploaded2 = storage.uploadUserAvatar(uid, secondBytes).getOrThrow()
        assertEquals(uploaded1.storagePath, uploaded2.storagePath)
        assertEquals(1, storage.objects.size)
        assertEquals(2048, storage.objects[uploaded2.storagePath]?.size)
        val cached2 = store.saveAvatarBytes(uid, secondBytes).getOrThrow()
        assertEquals(2048L, File(cached2.filePath!!).length())

        // 3. Simulated app restart: fresh ProfileAvatarStore instance reads persisted file
        val restartedStore = ProfileAvatarStore(context)
        val persistedAfterRestart = restartedStore.observeAvatar(uid).first()
        assertNotNull(persistedAfterRestart.filePath)
        assertEquals(2048L, File(persistedAfterRestart.filePath!!).length())

        // 4. Remove clears both Storage and local cache
        storage.deleteUserAvatar(uid).getOrThrow()
        restartedStore.clearAvatar(uid).getOrThrow()
        assertTrue(storage.objects.isEmpty())
        assertNull(restartedStore.observeAvatar(uid).first().filePath)
    }

    @Test
    fun brandLogos_multiBrandIsolation_neverAffectsOtherBrandsOrPersonalAvatar() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val uid = "alice_brands_test"
        val store = ProfileAvatarStore(context)
        val storage = FakeMediaStorageRepository(currentUserUid = uid)

        // Upload personal avatar + Brand A + Brand B
        val avatarRes = storage.uploadUserAvatar(uid, ByteArray(100) { 9 }).getOrThrow()
        val brandARes = storage.uploadBrandLogo(uid, "brand_a", ByteArray(200) { 3 }).getOrThrow()
        val brandBRes = storage.uploadBrandLogo(uid, "brand_b", ByteArray(300) { 4 }).getOrThrow()
        store.saveAvatarBytes(uid, ByteArray(100) { 9 }).getOrThrow()
        store.saveBrandLogoBytes(uid, "brand_a", ByteArray(200) { 3 }).getOrThrow()
        store.saveBrandLogoBytes(uid, "brand_b", ByteArray(300) { 4 }).getOrThrow()

        assertEquals(3, storage.objects.size)

        // Replace Brand A logo only
        val brandAReplaced = storage.uploadBrandLogo(uid, "brand_a", ByteArray(400) { 5 }).getOrThrow()
        store.saveBrandLogoBytes(uid, "brand_a", ByteArray(400) { 5 }).getOrThrow()

        // Verify Brand A updated while Brand B and personal avatar are untouched
        assertEquals(brandARes.storagePath, brandAReplaced.storagePath)
        assertEquals(400, storage.objects[brandAReplaced.storagePath]?.size)
        assertEquals(300, storage.objects[brandBRes.storagePath]?.size)
        assertEquals(100, storage.objects[avatarRes.storagePath]?.size)

        // Switching brands reads independent logo cache entries
        val logos = store.observeBrandLogos(uid).first()
        assertEquals(400L, File(logos["brand_a"]!!.filePath!!).length())
        assertEquals(300L, File(logos["brand_b"]!!.filePath!!).length())

        // Remove Brand A logo only — Brand B & user avatar remain intact
        storage.deleteBrandLogo(uid, "brand_a").getOrThrow()
        store.clearBrandLogo(uid, "brand_a").getOrThrow()
        assertFalse(storage.objects.containsKey(brandARes.storagePath))
        assertTrue(storage.objects.containsKey(brandBRes.storagePath))
        assertTrue(storage.objects.containsKey(avatarRes.storagePath))
        val remaining = store.observeBrandLogos(uid).first()
        assertNull(remaining["brand_a"])
        assertNotNull(remaining["brand_b"])

        // Cleanup all remaining user media on account delete
        storage.deleteAllUserMedia(uid, listOf("brand_b")).getOrThrow()
        store.clearAllBrandLogos(uid).getOrThrow()
        store.clearAvatar(uid).getOrThrow()
        assertTrue(storage.objects.isEmpty())
    }

    @Test
    fun networkErrorsAndUnauthorizedAccess_failSafelyWithoutCorruptingExistingImages() = runBlocking {
        val aliceUid = "alice_sec"
        val bobUid = "bob_attacker"
        val storage = FakeMediaStorageRepository(currentUserUid = aliceUid)

        // Seed Alice's avatar
        val original = storage.uploadUserAvatar(aliceUid, ByteArray(128) { 7 }).getOrThrow()

        // Network interruption during replace keeps original image intact
        storage.failNextUploadWith = IOException("Network unavailable")
        val failedReplace = storage.uploadUserAvatar(aliceUid, ByteArray(256) { 8 })
        assertTrue(failedReplace.isFailure)
        assertEquals(128, storage.objects[original.storagePath]?.size)

        // Unauthorized cross-user access rejected
        val bobStorage = FakeMediaStorageRepository(currentUserUid = bobUid)
        assertTrue(bobStorage.uploadUserAvatar(aliceUid, ByteArray(64)).isFailure)
        assertTrue(bobStorage.deleteUserAvatar(aliceUid).isFailure)
        assertTrue(bobStorage.uploadBrandLogo(aliceUid, "brand_1", ByteArray(64)).isFailure)
        assertTrue(bobStorage.deleteBrandLogo(aliceUid, "brand_1").isFailure)

        // Unauthenticated upload rejected
        val anonStorage = FakeMediaStorageRepository(currentUserUid = null)
        assertTrue(anonStorage.uploadUserAvatar(aliceUid, ByteArray(64)).isFailure)
    }

    @Test
    fun models_keepCloudImageFieldsOptionalAndNullable() {
        val account = UserAccount(
            id = "u1",
            userId = "u1",
            displayName = "Alice",
            avatarUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/avatar.jpg",
            avatarStoragePath = "users/u1/profile/avatar.jpg"
        )
        assertEquals("users/u1/profile/avatar.jpg", account.avatarStoragePath)
        assertNotNull(account.avatarUrl)

        val brand = BrandProfile(
            id = "b1",
            userId = "u1",
            businessName = "Aurora",
            logoUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/logo.jpg",
            logoStoragePath = "brands/u1/b1/logo.jpg"
        )
        assertEquals("brands/u1/b1/logo.jpg", brand.logoStoragePath)
        assertNotNull(brand.logoUrl)
    }

    // ---------- Compose UI Tests ----------

    @Test
    fun cropAndPreviewDialog_rendersControlsAndTriggersConfirm() {
        val sampleBitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        var confirmed = false
        var cancelled = false

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides englishStrings,
                LocalProfileStrings provides englishProfileStrings
            ) {
                PostPilotTheme(locale = AppLocale.EN, themeMode = AppThemeMode.DARK) {
                    ImageCropAndPreviewDialog(
                        bitmap = sampleBitmap,
                        shape = ImageCropShape.CIRCLE,
                        isProcessing = false,
                        onDismiss = { cancelled = true },
                        onConfirm = { _, _ -> confirmed = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("crop_viewport").assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_zoom_slider")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("crop_reset_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("crop_confirm_button").assertIsDisplayed().performClick()
        assertTrue(confirmed)
        assertFalse(cancelled)
    }

    @Test
    fun confirmRemoveImageDialog_requiresExplicitConfirm() {
        var confirmed = false
        var dismissed = false

        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides englishStrings,
                LocalProfileStrings provides englishProfileStrings
            ) {
                PostPilotTheme(locale = AppLocale.EN, themeMode = AppThemeMode.DARK) {
                    ConfirmRemoveImageDialog(
                        shape = ImageCropShape.ROUNDED_SQUARE,
                        onDismiss = { dismissed = true },
                        onConfirm = { confirmed = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("cancel_remove_image_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_remove_image_button").assertIsDisplayed().performClick()
        assertTrue(confirmed)
        assertFalse(dismissed)
    }

    @Test
    fun classifyMediaStorageError_mapsPermissionBucketQuotaAndNetworkErrors() {
        assertEquals(
            MediaStorageError.PERMISSION_DENIED,
            classifyMediaStorageError(SecurityException("denied"))
        )
        assertEquals(
            MediaStorageError.BUCKET_NOT_CONFIGURED,
            classifyMediaStorageError(
                MediaStorageException(MediaStorageError.BUCKET_NOT_CONFIGURED, "no bucket")
            )
        )
        assertEquals(
            MediaStorageError.QUOTA_EXCEEDED,
            classifyMediaStorageError(
                RuntimeException("wrapped", MediaStorageException(MediaStorageError.QUOTA_EXCEEDED, "full"))
            )
        )
        assertEquals(
            MediaStorageError.NETWORK,
            classifyMediaStorageError(IOException("offline"))
        )
        assertEquals(
            MediaStorageError.UNKNOWN,
            classifyMediaStorageError(IllegalStateException("mystery"))
        )
    }

    @Test
    fun profileStrings_provideAllStorageErrorMessagesAcrossAllLocales() {
        AppLocale.entries.forEach { locale ->
            val ps = profileStringsFor(locale)
            assertTrue("errUploadPermissionDenied blank for $locale", ps.errUploadPermissionDenied.isNotBlank())
            assertTrue("errUploadBucketNotConfigured blank for $locale", ps.errUploadBucketNotConfigured.isNotBlank())
            assertTrue("errUploadQuotaExceeded blank for $locale", ps.errUploadQuotaExceeded.isNotBlank())
            assertTrue("errPickerLostState blank for $locale", ps.errPickerLostState.isNotBlank())
        }
    }

    @Test
    fun authSessionPreferences_persistsAndClearsRememberedAvatarMetadata() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AuthSessionPreferences(context)
        prefs.setRememberEmail(true)
        prefs.recordSignIn(
            email = "jamal@example.com",
            displayName = "Jamal",
            uid = "uid_jamal",
            avatarUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/avatar.jpg"
        )
        val afterSignIn = prefs.stateFlow.first()
        assertEquals("uid_jamal", afterSignIn.lastUid)
        assertEquals("https://firebasestorage.googleapis.com/v0/b/test/o/avatar.jpg", afterSignIn.lastAvatarUrl)

        // Updating to non-HTTPS or null clears stored URL cleanly
        prefs.updateAvatarUrl(null)
        assertNull(prefs.stateFlow.first().lastAvatarUrl)

        // Updating to valid HTTPS URL persists
        prefs.updateAvatarUrl("https://lh3.googleusercontent.com/photo.jpg")
        assertEquals("https://lh3.googleusercontent.com/photo.jpg", prefs.stateFlow.first().lastAvatarUrl)

        // Forgetting remembered account clears all avatar metadata
        prefs.forgetRememberedAccount()
        val afterForget = prefs.stateFlow.first()
        assertNull(afterForget.lastUid)
        assertNull(afterForget.lastAvatarUrl)
        assertNull(afterForget.lastEmail)
    }

    @Test
    fun userAvatarAndBrandLogo_showFallbackInitialsWhenNoImagePresent() {
        composeTestRule.setContent {
            PostPilotTheme(locale = AppLocale.EN, themeMode = AppThemeMode.DARK) {
                Row {
                    UserAvatar(
                        displayName = "Jamal",
                        avatarFilePath = null,
                        avatarUrl = null
                    )
                    BrandLogoImage(
                        brandName = "Brand Studio",
                        logoFilePath = null,
                        logoUrl = null
                    )
                }
            }
        }
        composeTestRule.onNodeWithText("J").assertIsDisplayed()
        composeTestRule.onNodeWithText("B").assertIsDisplayed()
    }

    @Test
    fun deleteAccountDialog_rendersEmailAndAvatarSummary() {
        composeTestRule.setContent {
            CompositionLocalProvider(
                LocalAppStrings provides englishStrings,
                LocalProfileStrings provides englishProfileStrings
            ) {
                PostPilotTheme(locale = AppLocale.EN, themeMode = AppThemeMode.DARK) {
                    DeleteAccountDialog(
                        email = "jamal@example.com",
                        displayName = "Jamal",
                        isDeleting = false,
                        onConfirmDelete = {},
                        onDismiss = {}
                    )
                }
            }
        }
        composeTestRule.onNodeWithText("jamal@example.com").assertIsDisplayed()
        composeTestRule.onNodeWithText("J").assertIsDisplayed()
    }

    @Test
    fun cropAndCompressToJpeg_doesNotRecycleImmutableSquareSourceBitmap() = runBlocking {
        val mutable = Bitmap.createBitmap(1024, 1024, Bitmap.Config.ARGB_8888)
        val immutableSquare = mutable.copy(Bitmap.Config.ARGB_8888, false)
        mutable.recycle()

        val result = ImageProcessingHelper.cropAndCompressToJpeg(
            source = immutableSquare,
            viewportSizePx = 300f,
            transform = CropTransform(scale = 1f, offsetX = 0f, offsetY = 0f)
        )
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isNotEmpty())
        assertTrue(result.getOrThrow().size <= ImageCropMath.MAX_UPLOAD_BYTES)
        assertFalse("Source bitmap must never be recycled by cropper", immutableSquare.isRecycled)

        immutableSquare.recycle()
    }

    @Test
    fun cropAndCompressToJpeg_cropsLandscapeAndPreservesSourceBitmap() = runBlocking {
        val landscape = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
        val result = ImageProcessingHelper.cropAndCompressToJpeg(
            source = landscape,
            viewportSizePx = 400f,
            transform = CropTransform(scale = 1.5f, offsetX = 20f, offsetY = -10f)
        )
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isNotEmpty())
        assertFalse(landscape.isRecycled)
        landscape.recycle()
    }

    @Test
    fun loadOrientedPreviewBitmap_readsLocalJpegFile() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File.createTempFile("postpilot_test_", ".jpg", context.cacheDir)
        try {
            val sample = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
            tempFile.outputStream().use { out ->
                assertTrue(sample.compress(Bitmap.CompressFormat.JPEG, 90, out))
            }
            sample.recycle()

            val loaded = ImageProcessingHelper.loadOrientedPreviewBitmap(context, Uri.fromFile(tempFile))
            assertTrue("Expected local JPEG file to load cleanly: ${loaded.exceptionOrNull()}", loaded.isSuccess)
            val bitmap = loaded.getOrThrow().bitmap
            assertTrue(bitmap.width > 0 && bitmap.height > 0)
            bitmap.recycle()
        } finally {
            tempFile.delete()
        }
    }
}
