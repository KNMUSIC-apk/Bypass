package com.knmusic.bypass

import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.resolver.api.PluginRegistry
import com.knmusic.bypass.resolver.api.ResolverContext
import com.knmusic.bypass.resolver.api.ResolverPlugin
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PluginRegistryTest {

    private fun fakePlugin(id: String, domains: Set<String>, priority: Int = 0): ResolverPlugin =
        object : ResolverPlugin {
            override val id: String = id
            override val name: String = id
            override val supportedDomains: Set<String> = domains
            override val version: Int = 1
            override val priority: Int = priority
            override suspend fun canHandle(url: HttpUrl): Boolean = true
            override suspend fun resolve(context: ResolverContext): ResolverResult =
                ResolverResult(
                    originalUrl = context.originalUrl.toString(),
                    resolvedUrl = "https://dest.example.com/",
                    status = ResolveStatus.SUCCESS,
                    method = ResolveMethod.WEBSITE_PLUGIN,
                    redirectChain = emptyList(),
                    durationMs = 1
                )
        }

    @Test
    fun `finds plugin by domain`() = runBlocking {
        val registry = PluginRegistry()
        registry.register(fakePlugin("a", setOf("example.com")))
        assertEquals("a", registry.findBest("https://example.com/x".toHttpUrl())?.id)
        assertEquals("a", registry.findBest("https://sub.example.com/x".toHttpUrl())?.id)
    }

    @Test
    fun `returns null when no plugin matches`() = runBlocking {
        val registry = PluginRegistry()
        registry.register(fakePlugin("a", setOf("example.com")))
        assertNull(registry.findBest("https://other.com/x".toHttpUrl()))
    }

    @Test
    fun `prefers higher priority plugin`() = runBlocking {
        val registry = PluginRegistry()
        registry.register(fakePlugin("low", setOf("example.com"), priority = 1))
        registry.register(fakePlugin("high", setOf("example.com"), priority = 10))
        assertEquals("high", registry.findBest("https://example.com/".toHttpUrl())?.id)
    }

    @Test
    fun `rejects duplicate plugin id`() {
        val registry = PluginRegistry()
        registry.register(fakePlugin("dup", setOf("a.com")))
        assertThrows(IllegalArgumentException::class.java) {
            registry.register(fakePlugin("dup", setOf("b.com")))
        }
    }
}
