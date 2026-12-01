package com.interlude.app

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/**
 * When tasks start to matter. No Android code in here, so it is unit-testable.
 *
 * The one rule that drives the wait (see [counts]): a task adds time to the wait when it is unfinished, is not
 * optional, and either has no time set (it counts all the time, as before save schema 2) or its time has passed.
 *
 * - **Important tasks** may have a "start by" ([Task.startBy]). They add time only from that moment.
 * - **Routine tasks** may have a time ([Task.routineAt]) and a repeat ([Task.repeatMask]). They add time only after
 *   that time of day, on the days they come up. A routine that doesn't repeat ([ONCE]) stays in the list, marked done.
 */
object Schedule {
    /** Repeat is a set of weekdays: Monday is bit 0 ... Sunday is bit 6. */
    const val EVERY_DAY = 0b1111111
    const val WEEKDAYS = 0b0011111
    const val WEEKENDS = 0b1100000

    /** Empty set of days: the routine doesn't repeat. It happens once, at [Task.routineAt]. */
    const val ONCE = 0

    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun bit(d: DayOfWeek): Int = 1 shl (d.value - 1)
    private fun dayOf(epochDay: Long): DayOfWeek = LocalDate.ofEpochDay(epochDay).dayOfWeek

    /** The date (as an epoch day) of a routine's [Task.routineAt], or null when it has no time. */
    fun atDay(t: Task): Long? =
        t.routineAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }

    /** The time of day of a routine's [Task.routineAt], or null when it has no time. */
    fun atTime(t: Task): LocalTime? =
        t.routineAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalTime() }

    /** Has a routine time set. */
    fun hasTime(t: Task): Boolean = t.cat == Cat.ROUTINE && t.routineAt != null

    /**
     * Does this task come up on [day]? Only routines with a time are ever "not today".
     * A routine without a time comes up every day, exactly as before save schema 2.
     * A routine that doesn't repeat comes up from its date onward, until it is done.
     */
    fun occursOn(t: Task, day: Long): Boolean {
        if (t.cat != Cat.ROUTINE) return true
        val start = atDay(t) ?: return true
        if (day < start) return false
        if (t.repeatMask == ONCE) return !t.done && day >= start
        return (t.repeatMask and bit(dayOf(day))) != 0
    }

    /** Should this task be on today's list? False only for routines that don't come up today. */
    fun listedToday(t: Task, nowMs: Long): Boolean {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate().toEpochDay()
        return occursOn(t, today)
    }

    /** The rule that drives the wait. */
    fun counts(t: Task, nowMs: Long): Boolean {
        if (t.done || t.cat == Cat.OPTIONAL) return false
        if (t.cat == Cat.IMPORTANT) {
            val s = t.startBy
            return s == null || nowMs >= s
        }
        return routineCounts(t, nowMs)
    }

    private fun routineCounts(t: Task, nowMs: Long): Boolean {
        val at = t.routineAt ?: return true // no time set: counts all the time, as before save schema 2
        if (t.repeatMask == ONCE) return nowMs >= at
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        if (!occursOn(t, now.toLocalDate().toEpochDay())) return false
        val time = atTime(t) ?: return true
        return !now.toLocalTime().isBefore(time)
    }

    /**
     * When a task that is not adding time yet will start to. Null when it already counts, is done, is optional,
     * or has nothing scheduled.
     */
    fun countsFrom(t: Task, nowMs: Long): Long? {
        if (t.done || t.cat == Cat.OPTIONAL || counts(t, nowMs)) return null
        if (t.cat == Cat.IMPORTANT) return t.startBy
        val at = t.routineAt ?: return null
        if (t.repeatMask == ONCE) return at
        val time = atTime(t) ?: return null
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        for (i in 0..7) {
            val day = today.plusDays(i.toLong())
            if (!occursOn(t, day.toEpochDay())) continue
            val moment = day.atTime(time).atZone(zone).toInstant().toEpochMilli()
            if (moment > nowMs) return moment
        }
        return null
    }

    /* ---------- Short labels for the screens ---------- */

    private fun shortDay(d: DayOfWeek): String = d.getDisplayName(TextStyle.SHORT, Locale.getDefault())

    /** "Every day", "Weekdays", "Weekends", "Once", or the days: "Mon Wed Fri". */
    fun repeatLabel(mask: Int): String = when (mask) {
        EVERY_DAY -> "Every day"
        WEEKDAYS -> "Weekdays"
        WEEKENDS -> "Weekends"
        ONCE -> "Once"
        else -> DayOfWeek.values().filter { (mask and bit(it)) != 0 }.joinToString(" ") { shortDay(it) }
    }

    fun timeText(ms: Long): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(Instant.ofEpochMilli(ms).atZone(zone))

    /** "8:00 AM · Every day" or "tomorrow, 8:00 AM · Once". Empty when the routine has no time. */
    fun routineLine(t: Task, nowMs: Long): String {
        val at = t.routineAt ?: return ""
        return if (t.repeatMask == ONCE) fmtAbs(at, nowMs) + " \u00b7 Once"
        else timeText(at) + " \u00b7 " + repeatLabel(t.repeatMask)
    }

    /** "Start by today, 3:00 PM" before the time, "Started today, 3:00 PM" after. Empty without a start time. */
    fun startLine(t: Task, nowMs: Long): String {
        val s = t.startBy ?: return ""
        return (if (nowMs < s) "Start by " else "Started ") + fmtAbs(s, nowMs)
    }
}
