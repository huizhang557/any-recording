package com.example.any_recording

import com.example.any_recording.data.BackupField
import com.example.any_recording.data.BackupFolder
import com.example.any_recording.data.BackupJsonCodec
import com.example.any_recording.data.BackupRecord
import com.example.any_recording.data.BackupSnapshot
import com.example.any_recording.data.EncryptedBackupCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BackupCodecTest {
    private val snapshot = BackupSnapshot(
        folders = listOf(BackupFolder("folder-1", "工作", 0, false, locked = true, passwordSalt = "folder-salt", passwordVerifier = "folder-verifier")),
        records = listOf(
            BackupRecord(
                exportId = "record-1",
                folderExportId = "folder-1",
                type = "note",
                title = "标题",
                account = "账号",
                secret = "secret",
                note = "内容",
                richTextJson = null,
                favorite = false,
                updatedAt = 100L,
                pinned = false,
                dueAt = null,
                reminderEnabled = false,
                reminderOffsetDays = 0,
                reminderCompleted = false,
                imageUri = "content://image/1",
                isTodo = false,
                todoCompleted = false,
                backgroundColorId = "default",
                createdAt = 99L,
                locked = true,
                passwordSalt = "record-salt",
                passwordVerifier = "record-verifier",
                fields = listOf(BackupField("key", "value", true, 0)),
                imageUris = listOf("content://image/1", "content://image/2")
            )
        )
    )

    @Test
    fun jsonBackup_roundTripsMultipleImagesAndCountsEveryImage() {
        val restored = BackupJsonCodec.decode(BackupJsonCodec.encode(snapshot))

        assertEquals(listOf("content://image/1", "content://image/2"), restored.records.single().imageUris)
        assertEquals("content://image/1", restored.records.single().imageUri)
        assertEquals(2, restored.summary.imageUriCount)
    }

    @Test
    fun jsonBackup_roundTripsEmptyRecordTextAndLockFields() {
        val emptyTextSnapshot = snapshot.copy(
            records = listOf(snapshot.records.single().copy(title = "", account = "", secret = "", note = ""))
        )

        val restored = BackupJsonCodec.decode(BackupJsonCodec.encode(emptyTextSnapshot))

        assertEquals("", restored.records.single().title)
        assertEquals("", restored.records.single().account)
        assertEquals("", restored.records.single().secret)
        assertEquals("", restored.records.single().note)
        assertEquals(true, restored.folders.single().locked)
        assertEquals("folder-salt", restored.folders.single().passwordSalt)
        assertEquals("folder-verifier", restored.folders.single().passwordVerifier)
        assertEquals(true, restored.records.single().locked)
        assertEquals("record-salt", restored.records.single().passwordSalt)
        assertEquals("record-verifier", restored.records.single().passwordVerifier)
    }

    @Test
    fun encryptedBackup_roundTripsEmptyRecordTextAndLockFields() {
        val emptyTextSnapshot = snapshot.copy(
            records = listOf(snapshot.records.single().copy(title = "", account = "", secret = "", note = ""))
        )
        val stream = ByteArrayOutputStream()
        EncryptedBackupCodec.write(stream, BackupJsonCodec.encode(emptyTextSnapshot), "correct-password".toCharArray())

        val decrypted = EncryptedBackupCodec.read(ByteArrayInputStream(stream.toByteArray()), "correct-password".toCharArray())
        val restored = BackupJsonCodec.decode(decrypted)

        assertEquals(emptyTextSnapshot, restored)
    }

    @Test
    fun jsonBackup_readsLegacyImageUriAsSingleImage() {
        val currentJson = BackupJsonCodec.encode(snapshot).toString(Charsets.UTF_8)
        val legacyJson = currentJson.replace(
            ",\"imageUris\":[\"content://image/1\",\"content://image/2\"]",
            ""
        )

        val restored = BackupJsonCodec.decode(legacyJson.toByteArray())

        assertEquals(listOf("content://image/1"), restored.records.single().imageUris)
        assertEquals(1, restored.summary.imageUriCount)
    }

    @Test
    fun encryptedBackup_roundTripsJsonPayload() {
        val stream = ByteArrayOutputStream()
        EncryptedBackupCodec.write(stream, "encrypted-json".toByteArray(), "correct-password".toCharArray())
        val restored = EncryptedBackupCodec.read(ByteArrayInputStream(stream.toByteArray()), "correct-password".toCharArray())
        assertEquals("encrypted-json", restored.toString(Charsets.UTF_8))
    }

    @Test
    fun encryptedBackup_rejectsWrongPasswordAndTampering() {
        val stream = ByteArrayOutputStream()
        EncryptedBackupCodec.write(stream, "encrypted-json".toByteArray(), "correct-password".toCharArray())
        val bytes = stream.toByteArray()
        assertEquals(true, EncryptedBackupCodec.hasMagic(bytes))
        assertFails { EncryptedBackupCodec.read(ByteArrayInputStream(bytes), "wrong-password".toCharArray()) }
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertFails { EncryptedBackupCodec.read(ByteArrayInputStream(bytes), "correct-password".toCharArray()) }
    }

    private fun assertFails(block: () -> Unit) {
        try {
            block()
            fail("Expected failure")
        } catch (_: IllegalArgumentException) {
        }
    }
}
