package com.fitnessapp.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WorkoutSession
import com.fitnessapp.core.domain.repository.ProgramRepository
import com.fitnessapp.core.domain.repository.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val activeSession: WorkoutSession? = null,
    val program: Program? = null,
    /** Start time of the last session per program day ID. */
    val lastTrained: Map<String, Long> = emptyMap(),
    val history: List<SessionSummary> = emptyList(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    programRepository: ProgramRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        workoutRepository.observeActiveSession(),
        programRepository.observeActiveProgram(),
        workoutRepository.observeLastTrainedByDay(),
        workoutRepository.observeSummaries(),
    ) { active, program, lastTrained, summaries ->
        HomeUiState(
            loading = false,
            activeSession = active,
            program = program,
            lastTrained = lastTrained,
            history = summaries.filter { it.endedAt != null },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun startFreeWorkout(onStarted: (String) -> Unit) {
        viewModelScope.launch { onStarted(workoutRepository.startOrResumeSession()) }
    }

    fun startDayWorkout(day: ProgramDay, onStarted: (String) -> Unit) {
        viewModelScope.launch { onStarted(workoutRepository.startDayWorkout(day)) }
    }
}
