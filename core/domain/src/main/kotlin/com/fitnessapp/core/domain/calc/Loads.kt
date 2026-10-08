package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.WeightUnit
import kotlin.math.roundToLong

object Loads {

    const val LB_TO_KG = 0.45359237
    const val POOR_READINESS_FACTOR = 0.95

    fun toKg(value: Double, unit: WeightUnit): Double = if (unit == WeightUnit.LB) value * LB_TO_KG else value

    fun fromKg(kg: Double, unit: WeightUnit): Double = if (unit == WeightUnit.LB) kg / LB_TO_KG else kg

    fun totalKg(mode: LoadMode, value: Double, unit: WeightUnit, baseKg: Double): Double = when (mode) {
        LoadMode.WEIGHT -> toKg(value, unit)
        LoadMode.PLATES -> baseKg + 2 * toKg(value, unit)
        LoadMode.LEVEL -> 0.0
    }

    /** Smallest sensible change of the entered value; null when the equipment isn't loaded. */
    fun step(mode: LoadMode, unit: WeightUnit, equipment: Equipment): Double? = when (mode) {
        LoadMode.LEVEL -> 1.0
        // Per side: the smallest common plate pair.
        LoadMode.PLATES -> if (unit == WeightUnit.KG) 1.25 else 2.5
        LoadMode.WEIGHT -> ProgressionAdvisor.incrementFor(equipment, unit)
    }

    /** One step heavier; null when the equipment has no step (bodyweight). */
    fun stepUp(load: Load, equipment: Equipment): Load? {
        val step = step(load.mode, load.unit, equipment) ?: return null
        val next = load.value + step
        return load.withValue(next)
    }

    /** One step lighter; null when there's nothing lighter (level 1, an empty bar, no step). */
    fun stepDown(load: Load, equipment: Equipment): Load? {
        val step = step(load.mode, load.unit, equipment) ?: return null
        val next = load.value - step
        val min = when (load.mode) {
            LoadMode.LEVEL -> 1.0
            LoadMode.PLATES -> 0.0
            LoadMode.WEIGHT -> step
        }
        return if (next < min) null else load.withValue(next)
    }

    /**
     * [load] made about [factor] lighter and rounded to the equipment's step, always strictly
     * lighter: one level down, or the total scaled with the plates rounded per side.
     * Null when there's nothing lighter to suggest.
     */
    fun reduce(load: Load, equipment: Equipment, factor: Double = POOR_READINESS_FACTOR): Load? {
        val step = step(load.mode, load.unit, equipment) ?: return null
        if (load.value <= 0) return null
        fun round(v: Double) = (v / step).roundToLong() * step
        var reduced = when (load.mode) {
            LoadMode.LEVEL -> load.value - 1
            LoadMode.WEIGHT -> round(load.value * factor)
            LoadMode.PLATES -> {
                val base = fromKg(load.baseKg, load.unit)
                round(((base + 2 * load.value) * factor - base) / 2)
            }
        }
        if (reduced >= load.value) reduced = load.value - step
        val min = when (load.mode) {
            LoadMode.LEVEL -> 1.0
            LoadMode.PLATES -> 0.0 // an empty bar is still a set
            LoadMode.WEIGHT -> step
        }
        return if (reduced < min) null else load.withValue(reduced)
    }
}
