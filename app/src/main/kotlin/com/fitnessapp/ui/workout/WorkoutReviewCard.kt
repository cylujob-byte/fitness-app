package com.fitnessapp.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.calc.ExerciseReview
import com.fitnessapp.core.domain.calc.ReviewSet
import com.fitnessapp.core.domain.calc.WorkoutReview
import com.fitnessapp.core.domain.model.WorkoutSession
import com.fitnessapp.core.domain.repository.HealthSyncResult
import com.fitnessapp.ui.common.formatLoadShort
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.roundTo
import kotlin.math.abs
import kotlin.math.roundToInt

/** Each exercise's best set against last time, and whether the workout reached Health Connect. */
@Composable
fun WorkoutReviewCard(
    review: WorkoutReview,
    session: WorkoutSession,
    syncResult: HealthSyncResult?,
    syncing: Boolean,
    onSync: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("本次回顧", style = MaterialTheme.typography.titleMedium)
            review.exercises.forEach { ExerciseReviewRow(it) }
            if (review.skipped.isNotEmpty()) {
                Text(
                    "這次未做：" + review.skipped.joinToString("、") { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
            SyncStatus(session, syncResult, syncing, onSync)
        }
    }
}

@Composable
private fun ExerciseReviewRow(review: ExerciseReview) {
    Column {
        Text(review.exercise.name, style = MaterialTheme.typography.titleSmall)
        val best = review.best
        if (best == null) {
            Text("只有熱身組", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }
        Text(
            "最佳 ${setText(best)}" + (best.e1rm?.let { " · e1RM ${formatWeight(roundTo(it, 0.5))}" } ?: ""),
            style = MaterialTheme.typography.bodyMedium,
        )
        val previous = review.previous
        if (previous == null) {
            Text("新動作", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            return
        }
        val change = review.e1rmChange?.let { roundTo(it, 0.5) }
        val (arrow, color) = when (review.trend) {
            1 -> "↑" to MaterialTheme.colorScheme.primary
            -1 -> "↓" to MaterialTheme.colorScheme.error
            else -> "→" to MaterialTheme.colorScheme.onSurfaceVariant
        }
        val amount = change?.takeIf { abs(it) >= 0.5 }?.let { " ${if (it > 0) "+" else "−"}${formatWeight(abs(it))} kg" } ?: ""
        Text(
            "$arrow$amount（上次 ${setText(previous)}）",
            style = MaterialTheme.typography.bodySmall,
            color = if (review.trend == 0) MaterialTheme.colorScheme.onSurfaceVariant else color,
        )
    }
}

private fun setText(set: ReviewSet) = "${formatLoadShort(set.load)}×${set.reps}"

@Composable
private fun SyncStatus(session: WorkoutSession, result: HealthSyncResult?, syncing: Boolean, onSync: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val (text, color: Color, action) = when {
        syncing -> Triple("同步中…", muted, null)
        session.healthSyncedAt != null && session.caloriesKcal != null ->
            Triple("估算消耗 ${session.caloriesKcal!!.roundToInt()} kcal · 已同步 Health Connect", muted, "重新同步")
        session.healthSyncedAt != null ->
            Triple("已同步 Health Connect · 訓練當天以前沒有體重紀錄（在首頁記錄），未寫入卡路里", muted, "重新同步")
        result == HealthSyncResult.NO_PERMISSION ->
            Triple("沒有寫入 Health Connect 的權限，請到首頁授權", MaterialTheme.colorScheme.error, "重試")
        result == HealthSyncResult.UNAVAILABLE ->
            Triple("這支手機無法使用 Health Connect", MaterialTheme.colorScheme.error, null)
        result == HealthSyncResult.FAILED ->
            Triple("同步失敗", MaterialTheme.colorScheme.error, "重試")
        else -> Triple("尚未同步到 Health Connect", muted, "同步到 Health Connect")
    }
    Column {
        Text(text, style = MaterialTheme.typography.bodySmall, color = color)
        action?.let { TextButton(onClick = onSync) { Text(it) } }
    }
}

/** How the day felt; saved with 完成. */
@Composable
fun WorkoutNoteField(note: String, onNoteChange: (String) -> Unit) {
    OutlinedTextField(
        value = note,
        onValueChange = onNoteChange,
        label = { Text("今天的感受（選填）") },
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
    )
}
