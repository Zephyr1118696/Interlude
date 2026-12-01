@file:OptIn(ExperimentalMaterial3Api::class)

package com.interlude.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

/** Deadlines grouped by day, important tasks only (the only ones that carry a due date). */
private fun deadlinesByDay(tasks: List<Task>): Map<LocalDate, List<Task>> =
    tasks.filter { it.cat == Cat.IMPORTANT && it.due != null }
        .groupBy { it.due!!.toLocalDate() }

/** A day's deadlines as a ring, the same language as the dashboard: one segment per task. */
@Composable
private fun DayRing(tasks: List<Task>, now: Long, selected: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Canvas(modifier) {
        val sw = 2.5.dp.toPx()
        // Inset so the whole stroke stays inside the cell's circular clip.
        val pad = 1.dp.toPx() + sw / 2
        val topLeft = Offset(pad, pad)
        val arc = Size(size.width - 2 * pad, size.height - 2 * pad)
        val n = tasks.size
        val gap = if (n == 1) 0f else 6f
        val step = 360f / n
        tasks.forEachIndexed { i, t ->
            val color = when {
                selected -> c.onPrimary
                t.done -> c.primary
                t.due != null && t.due < now -> c.error
                else -> c.secondary
            }
            drawArc(color, -90f + i * step + gap / 2f, step - gap, false, topLeft, arc, style = Stroke(sw))
        }
    }
}

@Composable
fun CalendarScreen(st: AppState) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val now = rememberNow()
    val today = remember(now) { LocalDate.now() }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(today) }
    val tc = mainTaskColors()
    val c = MaterialTheme.colorScheme
    val byDay = remember(st.tasks) { deadlinesByDay(st.tasks) }
    var editing by remember { mutableStateOf<Task?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        ScreenTitle("Calendar", "Deadlines from your important tasks, by day.")
        Gap(16)

        AppCard {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { month = month.minusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month", tint = c.onSurfaceVariant)
                    }
                    Text(
                        month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                        fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.onSurface
                    )
                    IconButton(onClick = { month = month.plusMonths(1) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next month", tint = c.onSurfaceVariant)
                    }
                }
                Gap(4)
                // The week starts on the phone's first day of the week (Sunday, Monday, Saturday...).
                val weekStart = remember { WeekFields.of(Locale.getDefault()).firstDayOfWeek }
                Row(Modifier.fillMaxWidth()) {
                    for (d in 0..6) {
                        val dow = DayOfWeek.of(((weekStart.value - 1 + d) % 7) + 1)
                        Text(
                            dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(1),
                            modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontSize = 12.sp, color = c.onSurfaceVariant
                        )
                    }
                }
                Gap(4)
                val first = month.atDay(1)
                val leading = (first.dayOfWeek.value - weekStart.value + 7) % 7
                val daysInMonth = month.lengthOfMonth()
                val cells = leading + daysInMonth
                val rows = (cells + 6) / 7
                var dayNum = 1 - leading
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (col in 0..6) {
                            val date = if (dayNum in 1..daysInMonth) month.atDay(dayNum) else null
                            Box(
                                Modifier.weight(1f).heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .background(if (date == selected) c.primary else if (date == today) c.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable(enabled = date != null) { if (date != null) selected = date }
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (date != null) {
                                    val dayTasks = byDay[date] ?: emptyList()
                                    if (dayTasks.isNotEmpty()) {
                                        DayRing(dayTasks, now, date == selected, Modifier.fillMaxSize())
                                    }
                                    Text(
                                        "${date.dayOfMonth}", fontSize = 14.sp,
                                        color = if (date == selected) c.onPrimary else c.onSurface,
                                        fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                            dayNum += 1
                        }
                    }
                }
            }
        }

        Gap(24)
        val label = if (selected == today) "Today" else selected.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, MMM d"))
        SectionTitle(label)
        Gap(8)
        val list = (byDay[selected] ?: emptyList()).sortedBy { it.due }
        if (list.isEmpty()) {
            Text("No deadlines on this day.", fontSize = 14.sp, color = c.onSurfaceVariant)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEach { t ->
                    TaskRow(
                        task = t, now = now, colors = tc,
                        onToggle = { Store.toggleTask(ctx, t.id) },
                        onEditDue = { editing = t }
                    )
                }
            }
        }

        val upcoming = byDay.filterKeys { it.isAfter(today) }.toSortedMap()
            .flatMap { (d, tasks) -> tasks.filter { !it.done }.map { d to it } }
            .take(20)
        if (upcoming.isNotEmpty()) {
            Gap(24)
            SectionTitle("Upcoming")
            Gap(8)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                upcoming.forEach { (d, t) ->
                    TaskRow(
                        task = t, now = now, colors = tc,
                        onToggle = { Store.toggleTask(ctx, t.id) },
                        onEditDue = { editing = t }
                    )
                }
            }
        }
        Gap(16)
    }

    editing?.let { t -> EditTaskDialog(t, onDismiss = { editing = null }) }
}
