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
        folders = listOf(BackupFolder("folder-1", "工作", 0, false)),
        records = listOf(BackupRecord("record-1", "folder-1", "note", "标题", "账号", "secret", "内容", null, false, 100L, false, null, false, 0, false, "content://image/1", false, false, "default", 99L, false, null, null, listOf(BackupField("key", "value", true, 0))))
    )



    @Test fun encryptedBackup_roundTripsJsonPayload() {
        val stream = ByteArrayOutputStream()
        EncryptedBackupCodec.write(stream, "encrypted-json".toByteArray(), "correct-password".toCharArray())
        val restored = EncryptedBackupCodec.read(ByteArrayInputStream(stream.toByteArray()), "correct-password".toCharArray())
        assertEquals("encrypted-json", restored.toString(Charsets.UTF_8))
    }

    @Test fun encryptedBackup_rejectsWrongPasswordAndTampering() {
        val stream = ByteArrayOutputStream()
        EncryptedBackupCodec.write(stream, "encrypted-json".toByteArray(), "correct-password".toCharArray())
        val bytes = stream.toByteArray()
        assertEquals(true, EncryptedBackupCodec.hasMagic(bytes))
        assertFails { EncryptedBackupCodec.read(ByteArrayInputStream(bytes), "wrong-password".toCharArray()) }
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertFails { EncryptedBackupCodec.read(ByteArrayInputStream(bytes), "correct-password".toCharArray()) }
    }

    private fun assertFails(block: () -> Unit) { try { block(); fail("Expected failure") } catch (_: IllegalArgumentException) { } }
}
