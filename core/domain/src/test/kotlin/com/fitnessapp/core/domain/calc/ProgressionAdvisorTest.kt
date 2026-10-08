package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressionAdvisorTest {

    private fun session(id: String, at: Long, vararg sets: Triple<Double, Int, Double?>) =
        sets.map { (w, r, rpe) -> HistorySet(id, at, "setup", Load.kg(w), r, rpe) }

    private fun s(w: Double, r: Int, rpe: Double? = null) = Triple(w, r, rpe)

    @Test
    fun suggestsIncreaseAfterTwoSolidSessionsAtSameWeight() {
        val history = session("a", 100, s(100.0, 5, 8.0), s(100.0, 5, 8.0)) +
            session("b", 200, s(100.0, 5, 8.0), s(100.0, 5, 8.5))
        val advice = ProgressionAdvisor.advise(history, Equipment.BARBELL)
        assertEquals(ProgressionAdvice(Load.kg(100.0), Load.kg(102.5), 2, 8.5), advice)
    }

    @Test
    fun incrementDependsOnEquipment() {
        val history = session("a", 100, s(20.0, 10)) + session("b", 200, s(20.0, 10))
        assertEquals(22.0, ProgressionAdvisor.advise(history, Equipment.DUMBBELL)!!.suggested.value, 0.0)
        assertEquals(25.0, ProgressionAdvisor.advise(history, Equipment.MACHINE)!!.suggested.value, 0.0)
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
        assertEquals(102.5, ProgressionAdvisor.advise(history, Equipment.BARBELL)!!.suggested.value, 0.0)
    }

    @Test
    fun warmupSetsBelowTopWeightAreIgnored() {
        val history = session("a", 100, s(60.0, 8), s(100.0, 5)) +
            session("b", 200, s(60.0, 5), s(100.0, 5))
        assertEquals(102.5, ProgressionAdvisor.advise(history, Equipment.BARBELL)!!.suggested.value, 0.0)
    }

    @Test
    fun poundsStepInPounds() {
        fun lb(id: String, at: Long) = listOf(HistorySet(id, at, "s", Load.of(LoadMode.WEIGHT, 45.0, WeightUnit.LB, 0.0), 10, 8.0))
        val advice = ProgressionAdvisor.advise(lb("a", 100) + lb("b", 200), Equipment.DUMBBELL)!!
        assertEquals(50.0, advice.suggested.value, 0.0)
        assertEquals(WeightUnit.LB, advice.suggested.unit)
    }

    @Test
    fun platesStepPerSide() {
        fun plates(id: String, at: Long) = listOf(HistorySet(id, at, "s", Load.of(LoadMode.PLATES, 40.0, WeightUnit.KG, 20.0), 5, 8.0))
        val advice = ProgressionAdvisor.advise(plates("a", 100) + plates("b", 200), Equipment.BARBELL)!!
        assertEquals(41.25, advice.suggested.value, 0.0)
        assertEquals(102.5, advice.suggested.totalKg, 0.001)
    }

    @Test
    fun kgAndPoundSessionsCompareByActualWeight() {
        // 20 kg and 45 lb (20.4 kg) are different weights, so no advice yet.
        val history = listOf(
            HistorySet("a", 100, "s", Load.kg(20.0), 10, 8.0),
            HistorySet("b", 200, "s", Load.of(LoadMode.WEIGHT, 45.0, WeightUnit.LB, 0.0), 10, 8.0),
        )
        assertNull(ProgressionAdvisor.advise(history, Equipment.DUMBBELL))
    }

    @Test
    fun levelsStepByOne() {
        fun lv(id: String, at: Long) = listOf(HistorySet(id, at, "s", Load(LoadMode.LEVEL, 7.0), 10, 8.0))
        assertEquals(8.0, ProgressionAdvisor.advise(lv("a", 100) + lv("b", 200), Equipment.MACHINE)!!.suggested.value, 0.0)
    }
}
