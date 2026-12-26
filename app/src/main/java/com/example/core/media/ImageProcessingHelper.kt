package com.example.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedCropImage(
    val bitmap: Bitmap,
    val mimeType: String?
)

/**
 * Handles zero-permission camera temp files via FileProvider, MIME/size validation,
 * EXIF orientation correction, interactive crop rendering, and JPEG compression.
 */
object ImageProcessingHelper {
    private const val CAMERA_CACHE_DIR = "camera_captures"
    private const val PREVIEW_MAX_DIMENSION = 1280
    private val JPEG_QUALITY_STEPS = intArrayOf(86, 76, 66, 56, 46)

    fun createTempCameraUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, CAMERA_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return uri to file
    }

    fun cleanupTempCameraFile(file: File?) {
        runCatching {
            if (file != null && file.exists()) {
                file.delete()
            }
        }
    }

    suspend fun loadOrientedPreviewBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = PREVIEW_MAX_DIMENSION
    ): Result<LoadedCropImage> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)
            ImageCropMath.validateMimeType(mimeType)?.let { err ->
                throw ImageValidationException(err, "Unsupported image format: $mimeType")
            }

            val reportedSize = queryByteSize(context, uri)
            ImageCropMath.validateInputSize(reportedSize)?.let { err ->
                throw ImageValidationException(err, "Selected image exceeds 15 MB limit.")
            }

            // Verify actual encoded header MIME when ContentResolver returned null or generic type
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw ImageValidationException(
                ImageValidationError.UNREADABLE_IMAGE,
                "Could not open selected image."
            )

            val decodedMime = bounds.outMimeType ?: mimeType
            ImageCropMath.validateMimeType(decodedMime)?.let { err ->
                throw ImageValidationException(err, "Unsupported image format: $decodedMime")
            }

            val rawMax = max(bounds.outWidth, bounds.outHeight)
            if (rawMax <= 0) {
                throw ImageValidationException(
                    ImageValidationError.UNREADABLE_IMAGE,
                    "Selected file is not a valid image."
                )
            }

            var sampleSize = 1
            while (rawMax / (sampleSize * 2) >= maxDimension) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: throw ImageValidationException(
                ImageValidationError.UNREADABLE_IMAGE,
                "Could not decode selected image."
            )

            val scaled = downscaleIfNeeded(decoded, maxDimension)
            val rotated = applyExifOrientation(context, uri, scaled)
            LoadedCropImage(bitmap = rotated, mimeType = decodedMime)
        }
    }

    suspend fun cropAndCompressToJpeg(
        source: Bitmap,
        viewportSizePx: Float,
        transform: CropTransform,
        outputSizePx: Int = ImageCropMath.OUTPUT_SIZE_PX
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val rect = ImageCropMath.computeSquareCropRect(
                imageWidth = source.width,
                imageHeight = source.height,
                viewportSizePx = viewportSizePx,
                transform = transform
            )
            val cropped = Bitmap.createBitmap(source, rect.left, rect.top, rect.size, rect.size)
            val resized = if (cropped.width != outputSizePx || cropped.height != outputSizePx) {
                val scaled = Bitmap.createScaledBitmap(cropped, outputSizePx, outputSizePx, true)
                if (scaled !== cropped) cropped.recycle()
                scaled
            } else {
                cropped
            }

            var compressedBytes: ByteArray? = null
            for (quality in JPEG_QUALITY_STEPS) {
                val out = ByteArrayOutputStream()
                val ok = resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (!ok) {
                    if (resized !== source) resized.recycle()
                    throw ImageValidationException(
                        ImageValidationError.UNREADABLE_IMAGE,
                        "Could not compress image."
                    )
                }
                val candidate = out.toByteArray()
                compressedBytes = candidate
                if (candidate.size <= ImageCropMath.MAX_UPLOAD_BYTES) {
                    break
                }
            }

            if (resized !== source) resized.recycle()
            val finalBytes = compressedBytes ?: throw ImageValidationException(
                ImageValidationError.UNREADABLE_IMAGE,
                "Could not compress image."
            )
            ImageCropMath.validateOutputSize(finalBytes.size)?.let { err ->
                throw ImageValidationException(err, "Compressed image exceeds 2 MB upload limit.")
            }
            finalBytes
        }
    }

    private fun queryByteSize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
            } else {
                null
            }
        }
    }.getOrNull()

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) bitmap.recycle()
            rotated
        }.getOrDefault(bitmap)
    }
}
