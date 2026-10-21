package com.fitnessapp.ui.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitnessapp.core.domain.calc.Readiness
import com.fitnessapp.core.domain.calc.TrainingCalendar
import com.fitnessapp.core.domain.model.BodyWeight
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.core.domain.model.WorkoutSession
import com.fitnessapp.core.domain.repository.BodyWeightRepository
import com.fitnessapp.core.domain.repository.HealthAvailability
import com.fitnessapp.core.domain.repository.HealthRepository
import com.fitnessapp.core.domain.repository.ProgramRepository
import com.fitnessapp.core.domain.repository.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val activeSession: WorkoutSession? = null,
    val program: Program? = null,
    /** Start time of the last session per program day ID. */
    val lastTrained: Map<String, Long> = emptyMap(),
    val history: List<SessionSummary> = emptyList(),
    /** Minutes trained per day, for the calendar's colors. */
    val minutesByDay: Map<LocalDate, Int> = emptyMap(),
    /** Finished workouts per day, newest first. */
    val sessionsByDay: Map<LocalDate, List<SessionSummary>> = emptyMap(),
)

/** Null [availability] while it's being checked; null [readiness] while it's being read. */
data class HealthUiState(
    val availability: HealthAvailability? = null,
    val readiness: Readiness? = null,
    /** Permissions not granted yet; workouts can't be synced while any write permission is missing. */
    val missingPermissions: Set<String> = emptySet(),
    /** Android stops showing the permission dialog after it's denied twice; then only settings can grant it. */
    val askInSettings: Boolean = false,
)

sealed interface HealthPermissionEvent {
    data class Request(val permissions: Set<String>) : HealthPermissionEvent
    data object OpenSettings : HealthPermissionEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val workoutRepository: WorkoutRepository,
    programRepository: ProgramRepository,
    private val healthRepository: HealthRepository,
    private val bodyWeightRepository: BodyWeightRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        workoutRepository.observeActiveSession(),
        programRepository.observeActiveProgram(),
        workoutRepository.observeLastTrainedByDay(),
        workoutRepository.observeSummaries(),
    ) { active, program, lastTrained, summaries ->
        val finished = summaries.filter { it.endedAt != null }
        val zone = ZoneId.systemDefault()

        HomeUiState(
            loading = false,
            activeSession = active,
            program = program,
            lastTrained = lastTrained,
            history = finished,
            minutesByDay = TrainingCalendar.minutesByDay(finished, zone),
            sessionsByDay = finished.groupBy { it.startDate(zone) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    val bodyWeight: StateFlow<BodyWeight?> = bodyWeightRepository.observeLatest()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _health = MutableStateFlow(HealthUiState())
    val health: StateFlow<HealthUiState> = _health.asStateFlow()

    private val _permissionEvents = Channel<HealthPermissionEvent>(Channel.BUFFERED)
    val permissionEvents: Flow<HealthPermissionEvent> = _permissionEvents.receiveAsFlow()

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var denials: Int
        get() = prefs.getInt(KEY_DENIALS, 0)
        set(value) = prefs.edit().putInt(KEY_DENIALS, value).apply()

    private var healthJob: Job? = null

    /**
     * Re-reads Health Connect; called whenever the screen resumes, since Samsung Health syncs in
     * the background. The first time after the app starts, asks for any missing permissions.
     */
    fun refreshHealth() {
        healthJob?.cancel()
        healthJob = viewModelScope.launch {
            val availability = healthRepository.availability()
            val missing = healthRepository.missingPermissions()
            // Granted in Health Connect settings, or the dialog works again.
            if (missing.isEmpty()) denials = 0
            _health.value = _health.value.copy(
                availability = availability,
                missingPermissions = missing,
                askInSettings = missing.isNotEmpty() && denials >= MAX_DENIALS,
            )
            if (missing.isNotEmpty() && !promptedThisLaunch) {
                promptedThisLaunch = true
                if (denials < MAX_DENIALS) _permissionEvents.send(HealthPermissionEvent.Request(healthRepository.permissions))
            }
            if (availability == HealthAvailability.READY) {
                _health.value = _health.value.copy(readiness = healthRepository.readiness(System.currentTimeMillis()))
            }
        }
    }

    fun requestHealthPermissions() {
        viewModelScope.launch {
            _permissionEvents.send(
                if (denials >= MAX_DENIALS) HealthPermissionEvent.OpenSettings
                else HealthPermissionEvent.Request(healthRepository.permissions),
            )
        }
    }

    fun onPermissionResult(granted: Set<String>) {
        denials = if (granted.containsAll(healthRepository.permissions)) 0 else denials + 1
        refreshHealth()
    }

    fun addBodyWeight(value: Double, unit: WeightUnit) {
        viewModelScope.launch { bodyWeightRepository.add(value, unit) }
    }

    fun startFreeWorkout(onStarted: (String) -> Unit) {
        viewModelScope.launch { onStarted(workoutRepository.startOrResumeSession()) }
    }

    fun startDayWorkout(day: ProgramDay, onStarted: (String) -> Unit) {
        viewModelScope.launch { onStarted(workoutRepository.startDayWorkout(day)) }
    }

    private companion object {
        const val PREFS = "health"
        const val KEY_DENIALS = "permissionDenials"
        const val MAX_DENIALS = 2

        /** Once per process, i.e. each time the app is opened. */
        var promptedThisLaunch = false
    }
}
