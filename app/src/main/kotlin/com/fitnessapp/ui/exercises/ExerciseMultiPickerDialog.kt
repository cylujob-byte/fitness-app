package com.fitnessapp.ui.exercises

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.fitnessapp.core.domain.model.Exercise

/** Full-screen checklist; [onConfirm] receives the final selection. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseMultiPickerDialog(
    title: String,
    exercises: List<Exercise>,
    initiallySelected: Set<String>,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by rememberSaveable { mutableStateOf(initiallySelected.toList()) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "關閉") }
                    },
                    actions = {
                        TextButton(onClick = { onConfirm(selected.toSet()) }) { Text("完成（${selected.size}）") }
                    },
                )
            },
        ) { padding ->
            ExerciseList(
                exercises = exercises,
                onClick = { e -> selected = if (e.id in selected) selected - e.id else selected + e.id },
                modifier = Modifier.padding(padding),
                contentPadding = PaddingValues(bottom = 16.dp),
                selectedIds = selected.toSet(),
            )
        }
    }
}
