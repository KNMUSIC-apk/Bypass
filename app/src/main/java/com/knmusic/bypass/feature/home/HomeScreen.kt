package com.knmusic.bypass.feature.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.knmusic.bypass.BypassApplication
import com.knmusic.bypass.R
import com.knmusic.bypass.core.common.ResolutionStore
import kotlinx.coroutines.flow.first

@Composable
fun HomeScreen(
    onAnalyze: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    // Nhận URL từ Share/View Intent
    LaunchedEffect(Unit) {
        ResolutionStore.pendingUrl.collect { pending ->
            if (!pending.isNullOrEmpty()) {
                ResolutionStore.pendingUrl.value = null
                onAnalyze(pending)
            }
        }
    }

    // Tự động dán một lần khi mở app nếu bật trong cài đặt
    LaunchedEffect(Unit) {
        val settings = BypassApplication.instance.container.settingsRepository.settings.first()
        if (settings.autoPaste) {
            val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
            if (!text.isNullOrEmpty() && uiState.url.isEmpty()) {
                viewModel.onUrlChange(text)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 8.dp)
            )
            Column {
                Text(stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.home_subtitle), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenHistory) {
                Icon(Icons.Filled.History, contentDescription = stringResource(R.string.history))
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
            }
        }

        Text(
            text = stringResource(R.string.engine_ready) + " • Generic + ${uiState.pluginCount} plugin",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = uiState.url,
            onValueChange = viewModel::onUrlChange,
            label = { Text(stringResource(R.string.url_hint)) },
            singleLine = false,
            minLines = 2,
            isError = uiState.urlError != null,
            supportingText = {
                if (uiState.urlError != null) Text(stringResource(R.string.invalid_url))
            },
            trailingIcon = {
                Row {
                    IconButton(onClick = {
                        val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
                        if (!text.isNullOrEmpty()) viewModel.onUrlChange(text)
                    }) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = stringResource(R.string.paste))
                    }
                    IconButton(onClick = viewModel::onClear) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.clear))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                viewModel.validatedUrl()?.let { onAnalyze(it) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.analyze))
        }

        Text(stringResource(R.string.recent_links), style = MaterialTheme.typography.titleMedium)
        uiState.recent.forEach { item ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(item.originalUrl, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                    Text(
                        "${item.status} • ${item.method}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row {
            TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.history)) }
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings)) }
        }
    }
}
