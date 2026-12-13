@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.interlude.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.abs

private val HourHeight = 64.dp
private val HourLabelWidth = 56.dp

/** Pages either side of the middle page. 100 years of days/months is a lifetime of swiping, and the
 *  count must stay finite: page * width is an Int in Compose's pager, so Int.MAX_VALUE overflows,
 *  the pager stops filling the viewport, and it composes until the heap is gone. */
private const val DAY_MIDDLE = 40000
private const val DAY_PAGES = DAY_MIDDLE * 2 + 1
private const val MONTH_MIDDLE = 1200
private const val MONTH_PAGES = MONTH_MIDDLE * 2 + 1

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
    val ctx = LocalContext.current
    val now = rememberNow()
    val today = remember(now) { LocalDate.now() }
    val anchor = remember { today }
    val pager = rememberPagerState(initialPage = DAY_MIDDLE) { DAY_PAGES }
    val monthPager = rememberPagerState(initialPage = MONTH_MIDDLE) { MONTH_PAGES }
    val selected = anchor.plusDays((pager.currentPage - DAY_MIDDLE).toLong())
    val anchorMonth = remember { YearMonth.from(anchor) }
    val c = MaterialTheme.colorScheme
    val byDay = remember(st.tasks) { deadlinesByDay(st.tasks) }
    var editing by remember { mutableStateOf<Task?>(null) }
    val scope = rememberCoroutineScope()
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEEE, MMM d") }

    // The month grid follows the day the timeline settles on.
    LaunchedEffect(pager.settledPage) {
        val m = YearMonth.from(anchor.plusDays((pager.settledPage - DAY_MIDDLE).toLong()))
        val target = MONTH_MIDDLE + ChronoUnit.MONTHS.between(anchorMonth, m).toInt()
        if (monthPager.currentPage != target) monthPager.scrollToPage(target)
    }

    fun show(date: LocalDate) {
        val target = DAY_MIDDLE + ChronoUnit.DAYS.between(anchor, date).toInt()
        // The grid comes back with the day: "Today" must return it even when the day is already today.
        val monthTarget = MONTH_MIDDLE + ChronoUnit.MONTHS.between(anchorMonth, YearMonth.from(date)).toInt()
        scope.launch {
            if (monthPager.currentPage != monthTarget) monthPager.scrollToPage(monthTarget)
            // A short hop slides; a far date jumps, so the pager does not fly through months of pages.
            if (abs(target - pager.currentPage) <= 7) pager.animateScrollToPage(target) else pager.scrollToPage(target)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) { ScreenTitle("Calendar", "Deadlines from your important tasks, by day.") }
            TextButton(onClick = { show(today) }) { Text("Today") }
        }
        Gap(12)

        // The calendar itself is the pager: swipe it to change month. The arrows drive the same pager.
        HorizontalPager(state = monthPager, modifier = Modifier.padding(horizontal = 20.dp)) { page ->
            MonthGrid(
                month = anchorMonth.plusMonths((page - MONTH_MIDDLE).toLong()),
                selected = selected,
                today = today,
                byDay = byDay,
                now = now,
                modifier = Modifier.fillMaxWidth(),
                onPrevMonth = { scope.launch { monthPager.animateScrollToPage(monthPager.currentPage - 1) } },
                onNextMonth = { scope.launch { monthPager.animateScrollToPage(monthPager.currentPage + 1) } },
                onPick = { show(it) }
            )
        }

        Gap(8)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                selected.format(dayFmt),
                fontSize = 20.sp, fontWeight = FontWeight.Medium, color = c.onBackground,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            if (byDay[selected].isNullOrEmpty()) {
                Text("No deadlines", fontSize = 12.sp, color = c.onSurfaceVariant)
            }
        }
        Gap(4)

        // One vertical scroll for every day page, so swiping days keeps the same hours in view.
        val hourPx = with(LocalDensity.current) { HourHeight.roundToPx() }
        val startHour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        val scroll = rememberScrollState(initial = (startHour - 1).coerceAtLeast(0) * hourPx)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal = 20.dp)) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxWidth().height(HourHeight * 24)
            ) { page ->
                val date = anchor.plusDays((page - DAY_MIDDLE).toLong())
                DayTimeline(
                    date = date,
                    tasks = byDay[date] ?: emptyList(),
                    now = now,
                    onToggle = { Store.toggleTask(ctx, it.id) },
                    onEdit = { editing = it }
                )
            }
        }
    }

    editing?.let { t -> EditTaskDialog(t, onDismiss = { editing = null }) }
}

