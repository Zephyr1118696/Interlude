package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TaskOrderTest {
    private fun t(id: Long, cat: Cat, done: Boolean = false, due: Long? = null) =
        Task(id = id, name = "t$id", cat = cat, done = done, due = due)

    private fun ids(l: List<Task>) = l.sortedWith(taskPriorityOrder).map { it.id }

    @Test
    fun importantBeforeRoutineBeforeOptional() {
        assertEquals(listOf(3L, 2L, 1L), ids(listOf(t(1, Cat.OPTIONAL), t(2, Cat.ROUTINE), t(3, Cat.IMPORTANT))))
    }

    @Test
    fun earliestDeadlineFirstAndNoDeadlineLast() {
        val l = listOf(t(1, Cat.IMPORTANT), t(2, Cat.IMPORTANT, due = 2000), t(3, Cat.IMPORTANT, due = 1000))
        assertEquals(listOf(3L, 2L, 1L), ids(l))
    }

    @Test
    fun doneTasksSinkBelowUnfinishedOnesWhateverTheirCategory() {
        val l = listOf(t(1, Cat.IMPORTANT, done = true), t(2, Cat.OPTIONAL), t(3, Cat.ROUTINE))
        assertEquals(listOf(3L, 2L, 1L), ids(l))
    }

    private fun routine(id: Long, hour: Int?, mask: Int = Schedule.EVERY_DAY) = Task(
        id = id, name = "r$id", cat = Cat.ROUTINE, repeatMask = mask,
        routineAt = hour?.let { LocalDate.of(2024, 1, 1).atTime(it, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
    )

    @Test
    fun routinesAreRankedByTimeOfDayAndNoTimeComesLast() {
        val l = listOf(routine(1, null), routine(2, 18), routine(3, 9), routine(4, 7, Schedule.ONCE))
        assertEquals(listOf(4L, 3L, 2L, 1L), ids(l))
    }

    @Test
    fun routineTimeDoesNotUseTheDateOfTheFirstRun() {
        // Set up on different days, but 9 AM still ranks before 6 PM.
        val early = routine(2, 9).copy(routineAt = routine(2, 9).routineAt!! + 5 * 86_400_000L)
        assertEquals(listOf(2L, 1L), ids(listOf(routine(1, 18), early)))
    }

    @Test
    fun sameRankKeepsOldestFirst() {
        assertEquals(listOf(1L, 2L, 3L), ids(listOf(t(3, Cat.ROUTINE), t(1, Cat.ROUTINE), t(2, Cat.ROUTINE))))
    }

    @Test
    fun tickedSinceSeesOnlyTasksThatJustBecameDone() {
        val before = mapOf(1L to false, 2L to true)
        assertTrue(tickedSince(before, listOf(t(1, Cat.IMPORTANT, done = true), t(2, Cat.ROUTINE, done = true))))
        // Already done before, unticked, brand new, or removed: none of those is a tick.
        assertFalse(tickedSince(before, listOf(t(1, Cat.IMPORTANT), t(2, Cat.ROUTINE, done = true))))
        assertFalse(tickedSince(before, listOf(t(3, Cat.IMPORTANT, done = true))))
        assertFalse(tickedSince(before, emptyList()))
    }
}
