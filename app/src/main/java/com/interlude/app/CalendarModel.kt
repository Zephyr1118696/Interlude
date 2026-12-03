package com.interlude.app

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The rules behind the Calendar day timeline, kept free of drawing code so they can be tested.
 * Every deadline is a one-hour block starting at its due time. Blocks that overlap share the width,
 * like events in a day view.
 */
object CalendarModel {
    /** How long one deadline block is on the timeline. */
    const val BLOCK_MIN = 60

    /**
     * A task's block on the day timeline. [startMin]/[endMin] are minutes since midnight (end never passes
     * midnight); [col]/[cols] place overlapping blocks side by side.
     */
    class DayBlock(val task: Task, val startMin: Int, val endMin: Int, val col: Int, val cols: Int)

    /** Important tasks due on [date] as time blocks, earliest first. */
    fun blocks(tasks: List<Task>, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<DayBlock> {
        val spans = tasks.filter { it.cat == Cat.IMPORTANT && it.due != null }
            .mapNotNull { t ->
                val due = Instant.ofEpochMilli(t.due!!).atZone(zone)
                if (due.toLocalDate() != date) null else Span(t, due.hour * 60 + due.minute)
            }
            .sortedWith(compareBy({ it.start }, { it.task.id }))
        return layOut(spans)
    }

    private class Span(val task: Task, val start: Int) {
        val end: Int get() = (start + BLOCK_MIN).coerceAtMost(24 * 60)
        var col = 0
    }

    /** Greedy columns inside each run of overlapping blocks; blocks in other runs keep the full width. */
    private fun layOut(sorted: List<Span>): List<DayBlock> {
        val out = ArrayList<DayBlock>(sorted.size)
        var i = 0
        while (i < sorted.size) {
            var clusterEnd = sorted[i].end
            var j = i + 1
            while (j < sorted.size && sorted[j].start < clusterEnd) {
                clusterEnd = maxOf(clusterEnd, sorted[j].end)
                j++
            }
            val colEnds = ArrayList<Int>()
            for (k in i until j) {
                val s = sorted[k]
                var col = colEnds.indexOfFirst { it <= s.start }
                if (col < 0) {
                    col = colEnds.size
                    colEnds.add(s.end)
                } else {
                    colEnds[col] = s.end
                }
                s.col = col
            }
            for (k in i until j) {
                val s = sorted[k]
                out.add(DayBlock(s.task, s.start, s.end, s.col, colEnds.size))
            }
            i = j
        }
        return out
    }
}
