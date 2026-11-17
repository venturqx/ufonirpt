package org.schabi.newpipe.tournesol.ui.compare

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareComparisonRowLogicTest {
    @Test
    fun `negative score marks the left video as winner`() {
        for (score in listOf(-1, -65, Int.MIN_VALUE)) {
            assertTrue("$score", comparisonLeftWins(score))
            assertFalse("$score", comparisonRightWins(score))
        }
    }

    @Test
    fun `positive score marks the right video as winner`() {
        for (score in listOf(1, 65, Int.MAX_VALUE)) {
            assertTrue("$score", comparisonRightWins(score))
            assertFalse("$score", comparisonLeftWins(score))
        }
    }

    @Test
    fun `a tie has no winner`() {
        assertFalse(comparisonLeftWins(0))
        assertFalse(comparisonRightWins(0))
    }

    @Test
    fun `a missing score has no winner`() {
        assertFalse(comparisonLeftWins(null))
        assertFalse(comparisonRightWins(null))
    }
}
