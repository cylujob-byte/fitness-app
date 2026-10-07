package com.fitnessapp.core.data.repository

import androidx.room.withTransaction
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.PoolExerciseEntity
import com.fitnessapp.core.data.db.ProgramDayEntity
import com.fitnessapp.core.data.db.ProgramEntity
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.data.seed.programTemplates
import com.fitnessapp.core.domain.model.PoolExercise
import com.fitnessapp.core.domain.model.Program
import com.fitnessapp.core.domain.model.ProgramDay
import com.fitnessapp.core.domain.model.ProgramTemplate
import com.fitnessapp.core.domain.repository.ProgramRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

internal class ProgramRepositoryImpl @Inject constructor(
    private val db: FitnessDatabase,
) : ProgramRepository {

    private val dao = db.programDao()

    private fun now() = System.currentTimeMillis()
    private fun newId() = UUID.randomUUID().toString()

    // Program data is small, so whole tables are loaded and joined in memory.
    override fun observePrograms(): Flow<List<Program>> = combine(
        dao.observePrograms(),
        dao.observeDays(),
        dao.observePool(),
        db.exerciseDao().observeAllIncludingDeleted(),
    ) { programs, days, pool, exercises ->
        val exerciseById = exercises.associate { it.id to it.toDomain() }
        val poolByDay = pool.groupBy { it.dayId }
        val daysByProgram = days.groupBy { it.programId }
        programs.map { p ->
            Program(
                id = p.id,
                name = p.name,
                isActive = p.isActive,
                days = daysByProgram[p.id].orEmpty().map { d ->
                    ProgramDay(
                        id = d.id,
                        programId = d.programId,
                        orderIndex = d.orderIndex,
                        name = d.name,
                        isShared = d.isShared,
                        exercises = poolByDay[d.id].orEmpty().mapNotNull { item ->
                            val exercise = exerciseById[item.exerciseId] ?: return@mapNotNull null
                            PoolExercise(item.id, item.dayId, exercise, item.orderIndex)
                        },
                    )
                },
            )
        }
    }

    override fun observeProgram(programId: String): Flow<Program?> =
        observePrograms().map { list -> list.firstOrNull { it.id == programId } }

    override fun observeActiveProgram(): Flow<Program?> =
        observePrograms().map { list -> list.firstOrNull { it.isActive } }

    override val templates: List<ProgramTemplate> = programTemplates

    override suspend fun createFromTemplate(templateId: String): String {
        val template = programTemplates.first { it.id == templateId }
        val now = now()
        val programId = newId()
        db.withTransaction {
            dao.upsertProgram(ProgramEntity(programId, template.name, isActive = false, createdAt = now, updatedAt = now))
            template.days.forEachIndexed { dayIndex, day ->
                val dayId = newId()
                dao.upsertDays(listOf(ProgramDayEntity(dayId, programId, dayIndex, day.name, now, isShared = day.isShared)))
                dao.upsertPool(
                    day.exerciseIds.mapIndexed { i, exerciseId ->
                        PoolExerciseEntity(newId(), dayId, exerciseId, i, now)
                    }
                )
            }
            activateIfNoneActive(programId, now)
        }
        return programId
    }

    override suspend fun createProgram(name: String): String {
        val now = now()
        val programId = newId()
        db.withTransaction {
            dao.upsertProgram(ProgramEntity(programId, name.trim(), isActive = false, createdAt = now, updatedAt = now))
            dao.upsertDays(
                listOf(
                    ProgramDayEntity(newId(), programId, 0, "第 1 天", now),
                    ProgramDayEntity(newId(), programId, 1, "核心", now, isShared = true),
                )
            )
            activateIfNoneActive(programId, now)
        }
        return programId
    }

    /** The first program someone creates becomes active automatically. */
    private suspend fun activateIfNoneActive(programId: String, now: Long) {
        if (dao.countActive() == 0) dao.activateOnly(programId, now)
    }

    override suspend fun renameProgram(programId: String, name: String) {
        dao.renameProgram(programId, name.trim(), now())
    }

    override suspend fun setActive(programId: String, active: Boolean) {
        if (active) dao.activateOnly(programId, now()) else dao.deactivate(programId, now())
    }

    override suspend fun deleteProgram(programId: String) {
        dao.softDeleteProgram(programId, now())
    }

    override suspend fun addDay(programId: String, name: String, isShared: Boolean) {
        db.withTransaction {
            dao.upsertDays(
                listOf(ProgramDayEntity(newId(), programId, dao.maxDayOrder(programId) + 1, name.trim(), now(), isShared = isShared))
            )
        }
    }

    override suspend fun renameDay(dayId: String, name: String) {
        dao.renameDay(dayId, name.trim(), now())
    }

    override suspend fun deleteDay(dayId: String) {
        dao.softDeleteDay(dayId, now())
    }

    override suspend fun addToPool(dayId: String, exerciseId: String) {
        db.withTransaction {
            if (dao.countInPool(dayId, exerciseId) > 0) return@withTransaction
            dao.upsertPool(listOf(PoolExerciseEntity(newId(), dayId, exerciseId, dao.maxPoolOrder(dayId) + 1, now())))
        }
    }

    override suspend fun removeFromPool(poolExerciseId: String) {
        dao.softDeletePoolExercise(poolExerciseId, now())
    }
}
