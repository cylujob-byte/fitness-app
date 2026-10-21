package com.fitnessapp.ui.home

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun MonthCalendar(
    month: YearMonth,
    selectedDate: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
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
                    if (date == null) { Spacer(Modifier.weight(1f)) }
                    else DayCell(date, selectedDate, today, onSelect, modifier = Modifier.weight(1f))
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
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(2.dp)
            .clip(CircleShape)
            .border(
                2.dp,
                if (date == selectedDate) MaterialTheme.colorScheme.primary else Color.Transparent,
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
            fontWeight = if (date == today) FontWeight.Bold else null,
        )
    }
}