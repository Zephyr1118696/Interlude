package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class CalendarModelTest {
    private val zone = ZoneId.of("Europe/Helsinki")
    private val date = LocalDate.of(2024, 5, 20)

    private fun task(id: Long, at: String, cat: Cat = Cat.IMPORTANT, done: Boolean = false): Task {
        val ms = LocalDateTime.parse("2024-05-20T$at").atZone(zone).toInstant().toEpochMilli()
        return Task(id = id, name = "t$id", cat = cat, done = done, due = ms)
    }

    @Test
    fun onlyImportantTasksDueOnTheDay() {
        val otherDay = LocalDateTime.parse("2024-05-21T09:00").atZone(zone).toInstant().toEpochMilli()
        val blocks = CalendarModel.blocks(
            listOf(task(1, "09:00"), task(2, "10:00", cat = Cat.OPTIONAL), task(3, "11:00").copy(due = otherDay)),
            date, zone
        )
        assertEquals(listOf(1L), blocks.map { it.task.id })
    }

    @Test
    fun aBlockStartsAtItsDueTimeAndLastsAnHour() {
        val b = CalendarModel.blocks(listOf(task(1, "09:30")), date, zone).single()
        assertEquals(9 * 60 + 30, b.startMin)
        assertEquals(10 * 60 + 30, b.endMin)
        assertEquals(0, b.col)
        assertEquals(1, b.cols)
    }

    @Test
    fun lateDeadlineStopsAtMidnight() {
        val b = CalendarModel.blocks(listOf(task(1, "23:30")), date, zone).single()
        assertEquals(23 * 60 + 30, b.startMin)
        assertEquals(24 * 60, b.endMin)
    }

    @Test
    fun overlappingBlocksShareTheWidth() {
        val blocks = CalendarModel.blocks(listOf(task(1, "09:00"), task(2, "09:30")), date, zone)
        assertEquals(listOf(0, 1), blocks.map { it.col })
        assertTrue(blocks.all { it.cols == 2 })
    }

    @Test
    fun separateBlocksKeepTheFullWidth() {
        val blocks = CalendarModel.blocks(listOf(task(1, "09:00"), task(2, "11:00")), date, zone)
        assertTrue(blocks.all { it.cols == 1 })
    }

    @Test
    fun aFreedColumnIsReusedInsideTheSameOverlap() {
        // 9-10 and 9:30-10:30 overlap; 10:15 fits back in the first column.
        val blocks = CalendarModel.blocks(
            listOf(task(1, "09:00"), task(2, "09:30"), task(3, "10:15")), date, zone
        )
        assertEquals(listOf(0, 1, 0), blocks.map { it.col })
        assertTrue(blocks.all { it.cols == 2 })
    }

    @Test
    fun doneTasksStayOnTheirDay() {
        assertEquals(1, CalendarModel.blocks(listOf(task(1, "09:00", done = true)), date, zone).size)
    }
}
