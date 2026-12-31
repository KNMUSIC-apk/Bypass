package com.knmusic.bypass.feature.analyzing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knmusic.bypass.BypassApplication
import com.knmusic.bypass.core.common.ResolutionStore
import com.knmusic.bypass.core.models.AnalysisStep
import com.knmusic.bypass.core.models.ResolverResult
import com.knmusic.bypass.resolver.api.ResolverConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class AnalyzingUiState(
    val steps: List<AnalysisStep> = emptyList(),
    val currentDomain: String? = null,
    val elapsedMs: Long = 0,
    val result: ResolverResult? = null,
    val cancelled: Boolean = false
)

class AnalyzingViewModel : ViewModel() {

    private val container = BypassApplication.instance.container

    private val _uiState = MutableStateFlow(AnalyzingUiState())
    val uiState: StateFlow<AnalyzingUiState> = _uiState.asStateFlow()

    private var job: Job? = null

    fun start(url: String) {
        if (job?.isActive == true) return
        ResolutionStore.lastResult.value = null
        ResolutionStore.lastSavedId.value = null
        _uiState.value = AnalyzingUiState()
        job = viewModelScope.launch {
            val settings = container.settingsRepository.settings.first()
            container.orchestrator.setMaxConcurrent(settings.maxConcurrent)
            val config = ResolverConfig(
                totalTimeoutSec = settings.timeoutSec,
                maxRedirects = settings.maxRedirects
            )
            val startTime = System.currentTimeMillis()
            val result = container.orchestrator.resolve(url, config) { step ->
                _uiState.value = _uiState.value.copy(
                    steps = _uiState.value.steps + step,
                    currentDomain = when (step) {
                        is AnalysisStep.DomainDetected -> step.domain
                        else -> _uiState.value.currentDomain
                    },
                    elapsedMs = System.currentTimeMillis() - startTime
                )
            }
            ResolutionStore.lastResult.value = result
            _uiState.value = _uiState.value.copy(
                result = result,
                elapsedMs = System.currentTimeMillis() - startTime
            )
            if (settings.saveHistory) {
                val id = container.historyRepository.save(result)
                ResolutionStore.lastSavedId.value = id
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _uiState.value = _uiState.value.copy(cancelled = true)
    }
}
