package com.knmusic.bypass

import com.knmusic.bypass.core.common.DnsResolver
import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.core.network.NetworkModule
import com.knmusic.bypass.resolver.api.PluginRegistry
import com.knmusic.bypass.resolver.api.ResolverConfig
import com.knmusic.bypass.resolver.api.ResolverContext
import com.knmusic.bypass.resolver.api.ResolverPlugin
import com.knmusic.bypass.resolver.engine.ResolverOrchestrator
import com.knmusic.bypass.resolver.generic.GenericHttpResolver
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class ResolverOrchestratorTest {

    private lateinit var server: MockWebServer
    private val fakeDns = DnsResolver { listOf(InetAddress.getByName("93.184.216.34")) }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `returns invalid url for bad input`() = runBlocking {
        val orchestrator = ResolverOrchestrator(PluginRegistry(), GenericHttpResolver(NetworkModule.createClient(), SsrfGuard(fakeDns)))
        val result = orchestrator.resolve("http://[invalid", ResolverConfig())
        assertEquals(ResolveStatus.INVALID_URL, result.status)
    }

    @Test
    fun `resolves via generic when no plugin matches`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/final"))
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setHeader("Content-Type", "text/html")
                .setBody("<html><body>ok</body></html>")
        )
        val orchestrator = ResolverOrchestrator(PluginRegistry(), GenericHttpResolver(NetworkModule.createClient(), SsrfGuard(fakeDns)))
        val result = orchestrator.resolve(server.url("/start").toString(), ResolverConfig())
        assertEquals(ResolveStatus.SUCCESS, result.status)
        assertEquals(server.url("/final").toString(), result.resolvedUrl)
    }

    @Test
    fun `selects plugin by domain`() = runBlocking {
        val plugin = object : ResolverPlugin {
            override val id: String = "test-plugin"
            override val name: String = "Test Plugin"
            override val supportedDomains: Set<String> = setOf("localhost")
            override val version: Int = 1
            override suspend fun canHandle(url: HttpUrl): Boolean = true
            override suspend fun resolve(context: ResolverContext): ResolverResult =
                ResolverResult(
                    originalUrl = context.originalUrl.toString(),
                    resolvedUrl = "https://dest.example.com/file.zip",
                    status = ResolveStatus.SUCCESS,
                    method = ResolveMethod.WEBSITE_PLUGIN,
                    redirectChain = emptyList(),
                    durationMs = 1
                )
        }
        val registry = PluginRegistry().apply { register(plugin) }
        val orchestrator = ResolverOrchestrator(registry, GenericHttpResolver(NetworkModule.createClient(), SsrfGuard(fakeDns)))
        val result = orchestrator.resolve(server.url("/start").toString(), ResolverConfig())
        assertEquals(ResolveStatus.SUCCESS, result.status)
        assertEquals(ResolveMethod.WEBSITE_PLUGIN, result.method)
        assertEquals("https://dest.example.com/file.zip", result.resolvedUrl)
    }
}
