package com.fitnessapp.core.domain.model

import com.fitnessapp.core.domain.calc.ProgressionAdvice

enum class MuscleGroup {
    CHEST, BACK, QUADS, HAMSTRINGS, GLUTES, SHOULDERS, BICEPS, TRICEPS, CORE, CALVES,
}

enum class Equipment {
    BARBELL, DUMBBELL, MACHINE, CABLE, BODYWEIGHT, OTHER,
}

data class Exercise(
    val id: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: Equipment,
    val isCustom: Boolean,
)

/** Times are epoch milliseconds. A session without [endedAt] is still in progress. */
data class WorkoutSession(
    val id: String,
    val startedAt: Long,
    val endedAt: Long?,
    val note: String,
    /** The program day name, e.g. "胸+三頭"; null for a free-form workout. */
    val title: String? = null,
    val programId: String? = null,
    val programDayId: String? = null,
) {
    val isActive: Boolean get() = endedAt == null
}

data class LoggedSet(
    val id: String,
    val sessionExerciseId: String,
    val orderIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val rpe: Double?,
    val completedAt: Long,
)

/** One exercise performed within a session, with its sets and the sets from the last time it was done. */
data class SessionExercise(
    val id: String,
    val exercise: Exercise,
    val orderIndex: Int,
    val sets: List<LoggedSet>,
    val previousSets: List<LoggedSet>,
    /** Suggestion to go up in weight, based on the sessions before this one. */
    val advice: ProgressionAdvice? = null,
    /** Best e1RM for this exercise before this session, for PR detection. */
    val previousBestE1rm: Double = 0.0,
)

data class SessionDetail(
    val session: WorkoutSession,
    val exercises: List<SessionExercise>,
)

data class SessionSummary(
    val id: String,
    val title: String?,
    val startedAt: Long,
    val endedAt: Long?,
    val exerciseCount: Int,
    val setCount: Int,
    val volumeKg: Double,
)
