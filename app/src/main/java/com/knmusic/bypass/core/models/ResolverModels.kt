package com.knmusic.bypass.core.models

/**
 * Trạng thái chuẩn hóa của một lần phân tích.
 */
enum class ResolveStatus {
    SUCCESS,
    NEEDS_USER_ACTION,
    CAPTCHA_REQUIRED,
    AUTH_REQUIRED,
    UNSUPPORTED,
    BLOCKED,
    TIMEOUT,
    NETWORK_ERROR,
    INVALID_URL,
    ERROR
}

/**
 * Phương pháp đã tạo ra kết quả.
 */
enum class ResolveMethod {
    HTTP_REDIRECT,
    HTML_ANALYSIS,
    META_REFRESH,
    JAVASCRIPT_NAVIGATION,
    WEBSITE_PLUGIN,
    USER_ASSISTED,
    NONE
}

/** Một bước trong chuỗi redirect. */
data class RedirectEntry(
    val url: String,
    val statusCode: Int? = null,
    val note: String? = null
)

/** URL ứng viên trích xuất từ HTML (chưa được xác minh là URL đích). */
data class CandidateUrl(
    val url: String,
    val source: String,
    val confidence: Float,
    val label: String? = null
)

/**
 * Kết quả chuẩn hóa của mọi resolver.
 *
 * Quy tắc: không bao giờ trả URL gốc với trạng thái SUCCESS; không tự tạo URL đích.
 */
data class ResolverResult(
    val originalUrl: String,
    val resolvedUrl: String?,
    val status: ResolveStatus,
    val method: ResolveMethod,
    val redirectChain: List<RedirectEntry>,
    val candidates: List<CandidateUrl> = emptyList(),
    val confidence: Float? = null,
    val durationMs: Long,
    val message: String? = null,
    val warnings: List<String> = emptyList()
)

/**
 * Các bước phân tích thực tế do engine phát ra, để UI hiển thị tiến trình thật.
 */
sealed interface AnalysisStep {
    data class Normalized(val url: String) : AnalysisStep
    data class DomainDetected(val domain: String) : AnalysisStep
    data class PluginSelected(val name: String) : AnalysisStep
    data class HttpRequest(val url: String) : AnalysisStep
    data class RedirectHop(val url: String, val statusCode: Int) : AnalysisStep
    data class HtmlAnalyzed(val url: String) : AnalysisStep
    data class MetaRefreshFound(val url: String) : AnalysisStep
    data class DestinationValidated(val url: String) : AnalysisStep
    data class Finished(val status: ResolveStatus) : AnalysisStep
}
