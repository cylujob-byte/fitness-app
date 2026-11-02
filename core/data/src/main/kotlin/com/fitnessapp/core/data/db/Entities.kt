package com.fitnessapp.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// Every table carries updated_at + a soft-delete flag so the self-hosted sync (M6) can merge by timestamp.

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "muscle_group") val muscleGroup: String,
    val equipment: String,
    @ColumnInfo(name = "is_custom") val isCustom: Boolean,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int = 0,
)

@Entity(
    tableName = "workout_sessions",
    indices = [Index("program_id")],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long?,
    val note: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
    val title: String? = null,
    @ColumnInfo(name = "program_id") val programId: String? = null,
    @ColumnInfo(name = "program_day_id") val programDayId: String? = null,
    @ColumnInfo(name = "health_synced_at") val healthSyncedAt: Long? = null,
    @ColumnInfo(name = "calories_kcal") val caloriesKcal: Double? = null,
)

/** A stretch of a workout that was paused; [endedAt] is null while it lasts. */
@Entity(
    tableName = "session_pauses",
    indices = [Index("session_id")],
)
data class SessionPauseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(
    tableName = "session_exercises",
    indices = [Index("session_id"), Index("exercise_id")],
)
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
    // Filled with each exercise's default setup ID when migrating to v4.
    @ColumnInfo(name = "setup_id", defaultValue = "") val setupId: String = "",
)

/** One piece of equipment an exercise is done on; see [com.fitnessapp.core.domain.model.EquipmentSetup]. */
@Entity(
    tableName = "equipment_setups",
    indices = [Index("exercise_id")],
)
data class EquipmentSetupEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val name: String,
    val mode: String,
    @ColumnInfo(name = "base_weight") val baseWeight: Double,
    @ColumnInfo(name = "base_unit") val baseUnit: String,
    @ColumnInfo(name = "max_level") val maxLevel: Int?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "is_active") val isActive: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(
    tableName = "program_days",
    indices = [Index("program_id")],
)
data class ProgramDayEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "program_id") val programId: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
    val name: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
    @ColumnInfo(name = "is_shared", defaultValue = "0") val isShared: Boolean = false,
)

@Entity(
    tableName = "pool_exercises",
    indices = [Index("day_id")],
)
data class PoolExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "day_id") val dayId: String,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)

data class HistorySetRow(
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "setup_id") val setupId: String,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    @ColumnInfo(name = "load_mode") val loadMode: String,
    @ColumnInfo(name = "load_value") val loadValue: Double,
    @ColumnInfo(name = "load_unit") val loadUnit: String,
    val reps: Int,
    val rpe: Double?,
)

@Entity(
    tableName = "logged_sets",
    indices = [Index("session_exercise_id")],
)
data class LoggedSetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_exercise_id") val sessionExerciseId: String,
    @ColumnInfo(name = "order_index") val orderIndex: Int,
    /** Total in kg (0 for levels), for e1RM and volume. */
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    val reps: Int,
    val rpe: Double?,
    @ColumnInfo(name = "completed_at") val completedAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
    // As entered; v4 migration copies weight_kg into load_value for older sets.
    @ColumnInfo(name = "load_mode", defaultValue = "WEIGHT") val loadMode: String = "WEIGHT",
    @ColumnInfo(name = "load_value", defaultValue = "0") val loadValue: Double = 0.0,
    @ColumnInfo(name = "load_unit", defaultValue = "KG") val loadUnit: String = "KG",
    @ColumnInfo(name = "is_warmup", defaultValue = "0") val isWarmup: Boolean = false,
)

data class SessionExerciseRow(
    @ColumnInfo(name = "se_id") val sessionExerciseId: String,
    @ColumnInfo(name = "se_order") val orderIndex: Int,
    @ColumnInfo(name = "se_setup") val setupId: String,
    @Embedded val exercise: ExerciseEntity,
)

data class SessionSummaryRow(
    val id: String,
    val title: String?,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long?,
    @ColumnInfo(name = "exercise_count") val exerciseCount: Int,
    @ColumnInfo(name = "set_count") val setCount: Int,
    @ColumnInfo(name = "volume_kg") val volumeKg: Double,
    @ColumnInfo(name = "paused_ms") val pausedMs: Long,
)

data class DayLastTrainedRow(
    @ColumnInfo(name = "day_id") val dayId: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
)

@Entity(
    tableName = "body_photos",
    indices = [Index("session_id")],
)
data class BodyPhotoEntity(
    @PrimaryKey val id: String,
    val uri: String,
    @ColumnInfo(name = "taken_at") val takenAt: Long,
    @ColumnInfo(name = "session_id") val sessionId: String?,
    /** Camera zoom it was taken at; photos from before v7 count as 1x. */
    @ColumnInfo(name = "zoom_ratio", defaultValue = "1.0") val zoomRatio: Float = 1f,
    /** Phone angle in degrees; null for photos from before v12. */
    @ColumnInfo(name = "tilt_pitch") val tiltPitch: Float?,
    @ColumnInfo(name = "tilt_roll") val tiltRoll: Float?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)

@Entity(tableName = "body_weights")
data class BodyWeightEntity(
    @PrimaryKey val id: String,
    val value: Double,
    val unit: String,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    @ColumnInfo(name = "measured_at") val measuredAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)

/** A working set with its exercise, for the workout review. */
data class ReviewSetRow(
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    @ColumnInfo(name = "weight_kg") val weightKg: Double,
    @ColumnInfo(name = "load_mode") val loadMode: String,
    @ColumnInfo(name = "load_value") val loadValue: Double,
    @ColumnInfo(name = "load_unit") val loadUnit: String,
    val reps: Int,
    val rpe: Double?,
)

data class BodyPhotoRow(
    @Embedded val photo: BodyPhotoEntity,
    @ColumnInfo(name = "session_title") val sessionTitle: String?,
)

/** The saved wording of one week's review; the numbers are recomputed whenever it's shown. */
@Entity(tableName = "weekly_reviews")
data class WeeklyReviewEntity(
    /** The week's Monday as an ISO date, e.g. 2026-10-05. */
    @PrimaryKey val id: String,
    val summary: String,
    /** One suggestion per line. */
    val suggestions: String,
    @ColumnInfo(name = "by_ai") val byAi: Boolean,
    @ColumnInfo(name = "generated_at") val generatedAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    val deleted: Boolean = false,
)
