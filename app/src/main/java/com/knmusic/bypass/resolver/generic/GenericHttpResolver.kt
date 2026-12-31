package com.knmusic.bypass.resolver.generic

import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.models.AnalysisStep
import com.knmusic.bypass.core.models.CandidateUrl
import com.knmusic.bypass.core.models.RedirectEntry
import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.core.network.NetworkModule
import com.knmusic.bypass.resolver.api.ResolverContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.SocketTimeoutException

/** CookieJar chỉ lưu trong RAM theo phạm vi một lần phân tích (không chia sẻ giữa các lần). */
class SessionCookieJar : CookieJar {
    private val store = mutableMapOf<String, List<Cookie>>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isNotEmpty()) store[url.host] = cookies
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> = store[url.host] ?: emptyList()
}

/**
 * Resolver nền tảng không phụ thuộc website cụ thể:
 * theo dõi từng redirect 301/302/303/307/308, meta refresh, phân tích HTML,
 * phát hiện vòng lặp, giới hạn body, kiểm tra SSRF trước mỗi request.
 */
class GenericHttpResolver(
    private val client: OkHttpClient,
    private val ssrfGuard: SsrfGuard = SsrfGuard()
) {

    suspend fun resolve(context: ResolverContext): ResolverResult =
        withContext<ResolverResult>(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val config = context.config
        // Cookie chỉ sống trong phạm vi một lần phân tích, không chia sẻ giữa các lần.
        val sessionClient = client.newBuilder().cookieJar(SessionCookieJar()).build()
        val chain = mutableListOf<RedirectEntry>()
        val warnings = mutableListOf<String>()
        var current: HttpUrl = context.originalUrl
        val visited = mutableSetOf(current.toString())
        var lastMethod = ResolveMethod.NONE
        var hops = 0

        fun result(
            status: ResolveStatus,
            method: ResolveMethod,
            resolved: String? = null,
            candidates: List<CandidateUrl> = emptyList(),
            confidence: Float? = null,
            message: String? = null
        ) = ResolverResult(
            originalUrl = context.originalUrl.toString(),
            resolvedUrl = resolved,
            status = status,
            method = method,
            redirectChain = chain.toList(),
            candidates = candidates,
            confidence = confidence,
            durationMs = System.currentTimeMillis() - start,
            message = message,
            warnings = warnings.toList()
        )

        while (true) {
            // Vòng lặp luôn trả về từ bên trong; dòng sau giúp compiler biết lambda trả về ResolverResult.
            if (!ssrfGuard.isAllowed(current)) {
                return@withContext result(
                    ResolveStatus.BLOCKED, lastMethod,
                    message = "URL bị chặn bởi chính sách bảo mật (địa chỉ nội bộ hoặc không hợp lệ): ${current.host}"
                )
            }

            context.onStep(AnalysisStep.HttpRequest(current.toString()))
            val request = Request.Builder()
                .url(current)
                .header("User-Agent", NetworkModule.USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "vi-VN,vi;q=0.9,en;q=0.8")
                .get()
                .build()

            val call = sessionClient.newCall(request)
            currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
            val response: Response = try {
                call.execute()
            } catch (e: CancellationException) {
                call.cancel()
                throw e
            } catch (e: SocketTimeoutException) {
                return@withContext result(
                    ResolveStatus.TIMEOUT, lastMethod,
                    message = "Hết thời gian chờ khi kết nối tới ${current.host}"
                )
            } catch (e: IOException) {
                val msg = e.message.orEmpty()
                val isTimeout = e is SocketTimeoutException ||
                    msg.contains("timeout", ignoreCase = true) ||
                    msg.contains("timed out", ignoreCase = true)
                return@withContext result(
                    if (isTimeout) ResolveStatus.TIMEOUT else ResolveStatus.NETWORK_ERROR,
                    lastMethod,
                    message = "Lỗi mạng khi kết nối tới ${current.host}: ${e.message}"
                )
            }

            response.use { resp ->
                val code = resp.code
                val location = resp.header("Location")
                chain += RedirectEntry(current.toString(), code)
                context.onStep(AnalysisStep.RedirectHop(current.toString(), code))

                if (code in REDIRECT_CODES && location != null) {
                    if (hops >= config.maxRedirects) {
                        return@withContext result(
                            ResolveStatus.ERROR, lastMethod,
                            message = "Vượt quá số lần redirect tối đa (${config.maxRedirects})"
                        )
                    }
                    val next = current.resolve(location)
                        ?: return@withContext result(
                            ResolveStatus.ERROR, lastMethod,
                            message = "Header Location không hợp lệ: $location"
                        )
                    if (current.scheme == "https" && next.scheme == "http") {
                        warnings += "Redirect từ HTTPS xuống HTTP tới ${next.host}"
                    }
                    if (next.toString() in visited) {
                        return@withContext result(
                            ResolveStatus.ERROR, lastMethod,
                            message = "Phát hiện vòng lặp redirect tại ${next.host}"
                        )
                    }
                    visited += next.toString()
                    current = next
                    hops++
                    lastMethod = ResolveMethod.HTTP_REDIRECT
                    return@use
                }

                if (code == 401) {
                    return@withContext result(
                        ResolveStatus.AUTH_REQUIRED, lastMethod,
                        message = "Trang yêu cầu xác thực (HTTP 401)"
                    )
                }
                if (code == 403 || code == 429) {
                    val body = try {
                        readBodyLimited(resp, config.maxBodyBytes, warnings)
                    } catch (e: SocketTimeoutException) {
                        return@withContext result(
                            ResolveStatus.TIMEOUT, lastMethod,
                            message = "Hết thời gian chờ khi đọc nội dung từ ${current.host}"
                        )
                    }
                    val lower = body?.lowercase() ?: ""
                    val captcha = CAPTCHA_KEYWORDS.any { it in lower }
                    return@withContext result(
                        if (captcha) ResolveStatus.CAPTCHA_REQUIRED else ResolveStatus.BLOCKED,
                        lastMethod,
                        message = if (captcha) {
                            "Trang yêu cầu xác minh/CAPTCHA (HTTP $code). Hãy xử lý thủ công."
                        } else {
                            "Truy cập bị chặn (HTTP $code)"
                        }
                    )
                }
                if (code !in 200..299) {
                    return@withContext result(
                        ResolveStatus.ERROR, lastMethod,
                        message = "HTTP $code tại ${current.host}"
                    )
                }

                val contentType = resp.header("Content-Type") ?: ""
                val bodyText = try {
                    readBodyLimited(resp, config.maxBodyBytes, warnings)
                } catch (e: SocketTimeoutException) {
                    return@withContext result(
                        ResolveStatus.TIMEOUT, lastMethod,
                        message = "Hết thời gian chờ khi đọc nội dung từ ${current.host}"
                    )
                }
                if (bodyText == null || !isHtml(contentType, bodyText)) {
                    if (current != context.originalUrl) {
                        context.onStep(AnalysisStep.DestinationValidated(current.toString()))
                        return@withContext result(
                            ResolveStatus.SUCCESS,
                            if (lastMethod == ResolveMethod.NONE) ResolveMethod.HTTP_REDIRECT else lastMethod,
                            resolved = current.toString(),
                            confidence = 1.0f,
                            message = "Đã tới URL đích qua redirect"
                        )
                    }
                    return@withContext result(
                        ResolveStatus.NEEDS_USER_ACTION, lastMethod,
                        message = "Trang không phải HTML và không có redirect tự động"
                    )
                }

                val analysis = HtmlAnalyzer.analyze(bodyText, current)
                context.onStep(AnalysisStep.HtmlAnalyzed(current.toString()))

                val refresh = analysis.metaRefreshUrl?.toHttpUrlOrNull()
                if (refresh != null && refresh != current && refresh.toString() !in visited) {
                    if (hops >= config.maxRedirects) {
                        return@withContext result(
                            ResolveStatus.ERROR, lastMethod,
                            message = "Vượt quá số lần redirect tối đa (${config.maxRedirects})"
                        )
                    }
                    context.onStep(AnalysisStep.MetaRefreshFound(refresh.toString()))
                    visited += refresh.toString()
                    current = refresh
                    hops++
                    lastMethod = ResolveMethod.META_REFRESH
                    return@use
                }

                if (current != context.originalUrl) {
                    context.onStep(AnalysisStep.DestinationValidated(current.toString()))
                    return@withContext result(
                        ResolveStatus.SUCCESS, lastMethod,
                        resolved = current.toString(),
                        confidence = if (lastMethod == ResolveMethod.META_REFRESH) 0.9f else 1.0f,
                        message = "Đã tới URL đích"
                    )
                }

                val candidates = CandidateExtractor.extract(analysis, current, context.originalUrl)
                if (candidates.isNotEmpty()) {
                    return@withContext result(
                        ResolveStatus.NEEDS_USER_ACTION, ResolveMethod.HTML_ANALYSIS,
                        candidates = candidates,
                        message = "Không có redirect tự động. Tìm thấy ${candidates.size} URL ứng viên trong HTML."
                    )
                }
                return@withContext result(
                    ResolveStatus.UNSUPPORTED, ResolveMethod.HTML_ANALYSIS,
                    message = "Không tìm thấy URL đích trong redirect hay HTML của trang."
                )
            }
        }
        error("Resolution loop must return a result")
    }

    private fun readBodyLimited(resp: Response, maxBytes: Int, warnings: MutableList<String>): String? {
        val body = resp.body ?: return null
        return try {
            val source = body.source()
            val limit = maxBytes.toLong() + 1
            source.request(limit)
            val toRead = minOf(source.buffer.size, limit)
            val text = source.readUtf8(toRead)
            if (text.length > maxBytes) {
                warnings += "Nội dung HTML vượt quá giới hạn ${maxBytes / 1024} KB, đã cắt ngắn để phân tích"
                text.substring(0, maxBytes)
            } else {
                text
            }
        } catch (e: SocketTimeoutException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun isHtml(contentType: String, body: String): Boolean {
        if (contentType.contains("text/html", ignoreCase = true)) return true
        return body.trimStart().startsWith("<", ignoreCase = true)
    }

    companion object {
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val CAPTCHA_KEYWORDS = listOf(
            "captcha", "cloudflare", "verify you are human", "are you a robot",
            "attention required", "checking your browser"
        )
    }
}
