package com.fitnessapp.core.data.seed

import com.fitnessapp.core.domain.model.ProgramTemplate
import com.fitnessapp.core.domain.model.ProgramTemplate.Day

// Exercise IDs refer to the built-in library in DefaultExercises.kt.

private val chest = listOf(
    "builtin-bench-press", "builtin-incline-bench-press", "builtin-db-bench-press", "builtin-incline-db-press",
    "builtin-machine-chest-press", "builtin-pec-deck", "builtin-db-fly", "builtin-cable-crossover",
    "builtin-dip", "builtin-push-up",
)
private val triceps = listOf(
    "builtin-triceps-pushdown", "builtin-single-arm-pushdown", "builtin-overhead-triceps-ext",
    "builtin-skull-crusher", "builtin-close-grip-bench", "builtin-db-kickback",
)
private val back = listOf(
    "builtin-deadlift", "builtin-pull-up", "builtin-assisted-pull-up", "builtin-lat-pulldown",
    "builtin-barbell-row", "builtin-t-bar-row", "builtin-seated-cable-row", "builtin-machine-row",
    "builtin-db-row", "builtin-straight-arm-pulldown",
)
private val biceps = listOf(
    "builtin-barbell-curl", "builtin-db-curl", "builtin-hammer-curl", "builtin-preacher-curl",
    "builtin-cable-curl", "builtin-incline-db-curl",
)
private val shoulders = listOf(
    "builtin-overhead-press", "builtin-db-shoulder-press", "builtin-machine-shoulder-press", "builtin-arnold-press",
    "builtin-lateral-raise", "builtin-cable-lateral-raise", "builtin-front-raise", "builtin-rear-delt-fly",
    "builtin-face-pull", "builtin-upright-row", "builtin-shrug",
)
private val legs = listOf(
    "builtin-back-squat", "builtin-front-squat", "builtin-smith-squat", "builtin-hack-squat", "builtin-leg-press",
    "builtin-bulgarian-split-squat", "builtin-walking-lunge", "builtin-romanian-deadlift", "builtin-leg-curl",
    "builtin-seated-leg-curl", "builtin-leg-extension", "builtin-hip-thrust", "builtin-hip-abduction",
    "builtin-standing-calf-raise", "builtin-seated-calf-raise",
)
private val core = listOf(
    "builtin-hanging-leg-raise", "builtin-cable-crunch", "builtin-ab-wheel", "builtin-russian-twist",
    "builtin-lying-leg-raise", "builtin-crunch", "builtin-ab-crunch-machine",
)

internal val programTemplates = listOf(
    ProgramTemplate(
        id = "tpl-four-way-split",
        name = "四分化",
        description = "胸+三頭／背+二頭／肩／腿，另有共用的核心動作池。每個訓練日列出所有可做的動作，當天再挑選排序。",
        days = listOf(
            Day("胸+三頭", chest + triceps),
            Day("背+二頭", back + biceps),
            Day("肩", shoulders),
            Day("腿", legs),
            Day("核心", core, isShared = true),
        ),
    ),
    ProgramTemplate(
        id = "tpl-push-pull-legs",
        name = "推拉腿",
        description = "推（胸、肩、三頭）／拉（背、二頭、後三角）／腿，另有共用的核心動作池。",
        days = listOf(
            Day("推", chest + shoulders.filterNot { it in setOf("builtin-rear-delt-fly", "builtin-face-pull", "builtin-shrug") } + triceps),
            Day("拉", back + biceps + listOf("builtin-rear-delt-fly", "builtin-face-pull", "builtin-shrug")),
            Day("腿", legs),
            Day("核心", core, isShared = true),
        ),
    ),
)
