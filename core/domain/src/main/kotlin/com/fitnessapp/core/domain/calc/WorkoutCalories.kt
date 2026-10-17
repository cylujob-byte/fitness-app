package com.fitnessapp.core.domain.calc

/** Estimates the active calories of a weight training session from body weight and time. */
object WorkoutCalories {

    /** General-intensity resistance training (Compendium of Physical Activities). */
    const val MET = 5.0

    /** Time after the last set that still counts as training. */
    const val COOL_DOWN_MILLIS = 2 * 60_000L

    /**
     * When the workout really ended: 2 minutes after the last set, so a forgotten 完成 tap
     * doesn't inflate the time; never later than [endedAt].
     */
    fun activeEnd(startedAt: Long, endedAt: Long, setTimes: List<Long>): Long {
        val lastSet = setTimes.maxOrNull() ?: return endedAt
        return (lastSet + COOL_DOWN_MILLIS).coerceAtMost(endedAt).coerceAtLeast(startedAt + 1)
    }

    /**
     * Active calories only: the 1 MET of resting burn is left out, since Health Connect apps
     * add the resting (basal) calories separately. [pausedMillis] is left out of the time.
     */
    fun activeKcal(bodyWeightKg: Double, startedAt: Long, endedAt: Long, pausedMillis: Long = 0): Double {
        val hours = (endedAt - startedAt - pausedMillis).coerceAtLeast(0) / 3_600_000.0
        return (MET - 1.0) * bodyWeightKg * hours
    }

    /** Active plus resting calories: the full MET over the workout. */
    fun totalKcal(bodyWeightKg: Double, startedAt: Long, endedAt: Long, pausedMillis: Long = 0): Double {
        val hours = (endedAt - startedAt - pausedMillis).coerceAtLeast(0) / 3_600_000.0
        return MET * bodyWeightKg * hours
    }
}
