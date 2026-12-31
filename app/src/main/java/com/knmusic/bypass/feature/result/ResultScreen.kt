package com.knmusic.bypass.feature.result

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Web
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.knmusic.bypass.R
import com.knmusic.bypass.core.common.ResolutionStore
import com.knmusic.bypass.core.models.ResolveStatus
import com.knmusic.bypass.resolver.webview.WebViewResolverActivity

@Composable
fun ResultScreen(
    onAnalyzeAgain: (String) -> Unit,
    onBackHome: () -> Unit,
    viewModel: ResultViewModel = viewModel()
) {
    val result by ResolutionStore.lastResult.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val r = result

    val webViewLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val url = res.data?.getStringExtra(WebViewResolverActivity.EXTRA_RESULT_URL)
            if (!url.isNullOrEmpty()) viewModel.applyUserUrl(url)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (r == null) {
            Text("—", style = MaterialTheme.typography.bodyLarge)
            return@Column
        }

        val success = r.status == ResolveStatus.SUCCESS
        Text(
            text = if (success) stringResource(R.string.result_success) else stringResource(R.string.result_failed),
            style = MaterialTheme.typography.headlineSmall,
            color = if (success) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
        Text("Status: ${r.status.name}", style = MaterialTheme.typography.bodyMedium)
        r.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        r.warnings.forEach { Text("⚠ $it", style = MaterialTheme.typography.bodySmall) }

        LabelValue(stringResource(R.string.original_url), r.originalUrl)
        r.resolvedUrl?.let { LabelValue(stringResource(R.string.destination), it) }
        LabelValue(stringResource(R.string.method), r.method.name)
        LabelValue(stringResource(R.string.time), "${String.format("%.2f", r.durationMs / 1000.0)}s")
        r.confidence?.let { LabelValue(stringResource(R.string.confidence), "${(it * 100).toInt()}%") }

        if (r.candidates.isNotEmpty()) {
            Text(stringResource(R.string.candidates_title), style = MaterialTheme.typography.titleMedium)
            r.candidates.forEach { candidate ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.applyUserUrl(candidate.url) }
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(candidate.url, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${candidate.source} • ${(candidate.confidence * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val destination = r.resolvedUrl
        if (destination != null && viewModel.isOpenable(destination)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    clipboard.setPrimaryClip(ClipData.newPlainText("url", destination))
                    Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
                }) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Text(stringResource(R.string.copy))
                }
                OutlinedButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(destination)))
                    } catch (e: Exception) {
                        Toast.makeText(context, "Không mở được link", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null)
                    Text(stringResource(R.string.open))
                }
                OutlinedButton(onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, destination)
                    }
                    context.startActivity(Intent.createChooser(share, null))
                }) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Text(stringResource(R.string.share))
                }
            }
        }

        if (!success) {
            OutlinedButton(onClick = {
                webViewLauncher.launch(WebViewResolverActivity.intent(context, r.originalUrl))
            }) {
                Icon(Icons.Filled.Web, contentDescription = null)
                Text(stringResource(R.string.open_webview))
            }
        }

        OutlinedButton(onClick = viewModel::toggleChain) {
            Icon(
                if (uiState.showChain) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null
            )
            Text(stringResource(R.string.view_chain))
        }
        if (uiState.showChain) {
            r.redirectChain.forEachIndexed { index, entry ->
                Text(
                    "${index + 1}. [${entry.statusCode}] ${entry.url}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onAnalyzeAgain(r.originalUrl) }) {
                Icon(Icons.Filled.Refresh, contentDescription = null)
                Text(stringResource(R.string.analyze_again))
            }
            if (!uiState.saved) {
                OutlinedButton(onClick = viewModel::saveToHistory) {
                    Text(stringResource(R.string.save_history))
                }
            } else {
                Text(stringResource(R.string.saved), style = MaterialTheme.typography.bodySmall)
            }
        }
        OutlinedButton(onClick = onBackHome) {
            Text(stringResource(R.string.home_title))
        }
    }
}

@Composable
private fun LabelValue(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
