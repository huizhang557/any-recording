package com.example.any_recording.data

/** Applies one text replacement and transforms all span ranges around the edited selection. */
fun replaceRichTextRange(
    block: RichTextBlock,
    selectionStart: Int,
    selectionEnd: Int,
    replacement: String
): RichTextBlock {
    val start = minOf(selectionStart, selectionEnd).coerceIn(0, block.text.length)
    val end = maxOf(selectionStart, selectionEnd).coerceIn(start, block.text.length)
    val updatedText = block.text.replaceRange(start, end, replacement)
    val insertedEnd = start + replacement.length
    val delta = replacement.length - (end - start)
    val updatedSpans = block.spans.mapNotNull { span ->
        when {
            span.end <= start -> span
            span.start >= end -> span.copy(start = span.start + delta, end = span.end + delta)
            else -> {
                val newStart = minOf(span.start, start)
                val newEnd = when {
                    span.end > end -> span.end + delta
                    replacement.isNotEmpty() -> insertedEnd
                    else -> start
                }
                span.copy(start = newStart, end = newEnd).normalizedFor(updatedText)
            }
        }
    }
    return block.copy(text = updatedText, spans = updatedSpans.sortedBy { it.start }).normalized()
}

/** Derives a single replacement from Compose's old/new text values. */
fun applyRichTextValueChange(block: RichTextBlock, oldText: String, newText: String): RichTextBlock {
    if (oldText == newText) return block
    val prefix = oldText.commonPrefixWith(newText).length
    val oldSuffixLimit = oldText.length - prefix
    val newSuffixLimit = newText.length - prefix
    var suffix = 0
    while (suffix < oldSuffixLimit && suffix < newSuffixLimit &&
        oldText[oldText.lastIndex - suffix] == newText[newText.lastIndex - suffix]
    ) suffix++
    return replaceRichTextRange(
        block = block,
        selectionStart = prefix,
        selectionEnd = oldText.length - suffix,
        replacement = newText.substring(prefix, newText.length - suffix)
    )
}
