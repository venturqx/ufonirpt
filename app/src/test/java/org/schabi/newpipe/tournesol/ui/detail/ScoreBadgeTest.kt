package org.schabi.newpipe.tournesol.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreBadgeTest {
    @Test
    fun `a trusted score shows the number alone`() {
        assertEquals("85", ScoreBadge.text(hasInsufficientReason = false, score = 85))
    }

    @Test
    fun `a score with too few contributors gets a seedling`() {
        assertEquals("🌱 12", ScoreBadge.text(hasInsufficientReason = true, score = 12))
    }
}
