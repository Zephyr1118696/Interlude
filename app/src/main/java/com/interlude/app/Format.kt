package com.interlude.app

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

const val MIN_MS = 60_000L
const val HOUR_MS = 3_600_000L

/** Longest a single wait can ever be, in seconds. */
const val MAX_WAIT = 600

fun pad2(n: Int): String = if (n < 10) "0$n" else "$n"

fun plural(n: Int, word: String): String = "$n $word" + (if (n == 1) "" else "s")

/** "45 min", "1 h 30 min" (rounds up to the next minute). */
fun fmtHM(sec: Long): String {
    if (sec < 60) return "${maxOf(0L, sec)}s"
    val m = (sec + 59) / 60
    val h = m / 60
    return if (h > 0) "$h h" + (if (m % 60 > 0) " ${m % 60} min" else "") else "$m min"
}

/** Time already used: "0 min", "12 min", "1 h 5 min". */
fun fmtUsed(sec: Long): String {
    if (sec < 1) return "0 min"
    val m = sec / 60
    val h = m / 60
    if (m < 1) return "${sec}s"
    return if (h > 0) "$h h" + (if (m % 60 > 0) " ${m % 60} min" else "") else "$m min"
}

/** Wait text: "30s", "2 min 5s". */
fun fmtSec(sec: Int): String {
    if (sec < 60) return "${sec}s"
    val m = sec / 60
    val s = sec % 60
    return "$m min" + (if (s > 0) " ${s}s" else "")
}

/** Big countdown number: "27" or "1:05". */
fun fmtClock(sec: Int): String = if (sec < 60) "$sec" else "${sec / 60}:${pad2(sec % 60)}"

/** "5 min", "2 h", "3 d". */
fun fmtDuration(ms: Long): String {
    val m = maxOf(1L, Math.round(ms / 60000.0))
    if (m < 60) return "$m min"
    val h = Math.round(m / 60.0)
    if (h < 24) return "$h h"
    return "${Math.round(h / 24.0)} d"
}

fun fmtAbs(ms: Long, now: Long): String {
    val zone = ZoneId.systemDefault()
    val d = Instant.ofEpochMilli(ms).atZone(zone)
    val n = Instant.ofEpochMilli(now).atZone(zone)
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(d)
    val day = when {
        d.toLocalDate() == n.toLocalDate() -> "today"
        d.toLocalDate() == n.toLocalDate().plusDays(1) -> "tomorrow"
        else -> DateTimeFormatter.ofPattern("EEE, MMM d").format(d)
    }
    return "$day, $time"
}

/**
 * Should re-opening a guarded group skip the pause?
 * Yes when you already passed the wait, the time check is on, the group isn't over its limit,
 * and you were away for less than the time-check length.
 */
fun isQuickReturn(unlocked: Boolean, checkinMin: Int, groupOver: Boolean, awayMs: Long): Boolean =
    unlocked && checkinMin > 0 && !groupOver && awayMs < checkinMin * 60_000L

/** Wait multiplier for an over-limit open: doubles each time, capped at 2^10. */
fun overMult(overOpens: Int): Int = 1 shl minOf(overOpens + 1, 10)

fun dueLabel(t: Task, now: Long): String {
    val due = t.due ?: return ""
    if (t.done) return "Was due " + fmtAbs(due, now)
    val diff = due - now
    if (diff < 0) return "Overdue by " + fmtDuration(-diff)
    if (diff < HOUR_MS) return "Due in " + maxOf(1L, (diff + MIN_MS - 1) / MIN_MS) + " min"
    return "Due " + fmtAbs(due, now)
}
