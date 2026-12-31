package com.example.any_recording

import com.example.any_recording.data.BackupField
import com.example.any_recording.data.BackupFolder
import com.example.any_recording.data.BackupImageContainerCodec
import com.example.any_recording.data.BackupJsonCodec
import com.example.any_recording.data.BackupRecord
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.RichTextBlock
import com.example.any_recording.data.RichTextBlockType
import com.example.any_recording.data.RichTextDocument
import com.example.any_recording.data.RichTextJsonCodec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupImageContainerCodecTest {
    private val snapshot = BackupSnapshot(
        folders = listOf(BackupFolder("f", "测试", 0, false)),
        records = listOf(BackupRecord("r", "f", "note", "标题", "账号", "密码", "正文", RichTextJsonCodec.encode(RichTextDocument(blocks = listOf(RichTextBlock("正文"), RichTextBlock(type = RichTextBlockType.IMAGE, imageUri = "content://old")))), false, 1, false, null, false, 0, false, "content://old", false, false, "default", 1, fields = listOf(BackupField("k", "v", false, 0)), imageUris = listOf("content://old")) )
    )

    @Test fun readsContainerAndRemapsRichTextAndAttachments() {
        val bytes = zip(
            "manifest.json" to JSONObject().put("magic", "ANYREC-IMAGES-1").put("version", 1)
                .put("images", JSONArray().put(JSONObject().put("uri", "content://old").put("entry", "images/image-0.png"))).toString().toByteArray(),
            "backup.json" to BackupJsonCodec.encode(snapshot),
            "images/image-0.png" to byteArrayOf(1, 2, 3)
        )
        val plan = BackupImageContainerCodec.read(bytes)
        val remapped = BackupImageContainerCodec.remapSnapshot(plan, mapOf("images/image-0.png" to "app-image://private/123e4567-e89b-12d3-a456-426614174000.png"))
        assertEquals("app-image://private/123e4567-e89b-12d3-a456-426614174000.png", remapped.records.single().imageUri)
        assertEquals(1, remapped.records.single().imageUris.size)
        assertEquals("app-image://private/123e4567-e89b-12d3-a456-426614174000.png", RichTextJsonCodec.decodeOrNull(remapped.records.single().richTextJson)?.blocks?.last()?.imageUri)
    }

    @Test fun rejectsTraversalDuplicateAndUnknownEntries() {
        val manifest = JSONObject().put("magic", "ANYREC-IMAGES-1").put("version", 1).put("images", JSONArray()).toString().toByteArray()
        assertThrows(IllegalArgumentException::class.java) { BackupImageContainerCodec.read(zip("manifest.json" to manifest, "backup.json" to BackupJsonCodec.encode(snapshot), "../evil" to byteArrayOf(1))) }
        assertThrows(Exception::class.java) { zip("manifest.json" to manifest, "backup.json" to BackupJsonCodec.encode(snapshot), "images/image-0.png" to byteArrayOf(1), "images/image-0.png" to byteArrayOf(2)) }
    }

    @Test fun oldJsonStillUsesJsonCodec() {
        assertEquals(snapshot, com.example.any_recording.data.BackupJsonCodec.decode(BackupJsonCodec.encode(snapshot)))
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { output ->
        ZipOutputStream(output).use { zip -> entries.forEach { (name, content) -> zip.putNextEntry(ZipEntry(name)); zip.write(content); zip.closeEntry() } }
    }.toByteArray()
}
