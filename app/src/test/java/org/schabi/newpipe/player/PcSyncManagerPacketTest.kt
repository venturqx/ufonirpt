package org.schabi.newpipe.player

import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.Player.DISCONTINUITY_REASON_AUTO_TRANSITION
import com.google.android.exoplayer2.Player.DISCONTINUITY_REASON_REMOVE
import com.google.android.exoplayer2.Player.DISCONTINUITY_REASON_SEEK
import com.google.android.exoplayer2.Player.Events
import com.google.android.exoplayer2.Player.PositionInfo
import com.google.android.exoplayer2.Player.STATE_BUFFERING
import com.google.android.exoplayer2.Player.STATE_READY
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.Optional
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.MockedConstruction
import org.mockito.MockedStatic
import org.mockito.Mockito
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.schabi.newpipe.InMemoryPrefs
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.extractor.stream.VideoStream
import org.schabi.newpipe.player.mediaitem.MediaItemTag

class PcSyncManagerPacketTest {
    /** Runs tasks immediately, so that packets are sent before the call under test returns. */
    private class DirectExecutor : AbstractExecutorService() {
        private var shutdown = false

        override fun execute(command: Runnable) = command.run()

        override fun shutdown() {
            shutdown = true
        }

        override fun shutdownNow(): List<Runnable> = emptyList<Runnable>().also { shutdown = true }

        override fun isShutdown() = shutdown

        override fun isTerminated() = shutdown

        override fun awaitTermination(timeout: Long, unit: TimeUnit) = true
    }

    private class SentPacket(val json: JSONObject, val host: String, val port: Int)

    private val sent = mutableListOf<SentPacket>()
    private val prefs = InMemoryPrefs()
    private val executor = DirectExecutor()
    private val player = mock(Player::class.java)
    private val exoPlayer = mock(ExoPlayer::class.java)
    private var currentInfo: StreamInfo? = null

    private lateinit var statics: List<MockedStatic<*>>
    private lateinit var constructions: List<MockedConstruction<*>>
    private lateinit var handlers: MockedConstruction<Handler>
    private lateinit var manager: PcSyncManager

    @Before
    fun setUp() {
        val tags = Mockito.mockStatic(MediaItemTag::class.java)
        tags.`when`<Optional<MediaItemTag>> { MediaItemTag.from(any()) }.thenAnswer {
            val tag = mock(MediaItemTag::class.java)
            `when`(tag.maybeStreamInfo).thenReturn(Optional.ofNullable(currentInfo))
            Optional.of(tag)
        }
        val executors = Mockito.mockStatic(Executors::class.java)
        executors.`when`<Any> { Executors.newSingleThreadExecutor() }.thenReturn(executor)
        statics = listOf(
            tags,
            executors,
            Mockito.mockStatic(Looper::class.java),
            Mockito.mockStatic(Log::class.java)
        )

        handlers = Mockito.mockConstruction(Handler::class.java)
        constructions = listOf(
            handlers,
            Mockito.mockConstruction(DatagramSocket::class.java),
            Mockito.mockConstruction(DatagramPacket::class.java) { _, context ->
                val data = context.arguments()[0] as ByteArray
                val address = context.arguments()[2] as InetAddress
                sent += SentPacket(
                    JSONObject(String(data, Charsets.UTF_8)),
                    address.hostAddress.orEmpty(),
                    context.arguments()[3] as Int
                )
            }
        )

        `when`(player.prefs).thenReturn(prefs)
        `when`(player.exoPlayer).thenReturn(exoPlayer)
        `when`(player.playbackSpeed).thenReturn(1.0f)
        `when`(exoPlayer.playbackState).thenReturn(STATE_READY)
        manager = PcSyncManager(player)
        manager.setHost("192.0.2.7")
    }

    @After
    fun tearDown() {
        constructions.forEach { it.close() }
        statics.forEach { it.close() }
    }

    private fun videoStream(resolution: String) = VideoStream.Builder()
        .setId(Stream.ID_UNKNOWN)
        .setContent("https://stream.example/$resolution", true)
        .setDeliveryMethod(DeliveryMethod.PROGRESSIVE_HTTP)
        .setIsVideoOnly(true)
        .setResolution(resolution)
        .build()

