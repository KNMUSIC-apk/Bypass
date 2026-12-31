package com.knmusic.bypass.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knmusic.bypass.BypassApplication
import com.knmusic.bypass.core.common.UrlNormalizer
import com.knmusic.bypass.data.database.HistoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HomeUiState(
    val url: String = "",
    val urlError: String? = null,
    val recent: List<HistoryEntity> = emptyList(),
    val pluginCount: Int = 0
)

class HomeViewModel : ViewModel() {

    private val container = BypassApplication.instance.container

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(pluginCount = container.pluginRegistry.all().size)
        viewModelScope.launch {
            container.historyRepository.recent(5).let { recent ->
                _uiState.value = _uiState.value.copy(recent = recent)
            }
        }
    }

    fun onUrlChange(value: String) {
        _uiState.value = _uiState.value.copy(url = value, urlError = null)
    }

    fun onClear() {
        _uiState.value = _uiState.value.copy(url = "", urlError = null)
    }

    /** Trả về URL đã chuẩn hóa nếu hợp lệ, ngược lại ghi lỗi vào state. */
    fun validatedUrl(): String? {
        val normalized = UrlNormalizer.normalize(_uiState.value.url)
        return if (normalized != null) {
            normalized.toString()
        } else {
            _uiState.value = _uiState.value.copy(urlError = "invalid")
            null
        }
    }

    fun refreshRecent() {
        viewModelScope.launch {
            val recent = container.historyRepository.recent(5)
            _uiState.value = _uiState.value.copy(recent = recent)
        }
    }
}
