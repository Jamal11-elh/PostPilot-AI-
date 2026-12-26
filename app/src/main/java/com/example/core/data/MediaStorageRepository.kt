package com.example.core.data

import com.example.core.media.ImageCropMath
import com.example.core.media.ImageValidationError
import com.example.core.media.ImageValidationException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

data class UploadedImage(
    val downloadUrl: String,
    val storagePath: String
)

interface MediaStorageRepository {
    suspend fun uploadUserAvatar(
        uid: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedImage>

    suspend fun deleteUserAvatar(uid: String): Result<Unit>

    suspend fun uploadBrandLogo(
        uid: String,
        brandId: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedImage>

    suspend fun deleteBrandLogo(uid: String, brandId: String): Result<Unit>

    suspend fun deleteAllUserMedia(uid: String, brandIds: List<String>): Result<Unit>
}

/**
 * Firebase Storage implementation using deterministic owner-scoped paths:
 *  - users/{uid}/profile/avatar.jpg
 *  - brands/{uid}/{brandId}/logo.jpg
 *
 * Replacing an image overwrites the exact same object path to prevent orphaned files.
 */
class FirebaseMediaStorageRepository(
    private val storage: FirebaseStorage,
    private val auth: FirebaseAuth
) : MediaStorageRepository {

    private fun requireAuthorizedOwner(uid: String) {
        val signedInUid = auth.currentUser?.uid
            ?: throw SecurityException("User must be signed in before accessing cloud media.")
        if (signedInUid != uid) {
            throw SecurityException("Authenticated user does not own the requested media path.")
        }
    }

    private fun validateUploadBytes(bytes: ByteArray) {
        ImageCropMath.validateOutputSize(bytes.size)?.let { err ->
            throw ImageValidationException(
                err,
                when (err) {
                    ImageValidationError.OUTPUT_TOO_LARGE -> "Image exceeds 2 MB upload limit."
                    else -> "Invalid image payload."
                }
            )
        }
    }

    override suspend fun uploadUserAvatar(
        uid: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<UploadedImage> = uploadAtPath(
        uid = uid,
        storagePath = ImageCropMath.storageAvatarPath(uid),
        jpegBytes = jpegBytes,
        onProgress = onProgress
    )

    override suspend fun deleteUserAvatar(uid: String): Result<Unit> =
        deleteAtPath(uid = uid, storagePath = ImageCropMath.storageAvatarPath(uid))

    override suspend fun uploadBrandLogo(
        uid: String,
        brandId: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<UploadedImage> = uploadAtPath(
        uid = uid,
        storagePath = ImageCropMath.storageBrandLogoPath(uid, brandId),
        jpegBytes = jpegBytes,
        onProgress = onProgress
    )

    override suspend fun deleteBrandLogo(uid: String, brandId: String): Result<Unit> =
        deleteAtPath(uid = uid, storagePath = ImageCropMath.storageBrandLogoPath(uid, brandId))

    override suspend fun deleteAllUserMedia(uid: String, brandIds: List<String>): Result<Unit> {
        return try {
            requireAuthorizedOwner(uid)
            deleteUserAvatar(uid)
            brandIds.distinct().forEach { brandId ->
                if (ImageCropMath.isValidStorageOwnerId(brandId)) {
                    deleteBrandLogo(uid, brandId)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun uploadAtPath(
        uid: String,
        storagePath: String,
        jpegBytes: ByteArray,
        onProgress: (Float) -> Unit
    ): Result<UploadedImage> {
        return try {
            requireAuthorizedOwner(uid)
            validateUploadBytes(jpegBytes)
            val ref = storage.reference.child(storagePath)
            val metadata = storageMetadata {
                contentType = "image/jpeg"
                cacheControl = "private, max-age=3600"
            }
            onProgress(0.05f)
            val uploadTask = ref.putBytes(jpegBytes, metadata)
            uploadTask.addOnProgressListener { snapshot ->
                val total = snapshot.totalByteCount
                if (total > 0L) {
                    val fraction = (snapshot.bytesTransferred.toFloat() / total.toFloat())
                        .coerceIn(0.05f, 0.95f)
                    onProgress(fraction)
                }
            }
            uploadTask.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(UploadedImage(downloadUrl = downloadUrl, storagePath = storagePath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun deleteAtPath(uid: String, storagePath: String): Result<Unit> {
        return try {
            requireAuthorizedOwner(uid)
            val ref = storage.reference.child(storagePath)
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            if (e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) {
                Result.success(Unit)
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
