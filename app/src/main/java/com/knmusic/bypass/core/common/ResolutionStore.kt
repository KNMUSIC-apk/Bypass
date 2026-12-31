package com.knmusic.bypass.core.common

import com.knmusic.bypass.core.models.ResolverResult
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Nơi lưu kết quả phân tích gần nhất và URL từ Share/View Intent
 * để các màn hình navigation đọc chung mà không cần serialize object qua nav args.
 */
object ResolutionStore {
    val lastResult = MutableStateFlow<ResolverResult?>(null)
    val pendingUrl = MutableStateFlow<String?>(null)
    val lastSavedId = MutableStateFlow<Long?>(null)
}
