package org.schabi.newpipe.tournesol.ui.compare

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareHistoryOverlayCardLogicTest {
    private val booleans = listOf(false, true)

    @Test
    fun `selected highlight wins over against and alternate`() {
        for (against in booleans) {
            for (alternate in booleans) {
                assertEquals(
                    "against=$against alternate=$alternate",
                    CompareHistoryCardHighlight.SELECTED,
                    compareHistoryCardHighlight(selected = true, against = against, alternate = alternate)
                )
            }
        }
    }

    @Test
    fun `against highlight wins over alternate`() {
        for (alternate in booleans) {
            assertEquals(
                "alternate=$alternate",
                CompareHistoryCardHighlight.AGAINST,
                compareHistoryCardHighlight(selected = false, against = true, alternate = alternate)
            )
        }
    }

    @Test
    fun `alternate rows are tinted only when nothing else applies`() {
        assertEquals(
            CompareHistoryCardHighlight.ALTERNATE,
            compareHistoryCardHighlight(selected = false, against = false, alternate = true)
        )
        assertEquals(
            CompareHistoryCardHighlight.NONE,
            compareHistoryCardHighlight(selected = false, against = false, alternate = false)
        )
    }

    @Test
    fun `pulse needs a playing card that is selected or against`() {
        assertTrue(compareHistoryCardShowsPlayingPulse(playing = true, selected = true, against = false))
        assertTrue(compareHistoryCardShowsPlayingPulse(playing = true, selected = false, against = true))
        assertTrue(compareHistoryCardShowsPlayingPulse(playing = true, selected = true, against = true))
        assertFalse(compareHistoryCardShowsPlayingPulse(playing = true, selected = false, against = false))
    }

    @Test
    fun `a card that is not playing never pulses`() {
        for (selected in booleans) {
            for (against in booleans) {
                assertFalse(
                    "selected=$selected against=$against",
                    compareHistoryCardShowsPlayingPulse(playing = false, selected = selected, against = against)
                )
            }
        }
    }

    @Test
    fun `against card content is dimmed`() {
        assertEquals(0.35f, compareHistoryCardContentAlpha(against = true), 0f)
        assertEquals(1f, compareHistoryCardContentAlpha(against = false), 0f)
    }
}
