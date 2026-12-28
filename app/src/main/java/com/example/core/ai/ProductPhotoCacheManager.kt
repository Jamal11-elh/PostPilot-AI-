package com.example.core.ai

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID

enum class SupportedImageFormat(val extension: String, val mimeType: String) {
    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp");

    companion object {
        fun fromMimeType(mimeType: String?): SupportedImageFormat? = when (mimeType?.lowercase()?.trim()) {
            "image/jpeg", "image/jpg" -> JPEG
            "image/png" -> PNG
            "image/webp" -> WEBP
            else -> null
        }

        fun fromFileName(fileName: String?): SupportedImageFormat? {
            val ext = fileName?.substringAfterLast('.', "")?.lowercase() ?: return null
            return entries.firstOrNull { it.extension == ext }
        }
    }
}

enum class PhotoImageStage {
    CACHE_UNAVAILABLE,
    ACCESS_FAILED,
    UNSUPPORTED_FORMAT,
    DECODE_FAILED,
    CONVERSION_FAILED
}

class PhotoImageException(
    val stage: PhotoImageStage,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause)

data class CachedPhotoEntry(
    val fileName: String,
    val file: File,
    val format: SupportedImageFormat,
    val byteSize: Long
)

/**
 * Pure magic-byte image format detector supporting JPEG, PNG, and WebP.
 */
object ImageFormatDetector {
    fun detectFromHeader(header: ByteArray, length: Int = header.size): SupportedImageFormat? {
        if (length >= 3 &&
            header[0] == 0xFF.toByte() &&
            header[1] == 0xD8.toByte() &&
            header[2] == 0xFF.toByte()
        ) {
            return SupportedImageFormat.JPEG
        }
        if (length >= 8 &&
            header[0] == 0x89.toByte() &&
            header[1] == 0x50.toByte() &&
            header[2] == 0x4E.toByte() &&
            header[3] == 0x47.toByte() &&
            header[4] == 0x0D.toByte() &&
            header[5] == 0x0A.toByte() &&
            header[6] == 0x1A.toByte() &&
            header[7] == 0x0A.toByte()
        ) {
            return SupportedImageFormat.PNG
        }
        if (length >= 12 &&
            header[0] == 'R'.code.toByte() &&
            header[1] == 'I'.code.toByte() &&
            header[2] == 'F'.code.toByte() &&
            header[3] == 'F'.code.toByte() &&
            header[8] == 'W'.code.toByte() &&
            header[9] == 'E'.code.toByte() &&
            header[10] == 'B'.code.toByte() &&
            header[11] == 'P'.code.toByte()
        ) {
            return SupportedImageFormat.WEBP
        }
        return null
    }

    fun detectFromFile(file: File): SupportedImageFormat? = try {
        val header = ByteArray(16)
        val read = file.inputStream().use { it.read(header) }
        if (read <= 0) null else detectFromHeader(header, read)
    } catch (_: Exception) {
        null
    }
}

/**
 * Resilient app-private temporary photo cache for Product Photo Assistant.
 *
 * - Copies the picked photo ONCE unaltered via a `.part` temp file + atomic rename.
 * - Uses reference counting so an image currently being decoded or analyzed is NEVER
 *   deleted when the user replaces or clears it concurrently.
 * - Sweeps orphaned `.part` files and unreferenced stale copies safely.
 * - Exposes only safe relative file names for SavedStateHandle process-recreation recovery.
 */
