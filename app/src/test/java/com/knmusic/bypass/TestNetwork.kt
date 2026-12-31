package com.knmusic.bypass

import com.knmusic.bypass.core.common.DnsResolver
import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.network.NetworkModule
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockWebServer
import java.net.InetAddress

/**
 * Fixture network cho JUnit + MockWebServer:
 * - SsrfGuard nhận DNS giả trả IP public để giả lập domain công khai.
 * - OkHttp DNS trỏ mọi hostname về 127.0.0.1 để kết nối tới MockWebServer.
 * - Hostname giả `bypass-test.example.com` tránh bị rule chặn localhost của SsrfGuard.
 */
object TestNetwork {
    const val HOST = "bypass-test.example.com"

    val guardDns = DnsResolver { listOf(InetAddress.getByName("93.184.216.34")) }
    val ssrfGuard = SsrfGuard(guardDns)

    fun client(): OkHttpClient = NetworkModule.createClient().newBuilder()
        .dns(object : okhttp3.Dns {
            override fun lookup(hostname: String): List<InetAddress> =
                listOf(InetAddress.getByName("127.0.0.1"))
        })
        .build()

    fun url(server: MockWebServer, path: String): String =
        server.url(path).newBuilder().host(HOST).build().toString()

    fun replaceHost(url: HttpUrl): HttpUrl = url.newBuilder().host(HOST).build()
}
