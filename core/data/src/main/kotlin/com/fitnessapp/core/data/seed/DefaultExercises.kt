package com.fitnessapp.core.data.seed

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Equipment.BARBELL
import com.fitnessapp.core.domain.model.Equipment.BODYWEIGHT
import com.fitnessapp.core.domain.model.Equipment.CABLE
import com.fitnessapp.core.domain.model.Equipment.DUMBBELL
import com.fitnessapp.core.domain.model.Equipment.MACHINE
import com.fitnessapp.core.domain.model.MuscleGroup
import com.fitnessapp.core.domain.model.MuscleGroup.BACK
import com.fitnessapp.core.domain.model.MuscleGroup.BICEPS
import com.fitnessapp.core.domain.model.MuscleGroup.CALVES
import com.fitnessapp.core.domain.model.MuscleGroup.CHEST
import com.fitnessapp.core.domain.model.MuscleGroup.CORE
import com.fitnessapp.core.domain.model.MuscleGroup.GLUTES
import com.fitnessapp.core.domain.model.MuscleGroup.HAMSTRINGS
import com.fitnessapp.core.domain.model.MuscleGroup.QUADS
import com.fitnessapp.core.domain.model.MuscleGroup.SHOULDERS
import com.fitnessapp.core.domain.model.MuscleGroup.TRICEPS

internal data class SeedExercise(
    val id: String,
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: Equipment,
)

/** Built-in library. IDs are stable so the same exercise matches across reinstalls and sync. */
internal val defaultExercises = listOf(
    SeedExercise("builtin-back-squat", "槓鈴深蹲", QUADS, BARBELL),
    SeedExercise("builtin-front-squat", "前蹲舉", QUADS, BARBELL),
    SeedExercise("builtin-leg-press", "腿推舉", QUADS, MACHINE),
    SeedExercise("builtin-leg-extension", "腿伸屈", QUADS, MACHINE),
    SeedExercise("builtin-bulgarian-split-squat", "保加利亞分腿蹲", QUADS, DUMBBELL),
    SeedExercise("builtin-deadlift", "傳統硬舉", HAMSTRINGS, BARBELL),
    SeedExercise("builtin-romanian-deadlift", "羅馬尼亞硬舉", HAMSTRINGS, BARBELL),
    SeedExercise("builtin-leg-curl", "腿彎舉", HAMSTRINGS, MACHINE),
    SeedExercise("builtin-hip-thrust", "臀推", GLUTES, BARBELL),
    SeedExercise("builtin-bench-press", "槓鈴臥推", CHEST, BARBELL),
    SeedExercise("builtin-incline-db-press", "上斜啞鈴臥推", CHEST, DUMBBELL),
    SeedExercise("builtin-db-fly", "啞鈴飛鳥", CHEST, DUMBBELL),
    SeedExercise("builtin-cable-crossover", "繩索夾胸", CHEST, CABLE),
    SeedExercise("builtin-dip", "雙槓撐體", CHEST, BODYWEIGHT),
    SeedExercise("builtin-pull-up", "引體向上", BACK, BODYWEIGHT),
    SeedExercise("builtin-lat-pulldown", "滑輪下拉", BACK, CABLE),
    SeedExercise("builtin-barbell-row", "槓鈴划船", BACK, BARBELL),
    SeedExercise("builtin-seated-cable-row", "坐姿划船", BACK, CABLE),
    SeedExercise("builtin-db-row", "單臂啞鈴划船", BACK, DUMBBELL),
    SeedExercise("builtin-overhead-press", "站姿肩推", SHOULDERS, BARBELL),
    SeedExercise("builtin-db-shoulder-press", "啞鈴肩推", SHOULDERS, DUMBBELL),
    SeedExercise("builtin-lateral-raise", "側平舉", SHOULDERS, DUMBBELL),
    SeedExercise("builtin-rear-delt-fly", "反向飛鳥", SHOULDERS, MACHINE),
    SeedExercise("builtin-face-pull", "臉拉", SHOULDERS, CABLE),
    SeedExercise("builtin-barbell-curl", "槓鈴彎舉", BICEPS, BARBELL),
    SeedExercise("builtin-db-curl", "啞鈴彎舉", BICEPS, DUMBBELL),
    SeedExercise("builtin-hammer-curl", "錘式彎舉", BICEPS, DUMBBELL),
    SeedExercise("builtin-triceps-pushdown", "三頭下壓", TRICEPS, CABLE),
    SeedExercise("builtin-overhead-triceps-ext", "過頭三頭伸展", TRICEPS, CABLE),
    SeedExercise("builtin-close-grip-bench", "窄握臥推", TRICEPS, BARBELL),
    SeedExercise("builtin-hanging-leg-raise", "懸垂舉腿", CORE, BODYWEIGHT),
    SeedExercise("builtin-cable-crunch", "滑輪捲腹", CORE, CABLE),
    SeedExercise("builtin-standing-calf-raise", "站姿提踵", CALVES, MACHINE),
)
