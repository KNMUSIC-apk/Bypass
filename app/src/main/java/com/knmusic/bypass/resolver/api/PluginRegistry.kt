package com.knmusic.bypass.resolver.api

import com.knmusic.bypass.resolver.detector.DomainDetector
import okhttp3.HttpUrl

/**
 * Đăng ký và lựa chọn plugin theo domain + canHandle.
 * Ngăn trùng id để tránh xung đột plugin.
 */
class PluginRegistry {

    private val plugins = mutableListOf<ResolverPlugin>()

    fun register(plugin: ResolverPlugin) {
        require(plugins.none { it.id == plugin.id }) { "Duplicate plugin id: ${plugin.id}" }
        plugins += plugin
    }

    fun all(): List<ResolverPlugin> = plugins.toList()

    fun findByDomain(url: HttpUrl): ResolverPlugin? =
        plugins
            .filter { DomainDetector.findMatchingDomain(url, it.supportedDomains) != null }
            .maxByOrNull { it.priority }

    suspend fun findBest(url: HttpUrl): ResolverPlugin? {
        val candidates = plugins
            .filter { DomainDetector.findMatchingDomain(url, it.supportedDomains) != null }
            .sortedByDescending { it.priority }
        for (plugin in candidates) {
            if (plugin.canHandle(url)) return plugin
        }
        return null
    }
}
