package com.fitnessapp.core.domain.calc

import kotlin.math.roundToInt

/** Estimated one-rep max calculations. */
object E1rm {

    /**
     * %1RM by "effective reps" (reps + reps in reserve), in half-RPE steps:
     * index = (reps - 1) * 2 + (10 - rpe) * 2. Matches the common RTS RPE chart for 1–12 reps at RPE 6.5–10.
     */
    private val rpeChart = doubleArrayOf(
        100.0, 97.8, 95.5, 93.9, 92.2, 90.7, 89.2, 87.8, 86.3, 85.0,
        83.7, 82.4, 81.1, 79.9, 78.6, 77.4, 76.2, 75.1, 73.9, 72.3,
        70.7, 69.4, 68.0, 66.7, 65.3, 64.0, 62.6, 61.3, 59.9, 58.6,
    )

    fun epley(weightKg: Double, reps: Int): Double {
        require(reps > 0) { "reps must be positive" }
        return if (reps == 1) weightKg else weightKg * (1 + reps / 30.0)
    }

    /** Fraction of 1RM (0..1) for [reps] at [rpe], or null if outside the chart. */
    fun percentOf1rm(reps: Int, rpe: Double): Double? {
        if (reps !in 1..12 || rpe < 6.5 || rpe > 10.0) return null
        val halfSteps = ((10.0 - rpe) * 2).roundToInt()
        val index = (reps - 1) * 2 + halfSteps
        return rpeChart.getOrNull(index)?.div(100.0)
    }

    /** Uses the RPE chart when RPE is known and in range, otherwise falls back to Epley. */
    fun estimate(weightKg: Double, reps: Int, rpe: Double?): Double {
        val pct = rpe?.let { percentOf1rm(reps, it) }
        return if (pct != null) weightKg / pct else epley(weightKg, reps)
    }
}
