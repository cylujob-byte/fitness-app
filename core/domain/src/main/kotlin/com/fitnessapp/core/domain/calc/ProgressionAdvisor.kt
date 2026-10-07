package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment

/** Suggests going up in weight once the current weight has been handled consistently. */
data class ProgressionAdvice(
    val currentKg: Double,
    val suggestedKg: Double,
    /** How many recent sessions in a row used [currentKg] as the top weight. */
    val sessions: Int,
    /** Highest RPE logged at [currentKg] in those sessions, or null when RPE wasn't logged. */
    val maxRpe: Double?,
)

object ProgressionAdvisor {

    const val SESSIONS_REQUIRED = 2
    const val MAX_RPE = 8.5

    fun incrementFor(equipment: Equipment): Double? = when (equipment) {
        Equipment.BARBELL -> 2.5
        Equipment.DUMBBELL -> 2.0
        Equipment.MACHINE -> 5.0
        Equipment.CABLE -> 2.5
        Equipment.OTHER -> 2.5
        Equipment.BODYWEIGHT -> null
    }

    /**
     * [history] is every earlier set of one exercise. Advises an increase when the last
     * [SESSIONS_REQUIRED] sessions all topped out at the same weight, total reps at that weight
     * did not go down from one session to the next, and no set at that weight exceeded [MAX_RPE].
     */
    fun advise(history: List<HistorySet>, equipment: Equipment): ProgressionAdvice? {
        val increment = incrementFor(equipment) ?: return null
        val recent = history
            .groupBy { it.sessionId }
            .values
            .sortedByDescending { it.first().sessionStartedAt }
            .take(SESSIONS_REQUIRED)
        if (recent.size < SESSIONS_REQUIRED) return null

        val weight = recent.first().maxOf { it.weightKg }
        if (weight <= 0.0 || recent.any { s -> s.maxOf { it.weightKg } != weight }) return null

        val atWeight = recent.map { s -> s.filter { it.weightKg == weight } }
        // Oldest first: each session must match or beat the one before it.
        val totals = atWeight.map { s -> s.sumOf { it.reps } }.reversed()
        if (totals.zipWithNext().any { (before, after) -> after < before }) return null

        val maxRpe = atWeight.flatten().mapNotNull { it.rpe }.maxOrNull()
        if (maxRpe != null && maxRpe > MAX_RPE) return null

        return ProgressionAdvice(
            currentKg = weight,
            suggestedKg = weight + increment,
            sessions = recent.size,
            maxRpe = maxRpe,
        )
    }
}
