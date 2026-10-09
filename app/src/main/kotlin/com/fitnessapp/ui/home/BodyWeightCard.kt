package com.fitnessapp.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.model.BodyWeight
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.ui.common.formatShortDate
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.label
import com.fitnessapp.ui.common.other

/** Latest body weight, used to estimate the calories written to Health Connect. */
@Composable
fun BodyWeightCard(latest: BodyWeight?, onAdd: (Double, WeightUnit) -> Unit) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("體重", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (latest != null) {
                    Text("${formatWeight(latest.value)} ${latest.unit.label}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${formatShortDate(latest.measuredAt)} 記錄",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text("尚未記錄", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "用來估算訓練消耗的卡路里",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(onClick = { editing = true }) { Text("記錄體重") }
        }
    }
    if (editing) {
        BodyWeightDialog(
            initialUnit = latest?.unit ?: WeightUnit.KG,
            onDismiss = { editing = false },
            onSave = { value, unit ->
                onAdd(value, unit)
                editing = false
            },
        )
    }
}

@Composable
private fun BodyWeightDialog(initialUnit: WeightUnit, onDismiss: () -> Unit, onSave: (Double, WeightUnit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(initialUnit) }
    val value = text.toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記錄體重") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { new -> if (new.all { it.isDigit() || it == '.' } && new.length <= 5) text = new },
                label = { Text("體重") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                trailingIcon = {
                    TextButton(onClick = { unit = unit.other }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(unit.label, fontWeight = FontWeight.SemiBold)
                    }
                },
            )
        },
        confirmButton = {
            TextButton(onClick = { value?.let { onSave(it, unit) } }, enabled = value != null) { Text("儲存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
