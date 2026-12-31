package com.knmusic.bypass.resolver.api

import com.knmusic.bypass.core.models.AnalysisStep
import com.knmusic.bypass.core.models.ResolverResult
import okhttp3.HttpUrl

/** Cấu hình giới hạn cho một lần phân tích. */
data class ResolverConfig(
    val connectTimeoutSec: Long = 8,
    val readTimeoutSec: Long = 10,
    val totalTimeoutSec: Long = 30,
    val maxRedirects: Int = 10,
    val maxBodyBytes: Int = 2 * 1024 * 1024
)

/** Ngữ cảnh truyền cho plugin trong một lần phân tích. */
class ResolverContext(
    val originalUrl: HttpUrl,
    val config: ResolverConfig,
    val onStep: (AnalysisStep) -> Unit = {}
)

/**
 * Interface plugin resolver. Mỗi website có thể có một plugin độc lập.
 * Plugin chỉ được tạo khi đã khảo sát luồng chuyển hướng công khai và có test.
 */
interface ResolverPlugin {
    val id: String
    val name: String
    val supportedDomains: Set<String>
    val version: Int

    /** Ưu tiên cao hơn khi nhiều plugin cùng khớp domain. */
    val priority: Int
        get() = 0

    suspend fun canHandle(url: HttpUrl): Boolean

    suspend fun resolve(context: ResolverContext): ResolverResult
}
