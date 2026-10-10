package com.fitnessapp.ui.aitest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTestScreen(onBack: () -> Unit, viewModel: AiTestViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI 測試") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatusCard(state, onRefresh = viewModel::refreshStatus, onDownload = viewModel::download)

            OutlinedTextField(
                value = state.prompt,
                onValueChange = viewModel::setPrompt,
                label = { Text("送給模型的內容") },
                textStyle = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = viewModel::generate,
                    enabled = state.status == ModelStatus.AVAILABLE && !state.generating && state.prompt.isNotBlank(),
                ) { Text(if (state.generating) "產生中…" else "產生回顧") }
                TextButton(onClick = viewModel::resetPrompt) { Text("還原範例") }
            }

            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (state.output.isNotEmpty() || state.elapsedMillis != null) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("模型的回覆", style = MaterialTheme.typography.titleSmall)
                        SelectionContainer { Text(state.output.ifEmpty { "（沒有內容）" }) }
                        Text(
                            listOfNotNull(
                                state.promptTokens?.let { "輸入 $it tokens" },
                                state.elapsedMillis?.let { "耗時 ${"%.1f".format(Locale.US, it / 1000.0)} 秒" },
                                "輸出 ${state.output.length} 字",
                                "被長度上限截斷".takeIf { state.truncated },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(state: AiTestUiState, onRefresh: () -> Unit, onDownload: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Gemini Nano", style = MaterialTheme.typography.titleSmall)
            Text(
                when (state.status) {
                    ModelStatus.CHECKING -> "檢查中…"
                    ModelStatus.UNAVAILABLE -> "這支手機無法使用"
                    ModelStatus.DOWNLOADABLE -> "可以使用，需要先下載模型"
                    ModelStatus.DOWNLOADING ->
                        "下載中…" + (state.downloadedBytes?.let { " 已下載 ${it / 1_000_000} MB" } ?: "")
                    ModelStatus.AVAILABLE -> "可以使用"
                },
            )
            state.modelName?.let { Text("模型：$it", style = MaterialTheme.typography.bodySmall) }
            state.tokenLimit?.let { Text("一次最多可讀 $it tokens", style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.status == ModelStatus.DOWNLOADABLE) Button(onClick = onDownload) { Text("下載模型") }
                OutlinedButton(onClick = onRefresh) { Text("重新檢查") }
            }
        }
    }
}
