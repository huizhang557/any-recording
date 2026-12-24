package com.example.any_recording

import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextJsonCodec
import com.example.any_recording.data.RichTextSpan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RichTextDocumentTest {
    @Test
    fun codec_roundTripsSupportedFormatting() {
        val source = RichTextDocument(blocks = listOf(
            RichTextBlock("Heading", RichTextBlockType.TITLE),
            RichTextBlock("Secure link", spans = listOf(RichTextSpan(0, 6, bold = true, italic = true, underline = true, color = "#6750A4", link = "https://example.com")))
        ))

        val restored = RichTextJsonCodec.decodeOrNull(RichTextJsonCodec.encode(source))

        assertNotNull(restored)
        assertEquals(source.normalized(), restored)
    }

    @Test
    fun invalidLinkAndColor_areDroppedDuringNormalization() {
        val document = RichTextDocument(blocks = listOf(RichTextBlock("Unsafe", spans = listOf(RichTextSpan(0, 6, color = "red", link = "javascript:alert(1)")))))

        val span = document.normalized().blocks.single().spans.singleOrNull()

        assertNull(span)
    }

    @Test
    fun legacyPlainText_becomesParagraphsWhenRichDocumentMissing() {
        val restored = RichTextJsonCodec.decodeOrPlainText(null, "first\nsecond")

        assertEquals("first\nsecond", restored.plainText())
        assertEquals(listOf(RichTextBlockType.PARAGRAPH, RichTextBlockType.PARAGRAPH), restored.blocks.map { it.type })
    }

    @Test
    fun unsupportedDocumentVersion_isNotRead() {
        assertNull(RichTextJsonCodec.decodeOrNull("{\"version\":99,\"blocks\":[]}"))
        assertFalse(RichTextJsonCodec.decodeOrPlainText("not json", "fallback").blocks.isEmpty())
    }
}
