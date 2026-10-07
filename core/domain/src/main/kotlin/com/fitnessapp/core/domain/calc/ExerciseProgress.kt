package com.fitnessapp.core.domain.calc

/** One logged set together with when its session started, used for history and PRs. */
data class HistorySet(
    val sessionId: String,
    val sessionStartedAt: Long,
    val weightKg: Double,
    val reps: Int,
    val rpe: Double?,
)

data class SessionBest(
    val sessionId: String,
    val startedAt: Long,
    val bestE1rm: Double,
    val topWeightKg: Double,
    val volumeKg: Double,
    val sets: List<HistorySet>,
)

data class PersonalRecords(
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
        fun from(sets: List<HistorySet>): ExerciseProgress {
            val sessions = sets
                .groupBy { it.sessionId }
                .map { (id, list) ->
                    SessionBest(
                        sessionId = id,
                        startedAt = list.first().sessionStartedAt,
                        bestE1rm = list.maxOf { it.e1rm() },
                        topWeightKg = list.maxOf { it.weightKg },
                        volumeKg = list.sumOf { it.weightKg * it.reps },
                        sets = list,
                    )
                }
                .sortedBy { it.startedAt }

            return ExerciseProgress(
                sessions = sessions,
                records = PersonalRecords(
                    bestE1rm = sets.maxByOrNull { it.e1rm() },
                    heaviest = sets.maxWithOrNull(compareBy<HistorySet> { it.weightKg }.thenBy { it.reps }),
                    bestVolumeSession = sessions.maxByOrNull { it.volumeKg },
                ),
            )
        }

        /** Highest e1RM among [sets] (0 when there are none or all are bodyweight-only). */
        fun bestE1rm(sets: List<HistorySet>): Double = sets.maxOfOrNull { it.e1rm() } ?: 0.0
    }
}

fun HistorySet.e1rm(): Double = if (weightKg <= 0.0) 0.0 else E1rm.estimate(weightKg, reps, rpe)
