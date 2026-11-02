package com.fitnessapp.ui.workout

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.SessionExercise
import com.fitnessapp.ui.common.formatDateTime
import com.fitnessapp.ui.common.formatDuration
import com.fitnessapp.ui.common.formatVolume
import com.fitnessapp.ui.readiness.ReadinessBanner
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
    onBack: () -> Unit,
    /** After the workout is finished with sets logged. */
    onFinished: () -> Unit,
    onOpenExercise: (String) -> Unit,
    viewModel: WorkoutViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val pools by viewModel.pools.collectAsStateWithLifecycle()
    val restState by viewModel.restTimerState.collectAsStateWithLifecycle()
    val readiness by viewModel.readinessState.collectAsStateWithLifecycle()

    when (val s = state) {
        WorkoutUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        WorkoutUiState.NotFound -> LaunchedEffect(Unit) { onBack() }
        is WorkoutUiState.Ready -> WorkoutContent(
            detail = s.detail,
            exercises = exercises,
            pools = pools,
            restState = restState,
            readiness = readiness,
            viewModel = viewModel,
            onBack = onBack,
            onFinished = onFinished,
            onOpenExercise = onOpenExercise,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutContent(
    detail: SessionDetail,
    exercises: List<Exercise>,
    pools: List<ProgramDay>?,
    restState: RestTimer.State?,
    readiness: WorkoutReadiness?,
    viewModel: WorkoutViewModel,
    onBack: () -> Unit,
    onFinished: () -> Unit,
    onOpenExercise: (String) -> Unit,
) {
    val session = detail.session
    // An empty, in-progress workout opens straight on the picker so the first exercise is one tap away.
    var showPicker by rememberSaveable { mutableStateOf(session.isActive && detail.exercises.isEmpty()) }
    var showFinish by rememberSaveable { mutableStateOf(false) }
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LoggedSet?>(null) }
    var editingSetup by remember { mutableStateOf<SetupEdit?>(null) }
    val context = LocalContext.current
    var pendingRemove by remember { mutableStateOf<SessionExercise?>(null) }
    val review by viewModel.review.collectAsStateWithLifecycle()
    val syncResult by viewModel.syncResult.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val muscleFilter by viewModel.muscleFilter.collectAsStateWithLifecycle()
    val deletedExercises by viewModel.deletedExercises.collectAsStateWithLifecycle()

    // Saved with 完成; a finished workout's note can be edited and saved again.
    var note by rememberSaveable(session.id) { mutableStateOf(session.note) }
    val noteChanged = note.trim() != session.note
    var showDiscardNote by rememberSaveable { mutableStateOf(false) }
    val leave = {
        when {
            // Keep a draft typed mid-workout for when the workout is reopened.
            session.isActive -> {
                if (noteChanged) viewModel.saveNote(note)
                onBack()
            }
            noteChanged -> showDiscardNote = true
            else -> onBack()
        }
    }
    BackHandler(onBack = leave)

    // Training time with pauses left out; it stands still while paused.
    val elapsedSeconds by produceState(0L, session) {
        while (true) {
            value = session.activeMillis() / 1000
            if (!session.isActive || session.isPaused) break
            delay(1_000)
        }
    }
    // Same as the 總量 on the home screen: warm-ups left out, levels count as 0.
    val volumeKg = remember(detail.exercises) {
        detail.exercises.sumOf { exercise -> exercise.sets.filter { !it.isWarmup }.sumOf { it.weightKg * it.reps } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        if (session.isActive) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${if (session.isPaused) "已暫停" else "訓練中"} · ${formatDuration(elapsedSeconds)}" +
                                        " · ${formatVolume(volumeKg)} kg",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (session.isPaused) MaterialTheme.colorScheme.tertiary else Color.Unspecified,
                                    maxLines = 1,
                                )
                                IconButton(
                                    onClick = if (session.isPaused) viewModel::resume else viewModel::pause,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        if (session.isPaused) Icons.Filled.PlayArrow else PauseIcon,
                                        contentDescription = if (session.isPaused) "繼續計時" else "暫停計時",
                                        tint = if (session.isPaused) MaterialTheme.colorScheme.tertiary else LocalContentColor.current,
                                    )
                                }
                            }
                        } else {
                            Text(formatDateTime(session.startedAt))
                        }
                        session.title?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (session.isActive) {
                        TextButton(onClick = { showFinish = true }) { Text("完成") }
                    } else if (noteChanged) {
                        TextButton(onClick = { viewModel.saveNote(note) }) { Text("完成") }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("刪除這次訓練") },
                                onClick = {
                                    menuOpen = false
                                    showDiscard = true
                                },
                            )
                        }
                    }
                },
            )
        },
        // Stays available while resting; the scaffold lifts it above the rest timer bar.
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showPicker = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("新增動作") },
            )
        },
        bottomBar = {
            restState?.let {
                RestTimerBar(
                    state = it,
                    onAdjust = viewModel::adjustRest,
                    onSkip = viewModel::skipRest,
                )
            }
        },
    ) { padding ->
        val banner: (@Composable () -> Unit)? = readiness?.takeIf { session.isActive }?.let { r ->
            { ReadinessBanner(r.readiness, r.overridden, viewModel::setReadinessOverridden) }
        }
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            banner?.let { item(key = "readiness") { it() } }
            if (detail.exercises.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "點右下角「新增動作」開始記錄",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        textAlign = TextAlign.Center,
                    )
                }
            }
            itemsIndexed(detail.exercises, key = { _, se -> se.id }) { index, sessionExercise ->
                ExerciseCard(
                    sessionExercise = sessionExercise,
                    isFirst = index == 0,
                    isLast = index == detail.exercises.lastIndex,
                    isActive = session.isActive,
                    reduceWeights = readiness?.reduceWeights == true,
                    suppressAdvice = readiness?.suppressAdvice == true,
                    onMove = { viewModel.moveExercise(sessionExercise.id, it) },
                    onLogSet = { v, unit, r, rpe, warmup -> viewModel.logSet(sessionExercise.id, v, unit, r, rpe, warmup) },
                    onChangeSetup = { viewModel.changeSetup(sessionExercise.id, it) },
                    onEditSetup = { editingSetup = SetupEdit(sessionExercise, it) },
                    onEditSet = { editing = it },
                    onOpenExercise = { onOpenExercise(sessionExercise.exercise.id) },
                    onRemove = {
                        if (sessionExercise.sets.isEmpty()) viewModel.removeExercise(sessionExercise.id)
                        else pendingRemove = sessionExercise
                    },
                )
            }
            review?.takeIf { !session.isActive }?.let { r ->
                item(key = "review") {
                    WorkoutReviewCard(
                        review = r,
                        session = session,
                        syncResult = syncResult,
                        syncing = syncing,
                        onSync = viewModel::syncToHealth,
                    )
                }
            }
            item(key = "note") { WorkoutNoteField(note, onNoteChange = { note = it }) }
        }
    }

    if (showDiscardNote) {
        AlertDialog(
            onDismissRequest = { showDiscardNote = false },
            title = { Text("放棄修改？") },
            text = { Text("感受的修改還沒按「完成」儲存。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardNote = false
                    onBack()
                }) { Text("放棄") }
            },
            dismissButton = { TextButton(onClick = { showDiscardNote = false }) { Text("繼續編輯") } },
        )
    }

    if (showPicker && pools != null) {
        PoolPickerDialog(
            pools = pools,
            addedExerciseIds = detail.exercises.map { it.exercise.id }.toSet(),
            library = exercises,
            onPick = {
                viewModel.addExercise(it)
                showPicker = false
            },
            onCreate = { name, muscle, equipment ->
                viewModel.createExercise(name, muscle, equipment)
                showPicker = false
            },
            onDismiss = { showPicker = false },
            muscleFilter = muscleFilter,
            onMuscleFilterChange = viewModel::setMuscleFilter,
            deletedExercises = deletedExercises,
            onRestore = {
                viewModel.restoreExercise(it)
                showPicker = false
            },
        )
    }

    if (showFinish) {
        val hasSets = detail.exercises.any { it.sets.isNotEmpty() }
        AlertDialog(
            onDismissRequest = { showFinish = false },
            title = { Text(if (hasSets) "完成訓練？" else "沒有記錄任何組") },
            text = { Text(if (hasSets) "訓練時間 ${formatDuration(elapsedSeconds)}" else "要直接捨棄這次訓練嗎？") },
            confirmButton = {
                TextButton(onClick = {
                    showFinish = false
                    if (hasSets) viewModel.finish(note, onFinished) else viewModel.discard(onBack)
                }) { Text(if (hasSets) "完成" else "捨棄") }
            },
            dismissButton = { TextButton(onClick = { showFinish = false }) { Text("繼續訓練") } },
        )
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            title = { Text("刪除這次訓練？") },
            text = { Text("所有記錄的組數都會被刪除。") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    viewModel.discard(onBack)
                }) { Text("刪除") }
            },
            dismissButton = { TextButton(onClick = { showDiscard = false }) { Text("取消") } },
        )
    }

    pendingRemove?.let { se ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("移除「${se.exercise.name}」？") },
            text = { Text("已記錄的 ${se.sets.size} 組會一併移除。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.removeExercise(se.id)
                    pendingRemove = null
                }) { Text("移除") }
            },
            dismissButton = { TextButton(onClick = { pendingRemove = null }) { Text("取消") } },
        )
    }

    editingSetup?.let { edit ->
        SetupEditorDialog(
            exerciseId = edit.sessionExercise.exercise.id,
            setup = edit.setup,
            onDismiss = { editingSetup = null },
            onSave = {
                viewModel.saveSetup(edit.sessionExercise.id, it)
                editingSetup = null
            },
            onDelete = edit.setup?.takeIf { it.id != EquipmentSetup.defaultId(it.exerciseId) }?.let { setup ->
                {
                    viewModel.deleteSetup(setup) { deleted ->
                        if (deleted) {
                            editingSetup = null
                        } else {
                            Toast.makeText(context, "這個器材已經有紀錄，無法刪除；可以改名或改用其他器材", Toast.LENGTH_LONG).show()
                        }
                    }
                }
            },
        )
    }

    editing?.let { set ->
        EditSetDialog(
            set = set,
            maxLevel = detail.exercises.firstOrNull { se -> se.sets.any { it.id == set.id } }?.setup?.maxLevel,
            onDismiss = { editing = null },
            onSave = { v, unit, r, rpe, warmup ->
                viewModel.updateSet(set, v, unit, r, rpe, warmup)
                editing = null
            },
            onDelete = {
                viewModel.deleteSet(set)
                editing = null
            },
        )
    }
}

/** The setup editor for [sessionExercise]; a null [setup] creates a new one. */
private data class SetupEdit(val sessionExercise: SessionExercise, val setup: EquipmentSetup?)

/** Material's pause icon, which material-icons-core doesn't include. */
private val PauseIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Pause", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 19f)
                horizontalLineToRelative(4f)
                verticalLineTo(5f)
                horizontalLineTo(6f)
                close()
                moveTo(14f, 5f)
                verticalLineToRelative(14f)
                horizontalLineToRelative(4f)
                verticalLineTo(5f)
                close()
            }
        }
        .build()
}