    private fun streamInfo(
        id: String,
        videoOnlyStreams: List<VideoStream> = emptyList(),
        videoStreams: List<VideoStream> = emptyList()
    ) = StreamInfo(0, "https://page.example/$id", "https://page.example/$id", StreamType.VIDEO_STREAM, id, "Title $id", 0)
        .also {
            it.videoOnlyStreams = videoOnlyStreams
            it.videoStreams = videoStreams
        }

    private fun enableWith(info: StreamInfo? = streamInfo("a", listOf(videoStream("720p")))) {
        currentInfo = info
        manager.setEnabled(true)
    }

    private fun types() = sent.map { it.json.getString("type") }

    /** The task that the manager scheduled on its handler with the given delay. */
    private fun scheduled(delayMillis: Long): Runnable {
        val captor = ArgumentCaptor.forClass(Runnable::class.java)
        Mockito.verify(handlers.constructed().single(), Mockito.atLeastOnce())
            .postDelayed(captor.capture(), eq(delayMillis))
        return captor.value
    }

    private fun discontinuity(reason: Int) = manager.onPositionDiscontinuity(
        mock(PositionInfo::class.java),
        mock(PositionInfo::class.java),
        reason
    )

    // Load

    @Test
    fun `enabling sends the current stream to the configured host`() {
        `when`(player.playWhenReady).thenReturn(true)
        `when`(player.playbackSpeed).thenReturn(1.5f)
        `when`(exoPlayer.currentPosition).thenReturn(42_000L)

        enableWith(streamInfo("a", listOf(videoStream("720p"), videoStream("1080p"))))

        val packet = sent.single()
        assertEquals("192.0.2.7", packet.host)
        assertEquals(44555, packet.port)
        assertEquals("load", packet.json.getString("type"))
        assertEquals("https://stream.example/1080p", packet.json.getString("url"))
        assertEquals("https://page.example/a", packet.json.getString("page_url"))
        assertEquals("Title a", packet.json.getString("title"))
        assertTrue(packet.json.getBoolean("playing"))
        assertEquals(42_000L, packet.json.getLong("position_ms"))
        assertEquals(1.5, packet.json.getDouble("speed"), 0.0)
        assertTrue(packet.json.getString("user_agent").isNotBlank())
    }

    @Test
    fun `falls back to a stream with audio, then to the page url`() {
        enableWith(streamInfo("a", videoStreams = listOf(videoStream("360p"))))
        manager.setEnabled(false)
        enableWith(streamInfo("b"))

        assertEquals("https://stream.example/360p", sent.first().json.getString("url"))
        assertEquals("https://page.example/b", sent.last().json.getString("url"))
    }

    @Test
    fun `the load packet is repeated once in case it got lost`() {
        enableWith()

        scheduled(delayMillis = 400).run()

        assertEquals(listOf("load", "load"), types())
        assertEquals(sent[0].json.getString("url"), sent[1].json.getString("url"))
    }

    @Test
    fun `player events send a load packet only when the stream changed`() {
        enableWith()

        manager.onEvents(exoPlayer, mock(Events::class.java))
        currentInfo = streamInfo("b")
        manager.onEvents(exoPlayer, mock(Events::class.java))

        assertEquals(listOf("load", "load"), types())
        assertEquals("https://page.example/b", sent.last().json.getString("page_url"))
    }

    @Test
    fun `enabling without a stream waits for the first one`() {
        enableWith(null)
        assertTrue(sent.isEmpty())

        currentInfo = streamInfo("a")
        manager.onEvents(exoPlayer, mock(Events::class.java))

        assertEquals(listOf("load"), types())
    }

    // State, seek and heartbeat

    @Test
    fun `play and pause send the state`() {
        enableWith()
        `when`(exoPlayer.currentPosition).thenReturn(5_000L)

        manager.onIsPlayingChanged(true)
        manager.onIsPlayingChanged(false)

        assertEquals(listOf("load", "state", "state"), types())
        assertTrue(sent[1].json.getBoolean("playing"))
        assertFalse(sent[2].json.getBoolean("playing"))
        assertEquals(5_000L, sent[1].json.getLong("position_ms"))
    }

