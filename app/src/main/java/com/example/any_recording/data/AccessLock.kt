package com.example.any_recording.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** UI access lock only; database content remains plaintext and is not encrypted. */
object AccessLock {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_SIZE = 16
    fun salt(): String = ByteArray(SALT_SIZE).also { SecureRandom().nextBytes(it) }.toHex()
    fun verifier(password: CharArray, saltHex: String): String {
        require(password.isNotEmpty())
        val salt = saltHex.hexBytes()
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_BITS)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.toHex() } finally { spec.clearPassword() }
    }
    fun matches(password: CharArray, saltHex: String, expected: String): Boolean =
        MessageDigest.isEqual(verifier(password, saltHex).hexBytes(), expected.hexBytes())
    private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
    private fun String.hexBytes(): ByteArray {
        require(length % 2 == 0) { "invalid hex" }
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}

class SessionUnlocks {
    private val recordIds = mutableSetOf<Long>()
    private val folderIds = mutableSetOf<Long>()
    fun unlockRecord(id: Long) { recordIds += id }
    fun unlockFolder(id: Long) { folderIds += id }
    fun isRecordUnlocked(id: Long) = id in recordIds
    fun isFolderUnlocked(id: Long) = id in folderIds
}
