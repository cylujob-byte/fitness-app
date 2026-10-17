package com.fitnessapp.core.data.health

import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.calc.WorkoutCalories
import com.fitnessapp.core.domain.calc.WorkoutTime
import com.fitnessapp.core.domain.repository.HealthRepository
import com.fitnessapp.core.domain.repository.HealthSyncResult
import com.fitnessapp.core.domain.repository.HealthWorkout
import com.fitnessapp.core.domain.repository.WorkoutHealthSync
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

internal class WorkoutHealthSyncImpl @Inject constructor(
    db: FitnessDatabase,
    private val health: HealthRepository,
) : WorkoutHealthSync {

    private val sessionDao = db.sessionDao()
    private val setDao = db.loggedSetDao()
    private val weightDao = db.bodyWeightDao()
    private val pauseDao = db.pauseDao()

    override suspend fun sync(sessionId: String): HealthSyncResult {
        val session = sessionDao.get(sessionId) ?: return HealthSyncResult.FAILED
        val endedAt = session.endedAt ?: return HealthSyncResult.FAILED
        val end = WorkoutCalories.activeEnd(session.startedAt, endedAt, setDao.completionTimes(sessionId))
        val pauses = WorkoutTime.clip(pauseDao.getForSession(sessionId).map { it.toDomain() }, session.startedAt, end)
        val pausedMillis = WorkoutTime.pausedMillis(pauses, session.startedAt, end)
        // The latest weight entered on or before the day of the workout.
        val zone = ZoneId.systemDefault()
        val endOfDay = Instant.ofEpochMilli(session.startedAt).atZone(zone).toLocalDate()
            .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val weightKg = weightDao.latestAtOrBefore(endOfDay)?.weightKg
        val kcal = weightKg?.let { WorkoutCalories.activeKcal(it, session.startedAt, end, pausedMillis) }
        val result = health.writeWorkout(
            HealthWorkout(
                sessionId = sessionId,
                title = session.title ?: "重量訓練",
                startedAt = session.startedAt,
                endedAt = end,
                pauses = pauses,
                activeKcal = kcal,
                totalKcal = weightKg?.let { WorkoutCalories.totalKcal(it, session.startedAt, end, pausedMillis) },
            )
        )
        if (result == HealthSyncResult.SYNCED) sessionDao.setHealthSync(sessionId, System.currentTimeMillis(), kcal)
        return result
    }

    override suspend fun resyncIfSynced(sessionId: String) {
        if (sessionDao.get(sessionId)?.healthSyncedAt != null) sync(sessionId)
    }

    override suspend fun remove(sessionId: String) {
        health.deleteWorkout(sessionId)
    }
}
