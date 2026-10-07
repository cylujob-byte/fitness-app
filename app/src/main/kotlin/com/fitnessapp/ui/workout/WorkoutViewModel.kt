package com.fitnessapp.ui.workout

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.repository.ExerciseRepository
import com.fitnessapp.core.domain.repository.WorkoutRepository
import com.fitnessapp.ui.navigation.WorkoutRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface WorkoutUiState {
    data object Loading : WorkoutUiState
    data object NotFound : WorkoutUiState
    data class Ready(val detail: SessionDetail) : WorkoutUiState
}

@HiltViewModel
class WorkoutViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutRepository: WorkoutRepository,
    exerciseRepository: ExerciseRepository,
    private val restTimer: RestTimer,
) : ViewModel() {

    private val sessionId = savedStateHandle.toRoute<WorkoutRoute>().sessionId

    val uiState: StateFlow<WorkoutUiState> = workoutRepository.observeSessionDetail(sessionId)
        .map { if (it == null) WorkoutUiState.NotFound else WorkoutUiState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUiState.Loading)

    val exercises: StateFlow<List<Exercise>> = exerciseRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val restTimerState: StateFlow<RestTimer.State?> = restTimer.state

    fun addExercise(exercise: Exercise) = launch { workoutRepository.addExercise(sessionId, exercise.id) }

    fun removeExercise(sessionExerciseId: String) = launch { workoutRepository.removeSessionExercise(sessionExerciseId) }

    fun logSet(sessionExerciseId: String, weightKg: Double, reps: Int, rpe: Double?) = launch {
        workoutRepository.addSet(sessionExerciseId, weightKg, reps, rpe)
        val active = (uiState.value as? WorkoutUiState.Ready)?.detail?.session?.isActive == true
        if (active) restTimer.start(RestTimer.DEFAULT_REST_SECONDS)
    }

    fun updateSet(set: LoggedSet, weightKg: Double, reps: Int, rpe: Double?) =
        launch { workoutRepository.updateSet(set.id, weightKg, reps, rpe) }

    fun deleteSet(set: LoggedSet) = launch { workoutRepository.deleteSet(set.id) }

    fun finish(onDone: () -> Unit) = launch {
        workoutRepository.finishSession(sessionId)
        restTimer.cancel()
        onDone()
    }

    fun discard(onDone: () -> Unit) = launch {
        workoutRepository.deleteSession(sessionId)
        restTimer.cancel()
        onDone()
    }

    fun adjustRest(deltaSeconds: Int) = restTimer.adjust(deltaSeconds)
    fun skipRest() = restTimer.cancel()

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
