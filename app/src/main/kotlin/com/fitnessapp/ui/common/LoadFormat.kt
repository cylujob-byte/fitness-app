package com.fitnessapp.ui.common

import com.fitnessapp.core.domain.calc.Loads
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.WeightUnit
import kotlin.math.roundToLong

val WeightUnit.label: String
    get() = when (this) {
        WeightUnit.KG -> "kg"
        WeightUnit.LB -> "lb"
    }

val WeightUnit.other: WeightUnit get() = if (this == WeightUnit.KG) WeightUnit.LB else WeightUnit.KG

val LoadMode.label: String
    get() = when (this) {
        LoadMode.WEIGHT -> "重量"
        LoadMode.PLATES -> "槓片（單邊）"
        LoadMode.LEVEL -> "等第"
    }

/** Total weight in the load's own unit. */
private fun Load.total(): Double = Loads.fromKg(totalKg, unit)

/**
 * Compact, for set tables and "上次" lines: "100" (kg is implied), "45lb",
 * "100(每邊40)", "Lv8".
 */
fun formatLoadShort(load: Load): String {
    val suffix = if (load.unit == WeightUnit.LB) "lb" else ""
    return when (load.mode) {
        LoadMode.WEIGHT -> formatWeight(load.value) + suffix
        LoadMode.PLATES -> formatWeight(roundTo(load.total(), 0.25)) + suffix + "(每邊${formatWeight(load.value)})"
        LoadMode.LEVEL -> "Lv${formatWeight(load.value)}"
    }
}

/** With units, for sentences: "102.5 kg", "50 lb", "每邊 41.25 kg（共 102.5 kg）", "Lv 9". */
fun formatLoad(load: Load): String = when (load.mode) {
    LoadMode.WEIGHT -> "${formatWeight(load.value)} ${load.unit.label}"
    LoadMode.PLATES ->
        "每邊 ${formatWeight(load.value)} ${load.unit.label}（共 ${formatWeight(roundTo(load.total(), 0.25))} ${load.unit.label}）"
    LoadMode.LEVEL -> "Lv ${formatWeight(load.value)}"
}

/** "槓片 · 空槓 20 kg", "等第 · 最高 Lv12", "重量". */
val EquipmentSetup.summary: String
    get() = when (mode) {
        LoadMode.WEIGHT -> "重量"
        LoadMode.PLATES -> "槓片 · 空槓 ${formatWeight(baseWeight)} ${baseUnit.label}"
        LoadMode.LEVEL -> "等第" + (maxLevel?.let { " · 最高 Lv$it" } ?: "")
    }

fun roundTo(value: Double, step: Double): Double = (value / step).roundToLong() * step

/**
 * What to put in the input field for [load] on [setup] in [unit]: converts between units
 * and between a total and plates per side (older sets were entered as totals). Null when
 * the two can't be compared, e.g. a level on weighted equipment.
 */
fun inputValueFor(load: Load, setup: EquipmentSetup, unit: WeightUnit): Double? {
    if ((load.mode == LoadMode.LEVEL) != (setup.mode == LoadMode.LEVEL)) return null
    return when (setup.mode) {
        LoadMode.LEVEL -> load.value
        LoadMode.WEIGHT ->
            if (load.mode == LoadMode.WEIGHT && load.unit == unit) load.value
            else roundTo(Loads.fromKg(load.totalKg, unit), 0.5)
        LoadMode.PLATES ->
            if (load.mode == LoadMode.PLATES && load.unit == unit) load.value
            else roundTo(Loads.fromKg((load.totalKg - setup.baseKg).coerceAtLeast(0.0) / 2, unit), 0.25)
    }
}

/** The unit a new set starts in: the [reference] set's, otherwise the setup's base unit. */
fun startUnitFor(reference: Load?, setup: EquipmentSetup): WeightUnit =
    reference?.takeIf { it.mode != LoadMode.LEVEL }?.unit ?: setup.baseUnit
