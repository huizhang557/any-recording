package com.example.any_recording

import com.example.any_recording.data.AccessLock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessLockTest {
    @Test fun verifierDoesNotStorePasswordAndMatchesOnlyCorrectPassword() {
        val salt = AccessLock.salt()
        val verifier = AccessLock.verifier("密码123".toCharArray(), salt)
        assertNotEquals("密码123", verifier)
        assertTrue(AccessLock.matches("密码123".toCharArray(), salt, verifier))
        assertFalse(AccessLock.matches("错误".toCharArray(), salt, verifier))
    }
}
