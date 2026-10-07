package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressionAdvisorTest {

    private fun session(id: String, at: Long, vararg sets: Triple<Double, Int, Double?>) =
        sets.map { (w, r, rpe) -> HistorySet(id, at, w, r, rpe) }

    private fun s(w: Double, r: Int, rpe: Double? = null) = Triple(w, r, rpe)

    @Test
    fun suggestsIncreaseAfterTwoSolidSessionsAtSameWeight() {
        val history = session("a", 100, s(100.0, 5, 8.0), s(100.0, 5, 8.0)) +
            session("b", 200, s(100.0, 5, 8.0), s(100.0, 5, 8.5))
        val advice = ProgressionAdvisor.advise(history, Equipment.BARBELL)
        assertEquals(ProgressionAdvice(100.0, 102.5, 2, 8.5), advice)
    }

    @Test
    fun incrementDependsOnEquipment() {
        val history = session("a", 100, s(20.0, 10)) + session("b", 200, s(20.0, 10))
        assertEquals(22.0, ProgressionAdvisor.advise(history, Equipment.DUMBBELL)!!.suggestedKg, 0.0)
        assertEquals(25.0, ProgressionAdvisor.advise(history, Equipment.MACHINE)!!.suggestedKg, 0.0)
        assertNull(ProgressionAdvisor.advise(history, Equipment.BODYWEIGHT))
    }

    @Test
    fun noAdviceWithOnlyOneSession() {
        assertNull(ProgressionAdvisor.advise(session("a", 100, s(100.0, 5)), Equipment.BARBELL))
    }

    @Test
    fun noAdviceRightAfterAWeightChange() {
        val history = session("a", 100, s(97.5, 5)) + session("b", 200, s(100.0, 5))
        assertNull(ProgressionAdvisor.advise(history, Equipment.BARBELL))
    }

    @Test
    fun noAdviceWhenRepsDropped() {
        val history = session("a", 100, s(100.0, 5), s(100.0, 5)) +
            session("b", 200, s(100.0, 5), s(100.0, 3))
        assertNull(ProgressionAdvisor.advise(history, Equipment.BARBELL))
    }

    @Test
    fun noAdviceWhenItFeltTooHard() {
        val history = session("a", 100, s(100.0, 5, 8.0)) + session("b", 200, s(100.0, 5, 9.5))
        assertNull(ProgressionAdvisor.advise(history, Equipment.BARBELL))
    }

    @Test
    fun onlyTheMostRecentSessionsCount() {
        // An old session at a different weight doesn't block the advice.
        val history = session("old", 50, s(90.0, 5)) +
            session("a", 100, s(100.0, 5)) +
            session("b", 200, s(100.0, 6))
        assertEquals(102.5, ProgressionAdvisor.advise(history, Equipment.BARBELL)!!.suggestedKg, 0.0)
    }

    @Test
    fun warmupSetsBelowTopWeightAreIgnored() {
        val history = session("a", 100, s(60.0, 8), s(100.0, 5)) +
            session("b", 200, s(60.0, 5), s(100.0, 5))
        assertEquals(102.5, ProgressionAdvisor.advise(history, Equipment.BARBELL)!!.suggestedKg, 0.0)
    }
}
