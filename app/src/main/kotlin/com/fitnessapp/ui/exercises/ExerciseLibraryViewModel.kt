package com.fitnessapp.ui.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.repository.ExerciseRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExerciseLibraryViewModel @Inject constructor(
    private val exerciseRepository: ExerciseRepository,
) : ViewModel() {

    val exercises: StateFlow<List<Exercise>> = exerciseRepository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deletedExercises: StateFlow<List<Exercise>> = exerciseRepository.observeDeleted()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(name: String, muscleGroup: MuscleGroup, equipment: Equipment) {
        viewModelScope.launch { exerciseRepository.add(name, muscleGroup, equipment) }
    }

    fun delete(exercise: Exercise) {
        viewModelScope.launch { exerciseRepository.delete(exercise.id) }
    }

    fun rename(exercise: Exercise, name: String) {
        viewModelScope.launch { exerciseRepository.rename(exercise.id, name) }
    }

    fun reorder(ids: List<String>) {
        viewModelScope.launch { exerciseRepository.reorder(ids) }
    }

    fun restore(exercise: Exercise) {
        viewModelScope.launch { exerciseRepository.restore(exercise.id) }
    }
}
