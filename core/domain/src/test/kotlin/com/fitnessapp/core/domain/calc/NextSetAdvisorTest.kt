package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.calc.NextSetAdvice.Reason
import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoggedSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextSetAdvisorTest {

    private fun set(w: Double, r: Int, rpe: Double?, warmup: Boolean = false) =
        LoggedSet("id", "se", 0, Load.kg(w), r, rpe, 0, isWarmup = warmup)

    private fun advise(vararg sets: LoggedSet, previous: List<LoggedSet> = emptyList()) =
        NextSetAdvisor.advise(sets.toList(), previous, Equipment.DUMBBELL)

    @Test
    fun tooFewRepsSuggestsOneStepDown() {
        val advice = advise(set(30.0, 7, 10.0))!!
        assertEquals(Reason.TOO_FEW_REPS, advice.reason)
        assertEquals(28.0, advice.suggested.value, 0.0)
    }

    @Test
    fun withinTheRangeKeepsTheWeight() {
        assertNull(advise(set(30.0, 10, 9.0)))
        assertNull(advise(set(30.0, 12, 8.0)))
    }

    @Test
    fun twelveAtLowRpeIsTooEasy() {
        val advice = advise(set(30.0, 12, 7.0))!!
        assertEquals(Reason.TOO_EASY, advice.reason)
        assertEquals(32.0, advice.suggested.value, 0.0)
    }

    @Test
    fun fifteenRepsIsTooEasyWhateverTheRpe() {
        assertEquals(Reason.TOO_EASY, advise(set(30.0, 15, 9.5))!!.reason)
    }

    @Test
    fun harderThanLastTimeSuggestsLighter() {
        val advice = advise(set(30.0, 10, 9.5), previous = listOf(set(30.0, 10, 8.0)))!!
        assertEquals(Reason.HARDER_THAN_USUAL, advice.reason)
        assertEquals(8.0, advice.usualRpe!!, 0.0)
    }

    @Test
    fun warmupsGetNoAdviceAndArentComparedWith() {
        assertNull(advise(set(10.0, 15, 5.0, warmup = true)))
        assertNull(advise(set(30.0, 10, 9.5), previous = listOf(set(30.0, 10, 6.0, warmup = true))))
    }
}
