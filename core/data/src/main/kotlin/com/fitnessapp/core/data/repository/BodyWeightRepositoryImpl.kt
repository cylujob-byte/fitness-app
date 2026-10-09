package com.fitnessapp.core.data.repository

import com.fitnessapp.core.data.db.BodyWeightEntity
import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.calc.Loads
import com.fitnessapp.core.domain.model.BodyWeight
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.core.domain.repository.BodyWeightRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

internal class BodyWeightRepositoryImpl @Inject constructor(
    db: FitnessDatabase,
) : BodyWeightRepository {

    private val dao = db.bodyWeightDao()

    override fun observeLatest(): Flow<BodyWeight?> = dao.observeLatest().map { it?.toDomain() }

    override suspend fun add(value: Double, unit: WeightUnit) {
        val now = System.currentTimeMillis()
        dao.upsert(
            BodyWeightEntity(
                id = UUID.randomUUID().toString(),
                value = value,
                unit = unit.name,
                weightKg = Loads.toKg(value, unit),
                measuredAt = now,
                updatedAt = now,
            )
        )
    }
}
