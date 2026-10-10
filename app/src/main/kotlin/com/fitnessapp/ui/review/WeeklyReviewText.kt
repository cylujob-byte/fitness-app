package com.fitnessapp.ui.review

import com.fitnessapp.core.domain.calc.ReadinessLevel
import com.fitnessapp.core.domain.calc.ReviewSet
import com.fitnessapp.core.domain.calc.ReviewText
import com.fitnessapp.core.domain.calc.WeekExercise
import com.fitnessapp.core.domain.calc.WeeklyStats
import com.fitnessapp.ui.common.formatLoadShort
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.roundTo
import com.fitnessapp.ui.readiness.label
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val dayFormatter = DateTimeFormatter.ofPattern("M/d", Locale.TAIWAN)
private val weekdayFormatter = DateTimeFormatter.ofPattern("E", Locale.TAIWAN)

fun formatWeekRange(weekStart: LocalDate): String =
    "${dayFormatter.format(weekStart)}–${dayFormatter.format(weekStart.plusDays(6))}"

/** "週三" */
fun formatWeekday(epochMillis: Long): String =
    weekdayFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

/** 205 -> "3 小時 25 分", 50 -> "50 分" */
fun formatMinutes(minutes: Int): String =
    if (minutes >= 60) "${minutes / 60} 小時 ${minutes % 60} 分" else "$minutes 分"

fun formatSet(set: ReviewSet): String = "${formatLoadShort(set.load)}×${set.reps}"

/** "+2.5" / "−2.5", rounded to 0.5; null when it rounds to nothing. */
fun formatSigned(value: Double, step: Double = 0.5): String? {
    val rounded = roundTo(value, step)
    return if (abs(rounded) < step) null else (if (rounded > 0) "+" else "−") + formatWeight(abs(rounded))
}

/** "比上次 +2.5 kg" / "持平" / "新紀錄" / "第一次做"; how an exercise moved against last time. */
fun WeekExercise.changeText(): String {
    val amount = review.e1rmChange?.let { formatSigned(it) }?.let { " $it kg" }.orEmpty()
    return when {
        review.isNew -> "第一次做"
        isRecord -> "新紀錄$amount"
        review.trend > 0 -> "比上次進步$amount"
        review.trend < 0 -> "比上次退步$amount"
        else -> "和上次持平"
    }
}

/**
 * What stands out about the week, picked by rules rather than left for the model to notice,
 * each with the plain suggestion the template falls back on.
 */
data class Highlight(val text: String, val suggestion: String? = null)

fun WeeklyStats.highlights(): List<Highlight> = buildList {
    if (missedDays.isNotEmpty()) {
        val days = missedDays.joinToString("、")
        add(Highlight("這週沒有練：$days", "下週補上 $days"))
    }
    if (sessions.size < previousSessionCount) {
        add(Highlight("訓練 ${sessions.size} 次，比上週少 ${previousSessionCount - sessions.size} 次"))
    }
    volumeChangePercent?.takeIf { abs(it) >= 10 }?.let {
        add(Highlight("總訓練量比上週${if (it > 0) "多" else "少"} ${abs(it)}%"))
    }
    exercises.filter { it.isRecord }.forEach { add(Highlight("${it.review.exercise.name} 創新紀錄")) }
    exercises.filter { it.review.trend < 0 }.forEach {
        add(Highlight("${it.review.exercise.name} ${it.changeText()}", "${it.review.exercise.name} 退步了，下週先用同樣重量把次數做回來"))
    }
    exercises.filter { !it.review.isNew && !it.isRecord && it.review.trend == 0 }.forEach {
        add(Highlight("${it.review.exercise.name} 和上次持平", "${it.review.exercise.name} 持平，下週試著多做 1 下或加一點重量"))
    }
    sleepChangeMinutes?.takeIf { it <= -30 }?.let {
        add(
            Highlight(
                "平均睡眠 ${formatMinutes(avgSleepMinutes!!)}，比平常少 ${formatMinutes(-it)}",
                "睡眠比平常少，下週先把睡眠補回來再考慮加重",
            ),
        )
    }
    readiness[ReadinessLevel.POOR]?.let { add(Highlight("有 $it 次訓練當天狀態偏差")) }
    bodyWeightChangeKg?.let { formatSigned(it, 0.1) }?.let { add(Highlight("體重比上週 $it kg")) }
}

