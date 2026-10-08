package com.fitnessapp.ui.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.ui.common.label

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseLibraryScreen(
    onOpenExercise: (String) -> Unit,
    viewModel: ExerciseLibraryViewModel = hiltViewModel(),
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Exercise?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("動作庫") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "新增自訂動作")
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { padding ->
        ExerciseList(
            exercises = exercises,
            onClick = { onOpenExercise(it.id) },
            onLongClick = { if (it.isCustom) pendingDelete = it },
            modifier = Modifier.padding(padding),
        )
    }

    if (showAddDialog) {
        AddExerciseDialog(
            existing = exercises,
            onDismiss = { showAddDialog = false },
            onConfirm = { name, muscle, equipment ->
                viewModel.add(name, muscle, equipment)
                showAddDialog = false
            },
        )
    }

    pendingDelete?.let { exercise ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("刪除「${exercise.name}」？") },
            text = { Text("過去的訓練紀錄不受影響。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(exercise)
                    pendingDelete = null
                }) { Text("刪除") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddExerciseDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, MuscleGroup, Equipment) -> Unit,
    initialName: String = "",
    /** Used to stop a second exercise with the same name. */
    existing: List<Exercise> = emptyList(),
    /** When set, a name already in [existing] offers to use that exercise instead. */
    onUseExisting: ((Exercise) -> Unit)? = null,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    val duplicate = existing.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
    var muscle by rememberSaveable { mutableStateOf(MuscleGroup.CHEST) }
    var equipment by rememberSaveable { mutableStateOf(Equipment.BARBELL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增自訂動作") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名稱") },
                    isError = duplicate != null,
                    supportingText = duplicate?.let { { Text("動作庫已有「${it.name}」") } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("部位", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MuscleGroup.entries.forEach {
                        FilterChip(selected = muscle == it, onClick = { muscle = it }, label = { Text(it.label) })
                    }
                }
                Text("器材", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Equipment.entries.forEach {
                        FilterChip(selected = equipment == it, onClick = { equipment = it }, label = { Text(it.label) })
                    }
                }
            }
        },
        confirmButton = {
            if (duplicate != null && onUseExisting != null) {
                TextButton(onClick = { onUseExisting(duplicate) }) { Text("改用這個") }
            } else {
                TextButton(
                    onClick = { onConfirm(name.trim(), muscle, equipment) },
                    enabled = name.isNotBlank() && duplicate == null,
                ) { Text("新增") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
