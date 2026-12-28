package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.example.core.ai.ImageBitmapLoader
import com.example.core.ai.ImageFormatDetector
import com.example.core.ai.PhotoImageException
import com.example.core.ai.PhotoImageStage
import com.example.core.ai.ProductPhotoCacheManager
import com.example.core.ai.SupportedImageFormat
import com.example.core.data.UserFacingErrorMapper
import com.example.core.localization.AppLocale
import com.example.core.localization.studioStringsFor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhaseBPhotoPipelineUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createBitmapBytes(width: Int, height: Int, format: Bitmap.CompressFormat): ByteArray {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(20, 184, 166))
        return ByteArrayOutputStream().use { out ->
            bmp.compress(format, 92, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    private fun webpHeaderBytes(): ByteArray = byteArrayOf(
        'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
        0x10, 0x00, 0x00, 0x00,
        'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
        'V'.code.toByte(), 'P'.code.toByte(), '8'.code.toByte(), ' '.code.toByte()
    )

    @Test
    fun formatDetector_identifiesJpegPngWebpAndRejectsUnsupportedHeaders() {
        val jpegBytes = createBitmapBytes(16, 16, Bitmap.CompressFormat.JPEG)
        val pngBytes = createBitmapBytes(16, 16, Bitmap.CompressFormat.PNG)
        val webpBytes = webpHeaderBytes()

        assertEquals(SupportedImageFormat.JPEG, ImageFormatDetector.detectFromHeader(jpegBytes))
        assertEquals(SupportedImageFormat.PNG, ImageFormatDetector.detectFromHeader(pngBytes))
        assertEquals(SupportedImageFormat.WEBP, ImageFormatDetector.detectFromHeader(webpBytes))

        val pdfBytes = "%PDF-1.7 fake document".toByteArray()
        val gifBytes = "GIF89a fake gif".toByteArray()
        val shortBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte())
        assertNull(ImageFormatDetector.detectFromHeader(pdfBytes))
        assertNull(ImageFormatDetector.detectFromHeader(gifBytes))
        assertNull(ImageFormatDetector.detectFromHeader(shortBytes))
    }

    @Test
    fun cacheManager_copiesJpegPngWebpUnalteredAndDecodesSafely() = runTest {
        val cacheDir = tempFolder.newFolder("photo_cache")
        val manager = ProductPhotoCacheManager(cacheDir)

        val jpegBytes = createBitmapBytes(64, 48, Bitmap.CompressFormat.JPEG)
        val jpegEntry = manager.copyFromStream(ByteArrayInputStream(jpegBytes), "image/jpeg").getOrThrow()
        assertEquals(SupportedImageFormat.JPEG, jpegEntry.format)
        assertTrue(jpegEntry.file.exists())
        assertArrayEquals(jpegBytes, jpegEntry.file.readBytes())

        val pngBytes = createBitmapBytes(64, 48, Bitmap.CompressFormat.PNG)
        val pngEntry = manager.copyFromStream(ByteArrayInputStream(pngBytes), "image/png").getOrThrow()
        assertEquals(SupportedImageFormat.PNG, pngEntry.format)
        assertArrayEquals(pngBytes, pngEntry.file.readBytes())

        val webpBytes = webpHeaderBytes()
        val webpEntry = manager.copyFromStream(ByteArrayInputStream(webpBytes), "image/webp").getOrThrow()
        assertEquals(SupportedImageFormat.WEBP, webpEntry.format)
        assertArrayEquals(webpBytes, webpEntry.file.readBytes())

        // No leftover .part files
        assertTrue(cacheDir.listFiles().orEmpty().none { it.name.endsWith(".part") })

        // Decode real PNG & JPEG from cached files
        val decodedJpeg = ImageBitmapLoader.loadScaledBitmapFromFile(jpegEntry.file).getOrThrow()
        assertEquals(64, decodedJpeg.width)
        assertEquals(48, decodedJpeg.height)
        decodedJpeg.recycle()

        val decodedPng = ImageBitmapLoader.loadScaledBitmapFromFile(pngEntry.file).getOrThrow()
        assertEquals(64, decodedPng.width)
        assertEquals(48, decodedPng.height)
        decodedPng.recycle()
    }

    @Test
    fun cacheManager_rejectsUnsupportedEmptyAndInterruptedStreamsWithoutLeakingPartFiles() = runTest {
        val cacheDir = tempFolder.newFolder("photo_errors")
        val manager = ProductPhotoCacheManager(cacheDir)

        // Unsupported bytes
        val pdfRes = manager.copyFromStream(ByteArrayInputStream("%PDF-1.7 test content".toByteArray()), "application/pdf")
        assertTrue(pdfRes.isFailure)
        assertEquals(PhotoImageStage.UNSUPPORTED_FORMAT, (pdfRes.exceptionOrNull() as PhotoImageException).stage)

        // Unsupported MIME even with JPEG header (e.g., mismatched source metadata)
        val jpegBytes = createBitmapBytes(16, 16, Bitmap.CompressFormat.JPEG)
        val badMime = manager.copyFromStream(ByteArrayInputStream(jpegBytes), "image/gif")
        assertTrue(badMime.isFailure)
        assertEquals(PhotoImageStage.UNSUPPORTED_FORMAT, (badMime.exceptionOrNull() as PhotoImageException).stage)

        // Empty stream
        val emptyRes = manager.copyFromStream(ByteArrayInputStream(ByteArray(0)), "image/jpeg")
        assertTrue(emptyRes.isFailure)
        assertEquals(PhotoImageStage.ACCESS_FAILED, (emptyRes.exceptionOrNull() as PhotoImageException).stage)

        // Interrupted copy mid-stream
        val interruptedStream = object : InputStream() {
            private val header = createBitmapBytes(16, 16, Bitmap.CompressFormat.PNG).copyOf(24)
            private var pos = 0
            override fun read(): Int {
                if (pos < header.size) return header[pos++].toInt() and 0xFF
                throw IOException("Simulated stream disconnect")
            }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (pos < header.size) {
                    val toCopy = minOf(len, header.size - pos)
                    System.arraycopy(header, pos, b, off, toCopy)
                    pos += toCopy
                    return toCopy
                }
                throw IOException("Simulated stream disconnect")
            }
        }
        val interruptedRes = manager.copyFromStream(interruptedStream, "image/png")
        assertTrue(interruptedRes.isFailure)
        assertEquals(PhotoImageStage.ACCESS_FAILED, (interruptedRes.exceptionOrNull() as PhotoImageException).stage)

        // Zero leftover .part or final files
        assertTrue(cacheDir.listFiles().orEmpty().isEmpty())
    }

    @Test
    fun cacheManager_protectsInUseFileFromConcurrentDeleteAndSweepsOrphansSafely() = runTest {
        val cacheDir = tempFolder.newFolder("photo_concurrency")
        val manager = ProductPhotoCacheManager(cacheDir)

        val bytesA = createBitmapBytes(24, 24, Bitmap.CompressFormat.PNG)
        val entryA = manager.copyFromStream(ByteArrayInputStream(bytesA), "image/png").getOrThrow()

        // Acquire active reader (simulates active analysis job)
        val acquired = manager.acquireReader(entryA.fileName).getOrThrow()
        assertTrue(manager.isFileInUse(entryA.fileName))

        // Concurrent replacement schedules delete of entryA
        manager.scheduleDelete(entryA.fileName)
        assertTrue("Active file MUST NOT be deleted while analysis reads it", acquired.file.exists())

        // Sweep orphans must also leave active file untouched while deleting stale .part
        val orphanPart = File(cacheDir, "photo_stale123.part").apply { writeText("half") }
        val orphanOld = File(cacheDir, "photo_old456.jpg").apply { writeBytes(bytesA) }
        manager.sweepOrphans(keepFileName = null)
        assertFalse(orphanPart.exists())
        assertFalse(orphanOld.exists())
        assertTrue("In-use file must survive sweepOrphans", acquired.file.exists())

        // Once reader finishes, deferred delete completes automatically
        manager.releaseReader(entryA.fileName)
        assertFalse(manager.isFileInUse(entryA.fileName))
        assertFalse("File should be removed once last reader releases", entryA.file.exists())
    }

    @Test
    fun cacheManager_handlesEvictedFilesAndBlocksPathTraversal() = runTest {
        val cacheDir = tempFolder.newFolder("photo_evict")
        val manager = ProductPhotoCacheManager(cacheDir)

        val bytes = createBitmapBytes(16, 16, Bitmap.CompressFormat.JPEG)
        val entry = manager.copyFromStream(ByteArrayInputStream(bytes), "image/jpeg").getOrThrow()
        assertNotNull(manager.resolveIfAvailable(entry.fileName))

        // Simulate OS evicting cache file
        assertTrue(entry.file.delete())
        assertNull(manager.resolveIfAvailable(entry.fileName))
        val missingRes = manager.acquireReader(entry.fileName)
        assertTrue(missingRes.isFailure)
        assertEquals(PhotoImageStage.CACHE_UNAVAILABLE, (missingRes.exceptionOrNull() as PhotoImageException).stage)

        // Block path traversal
        assertNull(manager.resolveIfAvailable("../photo_secret.jpg"))
        assertNull(manager.resolveIfAvailable("photo_a/../../secret.jpg"))
    }

    @Test
    fun imageLoader_downscalesLargeImageAndClassifiesCorruptOrMissingFiles() = runTest {
        val largeSample = ImageBitmapLoader.computeSampleSize(rawWidth = 4032, rawHeight = 3024)
        assertTrue("Expected power-of-2 sampleSize >= 4 for 4032x3024", largeSample >= 4)
        assertTrue(max(4032 / largeSample, 3024 / largeSample) <= 1024)

        val missing = File(tempFolder.root, "does_not_exist.jpg")
        val missingRes = ImageBitmapLoader.loadScaledBitmapFromFile(missing)
        assertEquals(PhotoImageStage.CACHE_UNAVAILABLE, (missingRes.exceptionOrNull() as PhotoImageException).stage)

        val badHeader = File(tempFolder.root, "not_image.txt").apply { writeText("hello world") }
        val badHeaderRes = ImageBitmapLoader.loadScaledBitmapFromFile(badHeader)
        assertEquals(PhotoImageStage.UNSUPPORTED_FORMAT, (badHeaderRes.exceptionOrNull() as PhotoImageException).stage)

        // Real JPEG magic header followed by garbage bytes -> DECODE_FAILED
        val corruptJpeg = File(tempFolder.root, "corrupt.jpg").apply {
            writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x01, 0x02))
        }
        val corruptRes = ImageBitmapLoader.loadScaledBitmapFromFile(corruptJpeg)
        assertEquals(PhotoImageStage.DECODE_FAILED, (corruptRes.exceptionOrNull() as PhotoImageException).stage)
    }

    @Test
    fun studioStrings_photoStageErrorsAreLocalizedAndLeakFreeAcrossAllLocales() {
        AppLocale.entries.forEach { locale ->
            val s = studioStringsFor(locale)
            val errors = listOf(
                s.errPhotoCacheUnavailable,
                s.errPhotoAccessFailed,
                s.errPhotoUnsupportedFormat,
                s.errPhotoDecodeFailed,
                s.errPhotoConversionFailed,
                s.errPhotoResponseFailed
            )
            assertEquals("Expected distinct messages per failure stage in $locale", 6, errors.toSet().size)
            errors.forEach { msg ->
                assertTrue("Blank photo error in $locale", msg.isNotBlank())
                assertFalse(
                    "Technical leak in [$locale]: $msg",
                    UserFacingErrorMapper.containsTechnicalLeak(msg)
                )
                assertFalse("Should not mention Gemini in [$locale]: $msg", msg.contains("gemini", ignoreCase = true))
            }
            assertTrue(s.removePhotoLabel.isNotBlank())
        }
    }
}
