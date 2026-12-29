package com.example.any_recording

import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextHistory
import com.example.any_recording.data.RichTextInterchangeCodec
import com.example.any_recording.data.RichTextJsonCodec
import com.example.any_recording.data.RichTextSearch
import com.example.any_recording.data.RichTextSpan
import com.example.any_recording.data.RichTextSpanEditor
import com.example.any_recording.data.SpanProperty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextEnhancementsTest {
    @Test fun oldJsonAndNewBlocks_areCompatible() {
        val old = "{\"version\":1,\"blocks\":[{\"text\":\"old\",\"type\":\"PARAGRAPH\",\"alignment\":\"START\",\"spans\":[]}]}"
        assertEquals("old", RichTextJsonCodec.decodeOrNull(old)?.plainText())
        val source = RichTextDocument(blocks = listOf(RichTextBlock("quote", RichTextBlockType.QUOTE), RichTextBlock("a | b", RichTextBlockType.TABLE)))
        assertEquals(source.normalized(), RichTextJsonCodec.decodeOrNull(RichTextJsonCodec.encode(source)))
    }

    @Test fun partialToggleAndClear_preserveUnselectedSpanParts() {
        val original = RichTextBlock("abcdef", spans = listOf(RichTextSpan(0, 6, bold = true, italic = true)))
        val toggled = RichTextSpanEditor.toggle(original, 2, 4, SpanProperty.BOLD)
        assertTrue(toggled.spans.any { it.start == 0 && it.end == 2 && it.bold })
        assertTrue(toggled.spans.any { it.start == 2 && it.end == 4 && !it.bold && it.italic })
        val cleared = RichTextSpanEditor.clear(toggled, 2, 4)
        assertTrue(cleared.spans.any { it.start == 0 && it.end == 2 && it.bold })
        assertFalse(cleared.spans.any { it.start == 2 && it.end == 4 })
    }

    @Test fun historyUndoRedo_isBoundedAndRestoresDocuments() {
        var history = RichTextHistory(RichTextDocument.fromPlainText("0"))
        repeat(55) { history = history.record(RichTextDocument.fromPlainText("$it")) }
        assertEquals(50, history.undo.size)
        val beforeUndo = history.current; history = history.undo()
        assertTrue(history.canRedo); assertFalse(history.current == beforeUndo)
        assertEquals(beforeUndo, history.redo().current)
    }

    @Test fun searchReplace_preservesExistingStyles() {
        val source = RichTextDocument(blocks = listOf(RichTextBlock("hello hello", spans = listOf(RichTextSpan(0, 5, bold = true)))) )
        val replaced = RichTextSearch.replace(source, RichTextSearch.find(source, "hello").first(), "hi")
        assertEquals("hi hello", replaced.blocks.single().text)
        assertEquals(RichTextSpan(0, 2, bold = true), replaced.blocks.single().spans.single())
    }

    @Test fun markdownHtmlAndUnsafeHtml_areLocalAndSafe() {
        val source = RichTextDocument(blocks = listOf(RichTextBlock("Title", RichTextBlockType.TITLE), RichTextBlock("quoted", RichTextBlockType.QUOTE), RichTextBlock("x | y", RichTextBlockType.TABLE)))
        assertEquals(source.plainText(), RichTextInterchangeCodec.fromMarkdown(RichTextInterchangeCodec.toMarkdown(source)).plainText())
        val html = RichTextInterchangeCodec.toHtml(source)
        assertFalse(html.contains("<script"))
        val imported = RichTextInterchangeCodec.fromHtml("<script>alert(1)</script><p>safe</p><a href='javascript:bad'>bad</a>")
        assertEquals("safe", imported.plainText())
    }
}
