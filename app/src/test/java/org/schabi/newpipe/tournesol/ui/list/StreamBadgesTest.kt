package org.schabi.newpipe.tournesol.ui.list

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.ui.components.items.Stream

class StreamBadgesTest {
    @Test
    fun `a stream without Tournesol data has no badges`() {
        assertFalse(hasTournesolBadges(stream()))
    }

    @Test
    fun `an unknown criterion alone shows no badge`() {
        assertFalse(hasTournesolBadges(stream(best = "unknown_criterion")))
    }

    @Test
    fun `a score shows a badge`() {
        assertTrue(hasTournesolBadges(stream(score = 42)))
    }

    @Test
    fun `a known best or worst criterion shows a badge`() {
        assertTrue(hasTournesolBadges(stream(best = "reliability")))
        assertTrue(hasTournesolBadges(stream(worst = "backfire_risk")))
    }

    private fun stream(score: Long? = null, best: String? = null, worst: String? = null) = Stream(
        type = StreamType.VIDEO_STREAM,
        tournesolScore = score,
        tournesolBestCriteria = best,
        tournesolWorstCriteria = worst
    )
}
