package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakRulesTest {
    @Test
    fun raisingALimitBreaksTheStreak() {
        assertTrue(StreakRules.limitChangeBreaks(60, 65))
        assertTrue(StreakRules.limitChangeBreaks(60, 120))
    }

    @Test
    fun turningALimitOffBreaksTheStreak() {
        assertTrue(StreakRules.limitChangeBreaks(60, null))
    }

    @Test
    fun loweringKeepingOrSwitchingALimitOnDoesNot() {
        assertFalse(StreakRules.limitChangeBreaks(60, 55))
        assertFalse(StreakRules.limitChangeBreaks(60, 60))
        assertFalse(StreakRules.limitChangeBreaks(null, 60))
        assertFalse(StreakRules.limitChangeBreaks(null, null))
    }

    @Test
    fun noMoreWarningsOnceTodayIsAlreadyBroken() {
        assertTrue(StreakRules.canStillBreak(Streak(current = 5)))
        assertFalse(StreakRules.canStillBreak(Streak(current = 0, brokenToday = true)))
    }

    @Test
    fun theWarningSaysWhatIsAtStake() {
        assertEquals("Your 1-day streak resets to 0 and today does not count.", StreakRules.loss(Streak(current = 1)))
        assertEquals("Your 12-day streak resets to 0 and today does not count.", StreakRules.loss(Streak(current = 12)))
        assertEquals("Today does not count toward your streak.", StreakRules.loss(Streak(current = 0)))
    }

    @Test
    fun theReasonNamesTheGroupAndWhatHappened() {
        assertEquals("You raised the daily limit for Social", StreakRules.limitReason("Social", 90))
        assertEquals("You turned off the daily limit for Social", StreakRules.limitReason("Social", null))
    }
}
