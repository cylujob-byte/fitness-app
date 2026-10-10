package com.fitnessapp.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.ai.CoachStatus
import com.fitnessapp.core.domain.calc.WeekExercise
import com.fitnessapp.core.domain.calc.WeeklyStats
import com.fitnessapp.core.domain.repository.SavedReview
import com.fitnessapp.ui.common.formatDateTime
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.roundTo
import com.fitnessapp.ui.readiness.label
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyReviewScreen(onBack: () -> Unit, viewModel: WeeklyReviewViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("每週回顧") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WeekSwitcher(state, onMove = viewModel::moveWeek)

            val stats = state.stats
            when {
                stats == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                stats.sessions.isEmpty() -> Text(
                    "這週沒有訓練紀錄",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 32.dp),
                )
                else -> {
                    TrainingCard(stats)
                    ExercisesCard(stats.exercises)
                    BodyCard(stats)
                    NotesCard(stats)
                    WritingCard(
                        state = state,
                        saved = saved,
                        onGenerate = viewModel::generate,
                        onDownload = viewModel::downloadModel,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeekSwitcher(state: WeeklyReviewUiState, onMove: (Long) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMove(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一週")
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatWeekRange(state.weekStart), style = MaterialTheme.typography.titleMedium)
            if (state.isCurrentWeek) {
                Text("本週進行中", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }
        IconButton(onClick = { onMove(1) }, enabled = !state.isCurrentWeek) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一週")
        }
    }
}

@Composable
private fun TrainingCard(stats: WeeklyStats) {
    SectionCard("訓練") {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Stat("次數", "${stats.sessions.size}", "上週 ${stats.previousSessionCount}")
            Stat("時長", formatMinutes(stats.totalMinutes))
            Stat(
                "總量",
                "${formatWeight(roundTo(stats.volumeKg, 1.0))} kg",
                stats.volumeChangePercent?.let { "比上週${if (it >= 0) "多" else "少"} ${abs(it)}%" },
            )
        }
        stats.sessions.forEach {
            Text(
                "${formatWeekday(it.startedAt)}　${it.title ?: "自由訓練"} · ${formatMinutes(it.minutes)}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (stats.missedDays.isNotEmpty()) {
            Text(
                "這週沒有練：" + stats.missedDays.joinToString("、"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ExercisesCard(exercises: List<WeekExercise>) {
    if (exercises.isEmpty()) return
    SectionCard("各動作最佳組") {
        exercises.forEach { e ->
            val best = e.review.best ?: return@forEach
            Column {
                Text(e.review.exercise.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    formatSet(best) + (best.e1rm?.let { " · e1RM ${formatWeight(roundTo(it, 0.5))}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    e.changeText() + (e.review.previous?.let { "（上次 ${formatSet(it)}）" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        e.isRecord || e.review.trend > 0 -> MaterialTheme.colorScheme.primary
                        e.review.trend < 0 -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

@Composable
private fun BodyCard(stats: WeeklyStats) {
    val lines = buildList {
        stats.bodyWeightKg?.let { kg ->
            add("體重 ${formatWeight(roundTo(kg, 0.1))} kg" + (stats.bodyWeightChangeKg?.let { formatSigned(it, 0.1) }?.let { "（比上週 $it kg）" } ?: ""))
        }
        stats.avgSleepMinutes?.let { sleep ->
            add("平均睡眠 ${formatMinutes(sleep)}" + (stats.usualSleepMinutes?.let { "（平常 ${formatMinutes(it)}）" } ?: ""))
        }
        if (stats.readiness.isNotEmpty()) {
            add("訓練當天狀態：" + stats.readiness.entries.joinToString("、") { "${it.key.label} ${it.value} 次" })
        }
    }
    if (lines.isEmpty()) return
    SectionCard("身體狀態") { lines.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) } }
}

@Composable
private fun NotesCard(stats: WeeklyStats) {
    val notes = stats.sessions.filter { it.note.isNotBlank() }
    if (notes.isEmpty()) return
    SectionCard("感受") {
        notes.forEach { Text("${formatWeekday(it.startedAt)}　${it.note}", style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun WritingCard(
    state: WeeklyReviewUiState,
    saved: SavedReview?,
    onGenerate: () -> Unit,
    onDownload: () -> Unit,
) {
    val draft = state.draft
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("總結與建議", style = MaterialTheme.typography.titleMedium)
            when {
                draft != null -> {
                    Text(draft.ifEmpty { "AI 正在寫…" }, style = MaterialTheme.typography.bodyMedium)
                    Text("產生中…", style = MaterialTheme.typography.bodySmall)
                }
                saved != null -> {
                    Text(saved.text.summary, style = MaterialTheme.typography.bodyMedium)
                    if (saved.text.suggestions.isNotEmpty()) {
                        Text("下週建議", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                        saved.text.suggestions.forEachIndexed { index, suggestion ->
                            Text("${index + 1}. $suggestion", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Text(
                        (if (saved.byAi) "AI 產生" else "AI 無法使用，以固定句型產生") + " · ${formatDateTime(saved.generatedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = onGenerate) { Text("重新產生") }
                }
                else -> Button(onClick = onGenerate) { Text("產生回顧") }
            }
            state.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            if (draft == null) ModelNotice(state, onDownload)
        }
    }
}

/** Why the review won't be written by the model, and the way to fix it when there is one. */
@Composable
private fun ModelNotice(state: WeeklyReviewUiState, onDownload: () -> Unit) {
    when (state.coach) {
        CoachStatus.DOWNLOADABLE -> {
            Text("AI 模型還沒下載；下載前會用固定句型。", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = onDownload) { Text("下載 AI 模型") }
        }
        CoachStatus.DOWNLOADING -> Text(
            "AI 模型下載中…" + (state.downloadedBytes?.let { " 已下載 ${it / 1_000_000} MB" } ?: ""),
            style = MaterialTheme.typography.bodySmall,
        )
        CoachStatus.UNAVAILABLE -> Text("這支手機無法使用 AI，會以固定句型產生。", style = MaterialTheme.typography.bodySmall)
        CoachStatus.AVAILABLE, null -> Unit
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Stat(label: String, value: String, detail: String? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
