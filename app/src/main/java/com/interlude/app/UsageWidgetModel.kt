package com.interlude.app

/**
 * What the App usage widget shows, decided here (not in the widget code) so it can be tested.
 * The widget shows one group: the one picked when it was added, or without a pick the one closest
 * to, or furthest past, its daily limit.
 */
object UsageWidgetModel {
    enum class Kind {
        /** The group has no daily limit. Time is only counted. */
        NO_LIMIT,
        /** Under the limit, with plenty left. */
        OK,
        /** Under the limit, but 80% or more of it is used. */
        WARN,
        /** At or past the limit. */
        OVER
    }

    /** Everything the widget needs to draw, as ready-made text and numbers. */
    class View(
        val name: String,
        val kind: Kind,
        /** How full the ring is, 0 to 1. */
        val fraction: Float,
        /** The big text in the ring: time left, time over, or time used. */
        val big: String,
        /** The small word under it: "left", "over" or "today". */
        val small: String,
        /** The line under the ring. */
        val caption: String,
        /** How many other groups there are, for a "+2" hint. */
        val more: Int,
        /** One sentence for TalkBack, since the widget is drawn from several parts. */
        val description: String
    )

    const val WARN_AT = 0.8f

    /** The group this widget shows: the one chosen when it was added, if it still exists, else [focusGroup]. */
    fun shownGroup(groups: List<Group>, chosenId: Long?): Group? =
        chosenId?.let { id -> groups.firstOrNull { it.id == id } } ?: focusGroup(groups)

    /** Over-limit groups first, then the most used part of its limit, then groups without a limit by time used. */
    fun focusGroup(groups: List<Group>): Group? =
        groups.maxWithOrNull(compareBy<Group>({ it.isOver }, { DashboardModel.usedFraction(it) ?: -1f }, { it.usedSec }))

    /** "45m", "1h", "1h 5m". Rounds up to the next minute, like the rest of the app. */
    fun compact(sec: Long): String {
        val m = (maxOf(0L, sec) + 59) / 60
        val h = m / 60
        val rest = m % 60
        return when {
            h == 0L -> "${m}m"
            rest == 0L -> "${h}h"
            else -> "${h}h ${rest}m"
        }
    }

    fun of(g: Group, groupCount: Int): View {
        val more = (groupCount - 1).coerceAtLeast(0)
        val limit = g.limitSec
        if (limit == null) {
            return View(
                g.name, Kind.NO_LIMIT, 0f, compact(g.usedSec), "today", "No daily limit", more,
                "${g.name}: ${fmtUsed(g.usedSec)} used today, no daily limit."
            )
        }
        if (g.usedSec >= limit) {
            val over = g.usedSec - limit
            return View(
                g.name, Kind.OVER, 1f, "+" + compact(over), "over", "Limit " + compact(limit), more,
                if (over < 60) "${g.name}: at the ${fmtHM(limit)} daily limit."
                else "${g.name}: over the ${fmtHM(limit)} daily limit by ${fmtHM(over)}."
            )
        }
        val frac = (g.usedSec.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
        val left = limit - g.usedSec
        return View(
            g.name, if (frac >= WARN_AT) Kind.WARN else Kind.OK, frac,
            compact(left), "left", compact(g.usedSec) + " of " + compact(limit), more,
            "${g.name}: ${fmtHM(left)} left of ${fmtHM(limit)} today."
        )
    }
}
