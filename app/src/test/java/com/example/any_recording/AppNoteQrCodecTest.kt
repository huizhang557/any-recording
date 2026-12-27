package com.example.any_recording

import com.example.any_recording.data.AppNoteQrCodec
import com.example.any_recording.data.AppNoteQrField
import com.example.any_recording.data.AppNoteQrPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPOutputStream

class AppNoteQrCodecTest {
    private val payload = AppNoteQrPayload(
        title = "银行卡", note = "仅用于测试的虚构内容", richTextJson = "{\"v\":1}", folderName = "私密",
        fields = listOf(AppNoteQrField("测试账号", "0000", true)), dueAt = 1_800_000_000_000L,
        reminderEnabled = true, reminderOffsetDays = 3, reminderCompleted = false, isTodo = true,
        todoCompleted = false, favorite = true, pinned = true, backgroundColorId = "purple", createdAt = 100L,
        locked = true, passwordSalt = "salt", passwordVerifier = "verifier"
    )

    @Test fun roundTrip_preservesSensitiveAndLockFields() {
        assertEquals(payload, AppNoteQrCodec.decode(AppNoteQrCodec.encode(payload)))
    }

    @Test fun importMapping_createsNewIdentityAndDropsImages() {
        val first = AppNoteQrCodec.toNewRecord(payload, 7L, 200L)
        val second = AppNoteQrCodec.toNewRecord(payload, 7L, 200L)
        assertNotEquals(first.exportId, second.exportId); assertEquals(null, first.imageUri); assertEquals(true, first.locked)
    }

    @Test fun invalidMagicAndVersion_areRejected() {
        assertFails { AppNoteQrCodec.decode("OTHER") }
        val invalidVersion = encodeRaw("{\"m\":\"AN\",\"v\":99}")
        assertFails { AppNoteQrCodec.decode(invalidVersion) }
    }

    @Test fun oversizedField_isRejected() = assertFails {
        AppNoteQrCodec.encode(payload.copy(fields = listOf(AppNoteQrField("k", "x".repeat(50_001), true))))
    }

    @Test fun zipBomb_isRejected() {
        val encoded = AppNoteQrCodec.MAGIC + Base64.getUrlEncoder().withoutPadding().encodeToString(gzip("x".repeat(AppNoteQrCodec.MAX_DECOMPRESSED_BYTES + 1)))
        assertFails { AppNoteQrCodec.decode(encoded) }
    }

    private fun encodeRaw(json: String) = AppNoteQrCodec.MAGIC + Base64.getUrlEncoder().withoutPadding().encodeToString(gzip(json))
    private fun gzip(text: String) = ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(text.toByteArray()) } }.toByteArray()
    private fun assertFails(block: () -> Unit) { try { block(); fail("Expected failure") } catch (_: IllegalArgumentException) {} }
}
