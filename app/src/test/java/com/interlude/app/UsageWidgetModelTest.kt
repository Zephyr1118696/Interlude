package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageWidgetModelTest {
    private fun group(id: Long, name: String, limitMin: Int?, usedMin: Int) = Group(
        id = id, name = name, apps = emptyList(), limitMin = limitMin,
        baseSec = 5, perTaskSec = 5, checkinMin = 10, strict = false, usedSec = usedMin * 60L
    )

    @Test
    fun compactTextRoundsUpAndDropsEmptyParts() {
        assertEquals("0m", UsageWidgetModel.compact(0))
        assertEquals("1m", UsageWidgetModel.compact(1))
        assertEquals("45m", UsageWidgetModel.compact(45 * 60L))
        assertEquals("1h", UsageWidgetModel.compact(3600))
        assertEquals("1h 5m", UsageWidgetModel.compact(65 * 60L))
    }

    @Test
    fun underTheLimitShowsTimeLeft() {
        val v = UsageWidgetModel.of(group(1, "Social", 60, 35), 1)
        assertEquals(UsageWidgetModel.Kind.OK, v.kind)
        assertEquals("25m", v.big)
        assertEquals("left", v.small)
        assertEquals("35m of 1h", v.caption)
        assertEquals(35f / 60f, v.fraction, 0.001f)
        assertEquals(0, v.more)
    }

    @Test
    fun closeToTheLimitWarns() {
        assertEquals(UsageWidgetModel.Kind.WARN, UsageWidgetModel.of(group(1, "Social", 60, 48), 1).kind)
        assertEquals(UsageWidgetModel.Kind.OK, UsageWidgetModel.of(group(1, "Social", 60, 47), 1).kind)
    }

    @Test
    fun overTheLimitShowsHowFarOver() {
        val v = UsageWidgetModel.of(group(1, "Social", 60, 72), 3)
        assertEquals(UsageWidgetModel.Kind.OVER, v.kind)
        assertEquals("+12m", v.big)
        assertEquals("over", v.small)
        assertEquals("Limit 1h", v.caption)
        assertEquals(1f, v.fraction, 0f)
        assertEquals(2, v.more)
    }

    @Test
    fun noLimitShowsTimeUsed() {
        val v = UsageWidgetModel.of(group(1, "Games", null, 90), 1)
        assertEquals(UsageWidgetModel.Kind.NO_LIMIT, v.kind)
        assertEquals("1h 30m", v.big)
        assertEquals("today", v.small)
        assertEquals("No daily limit", v.caption)
    }

    @Test
    fun theGroupClosestToItsLimitIsTheOneShown() {
        val calm = group(1, "Calm", 60, 10)
        val close = group(2, "Close", 60, 50)
        val unlimited = group(3, "Free", null, 500)
        assertEquals("Close", UsageWidgetModel.focusGroup(listOf(calm, close, unlimited))?.name)
    }

    @Test
    fun aGroupOverItsLimitBeatsOneThatIsMerelyClose() {
        val over = group(1, "Over", 30, 40)
        val close = group(2, "Close", 60, 59)
        assertEquals("Over", UsageWidgetModel.focusGroup(listOf(close, over))?.name)
    }

    @Test
    fun noGroupsMeansNothingToShow() {
        assertNull(UsageWidgetModel.focusGroup(emptyList()))
    }

    @Test
    fun theChosenGroupIsShownIfItStillExists() {
        val calm = group(1, "Calm", 60, 10)
        val close = group(2, "Close", 60, 59)
        assertEquals("Calm", UsageWidgetModel.shownGroup(listOf(calm, close), 1L)?.name)
    }

    @Test
    fun aChosenGroupThatIsGoneFallsBackToTheClosestOne() {
        val calm = group(1, "Calm", 60, 10)
        val close = group(2, "Close", 60, 59)
        assertEquals("Close", UsageWidgetModel.shownGroup(listOf(calm, close), 99L)?.name)
        assertEquals("Close", UsageWidgetModel.shownGroup(listOf(calm, close), null)?.name)
        assertNull(UsageWidgetModel.shownGroup(emptyList(), 1L))
    }
}
