package com.fitnessapp.core.domain.calc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseProgressTest {

    private fun set(session: String, at: Long, w: Double, r: Int, rpe: Double? = null) =
        HistorySet(session, at, w, r, rpe)

    @Test
    fun groupsBySessionOldestFirst() {
        val progress = ExerciseProgress.from(
            listOf(
                set("b", 200, 105.0, 5),
                set("a", 100, 100.0, 5),
                set("a", 100, 100.0, 4),
            )
        )
        assertEquals(listOf("a", "b"), progress.sessions.map { it.sessionId })
        assertEquals(900.0, progress.sessions[0].volumeKg, 0.001)
        assertEquals(E1rm.epley(105.0, 5), progress.sessions[1].bestE1rm, 0.001)
    }

    @Test
    fun recordsPickBestOfEachKind() {
        val single = set("a", 100, 120.0, 1)
        val fives = set("b", 200, 105.0, 5, rpe = 8.0) // e1RM ≈ 129.5
        val volume = set("c", 300, 80.0, 12)
        val progress = ExerciseProgress.from(listOf(single, fives, volume, set("c", 300, 80.0, 12)))

        assertEquals(fives, progress.records.bestE1rm)
        assertEquals(single, progress.records.heaviest)
        assertEquals("c", progress.records.bestVolumeSession?.sessionId)
    }

    @Test
    fun emptyHistoryHasNoRecords() {
        val progress = ExerciseProgress.from(emptyList())
        assertTrue(progress.sessions.isEmpty())
        assertNull(progress.records.bestE1rm)
        assertEquals(0.0, ExerciseProgress.bestE1rm(emptyList()), 0.0)
    }

    @Test
    fun bodyweightSetsHaveZeroE1rm() {
        assertEquals(0.0, set("a", 1, 0.0, 10).e1rm(), 0.0)
    }
}
