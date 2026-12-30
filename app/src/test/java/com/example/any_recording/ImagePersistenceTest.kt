package com.example.any_recording

import com.example.any_recording.data.ImagePersistenceException
import com.example.any_recording.data.ImagePersistenceManager
import com.example.any_recording.data.RichTextValidator
import java.io.ByteArrayInputStream
import java.nio.file.Files
import kotlin.io.path.readBytes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagePersistenceTest {
    @Test
    fun copiesImageToPrivateFileAndRoundTripsUri() {
        val directory = Files.createTempDirectory("image-persistence-").toFile()
        val imageBytes = byteArrayOf(1, 2, 3, 4, 5)
        val uri = ImagePersistenceManager.copyInputForTest(ByteArrayInputStream(imageBytes), ".png", directory)

        assertTrue(ImagePersistenceManager.isOwnedUri(uri))
        assertTrue(RichTextValidator.isSafeImageUri(uri))
        val copiedFile = directory.listFiles()?.singleOrNull()
        assertTrue(copiedFile?.name?.endsWith(".png") == true)
        assertArrayEquals(imageBytes, copiedFile?.toPath()?.readBytes())
        ImagePersistenceManager.openInputStreamForTest(uri, directory).use { stream ->
            assertArrayEquals(imageBytes, stream?.readBytes())
        }
        assertEquals(1, directory.listFiles()?.size)
    }

    @Test
    fun copyFailureCleansTemporaryAndFinalFiles() {
        val directory = Files.createTempDirectory("image-persistence-").toFile()
        val oversized = ByteArray(ImagePersistenceManager.MAX_IMAGE_BYTES.toInt() + 1)

        val exception = try {
            ImagePersistenceManager.copyInputForTest(ByteArrayInputStream(oversized), ".png", directory)
            null
        } catch (error: ImagePersistenceException) {
            error
        }

        assertEquals("图片过大，单张图片不能超过 10MB", exception?.message)
        assertEquals(0, directory.listFiles()?.size)
    }

    @Test
    fun ownedUriRoundTripAndLegacyCompatibility() {
        val uri = "app-image://private/123e4567-e89b-12d3-a456-426614174000.jpg"
        assertTrue(ImagePersistenceManager.isOwnedUri(uri))
        assertTrue(RichTextValidator.isSafeImageUri(uri))
        assertTrue(RichTextValidator.isSafeImageUri("content://legacy/image"))
        assertTrue(RichTextValidator.isSafeImageUri("file:///legacy/image.jpg"))
    }

    @Test
    fun maliciousOwnedPathsAreRejected() {
        assertFalse(ImagePersistenceManager.isOwnedUri("app-image://private/../secret.jpg"))
        assertFalse(ImagePersistenceManager.isOwnedUri("app-image://private/%2e%2e/secret.jpg"))
        assertFalse(ImagePersistenceManager.isOwnedUri("app-image://private/not-a-uuid.jpg"))
        assertFalse(RichTextValidator.isSafeImageUri("https://example.com/image.jpg"))
        assertFalse(ImagePersistenceManager.isOwnedUri("app-image://private/.123e4567-e89b-12d3-a456-426614174000.tmp"))
    }
}
