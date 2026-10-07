package com.fitnessapp.ui.exercises

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fitnessapp.core.domain.calc.ExerciseProgress
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.repository.ExerciseRepository
import com.fitnessapp.core.domain.repository.WorkoutRepository
import com.fitnessapp.ui.navigation.ExerciseDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ExerciseDetailUiState(
    val loading: Boolean = true,
    val exercise: Exercise? = null,
    val progress: ExerciseProgress? = null,
)

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    exerciseRepository: ExerciseRepository,
    workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val exerciseId = savedStateHandle.toRoute<ExerciseDetailRoute>().exerciseId

    val uiState: StateFlow<ExerciseDetailUiState> = combine(
        exerciseRepository.observeAll(),
        workoutRepository.observeExerciseProgress(exerciseId),
    ) { exercises, progress ->
        ExerciseDetailUiState(
            loading = false,
            exercise = exercises.firstOrNull { it.id == exerciseId },
            progress = progress,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExerciseDetailUiState())
}
