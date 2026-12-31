package com.knmusic.bypass

import com.knmusic.bypass.resolver.generic.HtmlAnalyzer
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HtmlAnalyzerTest {

    private val base = "https://example.com/page".toHttpUrl()

    @Test
    fun `extracts meta refresh`() {
        val html = """<html><head><meta http-equiv="refresh" content="3; url=https://dest.example.com/final"></head></html>"""
        val analysis = HtmlAnalyzer.analyze(html, base)
        assertEquals("https://dest.example.com/final", analysis.metaRefreshUrl)
        assertEquals(3, analysis.metaRefreshDelaySec)
    }

    @Test
    fun `extracts canonical and og url`() {
        val html = """
            <html><head>
            <link rel="canonical" href="https://example.com/canonical">
            <meta property="og:url" content="https://example.com/og">
            </head></html>
        """.trimIndent()
        val analysis = HtmlAnalyzer.analyze(html, base)
        assertEquals("https://example.com/canonical", analysis.canonicalUrl)
        assertEquals("https://example.com/og", analysis.ogUrl)
    }

    @Test
    fun `extracts absolute links`() {
        val html = """<html><body><a href="/next">n</a><a href="https://other.example.com/x">x</a></body></html>"""
        val analysis = HtmlAnalyzer.analyze(html, base)
        assertNotNull(analysis.links)
        assertEquals(2, analysis.links.size)
    }
}
