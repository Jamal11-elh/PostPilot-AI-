package com.example.core.preferences

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class LocalAvatarState(
    val filePath: String? = null,
    val version: Long = 0L
)

/**
 * Persists a user-selected profile picture strictly inside app-private internal storage
 * using zero-permission Android Photo Picker URIs. Images are downsampled, EXIF-oriented,
 * and compressed to JPEG so they stay crisp, lightweight, and survive app restarts.
 */
class ProfileAvatarStore(private val context: Context) {

    private fun pathKey(uid: String) = stringPreferencesKey("profile_avatar_path_${safeKey(uid)}")
    private fun versionKey(uid: String) = longPreferencesKey("profile_avatar_ver_${safeKey(uid)}")

    fun observeAvatar(uid: String): Flow<LocalAvatarState> =
        context.postPilotDataStore.data.map { prefs ->
            val path = prefs[pathKey(uid)]?.takeIf { it.isNotBlank() && File(it).exists() }
            val version = prefs[versionKey(uid)] ?: 0L
            LocalAvatarState(filePath = path, version = version)
        }

    suspend fun saveAvatarFromUri(uid: String, sourceUri: Uri): Result<LocalAvatarState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeUid = safeKey(uid)
                val avatarDir = File(context.filesDir, "profile_avatars").apply {
                    if (!exists()) mkdirs()
                }
                val targetFile = File(avatarDir, "avatar_$safeUid.jpg")
                val bitmap = decodeScaledBitmap(sourceUri, maxDimension = 512)
                    ?: error("Could not read selected image.")
                val rotated = applyExifOrientation(sourceUri, bitmap)
                val square = centerCropSquare(rotated)

                FileOutputStream(targetFile).use { out ->
                    check(square.compress(Bitmap.CompressFormat.JPEG, 88, out)) {
                        "Could not save profile picture."
                    }
                }

                if (square !== rotated) square.recycle()
                if (rotated !== bitmap) rotated.recycle()
                bitmap.recycle()

                val newVersion = System.currentTimeMillis()
                context.postPilotDataStore.edit { prefs ->
                    prefs[pathKey(uid)] = targetFile.absolutePath
                    prefs[versionKey(uid)] = newVersion
                }
                LocalAvatarState(filePath = targetFile.absolutePath, version = newVersion)
            }
        }

    suspend fun clearAvatar(uid: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeUid = safeKey(uid)
            val targetFile = File(File(context.filesDir, "profile_avatars"), "avatar_$safeUid.jpg")
            if (targetFile.exists()) {
                targetFile.delete()
            }
            context.postPilotDataStore.edit { prefs ->
                prefs.remove(pathKey(uid))
                prefs[versionKey(uid)] = System.currentTimeMillis()
            }
            Unit
        }
    }

    private fun decodeScaledBitmap(uri: Uri, maxDimension: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val rawMax = max(bounds.outWidth, bounds.outHeight)
        if (rawMax <= 0) return null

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
        } ?: return null

        val maxSide = max(decoded.width, decoded.height)
        return if (maxSide > maxDimension) {
            val ratio = maxDimension.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * ratio).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) decoded.recycle()
            scaled
        } else {
            decoded
        }
    }

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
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
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun centerCropSquare(bitmap: Bitmap): Bitmap {
        val size = minOf(bitmap.width, bitmap.height)
        if (size <= 0 || bitmap.width == bitmap.height) return bitmap
        val x = (bitmap.width - size) / 2
        val y = (bitmap.height - size) / 2
        return Bitmap.createBitmap(bitmap, x, y, size, size)
    }

    private fun safeKey(uid: String): String =
        uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64).ifEmpty { "default" }
}
