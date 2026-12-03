package com.interlude.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** Save loading, damaged saves, and the midnight rollover. */
class PersistenceTest {
    private val utc = ZoneId.of("UTC")

    private fun roll(s: AppState, from: LocalDate, today: LocalDate) =
        DayRoll.roll(s, from, today, utc, Locale.ENGLISH)

    private fun goodSave(): JSONObject {
        val s = AppState(
            tasks = listOf(
                Task(id = 1, name = "a", cat = Cat.IMPORTANT),
                Task(id = 2, name = "b", cat = Cat.ROUTINE)
            ),
            nextId = 3, dayKey = "2024-01-01"
        )
        return stateToJson(s)
    }

    @Test
    fun cleanSaveLoadsWithNothingDropped() {
        var dropped = 0
        val s = stateFromJson(goodSave()) { dropped += it }
        assertEquals(2, s.tasks.size)
        assertEquals(0, dropped)
    }

    @Test
    fun reminderAnimationSurvivesSaveAndLoad() {
        val s = AppState(settings = Settings(reminderAnim = "pulse"))
        assertEquals("pulse", stateFromJson(stateToJson(s)).settings.reminderAnim)
    }

    @Test
    fun tickAnimationSurvivesSaveAndLoad() {
        val s = AppState(settings = Settings(tickAnim = TICK_DRAW))
        assertEquals(TICK_DRAW, stateFromJson(stateToJson(s)).settings.tickAnim)
    }

    @Test
    fun aSaveFromBeforeTheTickAnimationSettingLoadsWithTheDefault() {
        val o = stateToJson(AppState())
        o.getJSONObject("settings").remove("tickAnim")
        assertEquals(TICK_POP, stateFromJson(o).settings.tickAnim)
    }

    @Test
    fun aGapLongerThanTheKeptRoutineHistoryStillRollsEveryDay() {
        val start = LocalDate.of(2022, 1, 1)
        val days = Routine.KEEP.toInt() + 50
        val r = roll(AppState(), start, start.plusDays(days.toLong()))
        assertEquals(days, r.streak.current)
    }

    @Test
    fun oneBadTaskIsReportedNotSilentlyDropped() {
        val o = goodSave()
        o.getJSONArray("tasks").put("not an object")
        var dropped = 0
        val s = stateFromJson(o) { dropped += it }
        assertEquals(2, s.tasks.size)
        assertEquals(1, dropped)
    }

    @Test
    fun partialJsonLoadsWithDefaults() {
        val s = stateFromJson(JSONObject("{\"nextId\": 7}"))
        assertTrue(s.tasks.isEmpty())
        assertEquals(7L, s.nextId)
    }

    @Test(expected = org.json.JSONException::class)
    fun corruptJsonThrowsSoTheStoreCanRestoreTheBackup() {
        JSONObject("{ this is not json")
    }

    @Test
    fun badStreakHistoryMakesTheWholeLoadFail() {
        val o = goodSave()
        o.put("streak", JSONObject().put("history", JSONArray().put("oops")))
        val result = runCatching { stateFromJson(o) }
        assertTrue(result.isFailure)
    }

    @Test
    fun skippingThreeCleanDaysAddsThreeToTheStreak() {
        val s = AppState(streak = Streak(current = 2, best = 2))
        val r = roll(s, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 4))
        assertEquals(5, r.streak.current)
        assertEquals(5, r.streak.best)
        assertEquals(3, r.streak.history.size)
        assertTrue(r.streak.history.all { it.ok })
        assertFalse(r.streak.brokenToday)
    }

    @Test
    fun brokenFirstDayIsMissedAndLaterDaysAreJudgedOnTheirOwn() {
        // Monday broken (short freeze), back on Wednesday: Monday missed, Tuesday has no break on record.
        val monday = LocalDate.of(2024, 1, 1)
        val freezeEnd = monday.atTime(10, 0).atZone(utc).toInstant().toEpochMilli()
        val s = AppState(streak = Streak(current = 0, best = 4, brokenToday = true), freezeUntil = freezeEnd)
        val r = roll(s, monday, monday.plusDays(2))
        assertEquals(listOf(false, true), r.streak.history.map { it.ok })
        assertEquals(1, r.streak.current)
        assertEquals(4, r.streak.best)
    }

    @Test
    fun aFreezeThatRunsIntoLaterDaysBreaksThem() {
        val monday = LocalDate.of(2024, 1, 1)
        val freezeEnd = monday.plusDays(1).atTime(12, 0).atZone(utc).toInstant().toEpochMilli()
        val s = AppState(streak = Streak(current = 3, best = 3, brokenToday = true), freezeUntil = freezeEnd)
        val r = roll(s, monday, monday.plusDays(3))
        assertEquals(listOf(false, false, true), r.streak.history.map { it.ok })
        assertEquals(1, r.streak.current)
    }

    @Test
    fun rolloverResetsUsageAndRepeatingRoutines() {
        val group = Group(
            id = 5, name = "g", apps = listOf("x"), limitMin = 60,
            baseSec = 10, perTaskSec = 5, checkinMin = 5, strict = false,
            usedSec = 99L, overOpens = 2
        )
        val routine = Task(id = 1, name = "r", cat = Cat.ROUTINE, done = true)
        val s = AppState(tasks = listOf(routine), groups = listOf(group))
        val r = roll(s, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 2))
        assertEquals(0L, r.groups[0].usedSec)
        assertEquals(0, r.groups[0].overOpens)
        assertFalse(r.tasks[0].done)
    }

    @Test
    fun ganttCountsCalendarDaysAcrossDaylightSaving() {
        // New York springs forward on 2024-03-10: that local day has 23 hours.
        val ny = ZoneId.of("America/New_York")
        val start = LocalDate.of(2024, 3, 10).atStartOfDay(ny).toInstant().toEpochMilli()
        val last = LocalDate.of(2024, 3, 14).atTime(0, 30).atZone(ny).toInstant().toEpochMilli()
        // Four days later is the 14th: 5 calendar days (10, 11, 12, 13, 14).
        assertEquals(5, Gantt.days(last, start, ny))
    }
}