/** The data handed to the model, with the format it must answer in. */
fun WeeklyStats.prompt(inProgress: Boolean): String = buildString {
    appendLine("你是重量訓練教練。根據下面這一週的資料，用繁體中文回覆。")
    appendLine("規則：")
    appendLine("- 只能使用資料裡的數字，不要自己編造。")
    appendLine("- 不要開場白，不要用 * 或 # 這類符號。")
    appendLine("- 「重點」的每一項都要在總結或建議裡提到。")
    appendLine("- 建議要具體，而且要對應原因；例如因為睡不好而退步，應該建議恢復，不是增加訓練量。")
    appendLine("- 一定要照這個格式：")
    appendLine("總結：（80 字以內的一段話）")
    appendLine("建議：")
    appendLine("1. （第一點）")
    appendLine("2. （第二點，總共 2 到 3 點）")
    appendLine()
    appendLine("【本週 ${formatWeekRange(weekStart)}${if (inProgress) "，還沒結束" else ""}】")
    appendLine("訓練 ${sessions.size} 次，共 ${formatMinutes(totalMinutes)}（上週 $previousSessionCount 次）")
    sessions.forEach { appendLine("- ${formatWeekday(it.startedAt)} ${it.title ?: "自由訓練"}") }
    appendLine(
        "總訓練量 ${formatWeight(roundTo(volumeKg, 1.0))} kg" +
            (volumeChangePercent?.let { "，比上週${if (it >= 0) "多" else "少"} ${abs(it)}%" } ?: ""),
    )
    appendLine()
    appendLine("【各動作最佳組】")
    exercises.forEach { e ->
        val best = e.review.best ?: return@forEach
        val e1rm = best.e1rm?.let { "，e1RM ${formatWeight(roundTo(it, 0.5))}" }.orEmpty()
        appendLine("- ${e.review.exercise.name} ${formatSet(best)}$e1rm，${e.changeText()}")
    }
    val body = buildList {
        bodyWeightKg?.let { kg ->
            add("體重 ${formatWeight(roundTo(kg, 0.1))} kg" + (bodyWeightChangeKg?.let { formatSigned(it, 0.1) }?.let { "，比上週 $it kg" } ?: ""))
        }
        avgSleepMinutes?.let { sleep ->
            add("平均睡眠 ${formatMinutes(sleep)}" + (usualSleepMinutes?.let { "（平常 ${formatMinutes(it)}）" } ?: ""))
        }
        if (readiness.isNotEmpty()) add("訓練當天狀態：" + readiness.entries.joinToString("、") { "${it.key.label} ${it.value} 次" })
    }
    if (body.isNotEmpty()) {
        appendLine()
        appendLine("【身體狀態】")
        body.forEach { appendLine(it) }
    }
    val notes = sessions.filter { it.note.isNotBlank() }
    if (notes.isNotEmpty()) {
        appendLine()
        appendLine("【我寫的感受】")
        notes.forEach { appendLine("- ${formatWeekday(it.startedAt)}：${it.note.replace('\n', ' ')}") }
    }
    val highlights = highlights()
    if (highlights.isNotEmpty()) {
        appendLine()
        appendLine("【重點】")
        highlights.forEach { appendLine("- ${it.text}") }
    }
}.trim()

/** The review in fixed sentences, for when the model can't be used. */
fun WeeklyStats.templateReview(): ReviewText {
    val highlights = highlights()
    val summary = buildString {
        append("本週訓練 ${sessions.size} 次，共 ${formatMinutes(totalMinutes)}")
        volumeChangePercent?.let { append("，總訓練量比上週${if (it >= 0) "多" else "少"} ${abs(it)}%") }
        append("。")
        highlights.filterNot { "持平" in it.text }.take(4).forEach { append(it.text).append("。") }
    }
    val suggestions = highlights.mapNotNull { it.suggestion }.take(3).ifEmpty { listOf("照目前的節奏繼續，重量和次數能加就加一點") }
    return ReviewText(summary, suggestions)
}
