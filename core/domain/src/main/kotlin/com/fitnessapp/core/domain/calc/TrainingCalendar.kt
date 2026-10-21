package com.fitnessapp.core.domain.calc

import com.fitnessapp.core.domain.model.SessionSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object TrainingCalendar {

    /** Minutes trained on each day, finished workouts only, by the day each one started in [zoneId]. */
    fun minutesByDay(summaries: List<SessionSummary>, zoneId: ZoneId): Map<LocalDate, Int> {
        return summaries
            .filter { it.endedAt != null }
            .groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zoneId).toLocalDate() }
            .mapValues { (_, sessions) -> (sessions.sumOf { it.activeMillis ?: 0L } / 60_000L).toInt() }
    }

    /** 0 = no training, 1–4 = darker as the day gets longer. */
    fun heatLevel(minutes: Int): Int = when {
        minutes <= 0 -> 0
        minutes < 30 -> 1
        minutes < 60 -> 2
        minutes < 90 -> 3
        else -> 4
    }
}