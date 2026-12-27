package com.example.any_recording

import androidx.compose.ui.graphics.Color
import com.example.any_recording.ui.theme.applyEyeComfort
import org.junit.Assert.assertEquals
import org.junit.Test

class EyeComfortColorTest {
    @Test
    fun strengthZero_keepsOriginalColor() {
        val original = Color(0xFF123456)

        assertEquals(original, applyEyeComfort(original, enabled = true, strength = 0f))
    }

    @Test
    fun strengthOne_returnsWarmBaseline() {
        val original = Color(0xFF123456)

        assertEquals(Color(0xFFFFF3D6), applyEyeComfort(original, enabled = true, strength = 1f))
    }
}
