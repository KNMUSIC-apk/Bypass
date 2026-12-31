package com.knmusic.bypass

import com.knmusic.bypass.core.common.DnsResolver
import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.network.NetworkModule
import com.knmusic.bypass.resolver.api.ResolverConfig
import com.knmusic.bypass.resolver.api.ResolverContext
import com.knmusic.bypass.resolver.plugins.link4m.Link4MResolver
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class Link4MResolverTest {

    private lateinit var server: MockWebServer
    private lateinit var resolver: Link4MResolver
    private val fakeDns = DnsResolver { listOf(InetAddress.getByName("93.184.216.34")) }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        resolver = Link4MResolver(TestNetwork.client(), TestNetwork.ssrfGuard)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun context(url: String) = ResolverContext(url.toHttpUrl(), ResolverConfig())

    @Test
    fun `finds download link via link4m selector`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody(
                    """<html><body><a class="download-btn" href="https://cdn.example.com/file.zip">Download</a></body></html>"""
                )
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/go/abc")))
        assertEquals(ResolveStatus.SUCCESS, result.status)
        assertEquals(ResolveMethod.WEBSITE_PLUGIN, result.method)
        assertEquals("https://cdn.example.com/file.zip", result.resolvedUrl)
    }

    @Test
    fun `returns captcha required on verification page`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>Please wait, verifying your browser... captcha</body></html>")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/go/abc")))
        assertEquals(ResolveStatus.CAPTCHA_REQUIRED, result.status)
    }

    @Test
    fun `follows meta refresh to destination`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("""<html><head><meta http-equiv="refresh" content="0; url=/final"></head></html>""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("""<html><body><a class="download-btn" href="https://cdn.example.com/f.zip">D</a></body></html>""")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/go/abc")))
        assertEquals(ResolveStatus.SUCCESS, result.status)
        assertEquals("https://cdn.example.com/f.zip", result.resolvedUrl)
    }
}
