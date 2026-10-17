package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.PausePeriod

/** Workout time with the paused stretches taken out. Times are epoch milliseconds. */
object WorkoutTime {

    /** Time paused within [from, until]; a pause still running counts up to [until]. */
    fun pausedMillis(pauses: List<PausePeriod>, from: Long, until: Long): Long =
        clip(pauses, from, until).sumOf { it.endedAt!! - it.startedAt }

    /** Time from [startedAt] to [until] that wasn't paused. */
    fun activeMillis(startedAt: Long, until: Long, pauses: List<PausePeriod>): Long =
        (until - startedAt - pausedMillis(pauses, startedAt, until)).coerceAtLeast(0)

    /** The pauses cut to [from, until], all closed; ones entirely outside are dropped. */
    fun clip(pauses: List<PausePeriod>, from: Long, until: Long): List<PausePeriod> =
        pauses.mapNotNull { pause ->
            val start = pause.startedAt.coerceAtLeast(from)
            val end = (pause.endedAt ?: until).coerceAtMost(until)
            if (end > start) PausePeriod(start, end) else null
        }
}
