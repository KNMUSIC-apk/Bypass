package com.knmusic.bypass.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knmusic.bypass.BypassApplication
import com.knmusic.bypass.data.database.HistoryEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class HistoryUiState(
    val items: List<HistoryEntity> = emptyList(),
    val query: String = "",
    val filter: String = "ALL"
)

class HistoryViewModel : ViewModel() {

    private val container = BypassApplication.instance.container

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        observe()
    }

    private fun observe() {
        viewModelScope.launch {
            container.historyRepository.observeAll().collect { all ->
                _uiState.value = _uiState.value.copy(items = all)
            }
        }
    }

    fun onQueryChange(q: String) {
        _uiState.value = _uiState.value.copy(query = q)
    }

    fun onFilterChange(f: String) {
        _uiState.value = _uiState.value.copy(filter = f)
    }

    fun delete(id: Long) {
        viewModelScope.launch { container.historyRepository.deleteById(id) }
    }

    fun clearAll() {
        viewModelScope.launch { container.historyRepository.clearAll() }
    }

    fun filtered(): List<HistoryEntity> {
        val q = _uiState.value.query.trim().lowercase()
        val f = _uiState.value.filter
        return _uiState.value.items.filter { item ->
            (f == "ALL" || item.status == f) &&
                (q.isEmpty() ||
                    item.originalUrl.lowercase().contains(q) ||
                    (item.resolvedUrl?.lowercase()?.contains(q) == true))
        }
    }
}
