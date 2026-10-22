package com.fitnessapp.core.data.db

import com.fitnessapp.core.domain.calc.HistorySet
import com.fitnessapp.core.domain.calc.ReviewSet
import com.fitnessapp.core.domain.model.BodyPhoto
import com.fitnessapp.core.domain.model.BodyWeight
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.PausePeriod
import com.fitnessapp.core.domain.model.PhoneTilt
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.core.domain.model.WorkoutSession

internal fun ExerciseEntity.toDomain() = Exercise(
    id = id,
    name = name,
    muscleGroup = MuscleGroup.valueOf(muscleGroup),
    equipment = Equipment.valueOf(equipment),
    isCustom = isCustom,
)

internal fun SessionPauseEntity.toDomain() = PausePeriod(startedAt = startedAt, endedAt = endedAt)

internal fun SessionEntity.toDomain(pauses: List<SessionPauseEntity> = emptyList()) = WorkoutSession(
    id = id,
    startedAt = startedAt,
    endedAt = endedAt,
    note = note,
    title = title,
    programId = programId,
    programDayId = programDayId,
    healthSyncedAt = healthSyncedAt,
    caloriesKcal = caloriesKcal,
    pauses = pauses.map { it.toDomain() },
)

internal fun LoggedSetEntity.toDomain() = LoggedSet(
    id = id,
    sessionExerciseId = sessionExerciseId,
    orderIndex = orderIndex,
    load = Load(LoadMode.valueOf(loadMode), loadValue, WeightUnit.valueOf(loadUnit), weightKg),
    reps = reps,
    rpe = rpe,
    completedAt = completedAt,
    isWarmup = isWarmup,
)

internal fun SessionSummaryRow.toDomain() = SessionSummary(
    id = id,
    title = title,
    startedAt = startedAt,
    endedAt = endedAt,
    exerciseCount = exerciseCount,
    setCount = setCount,
    volumeKg = volumeKg,
    pausedMillis = pausedMs,
)

internal fun HistorySetRow.toDomain() = HistorySet(
    sessionId = sessionId,
    sessionStartedAt = startedAt,
    setupId = setupId,
    load = Load(LoadMode.valueOf(loadMode), loadValue, WeightUnit.valueOf(loadUnit), weightKg),
    reps = reps,
    rpe = rpe,
)

internal fun EquipmentSetupEntity.toDomain() = EquipmentSetup(
    id = id,
    exerciseId = exerciseId,
    name = name,
    mode = LoadMode.valueOf(mode),
    baseWeight = baseWeight,
    baseUnit = WeightUnit.valueOf(baseUnit),
    maxLevel = maxLevel,
)

internal fun EquipmentSetup.toEntity(createdAt: Long, updatedAt: Long) = EquipmentSetupEntity(
    id = id,
    exerciseId = exerciseId,
    name = name,
    mode = mode.name,
    baseWeight = baseWeight,
    baseUnit = baseUnit.name,
    maxLevel = maxLevel,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun BodyPhotoRow.toDomain() = BodyPhoto(
    id = photo.id,
    uri = photo.uri,
    takenAt = photo.takenAt,
    sessionId = photo.sessionId,
    sessionTitle = sessionTitle,
    zoomRatio = photo.zoomRatio,
    tilt = if (photo.tiltPitch != null && photo.tiltRoll != null) PhoneTilt(photo.tiltPitch, photo.tiltRoll) else null
)

internal fun ReviewSetRow.toDomain() = ReviewSet(
    load = Load(LoadMode.valueOf(loadMode), loadValue, WeightUnit.valueOf(loadUnit), weightKg),
    reps = reps,
    rpe = rpe,
)

internal fun BodyWeightEntity.toDomain() = BodyWeight(
    id = id,
    value = value,
    unit = WeightUnit.valueOf(unit),
    kg = weightKg,
    measuredAt = measuredAt,
)
