package com.fitnessapp.ui.readiness

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.calc.Readiness
import com.fitnessapp.core.domain.calc.ReadinessCalculator
import com.fitnessapp.core.domain.calc.ReadinessFactor
import com.fitnessapp.core.domain.calc.ReadinessLevel
import com.fitnessapp.core.domain.calc.ReadinessSignal
import com.fitnessapp.core.domain.repository.HealthAvailability
import java.util.Locale
import kotlin.math.roundToInt

val ReadinessLevel.label: String
    get() = when (this) {
        ReadinessLevel.GOOD -> "良好"
        ReadinessLevel.FAIR -> "普通"
        ReadinessLevel.POOR -> "偏差"
    }

private fun hours(minutes: Double) = String.format(Locale.US, "%.1f", minutes / 60)

private fun count(n: Double) = String.format(Locale.US, "%,d", n.roundToInt())

/** Why one signal counts against today, e.g. "睡眠 5.2 小時，比平常少 1.8 小時". */
val ReadinessFactor.description: String
    get() = when (signal) {
        ReadinessSignal.SLEEP -> "睡眠 ${hours(today)} 小時，比平常少 ${hours(usual - today)} 小時"
        ReadinessSignal.SLEEPING_HR -> "睡眠心率 ${today.roundToInt()}，比平常高 ${(today - usual).roundToInt()}"
        ReadinessSignal.ACTIVITY -> "昨天走了 ${count(today)} 步，平常約 ${count(usual)} 步"
        ReadinessSignal.CALORIES -> "訓練前吃了 ${count(today)} kcal，平常這時約 ${count(usual)} kcal"
    }

/** Today's raw numbers, e.g. "睡眠 7.1 小時 · 睡眠心率 55 · 訓練前 620 kcal". */
private fun Readiness.todaySummary(): String = listOfNotNull(
    today.sleepMinutes?.let { "睡眠 ${hours(it.toDouble())} 小時" },
    today.sleepingHr?.let { "睡眠心率 ${it.roundToInt()}" },
    today.caloriesBeforeWorkout?.takeIf { it > 0 }?.let { "已吃 ${count(it)} kcal" },
).joinToString(" · ").ifEmpty { "還沒有今天的資料，請確認 Samsung Health 已同步" }

@Composable
private fun ReadinessLevel.color(): Color = when (this) {
    ReadinessLevel.GOOD -> MaterialTheme.colorScheme.primary
    ReadinessLevel.FAIR -> MaterialTheme.colorScheme.tertiary
    ReadinessLevel.POOR -> MaterialTheme.colorScheme.error
}

/** Home screen card: connect prompt, or today's readiness with its reasons. */
@Composable
fun ReadinessCard(
    availability: HealthAvailability?,
    readiness: Readiness?,
    onConnect: () -> Unit,
    onInstall: () -> Unit,
) {
    if (availability == null || availability == HealthAvailability.UNAVAILABLE) return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            when (availability) {
                HealthAvailability.UPDATE_REQUIRED, HealthAvailability.NEEDS_PERMISSION -> {
                    Text("今日狀態", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "連接 Health Connect 讀取 Samsung Health 的睡眠、心率、步數和飲食，" +
                            "狀態偏差時會自動調降建議重量。\n" +
                            "記得在 Samsung Health 的「設定 → Health Connect」開啟資料同步。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (availability == HealthAvailability.UPDATE_REQUIRED) {
                        Button(onClick = onInstall, modifier = Modifier.padding(top = 8.dp)) { Text("安裝 Health Connect") }
                    } else {
                        Button(onClick = onConnect, modifier = Modifier.padding(top = 8.dp)) { Text("連接健康資料") }
                    }
                }

                else -> ReadinessContent(readiness)
            }
        }
    }
}

@Composable
private fun ReadinessContent(readiness: Readiness?) {
    if (readiness == null) {
        Text("今日狀態", style = MaterialTheme.typography.titleMedium)
        Text("讀取中…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("今日狀態", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (readiness.isCalibrated) {
            Text(
                readiness.level.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = readiness.level.color(),
            )
        }
    }
    // When something is off, the reasons below already carry the numbers.
    if (readiness.factors.isEmpty()) {
        Text(
            readiness.todaySummary(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    if (!readiness.isCalibrated) {
        Text(
            "正在累積你的平常值（${readiness.baselineDays}/${ReadinessCalculator.MIN_BASELINE_DAYS} 天），在那之前只顯示數據，不調整重量。",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )
        return
    }
    readiness.factors.forEach {
        Text("• ${it.description}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
    }
    Text(
        when (readiness.level) {
            ReadinessLevel.GOOD -> "照常訓練，達標時會提示加重。"
            ReadinessLevel.FAIR -> "今天不提示加重，維持上次的重量。"
            ReadinessLevel.POOR -> "今天預設重量會調降約 5%。"
        },
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** Top of a workout when today isn't a good day: why, and a switch to train as usual anyway. */
@Composable
fun ReadinessBanner(readiness: Readiness, overridden: Boolean, onOverrideChange: (Boolean) -> Unit) {
    val poor = readiness.level == ReadinessLevel.POOR
    Surface(
        color = when {
            overridden -> MaterialTheme.colorScheme.surfaceVariant
            poor -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.tertiaryContainer
        },
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                when {
                    overridden -> "今日狀態${readiness.level.label}，已改回照常訓練"
                    poor -> "⚠ 今日狀態偏差，預設重量已調降約 5%"
                    else -> "今日狀態普通，這次不提示加重"
                },
                style = MaterialTheme.typography.titleSmall,
            )
            readiness.factors.forEach {
                Text(it.description, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 2.dp))
            }
            TextButton(onClick = { onOverrideChange(!overridden) }, modifier = Modifier.align(Alignment.End)) {
                Text(if (overridden) "恢復依狀態調整" else if (poor) "還原為上次重量" else "照常提示加重")
            }
        }
    }
}
