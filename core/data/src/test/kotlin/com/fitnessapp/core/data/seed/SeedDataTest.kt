package com.fitnessapp.core.data.seed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedDataTest {

    @Test
    fun builtInIdsAreUnique() {
        val ids = defaultExercises.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun templatesOnlyReferenceBuiltInExercises() {
        val known = defaultExercises.map { it.id }.toSet()
        programTemplates.forEach { template ->
            template.days.forEach { day ->
                val unknown = day.exerciseIds.filterNot { it in known }
                assertTrue("${template.name} / ${day.name}: $unknown", unknown.isEmpty())
            }
        }
    }

    @Test
    fun everyTemplateHasTrainingDaysAndASharedCorePool() {
        programTemplates.forEach { template ->
            assertTrue(template.days.any { !it.isShared })
            assertEquals(1, template.days.count { it.isShared })
        }
    }
}
