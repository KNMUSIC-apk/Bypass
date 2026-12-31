package com.knmusic.bypass.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.knmusic.bypass.BuildConfig
import com.knmusic.bypass.R
import com.knmusic.bypass.data.preferences.ThemeMode
import com.knmusic.bypass.data.preferences.WebViewMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsState()
    var showClearConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
            RadioRow(
                label = stringResource(R.string.theme_system),
                selected = settings.theme == ThemeMode.SYSTEM,
                onClick = { viewModel.setTheme(ThemeMode.SYSTEM) }
            )
            RadioRow(
                label = stringResource(R.string.theme_light),
                selected = settings.theme == ThemeMode.LIGHT,
                onClick = { viewModel.setTheme(ThemeMode.LIGHT) }
            )
            RadioRow(
                label = stringResource(R.string.theme_dark),
                selected = settings.theme == ThemeMode.DARK,
                onClick = { viewModel.setTheme(ThemeMode.DARK) }
            )

            Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
            RadioRow(
                label = stringResource(R.string.language_system),
                selected = settings.language == "system",
                onClick = { viewModel.setLanguage("system") }
            )
            RadioRow(
                label = "Tiếng Việt",
                selected = settings.language == "vi",
                onClick = { viewModel.setLanguage("vi") }
            )
            RadioRow(
                label = "English",
                selected = settings.language == "en",
                onClick = { viewModel.setLanguage("en") }
            )

            Text(
                stringResource(R.string.timeout) + ": ${settings.timeoutSec}s",
                style = MaterialTheme.typography.titleMedium
            )
            Slider(
                value = settings.timeoutSec.toFloat(),
                onValueChange = { viewModel.setTimeoutSec(it.toLong()) },
                valueRange = 5f..60f,
                steps = 10,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                stringResource(R.string.max_redirects) + ": ${settings.maxRedirects}",
                style = MaterialTheme.typography.titleMedium
            )
            Slider(
                value = settings.maxRedirects.toFloat(),
                onValueChange = { viewModel.setMaxRedirects(it.toInt()) },
                valueRange = 1f..20f,
                steps = 18,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                stringResource(R.string.max_concurrent) + ": ${settings.maxConcurrent}",
                style = MaterialTheme.typography.titleMedium
            )
            Slider(
                value = settings.maxConcurrent.toFloat(),
                onValueChange = { viewModel.setMaxConcurrent(it.toInt()) },
                valueRange = 1f..4f,
                steps = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text(stringResource(R.string.webview_mode), style = MaterialTheme.typography.titleMedium)
            RadioRow(
                label = stringResource(R.string.webview_off),
                selected = settings.webViewMode == WebViewMode.OFF,
                onClick = { viewModel.setWebViewMode(WebViewMode.OFF) }
            )
            RadioRow(
                label = stringResource(R.string.webview_assisted),
                selected = settings.webViewMode == WebViewMode.ASSISTED,
                onClick = { viewModel.setWebViewMode(WebViewMode.ASSISTED) }
            )

            SwitchRow(
                label = stringResource(R.string.save_history_pref),
                checked = settings.saveHistory,
                onChange = viewModel::setSaveHistory
            )
            SwitchRow(
                label = stringResource(R.string.auto_paste),
                checked = settings.autoPaste,
                onChange = viewModel::setAutoPaste
            )

            TextButton(onClick = { showClearConfirm = true }) {
                Text(stringResource(R.string.clear_history))
            }

            Text(stringResource(R.string.privacy), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodySmall)

            Text(
                stringResource(R.string.version) + ": ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text(stringResource(R.string.confirm_clear_history)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    showClearConfirm = false
                }) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label)
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
