package com.interlude.app

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

/**
 * The midnight rollover as a pure function, so it can be tested without a phone.
 * Each skipped day is judged on its own: a day is broken if the streak was broken on it
 * ([Streak.brokenToday], which only describes the first day), or if a freeze was still running when it began.
 */
object DayRoll {
    /** Safety cap only: a corrupted day key far in the past must not loop for a huge number of days. */
    private const val MAX_DAYS = 3_660

    class Result(val streak: Streak, val tasks: List<Task>, val groups: List<Group>)

    fun roll(
        s: AppState,
        from: LocalDate,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): Result {
        var streak = s.streak
        var tasks = s.tasks
        var groups = s.groups
        val hist = streak.history.toMutableList()
        var d = from
        var guard = 0
        while (d.isBefore(today) && guard++ < MAX_DAYS) {
            val frozen = s.freezeUntil > d.atStartOfDay(zone).toInstant().toEpochMilli()
            val ok = !streak.brokenToday && !frozen
            hist.add(DayRec(d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), ok))
            var current = streak.current
            var best = streak.best
            if (ok) {
                current += 1
                best = maxOf(best, current)
            } else {
                current = 0
            }
            // brokenToday only describes the first day, so it is cleared once that day is recorded.
            streak = streak.copy(current = current, best = best, brokenToday = false, reason = "")
            groups = groups.map { it.copy(usedSec = 0L, overOpens = 0) }
            // Repeating routines start fresh each day. One that doesn't repeat stays in the list, marked done.
            tasks = tasks.map { if (it.cat == Cat.ROUTINE && it.repeatMask != Schedule.ONCE) it.copy(done = false, doneDay = null) else it }
            d = d.plusDays(1)
        }
        return Result(streak.copy(history = hist.takeLast(7)), tasks, groups)
    }
}
