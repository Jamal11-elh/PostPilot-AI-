package com.example.core.media

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ImageValidationError {
    UNSUPPORTED_FORMAT,
    INPUT_TOO_LARGE,
    OUTPUT_TOO_LARGE,
    UNREADABLE_IMAGE
}

class ImageValidationException(val error: ImageValidationError, message: String) : Exception(message)

data class CropTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class PixelRect(
    val left: Int,
    val top: Int,
    val size: Int
)

/**
 * Pure Kotlin validation, deterministic Firebase Storage path helpers, and
 * square crop-rect math shared by the interactive Compose cropper and unit tests.
 */
object ImageCropMath {
    const val MAX_INPUT_BYTES: Long = 15L * 1024L * 1024L
    const val MAX_UPLOAD_BYTES: Int = 2 * 1024 * 1024
    const val OUTPUT_SIZE_PX: Int = 512
    const val MIN_ZOOM: Float = 1f
    const val MAX_ZOOM: Float = 4f

    val ALLOWED_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif",
        "image/avif"
    )

    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")

    fun isValidStorageOwnerId(id: String): Boolean =
        id.length in 1..128 && VALID_ID_REGEX.matches(id)

    fun storageAvatarPath(uid: String): String {
        require(isValidStorageOwnerId(uid)) { "Invalid user ID for storage path." }
        return "users/$uid/profile/avatar.jpg"
    }

    fun storageBrandLogoPath(uid: String, brandId: String): String {
        require(isValidStorageOwnerId(uid)) { "Invalid user ID for storage path." }
        require(isValidStorageOwnerId(brandId)) { "Invalid brand ID for storage path." }
        return "brands/$uid/$brandId/logo.jpg"
    }

    fun validateMimeType(mimeType: String?): ImageValidationError? {
        if (mimeType.isNullOrBlank()) return null // Fallback to stream decode verification
        val normalized = mimeType.trim().lowercase(Locale.US)
        if (normalized == "application/octet-stream") return null // Verify actual bytes via decoder
        return if (normalized in ALLOWED_MIME_TYPES) null else ImageValidationError.UNSUPPORTED_FORMAT
    }

    fun validateInputSize(byteSize: Long?): ImageValidationError? {
        if (byteSize == null || byteSize <= 0L) return null
        return if (byteSize > MAX_INPUT_BYTES) ImageValidationError.INPUT_TOO_LARGE else null
    }

    fun validateOutputSize(byteSize: Int): ImageValidationError? =
        if (byteSize <= 0) ImageValidationError.UNREADABLE_IMAGE
        else if (byteSize > MAX_UPLOAD_BYTES) ImageValidationError.OUTPUT_TOO_LARGE
        else null

    /**
     * Computes the scale needed so the image fills a square viewport of [viewportSizePx]
     * without leaving empty letterboxing bars (equivalent to ContentScale.Crop at zoom = 1f).
     */
    fun baseCoverScale(imageWidth: Int, imageHeight: Int, viewportSizePx: Float): Float {
        if (imageWidth <= 0 || imageHeight <= 0 || viewportSizePx <= 0f) return 1f
        return max(
            viewportSizePx / imageWidth.toFloat(),
            viewportSizePx / imageHeight.toFloat()
        )
    }

    /**
     * Clamps zoom and pan offsets so the crop viewport is always completely filled by the image.
     */
    fun clampTransform(
        imageWidth: Int,
        imageHeight: Int,
        viewportSizePx: Float,
        scale: Float,
        offsetX: Float,
        offsetY: Float
    ): CropTransform {
        val clampedScale = scale.coerceIn(MIN_ZOOM, MAX_ZOOM)
        if (imageWidth <= 0 || imageHeight <= 0 || viewportSizePx <= 0f) {
            return CropTransform(scale = clampedScale, offsetX = 0f, offsetY = 0f)
        }
        val cover = baseCoverScale(imageWidth, imageHeight, viewportSizePx)
        val displayedW = imageWidth * cover * clampedScale
        val displayedH = imageHeight * cover * clampedScale
        val maxOffsetX = ((displayedW - viewportSizePx) / 2f).coerceAtLeast(0f)
        val maxOffsetY = ((displayedH - viewportSizePx) / 2f).coerceAtLeast(0f)
        return CropTransform(
            scale = clampedScale,
            offsetX = offsetX.coerceIn(-maxOffsetX, maxOffsetX),
            offsetY = offsetY.coerceIn(-maxOffsetY, maxOffsetY)
        )
    }

    /**
     * Converts the interactive viewport transform back into a square pixel region
     * in the source bitmap coordinate space.
     */
    fun computeSquareCropRect(
        imageWidth: Int,
        imageHeight: Int,
        viewportSizePx: Float,
        transform: CropTransform
    ): PixelRect {
        require(imageWidth > 0 && imageHeight > 0) { "Image dimensions must be positive." }
        val minSide = min(imageWidth, imageHeight)
        if (viewportSizePx <= 0f) {
            return PixelRect(
                left = (imageWidth - minSide) / 2,
                top = (imageHeight - minSide) / 2,
                size = minSide
            )
        }
        val clamped = clampTransform(
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            viewportSizePx = viewportSizePx,
            scale = transform.scale,
            offsetX = transform.offsetX,
            offsetY = transform.offsetY
        )
        val totalScale = baseCoverScale(imageWidth, imageHeight, viewportSizePx) * clamped.scale
        val cropSizeF = (viewportSizePx / totalScale).coerceIn(1f, minSide.toFloat())
        val cropSize = cropSizeF.roundToInt().coerceIn(1, minSide)

        val centerX = (imageWidth / 2f) - (clamped.offsetX / totalScale)
        val centerY = (imageHeight / 2f) - (clamped.offsetY / totalScale)

        val left = (centerX - cropSize / 2f).roundToInt().coerceIn(0, imageWidth - cropSize)
        val top = (centerY - cropSize / 2f).roundToInt().coerceIn(0, imageHeight - cropSize)

        return PixelRect(left = left, top = top, size = cropSize)
    }
}
