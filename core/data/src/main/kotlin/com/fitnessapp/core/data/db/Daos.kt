package com.fitnessapp.core.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE deleted = 0 ORDER BY name")
    fun observeAll(): Flow<List<ExerciseEntity>>

    @Query("SELECT COUNT(*) FROM exercises WHERE is_custom = 0")
    suspend fun builtInCount(): Int

    @Upsert
    suspend fun upsert(exercises: List<ExerciseEntity>)

    @Query("UPDATE exercises SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface SessionDao {
    @Query(
        """
        SELECT s.id, s.started_at, s.ended_at,
            (SELECT COUNT(*) FROM session_exercises se
                WHERE se.session_id = s.id AND se.deleted = 0) AS exercise_count,
            (SELECT COUNT(*) FROM logged_sets ls
                JOIN session_exercises se ON ls.session_exercise_id = se.id
                WHERE se.session_id = s.id AND se.deleted = 0 AND ls.deleted = 0) AS set_count,
            (SELECT COALESCE(SUM(ls.weight_kg * ls.reps), 0) FROM logged_sets ls
                JOIN session_exercises se ON ls.session_exercise_id = se.id
                WHERE se.session_id = s.id AND se.deleted = 0 AND ls.deleted = 0) AS volume_kg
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

    @Query("UPDATE workout_sessions SET ended_at = :endedAt, updated_at = :endedAt WHERE id = :id")
    suspend fun finish(id: String, endedAt: Long)

    @Query("UPDATE workout_sessions SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}

@Dao
interface SessionExerciseDao {
    @Query(
        """
        SELECT se.id AS se_id, se.order_index AS se_order, e.*
        FROM session_exercises se
        JOIN exercises e ON e.id = se.exercise_id
        WHERE se.session_id = :sessionId AND se.deleted = 0
        ORDER BY se.order_index
        """
    )
    fun observeForSession(sessionId: String): Flow<List<SessionExerciseRow>>

    @Query("SELECT COALESCE(MAX(order_index), -1) FROM session_exercises WHERE session_id = :sessionId AND deleted = 0")
    suspend fun maxOrder(sessionId: String): Int

    @Upsert
    suspend fun upsert(entity: SessionExerciseEntity)

    @Query("UPDATE session_exercises SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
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

    /** Sets of [exerciseId] from the most recent earlier session that logged at least one set of it. */
    @Query(
        """
        SELECT ls.* FROM logged_sets ls
        JOIN session_exercises se ON ls.session_exercise_id = se.id
        WHERE se.exercise_id = :exerciseId AND se.deleted = 0 AND ls.deleted = 0
          AND se.session_id = (
            SELECT s.id FROM workout_sessions s
            JOIN session_exercises se2 ON se2.session_id = s.id
            JOIN logged_sets ls2 ON ls2.session_exercise_id = se2.id
            WHERE se2.exercise_id = :exerciseId AND s.started_at < :before
              AND s.deleted = 0 AND se2.deleted = 0 AND ls2.deleted = 0
            ORDER BY s.started_at DESC
            LIMIT 1
          )
        ORDER BY se.order_index, ls.order_index
        """
    )
    suspend fun previousSetsFor(exerciseId: String, before: Long): List<LoggedSetEntity>

    @Query("SELECT COALESCE(MAX(order_index), -1) FROM logged_sets WHERE session_exercise_id = :sessionExerciseId AND deleted = 0")
    suspend fun maxOrder(sessionExerciseId: String): Int

    @Upsert
    suspend fun upsert(entity: LoggedSetEntity)

    @Query("UPDATE logged_sets SET weight_kg = :weightKg, reps = :reps, rpe = :rpe, updated_at = :now WHERE id = :id")
    suspend fun update(id: String, weightKg: Double, reps: Int, rpe: Double?, now: Long)

    @Query("UPDATE logged_sets SET deleted = 1, updated_at = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)
}
