package com.fitnessapp.ui.exercises

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fitnessapp.core.domain.calc.ExerciseProgress
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.LoadMode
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
    /** Setups with history, most recently used first. */
    val setups: List<EquipmentSetup> = emptyList(),
    val selected: EquipmentSetup? = null,
    /** Progress on [selected]. */
    val progress: ExerciseProgress? = null,
)

@HiltViewModel
class ExerciseDetailViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    exerciseRepository: ExerciseRepository,
    workoutRepository: WorkoutRepository,
) : ViewModel() {

    private val exerciseId = savedStateHandle.toRoute<ExerciseDetailRoute>().exerciseId
    private val selectedId = savedStateHandle.getStateFlow<String?>(KEY_SETUP, null)

    val uiState: StateFlow<ExerciseDetailUiState> = combine(
        exerciseRepository.observeAll(),
        exerciseRepository.observeSetups(exerciseId),
        workoutRepository.observeExerciseHistory(exerciseId),
        selectedId,
    ) { exercises, setups, history, selectedId ->
        val exercise = exercises.firstOrNull { it.id == exerciseId }
        val known = setups.associateBy { it.id }
        val used = history.reversed().map { it.setupId }.distinct().map { id ->
            known[id] ?: exercise?.let { EquipmentSetup.defaultFor(it) }?.takeIf { it.id == id }
                ?: EquipmentSetup(id, exerciseId, "已刪除的器材", LoadMode.WEIGHT)
        }
        val selected = used.firstOrNull { it.id == selectedId } ?: used.firstOrNull()
        ExerciseDetailUiState(
            loading = false,
            exercise = exercise,
            setups = used,
            selected = selected,
            progress = ExerciseProgress.from(history.filter { it.setupId == selected?.id }),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExerciseDetailUiState())

    fun select(setup: EquipmentSetup) {
        savedStateHandle[KEY_SETUP] = setup.id
    }

    private companion object {
        const val KEY_SETUP = "setup"
    }
}