/** The month picker above the day timeline. Tapping a day slides the timeline to it. */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    byDay: Map<LocalDate, List<Task>>,
    now: Long,
    modifier: Modifier,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPick: (LocalDate) -> Unit
) {
    val c = MaterialTheme.colorScheme
    AppCard(modifier) {
        Column {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevMonth) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous month", tint = c.onSurfaceVariant)
                }
                Text(
                    month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.year,
                    fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.onSurface
                )
                IconButton(onClick = onNextMonth) {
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
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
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
                            Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                                .clip(CircleShape)
                                .background(
                                    if (date == selected) c.primary
                                    else if (date == today) c.surfaceVariant
                                    else Color.Transparent
                                )
                                .clickable(enabled = date != null) { if (date != null) onPick(date) },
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
}

/** One day of the timeblock view: hour lines, the day's deadline blocks, and the now line when it is today. */
@Composable
private fun DayTimeline(
    date: LocalDate,
    tasks: List<Task>,
    now: Long,
    onToggle: (Task) -> Unit,
    onEdit: (Task) -> Unit
) {
    val c = MaterialTheme.colorScheme
    val blocks = remember(tasks, date) { CalendarModel.blocks(tasks, date) }
    val ctx = LocalContext.current
    val is24 = remember { android.text.format.DateFormat.is24HourFormat(ctx) }
    // Compact labels ("9 AM" / "09:00"), like a calendar's hour gutter.
    val hourFmt = remember(is24) {
        DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h a", Locale.getDefault())
    }
    val today = remember(now) { LocalDate.now() }
    // Keep the hour gutter wide enough for the phone's font size.
    val labelW = HourLabelWidth * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

    BoxWithConstraints(Modifier.fillMaxWidth().height(HourHeight * 24)) {
        val gridWidth = maxWidth - labelW

        Column {
            repeat(24) { h ->
                Row(Modifier.height(HourHeight)) {
                    Text(
                        LocalTime.of(h, 0).format(hourFmt),
                        modifier = Modifier.width(labelW).padding(end = 8.dp),
                        textAlign = TextAlign.End,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = c.onSurfaceVariant
                    )
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant.copy(alpha = 0.55f)))
                    }
                }
            }
        }

        blocks.forEach { b ->
            val top = HourHeight * (b.startMin / 60f)
            val h = HourHeight * ((b.endMin - b.startMin) / 60f)
            val w = gridWidth / b.cols
            DayBlock(
                block = b,
                now = now,
                modifier = Modifier
                    .offset(x = labelW + w * b.col + 2.dp, y = top)
                    .width(w - 4.dp)
                    .height(maxOf(h, 48.dp)),
                onToggle = onToggle,
                onEdit = onEdit
            )
        }

        if (date == today) {
            val local = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
            val y = HourHeight * ((local.hour * 60 + local.minute + local.second / 60f) / 60f)
            Box(Modifier.offset(x = labelW, y = y).width(gridWidth).height(2.dp).background(c.error))
            Box(
                Modifier.offset(x = labelW - 4.dp, y = y - 4.dp).size(8.dp)
                    .clip(CircleShape).background(c.error)
            )
        }
    }
}

/** A deadline on the timeline: a tinted block with its time and the same tick box used everywhere else. */
@Composable
private fun DayBlock(
    block: CalendarModel.DayBlock,
    now: Long,
    modifier: Modifier,
    onToggle: (Task) -> Unit,
    onEdit: (Task) -> Unit
) {
    val c = MaterialTheme.colorScheme
    val t = block.task
    val due = t.due ?: return
    val accent = when {
        t.done -> c.onSurfaceVariant
        due < now -> c.error
        due - now < HOUR_MS -> graphicWarn(isDarkColors())
        else -> c.primary
    }
    val time = remember(due) {
        Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .clip(shape)
            .background(accent.copy(alpha = if (t.done) 0.06f else 0.13f))
            .border(1.dp, accent.copy(alpha = 0.4f), shape)
            .clickable(onClickLabel = "Edit " + t.name) { onEdit(t) }
            .padding(start = 8.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(3.dp).height(28.dp).clip(RoundedCornerShape(2.dp)).background(accent))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                t.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (t.done) c.onSurfaceVariant else c.onSurface,
                textDecoration = if (t.done) TextDecoration.LineThrough else null,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text("Due " + time, fontSize = 11.sp, color = c.onSurfaceVariant, maxLines = 1)
        }
        CheckCircle(t.done, c.onSurfaceVariant, t.name) { onToggle(t) }
    }
}
