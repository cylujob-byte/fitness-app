package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Exercise
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutReviewTest {

    private val bench = Exercise("bench", "臥推", MuscleGroup.CHEST, Equipment.BARBELL, false)
    private fun kg(w: Double, r: Int) = ReviewSet(Load.kg(w), r, null)
    private fun lv(level: Double, r: Int) = ReviewSet(Load(LoadMode.LEVEL, level, totalKg = 0.0), r, null)

    @Test
    fun bestIsHighestE1rm() {
        assertEquals(kg(80.0, 8), WorkoutReview.best(listOf(kg(85.0, 3), kg(80.0, 8), kg(60.0, 10))))
    }

    @Test
    fun bodyweightSetsFallBackToMostReps() {
        assertEquals(kg(0.0, 15), WorkoutReview.best(listOf(kg(0.0, 12), kg(0.0, 15))))
    }

    @Test
    fun e1rmChangeAndTrend() {
        val review = ExerciseReview(bench, best = kg(80.0, 8), previous = kg(77.5, 8))
        assertEquals(epley(80.0, 8) - epley(77.5, 8), review.e1rmChange!!, 0.001)
        assertEquals(1, review.trend)
    }

    @Test
    fun levelsCompareWithoutE1rm() {
        val review = ExerciseReview(bench, best = lv(9.0, 5), previous = lv(8.0, 12))
        assertNull(review.e1rmChange)
        assertEquals(1, review.trend)
    }

    @Test
    fun newExerciseHasNoPrevious() {
        assertTrue(ExerciseReview(bench, best = kg(80.0, 8), previous = null).isNew)
    }

    private fun epley(w: Double, r: Int) = E1rm.epley(w, r)
}
