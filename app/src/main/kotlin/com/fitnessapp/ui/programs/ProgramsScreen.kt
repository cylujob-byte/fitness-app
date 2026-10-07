package com.fitnessapp.ui.programs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramTemplate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgramsScreen(
    onOpenProgram: (String) -> Unit,
    viewModel: ProgramsViewModel = hiltViewModel(),
) {
    val programs by viewModel.programs.collectAsStateWithLifecycle()
    var showNew by rememberSaveable { mutableStateOf(false) }
    var showBlank by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("課表") }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNew = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("新增課表") },
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ) { padding ->
        val list = programs ?: return@Scaffold
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (list.isEmpty()) {
                item {
                    Text(
                        "還沒有課表。點右下角「新增課表」，從範本開始最快。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(list, key = { it.id }) { program ->
                ProgramCard(
                    program = program,
                    onClick = { onOpenProgram(program.id) },
                    onActivate = { viewModel.setActive(program, true) },
                )
            }
        }
    }

    if (showNew) {
        ModalBottomSheet(
            onDismissRequest = { showNew = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            NewProgramSheet(
                templates = viewModel.templates,
                onPickTemplate = {
                    showNew = false
                    viewModel.createFromTemplate(it, onOpenProgram)
                },
                onBlank = {
                    showNew = false
                    showBlank = true
                },
            )
        }
    }

    if (showBlank) {
        BlankProgramDialog(
            onDismiss = { showBlank = false },
            onCreate = { name ->
                showBlank = false
                viewModel.createBlank(name, onOpenProgram)
            },
        )
    }
}

@Composable
private fun ProgramCard(program: Program, onClick: () -> Unit, onActivate: () -> Unit) {
    Card(
        onClick = onClick,
        colors = if (program.isActive) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row {
                Text(program.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (program.isActive) {
                    Text("目前課表", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "${program.trainingDays.size} 個訓練日" +
                    program.sharedPools.joinToString("") { " · 共用：${it.name}" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                program.trainingDays.joinToString(" / ") { it.name }.ifEmpty { "尚未安排訓練日" },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (!program.isActive) {
                TextButton(onClick = onActivate, contentPadding = PaddingValues(0.dp)) { Text("設為目前課表") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewProgramSheet(
    templates: List<ProgramTemplate>,
    onPickTemplate: (ProgramTemplate) -> Unit,
    onBlank: () -> Unit,
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            Text(
                "從範本開始",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        items(templates, key = { it.id }) { template ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onPickTemplate(template) }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(template.name, style = MaterialTheme.typography.titleSmall)
                Text(template.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    template.days.forEach { day ->
                        AssistChip(onClick = { onPickTemplate(template) }, label = { Text(day.name) })
                    }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp))
        }
        item {
            TextButton(onClick = onBlank, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("從空白課表開始")
            }
        }
    }
}

@Composable
private fun BlankProgramDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增空白課表") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("課表名稱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) { Text("建立") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
