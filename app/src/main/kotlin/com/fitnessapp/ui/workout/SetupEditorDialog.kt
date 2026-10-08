package com.fitnessapp.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.label
import com.fitnessapp.ui.common.other

private val LoadMode.hint: String
    get() = when (this) {
        LoadMode.WEIGHT -> "啞鈴、插梢器械、滑輪：直接輸入重量"
        LoadMode.PLATES -> "槓鈴、史密斯機、掛片器械：輸入單邊槓片，自動加上空槓重量"
        LoadMode.LEVEL -> "只標示 Lv1、Lv2… 的器材，不換算成重量"
    }

/** Creates a setup for [exerciseId] when [setup] is null, otherwise edits it. */
@Composable
fun SetupEditorDialog(
    exerciseId: String,
    setup: EquipmentSetup?,
    onDismiss: () -> Unit,
    onSave: (EquipmentSetup) -> Unit,
    /** Shown for setups that can be deleted. */
    onDelete: (() -> Unit)? = null,
) {
    val initial = setup ?: EquipmentSetup(id = "", exerciseId = exerciseId, name = "", mode = LoadMode.WEIGHT)
    var name by rememberSaveable { mutableStateOf(initial.name) }
    var mode by rememberSaveable { mutableStateOf(initial.mode) }
    var base by rememberSaveable { mutableStateOf(if (initial.baseWeight > 0) formatWeight(initial.baseWeight) else "") }
    var baseUnit by rememberSaveable { mutableStateOf(initial.baseUnit) }
    var maxLevel by rememberSaveable { mutableStateOf(initial.maxLevel?.toString() ?: "") }

    val baseValue = if (base.isBlank()) 0.0 else base.toDoubleOrNull()
    val maxLevelValue = if (maxLevel.isBlank()) null else maxLevel.toIntOrNull()
    val valid = name.isNotBlank() &&
        (mode != LoadMode.PLATES || baseValue != null) &&
        (mode != LoadMode.LEVEL || maxLevel.isBlank() || (maxLevelValue != null && maxLevelValue > 0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (setup == null) "新增器材設定" else "編輯器材設定") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("名稱") },
                    placeholder = { Text("例如 A 機台、Hammer 胸推") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("記錄方式", style = MaterialTheme.typography.labelLarge)
                LoadMode.entries.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = mode == option, role = Role.RadioButton) { mode = option },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == option, onClick = null)
                        Column(Modifier.weight(1f)) {
                            Text(option.label)
                            Text(option.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                when (mode) {
                    LoadMode.PLATES -> OutlinedTextField(
                        value = base,
                        onValueChange = { new -> if (new.all { it.isDigit() || it == '.' } && new.length <= 6) base = new },
                        label = { Text("空槓或基礎重量") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        trailingIcon = {
                            TextButton(onClick = { baseUnit = baseUnit.other }) {
                                Text(baseUnit.label, fontWeight = FontWeight.SemiBold)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LoadMode.LEVEL -> OutlinedTextField(
                        value = maxLevel,
                        onValueChange = { new -> if (new.all { it.isDigit() } && new.length <= 3) maxLevel = new },
                        label = { Text("最高等第（可不填）") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LoadMode.WEIGHT -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            mode = mode,
                            baseWeight = if (mode == LoadMode.PLATES) baseValue ?: 0.0 else 0.0,
                            baseUnit = baseUnit,
                            maxLevel = if (mode == LoadMode.LEVEL) maxLevelValue else null,
                        )
                    )
                },
            ) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("刪除", color = MaterialTheme.colorScheme.error) } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
