package com.knmusic.bypass.core.common

import okhttp3.HttpUrl
import java.net.InetAddress

/** Trừu tượng hóa DNS để có thể kiểm thử mà không cần mạng thật. */
fun interface DnsResolver {
    fun resolve(host: String): List<InetAddress>
}

object SystemDnsResolver : DnsResolver {
    override fun resolve(host: String): List<InetAddress> =
        try {
            InetAddress.getAllByName(host).toList()
        } catch (e: Exception) {
            emptyList()
        }
}

/**
 * Chặn SSRF: chặn localhost, IP riêng/link-local, metadata endpoint,
 * URL chứa userinfo, scheme không phải http/https.
 *
 * Lưu ý giới hạn: kiểm tra DNS được thực hiện ngay trước request (best-effort
 * chống DNS rebinding). Chống rebinding hoàn toàn cần kết nối trực tiếp tới IP
 * đã kiểm tra, điều này nằm ngoài phạm vi OkHttp mặc định.
 */
class SsrfGuard(private val dns: DnsResolver = SystemDnsResolver) {

    fun isAllowed(url: HttpUrl): Boolean {
        if (url.scheme != "http" && url.scheme != "https") return false
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return false
        val host = url.host.lowercase()
        if (host.isEmpty()) return false
        if (host == "localhost" || host.endsWith(".localhost")) return false
        if (host.endsWith(".local") || host.endsWith(".internal")) return false
        if (host == "metadata.google.internal" || host == "metadata.google" || host == "instance-data") return false

        if (isIpLiteral(host)) {
            val addr = parseLiteral(host) ?: return false
            return !isPrivateOrReserved(addr)
        }
        val addresses = dns.resolve(host)
        if (addresses.isEmpty()) return false // không phân giải được -> fail closed
        return addresses.none { isPrivateOrReserved(it) }
    }

    private fun isIpLiteral(host: String): Boolean {
        if (host.contains(':')) return true // IPv6 (HttpUrl đã bỏ dấu [])
        return host.matches(Regex("""^\d{1,3}(\.\d{1,3}){3}$"""))
    }

    private fun parseLiteral(host: String): InetAddress? =
        try {
            InetAddress.getByName(host)
        } catch (e: Exception) {
            null
        }

    fun isPrivateOrReserved(addr: InetAddress): Boolean {
        if (addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress) return true
        if (addr.isAnyLocalAddress) return true
        val bytes = addr.address
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0) return true // 0.0.0.0/8
            if (b0 == 100 && b1 in 64..127) return true // CGNAT 100.64.0.0/10
            if (b0 == 192 && b1 == 0 && (bytes[2].toInt() and 0xFF) == 0) return true // 192.0.0.0/24
            if (b0 == 198 && b1 in 18..19) return true // benchmarking 198.18.0.0/15
            if (b0 >= 240) return true // reserved / broadcast
        } else if (bytes.size == 16) {
            // IPv4-mapped IPv6 (::ffff:a.b.c.d)
            val isMapped = bytes.slice(0 until 10).all { it == 0.toByte() } &&
                bytes[10] == 0xFF.toByte() && bytes[11] == 0xFF.toByte()
            if (isMapped) {
                val v4 = bytes.slice(12 until 16).toByteArray()
                return isPrivateOrReserved(InetAddress.getByAddress(v4))
            }
            val b0 = bytes[0].toInt() and 0xFF
            if ((b0 and 0xFE) == 0xFC) return true // unique local fc00::/7
            if (b0 == 0xFF) return true // multicast
        }
        return false
    }
}
