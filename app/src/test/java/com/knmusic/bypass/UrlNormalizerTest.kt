package com.knmusic.bypass

import com.knmusic.bypass.core.common.UrlNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlNormalizerTest {

    @Test
    fun `adds https scheme when missing`() {
        assertEquals("https://example.com/path", UrlNormalizer.normalizeToString("example.com/path"))
    }

    @Test
    fun `lowercases host and strips default port`() {
        assertEquals("http://example.com/A", UrlNormalizer.normalizeToString("HTTP://EXAMPLE.COM:80/A"))
    }

    @Test
    fun `keeps non-default port`() {
        assertEquals("https://example.com:8443/x", UrlNormalizer.normalizeToString("https://example.com:8443/x"))
    }

    @Test
    fun `returns null for empty input`() {
        assertNull(UrlNormalizer.normalize(""))
        assertNull(UrlNormalizer.normalize("   "))
    }

    @Test
    fun `returns null for malformed url`() {
        assertNull(UrlNormalizer.normalize("http://[invalid"))
    }

    @Test
    fun `extracts first url token from clipboard text`() {
        assertEquals(
            "https://example.com/a",
            UrlNormalizer.normalizeToString("check this https://example.com/a please")
        )
    }
}
