package com.interlude.app

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Sleep mode: your sleep hours, and which apps they cover. No Android code in here, so it is unit-tested.
 *
 * The hours are set once, in Settings: a bedtime, a wake time and the nights they apply to. Each group then chooses
 * what happens during them ([Mode]). A night is named for the day it STARTS, so "Friday night" runs from Friday's
 * bedtime to Saturday's wake time.
 */
object Sleep {
    /** What a group does during sleep hours. */
    enum class Mode {
        /** Nothing. The default. */
        OFF,
        /** Opening any of the group's apps shows the sleep screen. Getting past it takes a long wait and breaks the streak. */
        BLOCK,
        /** The normal pause window, but time spent in the group counts double. */
        DOUBLE
    }

    const val DEFAULT_BED = 23 * 60
    const val DEFAULT_WAKE = 7 * 60
    const val DEFAULT_WAIT_SEC = 30
    const val MIN_WAIT_SEC = 10
    const val MAX_WAIT_SEC = 300

    /** The sleep hours: [bedMin] and [wakeMin] are minutes after midnight, [nights] a weekday mask (Monday = bit 0). */
    class Plan(val bedMin: Int, val wakeMin: Int, val nights: Int)

    /** Is it sleep time at [nowMs]? Handles nights that cross midnight, and windows within one day. */
    fun isActive(plan: Plan, nowMs: Long): Boolean {
        if (plan.bedMin == plan.wakeMin || plan.nights == 0) return false
        val now = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        val t = now.hour * 60 + now.minute
        val today = Schedule.bit(now.dayOfWeek)
        val yesterday = Schedule.bit(now.dayOfWeek.minus(1))
        return if (plan.wakeMin < plan.bedMin) {
            // Crosses midnight: from bedtime on the night's own day, until wake time the next morning.
            (t >= plan.bedMin && (plan.nights and today) != 0) || (t < plan.wakeMin && (plan.nights and yesterday) != 0)
        } else {
            t >= plan.bedMin && t < plan.wakeMin && (plan.nights and today) != 0
        }
    }

    /**
     * Apps Sleep mode must never cover: the phone, emergency calls and clock or alarm apps, so you can always be reached
     * and an alarm can always wake you. Plus Interlude itself. [defaultDialer] is the phone's own dialer, whatever it is.
     */
    private val ALWAYS_OPEN = setOf(
        "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer",
        "com.android.incallui", "com.samsung.android.incallui", "com.android.server.telecom",
        "com.android.emergency", "com.google.android.apps.safetyhub",
        "com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage",
        "com.oneplus.deskclock", "com.coloros.alarmclock", "com.oplus.alarmclock", "com.huawei.deskclock"
    )

    fun exempt(pkg: String, defaultDialer: String?, own: String): Boolean =
        pkg == own || pkg == defaultDialer || pkg in ALWAYS_OPEN

    /** "11:00 PM", in the phone's own time format. */
    fun timeText(minutes: Int): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(LocalTime.of(minutes / 60, minutes % 60))

    /** "Every night", or the nights: "Mon Tue Wed". */
    fun nightsLabel(mask: Int): String = if (mask == Schedule.EVERY_DAY) "Every night" else Schedule.repeatLabel(mask)

    /** "11:00 PM to 7:00 AM · Every night" */
    fun summary(plan: Plan): String = timeText(plan.bedMin) + " to " + timeText(plan.wakeMin) + " \u00b7 " + nightsLabel(plan.nights)
}
