package com.fitnessapp.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.calc.TrainingCalendar
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun MonthCalendar(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    minutesByDay: Map<LocalDate, Int>,
    onSelect: (LocalDate) -> Unit,
    onMonthChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { onMonthChange(month.minusMonths(1)) }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "上個月",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "${month.year} 年 ${month.monthValue} 月",
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )


            IconButton(
                onClick = { onMonthChange(month.plusMonths(1)) }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "下個月",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (month != YearMonth.from(today)) {
                TextButton(
                    onClick = {
                        onMonthChange(YearMonth.from(today))
                        onSelect(today)
                    }
                ) {
                    Text(
                        text = "今天",
                    )
                }
            }
        }

        val weekTexts = listOf("一", "二", "三", "四", "五", "六", "日")
        Row(
            modifier = Modifier.fillMaxWidth(),
        ) {
            weekTexts.forEach { title ->
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        val blanks = month.atDay(1).dayOfWeek.value - 1
        val cells: List<LocalDate?> = List(blanks) { null } + List(month.lengthOfMonth()) { month.atDay(it + 1) }

        cells.chunked(7).forEach { week ->
            Row {
                week.forEach { date ->
                    val level = TrainingCalendar.heatLevel(minutesByDay[date] ?: 0)

                    if (date == null) { Spacer(Modifier.weight(1f)) }
                    else DayCell(date, selectedDate, today, level, onSelect, modifier = Modifier.weight(1f))
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

}

@Composable
private fun DayCell(
    date: LocalDate,
    selectedDate: LocalDate,
    today: LocalDate,
    level: Int,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = level/4f))
            .border(
                2.dp,
                if (date == selectedDate) MaterialTheme.colorScheme.tertiary else Color.Transparent,
                CircleShape
            )
            .clickable(
                enabled = date != selectedDate,
                onClick = { onSelect(date) },
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            color = if (level > 2) MaterialTheme.colorScheme.onPrimary else Color.Unspecified,
            fontWeight = if (date == today) FontWeight.Bold else null,
        )
    }
}