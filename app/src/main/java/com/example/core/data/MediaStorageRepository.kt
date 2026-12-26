package com.example.core.data

import android.util.Log
import com.example.core.media.ImageCropMath
import com.example.core.media.ImageValidationError
import com.example.core.media.ImageValidationException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.IOException

enum class MediaStorageError {
    PERMISSION_DENIED,
    BUCKET_NOT_CONFIGURED,
    QUOTA_EXCEEDED,
    NETWORK,
    OBJECT_NOT_FOUND,
    UNKNOWN
}

class MediaStorageException(
    val error: MediaStorageError,
    override val message: String,
    cause: Throwable? = null
) : Exception(message, cause)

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
 * Maps raw Firebase Storage / IO / Security exceptions into a typed [MediaStorageError]
 * so the UI can show actionable localized messages instead of opaque SDK errors.
 */
fun classifyMediaStorageError(throwable: Throwable): MediaStorageError = when (throwable) {
    is MediaStorageException -> throwable.error
    is SecurityException -> MediaStorageError.PERMISSION_DENIED
    is StorageException -> when (throwable.errorCode) {
        StorageException.ERROR_NOT_AUTHENTICATED,
        StorageException.ERROR_NOT_AUTHORIZED -> MediaStorageError.PERMISSION_DENIED
        StorageException.ERROR_BUCKET_NOT_FOUND,
        StorageException.ERROR_PROJECT_NOT_FOUND -> MediaStorageError.BUCKET_NOT_CONFIGURED
        StorageException.ERROR_QUOTA_EXCEEDED -> MediaStorageError.QUOTA_EXCEEDED
        StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> MediaStorageError.NETWORK
        StorageException.ERROR_OBJECT_NOT_FOUND -> MediaStorageError.OBJECT_NOT_FOUND
        else -> if (throwable.httpResultCode == 404) {
            MediaStorageError.BUCKET_NOT_CONFIGURED
        } else if (throwable.httpResultCode == 401 || throwable.httpResultCode == 403) {
            MediaStorageError.PERMISSION_DENIED
        } else {
            MediaStorageError.UNKNOWN
        }
    }
    is IOException -> MediaStorageError.NETWORK
    else -> {
        val cause = throwable.cause
        if (cause != null && cause !== throwable) classifyMediaStorageError(cause)
        else MediaStorageError.UNKNOWN
    }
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

    private companion object {
        const val TAG = "PostPilotMedia"
    }

    private fun requireAuthorizedOwner(uid: String) {
        val signedInUid = auth.currentUser?.uid
            ?: throw MediaStorageException(
                MediaStorageError.PERMISSION_DENIED,
                "User must be signed in before accessing cloud media."
            )
        if (signedInUid != uid) {
            throw MediaStorageException(
                MediaStorageError.PERMISSION_DENIED,
                "Authenticated user does not own the requested media path."
            )
        }
    }

    private fun requireConfiguredBucket(): String {
        val bucket = storage.reference.bucket
        if (bucket.isBlank()) {
            throw MediaStorageException(
                MediaStorageError.BUCKET_NOT_CONFIGURED,
                "Firebase Storage bucket is not configured."
            )
        }
        return bucket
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
            Log.w(TAG, "Failed cleaning up user media for $uid", e)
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
            val bucket = requireConfiguredBucket()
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
            Log.i(TAG, "Uploaded media (${jpegBytes.size} bytes) to gs://$bucket/$storagePath")
            Result.success(UploadedImage(downloadUrl = downloadUrl, storagePath = storagePath))
        } catch (e: CancellationException) {
            throw e
        } catch (e: ImageValidationException) {
            Result.failure(e)
        } catch (e: StorageException) {
            Log.e(
                TAG,
                "Storage upload failed for $storagePath: errorCode=${e.errorCode}, httpCode=${e.httpResultCode}, msg=${e.message}",
                e
            )
            Result.failure(
                MediaStorageException(
                    error = classifyMediaStorageError(e),
                    message = e.localizedMessage ?: "Storage upload failed.",
                    cause = e
                )
            )
        } catch (e: Exception) {
            val classified = classifyMediaStorageError(e)
            Log.e(TAG, "Media upload failed for $storagePath (classified=$classified): ${e.message}", e)
            Result.failure(
                if (e is MediaStorageException) e
                else MediaStorageException(
                    error = classified,
                    message = e.localizedMessage ?: "Media upload failed.",
                    cause = e
                )
            )
        }
    }

    private suspend fun deleteAtPath(uid: String, storagePath: String): Result<Unit> {
        return try {
            requireAuthorizedOwner(uid)
            requireConfiguredBucket()
            val ref = storage.reference.child(storagePath)
            ref.delete().await()
            Log.i(TAG, "Deleted media at $storagePath")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: StorageException) {
            if (e.errorCode == StorageException.ERROR_OBJECT_NOT_FOUND) {
                Result.success(Unit)
            } else {
                Log.e(
                    TAG,
                    "Storage delete failed for $storagePath: errorCode=${e.errorCode}, httpCode=${e.httpResultCode}, msg=${e.message}",
                    e
                )
                Result.failure(
                    MediaStorageException(
                        error = classifyMediaStorageError(e),
                        message = e.localizedMessage ?: "Storage delete failed.",
                        cause = e
                    )
                )
            }
        } catch (e: Exception) {
            val classified = classifyMediaStorageError(e)
            Log.e(TAG, "Media delete failed for $storagePath (classified=$classified): ${e.message}", e)
            Result.failure(
                if (e is MediaStorageException) e
                else MediaStorageException(
                    error = classified,
                    message = e.localizedMessage ?: "Media delete failed.",
                    cause = e
                )
            )
        }
    }
}
