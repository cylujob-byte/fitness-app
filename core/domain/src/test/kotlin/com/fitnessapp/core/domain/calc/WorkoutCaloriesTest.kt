package com.fitnessapp.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutCaloriesTest {

    private val minute = 60_000L

    @Test
    fun endsTwoMinutesAfterLastSet() {
        assertEquals(62 * minute, WorkoutCalories.activeEnd(0, 180 * minute, listOf(10 * minute, 60 * minute)))
    }

    @Test
    fun neverEndsAfterFinishing() {
        assertEquals(61 * minute, WorkoutCalories.activeEnd(0, 61 * minute, listOf(60 * minute)))
    }

    @Test
    fun withoutSetsUsesFinishTime() {
        assertEquals(30 * minute, WorkoutCalories.activeEnd(0, 30 * minute, emptyList()))
    }

    @Test
    fun activeCaloriesLeaveOutRestingBurn() {
        // (5 - 1) MET × 70 kg × 1 h
        assertEquals(280.0, WorkoutCalories.activeKcal(70.0, 0, 60 * minute), 0.001)
    }

    @Test
    fun totalCaloriesIncludeRestingBurn() {
        // 5 MET × 70 kg × 1 h
        assertEquals(350.0, WorkoutCalories.totalKcal(70.0, 0, 60 * minute), 0.001)
    }

    @Test
    fun pausedTimeBurnsNothing() {
        // 90 min with 30 min paused counts as 1 h
        assertEquals(280.0, WorkoutCalories.activeKcal(70.0, 0, 90 * minute, 30 * minute), 0.001)
        assertEquals(350.0, WorkoutCalories.totalKcal(70.0, 0, 90 * minute, 30 * minute), 0.001)
    }
}
