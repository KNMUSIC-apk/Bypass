package com.knmusic.bypass

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleManagerCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.knmusic.bypass.core.common.ResolutionStore
import com.knmusic.bypass.navigation.BypassNavGraph
import com.knmusic.bypass.ui.theme.BypassTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyLanguageFromSettings()
        handleIntent(intent)
        setContent {
            val settings by BypassApplication.instance.container.settingsRepository.settings
                .collectAsState(initial = com.knmusic.bypass.data.preferences.UserSettings())
            BypassTheme(themeMode = settings.theme) {
                BypassNavGraph(navController = rememberNavController())
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val url = when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }?.trim()
        if (!url.isNullOrEmpty()) {
            ResolutionStore.pendingUrl.value = url
        }
    }

    private fun applyLanguageFromSettings() {
        lifecycleScope.launch {
            val lang = BypassApplication.instance.container.settingsRepository.settings.first().language
            val tag = if (lang == "system") "" else lang
            AppCompatDelegate.setApplicationLocales(LocaleManagerCompat.fromLocaleTags(tag))
        }
    }
}
