package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.WeightUnit

/** Suggests going up once the current load has been handled consistently. */
data class ProgressionAdvice(
    val current: Load,
    val suggested: Load,
    /** How many recent sessions in a row used [current] as the top load. */
    val sessions: Int,
    /** Highest RPE logged at [current] in those sessions, or null when RPE wasn't logged. */
    val maxRpe: Double?,
)

object ProgressionAdvisor {

    const val SESSIONS_REQUIRED = 2
    const val MAX_RPE = 8.5

    fun incrementFor(equipment: Equipment, unit: WeightUnit = WeightUnit.KG): Double? = when (unit) {
        WeightUnit.KG -> when (equipment) {
            Equipment.BARBELL -> 2.5
            Equipment.DUMBBELL -> 2.0
            Equipment.MACHINE -> 5.0
            Equipment.CABLE -> 2.5
            Equipment.OTHER -> 2.5
            Equipment.BODYWEIGHT -> null
        }
        WeightUnit.LB -> when (equipment) {
            Equipment.MACHINE -> 10.0
            Equipment.BODYWEIGHT -> null
            else -> 5.0
        }
    }

    /**
     * [history] is every earlier set of one exercise on one setup. Advises one step up when the
     * last [SESSIONS_REQUIRED] sessions all topped out at the same load, total reps at that load
     * did not go down from one session to the next, and no set at that load exceeded [MAX_RPE].
     * The suggestion keeps the unit and mode of the latest top set.
     */
    fun advise(history: List<HistorySet>, equipment: Equipment): ProgressionAdvice? {
        val recent = history
            .groupBy { it.sessionId }
            .values
            .sortedByDescending { it.first().sessionStartedAt }
            .take(SESSIONS_REQUIRED)
        if (recent.size < SESSIONS_REQUIRED) return null

        val top = recent.first().maxBy { it.load.comparable }.load
        if (top.comparable <= 0.0) return null
        if (recent.any { s -> !s.maxBy { it.load.comparable }.load.sameAs(top) }) return null
        val step = Loads.step(top.mode, top.unit, equipment) ?: return null

        val atTop = recent.map { s -> s.filter { it.load.sameAs(top) } }
        // Oldest first: each session must match or beat the one before it.
        val totals = atTop.map { s -> s.sumOf { it.reps } }.reversed()
        if (totals.zipWithNext().any { (before, after) -> after < before }) return null

        val maxRpe = atTop.flatten().mapNotNull { it.rpe }.maxOrNull()
        if (maxRpe != null && maxRpe > MAX_RPE) return null

        return ProgressionAdvice(
            current = top,
            suggested = top.withValue(top.value + step),
            sessions = recent.size,
            maxRpe = maxRpe,
        )
    }
}
