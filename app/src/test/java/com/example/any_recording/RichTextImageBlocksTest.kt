package com.example.any_recording

import com.example.any_recording.data.AppNoteQrCodec
import com.example.any_recording.data.AppNoteQrPayload
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextImages
import com.example.any_recording.data.RichTextJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextImageBlocksTest {
    @Test fun imageBlockCodec_keepsOldJsonCompatibleAndRoundTripsSafeUri() {
        val old = "{\"version\":1,\"blocks\":[{\"text\":\"old\",\"type\":\"PARAGRAPH\",\"alignment\":\"START\",\"spans\":[]}]}"
        assertEquals("old", RichTextJsonCodec.decodeOrNull(old)?.plainText())
        val source = RichTextDocument(blocks = listOf(RichTextBlock("before"), RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "content://images/1")))
        assertEquals(source.normalized(), RichTextJsonCodec.decodeOrNull(RichTextJsonCodec.encode(source)))
    }

    @Test fun illegalImageUris_areRemovedDuringNormalization() {
        val document = RichTextDocument(blocks = listOf(RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "https://host/image"), RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "javascript:bad")))
        assertTrue(RichTextImages.blockUris(document).isEmpty())
    }

    @Test fun mergeAndLegacyMigration_deduplicateAndAppendInOrder() {
        val document = RichTextDocument(blocks = listOf(RichTextBlock("text"), RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "content://one")))
        assertEquals(listOf("content://one", "file://two"), RichTextImages.merge(document, listOf("content://one", "file://two", "https://bad")))
        assertEquals(listOf("content://one", "file://two"), RichTextImages.blockUris(RichTextImages.appendLegacyAttachments(document, listOf("file://two"))))
    }

    @Test fun qrSanitizer_removesImageBlocks() {
        val document = RichTextDocument(blocks = listOf(RichTextBlock("text"), RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "content://private")))
        val payload = AppNoteQrPayload(title = "t", note = "text", richTextJson = RichTextJsonCodec.encode(document), folderName = null, fields = emptyList(), dueAt = null, reminderEnabled = false, reminderOffsetDays = 0, reminderCompleted = false, isTodo = false, todoCompleted = false, favorite = false, pinned = false, backgroundColorId = "default", createdAt = 1, locked = false, passwordSalt = null, passwordVerifier = null)
        val decoded = AppNoteQrCodec.decode(AppNoteQrCodec.encode(payload))
        assertFalse(RichTextJsonCodec.decodeOrNull(decoded.richTextJson)?.blocks?.any { it.type == RichTextBlockType.IMAGE } == true)
    }

    @Test fun backupAuthority_replacesEmbeddedUrisWithAttachmentUris() {
        val document = RichTextDocument(blocks = listOf(RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "content://stale")))
        assertEquals(listOf("content://restored"), RichTextImages.blockUris(RichTextImages.reconcileWithAttachments(document, listOf("content://restored"))))
    }
}