class ProductPhotoCacheManager(
    private val cacheRootDir: File,
    private val maxRawBytes: Long = MAX_RAW_COPY_BYTES
) {
    private val lock = Any()
    private val activeReaders = mutableMapOf<String, Int>()
    private val pendingDeletes = mutableSetOf<String>()
    private val activePartFiles = mutableSetOf<String>()

    constructor(context: Context) : this(
        cacheRootDir = File(context.applicationContext.cacheDir, CACHE_SUBDIR)
    )

    suspend fun copyFromContentUri(
        context: Context,
        uri: Uri
    ): Result<CachedPhotoEntry> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val mimeHint = try {
            appContext.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }
        val stream: InputStream = try {
            appContext.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(
                    PhotoImageException(PhotoImageStage.ACCESS_FAILED, "ContentResolver returned null stream.")
                )
        } catch (e: SecurityException) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.ACCESS_FAILED, "URI permission denied.", e)
            )
        } catch (e: FileNotFoundException) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Selected image not found.", e)
            )
        } catch (e: IOException) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Unable to open selected image stream.", e)
            )
        } catch (e: Exception) {
            return@withContext Result.failure(
                PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Unexpected error opening image.", e)
            )
        }

        stream.use { input ->
            copyFromStream(input, mimeHint)
        }
    }

    suspend fun copyFromStream(
        input: InputStream,
        mimeTypeHint: String? = null
    ): Result<CachedPhotoEntry> = withContext(Dispatchers.IO) {
        ensureDirectory()
        val id = UUID.randomUUID().toString().replace("-", "").take(20)
        val partName = "photo_$id.part"
        val partFile = File(cacheRootDir, partName)
        synchronized(lock) { activePartFiles.add(partName) }

        var finalized = false
        try {
            val header = ByteArray(16)
            var headerLen = 0
            while (headerLen < header.size) {
                val read = input.read(header, headerLen, header.size - headerLen)
                if (read <= 0) break
                headerLen += read
            }
            if (headerLen <= 0) {
                return@withContext Result.failure(
                    PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Selected image stream was empty.")
                )
            }

            val detectedMagic = ImageFormatDetector.detectFromHeader(header, headerLen)
            if (detectedMagic == null) {
                return@withContext Result.failure(
                    PhotoImageException(PhotoImageStage.UNSUPPORTED_FORMAT, "File header is not JPEG, PNG, or WebP.")
                )
            }
            if (mimeTypeHint != null &&
                mimeTypeHint.startsWith("image/") &&
                SupportedImageFormat.fromMimeType(mimeTypeHint) == null
            ) {
                return@withContext Result.failure(
                    PhotoImageException(PhotoImageStage.UNSUPPORTED_FORMAT, "Unsupported image MIME type.")
                )
            }

            var totalBytes = 0L
            FileOutputStream(partFile).use { output ->
                output.write(header, 0, headerLen)
                totalBytes += headerLen.toLong()
                val buffer = ByteArray(COPY_BUFFER_BYTES)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count <= 0) break
                    totalBytes += count.toLong()
                    if (totalBytes > maxRawBytes) {
                        return@withContext Result.failure(
                            PhotoImageException(PhotoImageStage.CONVERSION_FAILED, "Image file exceeds maximum allowed size.")
                        )
                    }
                    output.write(buffer, 0, count)
                }
                output.flush()
                try {
                    output.fd.sync()
                } catch (_: IOException) {
                    // Best-effort sync; some virtual filesystems do not support fsync.
                }
            }

            if (!partFile.exists() || partFile.length() <= 0L) {
                return@withContext Result.failure(
                    PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Copied cache file is empty.")
                )
            }

            val finalName = "photo_$id.${detectedMagic.extension}"
            val finalFile = File(cacheRootDir, finalName)
            val renamed = partFile.renameTo(finalFile)
            if (!renamed) {
                // Fallback if atomic rename fails across mount boundary
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            finalized = true

            Result.success(
                CachedPhotoEntry(
                    fileName = finalName,
                    file = finalFile,
                    format = detectedMagic,
                    byteSize = finalFile.length()
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: PhotoImageException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Interrupted while copying image.", e))
        } catch (e: Exception) {
            Result.failure(PhotoImageException(PhotoImageStage.ACCESS_FAILED, "Failed to cache image.", e))
        } finally {
            synchronized(lock) { activePartFiles.remove(partName) }
            if (!finalized && partFile.exists()) {
                partFile.delete()
            }
        }
    }

    /**
     * Resolves a previously saved relative cache file name if it still exists and is readable.
     * Rejects path traversal tokens strictly.
     */
    fun resolveIfAvailable(fileName: String?): CachedPhotoEntry? {
        if (!isSafeFileName(fileName)) return null
        val file = File(cacheRootDir, fileName!!)
        if (!file.exists() || !file.isFile || !file.canRead() || file.length() <= 0L) {
            return null
        }
        val format = ImageFormatDetector.detectFromFile(file)
            ?: SupportedImageFormat.fromFileName(fileName)
            ?: return null
        return CachedPhotoEntry(
            fileName = fileName,
            file = file,
            format = format,
            byteSize = file.length()
        )
    }

    /**
     * Marks a cached file as actively in use by a decoder/analysis job so concurrent
     * replacement or clear calls defer deletion until [releaseReader] finishes.
     */
    fun acquireReader(fileName: String?): Result<CachedPhotoEntry> {
        if (!isSafeFileName(fileName)) {
            return Result.failure(
                PhotoImageException(PhotoImageStage.CACHE_UNAVAILABLE, "Missing cached photo reference.")
            )
        }
        synchronized(lock) {
            val entry = resolveIfAvailable(fileName)
                ?: return Result.failure(
                    PhotoImageException(PhotoImageStage.CACHE_UNAVAILABLE, "Cached photo is unavailable.")
                )
            activeReaders[fileName!!] = (activeReaders[fileName] ?: 0) + 1
            return Result.success(entry)
        }
    }

    fun releaseReader(fileName: String?) {
        if (!isSafeFileName(fileName)) return
        val fileToDelete: File? = synchronized(lock) {
            val current = activeReaders[fileName!!] ?: 0
            val next = (current - 1).coerceAtLeast(0)
            if (next == 0) {
                activeReaders.remove(fileName)
                if (pendingDeletes.remove(fileName)) {
                    File(cacheRootDir, fileName)
                } else {
                    null
                }
            } else {
                activeReaders[fileName] = next
                null
            }
        }
        fileToDelete?.deleteSafely()
    }

    /**
     * Deletes the cached file immediately if idle, or defers deletion until the last
     * active reader releases it. Never deletes a file mid-analysis.
     */
    fun scheduleDelete(fileName: String?) {
        if (!isSafeFileName(fileName)) return
        val fileToDelete: File? = synchronized(lock) {
            val readers = activeReaders[fileName!!] ?: 0
            if (readers > 0) {
                pendingDeletes.add(fileName)
                null
            } else {
                pendingDeletes.remove(fileName)
                File(cacheRootDir, fileName)
            }
        }
        fileToDelete?.deleteSafely()
    }

    /**
     * Removes orphaned `.part` files and unreferenced cache files left behind by
     * interrupted copies or process kills, preserving [keepFileName] and in-use files.
     */
    fun sweepOrphans(keepFileName: String? = null) {
        if (!cacheRootDir.exists() || !cacheRootDir.isDirectory) return
        val files = cacheRootDir.listFiles() ?: return
        val toDelete = mutableListOf<File>()
        synchronized(lock) {
            for (file in files) {
                val name = file.name
                val isActivePart = name in activePartFiles
                val isActiveReader = (activeReaders[name] ?: 0) > 0
                val isKept = keepFileName != null && name == keepFileName
                if (!isActivePart && !isActiveReader && !isKept) {
                    toDelete.add(file)
                    pendingDeletes.remove(name)
                }
            }
        }
        toDelete.forEach { it.deleteSafely() }
    }

    fun isFileInUse(fileName: String): Boolean = synchronized(lock) {
        (activeReaders[fileName] ?: 0) > 0
    }

    private fun ensureDirectory() {
        if (!cacheRootDir.exists()) {
            cacheRootDir.mkdirs()
        }
    }

    private fun isSafeFileName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return SAFE_FILE_NAME_REGEX.matches(name)
    }

    private fun File.deleteSafely() {
        try {
            if (exists()) delete()
        } catch (_: Exception) {
            // Best-effort cache cleanup; never crash user flow.
        }
    }

    companion object {
        private const val CACHE_SUBDIR = "postpilot_photo_assistant"
        private const val COPY_BUFFER_BYTES = 16 * 1024
        const val MAX_RAW_COPY_BYTES = 40L * 1024L * 1024L // 40 MB raw copy guard
        private val SAFE_FILE_NAME_REGEX = Regex("^photo_[a-zA-Z0-9]+\\.(jpg|png|webp)$")
    }
}
