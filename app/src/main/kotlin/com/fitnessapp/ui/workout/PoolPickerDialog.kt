package com.fitnessapp.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.ui.common.label
import com.fitnessapp.ui.exercises.AddExerciseDialog
import com.fitnessapp.ui.exercises.ExerciseList

/**
 * Adds one exercise to the workout: the day's pool and shared pools first (whatever is free in the
 * gym right now), with the full library one tap away. Without pools it opens straight on the library.
 * Both views can create a new exercise, which goes into the library and this workout only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoolPickerDialog(
    pools: List<ProgramDay>,
    addedExerciseIds: Set<String>,
    library: List<Exercise>,
    onPick: (Exercise) -> Unit,
    /** Creates a new library exercise and adds it to the workout. */
    onCreate: (String, MuscleGroup, Equipment) -> Unit,
    onDismiss: () -> Unit,
    muscleFilter: MuscleGroup?,
    onMuscleFilterChange: (MuscleGroup?) -> Unit,
    deletedExercises: List<Exercise>,
    onRestore: (Exercise) -> Unit,
) {
    var libraryRequested by rememberSaveable { mutableStateOf(false) }
    /** The name to start the new-exercise dialog with; null while it is closed. */
    var creating by rememberSaveable { mutableStateOf<String?>(null) }
    val hasPools = pools.any { it.exercises.isNotEmpty() }
    // Derived rather than stored: pools load asynchronously and may arrive after the dialog opens.
    val showLibrary = libraryRequested || !hasPools

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (showLibrary) "從動作庫選擇" else "新增動作") },
                    navigationIcon = {
                        if (showLibrary && hasPools) {
                            IconButton(onClick = { libraryRequested = false }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "回到動作池")
                            }
                        } else {
                            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "關閉") }
                        }
                    },
                    actions = {
                        // The library has its own row for this; pools can be long, so keep it in reach.
                        if (!showLibrary) {
                            IconButton(onClick = { creating = "" }) {
                                Icon(Icons.Filled.Add, contentDescription = "建立新動作")
                            }
                        }
                    },
                )
            },
        ) { padding ->
            if (showLibrary) {
                ExerciseList(
                    exercises = library,
                    onClick = onPick,
                    modifier = Modifier.padding(padding),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    onCreate = { creating = it },
                    muscleFilter = muscleFilter,
                    onMuscleFilterChange = onMuscleFilterChange,
                )
                return@Scaffold
            }
            LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 16.dp)) {
                pools.filter { it.exercises.isNotEmpty() }.forEach { pool ->
                    item(key = "header-${pool.id}") {
                        Text(
                            if (pool.isShared) "${pool.name}（共用）" else pool.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(pool.exercises, key = { "${pool.id}-${it.id}" }) { item ->
                        val added = item.exercise.id in addedExerciseIds
                        ListItem(
                            headlineContent = {
                                Text(
                                    item.exercise.name,
                                    color = if (added) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                )
                            },
                            supportingContent = { Text(item.exercise.equipment.label) },
                            trailingContent = if (added) {
                                { Text("已加入", style = MaterialTheme.typography.labelMedium) }
                            } else {
                                null
                            },
                            modifier = Modifier.clickable(enabled = !added) { onPick(item.exercise) },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
                item(key = "library") {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        TextButton(onClick = { libraryRequested = true }) {
                            Icon(Icons.Filled.Search, contentDescription = null)
                            Text("從動作庫選其他動作")
                        }
                        TextButton(onClick = { creating = "" }) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Text("建立新動作")
                        }
                    }
                }
            }
        }
    }

    creating?.let { initialName ->
        AddExerciseDialog(
            initialName = initialName,
            existing = library,
            onDismiss = { creating = null },
            onConfirm = { name, muscle, equipment ->
                creating = null
                onCreate(name, muscle, equipment)
            },
            onUseExisting = {
                creating = null
                onPick(it)
            },
            deleted = deletedExercises,
            onRestore = {
                creating = null
                onRestore.invoke(it)
            }
        )
    }
}
