package com.example.core.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.max

/**
 * Safely decodes, EXIF-orients, and downscales a product photograph into memory for
 * Gemini multimodal analysis without altering the original file or requesting broad
 * storage permissions. Throws typed [PhotoImageException] failures indicating the exact stage.
 */
object ImageBitmapLoader {
    private const val MAX_DIMENSION_PX = 1024
    private const val MAX_INLINE_BITMAP_BYTES = 18 * 1024 * 1024 // safely under 20 MB limit

    /**
     * Preferred entry point: decodes from a validated app-private cached [File] so the
     * image is never re-opened multiple times from a transient ContentResolver URI.
     */
    suspend fun loadScaledBitmapFromFile(file: File): Result<Bitmap> = withContext(Dispatchers.IO) {
        if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.CACHE_UNAVAILABLE, "Cached image file is unavailable.")
            )
        }

        val format = ImageFormatDetector.detectFromFile(file)
            ?: return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.UNSUPPORTED_FORMAT, "Unsupported image file header.")
            )

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        try {
            BitmapFactory.decodeFile(file.absolutePath, bounds)
        } catch (e: SecurityException) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Cannot read cached image.", e)
            )
        } catch (e: Exception) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.DECODE_FAILED, "Failed to inspect image bounds.", e)
            )
        }

        val rawWidth = bounds.outWidth
        val rawHeight = bounds.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            // Try API 28+ ImageDecoder directly before failing — handles provider WebP variants.
            val decodedFallback = tryDecodeWithImageDecoder(file)
                ?: return@withContext Result.failure(
                    PhotoImageException(
                        PhotoImageStage.DECODE_FAILED,
                        "Invalid dimensions for ${format.name} image."
                    )
                )
            return@withContext orientAndScaleBitmap(decodedFallback, rotationDegrees = 0f)
        }

        val rotationDegrees = readExifRotationDegrees(file)
        var sampleSize = computeSampleSize(rawWidth, rawHeight, MAX_DIMENSION_PX)

        var decoded: Bitmap? = null
        var lastError: Throwable? = null
        for (attempt in 0..1) {
            try {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                decoded = BitmapFactory.decodeFile(file.absolutePath, options)
                if (decoded != null) break
            } catch (oom: OutOfMemoryError) {
                lastError = oom
                sampleSize *= 2
            } catch (e: Exception) {
                lastError = e
                break
            }
        }

        var decodedByImageDecoder = false
        if (decoded == null) {
            decoded = tryDecodeWithImageDecoder(file)
            decodedByImageDecoder = decoded != null
        }

        val bitmap = decoded
            ?: return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.DECODE_FAILED, "Unable to decode ${format.name} image.", lastError)
            )

        orientAndScaleBitmap(bitmap, if (decodedByImageDecoder) 0f else rotationDegrees)
    }

    /**
     * Legacy convenience wrapper that copies once into app-private cache before decoding,
     * eliminating repeated ContentResolver stream opens.
     */
    suspend fun loadScaledBitmap(
        context: Context,
        uri: Uri
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val cache = ProductPhotoCacheManager(context)
        val cached = cache.copyFromContentUri(context, uri).getOrElse { err ->
            return@withContext Result.failure(
                if (err is PhotoImageException) err
                else PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Failed to access URI.", err)
            )
        }
        try {
            loadScaledBitmapFromFile(cached.file)
        } finally {
            cache.scheduleDelete(cached.fileName)
        }
    }

    fun computeSampleSize(rawWidth: Int, rawHeight: Int, maxDimensionPx: Int = MAX_DIMENSION_PX): Int {
        var sampleSize = 1
        val longest = max(rawWidth, rawHeight)
        while (longest / sampleSize > maxDimensionPx) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun tryDecodeWithImageDecoder(file: File): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val source = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                val longest = max(w, h)
                if (longest > MAX_DIMENSION_PX && longest > 0) {
                    val ratio = MAX_DIMENSION_PX.toFloat() / longest.toFloat()
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun orientAndScaleBitmap(decoded: Bitmap, rotationDegrees: Float): Result<Bitmap> {
        return try {
            if (decoded.isRecycled || decoded.width <= 0 || decoded.height <= 0) {
                return Result.failure(
                    PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "Decoded bitmap is empty or recycled.")
                )
            }

            val oriented = if (rotationDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotationDegrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    .also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            val scale = MAX_DIMENSION_PX.toFloat() / max(oriented.width, oriented.height).toFloat()
            val finalBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    oriented,
                    (oriented.width * scale).toInt().coerceAtLeast(1),
                    (oriented.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also { if (it !== oriented) oriented.recycle() }
            } else {
                oriented
            }

            if (finalBitmap.width <= 0 || finalBitmap.height <= 0 || finalBitmap.byteCount <= 0) {
                return Result.failure(
                    PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "Prepared bitmap has invalid dimensions.")
                )
            }
            if (finalBitmap.byteCount > MAX_INLINE_BITMAP_BYTES) {
                return Result.failure(
                    PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "Prepared bitmap exceeds inline payload limit.")
                )
            }

            Result.success(finalBitmap)
        } catch (oom: OutOfMemoryError) {
            Result.failure(PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "Out of memory preparing bitmap.", oom))
        } catch (e: FileNotFoundException) {
            Result.failure(PhotoImageException(PhotoImageStage.CACHE_UNAVAILABLE, "Image file disappeared.", e))
        } catch (e: IOException) {
            Result.failure(PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "IO error converting bitmap.", e))
        } catch (e: Exception) {
            Result.failure(PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "Failed to prepare bitmap.", e))
        }
    }

    private fun readExifRotationDegrees(file: File): Float = try {
        val orientation = ExifInterface(file.absolutePath).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } catch (_: Exception) {
        0f
    }
}
