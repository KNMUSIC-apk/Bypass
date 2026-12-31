package com.knmusic.bypass.core.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Cấu hình OkHttp dùng chung. Tắt automatic redirect để engine tự kiểm soát từng bước.
 */
object NetworkModule {

    const val USER_AGENT = "Bypass/1.0 (Android; Universal Link Resolver)"

    fun createClient(connectTimeoutSec: Long = 8, readTimeoutSec: Long = 10): OkHttpClient =
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
}
