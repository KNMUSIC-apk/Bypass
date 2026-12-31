package com.knmusic.bypass.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knmusic.bypass.BypassApplication
import com.knmusic.bypass.data.preferences.ThemeMode
import com.knmusic.bypass.data.preferences.UserSettings
import com.knmusic.bypass.data.preferences.WebViewMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel : ViewModel() {

    private val container = BypassApplication.instance.container

    val settings: StateFlow<UserSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    fun setTheme(value: ThemeMode) = viewModelScope.launch { container.settingsRepository.setTheme(value) }
    fun setLanguage(value: String) = viewModelScope.launch { container.settingsRepository.setLanguage(value) }
    fun setTimeoutSec(value: Long) = viewModelScope.launch { container.settingsRepository.setTimeoutSec(value) }
    fun setMaxRedirects(value: Int) = viewModelScope.launch { container.settingsRepository.setMaxRedirects(value) }
    fun setMaxConcurrent(value: Int) = viewModelScope.launch { container.settingsRepository.setMaxConcurrent(value) }
    fun setWebViewMode(value: WebViewMode) = viewModelScope.launch { container.settingsRepository.setWebViewMode(value) }
    fun setSaveHistory(value: Boolean) = viewModelScope.launch { container.settingsRepository.setSaveHistory(value) }
    fun setAutoPaste(value: Boolean) = viewModelScope.launch { container.settingsRepository.setAutoPaste(value) }
    fun clearHistory() = viewModelScope.launch { container.historyRepository.clearAll() }
}
