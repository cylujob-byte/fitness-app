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
    /** When the workout was last written to Health Connect; null if it never was. */
    val healthSyncedAt: Long? = null,
    /** Estimated active calories written with it; null when there was no body weight to estimate from. */
    val caloriesKcal: Double? = null,
) {
    val isActive: Boolean get() = endedAt == null
}

/** A body weight entry, as entered: [value] in [unit]. */
data class BodyWeight(
    val id: String,
    val value: Double,
    val unit: WeightUnit,
    val kg: Double,
    val measuredAt: Long,
)

data class LoggedSet(
    val id: String,
    val sessionExerciseId: String,
    val orderIndex: Int,
    val load: Load,
    val reps: Int,
    val rpe: Double?,
    val completedAt: Long,
    /** Warm-ups are logged like any set but left out of advice, PRs and e1RM. */
    val isWarmup: Boolean = false,
) {
    val weightKg: Double get() = load.totalKg
}

/** One exercise performed within a session, with its sets and the sets from the last time it was done. */
data class SessionExercise(
    val id: String,
    val exercise: Exercise,
    val setup: EquipmentSetup,
    /** Every setup of this exercise, to switch between. */
    val setups: List<EquipmentSetup>,
    val orderIndex: Int,
    val sets: List<LoggedSet>,
    val previousSets: List<LoggedSet>,
    /** When [previousSets] is empty: the last time this exercise was done on another setup. */
    val otherSetupReference: SetupReference? = null,
    /** Suggestion to go up in weight, based on the sessions before this one. */
    val advice: ProgressionAdvice? = null,
    /** Best [com.fitnessapp.core.domain.calc.ExerciseProgress.prScore] on this setup before this session. */
    val previousBest: Double = 0.0,
)

data class SetupReference(val setup: EquipmentSetup, val sets: List<LoggedSet>)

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
