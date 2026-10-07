package com.fitnessapp.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class E1rmTest {

    @Test
    fun epleySingleIsTheWeightItself() {
        assertEquals(140.0, E1rm.epley(140.0, 1), 0.0001)
    }

    @Test
    fun epleyFiveReps() {
        assertEquals(116.6667, E1rm.epley(100.0, 5), 0.001)
    }

    @Test
    fun rpeChartMatchesKnownCells() {
        assertEquals(1.0, E1rm.percentOf1rm(1, 10.0)!!, 0.0001)
        assertEquals(0.955, E1rm.percentOf1rm(1, 9.0)!!, 0.0001)
        assertEquals(0.811, E1rm.percentOf1rm(5, 8.0)!!, 0.0001)
        assertEquals(0.586, E1rm.percentOf1rm(12, 6.5)!!, 0.0001)
    }

    @Test
    fun rpeChartOutOfRangeIsNull() {
        assertNull(E1rm.percentOf1rm(13, 8.0))
        assertNull(E1rm.percentOf1rm(5, 6.0))
        assertNull(E1rm.percentOf1rm(0, 8.0))
    }

    @Test
    fun estimatePrefersRpeChart() {
        // 5 reps @ RPE 8 -> 81.1%
        assertEquals(100.0 / 0.811, E1rm.estimate(100.0, 5, 8.0), 0.001)
    }

    @Test
    fun estimateFallsBackToEpleyWithoutRpe() {
        assertEquals(E1rm.epley(100.0, 5), E1rm.estimate(100.0, 5, null), 0.0001)
        assertEquals(E1rm.epley(60.0, 15), E1rm.estimate(60.0, 15, 9.0), 0.0001)
    }
}
