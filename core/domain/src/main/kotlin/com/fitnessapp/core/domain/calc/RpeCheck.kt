package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.LoggedSet

/** A set felt clearly harder than the same work did last time. */
data class RpeAlert(
    val weightKg: Double,
    val reps: Int,
    val rpe: Double,
    /** Lowest RPE logged last time for the same weight and at least as many reps. */
    val usualRpe: Double,
    val suggestedKg: Double,
)

object RpeCheck {

    const val RPE_JUMP = 1.0

    /**
     * Compares the latest set today with last time's sets at the same weight and at least as
     * many reps. Returns an alert suggesting a lighter next set when today's RPE is
     * [RPE_JUMP] or more above the easiest of those.
     */
    fun check(sets: List<LoggedSet>, previousSets: List<LoggedSet>, equipment: Equipment): RpeAlert? {
        val last = sets.lastOrNull() ?: return null
        val rpe = last.rpe ?: return null
        val usual = previousSets
            .filter { it.weightKg == last.weightKg && it.reps >= last.reps }
            .mapNotNull { it.rpe }
            .minOrNull() ?: return null
        if (rpe - usual < RPE_JUMP) return null
        val suggested = WeightAdjustment.reduce(last.weightKg, equipment) ?: return null
        return RpeAlert(last.weightKg, last.reps, rpe, usual, suggested)
    }
}
