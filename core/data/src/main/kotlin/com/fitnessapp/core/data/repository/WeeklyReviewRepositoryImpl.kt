package com.fitnessapp.core.data.repository

import com.fitnessapp.core.data.db.FitnessDatabase
import com.fitnessapp.core.data.db.ReviewSetRow
import com.fitnessapp.core.data.db.WeeklyReviewEntity
import com.fitnessapp.core.data.db.toDomain
import com.fitnessapp.core.domain.calc.ExerciseReview
import com.fitnessapp.core.domain.calc.ReadinessLevel
import com.fitnessapp.core.domain.calc.ReviewText
import com.fitnessapp.core.domain.calc.WeekExercise
import com.fitnessapp.core.domain.calc.WeekSession
import com.fitnessapp.core.domain.calc.WeeklyStats
import com.fitnessapp.core.domain.calc.WorkoutReview
import com.fitnessapp.core.domain.repository.HealthRepository
import com.fitnessapp.core.domain.repository.SavedReview
import com.fitnessapp.core.domain.repository.WeeklyReviewRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

internal class WeeklyReviewRepositoryImpl @Inject constructor(
    private val db: FitnessDatabase,
    private val health: HealthRepository,
) : WeeklyReviewRepository {

    private val dao = db.weeklyReviewDao()
    private val setDao = db.loggedSetDao()
    private val weightDao = db.bodyWeightDao()
    private val pauseDao = db.pauseDao()

    override suspend fun stats(weekStart: LocalDate): WeeklyStats {
        val from = weekStart.startMillis()
        val until = weekStart.plusWeeks(1).startMillis()
        val previousFrom = weekStart.minusWeeks(1).startMillis()

        val sessions = dao.sessionsBetween(from, until)
        val sets = dao.workingSetsBetween(from, until)
        val library = db.exerciseDao().getAll().associateBy { it.id }

        val exercises = sets.groupBy { it.exerciseId }.mapNotNull { (exerciseId, rows) ->
            val exercise = library[exerciseId]?.toDomain() ?: return@mapNotNull null
            val best = WorkoutReview.best(rows.map { it.toDomain() }) ?: return@mapNotNull null
            val previous = WorkoutReview.best(setDao.previousWorkingSets(exerciseId, from).map { it.toDomain() })
            val bestBefore = dao.workingSetsBefore(exerciseId, from).maxOfOrNull { it.toDomain().score }
            WeekExercise(
                review = ExerciseReview(exercise, best, previous),
                isRecord = bestBefore != null && best.score > bestBefore + 0.05,
            )
        }

        val trainedDayIds = sessions.mapNotNull { it.programDayId }.toSet()
        val weight = weightDao.latestAtOrBefore(until - 1)?.weightKg
        val weightBefore = weightDao.latestAtOrBefore(from - 1)?.weightKg

        // This week's nights so far against the two weeks before.
        val sleep = health.sleepMinutesByDay(weekStart.minusWeeks(2), weekStart.plusDays(6))
        val (thisWeekSleep, earlierSleep) = sleep.entries.partition { !it.key.isBefore(weekStart) }

        return WeeklyStats(
            weekStart = weekStart,
            sessions = sessions.map {
                WeekSession(
                    startedAt = it.startedAt,
                    title = it.title,
                    minutes = (it.toDomain(pauseDao.getForSession(it.id)).activeMillis() / 60_000).toInt(),
                    note = it.note,
                )
            },
            previousSessionCount = dao.sessionsBetween(previousFrom, from).size,
            volumeKg = sets.volume(),
            previousVolumeKg = dao.workingSetsBetween(previousFrom, from).volume(),
            exercises = exercises,
            missedDays = dao.activeTrainingDayIds().filter { it !in trainedDayIds }.mapNotNull { dao.dayName(it) },
            bodyWeightKg = weight,
            bodyWeightChangeKg = if (weight != null && weightBefore != null) weight - weightBefore else null,
            avgSleepMinutes = thisWeekSleep.takeIf { it.isNotEmpty() }?.map { it.value }?.average()?.toInt(),
            usualSleepMinutes = earlierSleep.takeIf { it.size >= MIN_SLEEP_BASELINE_DAYS }?.map { it.value }?.average()?.toInt(),
            readiness = sessions.mapNotNull { health.readiness(it.startedAt)?.takeIf { r -> r.isCalibrated }?.level }
                .groupingBy { it }.eachCount()
                .let { counts -> ReadinessLevel.entries.filter { it in counts }.associateWith { counts.getValue(it) } },
        )
    }

    override fun observeSaved(weekStart: LocalDate): Flow<SavedReview?> =
        dao.observe(weekStart.toString()).map { entity ->
            entity?.let {
                SavedReview(
                    text = ReviewText(it.summary, it.suggestions.lines().filter { line -> line.isNotBlank() }),
                    byAi = it.byAi,
                    generatedAt = it.generatedAt,
                )
            }
        }

    override suspend fun save(weekStart: LocalDate, text: ReviewText, byAi: Boolean) {
        val now = System.currentTimeMillis()
        dao.upsert(
            WeeklyReviewEntity(
                id = weekStart.toString(),
                summary = text.summary,
                suggestions = text.suggestions.joinToString("\n"),
                byAi = byAi,
                generatedAt = now,
                updatedAt = now,
            )
        )
    }

    private fun LocalDate.startMillis() = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun List<ReviewSetRow>.volume() = sumOf { it.weightKg * it.reps }

    private companion object {
        const val MIN_SLEEP_BASELINE_DAYS = 5
    }
}
