package com.fitnessapp.ui.exercises

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.fitnessapp.ui.common.formatWeight
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class ChartPoint(val epochMillis: Long, val value: Double)

private val PlotLeft = 44.dp
private val PlotRight = 16.dp
private val dateFormatter = DateTimeFormatter.ofPattern("M/d")
private fun shortDate(millis: Long) = dateFormatter.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

/**
 * Single-series line chart (one session per point, evenly spaced). Only the latest and best points
 * carry a direct label; tap or drag to inspect any point.
 */
@Composable
fun E1rmChart(points: List<ChartPoint>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val lineColor = colors.primary
    val surface = colors.surfaceContainerLow
    val gridColor = colors.outlineVariant
    val axisText = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val labelText = MaterialTheme.typography.labelMedium.copy(color = colors.onSurface)
    val tooltipText = MaterialTheme.typography.labelMedium.copy(color = colors.inverseOnSurface)
    val tooltipBg = colors.inverseSurface
    val measurer = rememberTextMeasurer()
    var selected by remember(points) { mutableStateOf<Int?>(null) }

    val minV = points.minOf { it.value }
    val maxV = points.maxOf { it.value }
    // Round the y-range out to a step of 5 kg (or 2.5 for tight ranges) so gridlines land on clean numbers.
    val step = if (maxV - minV < 10) 2.5 else 5.0
    val yMin = floor((minV - step / 2) / step) * step
    val yMax = ceil((maxV + step / 2) / step) * step
    val bestIndex = points.indices.maxBy { points[it].value }
    val lastIndex = points.lastIndex

    val description = "e1RM 趨勢，共 ${points.size} 次訓練，最新 ${points.last().value.roundToInt()} 公斤，" +
        "最高 ${points[bestIndex].value.roundToInt()} 公斤"

    Canvas(
        modifier
            .fillMaxWidth()
            .height(220.dp)
            .semantics { contentDescription = description }
            .pointerInput(points) {
                detectTapGestures { offset ->
                    selected = nearestIndex(offset.x, size.width.toFloat(), points.size, PlotLeft.toPx(), PlotRight.toPx())
                }
            }
            .pointerInput(points) {
                detectDragGestures { change, _ ->
                    selected = nearestIndex(change.position.x, size.width.toFloat(), points.size, PlotLeft.toPx(), PlotRight.toPx())
                }
            },
    ) {
        val left = PlotLeft.toPx()
        val right = PlotRight.toPx()
        val top = 28.dp.toPx()
        val bottom = 24.dp.toPx()
        val plotW = size.width - left - right
        val plotH = size.height - top - bottom

        fun x(i: Int) = if (points.size == 1) left + plotW / 2 else left + plotW * i / (points.size - 1)
        fun y(v: Double) = top + plotH * (1 - ((v - yMin) / (yMax - yMin))).toFloat()

        // Recessive grid: a few hairlines with values on the left.
        val gridSteps = ((yMax - yMin) / step).roundToInt().coerceAtLeast(1)
        val every = ceil(gridSteps / 4.0).toInt()
        for (s in 0..gridSteps step every) {
            val v = yMin + s * step
            val gy = y(v)
            drawLine(gridColor, Offset(left, gy), Offset(size.width - right, gy), strokeWidth = 1.dp.toPx())
            drawLabel(measurer, formatWeight(v), axisText, Offset(left - 6.dp.toPx(), gy), alignRight = true, centerY = true)
        }

        // X axis: first and last date only.
        drawLabel(measurer, shortDate(points.first().epochMillis), axisText, Offset(x(0), size.height - bottom + 6.dp.toPx()), center = points.size == 1)
        if (points.size > 1) {
            drawLabel(measurer, shortDate(points.last().epochMillis), axisText, Offset(x(lastIndex), size.height - bottom + 6.dp.toPx()), alignRight = true)
        }

        val path = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(x(i), y(p.value)) else lineTo(x(i), y(p.value)) }
        }
        drawPath(path, lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Markers: 8dp dots with a 2dp surface ring so they separate from the line.
        val showAllMarkers = points.size <= 24
        points.forEachIndexed { i, p ->
            if (showAllMarkers || i == bestIndex || i == lastIndex || i == selected) {
                val c = Offset(x(i), y(p.value))
                drawCircle(surface, radius = 6.dp.toPx(), center = c)
                drawCircle(lineColor, radius = 4.dp.toPx(), center = c)
            }
        }

        // Direct labels on the best and latest points only.
        val labelled = setOf(bestIndex, lastIndex)
        for (i in labelled) {
            val text = (if (i == bestIndex) "最高 " else "") + points[i].value.roundToInt()
            drawLabel(
                measurer, text, labelText,
                Offset(x(i), y(points[i].value) - 10.dp.toPx()),
                alignRight = i == lastIndex && points.size > 1,
                above = true,
            )
        }

        selected?.let { i ->
            val cx = x(i)
            drawLine(gridColor, Offset(cx, top), Offset(cx, top + plotH), strokeWidth = 1.dp.toPx())
            drawCircle(surface, radius = 7.dp.toPx(), center = Offset(cx, y(points[i].value)))
            drawCircle(lineColor, radius = 5.dp.toPx(), center = Offset(cx, y(points[i].value)))
            drawTooltip(measurer, "${shortDate(points[i].epochMillis)}  ${points[i].value.roundToInt()} kg", tooltipText, tooltipBg, cx)
        }
    }
}


/** Points are evenly spaced across the plot area between [left] and width - [right]. */
private fun nearestIndex(px: Float, width: Float, count: Int, left: Float, right: Float): Int {
    if (count <= 1) return 0
    val fraction = ((px - left) / (width - left - right)).coerceIn(0f, 1f)
    return (fraction * (count - 1)).roundToInt()
}

private fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    anchor: Offset,
    alignRight: Boolean = false,
    center: Boolean = false,
    centerY: Boolean = false,
    above: Boolean = false,
) {
    val layout = measurer.measure(text, style)
    var x = when {
        alignRight -> anchor.x - layout.size.width
        center || above -> anchor.x - layout.size.width / 2f
        else -> anchor.x
    }
    x = x.coerceIn(0f, size.width - layout.size.width)
    val y = when {
        centerY -> anchor.y - layout.size.height / 2f
        above -> anchor.y - layout.size.height
        else -> anchor.y
    }.coerceAtLeast(0f)
    drawText(layout, topLeft = Offset(x, y))
}

private fun DrawScope.drawTooltip(
    measurer: TextMeasurer,
    text: String,
    style: TextStyle,
    background: androidx.compose.ui.graphics.Color,
    centerX: Float,
) {
    val layout = measurer.measure(text, style)
    val padH = 8.dp.toPx()
    val padV = 4.dp.toPx()
    val w = layout.size.width + padH * 2
    val h = layout.size.height + padV * 2
    val x = (centerX - w / 2).coerceIn(0f, size.width - w)
    drawRoundRect(background, Offset(x, 0f), Size(w, h), CornerRadius(6.dp.toPx()))
    drawText(layout, topLeft = Offset(x + padH, padV))
}
