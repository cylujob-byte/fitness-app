package com.fitnessapp.ui.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fitnessapp.core.domain.calc.Readiness
import com.fitnessapp.core.domain.calc.ReadinessLevel
import com.fitnessapp.core.domain.calc.WorkoutReview
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.core.domain.repository.ExerciseRepository
import com.fitnessapp.core.domain.repository.HealthRepository
import com.fitnessapp.core.domain.repository.HealthSyncResult
import com.fitnessapp.core.domain.repository.ProgramRepository
import com.fitnessapp.core.domain.repository.WorkoutHealthSync
import com.fitnessapp.core.domain.repository.WorkoutRepository
import com.fitnessapp.ui.navigation.WorkoutRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WorkoutReadiness(val readiness: Readiness, val overridden: Boolean) {
    /** Lower the first set's prefilled weight. */
    val reduceWeights: Boolean get() = !overridden && readiness.level == ReadinessLevel.POOR

    /** Hide the weight-increase advice. */
    val suppressAdvice: Boolean get() = !overridden
}

sealed interface WorkoutUiState {
    data object Loading : WorkoutUiState
    data object NotFound : WorkoutUiState
    data class Ready(val detail: SessionDetail) : WorkoutUiState
}

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val workoutRepository: WorkoutRepository,
    private val exerciseRepository: ExerciseRepository,
    programRepository: ProgramRepository,
    private val restTimer: RestTimer,
    healthRepository: HealthRepository,
    private val healthSync: WorkoutHealthSync,
) : ViewModel() {

    private val sessionId = savedStateHandle.toRoute<WorkoutRoute>().sessionId

    val uiState: StateFlow<WorkoutUiState> = workoutRepository.observeSessionDetail(sessionId)
        .map { if (it == null) WorkoutUiState.NotFound else WorkoutUiState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUiState.Loading)

    /** Only computed once the workout is finished. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val review: StateFlow<WorkoutReview?> = uiState
        .map { (it as? WorkoutUiState.Ready)?.detail?.session?.isActive == false }
        .distinctUntilChanged()
        .flatMapLatest { finished -> if (finished) workoutRepository.observeReview(sessionId) else flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The outcome of the last sync tried on this screen, to explain a failure; null if none was. */
    private val _syncResult = MutableStateFlow<HealthSyncResult?>(null)
    val syncResult: StateFlow<HealthSyncResult?> = _syncResult.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    val exercises: StateFlow<List<Exercise>> = exerciseRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deletedExercises: StateFlow<List<Exercise>> = exerciseRepository.observeDeleted()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * The session's program day pool followed by its program's shared pools; empty for a free
     * workout, null while loading.
     */
    val pools: StateFlow<List<ProgramDay>?> = combine(
        workoutRepository.observeSessionDetail(sessionId).map { it?.session?.programDayId }.distinctUntilChanged(),
        programRepository.observePrograms(),
    ) { dayId, programs ->
        if (dayId == null) return@combine emptyList<ProgramDay>()
        val program = programs.firstOrNull { p -> p.days.any { it.id == dayId } } ?: return@combine emptyList<ProgramDay>()
        program.days.filter { it.id == dayId } + program.sharedPools
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val restTimerState: StateFlow<RestTimer.State?> = restTimer.state

    private val readiness = MutableStateFlow<Readiness?>(null)

    /** Set when the user chooses to train as usual despite today's readiness. */
    private val readinessOverridden = savedStateHandle.getStateFlow(KEY_READINESS_OVERRIDDEN, false)

    /** How today's readiness shapes this workout; only for an in-progress session with a calibrated baseline. */
    val readinessState: StateFlow<WorkoutReadiness?> = combine(readiness, readinessOverridden) { r, overridden ->
        r?.takeIf { it.isCalibrated && it.level != ReadinessLevel.GOOD }?.let { WorkoutReadiness(it, overridden) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val session = workoutRepository.observeSessionDetail(sessionId).filterNotNull().first().session
            if (session.isActive) readiness.value = healthRepository.readiness(session.startedAt)
        }
    }

    fun setReadinessOverridden(overridden: Boolean) {
        savedStateHandle[KEY_READINESS_OVERRIDDEN] = overridden
    }

    fun addExercise(exercise: Exercise) = launch { workoutRepository.addExercise(sessionId, exercise.id) }

    /** Puts a deleted exercise back in the library and adds it to this workout. */
    fun restoreExercise(exercise: Exercise) = launch {
        exerciseRepository.restore(exercise.id)
        workoutRepository.addExercise(sessionId, exercise.id)
    }

    /** Adds a new exercise to the library and to this workout; program pools are left alone. */
    fun createExercise(name: String, muscleGroup: MuscleGroup, equipment: Equipment) = launch {
        val exercise = exerciseRepository.add(name, muscleGroup, equipment)
        workoutRepository.addExercise(sessionId, exercise.id)
    }

    fun removeExercise(sessionExerciseId: String) = launchEdit { workoutRepository.removeSessionExercise(sessionExerciseId) }

    fun moveExercise(sessionExerciseId: String, delta: Int) =
        launch { workoutRepository.moveSessionExercise(sessionExerciseId, delta) }

    fun logSet(sessionExerciseId: String, value: Double, unit: WeightUnit, reps: Int, rpe: Double?, isWarmup: Boolean) = launchEdit {
        workoutRepository.addSet(sessionExerciseId, value, unit, reps, rpe, isWarmup)
        val active = (uiState.value as? WorkoutUiState.Ready)?.detail?.session?.isActive == true
        if (active) restTimer.start(RestTimer.DEFAULT_REST_SECONDS)
    }

    fun updateSet(set: LoggedSet, value: Double, unit: WeightUnit, reps: Int, rpe: Double?, isWarmup: Boolean) =
        launchEdit { workoutRepository.updateSet(set.id, value, unit, reps, rpe, isWarmup) }

    fun changeSetup(sessionExerciseId: String, setup: EquipmentSetup) =
        launch { workoutRepository.changeSetup(sessionExerciseId, setup.id) }

    fun deleteSetup(setup: EquipmentSetup, onResult: (Boolean) -> Unit) =
        launch { onResult(exerciseRepository.deleteSetup(setup)) }

    /** Saves the setup; a newly created one is switched to right away. */
    fun saveSetup(sessionExerciseId: String, setup: EquipmentSetup) = launch {
        val id = exerciseRepository.saveSetup(setup)
        if (setup.id.isBlank()) workoutRepository.changeSetup(sessionExerciseId, id)
    }

    fun deleteSet(set: LoggedSet) = launchEdit { workoutRepository.deleteSet(set.id) }

    /** Saves the note, then writes the workout to Health Connect before leaving. */
    fun finish(note: String, onDone: () -> Unit) = launch {
        workoutRepository.finishSession(sessionId, note)
        restTimer.cancel()
        healthSync.sync(sessionId)
        onDone()
    }

    fun saveNote(note: String) = launch { workoutRepository.saveNote(sessionId, note) }

    fun pause() = launch { workoutRepository.pauseSession(sessionId) }

    fun resume() = launch { workoutRepository.resumeSession(sessionId) }

    fun syncToHealth() = launch {
        _syncing.value = true
        _syncResult.value = healthSync.sync(sessionId)
        _syncing.value = false
    }

    fun discard(onDone: () -> Unit) = launch {
        workoutRepository.deleteSession(sessionId)
        restTimer.cancel()
        healthSync.remove(sessionId)
        onDone()
    }

    fun adjustRest(deltaSeconds: Int) = restTimer.adjust(deltaSeconds)
    fun skipRest() = restTimer.cancel()

    private val _muscleFilter = MutableStateFlow<MuscleGroup?>(null)
    val muscleFilter: StateFlow<MuscleGroup?> = _muscleFilter.asStateFlow()

    fun setMuscleFilter(group: MuscleGroup?) {
        _muscleFilter.value = group
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    /** A change to the sets; a finished workout that was synced is written to Health Connect again. */
    private fun launchEdit(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            if ((uiState.value as? WorkoutUiState.Ready)?.detail?.session?.isActive == false) {
                healthSync.resyncIfSynced(sessionId)
            }
        }
    }

    private companion object {
        const val KEY_READINESS_OVERRIDDEN = "readinessOverridden"
    }
}
