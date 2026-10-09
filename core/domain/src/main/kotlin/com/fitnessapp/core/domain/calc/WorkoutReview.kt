package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode

/** A working set considered for the review. */
data class ReviewSet(val load: Load, val reps: Int, val rpe: Double?) {
    /** See [ExerciseProgress.prScore]. */
    val score: Double get() = ExerciseProgress.prScore(load, reps, rpe)

    /** Null for level equipment and bodyweight sets, which have no weight to estimate from. */
    val e1rm: Double? get() = if (load.mode == LoadMode.LEVEL || load.totalKg <= 0.0) null else score
}

data class ExerciseReview(
    val exercise: Exercise,
    /** Null when only warm-ups were logged. */
    val best: ReviewSet?,
    /** The best set the last time; null when this exercise is new. */
    val previous: ReviewSet?,
) {
    val isNew: Boolean get() = previous == null

    /** e1RM change in kg, when both sets have one. */
    val e1rmChange: Double? get() = best?.e1rm?.let { now -> previous?.e1rm?.let { now - it } }

    /** 1 better, -1 worse, 0 the same or not comparable. */
    val trend: Int
        get() {
            val now = best ?: return 0
            val before = previous ?: return 0
            if ((now.e1rm == null) != (before.e1rm == null)) return 0
            val diff = now.score - before.score
            return when {
                diff > 0.05 -> 1
                diff < -0.05 -> -1
                else -> 0
            }
        }
}

data class WorkoutReview(
    val exercises: List<ExerciseReview>,
    /** Done in the session compared against but not in this one. */
    val skipped: List<Exercise>,
) {
    companion object {
        /** The highest-scoring set, or null when none of them can score. */
        fun best(sets: List<ReviewSet>): ReviewSet? =
            sets.filter { it.score > 0 }.maxByOrNull { it.score } ?: sets.maxByOrNull { it.reps }
    }
}
