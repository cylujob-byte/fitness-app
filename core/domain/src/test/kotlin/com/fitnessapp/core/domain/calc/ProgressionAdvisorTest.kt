package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.calc.ProgressionAdvice.Kind
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressionAdvisorTest {

    private fun session(id: String, at: Long, vararg sets: Pair<Double, Int>) =
        sets.map { (w, r) -> HistorySet(id, at, "setup", Load.kg(w), r, 9.0) }

    @Test
    fun increaseAfterTwoSessionsWithEverySetAtTwelve() {
        val history = session("a", 100, 30.0 to 12, 30.0 to 12) + session("b", 200, 30.0 to 12, 30.0 to 13)
        assertEquals(
            ProgressionAdvice(Kind.INCREASE, Load.kg(30.0), Load.kg(32.0), 2),
            ProgressionAdvisor.advise(history, Equipment.DUMBBELL),
        )
    }

    @Test
    fun highRpeDoesNotBlockTheIncrease() {
        // RPE isn't controlled; reaching 12 reps is what counts.
        val history = listOf(
            HistorySet("a", 100, "s", Load.kg(30.0), 12, 10.0),
            HistorySet("b", 200, "s", Load.kg(30.0), 12, 10.0),
        )
        assertEquals(Kind.INCREASE, ProgressionAdvisor.advise(history, Equipment.DUMBBELL)!!.kind)
    }

    @Test
    fun noIncreaseAfterOnlyOneSessionAtTwelve() {
        assertNull(ProgressionAdvisor.advise(session("a", 100, 30.0 to 12), Equipment.DUMBBELL))
    }

    @Test
    fun noIncreaseWhenOneSetFellShort() {
        val history = session("a", 100, 30.0 to 12, 30.0 to 12) + session("b", 200, 30.0 to 12, 30.0 to 10)
        assertNull(ProgressionAdvisor.advise(history, Equipment.DUMBBELL))
    }

    @Test
    fun noIncreaseRightAfterAWeightChange() {
        val history = session("a", 100, 28.0 to 12) + session("b", 200, 30.0 to 12)
        assertNull(ProgressionAdvisor.advise(history, Equipment.DUMBBELL))
    }

    @Test
    fun lighterSetsBelowTheTopLoadDontCount() {
        val history = session("a", 100, 30.0 to 12, 25.0 to 9) + session("b", 200, 30.0 to 12, 25.0 to 8)
        assertEquals(Kind.INCREASE, ProgressionAdvisor.advise(history, Equipment.DUMBBELL)!!.kind)
    }

    @Test
    fun decreaseWhenNoSetReachedEight() {
        val advice = ProgressionAdvisor.advise(session("a", 100, 40.0 to 7, 40.0 to 6), Equipment.MACHINE)!!
        assertEquals(Kind.DECREASE, advice.kind)
        assertEquals(35.0, advice.suggested.value, 0.0)
    }

    @Test
    fun oneShortSetIsNotADecrease() {
        assertNull(ProgressionAdvisor.advise(session("a", 100, 40.0 to 9, 40.0 to 7), Equipment.MACHINE))
    }

    @Test
    fun noAdviceForBodyweight() {
        val history = session("a", 100, 0.0 to 12) + session("b", 200, 0.0 to 12)
        assertNull(ProgressionAdvisor.advise(history, Equipment.BODYWEIGHT))
    }

    @Test
    fun poundsStepInPounds() {
        fun lb(id: String, at: Long) = listOf(HistorySet(id, at, "s", Load.of(LoadMode.WEIGHT, 45.0, WeightUnit.LB, 0.0), 12, 9.0))
        val advice = ProgressionAdvisor.advise(lb("a", 100) + lb("b", 200), Equipment.DUMBBELL)!!
        assertEquals(50.0, advice.suggested.value, 0.0)
        assertEquals(WeightUnit.LB, advice.suggested.unit)
    }

    @Test
    fun platesStepPerSide() {
        fun plates(id: String, at: Long) = listOf(HistorySet(id, at, "s", Load.of(LoadMode.PLATES, 40.0, WeightUnit.KG, 20.0), 12, 9.0))
        val advice = ProgressionAdvisor.advise(plates("a", 100) + plates("b", 200), Equipment.BARBELL)!!
        assertEquals(41.25, advice.suggested.value, 0.0)
        assertEquals(102.5, advice.suggested.totalKg, 0.001)
    }

    @Test
    fun kgAndPoundSessionsCompareByActualWeight() {
        // 20 kg and 45 lb (20.4 kg) are different weights, so no advice yet.
        val history = listOf(
            HistorySet("a", 100, "s", Load.kg(20.0), 12, 9.0),
            HistorySet("b", 200, "s", Load.of(LoadMode.WEIGHT, 45.0, WeightUnit.LB, 0.0), 12, 9.0),
        )
        assertNull(ProgressionAdvisor.advise(history, Equipment.DUMBBELL))
    }

    @Test
    fun levelsStepByOne() {
        fun lv(id: String, at: Long, level: Double, reps: Int) = listOf(HistorySet(id, at, "s", Load(LoadMode.LEVEL, level), reps, 9.0))
        assertEquals(8.0, ProgressionAdvisor.advise(lv("a", 100, 7.0, 12) + lv("b", 200, 7.0, 12), Equipment.MACHINE)!!.suggested.value, 0.0)
        assertEquals(6.0, ProgressionAdvisor.advise(lv("a", 100, 7.0, 6), Equipment.MACHINE)!!.suggested.value, 0.0)
    }
}
