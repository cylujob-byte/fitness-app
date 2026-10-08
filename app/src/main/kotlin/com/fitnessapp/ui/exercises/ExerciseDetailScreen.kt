package com.fitnessapp.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.core.domain.calc.HistorySet
import com.fitnessapp.core.domain.calc.e1rm
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.ui.common.formatLoad
import com.fitnessapp.ui.common.formatLoadShort
import com.fitnessapp.ui.common.formatDateTime
import com.fitnessapp.ui.common.formatRpe
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.label
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseDetailScreen(
    onBack: () -> Unit,
    viewModel: ExerciseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exercise = state.exercise
    val progress = state.progress
    val setups = state.setups

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(exercise?.name ?: "")
                        exercise?.let {
                            Text(
                                "${it.muscleGroup.label} · ${it.equipment.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                },
            )
        },
    ) { padding ->
        if (progress == null) return@Scaffold
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (progress.sessions.isEmpty()) {
                item {
                    Text(
                        "還沒有這個動作的紀錄。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                return@LazyColumn
            }

            if (setups.size > 1) {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        setups.forEach { setup ->
                            FilterChip(
                                selected = setup.id == state.selected?.id,
                                onClick = { viewModel.select(setup) },
                                label = { Text(setup.name) },
                            )
                        }
                    }
                }
            }

            item {
                val r = progress.records
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecordTile(
                        "最佳 e1RM",
                        r.bestE1rm?.let { "${it.e1rm().roundToInt()} kg" } ?: "-",
                        r.bestE1rm?.shortLabel(),
                        Modifier.weight(1f),
                    )
                    RecordTile(
                        if (r.heaviest?.load?.mode == LoadMode.LEVEL) "最高等第" else "最大重量",
                        r.heaviest?.let { formatLoad(it.load) } ?: "-",
                        r.heaviest?.let { "× ${it.reps}" },
                        Modifier.weight(1f),
                    )
                    RecordTile(
                        "單次最大總量",
                        r.bestVolumeSession?.let { "${formatWeight(it.volumeKg)} kg" } ?: "-",
                        null,
                        Modifier.weight(1f),
                    )
                }
            }

            val weighted = progress.sessions.filter { it.bestE1rm > 0 }
            if (weighted.size >= 2) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("e1RM 趨勢（kg）", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "每次訓練的最佳估算 1RM。點擊或拖曳查看數值。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            E1rmChart(
                                points = weighted.map { ChartPoint(it.startedAt, it.bestE1rm) },
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }
                    }
                }
            }

            item { Text("歷史紀錄", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp)) }

            items(progress.sessions.reversed(), key = { it.sessionId }) { session ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row {
                            Text(formatDateTime(session.startedAt), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (session.bestE1rm > 0) {
                                Text(
                                    "e1RM ${session.bestE1rm.roundToInt()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            session.sets.joinToString("、") { it.shortLabel() },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun HistorySet.shortLabel(): String =
    "${formatLoadShort(load)}×$reps" + (rpe?.let { "@${formatRpe(it)}" } ?: "")

@Composable
private fun RecordTile(label: String, value: String, detail: String?, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
            if (detail != null) {
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