    @Test
    fun `a speed change sends the state with the new speed`() {
        enableWith()
        `when`(player.playbackSpeed).thenReturn(2.0f)
        `when`(player.isPlaying).thenReturn(true)

        manager.onPlaybackParametersChanged(PlaybackParameters(2.0f))

        assertEquals("state", sent.last().json.getString("type"))
        assertEquals(2.0, sent.last().json.getDouble("speed"), 0.0)
        assertTrue(sent.last().json.getBoolean("playing"))
    }

    @Test
    fun `a seek sends the new position`() {
        enableWith()
        `when`(exoPlayer.currentPosition).thenReturn(90_000L)

        discontinuity(DISCONTINUITY_REASON_SEEK)

        assertEquals("seek", sent.last().json.getString("type"))
        assertEquals(90_000L, sent.last().json.getLong("position_ms"))
    }

    @Test
    fun `moving to another stream does not send a seek`() {
        enableWith()

        discontinuity(DISCONTINUITY_REASON_AUTO_TRANSITION)
        discontinuity(DISCONTINUITY_REASON_REMOVE)

        assertEquals(listOf("load"), types())
    }

    @Test
    fun `an unknown position is sent as zero`() {
        enableWith()
        `when`(exoPlayer.currentPosition).thenReturn(-1L)

        manager.onIsPlayingChanged(true)

        assertEquals(0L, sent.last().json.getLong("position_ms"))
    }

    @Test
    fun `the heartbeat is sent while the player is ready and schedules the next one`() {
        enableWith()
        `when`(exoPlayer.isPlaying).thenReturn(true)

        scheduled(delayMillis = 2000).run()

        assertEquals("heartbeat", sent.last().json.getString("type"))
        assertTrue(sent.last().json.getBoolean("playing"))
        Mockito.verify(handlers.constructed().single(), Mockito.times(2))
            .postDelayed(any(), eq(2000L))
    }

    @Test
    fun `no heartbeat is sent while buffering`() {
        enableWith()
        `when`(exoPlayer.playbackState).thenReturn(STATE_BUFFERING)

        scheduled(delayMillis = 2000).run()

        assertEquals(listOf("load"), types())
    }

    // Disabling

    @Test
    fun `disabling sends stop and then stays silent`() {
        enableWith()
        val heartbeat = scheduled(delayMillis = 2000)
        val repeatedLoad = scheduled(delayMillis = 400)

        manager.setEnabled(false)
        manager.onIsPlayingChanged(true)
        manager.onEvents(exoPlayer, mock(Events::class.java))
        manager.onPlaybackParametersChanged(PlaybackParameters(2.0f))
        discontinuity(DISCONTINUITY_REASON_SEEK)
        heartbeat.run()
        repeatedLoad.run()

        assertEquals(listOf("load", "stop"), types())
        assertFalse(manager.isEnabled)
        assertTrue(executor.isShutdown)
        Mockito.verify(handlers.constructed().single()).removeCallbacks(heartbeat)
        Mockito.verify(handlers.constructed().single(), Mockito.atLeastOnce()).removeCallbacks(repeatedLoad)
    }

    @Test
    fun `nothing is sent before it is enabled`() {
        currentInfo = streamInfo("a")

        manager.onIsPlayingChanged(true)
        manager.onEvents(exoPlayer, mock(Events::class.java))

        assertTrue(sent.isEmpty())
        assertFalse(manager.isEnabled)
    }

    @Test
    fun `enabling again sends the stream again`() {
        enableWith()
        manager.setEnabled(false)

        manager.setEnabled(true)
        manager.setEnabled(true)

        assertEquals(listOf("load", "stop", "load"), types())
    }

    // Host

    @Test
    fun `the host defaults to the broadcast address`() {
        prefs.values.clear()

        assertEquals("255.255.255.255", manager.host)
    }

    @Test
    fun `the host is trimmed and a blank one resets to the default`() {
        manager.setHost("  192.0.2.9 ")
        assertEquals("192.0.2.9", manager.host)

        manager.setHost("   ")
        assertEquals(PcSyncManager.DEFAULT_HOST, manager.host)
    }
}
