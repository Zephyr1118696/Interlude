package com.interlude.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The tour is pure data, so its shape can be checked without a device. */
class OnboardingTest {
    @Test
    fun tourStepsPointAtRealTargetsAndMatchTheirTabs() {
        val steps = Onboarding.tour
        assertEquals(steps.size, steps.map { it.id }.toSet().size)
        steps.forEach {
            assertTrue("${it.id} has no text", it.text.isNotBlank())
            assertTrue("${it.id} targets ${it.target}", it.target.isEmpty() || it.target.matches(Regex("ring|tab[0-4]")))
        }
        // The last step has nothing to highlight and no tab to open.
        assertEquals("", steps.last().target)
        assertNull(steps.last().tapTab)
        steps.filter { it.target.startsWith("tab") }.forEach {
            assertEquals(it.target.removePrefix("tab").toInt(), it.tapTab)
        }
    }
}
