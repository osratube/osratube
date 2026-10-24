package com.osratube.core.util

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoUrlsTest {
    @Test
    fun testNormalizeChannelUrl() {
        assertEquals("https://www.youtube.com/@test", normalizeChannelUrl("@test"))
    }

    @Test
    fun testExtractVideoId() {
        assertEquals("dQw4w9WgXcQ", extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    }
}
