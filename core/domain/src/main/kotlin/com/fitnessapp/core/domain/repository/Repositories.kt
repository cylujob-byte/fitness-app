package com.fitnessapp.core.domain.repository

import com.fitnessapp.core.domain.calc.ExerciseProgress
import com.fitnessapp.core.domain.calc.Readiness
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.ProgramTemplate
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    fun observeAll(): Flow<List<Exercise>>
    suspend fun add(name: String, muscleGroup: MuscleGroup, equipment: Equipment): Exercise
    suspend fun delete(id: String)

    /** Inserts any built-in exercises that aren't in the database yet. */
    suspend fun ensureSeeded()
}

interface WorkoutRepository {
    fun observeSummaries(): Flow<List<SessionSummary>>
    fun observeActiveSession(): Flow<WorkoutSession?>
    fun observeSessionDetail(sessionId: String): Flow<SessionDetail?>

    /** Returns the in-progress session if there is one, otherwise starts a new free-form session. */
    suspend fun startOrResumeSession(): String

    /**
     * Returns the in-progress session if there is one, otherwise starts an empty session for [day];
     * exercises are then added one at a time from the day's pool as the gym allows.
     */
    suspend fun startDayWorkout(day: ProgramDay): String

    /** Start time of the most recent session per program day ID. */
    fun observeLastTrainedByDay(): Flow<Map<String, Long>>

    fun observeExerciseProgress(exerciseId: String): Flow<ExerciseProgress>

    suspend fun finishSession(sessionId: String)
    suspend fun deleteSession(sessionId: String)

    suspend fun addExercise(sessionId: String, exerciseId: String)
    suspend fun removeSessionExercise(sessionExerciseId: String)

    /** Moves an exercise within its session by [delta] positions (negative = earlier). */
    suspend fun moveSessionExercise(sessionExerciseId: String, delta: Int)

    suspend fun addSet(sessionExerciseId: String, weightKg: Double, reps: Int, rpe: Double?)
    suspend fun updateSet(setId: String, weightKg: Double, reps: Int, rpe: Double?)
    suspend fun deleteSet(setId: String)
}

interface ProgramRepository {
    fun observePrograms(): Flow<List<Program>>
    fun observeProgram(programId: String): Flow<Program?>
    fun observeActiveProgram(): Flow<Program?>

    val templates: List<ProgramTemplate>
    suspend fun createFromTemplate(templateId: String): String

    /** Creates a program with one empty training day and an empty shared 核心 pool. */
    suspend fun createProgram(name: String): String
    suspend fun renameProgram(programId: String, name: String)
    suspend fun setActive(programId: String, active: Boolean)
    suspend fun deleteProgram(programId: String)

    suspend fun addDay(programId: String, name: String, isShared: Boolean = false)
    suspend fun renameDay(dayId: String, name: String)
    suspend fun deleteDay(dayId: String)

    /** Adds [exerciseId] to the pool unless it's already there. */
    suspend fun addToPool(dayId: String, exerciseId: String)
    suspend fun removeFromPool(poolExerciseId: String)
}

enum class HealthAvailability {
    /** Health Connect isn't supported on this device. */
    UNAVAILABLE,

    /** The Health Connect app needs to be installed or updated. */
    UPDATE_REQUIRED,

    /** None of [HealthRepository.permissions] has been granted yet. */
    NEEDS_PERMISSION,
    READY,
}

interface HealthRepository {
    /** Health Connect read permissions to request; readiness works with any subset. */
    val permissions: Set<String>

    suspend fun availability(): HealthAvailability

    /** Readiness for a workout starting at [at] (epoch millis); null when Health Connect isn't ready. */
    suspend fun readiness(at: Long): Readiness?
}
