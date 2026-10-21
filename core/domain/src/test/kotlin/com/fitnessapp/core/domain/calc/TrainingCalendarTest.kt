package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.SessionSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class TrainingCalendarTest {

    @Test
    fun trainingMinutesTurnToHeatLevel() {
        assertEquals(0, TrainingCalendar.heatLevel(0))
        assertEquals(1, TrainingCalendar.heatLevel(1))
        assertEquals(1, TrainingCalendar.heatLevel(29))
        assertEquals(2, TrainingCalendar.heatLevel(30))
        assertEquals(2, TrainingCalendar.heatLevel(59))
        assertEquals(3, TrainingCalendar.heatLevel(60))
        assertEquals(3, TrainingCalendar.heatLevel(89))
        assertEquals(4, TrainingCalendar.heatLevel(90))
    }

    private val taipei = ZoneId.of("Asia/Taipei")

    /** Epoch millis of a Taipei wall-clock time, e.g. at("2026-10-21T07:00"). */
    private fun at(dateTime: String): Long =
        LocalDateTime.parse(dateTime).atZone(taipei).toInstant().toEpochMilli()

    private fun millis(minutes: Int, seconds: Int): Long = (minutes * 60 + seconds) * 1_000L

    private fun session(startedAt: Long, activeMillis: Long, finished: Boolean = true) =
        SessionSummary(
            id = startedAt.toString(),
            title = null,
            startedAt = startedAt,
            endedAt = if (finished) startedAt + activeMillis else null,
            exerciseCount = 0,
            setCount = 0,
            volumeKg = 0.0,
        )

    @Test
    fun totalTrainingTimeFirstInSameDay() {
        val summaries = listOf(
            session(at("2026-10-21T07:00"), millis(29, 30)),
            session(at("2026-10-21T09:00"), millis(29, 30)),
            )

        assertEquals(59, TrainingCalendar.minutesByDay(summaries, taipei)[LocalDate.of(2026, 10, 21)])
    }

    @Test
    fun excludeNotFinishedTraining() {
        val summaries = listOf(
            session(at("2026-10-21T07:00"), millis(29, 30)),
            session(at("2026-10-21T09:00"), millis(29, 30), finished = false),
        )

        assertEquals(29, TrainingCalendar.minutesByDay(summaries, taipei)[LocalDate.of(2026, 10, 21)])
    }

    @Test
    fun crossMidnightTrainingCountAsStartDate() {
        val summaries = listOf(
            session(at("2026-10-21T23:30"), millis(70, 0)),
        )

        assertEquals(70, TrainingCalendar.minutesByDay(summaries, taipei)[LocalDate.of(2026, 10, 21)])
        assertNull(TrainingCalendar.minutesByDay(summaries, taipei)[LocalDate.of(2026, 10, 22)])
    }

    @Test
    fun lessThanOneMinutesTrainingCountAsZero() {
        val summaries = listOf(
            session(at("2026-10-21T07:00"), millis(0, 40)),
        )

        assertEquals(0, TrainingCalendar.minutesByDay(summaries, taipei)[LocalDate.of(2026, 10, 21)])
    }

    @Test
    fun changeDateWhenTimeZoneHasChanged() {
        val london = ZoneId.of("Europe/London")
        val summaries = listOf(
            session(at("2026-10-21T06:00"), millis(30, 0)),
        )

        assertEquals(30, TrainingCalendar.minutesByDay(summaries, taipei)[LocalDate.of(2026, 10, 21)])
        assertEquals(30, TrainingCalendar.minutesByDay(summaries, london)[LocalDate.of(2026, 10, 20)])
    }
}