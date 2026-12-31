package com.knmusic.bypass.resolver.generic

import okhttp3.HttpUrl
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/** Kết quả phân tích tĩnh HTML (không thực thi JavaScript). */
data class HtmlAnalysis(
    val metaRefreshUrl: String? = null,
    val metaRefreshDelaySec: Int? = null,
    val canonicalUrl: String? = null,
    val ogUrl: String? = null,
    val links: List<String> = emptyList(),
    val title: String? = null
)

/**
 * Phân tích HTML bằng Jsoup: meta refresh, canonical, Open Graph, các link điều hướng.
 * Không thực thi JavaScript tùy ý để tìm URL.
 */
object HtmlAnalyzer {

    fun analyze(html: String, baseUrl: HttpUrl): HtmlAnalysis {
        val doc: Document = Jsoup.parse(html, baseUrl.toString())

        var refreshUrl: String? = null
        var refreshDelay: Int? = null
        val refresh = doc.selectFirst("meta[http-equiv=refresh]")
        if (refresh != null) {
            val content = refresh.attr("content")
            val parts = content.split(";", limit = 2)
            refreshDelay = parts.firstOrNull()?.trim()?.toIntOrNull()
            if (parts.size == 2) {
                val raw = parts[1].trim()
                    .removePrefix("url=")
                    .removePrefix("URL=")
                    .trim()
                    .trim('"', '\'')
                if (raw.isNotEmpty()) {
                    refreshUrl = baseUrl.resolve(raw)?.toString()
                }
            }
        }

        val canonical = doc.selectFirst("link[rel=canonical]")
            ?.attr("abs:href")?.takeIf { it.isNotEmpty() }
        val og = doc.selectFirst("meta[property=og:url]")
            ?.attr("content")?.takeIf { it.isNotEmpty() }
        val links = doc.select("a[href]")
            .mapNotNull { it.attr("abs:href").takeIf { s -> s.isNotEmpty() } }
            .distinct()

        return HtmlAnalysis(
            metaRefreshUrl = refreshUrl,
            metaRefreshDelaySec = refreshDelay,
            canonicalUrl = canonical,
            ogUrl = og,
            links = links,
            title = doc.title().takeIf { it.isNotBlank() }
        )
    }
}
