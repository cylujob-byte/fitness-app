package com.fitnessapp.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE deleted = 0 ORDER BY sort_order, name")
    fun observeAll(): Flow<List<ExerciseEntity>>

    /** Includes deleted rows, so programs and history can still show exercises that were removed later. */
    @Query("SELECT * FROM exercises")
    fun observeAllIncludingDeleted(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises WHERE deleted = 1 ORDER BY name, updated_at DESC")
    fun observeDeleted(): Flow<List<ExerciseEntity>>

    /** Inserts rows whose ID doesn't exist yet; existing rows are left untouched. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(exercises: List<ExerciseEntity>)

    @Upsert
    suspend fun upsert(exercises: List<ExerciseEntity>)

    @Query("SELECT * FROM exercises")
    suspend fun getAll(): List<ExerciseEntity>

    @Query("UPDATE exercises SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE exercises SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("UPDATE exercises SET deleted = 0, updated_at = :now WHERE id = :id")
    suspend fun restore(id: String, now: Long)

    @Query("UPDATE exercises SET sort_order = :sortOrder, updated_at = :now WHERE id = :id")
    suspend fun setSortOrder(id: String, sortOrder: Int, now: Long)

    @Query("SELECT COALESCE(MIN(sort_order), 1) FROM exercises WHERE muscle_group = :muscleGroup AND deleted = 0")
    suspend fun minSortOrder(muscleGroup: String): Int
}

@Dao
interface SetupDao {
    @Query("SELECT * FROM equipment_setups WHERE deleted = 0 ORDER BY created_at")
    fun observeAll(): Flow<List<EquipmentSetupEntity>>

    @Query("SELECT * FROM equipment_setups WHERE exercise_id = :exerciseId AND deleted = 0 ORDER BY created_at")
    fun observeForExercise(exerciseId: String): Flow<List<EquipmentSetupEntity>>

    @Query("SELECT * FROM equipment_setups WHERE id = :id")
    suspend fun get(id: String): EquipmentSetupEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(setups: List<EquipmentSetupEntity>)

    @Upsert
    suspend fun upsert(setup: EquipmentSetupEntity)

    @Query(
        """
        SELECT COUNT(*) FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE se.setup_id = :setupId AND ls.deleted = 0 AND se.deleted = 0 AND s.deleted = 0
        """
    )
    suspend fun countSets(setupId: String): Int

    @Query("UPDATE session_exercises SET setup_id = :to, updated_at = :now WHERE setup_id = :from")
    suspend fun reassign(from: String, to: String, now: Long)

    @Query("UPDATE equipment_setups SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface SessionDao {
    @Query(
        """
        SELECT s.id, s.title, s.started_at, s.ended_at,
            (SELECT COUNT(*) FROM session_exercises se
                WHERE se.session_id = s.id AND se.deleted = 0
                  AND EXISTS (SELECT 1 FROM logged_sets ls
                      WHERE ls.session_exercise_id = se.id AND ls.deleted = 0)) AS exercise_count,
            (SELECT COUNT(*) FROM logged_sets ls
                JOIN session_exercises se ON ls.session_exercise_id = se.id
                WHERE se.session_id = s.id AND se.deleted = 0 AND ls.deleted = 0) AS set_count,
            (SELECT COALESCE(SUM(ls.weight_kg * ls.reps), 0) FROM logged_sets ls
                JOIN session_exercises se ON ls.session_exercise_id = se.id
                WHERE se.session_id = s.id AND se.deleted = 0 AND ls.deleted = 0 AND ls.is_warmup = 0) AS volume_kg,
            (SELECT COALESCE(SUM(p.ended_at - p.started_at), 0) FROM session_pauses p
                WHERE p.session_id = s.id AND p.deleted = 0 AND p.ended_at IS NOT NULL) AS paused_ms
        FROM workout_sessions s
        WHERE s.deleted = 0
        ORDER BY s.started_at DESC
        """
    )
    fun observeSummaries(): Flow<List<SessionSummaryRow>>

    @Query("SELECT * FROM workout_sessions WHERE deleted = 0 AND ended_at IS NULL ORDER BY started_at DESC LIMIT 1")
    fun observeActive(): Flow<SessionEntity?>

    @Query("SELECT * FROM workout_sessions WHERE deleted = 0 AND ended_at IS NULL ORDER BY started_at DESC LIMIT 1")
    suspend fun getActive(): SessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE id = :id AND deleted = 0")
    fun observe(id: String): Flow<SessionEntity?>

    @Upsert
    suspend fun upsert(session: SessionEntity)

    @Query(
        """
        SELECT program_day_id AS day_id, MAX(started_at) AS started_at
        FROM workout_sessions
        WHERE deleted = 0 AND program_day_id IS NOT NULL
        GROUP BY program_day_id
        """
    )
    fun observeLastTrainedByDay(): Flow<List<DayLastTrainedRow>>

    @Query("SELECT * FROM workout_sessions WHERE id = :id AND deleted = 0")
    suspend fun get(id: String): SessionEntity?

    /** The finished session of the same program day before [before]. */
    @Query(
        """
        SELECT id FROM workout_sessions
        WHERE program_day_id = :dayId AND started_at < :before AND ended_at IS NOT NULL AND deleted = 0
        ORDER BY started_at DESC
        LIMIT 1
        """
    )
    suspend fun previousForDay(dayId: String, before: Long): String?

    @Query("UPDATE workout_sessions SET ended_at = :endedAt, note = :note, updated_at = :endedAt WHERE id = :id")
    suspend fun finish(id: String, endedAt: Long, note: String)

    @Query("UPDATE workout_sessions SET note = :note, updated_at = :now WHERE id = :id")
    suspend fun setNote(id: String, note: String, now: Long)

    @Query("UPDATE workout_sessions SET health_synced_at = :syncedAt, calories_kcal = :kcal WHERE id = :id")
    suspend fun setHealthSync(id: String, syncedAt: Long?, kcal: Double?)

    @Query("UPDATE workout_sessions SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface PauseDao {
    @Query("SELECT * FROM session_pauses WHERE session_id = :sessionId AND deleted = 0 ORDER BY started_at")
    fun observeForSession(sessionId: String): Flow<List<SessionPauseEntity>>

    @Query("SELECT * FROM session_pauses WHERE session_id = :sessionId AND deleted = 0 ORDER BY started_at")
    suspend fun getForSession(sessionId: String): List<SessionPauseEntity>

    @Query("SELECT COUNT(*) FROM session_pauses WHERE session_id = :sessionId AND ended_at IS NULL AND deleted = 0")
    suspend fun countOpen(sessionId: String): Int

    @Upsert
    suspend fun upsert(pause: SessionPauseEntity)

    /** Ends the session's running pause at [at], if there is one. */
    @Query(
        """
        UPDATE session_pauses SET ended_at = MAX(:at, started_at), updated_at = :now
        WHERE session_id = :sessionId AND ended_at IS NULL AND deleted = 0
        """
    )
    suspend fun closeOpen(sessionId: String, at: Long, now: Long)
}

@Dao
interface SessionExerciseDao {
    @Query(
        """
        SELECT se.id AS se_id, se.order_index AS se_order, se.setup_id AS se_setup, e.*
        FROM session_exercises se
        JOIN exercises e ON e.id = se.exercise_id
        WHERE se.session_id = :sessionId AND se.deleted = 0
        ORDER BY se.order_index
        """
    )
    fun observeForSession(sessionId: String): Flow<List<SessionExerciseRow>>

    @Query("SELECT * FROM session_exercises WHERE session_id = :sessionId AND deleted = 0 ORDER BY order_index")
    suspend fun getForSession(sessionId: String): List<SessionExerciseEntity>

    @Query("SELECT * FROM session_exercises WHERE id = :id")
    suspend fun get(id: String): SessionExerciseEntity?

    @Query("SELECT COALESCE(MAX(order_index), -1) FROM session_exercises WHERE session_id = :sessionId AND deleted = 0")
    suspend fun maxOrder(sessionId: String): Int

    @Query("UPDATE session_exercises SET order_index = :orderIndex, updated_at = :now WHERE id = :id")
    suspend fun setOrder(id: String, orderIndex: Int, now: Long)

    @Upsert
    suspend fun upsert(entity: SessionExerciseEntity)

    @Query("UPDATE session_exercises SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE session_exercises SET setup_id = :setupId, updated_at = :now WHERE id = :id")
    suspend fun setSetup(id: String, setupId: String, now: Long)

    /** The setup [exerciseId] was last logged on, if it was ever logged. */
    @Query(
        """
        SELECT se.setup_id FROM session_exercises se
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId AND se.deleted = 0 AND s.deleted = 0
          AND EXISTS (SELECT 1 FROM logged_sets ls WHERE ls.session_exercise_id = se.id AND ls.deleted = 0)
        ORDER BY s.started_at DESC
        LIMIT 1
        """
    )
    suspend fun lastSetupFor(exerciseId: String): String?
}

@Dao
interface LoggedSetDao {
    @Query(
        """
        SELECT ls.* FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.session_id = :sessionId AND ls.deleted = 0
        ORDER BY ls.order_index
        """
    )
    fun observeForSession(sessionId: String): Flow<List<LoggedSetEntity>>

    /** Sets of [exerciseId] on [setupId] from the most recent earlier session that logged at least one of them. */
    @Query(
        """
        SELECT ls.* FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.exercise_id = :exerciseId AND se.setup_id = :setupId AND se.deleted = 0 AND ls.deleted = 0
          AND se.session_id = (
            SELECT s.id FROM workout_sessions s
            JOIN session_exercises se2 ON se2.session_id = s.id
            JOIN logged_sets ls2 ON ls2.session_exercise_id = se2.id
            WHERE se2.exercise_id = :exerciseId AND se2.setup_id = :setupId AND s.started_at < :before
              AND s.deleted = 0 AND se2.deleted = 0 AND ls2.deleted = 0
            ORDER BY s.started_at DESC
            LIMIT 1
          )
        ORDER BY se.order_index, ls.order_index
        """
    )
    suspend fun previousSetsFor(exerciseId: String, setupId: String, before: Long): List<LoggedSetEntity>

    /** The latest earlier time [exerciseId] was logged on a setup other than [setupId]. */
    @Query(
        """
        SELECT se.* FROM session_exercises se
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId AND se.setup_id != :setupId AND s.started_at < :before
          AND se.deleted = 0 AND s.deleted = 0
          AND EXISTS (SELECT 1 FROM logged_sets ls WHERE ls.session_exercise_id = se.id AND ls.deleted = 0)
        ORDER BY s.started_at DESC
        LIMIT 1
        """
    )
    suspend fun latestOnOtherSetup(exerciseId: String, setupId: String, before: Long): SessionExerciseEntity?

    @Query("SELECT * FROM logged_sets WHERE session_exercise_id = :sessionExerciseId AND deleted = 0 ORDER BY order_index")
    suspend fun setsFor(sessionExerciseId: String): List<LoggedSetEntity>

    @Query("SELECT * FROM logged_sets WHERE id = :id")
    suspend fun get(id: String): LoggedSetEntity?

    @Query(
        """
        SELECT s.id AS session_id, s.started_at, se.setup_id, ls.weight_kg, ls.load_mode, ls.load_value, ls.load_unit, ls.reps, ls.rpe
        FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId AND ls.deleted = 0 AND ls.is_warmup = 0 AND se.deleted = 0 AND s.deleted = 0
        ORDER BY s.started_at, se.order_index, ls.order_index
        """
    )
    fun observeHistory(exerciseId: String): Flow<List<HistorySetRow>>

    @Query(
        """
        SELECT s.id AS session_id, s.started_at, se.setup_id, ls.weight_kg, ls.load_mode, ls.load_value, ls.load_unit, ls.reps, ls.rpe
        FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId AND se.setup_id = :setupId AND s.started_at < :before
          AND ls.deleted = 0 AND ls.is_warmup = 0 AND se.deleted = 0 AND s.deleted = 0
        """
    )
    suspend fun historyBefore(exerciseId: String, setupId: String, before: Long): List<HistorySetRow>

    @Query(
        """
        SELECT ls.completed_at FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.session_id = :sessionId AND ls.deleted = 0 AND se.deleted = 0
        """
    )
    suspend fun completionTimes(sessionId: String): List<Long>

    @Query(
        """
        SELECT se.exercise_id, ls.weight_kg, ls.load_mode, ls.load_value, ls.load_unit, ls.reps, ls.rpe
        FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.session_id = :sessionId AND ls.deleted = 0 AND ls.is_warmup = 0 AND se.deleted = 0
        """
    )
    suspend fun workingSetsInSession(sessionId: String): List<ReviewSetRow>

    /** Exercises in the session with at least one set, warm-ups included. */
    @Query(
        """
        SELECT DISTINCT se.exercise_id FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.session_id = :sessionId AND ls.deleted = 0 AND se.deleted = 0
        """
    )
    suspend fun exercisesWithSets(sessionId: String): List<String>

    /** Working sets of [exerciseId], on any setup, from the latest session before [before] that has any. */
    @Query(
        """
        SELECT se.exercise_id, ls.weight_kg, ls.load_mode, ls.load_value, ls.load_unit, ls.reps, ls.rpe
        FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.exercise_id = :exerciseId AND ls.deleted = 0 AND ls.is_warmup = 0 AND se.deleted = 0
          AND se.session_id = (
            SELECT s.id FROM workout_sessions s
            JOIN session_exercises se2 ON se2.session_id = s.id
            JOIN logged_sets ls2 ON ls2.session_exercise_id = se2.id
            WHERE se2.exercise_id = :exerciseId AND s.started_at < :before
              AND s.deleted = 0 AND se2.deleted = 0 AND ls2.deleted = 0 AND ls2.is_warmup = 0
            ORDER BY s.started_at DESC
            LIMIT 1
          )
        """
    )
    suspend fun previousWorkingSets(exerciseId: String, before: Long): List<ReviewSetRow>

    @Query("SELECT COALESCE(MAX(order_index), -1) FROM logged_sets WHERE session_exercise_id = :sessionExerciseId AND deleted = 0")
    suspend fun maxOrder(sessionExerciseId: String): Int

    @Upsert
    suspend fun upsert(entity: LoggedSetEntity)

    @Query(
        """
        UPDATE logged_sets SET weight_kg = :weightKg, load_value = :value, load_unit = :unit,
            reps = :reps, rpe = :rpe, is_warmup = :isWarmup, updated_at = :now
        WHERE id = :id
        """
    )
    suspend fun update(
        id: String,
        weightKg: Double,
        value: Double,
        unit: String,
        reps: Int,
        rpe: Double?,
        isWarmup: Boolean,
        now: Long,
    )

    @Query("UPDATE logged_sets SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface ProgramDao {
    @Query("SELECT * FROM programs WHERE deleted = 0 ORDER BY is_active DESC, created_at DESC")
    fun observePrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM program_days WHERE deleted = 0 ORDER BY is_shared, order_index")
    fun observeDays(): Flow<List<ProgramDayEntity>>

    @Query("SELECT * FROM pool_exercises WHERE deleted = 0 ORDER BY order_index")
    fun observePool(): Flow<List<PoolExerciseEntity>>

    @Upsert
    suspend fun upsertProgram(program: ProgramEntity)

    @Upsert
    suspend fun upsertDays(days: List<ProgramDayEntity>)

    @Upsert
    suspend fun upsertPool(items: List<PoolExerciseEntity>)

    @Query("UPDATE programs SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun renameProgram(id: String, name: String, now: Long)

    @Query("SELECT COUNT(*) FROM programs WHERE is_active = 1 AND deleted = 0")
    suspend fun countActive(): Int

    /** Only one program is active at a time. */
    @Query("UPDATE programs SET is_active = (id = :id), updated_at = :now WHERE deleted = 0 AND (is_active = 1 OR id = :id)")
    suspend fun activateOnly(id: String, now: Long)

    @Query("UPDATE programs SET is_active = 0, updated_at = :now WHERE id = :id")
    suspend fun deactivate(id: String, now: Long)

    @Query("UPDATE programs SET deleted = 1, is_active = 0, updated_at = :now WHERE id = :id")
    suspend fun softDeleteProgram(id: String, now: Long)

    @Query("SELECT COALESCE(MAX(order_index), -1) FROM program_days WHERE program_id = :programId AND deleted = 0")
    suspend fun maxDayOrder(programId: String): Int

    @Query("UPDATE program_days SET name = :name, updated_at = :now WHERE id = :id")
    suspend fun renameDay(id: String, name: String, now: Long)

    @Query("UPDATE program_days SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeleteDay(id: String, now: Long)

    @Query("SELECT COALESCE(MAX(order_index), -1) FROM pool_exercises WHERE day_id = :dayId AND deleted = 0")
    suspend fun maxPoolOrder(dayId: String): Int

    @Query("SELECT COUNT(*) FROM pool_exercises WHERE day_id = :dayId AND exercise_id = :exerciseId AND deleted = 0")
    suspend fun countInPool(dayId: String, exerciseId: String): Int

    @Query("UPDATE pool_exercises SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDeletePoolExercise(id: String, now: Long)
}

@Dao
interface PhotoDao {
    @Query(
        """
        SELECT p.*, s.title AS session_title FROM body_photos p
        LEFT JOIN workout_sessions s ON s.id = p.session_id
        WHERE p.deleted = 0
        ORDER BY p.taken_at DESC
        """
    )
    fun observeAll(): Flow<List<BodyPhotoRow>>

    @Upsert
    suspend fun upsert(photo: BodyPhotoEntity)

    @Query("SELECT * FROM body_photos WHERE id = :id AND deleted = 0")
    suspend fun get(id: String): BodyPhotoEntity?

    @Query("UPDATE body_photos SET uri = :uri, updated_at = :now WHERE id = :id")
    suspend fun setUri(id: String, uri: String, now: Long)

    @Query("UPDATE body_photos SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface BodyWeightDao {
    @Query("SELECT * FROM body_weights WHERE deleted = 0 ORDER BY measured_at DESC LIMIT 1")
    fun observeLatest(): Flow<BodyWeightEntity?>

    @Query("SELECT * FROM body_weights WHERE deleted = 0 AND measured_at <= :at ORDER BY measured_at DESC LIMIT 1")
    suspend fun latestAtOrBefore(at: Long): BodyWeightEntity?

    @Upsert
    suspend fun upsert(weight: BodyWeightEntity)
}

@Dao
interface WeeklyReviewDao {
    @Query("SELECT * FROM weekly_reviews WHERE id = :id AND deleted = 0")
    fun observe(id: String): Flow<WeeklyReviewEntity?>

    @Upsert
    suspend fun upsert(review: WeeklyReviewEntity)

    /** Finished workouts started in [from, until), oldest first. */
    @Query(
        """
        SELECT * FROM workout_sessions
        WHERE started_at >= :from AND started_at < :until AND ended_at IS NOT NULL AND deleted = 0
        ORDER BY started_at
        """
    )
    suspend fun sessionsBetween(from: Long, until: Long): List<SessionEntity>

    /** Working sets of finished workouts started in [from, until). */
    @Query(
        """
        SELECT se.exercise_id, ls.weight_kg, ls.load_mode, ls.load_value, ls.load_unit, ls.reps, ls.rpe
        FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE s.started_at >= :from AND s.started_at < :until AND s.ended_at IS NOT NULL
          AND ls.deleted = 0 AND ls.is_warmup = 0 AND se.deleted = 0 AND s.deleted = 0
        ORDER BY s.started_at, se.order_index, ls.order_index
        """
    )
    suspend fun workingSetsBetween(from: Long, until: Long): List<ReviewSetRow>

    /** Every working set of [exerciseId] before [before]. */
    @Query(
        """
        SELECT se.exercise_id, ls.weight_kg, ls.load_mode, ls.load_value, ls.load_unit, ls.reps, ls.rpe
        FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        JOIN workout_sessions s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId AND s.started_at < :before
          AND ls.deleted = 0 AND ls.is_warmup = 0 AND se.deleted = 0 AND s.deleted = 0
        """
    )
    suspend fun workingSetsBefore(exerciseId: String, before: Long): List<ReviewSetRow>

    /** The active program's training days, in order. */
    @Query(
        """
        SELECT d.id FROM program_days d
        JOIN programs p ON p.id = d.program_id
        WHERE p.is_active = 1 AND p.deleted = 0 AND d.deleted = 0 AND d.is_shared = 0
        ORDER BY d.order_index
        """
    )
    suspend fun activeTrainingDayIds(): List<String>

    @Query("SELECT name FROM program_days WHERE id = :id")
    suspend fun dayName(id: String): String?
}
