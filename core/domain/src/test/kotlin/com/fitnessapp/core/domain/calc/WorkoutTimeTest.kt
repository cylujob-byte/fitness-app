package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.PausePeriod
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutTimeTest {

    private val minute = 60_000L

    @Test
    fun withoutPausesIsTheWholeTime() {
        assertEquals(60 * minute, WorkoutTime.activeMillis(0, 60 * minute, emptyList()))
    }

    @Test
    fun leavesOutClosedPauses() {
        val pauses = listOf(PausePeriod(10 * minute, 20 * minute), PausePeriod(30 * minute, 35 * minute))
        assertEquals(45 * minute, WorkoutTime.activeMillis(0, 60 * minute, pauses))
    }

    @Test
    fun runningPauseCountsUpToNow() {
        val pauses = listOf(PausePeriod(40 * minute, null))
        assertEquals(40 * minute, WorkoutTime.activeMillis(0, 50 * minute, pauses))
    }

    @Test
    fun pausesAreCutToTheRange() {
        // The calories stop 2 minutes after the last set, which can fall inside a pause.
        val pauses = listOf(PausePeriod(50 * minute, 70 * minute), PausePeriod(80 * minute, 90 * minute))
        assertEquals(listOf(PausePeriod(50 * minute, 60 * minute)), WorkoutTime.clip(pauses, 0, 60 * minute))
        assertEquals(10 * minute, WorkoutTime.pausedMillis(pauses, 0, 60 * minute))
    }
}
