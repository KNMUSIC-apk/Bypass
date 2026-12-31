package com.knmusic.bypass.resolver.plugins.link4m

import com.knmusic.bypass.core.common.SsrfGuard
import com.knmusic.bypass.core.models.AnalysisStep
import com.knmusic.bypass.core.models.CandidateUrl
import com.knmusic.bypass.core.models.RedirectEntry
import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.core.network.NetworkModule
import com.knmusic.bypass.resolver.api.ResolverContext
import com.knmusic.bypass.resolver.api.ResolverPlugin
import com.knmusic.bypass.resolver.generic.HtmlAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Adapter cho link4m.net.
 *
 * Trạng thái hỗ trợ: best-effort dựa trên luồng chuyển hướng công khai.
 * Plugin theo dõi redirect HTTP, meta refresh và trích xuất link download
 * theo selector đặc thù (download-btn / btn-download / #download).
 * Nếu trang yêu cầu CAPTCHA/xác minh, plugin trả CAPTCHA_REQUIRED hoặc
 * NEEDS_USER_ACTION để người dùng xử lý thủ công qua WebView — không tự
 * vượt xác minh, không giả lập thành công.
 */
class Link4MResolver(
    private val client: OkHttpClient,
    private val ssrfGuard: SsrfGuard = SsrfGuard()
) : ResolverPlugin {

    override val id: String = "link4m"
    override val name: String = "Link4M"
    override val supportedDomains: Set<String> = setOf("link4m.net")
    override val version: Int = 1
    override val priority: Int = 10

    override suspend fun canHandle(url: HttpUrl): Boolean = true

    override suspend fun resolve(context: ResolverContext): ResolverResult =
        withContext<ResolverResult>(Dispatchers.IO) {
            val start = System.currentTimeMillis()
            val chain = mutableListOf<RedirectEntry>()
            var current: HttpUrl = context.originalUrl
            val visited = mutableSetOf(current.toString())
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
                message = message
            )

            while (true) {
                if (!ssrfGuard.isAllowed(current)) {
                    return@withContext result(
                        ResolveStatus.BLOCKED, ResolveMethod.WEBSITE_PLUGIN,
                        message = "URL bị chặn bởi chính sách bảo mật: ${current.host}"
                    )
                }
                context.onStep(AnalysisStep.HttpRequest(current.toString()))
                val request = Request.Builder()
                    .url(current)
                    .header("User-Agent", NetworkModule.USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                    .get()
                    .build()
                val call = client.newCall(request)
                currentCoroutineContext()[Job]?.invokeOnCompletion { call.cancel() }
                val response = try {
                    call.execute()
                } catch (e: CancellationException) {
                    call.cancel()
                    throw e
                } catch (e: java.net.SocketTimeoutException) {
                    return@withContext result(
                        ResolveStatus.TIMEOUT, ResolveMethod.WEBSITE_PLUGIN,
                        message = "Hết thời gian chờ khi kết nối tới ${current.host}"
                    )
                } catch (e: Exception) {
                    return@withContext result(
                        ResolveStatus.NETWORK_ERROR, ResolveMethod.WEBSITE_PLUGIN,
                        message = "Lỗi mạng khi kết nối tới ${current.host}: ${e.message}"
                    )
                }
                response.use { resp ->
                    val code = resp.code
                    val location = resp.header("Location")
                    chain += RedirectEntry(current.toString(), code)
                    context.onStep(AnalysisStep.RedirectHop(current.toString(), code))

                    if (code in REDIRECT_CODES && location != null) {
                        if (hops >= context.config.maxRedirects) {
                            return@withContext result(
                                ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                                message = "Vượt quá số lần redirect tối đa"
                            )
                        }
                        val next = current.resolve(location)
                            ?: return@withContext result(
                                ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                                message = "Header Location không hợp lệ"
                            )
                        if (next.toString() in visited) {
                            return@withContext result(
                                ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                                message = "Phát hiện vòng lặp redirect"
                            )
                        }
                        visited += next.toString()
                        current = next
                        hops++
                        return@use
                    }
                    if (code == 401) {
                        return@withContext result(
                            ResolveStatus.AUTH_REQUIRED, ResolveMethod.WEBSITE_PLUGIN,
                            message = "Trang yêu cầu xác thực (HTTP 401)"
                        )
                    }
                    if (code !in 200..299) {
                        return@withContext result(
                            ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                            message = "HTTP $code tại ${current.host}"
                        )
                    }

                    val html = try {
                        val source = resp.body?.source() ?: return@withContext result(
                            ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                            message = "Không đọc được nội dung trang"
                        )
                        val limit = context.config.maxBodyBytes.toLong() + 1
                        source.request(limit)
                        source.readUtf8(minOf(source.buffer.size, limit))
                    } catch (e: Exception) {
                        null
                    } ?: return@withContext result(
                        ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                        message = "Không đọc được nội dung trang"
                    )
                    context.onStep(AnalysisStep.HtmlAnalyzed(current.toString()))

                    val lower = html.lowercase()
                    if (CAPTCHA_KEYWORDS.any { it in lower }) {
                        return@withContext result(
                            ResolveStatus.CAPTCHA_REQUIRED, ResolveMethod.WEBSITE_PLUGIN,
                            message = "Trang Link4M yêu cầu xác minh/CAPTCHA. Hãy xử lý thủ công qua WebView."
                        )
                    }

                    val analysis = HtmlAnalyzer.analyze(html, current)
                    val refresh = analysis.metaRefreshUrl
                    if (refresh != null && refresh != current.toString() && refresh !in visited) {
                        if (hops >= context.config.maxRedirects) {
                            return@withContext result(
                                ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                                message = "Vượt quá số lần redirect tối đa"
                            )
                        }
                        context.onStep(AnalysisStep.MetaRefreshFound(refresh))
                        visited += refresh
                        current = refresh.toHttpUrlOrNull() ?: return@withContext result(
                            ResolveStatus.ERROR, ResolveMethod.WEBSITE_PLUGIN,
                            message = "Meta refresh không hợp lệ"
                        )
                        hops++
                        return@use
                    }

                    // Link download theo selector đặc thù Link4M
                    val doc: Document = Jsoup.parse(html, current.toString())
                    val downloadLink = doc.select(
                        "a.download-btn, a.btn-download, #download a, a[href*=download]"
                    ).mapNotNull { it.attr("abs:href").takeIf { s -> s.isNotEmpty() } }
                        .firstOrNull { it != current.toString() && it != context.originalUrl.toString() }

                    if (downloadLink != null) {
                        context.onStep(AnalysisStep.DestinationValidated(downloadLink))
                        return@withContext result(
                            ResolveStatus.SUCCESS, ResolveMethod.WEBSITE_PLUGIN,
                            resolved = downloadLink,
                            confidence = 0.85f,
                            message = "Tìm thấy link download qua Link4M adapter"
                        )
                    }

                    if (current != context.originalUrl) {
                        context.onStep(AnalysisStep.DestinationValidated(current.toString()))
                        return@withContext result(
                            ResolveStatus.SUCCESS, ResolveMethod.WEBSITE_PLUGIN,
                            resolved = current.toString(),
                            confidence = 1.0f,
                            message = "Đã tới URL đích qua redirect"
                        )
                    }

                    // Không tìm thấy link download: trả ứng viên để người dùng chọn
                    val candidates = analysis.links
                        .mapNotNull { raw ->
                            val u = raw.toHttpUrlOrNull() ?: return@mapNotNull null
                            if (u == current || u == context.originalUrl) return@mapNotNull null
                            if (u.scheme != "http" && u.scheme != "https") return@mapNotNull null
                            CandidateUrl(u.toString(), "link4m-html", 0.5f)
                        }
                        .distinctBy { it.url }
                        .take(10)
                    return@withContext result(
                        ResolveStatus.NEEDS_USER_ACTION, ResolveMethod.WEBSITE_PLUGIN,
                        candidates = candidates,
                        message = "Không tìm thấy link download trực tiếp. Hãy chọn URL ứng viên hoặc dùng WebView hỗ trợ."
                    )
                }
            }
            error("Link4M resolution loop must return a result")
        }

    companion object {
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val CAPTCHA_KEYWORDS = listOf(
            "captcha", "cloudflare", "verify you are human", "are you a robot",
            "attention required", "please wait", "verifying"
        )
    }
}
