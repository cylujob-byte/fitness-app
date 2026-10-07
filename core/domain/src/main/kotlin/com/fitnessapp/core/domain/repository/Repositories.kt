package com.fitnessapp.core.domain.repository

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

interface ExerciseRepository {
    fun observeAll(): Flow<List<Exercise>>
    suspend fun add(name: String, muscleGroup: MuscleGroup, equipment: Equipment): Exercise
    suspend fun delete(id: String)

    /** Inserts the built-in exercise library if it hasn't been inserted yet. */
    suspend fun ensureSeeded()
}

interface WorkoutRepository {
    fun observeSummaries(): Flow<List<SessionSummary>>
    fun observeActiveSession(): Flow<WorkoutSession?>
    fun observeSessionDetail(sessionId: String): Flow<SessionDetail?>

    /** Returns the in-progress session if there is one, otherwise starts a new session. */
    suspend fun startOrResumeSession(): String
    suspend fun finishSession(sessionId: String)
    suspend fun deleteSession(sessionId: String)

    suspend fun addExercise(sessionId: String, exerciseId: String)
    suspend fun removeSessionExercise(sessionExerciseId: String)

    suspend fun addSet(sessionExerciseId: String, weightKg: Double, reps: Int, rpe: Double?)
    suspend fun updateSet(setId: String, weightKg: Double, reps: Int, rpe: Double?)
    suspend fun deleteSet(setId: String)
}
