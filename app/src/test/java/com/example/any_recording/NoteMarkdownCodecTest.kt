package com.example.any_recording

import com.example.any_recording.data.NoteMarkdownCodec
import com.example.any_recording.data.Record
import com.example.any_recording.data.RecordField
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteMarkdownCodecTest {
    @Test fun emptyNote_containsTitleAndBasicMetadata() {
        val markdown = NoteMarkdownCodec.encode(Record(title = "标题", type = "note"), emptyList(), emptyList())
        assertTrue(markdown.startsWith("# 标题"))
        assertTrue(markdown.contains("- 类型：note"))
    }

    @Test fun images_areRepresentedByPlaceholdersWithoutUri() {
        val markdown = NoteMarkdownCodec.encode(Record(title = "图片便签"), emptyList(), listOf("content://private/secret", "file:///private/photo.jpg"))
        assertTrue(markdown.contains("[图片 1：图片文件未包含在本次文本分享中]"))
        assertTrue(markdown.contains("[图片 2：图片文件未包含在本次文本分享中]"))
        assertFalse(markdown.contains("content://"))
        assertFalse(markdown.contains("file:///"))
    }

    @Test fun markdownZipReferencesUseRelativePathsWithoutUris() {
        val markdown = NoteMarkdownCodec.encode(Record(title = "图片便签"), emptyList(), listOf("app-image://private/abc.png"), imageReferences = listOf("images/image-1.png"))
        assertTrue(markdown.contains("![图片 1](images/image-1.png)"))
        assertFalse(markdown.contains("app-image://"))
        assertFalse(markdown.contains("content://"))
        assertFalse(markdown.contains("file://"))
    }
    @Test fun markdownEscapesTitleBodyAndCustomFields() {
        val record = Record(title = "# 标题 *", note = "正文 [链接] _强调_")
        val fields = listOf(RecordField(recordId = 0, fieldKey = "字段*", fieldValue = "值 [x]"))
        val markdown = NoteMarkdownCodec.encode(record, fields, emptyList())
        assertTrue(markdown.contains("\\# 标题 \\*"))
        assertTrue(markdown.contains("正文 \\[链接\\] \\_强调\\_"))
        assertTrue(markdown.contains("字段\\*"))
    }
}
