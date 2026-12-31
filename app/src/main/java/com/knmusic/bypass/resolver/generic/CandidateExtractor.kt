package com.knmusic.bypass.resolver.generic

import com.knmusic.bypass.core.models.CandidateUrl
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Trích xuất URL ứng viên từ HTML với quy tắc phân loại và độ tin cậy rõ ràng.
 * Không coi mọi URL trong HTML là URL đích: asset tĩnh bị loại, canonical/og:url
 * chỉ được tính là ứng viên mức thấp, link chứa gợi ý download được ưu tiên.
 */
object CandidateExtractor {

    private val assetExtensions = setOf(
        ".css", ".js", ".png", ".jpg", ".jpeg", ".gif", ".svg", ".ico",
        ".woff", ".woff2", ".ttf", ".map", ".eot"
    )

    private val downloadHints = listOf(
        "download", "file", "get-link", "getlink", "continue", "proceed",
        "redirect", "go/", "out/", "link"
    )

    fun extract(
        analysis: HtmlAnalysis,
        pageUrl: HttpUrl,
        originalUrl: HttpUrl
    ): List<CandidateUrl> {
        val out = mutableListOf<CandidateUrl>()

        analysis.canonicalUrl?.let { raw ->
            raw.toHttpUrlOrNull()?.let { u ->
                if (u != pageUrl && u != originalUrl) {
                    out += CandidateUrl(u.toString(), "canonical", 0.5f, "Canonical URL")
                }
            }
        }
        analysis.ogUrl?.let { raw ->
            raw.toHttpUrlOrNull()?.let { u ->
                if (u != pageUrl && u != originalUrl) {
                    out += CandidateUrl(u.toString(), "og:url", 0.5f, "Open Graph URL")
                }
            }
        }

        for (link in analysis.links) {
            val u = link.toHttpUrlOrNull() ?: continue
            if (u == pageUrl || u == originalUrl) continue
            if (u.scheme != "http" && u.scheme != "https") continue
            val path = u.encodedPath.lowercase()
            if (assetExtensions.any { path.endsWith(it) }) continue
            var score = 0.3f
            val lower = u.toString().lowercase()
            if (downloadHints.any { it in lower }) score += 0.25f
            if (u.host != pageUrl.host) score += 0.1f
            out += CandidateUrl(u.toString(), "html-link", score.coerceAtMost(0.85f))
        }

        return out.sortedByDescending { it.confidence }.distinctBy { it.url }.take(20)
    }
}
