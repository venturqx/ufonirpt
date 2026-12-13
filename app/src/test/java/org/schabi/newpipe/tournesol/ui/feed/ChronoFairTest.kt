package org.schabi.newpipe.tournesol.ui.feed

import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.schabi.newpipe.database.stream.StreamWithState
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.extractor.stream.StreamType

class ChronoFairTest {
    private val now = OffsetDateTime.of(2026, 12, 13, 12, 0, 0, 0, ZoneOffset.UTC)

    private fun video(title: String, channel: String, hoursAgo: Long?) = StreamWithState(
        StreamEntity(
            serviceId = 0,
            url = "https://example.com/$title",
            title = title,
            streamType = StreamType.VIDEO_STREAM,
            duration = 600,
            uploader = channel,
            uploaderUrl = "https://example.com/c/$channel",
            uploadDate = hoursAgo?.let { now.minusHours(it) }
        ),
        null
    )

    private fun titles(list: List<StreamWithState>) = list.map { it.stream.title }

    @Test
    fun `a prolific channel does not bury a rare one`() {
        val streams = listOf(
            video("busy1", "busy", 2),
            video("busy2", "busy", 5),
            video("busy3", "busy", 8),
            video("busy4", "busy", 20),
            video("rare1", "rare", 12)
        )

        assertEquals(
            listOf("busy1", "busy2", "rare1", "busy3", "busy4"),
            titles(ChronoFair.rank(streams, now))
        )
    }

    @Test
    fun `with one video per channel the order stays chronological`() {
        val streams = listOf(video("a", "a", 1), video("b", "b", 3), video("c", "c", 7))

        assertEquals(listOf("a", "b", "c"), titles(ChronoFair.rank(streams, now)))
    }

    @Test
    fun `undated and upcoming videos stay on top`() {
        val streams = listOf(
            video("undated", "a", null),
            video("upcoming", "b", -5),
            video("old", "c", 30)
        )

        assertEquals(listOf("undated", "upcoming", "old"), titles(ChronoFair.rank(streams, now)))
    }
}
