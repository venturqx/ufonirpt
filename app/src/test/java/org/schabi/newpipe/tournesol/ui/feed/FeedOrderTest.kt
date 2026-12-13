package org.schabi.newpipe.tournesol.ui.feed

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Test
import org.schabi.newpipe.database.stream.StreamWithState
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.extractor.stream.StreamType

class FeedOrderTest {
    private fun video(title: String, channel: String, hoursAgo: Long) = StreamWithState(
        StreamEntity(
            serviceId = 0,
            url = "https://example.com/$title",
            title = title,
            streamType = StreamType.VIDEO_STREAM,
            duration = 600,
            uploader = channel,
            uploadDate = OffsetDateTime.now().minusHours(hoursAgo)
        ),
        null
    )

    private val streams = listOf(
        video("busy1", "busy", 1),
        video("busy2", "busy", 2),
        video("busy3", "busy", 3),
        video("rare1", "rare", 5)
    )

    @Test
    fun `chronological keeps the database order`() {
        assertEquals(streams, FeedOrder.CHRONOLOGICAL.sort(streams))
    }

    @Test
    fun `chrono fair applies the ChronoFair ranking`() {
        assertEquals(
            listOf("busy1", "busy2", "rare1", "busy3"),
            FeedOrder.CHRONO_FAIR.sort(streams).map { it.stream.title }
        )
    }
}
