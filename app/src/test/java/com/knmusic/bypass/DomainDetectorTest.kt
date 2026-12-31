package com.knmusic.bypass

import com.knmusic.bypass.resolver.detector.DomainDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainDetectorTest {

    @Test
    fun `matches exact domain`() {
        assertTrue(DomainDetector.matchesDomain("link4m.net", "link4m.net"))
    }

    @Test
    fun `matches subdomain`() {
        assertTrue(DomainDetector.matchesDomain("www.link4m.net", "link4m.net"))
        assertTrue(DomainDetector.matchesDomain("go.link4m.net", "link4m.net"))
    }

    @Test
    fun `rejects lookalike domains`() {
        assertFalse(DomainDetector.matchesDomain("fakelink4m.net", "link4m.net"))
        assertFalse(DomainDetector.matchesDomain("link4m.net.evil.com", "link4m.net"))
        assertFalse(DomainDetector.matchesDomain("link4mnet.com", "link4m.net"))
    }

    @Test
    fun `is case insensitive`() {
        assertTrue(DomainDetector.matchesDomain("LINK4M.NET", "link4m.net"))
    }
}
