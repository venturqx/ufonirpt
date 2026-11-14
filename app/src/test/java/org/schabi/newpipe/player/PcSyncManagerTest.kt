package org.schabi.newpipe.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.VideoStream

class PcSyncManagerTest {
    private fun stream(
        resolution: String,
        deliveryMethod: DeliveryMethod = DeliveryMethod.PROGRESSIVE_HTTP,
        isUrl: Boolean = true
    ): VideoStream = VideoStream.Builder()
        .setId(Stream.ID_UNKNOWN)
        .setContent(resolution, isUrl)
        .setDeliveryMethod(deliveryMethod)
        .setIsVideoOnly(true)
        .setResolution(resolution)
        .build()

    private fun pick(vararg streams: VideoStream): String? {
        val method = PcSyncManager::class.java.getDeclaredMethod("pickStreamUrl", List::class.java)
        method.isAccessible = true
        return method.invoke(null, streams.toList()) as String?
    }

    @Test
    fun `picks the highest resolution that does not exceed 1080p`() {
        assertEquals("1080p", pick(stream("720p"), stream("2160p"), stream("1080p"), stream("1440p")))
    }

    @Test
    fun `picks the highest resolution when all are below 1080p`() {
        assertEquals("720p", pick(stream("360p"), stream("720p"), stream("480p")))
    }

    @Test
    fun `picks the lowest resolution when all exceed 1080p`() {
        assertEquals("1440p", pick(stream("2160p"), stream("1440p"), stream("4320p")))
    }

    @Test
    fun `reads the height from a resolution with a frame rate suffix`() {
        assertEquals("1080p60", pick(stream("720p"), stream("1080p60"), stream("1440p60")))
    }

    @Test
    fun `a known resolution wins over an unreadable one`() {
        assertEquals("360p", pick(stream(""), stream("360p"), stream("unknown")))
    }

    @Test
    fun `ignores streams that are not progressive urls`() {
        assertEquals(
            "480p",
            pick(
                stream("1080p", deliveryMethod = DeliveryMethod.DASH),
                stream("720p", isUrl = false),
                stream("480p")
            )
        )
    }

    @Test
    fun `returns null when there is no progressive stream`() {
        assertNull(pick(stream("1080p", deliveryMethod = DeliveryMethod.HLS)))
        assertNull(pick())
    }
}
