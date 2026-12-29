package com.example.any_recording

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MainActivityIntentTest {
    @Test
    fun parseOpenRecordId_acceptsExpectedActionAndId() {
        assertEquals(42L, parseOpenRecordId(MainActivity.ACTION_OPEN_RECORD, 42L))
    }

    @Test
    fun parseOpenRecordId_rejectsUnexpectedOrMissingId() {
        assertNull(parseOpenRecordId("other", 42L))
        assertNull(parseOpenRecordId(MainActivity.ACTION_OPEN_RECORD, 0L))
    }
}
