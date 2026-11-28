package com.interlude.app

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Everything the Routines widget needs to know about how routine tasks went.
 *
 * Each routine task remembers the days it was ticked ([Task.doneDays], as epoch days). Nothing here runs at
 * midnight: a day simply has no tick if the task was not done, so a missed day needs no record.
 * "Since" is the first day Interlude started recording (the day 1.5 was installed). Days before it are unknown, never "missed".
 */
object Routine {
    /** How many days the widget grid shows. Today is the last one; the oldest drops off each midnight. */
    const val DAYS = 7

    /** How long ticks are kept. Also the longest streak the app can count. */
    const val KEEP = 400L

    enum class Cell {
        /** Ticked that day. */
        DONE,
        /** Not ticked, and the day is over. */
        MISSED,
        /** Today, not ticked yet. */
        OPEN,
        /** The task did not exist yet, was not being recorded yet, or does not come up on that day. */
        BLANK
    }

    class Score(val done: Int, val days: Int)

    fun today(): Long = LocalDate.now().toEpochDay()

    /**
     * Routines that belong in the weekly grid and the streak: those that repeat (or have no time, so they are daily).
     * A routine that doesn't repeat is a one-time scheduled task. It stays in the list, but is not a habit.
     */
    fun tracked(t: Task): Boolean = t.cat == Cat.ROUTINE && (t.routineAt == null || t.repeatMask != Schedule.ONCE)

    /** The tracked routines that come up on [today]. */
    fun dueToday(tasks: List<Task>, today: Long): List<Task> = tasks.filter { tracked(it) && Schedule.occursOn(it, today) }

    /** Adds or removes one day in a task's tick list, and forgets ticks older than [KEEP] days. */
    fun withDay(days: List<Long>, day: Long, done: Boolean): List<Long> {
        val kept = days.filter { it != day && it >= day - KEEP }
        return if (done) (kept + day).sorted() else kept
    }

    /** The first day this task can be judged: the day it was added, but never before recording began. */
    fun firstDay(t: Task, since: Long): Long {
        val created = t.start
            ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
            ?: since
        return maxOf(created, since)
    }

    /** Today is read from the live "done" flag. Past days from the saved ticks. */
    fun isDone(t: Task, day: Long, today: Long): Boolean = if (day == today) t.done else day in t.doneDays

    fun cell(t: Task, day: Long, today: Long, since: Long): Cell = cell(t, day, today, since, firstDay(t, since))

    private fun cell(t: Task, day: Long, today: Long, since: Long, first: Long): Cell = when {
        !tracked(t) -> Cell.BLANK
        day < first -> Cell.BLANK
        !Schedule.occursOn(t, day) -> Cell.BLANK // a weekday this routine doesn't come up on
        isDone(t, day, today) -> Cell.DONE
        day == today -> Cell.OPEN
        else -> Cell.MISSED
    }

    /** Done days out of the days that counted, over the visible week. Blank days do not count. */
    fun score(t: Task, today: Long, since: Long): Score {
        var done = 0
        var days = 0
        val first = firstDay(t, since)
        for (i in 0 until DAYS) {
            when (cell(t, today - (DAYS - 1) + i, today, since, first)) {
                Cell.DONE -> { done++; days++ }
                Cell.MISSED, Cell.OPEN -> days++
                Cell.BLANK -> {}
            }
        }
        return Score(done, days)
    }

    /**
     * Days in a row where every routine task was done.
     * Today counts once everything is ticked. Until then it neither adds to the streak nor breaks it.
     * A task only counts on days it existed, so adding a new one never breaks old days.
     */
    fun streak(tasks: List<Task>, today: Long, since: Long): Int {
        val routines = tasks.filter { tracked(it) }
        if (routines.isEmpty()) return 0
        val from = if (since == 0L) today else since
        val first = routines.map { it to firstDay(it, from) }

        // true: all done. false: something missed. null: no task existed that day.
        fun complete(day: Long): Boolean? {
            val active = first.filter { (t, f) -> f <= day && Schedule.occursOn(t, day) }.map { it.first }
            return if (active.isEmpty()) null else active.all { isDone(it, day, today) }
        }

        var count = 0
        if (complete(today) == true) count++
        var d = today - 1
        var guard = 0
        while (d >= from && guard++ < KEEP) {
            when (complete(d)) {
                true -> count++
                false -> break
                null -> {}
            }
            d--
        }
        return count
    }
}

/** Sets a task's done flag. Routine tasks also remember the day, so the widget can show the week. */
fun Task.withDone(done: Boolean, today: Long): Task =
    if (cat == Cat.ROUTINE) copy(done = done, doneDays = Routine.withDay(doneDays, today, done))
    else copy(done = done, doneDay = if (done) today else null)
