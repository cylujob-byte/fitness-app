package com.fitnessapp.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.calc.E1rm
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.SessionExercise
import com.fitnessapp.ui.common.formatRpe
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.label
import kotlin.math.roundToInt

@Composable
fun ExerciseCard(
    sessionExercise: SessionExercise,
    onLogSet: (Double, Int, Double?) -> Unit,
    onEditSet: (LoggedSet) -> Unit,
    onRemove: () -> Unit,
) {
    val exercise = sessionExercise.exercise
    val sets = sessionExercise.sets
    val previous = sessionExercise.previousSets

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${exercise.muscleGroup.label} · ${exercise.equipment.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, contentDescription = "移除動作") }
            }

            if (previous.isNotEmpty()) {
                Text(
                    "上次：" + previous.joinToString("、") { it.shortLabel() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                )
            }

            if (sets.isNotEmpty()) {
                SetRow(Modifier.padding(top = 8.dp), header = true, "組", "重量", "次數", "RPE", "e1RM")
                HorizontalDivider(Modifier.padding(end = 8.dp))
                sets.forEachIndexed { index, set ->
                    SetRow(
                        Modifier.clickable { onEditSet(set) },
                        header = false,
                        "${index + 1}",
                        formatWeight(set.weightKg),
                        "${set.reps}",
                        set.rpe?.let(::formatRpe) ?: "-",
                        if (set.weightKg > 0) E1rm.estimate(set.weightKg, set.reps, set.rpe).roundToInt().toString() else "-",
                    )
                }
            }

            // Prefill with the last set from today, otherwise the matching set from last time.
            val reference = sets.lastOrNull() ?: previous.getOrNull(sets.size) ?: previous.lastOrNull()
            SetInputRow(
                key = "${sessionExercise.id}-${sets.size}",
                initial = reference,
                onSubmit = onLogSet,
                modifier = Modifier.padding(top = 8.dp, end = 8.dp),
            )
        }
    }
}

private fun LoggedSet.shortLabel(): String =
    "${formatWeight(weightKg)}×$reps" + (rpe?.let { "@${formatRpe(it)}" } ?: "")

@Composable
private fun SetRow(modifier: Modifier, header: Boolean, vararg cells: String) {
    val style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge
    val color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 0.dp)) {
        cells.forEachIndexed { i, text ->
            Cell(text, weight = if (i == 0) 0.6f else 1f, style = style, color = color, bold = !header && i in 1..2)
        }
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    style: androidx.compose.ui.text.TextStyle,
    color: androidx.compose.ui.graphics.Color,
    bold: Boolean,
) {
    Text(
        text,
        modifier = Modifier.weight(weight),
        style = style,
        color = color,
        fontWeight = if (bold) FontWeight.SemiBold else null,
        textAlign = TextAlign.Center,
    )
}

/** Parsed set input, or null when the fields are invalid. */
private fun parseSet(weight: String, reps: String, rpe: String): Triple<Double, Int, Double?>? {
    val w = weight.toDoubleOrNull()?.takeIf { it >= 0 } ?: return null
    val r = reps.toIntOrNull()?.takeIf { it > 0 } ?: return null
    val p = if (rpe.isBlank()) null else rpe.toDoubleOrNull()?.takeIf { it in 1.0..10.0 } ?: return null
    return Triple(w, r, p)
}

@Composable
private fun SetInputRow(
    key: String,
    initial: LoggedSet?,
    onSubmit: (Double, Int, Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var weight by rememberSaveable(key) { mutableStateOf(initial?.let { formatWeight(it.weightKg) } ?: "") }
    var reps by rememberSaveable(key) { mutableStateOf(initial?.reps?.toString() ?: "") }
    var rpe by rememberSaveable(key) { mutableStateOf(initial?.rpe?.let(::formatRpe) ?: "") }
    val parsed = parseSet(weight, reps, rpe)

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberField(weight, { weight = it }, "kg", KeyboardType.Decimal, Modifier.weight(1.2f))
        NumberField(reps, { reps = it }, "次", KeyboardType.Number, Modifier.weight(1f))
        NumberField(rpe, { rpe = it }, "RPE", KeyboardType.Decimal, Modifier.weight(1f))
        FilledIconButton(
            onClick = { parsed?.let { (w, r, p) -> onSubmit(w, r, p) } },
            enabled = parsed != null,
        ) {
            Icon(Icons.Filled.Check, contentDescription = "記錄這組")
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> if (new.all { it.isDigit() || it == '.' } && new.length <= 6) onValueChange(new) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
    )
}

@Composable
fun EditSetDialog(
    set: LoggedSet,
    onDismiss: () -> Unit,
    onSave: (Double, Int, Double?) -> Unit,
    onDelete: () -> Unit,
) {
    var weight by rememberSaveable(set.id) { mutableStateOf(formatWeight(set.weightKg)) }
    var reps by rememberSaveable(set.id) { mutableStateOf(set.reps.toString()) }
    var rpe by rememberSaveable(set.id) { mutableStateOf(set.rpe?.let(::formatRpe) ?: "") }
    val parsed = parseSet(weight, reps, rpe)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("編輯這組") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(weight, { weight = it }, "kg", KeyboardType.Decimal, Modifier.weight(1.2f))
                NumberField(reps, { reps = it }, "次", KeyboardType.Number, Modifier.weight(1f))
                NumberField(rpe, { rpe = it }, "RPE", KeyboardType.Decimal, Modifier.weight(1f))
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let { (w, r, p) -> onSave(w, r, p) } }, enabled = parsed != null) {
                Text("儲存")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
