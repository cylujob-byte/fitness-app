package com.fitnessapp.core.data.repository

import com.fitnessapp.core.data.db.ExerciseDao
import com.fitnessapp.core.data.db.ExerciseEntity
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.data.seed.defaultExercises
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.repository.ExerciseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

internal class ExerciseRepositoryImpl @Inject constructor(
    private val dao: ExerciseDao,
) : ExerciseRepository {

    override fun observeAll(): Flow<List<Exercise>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(name: String, muscleGroup: MuscleGroup, equipment: Equipment): Exercise {
        val entity = ExerciseEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            muscleGroup = muscleGroup.name,
            equipment = equipment.name,
            isCustom = true,
            updatedAt = System.currentTimeMillis(),
        )
        dao.upsert(listOf(entity))
        return entity.toDomain()
    }

    override suspend fun delete(id: String) {
        dao.softDelete(id, System.currentTimeMillis())
    }

    override suspend fun ensureSeeded() {
        if (dao.builtInCount() > 0) return
        val now = System.currentTimeMillis()
        dao.upsert(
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
    }
}
