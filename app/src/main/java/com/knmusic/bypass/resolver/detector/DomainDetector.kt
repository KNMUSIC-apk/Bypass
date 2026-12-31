package com.knmusic.bypass.resolver.detector

import okhttp3.HttpUrl

/**
 * Nhận diện domain chính xác: khớp chính xác hoặc subdomain hợp lệ.
 * Không nhận nhầm domain gần giống (vd: fakelink4m.net, link4m.net.evil.com).
 *
 * Host từ HttpUrl đã là Punycode ASCII nên so sánh trực tiếp là an toàn cho IDN.
 */
object DomainDetector {

    fun matchesDomain(host: String, domain: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        val d = domain.lowercase().trimEnd('.')
        if (h.isEmpty() || d.isEmpty()) return false
        return h == d || h.endsWith(".$d")
    }

    fun findMatchingDomain(url: HttpUrl, domains: Set<String>): String? =
        domains.firstOrNull { matchesDomain(url.host, it) }
}
