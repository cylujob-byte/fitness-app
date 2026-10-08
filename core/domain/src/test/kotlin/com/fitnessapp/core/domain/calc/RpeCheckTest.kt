package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoggedSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RpeCheckTest {

    private fun set(w: Double, r: Int, rpe: Double?) = LoggedSet("id", "se", 0, Load.kg(w), r, rpe, 0)

    private val lastTime = listOf(set(60.0, 5, 7.5), set(60.0, 5, 8.0), set(60.0, 5, 8.5))

    @Test
    fun alertsWhenSameWorkFeelsClearlyHarder() {
        val alert = RpeCheck.check(listOf(set(60.0, 5, 8.5)), lastTime, Equipment.BARBELL)
        assertEquals(RpeAlert(Load.kg(60.0), 5, 8.5, 7.5, Load.kg(57.5)), alert)
    }

    @Test
    fun noAlertForSmallDifference() {
        assertNull(RpeCheck.check(listOf(set(60.0, 5, 8.0)), lastTime, Equipment.BARBELL))
    }

    @Test
    fun onlyComparesSameWeightAndAtLeastAsManyReps() {
        assertNull(RpeCheck.check(listOf(set(62.5, 5, 9.5)), lastTime, Equipment.BARBELL))
        assertNull(RpeCheck.check(listOf(set(60.0, 6, 9.5)), lastTime, Equipment.BARBELL))
    }

    @Test
    fun noAlertWithoutRpe() {
        assertNull(RpeCheck.check(listOf(set(60.0, 5, null)), lastTime, Equipment.BARBELL))
        assertNull(RpeCheck.check(listOf(set(60.0, 5, 9.5)), lastTime.map { it.copy(rpe = null) }, Equipment.BARBELL))
    }

    @Test
    fun usesLatestSetOnly() {
        val sets = listOf(set(60.0, 5, 9.5), set(57.5, 5, 8.0))
        assertNull(RpeCheck.check(sets, lastTime, Equipment.BARBELL))
    }
}
