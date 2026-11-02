package com.fitnessapp.core.data.repository

import androidx.room.withTransaction
import com.fitnessapp.core.data.db.ExerciseDao
import com.fitnessapp.core.data.db.ExerciseEntity
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.SetupDao
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.data.db.toEntity
import com.fitnessapp.core.data.seed.defaultExercises
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.repository.ExerciseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

internal class ExerciseRepositoryImpl @Inject constructor(
    private val dao: ExerciseDao,
    private val setupDao: SetupDao,
    private val db: FitnessDatabase,
) : ExerciseRepository {

    override fun observeAll(): Flow<List<Exercise>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(name: String, muscleGroup: MuscleGroup, equipment: Equipment): Exercise {
        val now = System.currentTimeMillis()
        val entity = ExerciseEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            muscleGroup = muscleGroup.name,
            equipment = equipment.name,
            isCustom = true,
            updatedAt = now,
            sortOrder = dao.minSortOrder(muscleGroup.name) - 1,
        )
        dao.upsert(listOf(entity))
        val exercise = entity.toDomain()
        setupDao.insertMissing(listOf(EquipmentSetup.defaultFor(exercise).toEntity(0, now)))
        return exercise
    }

    override suspend fun delete(id: String) {
        dao.softDelete(id, System.currentTimeMillis())
    }

    override suspend fun rename(id: String, name: String) {
        dao.rename(id, name.trim(), System.currentTimeMillis())
    }

    override fun observeSetups(exerciseId: String): Flow<List<EquipmentSetup>> =
        setupDao.observeForExercise(exerciseId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun saveSetup(setup: EquipmentSetup): String {
        val now = System.currentTimeMillis()
        val existing = setup.id.takeIf { it.isNotBlank() }?.let { setupDao.get(it) }
        val id = existing?.id ?: setup.id.ifBlank { UUID.randomUUID().toString() }
        setupDao.upsert(setup.copy(id = id, name = setup.name.trim()).toEntity(existing?.createdAt ?: now, now))
        return id
    }

    override suspend fun deleteSetup(setup: EquipmentSetup): Boolean = db.withTransaction {
        val defaultId = EquipmentSetup.defaultId(setup.exerciseId)
        if (setup.id == defaultId || setupDao.countSets(setup.id) > 0) return@withTransaction false
        val now = System.currentTimeMillis()
        setupDao.reassign(setup.id, defaultId, now)
        setupDao.softDelete(setup.id, now)
        true
    }

    override suspend fun ensureSeeded() {
        val now = System.currentTimeMillis()
        dao.insertMissing(
            defaultExercises.map {
                ExerciseEntity(
                    id = it.id,
                    name = it.name,
                    muscleGroup = it.muscleGroup.name,
                    equipment = it.equipment.name,
                    isCustom = false,
                    updatedAt = now,
                )
            }
        )
        // created_at = 0 keeps the default setup first in every list.
        setupDao.insertMissing(dao.getAll().map { EquipmentSetup.defaultFor(it.toDomain()).toEntity(0, now) })
    }

    override fun observeDeleted(): Flow<List<Exercise>> =
        dao.observeDeleted().map { list -> list.map { it.toDomain() } }

    override suspend fun restore(id: String) {
        val now = System.currentTimeMillis()
        dao.restore(id, now)
    }

    override suspend fun reorder(ids: List<String>) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            ids.forEachIndexed { index, id -> dao.setSortOrder(id, index, now) }
        }
    }
}
