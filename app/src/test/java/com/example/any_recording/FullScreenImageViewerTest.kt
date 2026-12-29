package com.example.any_recording

import com.example.any_recording.ui.home.FULL_SCREEN_IMAGE_DOUBLE_TAP_SCALE
import com.example.any_recording.ui.home.FULL_SCREEN_IMAGE_MAX_SCALE
import com.example.any_recording.ui.home.detailViewerImageUris
import com.example.any_recording.ui.home.initialViewerPage
import com.example.any_recording.ui.home.limitedViewerOffset
import com.example.any_recording.ui.home.limitedViewerScale
import com.example.any_recording.ui.home.nextViewerScale
import org.junit.Assert.assertEquals
import org.junit.Test

class FullScreenImageViewerTest {
    @Test
    fun imageCollection_keepsLocalUrisInFirstSeenOrderAndCapsAtNine() {
        val embedded = listOf(" content://images/one ", "file://images/two", "https://not-local")
        val attachments = listOf("file://images/two", "content://images/three") +
            (4..12).map { "content://images/$it" }

        val uris = detailViewerImageUris(embedded, attachments)

        assertEquals(9, uris.size)
        assertEquals("content://images/one", uris.first())
        assertEquals("file://images/two", uris[1])
        assertEquals("content://images/9", uris.last())
    }

    @Test
    fun initialPage_usesClickedImageAndFallsBackToFirstImage() {
        val uris = listOf("content://one", "file://two", "content://three")

        assertEquals(1, initialViewerPage(uris, "file://two"))
        assertEquals(0, initialViewerPage(uris, "content://missing"))
    }

    @Test
    fun zoomHelpers_limitScalePanAndToggleDoubleTapScale() {
        assertEquals(1f, limitedViewerScale(0.2f), 0f)
        assertEquals(FULL_SCREEN_IMAGE_MAX_SCALE, limitedViewerScale(9f), 0f)
        assertEquals(FULL_SCREEN_IMAGE_DOUBLE_TAP_SCALE, nextViewerScale(1f), 0f)
        assertEquals(1f, nextViewerScale(FULL_SCREEN_IMAGE_DOUBLE_TAP_SCALE), 0f)
        assertEquals(100f, limitedViewerOffset(500f, 3f, 100f), 0f)
        assertEquals(-100f, limitedViewerOffset(-500f, 3f, 100f), 0f)
        assertEquals(0f, limitedViewerOffset(10f, 1f, 100f), 0f)
    }
}
