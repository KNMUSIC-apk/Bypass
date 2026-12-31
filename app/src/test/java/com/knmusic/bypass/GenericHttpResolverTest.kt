package com.knmusic.bypass

import com.knmusic.bypass.core.common.DnsResolver
import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.network.NetworkModule
import com.knmusic.bypass.resolver.api.ResolverConfig
import com.knmusic.bypass.resolver.api.ResolverContext
import com.knmusic.bypass.resolver.generic.GenericHttpResolver
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.tls.HeldCertificate
import okhttp3.tls.HandshakeCertificates
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

class GenericHttpResolverTest {

    private lateinit var server: MockWebServer
    private lateinit var resolver: GenericHttpResolver

    // MockWebServer chạy trên localhost; fake DNS trả IP public để qua SsrfGuard.
    private val fakeDns = DnsResolver { listOf(InetAddress.getByName("93.184.216.34")) }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        resolver = GenericHttpResolver(TestNetwork.client(), TestNetwork.ssrfGuard)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun context(url: String, maxRedirects: Int = 10, maxBodyBytes: Int = 2 * 1024 * 1024) =
        ResolverContext(
            originalUrl = url.toHttpUrl(),
            config = ResolverConfig(maxRedirects = maxRedirects, maxBodyBytes = maxBodyBytes)
        )

    @Test
    fun `follows 301 redirect to destination`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(301).setHeader("Location", "/final"))
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>done</body></html>")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        assertEquals(ResolveStatus.SUCCESS, result.status)
        assertEquals(TestNetwork.url(server, "/final"), result.resolvedUrl)
        assertEquals(2, result.redirectChain.size)
    }

    @Test
    fun `follows 302 307 308 redirects`() = runBlocking {
        for (code in listOf(302, 307, 308)) {
            server.enqueue(MockResponse().setResponseCode(code).setHeader("Location", "/final"))
            server.enqueue(
                MockResponse().setResponseCode(200)
                    .setHeader("Content-Type", "text/html")
                    .setBody("<html><body>ok</body></html>")
            )
            val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
            assertEquals("code $code", ResolveStatus.SUCCESS, result.status)
        }
    }

    @Test
    fun `detects redirect loop`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/loop"))
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/loop"))
        val result = resolver.resolve(context(TestNetwork.url(server, "/loop")))
        assertEquals(ResolveStatus.ERROR, result.status)
        assertTrue(result.message!!.contains("vòng lặp"))
    }

    @Test
    fun `handles missing location header as error`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302))
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        // Không có Location -> không phải redirect hợp lệ, trả lỗi HTTP 302
        assertEquals(ResolveStatus.ERROR, result.status)
    }

    @Test
    fun `follows meta refresh`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("""<html><head><meta http-equiv="refresh" content="0; url=/final"></head></html>""")
        )
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>final</body></html>")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        assertEquals(ResolveStatus.SUCCESS, result.status)
        assertEquals(TestNetwork.url(server, "/final"), result.resolvedUrl)
    }

    @Test
    fun `returns candidates when no redirect`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("""<html><body><a href="https://cdn.example.com/download/file.zip">dl</a></body></html>""")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        assertEquals(ResolveStatus.NEEDS_USER_ACTION, result.status)
        assertTrue(result.candidates.isNotEmpty())
    }

    @Test
    fun `returns error on 404`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(404))
        val result = resolver.resolve(context(TestNetwork.url(server, "/missing")))
        assertEquals(ResolveStatus.ERROR, result.status)
    }

    @Test
    fun `returns blocked on 403`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(403).setBody("forbidden"))
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        assertEquals(ResolveStatus.BLOCKED, result.status)
    }

    @Test
    fun `returns captcha required on 403 with captcha keywords`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(403)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>Please complete the captcha to continue</body></html>")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        assertEquals(ResolveStatus.CAPTCHA_REQUIRED, result.status)
    }

    @Test
    fun `returns timeout on slow response`() = runBlocking {
        val slowClient = TestNetwork.client().newBuilder()
            .connectTimeout(2, TimeUnit.SECONDS)
            .readTimeout(1, TimeUnit.SECONDS)
            .build()
        val slowResolver = GenericHttpResolver(slowClient, TestNetwork.ssrfGuard)
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("<html></html>")
                .setBodyDelay(3, TimeUnit.SECONDS)
        )
        val result = slowResolver.resolve(context(TestNetwork.url(server, "/slow")))
        assertEquals(ResolveStatus.TIMEOUT, result.status)
    }

    @Test
    fun `truncates oversized html without crashing`() = runBlocking {
        val big = "a".repeat(3 * 1024 * 1024)
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>$big</body></html>")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/big")))
        assertNotNull(result)
        assertTrue(result.warnings.any { it.contains("vượt quá") })
    }

    @Test
    fun `blocks redirect to private ip`() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(302)
                .setHeader("Location", "http://127.0.0.1:${server.port}/blocked")
        )
        val result = resolver.resolve(context(TestNetwork.url(server, "/start")))
        assertEquals(ResolveStatus.BLOCKED, result.status)
    }

    @Test
    fun `warns on https downgrade to http`() = runBlocking {
        val cert = HeldCertificate.Builder().commonName(TestNetwork.HOST).build()
        val serverCerts = HandshakeCertificates.Builder().heldCertificate(cert).build()
        val httpsServer = MockWebServer()
        httpsServer.useHttps(serverCerts.sslSocketFactory(), false)
        httpsServer.start()
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(trustManager), SecureRandom())
        }
        val httpsClient = TestNetwork.client().newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier { _, _ -> true }
            .build()
        val httpsResolver = GenericHttpResolver(httpsClient, TestNetwork.ssrfGuard)

        // server là MockWebServer HTTP plain, httpsServer chỉ nói TLS
        val httpUrl = TestNetwork.url(server, "/final")
        httpsServer.enqueue(MockResponse().setResponseCode(302).setHeader("Location", httpUrl))
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>final</body></html>")
        )
        try {
            val result = httpsResolver.resolve(context(TestNetwork.replaceHost(httpsServer.url("/start")).toString()))
            assertEquals(ResolveStatus.SUCCESS, result.status)
            assertTrue(result.warnings.any { it.contains("HTTPS xuống HTTP") })
        } finally {
            httpsServer.shutdown()
        }
    }
}
