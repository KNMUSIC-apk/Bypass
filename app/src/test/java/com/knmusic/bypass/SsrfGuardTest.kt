package com.knmusic.bypass

import com.knmusic.bypass.core.common.DnsResolver
import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.common.SystemDnsResolver
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class SsrfGuardTest {

    private val guard = SsrfGuard(SystemDnsResolver)

    @Test
    fun `blocks localhost and loopback`() {
        assertFalse(guard.isAllowed("http://localhost/admin".toHttpUrl()))
        assertFalse(guard.isAllowed("http://127.0.0.1/admin".toHttpUrl()))
        assertFalse(guard.isAllowed("http://[::1]/admin".toHttpUrl()))
    }

    @Test
    fun `blocks private ipv4 ranges`() {
        assertFalse(guard.isAllowed("http://10.0.0.1/".toHttpUrl()))
        assertFalse(guard.isAllowed("http://172.16.0.5/".toHttpUrl()))
        assertFalse(guard.isAllowed("http://192.168.1.1/".toHttpUrl()))
        assertFalse(guard.isAllowed("http://169.254.169.254/latest/meta-data".toHttpUrl()))
    }

    @Test
    fun `blocks userinfo`() {
        assertFalse(guard.isAllowed("http://user:pass@example.com/".toHttpUrl()))
    }

    @Test
    fun `blocks hostname resolving to private ip`() {
        val fakeDns = DnsResolver { host ->
            if (host == "evil.example.com") listOf(InetAddress.getByName("10.1.2.3"))
            else listOf(InetAddress.getByName("93.184.216.34"))
        }
        val g = SsrfGuard(fakeDns)
        assertFalse(g.isAllowed("https://evil.example.com/".toHttpUrl()))
        assertTrue(g.isAllowed("https://good.example.com/".toHttpUrl()))
    }

    @Test
    fun `blocks unresolvable hostname fail closed`() {
        val g = SsrfGuard(DnsResolver { emptyList() })
        assertFalse(g.isAllowed("https://unknown.example.com/".toHttpUrl()))
    }
}
