package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadinessTest {

    private val today = LocalDate.of(2026, 10, 8)

    /** [days] ordinary days before today: 7h sleep, HR 55, 8000 steps, 600 kcal before training. */
    private fun history(days: Int = 14) = (days downTo 1).map {
        DailyHealth(today.minusDays(it.toLong()), sleepMinutes = 420, sleepingHr = 55.0, steps = 8000, caloriesBeforeWorkout = 600.0)
    }

    private fun day(sleep: Int? = 420, hr: Double? = 55.0, kcal: Double? = 600.0) =
        DailyHealth(today, sleepMinutes = sleep, sleepingHr = hr, caloriesBeforeWorkout = kcal)

    @Test
    fun ordinaryDayIsGood() {
        val r = ReadinessCalculator.assess(day(), history())
        assertEquals(ReadinessLevel.GOOD, r.level)
        assertTrue(r.factors.isEmpty())
        assertTrue(r.isCalibrated)
    }

    @Test
    fun notCalibratedWithoutAWeekOfData() {
        val r = ReadinessCalculator.assess(day(sleep = 240, hr = 70.0), history(days = 6))
        assertFalse(r.isCalibrated)
        assertEquals(ReadinessLevel.GOOD, r.level)
        assertEquals(6, r.baselineDays)
    }

    @Test
    fun somewhatShortSleepIsFair() {
        val r = ReadinessCalculator.assess(day(sleep = 360), history())
        assertEquals(ReadinessLevel.FAIR, r.level)
        assertEquals(ReadinessSignal.SLEEP, r.factors.single().signal)
    }

    @Test
    fun muchShorterSleepIsPoor() {
        val r = ReadinessCalculator.assess(day(sleep = 300), history())
        assertEquals(ReadinessLevel.POOR, r.level)
        assertEquals(420.0, r.factors.single().usual, 0.0)
    }

    @Test
    fun twoMildSignalsArePoor() {
        val r = ReadinessCalculator.assess(day(sleep = 360, hr = 60.0), history())
        assertEquals(ReadinessLevel.POOR, r.level)
        assertEquals(listOf(ReadinessSignal.SLEEP, ReadinessSignal.SLEEPING_HR), r.factors.map { it.signal })
    }

    @Test
    fun elevatedHeartRateAloneIsPoor() {
        assertEquals(ReadinessLevel.POOR, ReadinessCalculator.assess(day(hr = 62.0), history()).level)
    }

    @Test
    fun bigDayYesterdayCounts() {
        val h = history().toMutableList()
        h[h.lastIndex] = h.last().copy(steps = 20_000)
        val r = ReadinessCalculator.assess(day(), h)
        assertEquals(ReadinessSignal.ACTIVITY, r.factors.single().signal)
    }

    @Test
    fun lowCaloriesBeforeWorkoutCounts() {
        val r = ReadinessCalculator.assess(day(kcal = 200.0), history())
        assertEquals(ReadinessSignal.CALORIES, r.factors.single().signal)
    }

    @Test
    fun noFoodLoggedBeforeWorkoutIsIgnored() {
        assertEquals(ReadinessLevel.GOOD, ReadinessCalculator.assess(day(kcal = null), history()).level)
        assertEquals(ReadinessLevel.GOOD, ReadinessCalculator.assess(day(kcal = 0.0), history()).level)
    }

    @Test
    fun missingSignalsAreSkipped() {
        val r = ReadinessCalculator.assess(day(sleep = null, hr = null, kcal = null), history())
        assertEquals(ReadinessLevel.GOOD, r.level)
    }

    @Test
    fun reduceRoundsToEquipmentIncrement() {
        assertEquals(57.5, WeightAdjustment.reduce(60.0, Equipment.BARBELL)!!, 0.0)
        assertEquals(95.0, WeightAdjustment.reduce(100.0, Equipment.BARBELL)!!, 0.0)
        assertEquals(18.0, WeightAdjustment.reduce(20.0, Equipment.DUMBBELL)!!, 0.0)
    }

    @Test
    fun reduceIsAlwaysLighter() {
        // 95% of 40 rounds back up to 40 on a 5 kg stack, so drop one plate instead.
        assertEquals(35.0, WeightAdjustment.reduce(40.0, Equipment.MACHINE)!!, 0.0)
    }

    @Test
    fun reduceSkipsBodyweightAndZero() {
        assertNull(WeightAdjustment.reduce(0.0, Equipment.BARBELL))
        assertNull(WeightAdjustment.reduce(20.0, Equipment.BODYWEIGHT))
    }
}
