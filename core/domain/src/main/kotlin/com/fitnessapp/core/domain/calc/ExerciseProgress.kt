package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode

/** One logged set together with when its session started, used for history and PRs. */
data class HistorySet(
    val sessionId: String,
    val sessionStartedAt: Long,
    val setupId: String,
    val load: Load,
    val reps: Int,
    val rpe: Double?,
) {
    val weightKg: Double get() = load.totalKg
}

data class SessionBest(
    val sessionId: String,
    val startedAt: Long,
    val bestE1rm: Double,
    val topLoad: Load,
    val volumeKg: Double,
    val sets: List<HistorySet>,
)

data class PersonalRecords(
    /** Null for level equipment, which has no weight to estimate from. */
    val bestE1rm: HistorySet?,
    val heaviest: HistorySet?,
    val bestVolumeSession: SessionBest?,
)

data class ExerciseProgress(
    /** Oldest first. */
    val sessions: List<SessionBest>,
    val records: PersonalRecords,
) {
    companion object {
        /** [sets] should all be from one equipment setup. */
        fun from(sets: List<HistorySet>): ExerciseProgress {
            val sessions = sets
                .groupBy { it.sessionId }
                .map { (id, list) ->
                    SessionBest(
                        sessionId = id,
                        startedAt = list.first().sessionStartedAt,
                        bestE1rm = list.maxOf { it.e1rm() },
                        topLoad = list.maxBy { it.load.comparable }.load,
                        volumeKg = list.sumOf { it.weightKg * it.reps },
                        sets = list,
                    )
                }
                .sortedBy { it.startedAt }

            return ExerciseProgress(
                sessions = sessions,
                records = PersonalRecords(
                    bestE1rm = sets.filter { it.e1rm() > 0 }.maxByOrNull { it.e1rm() },
                    heaviest = sets.maxWithOrNull(compareBy<HistorySet> { it.load.comparable }.thenBy { it.reps }),
                    bestVolumeSession = sessions.filter { it.volumeKg > 0 }.maxByOrNull { it.volumeKg },
                ),
            )
        }

        /**
         * What a PR beats: e1RM for weighted sets; for level equipment the level, then reps
         * (Lv9×5 beats Lv8×12). 0 for sets that can't set a record.
         */
        fun prScore(load: Load, reps: Int, rpe: Double?): Double = when {
            load.mode == LoadMode.LEVEL -> if (load.value > 0) load.value * 1000 + reps else 0.0
            load.totalKg <= 0.0 -> 0.0
            else -> E1rm.estimate(load.totalKg, reps, rpe)
        }

        /** Highest [prScore] among [sets], 0 when there are none. */
        fun bestScore(sets: List<HistorySet>): Double = sets.maxOfOrNull { prScore(it.load, it.reps, it.rpe) } ?: 0.0
    }
}

fun HistorySet.e1rm(): Double =
    if (load.mode == LoadMode.LEVEL || weightKg <= 0.0) 0.0 else E1rm.estimate(weightKg, reps, rpe)
