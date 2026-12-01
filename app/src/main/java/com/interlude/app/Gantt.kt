package com.interlude.app

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * The rules behind the Deadlines Gantt chart, kept free of drawing code so they can be unit-tested.
 * [GanttRenderer] turns these decisions into pixels.
 *
 * - **Which tasks:** unfinished important tasks that have a deadline, a start-by, or both.
 * - **Where a bar starts:** at its start-by if it has one, otherwise when the task was added.
 * - **Where it ends:** at its deadline. A task with only a start-by has no end: its bar runs to the edge with an arrow.
 * - **Faded before the start, solid after:** the whole bar is faded. From the start until now it is drawn solid.
 */
object Gantt {
    private const val DAY_MS = 24L * 3_600_000L

    /** The chart always shows at least this many days, and at most [MAX_DAYS]. */
    const val MIN_DAYS = 4
    const val MAX_DAYS = 14

    enum class Tone { NORMAL, SOON, OVERDUE }

    /** The tasks on the chart, soonest first (by deadline, or by start-by for tasks without one). */
    fun onChart(tasks: List<Task>): List<Task> =
        tasks.filter { it.cat == Cat.IMPORTANT && !it.done && (it.due != null || it.startBy != null) }
            .sortedBy { it.due ?: it.startBy ?: Long.MAX_VALUE }

    /**
     * Where the bar starts: the start-by if set, otherwise when the task was added.
     * A task saved before start dates were recorded has neither, so its bar is one day long, ending at the deadline.
     * A start-by after the deadline is cut back to the deadline.
     */
    fun startOf(t: Task): Long {
        val due = t.due
        val s = t.startBy ?: t.start ?: ((due ?: 0L) - DAY_MS)
        return if (due != null) minOf(s, due) else s
    }

    /** Has the task started? Before this its bar is faded all the way. */
    fun hasStarted(t: Task, now: Long): Boolean = now >= startOf(t)

    /** Amber in the last hour before the deadline, red once it has passed. A task without a deadline is never either. */
    fun toneOf(t: Task, now: Long): Tone {
        val due = t.due ?: return Tone.NORMAL
        return when {
            due < now -> Tone.OVERDUE
            due - now < HOUR_MS -> Tone.SOON
            else -> Tone.NORMAL
        }
    }

    /** The last moment the chart must reach: the latest deadline shown, or the start-by of a task that has none. */
    fun lastMoment(shown: List<Task>, fallback: Long): Long =
        shown.maxOfOrNull { it.due ?: it.startBy ?: fallback } ?: fallback

    /**
     * How many days the chart spans, counting from midnight today ([dayStart]).
     * Counted in calendar days, not 24-hour blocks, so a daylight-saving day of 23 or 25 hours is still one day.
     */
    fun days(lastMs: Long, dayStart: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        val first = Instant.ofEpochMilli(dayStart).atZone(zone).toLocalDate()
        val last = Instant.ofEpochMilli(lastMs).atZone(zone).toLocalDate()
        val span = ChronoUnit.DAYS.between(first, last).coerceIn(0L, MAX_DAYS.toLong())
        return (span.toInt() + 1).coerceIn(MIN_DAYS, MAX_DAYS)
    }
}
