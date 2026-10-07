package com.fitnessapp.ui.programs

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.repository.ExerciseRepository
import com.fitnessapp.core.domain.repository.ProgramRepository
import com.fitnessapp.ui.navigation.ProgramEditorRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ProgramEditorUiState {
    data object Loading : ProgramEditorUiState
    data object NotFound : ProgramEditorUiState
    data class Ready(val program: Program) : ProgramEditorUiState
}

@HiltViewModel
class ProgramEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val programRepository: ProgramRepository,
    exerciseRepository: ExerciseRepository,
) : ViewModel() {

    private val programId = savedStateHandle.toRoute<ProgramEditorRoute>().programId

    val uiState: StateFlow<ProgramEditorUiState> = programRepository.observeProgram(programId)
        .map { if (it == null) ProgramEditorUiState.NotFound else ProgramEditorUiState.Ready(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgramEditorUiState.Loading)

    val exercises: StateFlow<List<Exercise>> = exerciseRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun rename(name: String) = launch { programRepository.renameProgram(programId, name) }
    fun setActive(active: Boolean) = launch { programRepository.setActive(programId, active) }
    fun delete(onDone: () -> Unit) = launch {
        programRepository.deleteProgram(programId)
        onDone()
    }

    fun addDay(name: String, isShared: Boolean) = launch { programRepository.addDay(programId, name, isShared) }
    fun renameDay(dayId: String, name: String) = launch { programRepository.renameDay(dayId, name) }
    fun deleteDay(dayId: String) = launch { programRepository.deleteDay(dayId) }

    /** Makes the pool of [day] exactly [exerciseIds]: adds the new ones, removes the unchecked ones. */
    fun setPool(day: ProgramDay, exerciseIds: Set<String>) = launch {
        day.exercises.filter { it.exercise.id !in exerciseIds }.forEach { programRepository.removeFromPool(it.id) }
        val existing = day.exercises.map { it.exercise.id }.toSet()
        exerciseIds.filter { it !in existing }.forEach { programRepository.addToPool(day.id, it) }
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }
}
