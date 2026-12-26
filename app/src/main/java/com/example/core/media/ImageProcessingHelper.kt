package com.example.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedCropImage(
    val bitmap: Bitmap,
    val mimeType: String?
)

/**
 * Handles zero-permission camera temp files via FileProvider, single-pass URI caching,
 * modern ImageDecoder decoding (API 28+) with BitmapFactory+EXIF fallback,
 * interactive crop rendering, and JPEG compression.
 */
object ImageProcessingHelper {
    private const val TAG = "PostPilotImage"
    private const val CAMERA_CACHE_DIR = "camera_captures"
    private const val IMPORT_CACHE_DIR = "crop_imports"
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
        var tempFileToDelete: File? = null
        try {
            val resolver = context.contentResolver
            val reportedMime = runCatching { resolver.getType(uri) }.getOrNull()
            ImageCropMath.validateMimeType(reportedMime)?.let { err ->
                throw ImageValidationException(err, "Unsupported image format: $reportedMime")
            }

            val reportedSize = queryByteSize(context, uri)
            ImageCropMath.validateInputSize(reportedSize)?.let { err ->
                throw ImageValidationException(err, "Selected image exceeds 15 MB limit.")
            }

            // Read the selected URI exactly ONCE into a local file so Photo Picker, cloud providers,
            // ImageDecoder, BitmapFactory, and ExifInterface all work reliably without re-opening streams.
            val sourceFile: File = if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                val direct = File(uri.path!!)
                if (!direct.exists() || direct.length() <= 0L) {
                    throw ImageValidationException(
                        ImageValidationError.UNREADABLE_IMAGE,
                        "Selected image file is missing or empty."
                    )
                }
                ImageCropMath.validateInputSize(direct.length())?.let { err ->
                    throw ImageValidationException(err, "Selected image exceeds 15 MB limit.")
                }
                direct
            } else {
                copyUriToTempFile(context, uri).also { tempFileToDelete = it }
            }

