package com.fitnessapp.core.data.seed

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Equipment.BARBELL
import com.fitnessapp.core.domain.model.Equipment.BODYWEIGHT
import com.fitnessapp.core.domain.model.Equipment.CABLE
import com.fitnessapp.core.domain.model.Equipment.DUMBBELL
import com.fitnessapp.core.domain.model.Equipment.MACHINE
import com.fitnessapp.core.domain.model.Equipment.OTHER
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

    // Added with the exercise-pool programs (v3): more machine/cable options for flexible days.
    SeedExercise("builtin-machine-chest-press", "機械胸推", CHEST, MACHINE),
    SeedExercise("builtin-pec-deck", "蝴蝶機夾胸", CHEST, MACHINE),
    SeedExercise("builtin-incline-bench-press", "上斜槓鈴臥推", CHEST, BARBELL),
    SeedExercise("builtin-db-bench-press", "啞鈴臥推", CHEST, DUMBBELL),
    SeedExercise("builtin-push-up", "伏地挺身", CHEST, BODYWEIGHT),
    SeedExercise("builtin-t-bar-row", "T 槓划船", BACK, BARBELL),
    SeedExercise("builtin-machine-row", "機械划船", BACK, MACHINE),
    SeedExercise("builtin-straight-arm-pulldown", "直臂下拉", BACK, CABLE),
    SeedExercise("builtin-assisted-pull-up", "輔助引體向上", BACK, MACHINE),
    SeedExercise("builtin-machine-shoulder-press", "機械肩推", SHOULDERS, MACHINE),
    SeedExercise("builtin-arnold-press", "阿諾肩推", SHOULDERS, DUMBBELL),
    SeedExercise("builtin-cable-lateral-raise", "繩索側平舉", SHOULDERS, CABLE),
    SeedExercise("builtin-front-raise", "前平舉", SHOULDERS, DUMBBELL),
    SeedExercise("builtin-upright-row", "直立划船", SHOULDERS, BARBELL),
    SeedExercise("builtin-shrug", "聳肩", SHOULDERS, DUMBBELL),
    SeedExercise("builtin-preacher-curl", "牧師椅彎舉", BICEPS, MACHINE),
    SeedExercise("builtin-cable-curl", "繩索彎舉", BICEPS, CABLE),
    SeedExercise("builtin-incline-db-curl", "上斜啞鈴彎舉", BICEPS, DUMBBELL),
    SeedExercise("builtin-skull-crusher", "仰臥三頭伸展", TRICEPS, BARBELL),
    SeedExercise("builtin-single-arm-pushdown", "單手繩索下壓", TRICEPS, CABLE),
    SeedExercise("builtin-db-kickback", "啞鈴後踢", TRICEPS, DUMBBELL),
    SeedExercise("builtin-smith-squat", "史密斯深蹲", QUADS, MACHINE),
    SeedExercise("builtin-hack-squat", "哈克深蹲", QUADS, MACHINE),
    SeedExercise("builtin-walking-lunge", "行走弓步", QUADS, DUMBBELL),
    SeedExercise("builtin-seated-leg-curl", "坐姿腿彎舉", HAMSTRINGS, MACHINE),
    SeedExercise("builtin-hip-abduction", "髖外展機", GLUTES, MACHINE),
    SeedExercise("builtin-seated-calf-raise", "坐姿提踵", CALVES, MACHINE),
    SeedExercise("builtin-ab-wheel", "健腹輪", CORE, OTHER),
    SeedExercise("builtin-russian-twist", "俄羅斯轉體", CORE, BODYWEIGHT),
    SeedExercise("builtin-lying-leg-raise", "仰臥抬腿", CORE, BODYWEIGHT),
    SeedExercise("builtin-crunch", "捲腹", CORE, BODYWEIGHT),
    SeedExercise("builtin-ab-crunch-machine", "腹部捲曲機", CORE, MACHINE),
)
