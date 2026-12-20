package com.example.any_recording

import com.example.any_recording.data.RecordType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecordTypeTest {
    @Test
    fun stableIds_arePersistedValues() {
        assertEquals("account_password", RecordType.ACCOUNT_PASSWORD.id)
        assertEquals("bank_card", RecordType.BANK_CARD.id)
        assertEquals("note", RecordType.NOTE.id)
    }

    @Test
    fun legacyLabels_mapToStableTypes() {
        assertEquals(RecordType.SUBSCRIPTION, RecordType.fromLegacyValue("订阅/会员"))
        assertEquals(RecordType.SERVER, RecordType.fromLegacyValue("服务器"))
        assertNull(RecordType.fromLegacyValue("未知类型"))
    }

    @Test
    fun unknownIds_fallBackToNoteForSafeDisplay() {
        assertEquals(RecordType.NOTE, RecordType.fromId("removed_type"))
    }
}