            val loaded = decodeFileOriented(sourceFile, reportedMime, maxDimension)
            Result.success(loaded)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load selected image from uri=$uri (${t.javaClass.simpleName}: ${t.message})", t)
            Result.failure(t)
        } finally {
            tempFileToDelete?.let { cleanupTempCameraFile(it) }
        }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri): File {
        val dir = File(context.cacheDir, IMPORT_CACHE_DIR).apply {
            if (!exists()) mkdirs()
        }
        val tempFile = File(dir, "import_${System.nanoTime()}.tmp")
        val resolver = context.contentResolver

        val inputStream: InputStream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: run {
                val pfd = resolver.openFileDescriptor(uri, "r")
                    ?: throw ImageValidationException(
                        ImageValidationError.UNREADABLE_IMAGE,
                        "Could not open selected image stream for $uri"
                    )
                return try {
                    FileInputStream(pfd.fileDescriptor).use { input ->
                        writeStreamWithLimit(input, tempFile)
                    }
                    tempFile
                } finally {
                    runCatching { pfd.close() }
                }
            }

        inputStream.use { input ->
            writeStreamWithLimit(input, tempFile)
        }
        return tempFile
    }

    private fun writeStreamWithLimit(input: InputStream, outputFile: File) {
        var totalBytes = 0L
        val buffer = ByteArray(8192)
        FileOutputStream(outputFile).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                totalBytes += read
                if (totalBytes > ImageCropMath.MAX_INPUT_BYTES) {
                    outputFile.delete()
                    throw ImageValidationException(
                        ImageValidationError.INPUT_TOO_LARGE,
                        "Selected image exceeds 15 MB limit."
                    )
                }
                output.write(buffer, 0, read)
            }
            output.flush()
        }
        if (totalBytes <= 0L) {
            outputFile.delete()
            throw ImageValidationException(
                ImageValidationError.UNREADABLE_IMAGE,
                "Selected image stream was empty."
            )
        }
    }

    private fun decodeFileOriented(
        file: File,
        fallbackMime: String?,
        maxDimension: Int
    ): LoadedCropImage {
        // Prefer modern ImageDecoder on Android 9+ (API 28+): auto-applies EXIF orientation,
        // supports JPEG/PNG/WebP/HEIC/HEIF/AVIF, and avoids BitmapFactory stream quirks.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                var decodedMime: String? = fallbackMime
                val source = ImageDecoder.createSource(file)
                val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val actualMime = info.mimeType.ifBlank { fallbackMime }
                    decodedMime = actualMime
                    ImageCropMath.validateMimeType(actualMime)?.let { err ->
                        throw ImageValidationException(err, "Unsupported image format: $actualMime")
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val rawMax = max(info.size.width, info.size.height)
                    if (rawMax > maxDimension) {
                        val ratio = maxDimension.toFloat() / rawMax.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * ratio).roundToInt().coerceAtLeast(1),
                            (info.size.height * ratio).roundToInt().coerceAtLeast(1)
                        )
                    }
                }
                return LoadedCropImage(bitmap = bitmap, mimeType = decodedMime)
            } catch (ive: ImageValidationException) {
                throw ive
            } catch (t: Throwable) {
                // If ImageDecoder wrapped our ImageValidationException, unwrap and rethrow it cleanly.
                val wrappedValidation = generateSequence(t) { it.cause }
                    .filterIsInstance<ImageValidationException>()
                    .firstOrNull()
                if (wrappedValidation != null) throw wrappedValidation
                Log.w(TAG, "ImageDecoder failed, falling back to BitmapFactory: ${t.message}")
            }
        }

        // Fallback: BitmapFactory + EXIF from local file (API 24–27 or edge-case files).
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)

        val decodedMime = bounds.outMimeType ?: fallbackMime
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
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
            ?: throw ImageValidationException(
                ImageValidationError.UNREADABLE_IMAGE,
                "Could not decode selected image file."
            )

        val scaled = downscaleIfNeeded(decoded, maxDimension)
        val rotated = applyExifOrientation(file, scaled)
        return LoadedCropImage(bitmap = rotated, mimeType = decodedMime)
    }

    suspend fun cropAndCompressToJpeg(
        source: Bitmap,
        viewportSizePx: Float,
        transform: CropTransform,
        outputSizePx: Int = ImageCropMath.OUTPUT_SIZE_PX
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        var softwareCopy: Bitmap? = null
        var cropped: Bitmap? = null
        var resized: Bitmap? = null
        try {
            if (source.isRecycled) {
                throw ImageValidationException(
                    ImageValidationError.UNREADABLE_IMAGE,
                    "Preview image is no longer available."
                )
            }
            val safeSource: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                source.config == Bitmap.Config.HARDWARE
            ) {
                source.copy(Bitmap.Config.ARGB_8888, false)?.also { softwareCopy = it }
                    ?: throw ImageValidationException(
                        ImageValidationError.UNREADABLE_IMAGE,
                        "Could not read hardware bitmap."
                    )
            } else {
                source
            }

            val rect = ImageCropMath.computeSquareCropRect(
                imageWidth = safeSource.width,
                imageHeight = safeSource.height,
                viewportSizePx = viewportSizePx,
                transform = transform
            )
            val cropBitmap = Bitmap.createBitmap(safeSource, rect.left, rect.top, rect.size, rect.size)
            cropped = cropBitmap
            val targetBitmap = if (cropBitmap.width != outputSizePx || cropBitmap.height != outputSizePx) {
                Bitmap.createScaledBitmap(cropBitmap, outputSizePx, outputSizePx, true)
            } else {
                cropBitmap
            }
            resized = targetBitmap

            var compressedBytes: ByteArray? = null
            for (quality in JPEG_QUALITY_STEPS) {
                val out = ByteArrayOutputStream()
                val ok = targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (!ok) {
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

            val finalBytes = compressedBytes ?: throw ImageValidationException(
                ImageValidationError.UNREADABLE_IMAGE,
                "Could not compress image."
            )
            ImageCropMath.validateOutputSize(finalBytes.size)?.let { err ->
                throw ImageValidationException(err, "Compressed image exceeds 2 MB upload limit.")
            }
            Result.success(finalBytes)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to crop/compress image (${t.javaClass.simpleName}: ${t.message})", t)
            Result.failure(t)
        } finally {
            // Never recycle `source` because Compose may still be drawing it on the current frame.
            val r = resized
            val c = cropped
            val sw = softwareCopy
            if (r != null && r !== source && r !== c && r !== sw && !r.isRecycled) {
                r.recycle()
            }
            if (c != null && c !== source && c !== sw && !c.isRecycled) {
                c.recycle()
            }
            if (sw != null && sw !== source && !sw.isRecycled) {
                sw.recycle()
            }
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

    private fun applyExifOrientation(file: File, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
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
