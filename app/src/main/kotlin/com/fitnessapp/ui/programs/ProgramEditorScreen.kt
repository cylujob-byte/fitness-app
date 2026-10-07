package com.fitnessapp.ui.programs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.ui.exercises.ExerciseMultiPickerDialog

@Composable
fun ProgramEditorScreen(
    onBack: () -> Unit,
    viewModel: ProgramEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    when (val s = state) {
        ProgramEditorUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        ProgramEditorUiState.NotFound -> LaunchedEffect(Unit) { onBack() }
        is ProgramEditorUiState.Ready -> ProgramEditorContent(s.program, exercises, viewModel, onBack)
    }
}

/** What dialog is open; at most one at a time. */
private sealed interface EditorDialog {
    data object Rename : EditorDialog
    data object Delete : EditorDialog
    data class AddDay(val isShared: Boolean) : EditorDialog
    data class RenameDay(val day: ProgramDay) : EditorDialog
    data class DeleteDay(val day: ProgramDay) : EditorDialog
    data class EditPool(val day: ProgramDay) : EditorDialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgramEditorContent(
    program: Program,
    exercises: List<Exercise>,
    viewModel: ProgramEditorViewModel,
    onBack: () -> Unit,
) {
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    var menuOpen by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(program.name) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "更多") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (program.isActive) "停用這份課表" else "設為目前課表") },
                                onClick = {
                                    menuOpen = false
                                    viewModel.setActive(!program.isActive)
                                },
                            )
                            DropdownMenuItem(text = { Text("重新命名") }, onClick = {
                                menuOpen = false
                                dialog = EditorDialog.Rename
                            })
                            DropdownMenuItem(text = { Text("刪除課表") }, onClick = {
                                menuOpen = false
                                dialog = EditorDialog.Delete
                            })
                        }
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    (if (program.isActive) "目前課表。" else "") +
                        "每個訓練日是一個動作池，列出那天可能會做的所有動作；當天再從裡面挑選、排序。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item { SectionTitle("訓練日") }
            items(program.trainingDays, key = { it.id }) { day ->
                PoolCard(
                    day = day,
                    onEditPool = { dialog = EditorDialog.EditPool(day) },
                    onRename = { dialog = EditorDialog.RenameDay(day) },
                    onDelete = { dialog = EditorDialog.DeleteDay(day) },
                )
            }
            item {
                OutlinedButton(onClick = { dialog = EditorDialog.AddDay(isShared = false) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("新增訓練日")
                }
            }

            item { SectionTitle("共用動作池（每天都可加入）") }
            items(program.sharedPools, key = { it.id }) { day ->
                PoolCard(
                    day = day,
                    onEditPool = { dialog = EditorDialog.EditPool(day) },
                    onRename = { dialog = EditorDialog.RenameDay(day) },
                    onDelete = { dialog = EditorDialog.DeleteDay(day) },
                )
            }
            item {
                OutlinedButton(onClick = { dialog = EditorDialog.AddDay(isShared = true) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("新增共用動作池")
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        EditorDialog.Rename -> TextInputDialog("重新命名課表", program.name, onDismiss = { dialog = null }) {
            viewModel.rename(it)
            dialog = null
        }
        EditorDialog.Delete -> ConfirmDialog(
            title = "刪除「${program.name}」？",
            text = "已完成的訓練紀錄不受影響。",
            confirm = "刪除",
            onDismiss = { dialog = null },
        ) {
            dialog = null
            viewModel.delete(onBack)
        }
        is EditorDialog.AddDay -> TextInputDialog(
            title = if (d.isShared) "新增共用動作池" else "新增訓練日",
            initial = if (d.isShared) "" else "第 ${program.trainingDays.size + 1} 天",
            onDismiss = { dialog = null },
        ) {
            viewModel.addDay(it, d.isShared)
            dialog = null
        }
        is EditorDialog.RenameDay -> TextInputDialog("重新命名", d.day.name, onDismiss = { dialog = null }) {
            viewModel.renameDay(d.day.id, it)
            dialog = null
        }
        is EditorDialog.DeleteDay -> ConfirmDialog(
            title = "刪除「${d.day.name}」？",
            text = "動作池裡的 ${d.day.exercises.size} 個動作會一併移除，已完成的訓練紀錄不受影響。",
            confirm = "刪除",
            onDismiss = { dialog = null },
        ) {
            viewModel.deleteDay(d.day.id)
            dialog = null
        }
        is EditorDialog.EditPool -> ExerciseMultiPickerDialog(
            title = d.day.name,
            exercises = exercises,
            initiallySelected = d.day.exercises.map { it.exercise.id }.toSet(),
            onConfirm = {
                viewModel.setPool(d.day, it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoolCard(
    day: ProgramDay,
    onEditPool: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth(),
        colors = if (day.isShared) CardDefaults.outlinedCardColors() else CardDefaults.cardColors(),
        border = if (day.isShared) CardDefaults.outlinedCardBorder() else null,
    ) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(day.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${day.exercises.size} 個動作",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onEditPool) { Icon(Icons.Filled.Edit, contentDescription = "編輯動作池") }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "選項") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("重新命名") }, onClick = {
                            menuOpen = false
                            onRename()
                        })
                        DropdownMenuItem(text = { Text("刪除") }, onClick = {
                            menuOpen = false
                            onDelete()
                        })
                    }
                }
            }
            if (day.exercises.isEmpty()) {
                TextButton(onClick = onEditPool, contentPadding = PaddingValues(0.dp)) { Text("加入動作") }
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp, end = 12.dp),
                ) {
                    day.exercises.forEach { item ->
                        SuggestionChip(onClick = onEditPool, label = { Text(item.exercise.name) })
                    }
                }
            }
        }
    }
}

@Composable
private fun TextInputDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text("確定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
