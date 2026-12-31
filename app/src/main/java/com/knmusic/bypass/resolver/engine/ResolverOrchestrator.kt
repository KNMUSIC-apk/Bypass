package com.knmusic.bypass.resolver.engine

import com.knmusic.bypass.core.common.UrlNormalizer
import com.knmusic.bypass.core.models.AnalysisStep
import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.resolver.api.PluginRegistry
import com.knmusic.bypass.resolver.api.ResolverConfig
import com.knmusic.bypass.resolver.api.ResolverContext
import com.knmusic.bypass.resolver.generic.GenericHttpResolver
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Trung tâm điều phối: chuẩn hóa URL, chọn plugin, áp dụng timeout tổng,
 * giới hạn concurrent, fallback về generic khi plugin lỗi.
 */
class ResolverOrchestrator(
    private val registry: PluginRegistry,
    private val genericResolver: GenericHttpResolver,
    maxConcurrent: Int = 2
) {
    @Volatile
    private var semaphore = Semaphore(maxConcurrent.coerceAtLeast(1))

    fun setMaxConcurrent(limit: Int) {
        semaphore = Semaphore(limit.coerceIn(1, 4))
    }

    suspend fun resolve(
        rawUrl: String,
        config: ResolverConfig,
        onStep: (AnalysisStep) -> Unit = {}
    ): ResolverResult {
        val start = System.currentTimeMillis()
        val normalized = UrlNormalizer.normalize(rawUrl)
        if (normalized == null) {
            onStep(AnalysisStep.Finished(ResolveStatus.INVALID_URL))
            return ResolverResult(
                originalUrl = rawUrl.trim(),
                resolvedUrl = null,
                status = ResolveStatus.INVALID_URL,
                method = ResolveMethod.NONE,
                redirectChain = emptyList(),
                durationMs = System.currentTimeMillis() - start,
                message = "URL không hợp lệ. Hãy nhập URL bắt đầu bằng http:// hoặc https://"
            )
        }
        onStep(AnalysisStep.Normalized(normalized.toString()))

        semaphore.acquire()
        try {
            return withTimeoutOrNull(config.totalTimeoutSec * 1000L) {
                val plugin = registry.findBest(normalized)
                onStep(AnalysisStep.DomainDetected(plugin?.supportedDomains?.firstOrNull() ?: normalized.host))
                val context = ResolverContext(normalized, config, onStep)
                val result = if (plugin != null) {
                    onStep(AnalysisStep.PluginSelected(plugin.name))
                    try {
                        plugin.resolve(context)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Plugin lỗi -> fallback generic, không để cả lần phân tích thất bại
                        genericResolver.resolve(context)
                    }
                } else {
                    genericResolver.resolve(context)
                }
                onStep(AnalysisStep.Finished(result.status))
                result
            } ?: ResolverResult(
                originalUrl = normalized.toString(),
                resolvedUrl = null,
                status = ResolveStatus.TIMEOUT,
                method = ResolveMethod.NONE,
                redirectChain = emptyList(),
                durationMs = System.currentTimeMillis() - start,
                message = "Hết thời gian phân tích (${config.totalTimeoutSec}s)"
            )
        } finally {
            semaphore.release()
        }
    }
}
