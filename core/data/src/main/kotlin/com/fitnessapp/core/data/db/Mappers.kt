package com.fitnessapp.core.data.db

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WorkoutSession

internal fun ExerciseEntity.toDomain() = Exercise(
    id = id,
    name = name,
    muscleGroup = MuscleGroup.valueOf(muscleGroup),
    equipment = Equipment.valueOf(equipment),
    isCustom = isCustom,
)

internal fun SessionEntity.toDomain() = WorkoutSession(
    id = id,
    startedAt = startedAt,
    endedAt = endedAt,
    note = note,
)

internal fun LoggedSetEntity.toDomain() = LoggedSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    orderIndex = orderIndex,
    weightKg = weightKg,
    reps = reps,
    rpe = rpe,
    completedAt = completedAt,
)

internal fun SessionSummaryRow.toDomain() = SessionSummary(
    id = id,
    startedAt = startedAt,
    endedAt = endedAt,
    exerciseCount = exerciseCount,
    setCount = setCount,
    volumeKg = volumeKg,
)
