package com.fitnessapp.core.data.repository

import androidx.room.withTransaction
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.LoggedSetEntity
import com.fitnessapp.core.data.db.SessionEntity
import com.fitnessapp.core.data.db.SessionExerciseEntity
import com.fitnessapp.core.data.db.EquipmentSetupEntity
import com.fitnessapp.core.data.db.SessionExerciseRow
import com.fitnessapp.core.data.db.SessionPauseEntity
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.calc.ExerciseProgress
import com.fitnessapp.core.domain.calc.ExerciseReview
import com.fitnessapp.core.domain.calc.HistorySet
import com.fitnessapp.core.domain.calc.ProgressionAdvisor
import com.fitnessapp.core.domain.calc.WorkoutReview
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.SessionDetail
import com.fitnessapp.core.domain.model.SessionExercise
import com.fitnessapp.core.domain.model.SessionSummary
import com.fitnessapp.core.domain.model.SetupReference
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.core.domain.model.WorkoutSession
import com.fitnessapp.core.domain.repository.WorkoutRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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
    private val setupDao = db.setupDao()
    private val pauseDao = db.pauseDao()

    private fun now() = System.currentTimeMillis()
    private fun newId() = UUID.randomUUID().toString()

    override fun observeSummaries(): Flow<List<SessionSummary>> =
        sessionDao.observeSummaries().map { rows -> rows.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActiveSession(): Flow<WorkoutSession?> =
        sessionDao.observeActive().flatMapLatest { session ->
            if (session == null) flowOf(null)
            else pauseDao.observeForSession(session.id).map { session.toDomain(it) }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSessionDetail(sessionId: String): Flow<SessionDetail?> =
        combine(
            sessionDao.observe(sessionId),
            sessionExerciseDao.observeForSession(sessionId),
            setDao.observeForSession(sessionId),
            setupDao.observeAll(),
            pauseDao.observeForSession(sessionId),
        ) { session, exercises, sets, setups, pauses -> DetailInputs(session, exercises, sets, setups, pauses) }
            .mapLatest { (session, exercises, sets, setupRows, pauses) ->
                if (session == null) return@mapLatest null
                val setsByExercise = sets.groupBy { it.sessionExerciseId }
                val setupsByExercise = setupRows.map { it.toDomain() }.groupBy { it.exerciseId }
                SessionDetail(
                    session = session.toDomain(pauses),
                    exercises = exercises.map { row ->
                        val exercise = row.exercise.toDomain()
                        val default = EquipmentSetup.defaultFor(exercise)
                        // Default setups are seeded at startup, which may not have finished yet.
                        val setups = setupsByExercise[exercise.id].orEmpty()
                            .let { list -> if (list.any { it.id == default.id }) list else listOf(default) + list }
                        val setup = setups.firstOrNull { it.id == row.setupId } ?: default
                        val history = setDao.historyBefore(exercise.id, setup.id, session.startedAt).map { it.toDomain() }
                        val previousSets = setDao.previousSetsFor(exercise.id, setup.id, session.startedAt)
                            .map { it.toDomain() }
                        SessionExercise(
                            id = row.sessionExerciseId,
                            exercise = exercise,
                            setup = setup,
                            setups = setups,
                            orderIndex = row.orderIndex,
                            sets = setsByExercise[row.sessionExerciseId].orEmpty().map { it.toDomain() },
                            previousSets = previousSets,
                            otherSetupReference = if (previousSets.isEmpty()) {
                                otherSetupReference(exercise.id, setup.id, setups, session.startedAt)
                            } else {
                                null
                            },
                            advice = ProgressionAdvisor.advise(history, exercise.equipment),
                            previousBest = ExerciseProgress.bestScore(history),
                        )
                    },
                )
            }

    private data class DetailInputs(
        val session: SessionEntity?,
        val exercises: List<SessionExerciseRow>,
        val sets: List<LoggedSetEntity>,
        val setups: List<EquipmentSetupEntity>,
        val pauses: List<SessionPauseEntity>,
    )

    private suspend fun otherSetupReference(
        exerciseId: String,
        setupId: String,
        setups: List<EquipmentSetup>,
        before: Long,
    ): SetupReference? {
        val other = setDao.latestOnOtherSetup(exerciseId, setupId, before) ?: return null
        val otherSetup = setups.firstOrNull { it.id == other.setupId } ?: return null
        return SetupReference(otherSetup, setDao.setsFor(other.id).map { it.toDomain() })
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

    override fun observeExerciseHistory(exerciseId: String): Flow<List<HistorySet>> =
        setDao.observeHistory(exerciseId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun finishSession(sessionId: String, note: String) {
        db.withTransaction {
            val now = now()
            pauseDao.closeOpen(sessionId, now, now)
            sessionDao.finish(sessionId, now, note.trim())
        }
    }

    override suspend fun pauseSession(sessionId: String) {
        db.withTransaction {
            if (sessionDao.get(sessionId)?.endedAt != null || pauseDao.countOpen(sessionId) > 0) return@withTransaction
            val now = now()
            pauseDao.upsert(SessionPauseEntity(id = newId(), sessionId = sessionId, startedAt = now, endedAt = null, updatedAt = now))
        }
    }

    override suspend fun resumeSession(sessionId: String) {
        val now = now()
        pauseDao.closeOpen(sessionId, now, now)
    }

    override suspend fun saveNote(sessionId: String, note: String) {
        sessionDao.setNote(sessionId, note.trim(), now())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeReview(sessionId: String): Flow<WorkoutReview?> =
        combine(sessionDao.observe(sessionId), setDao.observeForSession(sessionId)) { session, _ -> session }
            .mapLatest { session -> session?.let { review(it) } }

    private suspend fun review(session: SessionEntity): WorkoutReview {
        val exercises = sessionExerciseDao.getForSession(session.id)
        val sets = setDao.workingSetsInSession(session.id).groupBy({ it.exerciseId }, { it.toDomain() })
        val library = db.exerciseDao().getAll().associateBy { it.id }
        val previousSessionId = session.programDayId?.let { sessionDao.previousForDay(it, session.startedAt) }
        val previousSets = previousSessionId?.let { id ->
            setDao.workingSetsInSession(id).groupBy({ it.exerciseId }, { it.toDomain() })
        }
        // Exercises added but never done are left out.
        val done = setDao.exercisesWithSets(session.id).toSet()
        val exerciseIds = exercises.map { it.exerciseId }.distinct().filter { it in done }
        return WorkoutReview(
            exercises = exerciseIds.mapNotNull { exerciseId ->
                val exercise = library[exerciseId]?.toDomain() ?: return@mapNotNull null
                val previous = if (previousSets != null) {
                    previousSets[exerciseId]
                } else {
                    setDao.previousWorkingSets(exerciseId, session.startedAt).map { it.toDomain() }
                }
                ExerciseReview(
                    exercise = exercise,
                    best = WorkoutReview.best(sets[exerciseId].orEmpty()),
                    previous = previous?.let { WorkoutReview.best(it) },
                )
            },
            skipped = previousSets?.keys.orEmpty()
                .filter { it !in exerciseIds }
                .mapNotNull { library[it]?.toDomain() },
        )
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
                    setupId = sessionExerciseDao.lastSetupFor(exerciseId) ?: EquipmentSetup.defaultId(exerciseId),
                )
            )
        }
    }

    override suspend fun changeSetup(sessionExerciseId: String, setupId: String) {
        sessionExerciseDao.setSetup(sessionExerciseId, setupId, now())
    }

    override suspend fun removeSessionExercise(sessionExerciseId: String) {
        sessionExerciseDao.softDelete(sessionExerciseId, now())
    }

    override suspend fun addSet(
        sessionExerciseId: String,
        value: Double,
        unit: WeightUnit,
        reps: Int,
        rpe: Double?,
        isWarmup: Boolean,
    ) {
        db.withTransaction {
            val now = now()
            val sessionExercise = sessionExerciseDao.get(sessionExerciseId) ?: return@withTransaction
            val setup = setupDao.get(sessionExercise.setupId)?.toDomain()
            val mode = setup?.mode ?: LoadMode.WEIGHT
            val load = Load.of(mode, value, if (mode == LoadMode.LEVEL) WeightUnit.KG else unit, setup?.baseKg ?: 0.0)
            setDao.upsert(
                LoggedSetEntity(
                    id = newId(),
                    sessionExerciseId = sessionExerciseId,
                    orderIndex = setDao.maxOrder(sessionExerciseId) + 1,
                    weightKg = load.totalKg,
                    reps = reps,
                    rpe = rpe,
                    completedAt = now,
                    updatedAt = now,
                    loadMode = load.mode.name,
                    loadValue = load.value,
                    loadUnit = load.unit.name,
                    isWarmup = isWarmup,
                )
            )
            // Logging a set means training has started again, even if 繼續 wasn't tapped.
            pauseDao.closeOpen(sessionExercise.sessionId, now, now)
        }
    }

    override suspend fun updateSet(setId: String, value: Double, unit: WeightUnit, reps: Int, rpe: Double?, isWarmup: Boolean) {
        db.withTransaction {
            // Keep the mode and base weight the set was logged with.
            val old = setDao.get(setId)?.toDomain() ?: return@withTransaction
            val newUnit = if (old.load.mode == LoadMode.LEVEL) old.load.unit else unit
            val load = Load.of(old.load.mode, value, newUnit, old.load.baseKg)
            setDao.update(setId, load.totalKg, load.value, load.unit.name, reps, rpe, isWarmup, now())
        }
    }

    override suspend fun deleteSet(setId: String) {
        setDao.softDelete(setId, now())
    }
}
