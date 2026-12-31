package com.knmusic.bypass.core.common

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Chuẩn hóa URL do người dùng nhập.
 *
 * - Bổ sung scheme https:// khi thiếu.
 * - Host được viết thường, IDN chuyển sang Punycode, cổng mặc định bị loại (nhờ OkHttp).
 * - Trả về null khi URL không hợp lệ.
 */
object UrlNormalizer {

    fun normalize(raw: String): HttpUrl? {
        var input = raw.trim()
        if (input.isEmpty()) return null
        if (input.any { it.isWhitespace() }) {
            // Clipboard có thể chứa nhiều dòng; lấy token đầu tiên trông giống URL.
            input = input.split(Regex("\\s+")).firstOrNull { it.contains('.') } ?: return null
        }
        val withScheme = when {
            input.startsWith("http://", ignoreCase = true) ||
                input.startsWith("https://", ignoreCase = true) -> input
            input.startsWith("//") -> "https:$input"
            else -> "https://$input"
        }
        return withScheme.toHttpUrlOrNull()
    }

    fun normalizeToString(raw: String): String? = normalize(raw)?.toString()
}
