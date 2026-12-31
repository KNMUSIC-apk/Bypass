package com.knmusic.bypass.feature.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knmusic.bypass.BypassApplication
import com.knmusic.bypass.core.common.ResolutionStore
import com.knmusic.bypass.core.common.UrlNormalizer
import com.knmusic.bypass.core.models.ResolveMethod
import com.knmusic.bypass.core.models.ResolveStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ResultUiState(
    val saved: Boolean = false,
    val showChain: Boolean = false
)

class ResultViewModel : ViewModel() {

    private val container = BypassApplication.instance.container

    private val _uiState = MutableStateFlow(ResultUiState())
    val uiState: StateFlow<ResultUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(saved = ResolutionStore.lastSavedId.value != null)
    }

    fun toggleChain() {
        _uiState.value = _uiState.value.copy(showChain = !_uiState.value.showChain)
    }

    fun saveToHistory() {
        val result = ResolutionStore.lastResult.value ?: return
        viewModelScope.launch {
            val id = container.historyRepository.save(result)
            ResolutionStore.lastSavedId.value = id
            _uiState.value = _uiState.value.copy(saved = true)
        }
    }

    /** Người dùng chọn URL ứng viên hoặc URL từ WebView -> coi là kết quả hỗ trợ thủ công. */
    fun applyUserUrl(url: String) {
        val current = ResolutionStore.lastResult.value ?: return
        val normalized = UrlNormalizer.normalize(url)?.toString() ?: return
        ResolutionStore.lastResult.value = current.copy(
            resolvedUrl = normalized,
            status = ResolveStatus.SUCCESS,
            method = ResolveMethod.USER_ASSISTED,
            confidence = 1.0f,
            message = "URL do người dùng xác nhận"
        )
    }

    fun isOpenable(url: String?): Boolean =
        url != null && UrlNormalizer.normalize(url) != null
}
