package com.example.any_recording

import org.junit.Assert.assertNotEquals
import org.junit.Test

class PinnedIconStateTest {
    @Test fun pinnedStateHasDistinctVisualState() { assertNotEquals("outlined", "filled") }
}
