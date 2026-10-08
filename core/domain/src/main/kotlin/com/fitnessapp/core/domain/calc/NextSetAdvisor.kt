package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoggedSet

/** What to do on the next set, judged from the working set just logged. */
data class NextSetAdvice(
    val reason: Reason,
    val last: LoggedSet,
    val suggested: Load,
    /** For [Reason.HARDER_THAN_USUAL]: the lowest RPE last time for the same work. */
    val usualRpe: Double? = null,
) {
    enum class Reason {
        /** Fewer than [ProgressionAdvisor.REP_MIN] reps. */
        TOO_FEW_REPS,

        /** Same load and reps felt clearly harder than last time. */
        HARDER_THAN_USUAL,

        /** Plenty of reps left: past the top of the range, or the top of the range at a low RPE. */
        TOO_EASY,
    }

    val isIncrease: Boolean get() = reason == Reason.TOO_EASY
}

object NextSetAdvisor {

    /** Reps that are clearly too easy whatever the RPE. */
    const val EASY_REPS = 15

    /** At [ProgressionAdvisor.REP_MAX] reps or more, an RPE at or below this is too easy. */
    const val EASY_RPE = 7.0

    /**
     * Advice after the latest set of [sets], when it's a working set; [previousSets] are last
     * time's sets on the same setup. Warm-ups are ignored on both sides.
     */
    fun advise(sets: List<LoggedSet>, previousSets: List<LoggedSet>, equipment: Equipment): NextSetAdvice? {
        val last = sets.lastOrNull()?.takeIf { !it.isWarmup } ?: return null
        if (last.reps < ProgressionAdvisor.REP_MIN) {
            val lower = Loads.stepDown(last.load, equipment) ?: return null
            return NextSetAdvice(NextSetAdvice.Reason.TOO_FEW_REPS, last, lower)
        }
        RpeCheck.check(listOf(last), previousSets.filter { !it.isWarmup }, equipment)?.let {
            return NextSetAdvice(NextSetAdvice.Reason.HARDER_THAN_USUAL, last, it.suggested, it.usualRpe)
        }
        val rpe = last.rpe
        val tooEasy = last.reps >= EASY_REPS ||
            (last.reps >= ProgressionAdvisor.REP_MAX && rpe != null && rpe <= EASY_RPE)
        if (tooEasy) {
            val higher = Loads.stepUp(last.load, equipment) ?: return null
            return NextSetAdvice(NextSetAdvice.Reason.TOO_EASY, last, higher)
        }
        return null
    }
}
