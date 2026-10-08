package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * Health data for one calendar day; a field is null when nothing was recorded.
 * Sleep belongs to the day the night ended on, so today's [sleepMinutes] is last night.
 */
data class DailyHealth(
    val date: LocalDate,
    val sleepMinutes: Int? = null,
    /** Average heart rate while asleep, or the recorded resting heart rate when that's missing. */
    val sleepingHr: Double? = null,
    val steps: Long? = null,
    /** Calories eaten that day before the time of the workout being assessed. */
    val caloriesBeforeWorkout: Double? = null,
)

enum class ReadinessLevel { GOOD, FAIR, POOR }

enum class ReadinessSignal { SLEEP, SLEEPING_HR, ACTIVITY, CALORIES }

/** One signal that is worse than usual. [severity] is 1 (somewhat) or 2 (clearly). */
data class ReadinessFactor(
    val signal: ReadinessSignal,
    val today: Double,
    val usual: Double,
    val severity: Int,
)

data class Readiness(
    val level: ReadinessLevel,
    val factors: List<ReadinessFactor>,
    val today: DailyHealth,
    /** Earlier days with sleep data, i.e. how much of a baseline there is to compare against. */
    val baselineDays: Int,
) {
    /** Until there's a baseline, readiness is shown but never changes any weights. */
    val isCalibrated: Boolean get() = baselineDays >= ReadinessCalculator.MIN_BASELINE_DAYS
}

object ReadinessCalculator {

    const val MIN_BASELINE_DAYS = 7
    const val BASELINE_DAYS = 14

    /**
     * [history] is the days before [today], oldest first; the last one is yesterday.
     * Each signal is compared with the user's own average over [history], and only once
     * that signal has [MIN_BASELINE_DAYS] days of data.
     */
    fun assess(today: DailyHealth, history: List<DailyHealth>): Readiness {
        val baseline = history.takeLast(BASELINE_DAYS)
        val baselineDays = baseline.count { it.sleepMinutes != null }
        if (baselineDays < MIN_BASELINE_DAYS) {
            return Readiness(ReadinessLevel.GOOD, emptyList(), today, baselineDays)
        }

        val factors = listOfNotNull(
            sleepFactor(today, baseline),
            heartRateFactor(today, baseline),
            activityFactor(baseline),
            caloriesFactor(today, baseline),
        )
        val level = when (factors.sumOf { it.severity }) {
            0 -> ReadinessLevel.GOOD
            1 -> ReadinessLevel.FAIR
            else -> ReadinessLevel.POOR
        }
        return Readiness(level, factors, today, baselineDays)
    }

    private fun usual(values: List<Double>): Double? =
        values.takeIf { it.size >= MIN_BASELINE_DAYS }?.average()

    private fun sleepFactor(today: DailyHealth, baseline: List<DailyHealth>): ReadinessFactor? {
        val minutes = today.sleepMinutes?.toDouble() ?: return null
        val usual = usual(baseline.mapNotNull { it.sleepMinutes?.toDouble() }) ?: return null
        val severity = when {
            minutes < usual - 90 || minutes < 5 * 60 -> 2
            minutes < usual - 45 -> 1
            else -> return null
        }
        return ReadinessFactor(ReadinessSignal.SLEEP, minutes, usual, severity)
    }

    private fun heartRateFactor(today: DailyHealth, baseline: List<DailyHealth>): ReadinessFactor? {
        val hr = today.sleepingHr ?: return null
        val usual = usual(baseline.mapNotNull { it.sleepingHr }) ?: return null
        val severity = when {
            hr >= usual + 7 -> 2
            hr >= usual + 4 -> 1
            else -> return null
        }
        return ReadinessFactor(ReadinessSignal.SLEEPING_HR, hr, usual, severity)
    }

    /** A much bigger day than usual yesterday (today's steps are still incomplete). */
    private fun activityFactor(baseline: List<DailyHealth>): ReadinessFactor? {
        val yesterday = baseline.lastOrNull()?.steps?.toDouble() ?: return null
        val usual = usual(baseline.dropLast(1).mapNotNull { it.steps?.toDouble() }) ?: return null
        if (yesterday < 12_000 || yesterday < usual * 1.6) return null
        return ReadinessFactor(ReadinessSignal.ACTIVITY, yesterday, usual, 1)
    }

    /** Only counts when food was logged before the workout today; nothing logged is ignored. */
    private fun caloriesFactor(today: DailyHealth, baseline: List<DailyHealth>): ReadinessFactor? {
        val kcal = today.caloriesBeforeWorkout?.takeIf { it > 0 } ?: return null
        val usual = usual(baseline.mapNotNull { it.caloriesBeforeWorkout?.takeIf { c -> c > 0 } }) ?: return null
        if (usual < 300 || kcal >= usual * 0.6) return null
        return ReadinessFactor(ReadinessSignal.CALORIES, kcal, usual, 1)
    }
}

object WeightAdjustment {

    const val POOR_READINESS_FACTOR = 0.95

    /**
     * [kg] scaled by [factor] and rounded to the equipment's increment, always strictly lighter
     * than [kg]; null for bodyweight exercises or when there's no weight to reduce.
     */
    fun reduce(kg: Double, equipment: Equipment, factor: Double = POOR_READINESS_FACTOR): Double? {
        val step = ProgressionAdvisor.incrementFor(equipment) ?: return null
        if (kg <= 0) return null
        var reduced = (kg * factor / step).roundToLong() * step
        if (reduced >= kg) reduced = kg - step
        return reduced.takeIf { it > 0 }
    }
}
