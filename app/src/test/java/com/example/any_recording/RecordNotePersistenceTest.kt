package com.example.any_recording

import com.example.any_recording.data.Record
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextImages
import com.example.any_recording.data.RichTextJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class RecordNotePersistenceTest {
    @Test
    fun plainTextRoundTrip_keepsNoteAndRichTextContent() {
        val document = RichTextDocument.fromPlainText("第一行\n第二行")
        val record = Record(note = document.plainText(), richTextJson = RichTextJsonCodec.encode(document))
        val restored = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)

        assertEquals(document.plainText(), record.note)
        assertEquals(document.plainText(), restored.plainText())
        assertNotNull(record.richTextJson)
    }

    @Test
    fun imageRecordWithTextRoundTrip_keepsTextAndAttachment() {
        val document = RichTextDocument(blocks = listOf(RichTextBlock("带图片的正文")))
        val imageUri = "content://example/image-1"
        val normalized = RichTextImages.reconcileWithAttachments(document, listOf(imageUri))
        val record = Record(
            note = normalized.plainText(),
            richTextJson = RichTextJsonCodec.encode(normalized),
            imageUri = imageUri,
        )
        val restored = RichTextJsonCodec.decodeOrPlainText(record.richTextJson, record.note)

        assertEquals("带图片的正文", record.note)
        assertEquals("带图片的正文", restored.plainText())
        assertEquals(listOf(imageUri), RichTextImages.merge(restored, listOf(record.imageUri.orEmpty())))
    }

    @Test
    fun saveNormalization_usesDocumentPlainTextAndEncodedDocument() {
        val source = RichTextDocument(blocks = listOf(
            RichTextBlock("正文", RichTextBlockType.PARAGRAPH),
            RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "content://example/image-2"),
        ))
        val normalizedDocument = RichTextImages.reconcileWithAttachments(source, listOf("content://example/image-2"))
        val normalizedRecord = Record(
            note = normalizedDocument.plainText(),
            richTextJson = RichTextJsonCodec.encode(normalizedDocument),
            imageUri = "content://example/image-2",
        )

        assertEquals("正文", normalizedRecord.note)
        assertEquals("正文", RichTextJsonCodec.decodeOrPlainText(normalizedRecord.richTextJson, "").plainText())
        assertEquals(listOf("content://example/image-2"), RichTextImages.blockUris(
            RichTextJsonCodec.decodeOrPlainText(normalizedRecord.richTextJson, normalizedRecord.note),
        ))
    }
}
