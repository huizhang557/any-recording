package com.example.any_recording

import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextSpan
import com.example.any_recording.data.replaceRichTextRange
import org.junit.Assert.assertEquals
import org.junit.Test

class RichTextEditingTest {
    @Test fun insertionBeforeSpan_shiftsRange() {
        val result = replaceRichTextRange(RichTextBlock("hello", spans = listOf(RichTextSpan(1, 4, bold = true))), 0, 0, "X")
        assertEquals("Xhello", result.text); assertEquals(2..4, result.spans.single().start..result.spans.single().end - 1)
    }

    @Test fun deletionInsideSpan_shrinksRange() {
        val result = replaceRichTextRange(RichTextBlock("abcdef", spans = listOf(RichTextSpan(1, 5, italic = true))), 2, 4, "")
        assertEquals("abef", result.text); assertEquals(RichTextSpan(1, 3, italic = true), result.spans.single())
    }

    @Test fun replacementAcrossSpan_preservesSurvivingStyle() {
        val result = replaceRichTextRange(RichTextBlock("abcdef", spans = listOf(RichTextSpan(1, 5, underline = true))), 2, 4, "XYZ")
        assertEquals("abXYZef", result.text); assertEquals(RichTextSpan(1, 6, underline = true), result.spans.single())
    }

    @Test fun deletingWholeSpan_removesIt() {
        val result = replaceRichTextRange(RichTextBlock("abcdef", spans = listOf(RichTextSpan(2, 4, bold = true))), 1, 5, "")
        assertEquals("af", result.text); assertEquals(emptyList<RichTextSpan>(), result.spans)
    }
}
