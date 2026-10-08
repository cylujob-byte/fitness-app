package com.fitnessapp.core.domain.model

import com.fitnessapp.core.domain.calc.Loads

enum class WeightUnit { KG, LB }

/** How a set's load is entered. */
enum class LoadMode {
    /** The weight itself, e.g. a dumbbell or a pin-loaded stack. */
    WEIGHT,

    /** Plates on one side; the setup's base weight (empty bar, sled) is added for the total. */
    PLATES,

    /** Equipment marked only with levels (Lv1, Lv2, ...); not convertible to weight. */
    LEVEL,
}

/**
 * One piece of equipment an exercise is done on, e.g. two chest-press machines whose
 * different lines of force make the same weight feel different. History, advice and PRs
 * are tracked per setup.
 */
data class EquipmentSetup(
    val id: String,
    val exerciseId: String,
    val name: String,
    val mode: LoadMode,
    /** Empty bar or sled weight in [baseUnit]; only used for [LoadMode.PLATES]. */
    val baseWeight: Double = 0.0,
    val baseUnit: WeightUnit = WeightUnit.KG,
    /** Highest level on the equipment, when known; only used for [LoadMode.LEVEL]. */
    val maxLevel: Int? = null,
) {
    val baseKg: Double get() = if (mode == LoadMode.PLATES) Loads.toKg(baseWeight, baseUnit) else 0.0

    companion object {
        const val DEFAULT_NAME = "預設"

        fun defaultId(exerciseId: String) = "default-$exerciseId"

        /** Every exercise has this setup; barbells are entered as plates on a 20 kg bar. */
        fun defaultFor(exercise: Exercise) = EquipmentSetup(
            id = defaultId(exercise.id),
            exerciseId = exercise.id,
            name = DEFAULT_NAME,
            mode = if (exercise.equipment == Equipment.BARBELL) LoadMode.PLATES else LoadMode.WEIGHT,
            baseWeight = if (exercise.equipment == Equipment.BARBELL) 20.0 else 0.0,
        )
    }
}

/**
 * A set's load as entered ([value] in [unit], per side for plates, or a level) plus the
 * total in kg used for e1RM and volume (0 for levels).
 */
data class Load(
    val mode: LoadMode,
    val value: Double,
    val unit: WeightUnit = WeightUnit.KG,
    val totalKg: Double = Loads.totalKg(mode, value, unit, 0.0),
) {
    /** The base weight that was added to the plates, in kg. */
    val baseKg: Double get() = if (mode == LoadMode.PLATES) totalKg - 2 * Loads.toKg(value, unit) else 0.0

    /** What progress is measured in: the level for level equipment, otherwise total kg. */
    val comparable: Double get() = if (mode == LoadMode.LEVEL) value else totalKg

    fun sameAs(other: Load): Boolean =
        (mode == LoadMode.LEVEL) == (other.mode == LoadMode.LEVEL) && kotlin.math.abs(comparable - other.comparable) < 0.05

    /** Same mode, unit and base weight, with a different entered value. */
    fun withValue(newValue: Double) = copy(value = newValue, totalKg = Loads.totalKg(mode, newValue, unit, baseKg))

    companion object {
        fun kg(kg: Double) = Load(LoadMode.WEIGHT, kg, WeightUnit.KG, kg)

        fun of(mode: LoadMode, value: Double, unit: WeightUnit, baseKg: Double) =
            Load(mode, value, unit, Loads.totalKg(mode, value, unit, baseKg))
    }
}
