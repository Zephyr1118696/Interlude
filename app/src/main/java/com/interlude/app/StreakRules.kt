package com.interlude.app

/**
 * What keeps and what breaks the streak. The streak is about staying within the limits you set for your apps.
 * Tasks and routines never touch it.
 *
 * It breaks when you: go over a daily limit, open an app during sleep time, freeze interruptions,
 * raise a daily limit, or turn a daily limit off.
 */
object StreakRules {
    /** Raising a limit that is on, or turning it off, breaks the streak. Lowering it, or switching a limit on, does not. */
    fun limitChangeBreaks(old: Int?, new: Int?): Boolean = old != null && (new == null || new > old)

    /** The line shown under the streak on the day it breaks. */
    fun limitReason(groupName: String, new: Int?): String =
        if (new == null) "You turned off the daily limit for $groupName" else "You raised the daily limit for $groupName"

    /** Once today is broken there is nothing more to lose, so no more warnings until tomorrow. */
    fun canStillBreak(s: Streak): Boolean = !s.brokenToday

    /** What the user stands to lose, for warning dialogs. */
    fun loss(s: Streak): String =
        if (s.current > 0) "Your ${s.current}-day streak resets to 0 and today does not count."
        else "Today does not count toward your streak."
}
