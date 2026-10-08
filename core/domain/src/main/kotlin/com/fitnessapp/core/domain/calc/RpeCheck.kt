package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoggedSet

/** A set felt clearly harder than the same work did last time. */
data class RpeAlert(
    val load: Load,
    val reps: Int,
    val rpe: Double,
    /** Lowest RPE logged last time for the same load and at least as many reps. */
    val usualRpe: Double,
    val suggested: Load,
)

object RpeCheck {

    const val RPE_JUMP = 1.0

    /**
     * Compares the latest set today with last time's sets at the same load and at least as
     * many reps. Returns an alert suggesting a lighter next set when today's RPE is
     * [RPE_JUMP] or more above the easiest of those.
     */
    fun check(sets: List<LoggedSet>, previousSets: List<LoggedSet>, equipment: Equipment): RpeAlert? {
        val last = sets.lastOrNull() ?: return null
        val rpe = last.rpe ?: return null
        val usual = previousSets
            .filter { it.load.sameAs(last.load) && it.reps >= last.reps }
            .mapNotNull { it.rpe }
            .minOrNull() ?: return null
        if (rpe - usual < RPE_JUMP) return null
        val suggested = Loads.reduce(last.load, equipment) ?: return null
        return RpeAlert(last.load, last.reps, rpe, usual, suggested)
    }
}
