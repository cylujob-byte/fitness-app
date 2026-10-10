package com.fitnessapp.core.domain.calc

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeekSession(
    val startedAt: Long,
    /** The program day name; null for a free-form workout. */
    val title: String?,
    val minutes: Int,
    val note: String,
)

data class WeekExercise(
    /** The week's best set against the best set of the last session before this week. */
    val review: ExerciseReview,
    /** Beats every session before this week. */
    val isRecord: Boolean,
)

/** Everything the weekly review shows, computed by the app; the AI only puts it into words. */
data class WeeklyStats(
    /** A Monday. */
    val weekStart: LocalDate,
    /** Finished workouts, oldest first. */
    val sessions: List<WeekSession>,
    val previousSessionCount: Int,
    /** Working sets only. */
    val volumeKg: Double,
    val previousVolumeKg: Double,
    val exercises: List<WeekExercise>,
    /** Training days of the active program with no workout this week. */
    val missedDays: List<String>,
    val bodyWeightKg: Double?,
    /** Against the latest weight before this week. */
    val bodyWeightChangeKg: Double?,
    val avgSleepMinutes: Int?,
    /** Average over the two weeks before this one. */
    val usualSleepMinutes: Int?,
    /** Readiness at the start of each workout, where there was a baseline to judge it. */
    val readiness: Map<ReadinessLevel, Int>,
) {
    val weekEnd: LocalDate get() = weekStart.plusDays(6)
    val totalMinutes: Int get() = sessions.sumOf { it.minutes }

    /** Null when there's no previous week to compare with. */
    val volumeChangePercent: Int?
        get() = if (previousVolumeKg <= 0.0) null else Math.round((volumeKg - previousVolumeKg) / previousVolumeKg * 100).toInt()

    /** Null unless both this week and the usual amount are known. */
    val sleepChangeMinutes: Int?
        get() = avgSleepMinutes?.let { now -> usualSleepMinutes?.let { now - it } }

    companion object {
        fun weekStartOf(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }
}

/** The review's wording, from the AI or from the built-in template. */
data class ReviewText(val summary: String, val suggestions: List<String>) {
    companion object {
        private val SUGGESTION_PREFIX = Regex("""^\s*(?:\d+[.、)）]|[-•*])\s*""")
        private val LABEL = Regex("""^[^：:]{0,8}(總結|建議)[^：:]{0,4}[：:]\s*""")

        /**
         * Reads a reply shaped like "總結：…" followed by "建議：" and a numbered list. Small models
         * drift from that, so markdown is stripped, anything before 總結 is dropped, and a reply
         * without the labels becomes a summary with no suggestions.
         */
        fun parse(raw: String): ReviewText {
            val lines = raw.replace("*", "").replace("#", "").lines().map { it.trim() }.filter { it.isNotEmpty() }
            val summaryAt = lines.indexOfFirst { "總結" in it.take(12) }
            val suggestionsAt = lines.indexOfFirst { "建議" in it.take(12) && SUGGESTION_PREFIX.find(it) == null }
            if (suggestionsAt < 0) {
                val body = if (summaryAt >= 0) lines.drop(summaryAt) else lines
                return ReviewText(body.joinToString("\n") { it.replace(LABEL, "") }.trim(), emptyList())
            }
            val summary = lines.subList(summaryAt.takeIf { it in 0 until suggestionsAt } ?: 0, suggestionsAt)
                .joinToString("\n") { it.replace(LABEL, "") }.trim()
            val suggestions = (listOf(lines[suggestionsAt].replace(LABEL, "")) + lines.drop(suggestionsAt + 1))
                .map { it.replace(SUGGESTION_PREFIX, "").trim() }
                .filter { it.isNotEmpty() }
            return ReviewText(summary, suggestions)
        }
    }
}
