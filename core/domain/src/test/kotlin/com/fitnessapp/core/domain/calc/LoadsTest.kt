package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoadsTest {

    private fun reduceKg(kg: Double, equipment: Equipment) = Loads.reduce(Load.kg(kg), equipment)?.value

    @Test
    fun poundsConvertBothWays() {
        assertEquals(20.41, Loads.toKg(45.0, WeightUnit.LB), 0.01)
        assertEquals(45.0, Loads.fromKg(Loads.toKg(45.0, WeightUnit.LB), WeightUnit.LB), 1e-9)
    }

    @Test
    fun platesTotalAddsBaseAndBothSides() {
        val load = Load.of(LoadMode.PLATES, 40.0, WeightUnit.KG, baseKg = 20.0)
        assertEquals(100.0, load.totalKg, 0.0)
        assertEquals(20.0, load.baseKg, 1e-9)
        assertEquals(102.5, load.withValue(41.25).totalKg, 1e-9)
    }

    @Test
    fun platesInPoundsOnAKgBar() {
        // 45 lb a side on a 20 kg bar ≈ 60.8 kg.
        val load = Load.of(LoadMode.PLATES, 45.0, WeightUnit.LB, baseKg = 20.0)
        assertEquals(60.82, load.totalKg, 0.01)
    }

    @Test
    fun levelsHaveNoWeight() {
        val load = Load(LoadMode.LEVEL, 8.0)
        assertEquals(0.0, load.totalKg, 0.0)
        assertEquals(8.0, load.comparable, 0.0)
    }

    @Test
    fun reduceRoundsToEquipmentIncrement() {
        assertEquals(57.5, reduceKg(60.0, Equipment.BARBELL)!!, 0.0)
        assertEquals(95.0, reduceKg(100.0, Equipment.BARBELL)!!, 0.0)
        assertEquals(18.0, reduceKg(20.0, Equipment.DUMBBELL)!!, 0.0)
    }

    @Test
    fun reduceIsAlwaysLighter() {
        // 95% of 40 rounds back up to 40 on a 5 kg stack, so drop one plate instead.
        assertEquals(35.0, reduceKg(40.0, Equipment.MACHINE)!!, 0.0)
    }

    @Test
    fun reducePoundsInPoundSteps() {
        val reduced = Loads.reduce(Load.of(LoadMode.WEIGHT, 50.0, WeightUnit.LB, 0.0), Equipment.DUMBBELL)!!
        assertEquals(45.0, reduced.value, 0.0)
        assertEquals(WeightUnit.LB, reduced.unit)
    }

    @Test
    fun reducePlatesKeepsTheBar() {
        // 100 kg total → 95 kg target → 37.5 per side on a 20 kg bar.
        val reduced = Loads.reduce(Load.of(LoadMode.PLATES, 40.0, WeightUnit.KG, 20.0), Equipment.BARBELL)!!
        assertEquals(37.5, reduced.value, 0.0)
        assertEquals(95.0, reduced.totalKg, 1e-9)
    }

    @Test
    fun reduceLevelGoesDownOne() {
        assertEquals(7.0, Loads.reduce(Load(LoadMode.LEVEL, 8.0), Equipment.MACHINE)!!.value, 0.0)
        assertNull(Loads.reduce(Load(LoadMode.LEVEL, 1.0), Equipment.MACHINE))
    }

    @Test
    fun reduceSkipsBodyweightAndZero() {
        assertNull(reduceKg(0.0, Equipment.BARBELL))
        assertNull(reduceKg(20.0, Equipment.BODYWEIGHT))
    }
}
