package com.example.any_recording

import com.example.any_recording.data.MarkdownZipImporter
import com.example.any_recording.data.MarkdownZipImportException
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownZipImporterTest {
    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { output -> ZipOutputStream(output).use { zip -> entries.forEach { (name, content) -> zip.putNextEntry(ZipEntry(name)); zip.write(content.toByteArray()); zip.closeEntry() } } }.toByteArray()

    @Test fun readsTitleBodyAndRelativeImage() {
        val result = MarkdownZipImporter().read(zip("note.md" to "# 标题\n\n正文 **加粗**\n![图片](images/image-1.png)", "images/image-1.png" to "png"))
        assertEquals("标题", result.title); assertTrue(result.note.contains("正文")); assertEquals(1, result.images.size); assertTrue(!result.note.contains("app-image://"))
    }

    @Test fun rejectsZipSlipUnknownDuplicateAndMissingNote() {
        listOf(zip("../evil" to "x"), zip("note.md" to "# x", "evil.txt" to "x"), zip("images/image-1.png" to "x")).forEach { bytes ->
            try { MarkdownZipImporter().read(bytes); throw AssertionError("expected rejection") } catch (_: MarkdownZipImportException) { }
        }
    }
}
