package com.fitnessapp.ui.exercises

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.ui.common.label

/** Searchable exercise list grouped by muscle group. Shared by the library tab and the workout picker. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExerciseList(
    exercises: List<Exercise>,
    onClick: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: ((Exercise) -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(bottom = 88.dp),
    /** When set, each row shows a checkbox reflecting membership in this set. */
    selectedIds: Set<String>? = null,
    /**
     * When set, the list starts with a row for creating a new exercise, named after the search
     * text. Hidden while an exercise with exactly that name exists.
     */
    onCreate: ((String) -> Unit)? = null,
    muscleFilter: MuscleGroup? = null,
    onMuscleFilterChange: ((MuscleGroup?) -> Unit)? = null
) {
    var query by rememberSaveable { mutableStateOf("") }
    var localMuscleFilter by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    val filter = if (onMuscleFilterChange != null) muscleFilter else localMuscleFilter
    val grouped = remember(exercises, query, filter) {
        exercises
            .filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
            .filter { filter == null || it.muscleGroup == filter }
            .groupBy { it.muscleGroup }
            .toSortedMap(compareBy { it.ordinal })
    }

    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("搜尋動作") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = "清除") }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),) {
            MuscleGroup.entries.forEach {
                FilterChip(
                    selected = filter == it,
                    onClick = {
                        val next = if (filter == it) null else it
                        if (onMuscleFilterChange != null) onMuscleFilterChange(next) else localMuscleFilter = next
                    },
                    label = { Text(it.label) }
                )
            }
        }
        LazyColumn(contentPadding = contentPadding) {
            val name = query.trim()
            if (onCreate != null && exercises.none { it.name.equals(name, ignoreCase = true) }) {
                item(key = "create") {
                    ListItem(
                        headlineContent = {
                            Text(
                                if (name.isEmpty()) "建立新動作" else "建立「$name」",
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        leadingContent = {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.combinedClickable(onClick = { onCreate(name) }),
                    )
                    HorizontalDivider()
                }
            }
            grouped.forEach { (muscle, list) ->
                stickyHeader(key = "header-${muscle.name}") {
                    Text(
                        muscle.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(list, key = { it.id }) { exercise ->
                    ListItem(
                        headlineContent = { Text(exercise.name) },
                        supportingContent = {
                            Text(exercise.equipment.label + if (exercise.isCustom) " · 自訂" else "")
                        },
                        trailingContent = selectedIds?.let { ids ->
                            { Checkbox(checked = exercise.id in ids, onCheckedChange = null) }
                        },
                        modifier = Modifier.combinedClickable(
                            onClick = { onClick(exercise) },
                            onLongClick = onLongClick?.let { { it(exercise) } },
                        ),
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
