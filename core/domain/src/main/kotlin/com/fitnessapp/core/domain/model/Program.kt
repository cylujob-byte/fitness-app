package com.fitnessapp.core.domain.model

/**
 * A split (e.g. 胸+三頭 / 背+二頭 / 肩 / 腿). Each day is a pool of exercises the user can pick
 * from on the day; shared pools (e.g. 核心) are offered on every day.
 */
data class Program(
    val id: String,
    val name: String,
    val isActive: Boolean,
    val days: List<ProgramDay>,
) {
    val trainingDays: List<ProgramDay> get() = days.filterNot { it.isShared }
    val sharedPools: List<ProgramDay> get() = days.filter { it.isShared }
}

data class ProgramDay(
    val id: String,
    val programId: String,
    val orderIndex: Int,
    val name: String,
    /** A shared pool is not a training day itself; its exercises are offered on every day. */
    val isShared: Boolean,
    val exercises: List<PoolExercise>,
)

data class PoolExercise(
    val id: String,
    val dayId: String,
    val exercise: Exercise,
    val orderIndex: Int,
)

data class ProgramTemplate(
    val id: String,
    val name: String,
    val description: String,
    val days: List<Day>,
) {
    data class Day(val name: String, val exerciseIds: List<String>, val isShared: Boolean = false)
}
