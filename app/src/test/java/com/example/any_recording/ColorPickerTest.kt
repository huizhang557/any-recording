package com.example.any_recording

import com.example.any_recording.ui.home.committedCustomColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorPickerTest {
    @Test fun validHexCommitsNormalized() { assertEquals("#FFAABBCC", committedCustomColor(" #ffaabbcc ")) }
    @Test fun invalidHexDoesNotCommit() { assertNull(committedCustomColor("#12")) }
}
