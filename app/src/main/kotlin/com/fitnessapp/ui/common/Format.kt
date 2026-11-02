package com.fitnessapp.ui.common

import com.fitnessapp.core.domain.model.Equipment
import com.fitnessapp.core.domain.model.MuscleGroup
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val MuscleGroup.label: String
    get() = when (this) {
        MuscleGroup.CHEST -> "胸"
        MuscleGroup.BACK -> "背"
        MuscleGroup.QUADS -> "股四頭"
        MuscleGroup.HAMSTRINGS -> "腿後"
        MuscleGroup.GLUTES -> "臀"
        MuscleGroup.SHOULDERS -> "肩"
        MuscleGroup.BICEPS -> "二頭"
        MuscleGroup.TRICEPS -> "三頭"
        MuscleGroup.CORE -> "核心"
        MuscleGroup.CALVES -> "小腿"
    }

val Equipment.label: String
    get() = when (this) {
        Equipment.BARBELL -> "槓鈴"
        Equipment.DUMBBELL -> "啞鈴"
        Equipment.MACHINE -> "機械"
        Equipment.CABLE -> "滑輪"
        Equipment.BODYWEIGHT -> "自體重"
        Equipment.OTHER -> "其他"
    }

/** 100.0 -> "100", 102.5 -> "102.5" */
fun formatWeight(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toLong().toString() else "%.2f".format(Locale.US, kg).trimEnd('0').trimEnd('.')

fun formatRpe(rpe: Double): String = formatWeight(rpe)

/** A training volume with thousands separators: 4250.0 -> "4,250", 1312.5 -> "1,312.5" */
fun formatVolume(kg: Double): String = DecimalFormat("#,##0.#", DecimalFormatSymbols(Locale.US)).format(kg)

private val dateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 (E) HH:mm", Locale.TAIWAN)
private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.TAIWAN)

fun formatDateTime(epochMillis: Long): String =
    dateTimeFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

fun formatTime(epochMillis: Long): String =
    timeFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

/** 75 -> "1:15", 3725 -> "1:02:05" */
fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** "今天" / "昨天" / "3 天前" relative to now, by calendar day. */
fun formatDaysAgo(epochMillis: Long, now: Long = System.currentTimeMillis()): String {
    val zone = ZoneId.systemDefault()
    val days = ChronoUnit.DAYS.between(
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate(),
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
    )
    return when {
        days <= 0 -> "今天"
        days == 1L -> "昨天"
        else -> "$days 天前"
    }
}

private val shortDateFormatter = DateTimeFormatter.ofPattern("M/d", Locale.TAIWAN)

/** "10/8" */
fun formatShortDate(epochMillis: Long): String =
    shortDateFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

private val dateFormatter = DateTimeFormatter.ofPattern("M月d日 (E)", Locale.TAIWAN)
/** "10月21日 (週三)" */
fun formatDate(date: LocalDate): String = dateFormatter.format(date)

