package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.WeightUnit

/** Suggests the next session's load from how the last sessions went against the rep range. */
data class ProgressionAdvice(
    val kind: Kind,
    val current: Load,
    val suggested: Load,
    /** How many recent sessions the advice is based on. */
    val sessions: Int,
) {
    enum class Kind { INCREASE, DECREASE }
}

/**
 * Double progression: stay at a load until every working set reaches [REP_MAX], then go up a
 * step; drop a step when the load no longer allows [REP_MIN].
 */
object ProgressionAdvisor {

    const val REP_MIN = 8
    const val REP_MAX = 12
    const val SESSIONS_REQUIRED = 2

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
     * [history] is every earlier working set (no warm-ups) of one exercise on one setup.
     * - Increase when the last [SESSIONS_REQUIRED] sessions topped out at the same load and
     *   every set at that load reached [REP_MAX].
     * - Decrease when no set at the top load of the last session reached [REP_MIN].
     * Suggestions keep the unit and mode of the latest top set.
     */
    fun advise(history: List<HistorySet>, equipment: Equipment): ProgressionAdvice? {
        val recent = history
            .groupBy { it.sessionId }
            .values
            .sortedByDescending { it.first().sessionStartedAt }
            .take(SESSIONS_REQUIRED)
        val latest = recent.firstOrNull() ?: return null

        val top = latest.maxBy { it.load.comparable }.load
        if (top.comparable <= 0.0) return null

        val latestAtTop = latest.filter { it.load.sameAs(top) }
        if (latestAtTop.all { it.reps < REP_MIN }) {
            val lower = Loads.stepDown(top, equipment) ?: return null
            return ProgressionAdvice(ProgressionAdvice.Kind.DECREASE, top, lower, 1)
        }

        if (recent.size < SESSIONS_REQUIRED) return null
        if (recent.any { s -> !s.maxBy { it.load.comparable }.load.sameAs(top) }) return null
        val allReachedMax = recent.all { s -> s.filter { it.load.sameAs(top) }.all { it.reps >= REP_MAX } }
        if (!allReachedMax) return null
        val higher = Loads.stepUp(top, equipment) ?: return null
        return ProgressionAdvice(ProgressionAdvice.Kind.INCREASE, top, higher, recent.size)
    }
}
