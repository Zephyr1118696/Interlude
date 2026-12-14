package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CoreLogicTest {
    private val zone = ZoneId.systemDefault()

    private fun at(date: LocalDate, hour: Int, minute: Int = 0): Long =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun task(
        cat: Cat = Cat.ROUTINE,
        done: Boolean = false,
        due: Long? = null,
        routineAt: Long? = null,
        repeatMask: Int = Schedule.EVERY_DAY,
        doneDays: List<Long> = emptyList(),
        start: Long? = null,
        startBy: Long? = null
    ) = Task(
        id = 1, name = "t", cat = cat, done = done, due = due,
        routineAt = routineAt, repeatMask = repeatMask, doneDays = doneDays, start = start, startBy = startBy
    )

    @Test
    fun weeklyRoutineOnlyComesUpOnItsDays() {
        val monday = LocalDate.of(2024, 1, 1)
        val t = task(routineAt = at(monday, 9), repeatMask = Schedule.bit(java.time.DayOfWeek.MONDAY))
        assertTrue(Schedule.occursOn(t, monday.toEpochDay()))
        assertFalse(Schedule.occursOn(t, monday.plusDays(1).toEpochDay()))
    }

    @Test
    fun oneTimeRoutineStopsComingUpWhenDone() {
        val day = LocalDate.of(2024, 1, 1)
        val t = task(routineAt = at(day, 9), repeatMask = Schedule.ONCE)
        assertTrue(Schedule.occursOn(t, day.toEpochDay()))
        assertFalse(Schedule.occursOn(t.copy(done = true), day.toEpochDay()))
    }

    @Test
    fun routineCountsOnlyAfterItsTime() {
        val day = LocalDate.of(2024, 1, 1)
        val t = task(routineAt = at(day, 9), repeatMask = Schedule.EVERY_DAY)
        assertFalse(Schedule.counts(t, at(day, 8)))
        assertTrue(Schedule.counts(t, at(day, 10)))
        assertFalse(Schedule.counts(t.copy(done = true), at(day, 10)))
    }

    @Test
    fun importantTaskCountsOnlyAfterStartBy() {
        val day = LocalDate.of(2024, 1, 1)
        val t = task(cat = Cat.IMPORTANT, due = at(day, 18), startBy = at(day, 12), start = at(day, 8))
        assertTrue(Schedule.counts(t, at(day, 13)))
        assertFalse(Schedule.counts(t, at(day, 11)))
    }

    @Test
    fun sleepWindowCrossesMidnight() {
        val plan = Sleep.Plan(23 * 60, 7 * 60, Schedule.EVERY_DAY)
        val monday = LocalDate.of(2024, 1, 1)
        assertTrue(Sleep.isActive(plan, at(monday, 23, 30)))
        assertTrue(Sleep.isActive(plan, at(monday.plusDays(1), 6, 30)))
        assertFalse(Sleep.isActive(plan, at(monday.plusDays(1), 12)))
    }

    @Test
    fun quickReturnNeedsAnUnlockedUnexpiredGroup() {
        assertTrue(isQuickReturn(unlocked = true, checkinMin = 10, groupOver = false, awayMs = 9 * MIN_MS))
        assertFalse(isQuickReturn(true, 10, false, 10 * MIN_MS))
        assertFalse(isQuickReturn(false, 10, false, MIN_MS))
        assertFalse(isQuickReturn(true, 0, false, MIN_MS))
        assertFalse(isQuickReturn(true, 10, true, MIN_MS))
    }

    @Test
    fun overLimitWaitsDoubleAndStopAtTheCap() {
        assertEquals(2, overMult(0))
        assertEquals(4, overMult(1))
        assertEquals(1024, overMult(9))
        assertEquals(1024, overMult(99))
    }

    @Test
    fun waitAddsTimeForEachCountedTask() {
        val day = LocalDate.of(2024, 1, 1)
        val g = Group(1, "g", emptyList(), null, baseSec = 5, perTaskSec = 7, checkinMin = 10, strict = false)
        assertEquals(5, AppState(groups = listOf(g)).rawWaitSec(g, at(day, 10)))
        val important = task(cat = Cat.IMPORTANT, due = at(day, 18), startBy = at(day, 9))
        assertEquals(12, AppState(tasks = listOf(important), groups = listOf(g)).rawWaitSec(g, at(day, 10)))
        assertEquals(5, AppState(tasks = listOf(important), groups = listOf(g)).rawWaitSec(g, at(day, 8)))
    }

    @Test
    fun reminderFallsBackToTheDeadlineWhenThereIsNoTimeLeft() {
        val now = 1_700_000_000_000L
        val due = now + 120 * MIN_MS
        assertEquals(due - 60 * MIN_MS, Store.computeRemind(due, 60, now))
        assertEquals(due, Store.computeRemind(due, 60, now + 90 * MIN_MS))
        assertNull(Store.computeRemind(null, 60, now))
        assertNull(Store.computeRemind(due, null, now))
        assertNull(Store.computeRemind(now, 60, now))
    }

    @Test
    fun ganttDaysClampToTheAllowedRange() {
        val dayStart = at(LocalDate.of(2024, 1, 1), 0)
        assertEquals(Gantt.MIN_DAYS, Gantt.days(dayStart + 24L * 3_600_000L, dayStart))
        assertEquals(Gantt.MAX_DAYS, Gantt.days(dayStart + 40L * 24L * 3_600_000L, dayStart))
    }
}