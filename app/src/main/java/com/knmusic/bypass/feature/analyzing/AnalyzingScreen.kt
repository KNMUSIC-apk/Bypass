package com.knmusic.bypass.feature.analyzing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.knmusic.bypass.R
import com.knmusic.bypass.core.models.AnalysisStep
import kotlinx.coroutines.delay

@Composable
fun AnalyzingScreen(
    url: String,
    onResult: () -> Unit,
    onBack: () -> Unit,
    viewModel: AnalyzingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var elapsed by remember { mutableStateOf(0L) }

    LaunchedEffect(url) {
        viewModel.start(url)
    }

    LaunchedEffect(uiState.result) {
        if (uiState.result != null) onResult()
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(100)
            elapsed += 100
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(stringResource(R.string.analyzing_title), style = MaterialTheme.typography.headlineSmall)
        Text(url, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator()
            Spacer(Modifier.padding(horizontal = 8.dp))
            Text(
                stringResource(R.string.elapsed) + ": ${String.format("%.1f", elapsed / 1000.0)}s",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        uiState.currentDomain?.let { domain ->
            Text(
                stringResource(R.string.current_domain) + ": $domain",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(Modifier.height(8.dp))
        uiState.steps.forEach { step ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text(stepLabel(step), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = {
                viewModel.cancel()
                onBack()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Cancel, contentDescription = null)
            Spacer(Modifier.padding(horizontal = 4.dp))
            Text(stringResource(R.string.cancel))
        }
    }
}

private fun stepLabel(step: AnalysisStep): String = when (step) {
    is AnalysisStep.Normalized -> "✓ URL Normalized: ${step.url}"
    is AnalysisStep.DomainDetected -> "✓ Domain: ${step.domain}"
    is AnalysisStep.PluginSelected -> "✓ Plugin: ${step.name}"
    is AnalysisStep.HttpRequest -> "→ HTTP ${step.url}"
    is AnalysisStep.RedirectHop -> "→ Redirect ${step.statusCode}: ${step.url}"
    is AnalysisStep.HtmlAnalyzed -> "✓ HTML: ${step.url}"
    is AnalysisStep.MetaRefreshFound -> "→ Meta Refresh: ${step.url}"
    is AnalysisStep.DestinationValidated -> "✓ Destination: ${step.url}"
    is AnalysisStep.Finished -> "✓ Finished: ${step.status}"
}
