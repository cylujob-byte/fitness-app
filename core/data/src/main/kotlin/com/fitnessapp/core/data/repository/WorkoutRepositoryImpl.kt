package com.fitnessapp.core.data.repository

import androidx.room.withTransaction
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.LoggedSetEntity
import com.fitnessapp.core.data.db.SessionEntity
import com.fitnessapp.core.data.db.SessionExerciseEntity
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.calc.ExerciseProgress
import com.fitnessapp.core.domain.calc.ProgressionAdvisor
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.SessionExercise
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.WorkoutSession
import com.fitnessapp.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import java.util.UUID
import javax.inject.Inject

internal class WorkoutRepositoryImpl @Inject constructor(
    private val db: FitnessDatabase,
) : WorkoutRepository {

    private val sessionDao = db.sessionDao()
    private val sessionExerciseDao = db.sessionExerciseDao()
    private val setDao = db.loggedSetDao()

    private fun now() = System.currentTimeMillis()
    private fun newId() = UUID.randomUUID().toString()

    override fun observeSummaries(): Flow<List<SessionSummary>> =
        sessionDao.observeSummaries().map { rows -> rows.map { it.toDomain() } }

    override fun observeActiveSession(): Flow<WorkoutSession?> =
        sessionDao.observeActive().map { it?.toDomain() }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSessionDetail(sessionId: String): Flow<SessionDetail?> =
        combine(
            sessionDao.observe(sessionId),
            sessionExerciseDao.observeForSession(sessionId),
            setDao.observeForSession(sessionId),
        ) { session, exercises, sets -> Triple(session, exercises, sets) }
            .mapLatest { (session, exercises, sets) ->
                if (session == null) return@mapLatest null
                val setsByExercise = sets.groupBy { it.sessionExerciseId }
                SessionDetail(
                    session = session.toDomain(),
                    exercises = exercises.map { row ->
                        val history = setDao.historyBefore(row.exercise.id, session.startedAt).map { it.toDomain() }
                        val exercise = row.exercise.toDomain()
                        SessionExercise(
                            id = row.sessionExerciseId,
                            exercise = exercise,
                            orderIndex = row.orderIndex,
                            sets = setsByExercise[row.sessionExerciseId].orEmpty().map { it.toDomain() },
                            previousSets = setDao.previousSetsFor(row.exercise.id, session.startedAt)
                                .map { it.toDomain() },
                            advice = ProgressionAdvisor.advise(history, exercise.equipment),
                            previousBestE1rm = ExerciseProgress.bestE1rm(history),
                        )
                    },
                )
            }

    override suspend fun startOrResumeSession(): String = db.withTransaction {
        sessionDao.getActive()?.id ?: newId().also { id ->
            val now = now()
            sessionDao.upsert(SessionEntity(id = id, startedAt = now, endedAt = null, note = "", updatedAt = now))
        }
    }

    override suspend fun startDayWorkout(day: ProgramDay): String = db.withTransaction {
        sessionDao.getActive()?.id ?: newId().also { sessionId ->
            val now = now()
            sessionDao.upsert(
                SessionEntity(
                    id = sessionId,
                    startedAt = now,
                    endedAt = null,
                    note = "",
                    updatedAt = now,
                    title = day.name,
                    programId = day.programId,
                    programDayId = day.id,
                )
            )
        }
    }

    override fun observeLastTrainedByDay(): Flow<Map<String, Long>> =
        sessionDao.observeLastTrainedByDay().map { rows -> rows.associate { it.dayId to it.startedAt } }

    override suspend fun moveSessionExercise(sessionExerciseId: String, delta: Int) {
        db.withTransaction {
            val moving = sessionExerciseDao.get(sessionExerciseId) ?: return@withTransaction
            val ordered = sessionExerciseDao.getForSession(moving.sessionId).toMutableList()
            val from = ordered.indexOfFirst { it.id == sessionExerciseId }
            val to = (from + delta).coerceIn(0, ordered.lastIndex)
            if (from < 0 || from == to) return@withTransaction
            ordered.add(to, ordered.removeAt(from))
            // Rewrite order_index as 0..n-1 so gaps from deletions don't matter.
            val now = now()
            ordered.forEachIndexed { index, entity ->
                if (entity.orderIndex != index) sessionExerciseDao.setOrder(entity.id, index, now)
            }
        }
    }

    override fun observeExerciseProgress(exerciseId: String): Flow<ExerciseProgress> =
        setDao.observeHistory(exerciseId).map { rows -> ExerciseProgress.from(rows.map { it.toDomain() }) }

    override suspend fun finishSession(sessionId: String) {
        sessionDao.finish(sessionId, now())
    }

    override suspend fun deleteSession(sessionId: String) {
        sessionDao.softDelete(sessionId, now())
    }

    override suspend fun addExercise(sessionId: String, exerciseId: String) {
        db.withTransaction {
            sessionExerciseDao.upsert(
                SessionExerciseEntity(
                    id = newId(),
                    sessionId = sessionId,
                    exerciseId = exerciseId,
                    orderIndex = sessionExerciseDao.maxOrder(sessionId) + 1,
                    updatedAt = now(),
                )
            )
        }
    }

    override suspend fun removeSessionExercise(sessionExerciseId: String) {
        sessionExerciseDao.softDelete(sessionExerciseId, now())
    }

    override suspend fun addSet(sessionExerciseId: String, weightKg: Double, reps: Int, rpe: Double?) {
        db.withTransaction {
            val now = now()
            setDao.upsert(
                LoggedSetEntity(
                    id = newId(),
                    sessionExerciseId = sessionExerciseId,
                    orderIndex = setDao.maxOrder(sessionExerciseId) + 1,
                    weightKg = weightKg,
                    reps = reps,
                    rpe = rpe,
                    completedAt = now,
                    updatedAt = now,
                )
            )
        }
    }

    override suspend fun updateSet(setId: String, weightKg: Double, reps: Int, rpe: Double?) {
        setDao.update(setId, weightKg, reps, rpe, now())
    }

    override suspend fun deleteSet(setId: String) {
        setDao.softDelete(setId, now())
    }
}
