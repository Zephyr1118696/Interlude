package com.interlude.app

import java.time.Instant
import java.time.ZoneId

/**
 * What the Dashboard shows, worked out here so it can be unit-tested. No Android code in this file.
 * Screens.kt only draws these results.
 */
object DashboardModel {
    /** Above this many tasks the ring is one smooth arc: the segments would get too thin to read. */
    const val MAX_SEGMENTS = 12

    /** One segment of the task ring. */
    enum class Seg {
        /** Finished. */
        DONE,
        /** Adding waiting time right now. */
        COUNTING,
        /** Not finished, but scheduled for later, so it is not adding time yet. */
        LATER
    }

    /**
     * Today's tasks for the ring. [segments] are ordered done, then counting, then later.
     * Optional tasks never add time, so they are not in the ring: they are only counted beside it.
     */
    class Tasks(
        val segments: List<Seg>,
        val done: Int,
        val total: Int,
        /** The tasks adding time right now, in list order. */
        val counting: List<Task>,
        val later: Int,
        val optionalDone: Int,
        val optionalTotal: Int
    ) {
        val continuous: Boolean get() = total > MAX_SEGMENTS
    }

    fun tasks(all: List<Task>, nowMs: Long): Tasks {
        // Today's list: routines that don't come up today are left out. Done one-off tasks from an earlier day drop out too.
        val todayDay = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val today = all.filter { Schedule.listedToday(it, nowMs) }
            .filter { !(it.done && it.cat != Cat.ROUTINE && (it.doneDay ?: Long.MIN_VALUE) < todayDay) }
        val optional = today.filter { it.cat == Cat.OPTIONAL }
        val real = today.filter { it.cat != Cat.OPTIONAL }
        val done = real.count { it.done }
        val counting = real.filter { Schedule.counts(it, nowMs) }
        val later = real.size - done - counting.size
        val segments = List(done) { Seg.DONE } + List(counting.size) { Seg.COUNTING } + List(later) { Seg.LATER }
        return Tasks(segments, done, real.size, counting, later, optional.count { it.done }, optional.size)
    }

    /** How much of a group's daily time is used, 0 to 1. Null when the group has no limit. */
    fun usedFraction(g: Group): Float? =
        g.limitSec?.let { if (it <= 0L) 1f else (g.usedSec.toFloat() / it.toFloat()).coerceIn(0f, 1f) }

    /** The share of pauses that ended with you closing the app instead, 0 to 1. */
    fun closedShare(pauses: Int, closed: Int): Float =
        if (pauses <= 0) 0f else (closed.toFloat() / pauses.toFloat()).coerceIn(0f, 1f)

    class StreakView(val current: Int, val best: Int)

    /**
     * The streak number the Dashboard shows. Same rule as the Routines widget: days in a row with every routine done.
     * With no routines to count, it falls back to the days-without-breaking counter.
     */
    fun streakView(st: AppState, today: Long): StreakView {
        if (st.tasks.none { Routine.tracked(it) }) return StreakView(st.streak.current, st.streak.best)
        val now = Routine.streak(st.tasks, today, st.routineSince)
        return StreakView(now, maxOf(st.routineBest, now))
    }

    enum class Day { OK, MISSED, UNKNOWN, TODAY_ON_TRACK, TODAY_BROKEN }

    class DaySlot(val label: String, val state: Day)

    /**
     * Seven dots, oldest first: up to six past days, then today. A day the app has no record of yet is [Day.UNKNOWN].
     * Today is "broken" when the streak was broken today (which includes freezing).
     */
    fun streakDays(history: List<DayRec>, todayLabel: String, brokenToday: Boolean): List<DaySlot> {
        val past = history.takeLast(6)
        val unknown = List(6 - past.size) { DaySlot("", Day.UNKNOWN) }
        val known = past.map { DaySlot(it.label.take(1), if (it.ok) Day.OK else Day.MISSED) }
        val today = DaySlot(todayLabel.take(1), if (brokenToday) Day.TODAY_BROKEN else Day.TODAY_ON_TRACK)
        return unknown + known + today
    }
}
