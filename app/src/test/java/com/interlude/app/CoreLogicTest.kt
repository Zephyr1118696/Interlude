package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun streakCountsConsecutiveDoneDays() {
        val today = LocalDate.of(2024, 1, 10)
        val since = today.minusDays(2).toEpochDay()
        val t = task(
            done = true,
            doneDays = listOf(today.minusDays(1).toEpochDay(), today.minusDays(2).toEpochDay()),
            start = at(today.minusDays(2), 8)
        )
        assertEquals(3, Routine.streak(listOf(t), today.toEpochDay(), since))
    }

    @Test
    fun streakStopsAtAMissedDay() {
        val today = LocalDate.of(2024, 1, 10)
        val since = today.minusDays(3).toEpochDay()
        val t = task(
            done = true,
            doneDays = listOf(today.minusDays(1).toEpochDay()),
            start = at(today.minusDays(3), 8)
        )
        assertEquals(2, Routine.streak(listOf(t), today.toEpochDay(), since))
    }

    @Test
    fun ganttDaysClampToTheAllowedRange() {
        val dayStart = at(LocalDate.of(2024, 1, 1), 0)
        assertEquals(Gantt.MIN_DAYS, Gantt.days(dayStart + 24L * 3_600_000L, dayStart))
        assertEquals(Gantt.MAX_DAYS, Gantt.days(dayStart + 40L * 24L * 3_600_000L, dayStart))
    }
}