package com.example.any_recording

import com.example.any_recording.ui.home.browserUrlState
import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserStateTest {
    @Test fun pageUrlWinsWhenHttp() { assertEquals("https://example.com/a", browserUrlState("https://example.com/a", "https://example.com")) }
    @Test fun invalidPageUrlUsesFallback() { assertEquals("https://example.com", browserUrlState("file:///tmp/a", "https://example.com")) }
}
