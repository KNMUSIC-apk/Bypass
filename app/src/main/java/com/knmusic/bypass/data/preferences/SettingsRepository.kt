package com.knmusic.bypass.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bypass_settings")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class WebViewMode { OFF, ASSISTED }

data class UserSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val language: String = "system",
    val timeoutSec: Long = 30,
    val maxRedirects: Int = 10,
    val maxConcurrent: Int = 2,
    val webViewMode: WebViewMode = WebViewMode.ASSISTED,
    val saveHistory: Boolean = true,
    val autoPaste: Boolean = false
)

class SettingsRepository(context: Context) {

    private val dataStore = context.dataStore

    private val keyTheme = stringPreferencesKey("theme")
    private val keyLanguage = stringPreferencesKey("language")
    private val keyTimeout = longPreferencesKey("timeout_sec")
    private val keyMaxRedirects = intPreferencesKey("max_redirects")
    private val keyMaxConcurrent = intPreferencesKey("max_concurrent")
    private val keyWebViewMode = stringPreferencesKey("webview_mode")
    private val keySaveHistory = stringPreferencesKey("save_history")
    private val keyAutoPaste = stringPreferencesKey("auto_paste")

    val settings: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            theme = runCatching { ThemeMode.valueOf(prefs[keyTheme] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            language = prefs[keyLanguage] ?: "system",
            timeoutSec = prefs[keyTimeout] ?: 30,
            maxRedirects = prefs[keyMaxRedirects] ?: 10,
            maxConcurrent = prefs[keyMaxConcurrent] ?: 2,
            webViewMode = runCatching { WebViewMode.valueOf(prefs[keyWebViewMode] ?: "ASSISTED") }
                .getOrDefault(WebViewMode.ASSISTED),
            saveHistory = prefs[keySaveHistory]?.toBooleanStrictOrNull() ?: true,
            autoPaste = prefs[keyAutoPaste]?.toBooleanStrictOrNull() ?: false
        )
    }

    suspend fun setTheme(value: ThemeMode) = dataStore.edit { it[keyTheme] = value.name }
    suspend fun setLanguage(value: String) = dataStore.edit { it[keyLanguage] = value }
    suspend fun setTimeoutSec(value: Long) = dataStore.edit { it[keyTimeout] = value }
    suspend fun setMaxRedirects(value: Int) = dataStore.edit { it[keyMaxRedirects] = value }
    suspend fun setMaxConcurrent(value: Int) = dataStore.edit { it[keyMaxConcurrent] = value }
    suspend fun setWebViewMode(value: WebViewMode) = dataStore.edit { it[keyWebViewMode] = value.name }
    suspend fun setSaveHistory(value: Boolean) = dataStore.edit { it[keySaveHistory] = value.toString() }
    suspend fun setAutoPaste(value: Boolean) = dataStore.edit { it[keyAutoPaste] = value.toString() }
}
