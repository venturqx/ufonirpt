package org.schabi.newpipe.tournesol.ui.compare

import java.time.OffsetDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.tournesol.COMPACT_MAIN_CRITERION_ID
import org.schabi.newpipe.tournesol.CompareScoreStore

class RateLaterTest {
    private val rig = CompareRig()
    private val state get() = rig.state

    private val t1 = OffsetDateTime.parse("2024-01-01T00:00:00Z")
    private val t2 = OffsetDateTime.parse("2024-02-01T00:00:00Z")
    private val t3 = OffsetDateTime.parse("2024-03-01T00:00:00Z")
    private val t4 = OffsetDateTime.parse("2024-04-01T00:00:00Z")

    @After
    fun tearDown() {
        rig.close()
    }

    private fun shownUrls() = state.historyEntries.map { it.streamEntity.url }

    private fun firstFormatEntry(uid: String, url: String) = """{"uid":"$uid","serviceId":0,"url":"$url","title":"title","streamType":"VIDEO_STREAM","duration":60,""" +
        """"uploader":"uploader","thumbnailUrl":null,"flaggedAt":${t4.toInstant().toEpochMilli()}}"""

    @Test
    fun `a flagged video goes above newer history entries`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2), historyEntry(URL_C, 3, t3)))

        assertEquals(listOf(URL_A, URL_C, URL_B), shownUrls())
        assertEquals(1L, state.historyEntries.first().streamId)
    }

    @Test
    fun `the most recently flagged video comes first`() {
        rig.rateLater.flag(UID_B, streamEntity(URL_B), t3)
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2), historyEntry(URL_C, 3, t3)))

        assertEquals(listOf(URL_A, URL_B, URL_C), shownUrls())
    }

    @Test
    fun `a flagged video missing from history is still listed`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        rig.historyChanged(listOf(historyEntry(URL_B, 2, t2)))

        assertEquals(listOf(URL_A, URL_B), shownUrls())
        assertTrue(state.historyEntries.first().streamId < 0)
    }

    @Test
    fun `a flagged current video stays out of the list`() {
        rig.close()
        val videoRig = CompareRig(videoRef(URL_A))
        videoRig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        videoRig.historyChanged(listOf(historyEntry(URL_B, 2, t2)))

        assertEquals(listOf(URL_B), videoRig.state.historyEntries.map { it.streamEntity.url })
        videoRig.close()
    }

    @Test
    fun `comparing a flagged video unflags both sides and it falls back to its history spot`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)
        rig.rateLater.flag(UID_C, streamEntity(URL_C), t4)
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))
        rig.selectPair(PAIR_AB)
        rig.deliver()

        rig.submitCriterion(COMPACT_MAIN_CRITERION_ID, 30) {}
        rig.deliver()

        assertFalse(rig.rateLater.isFlagged(UID_A))
        assertTrue(rig.rateLater.isFlagged(UID_C))
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))
        assertEquals(listOf(URL_C, URL_B, URL_A), shownUrls())
    }

    @Test
    fun `only flagged entries are marked pinned`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))

        assertEquals(listOf(true, false), state.historyEntries.map(state::isPinned))
    }

    @Test
    fun `a flagged current video is marked pinned`() {
        rig.close()
        val videoRig = CompareRig(videoRef(URL_A))
        videoRig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        videoRig.historyChanged(listOf(historyEntry(URL_B, 2, t2)))

        assertTrue(videoRig.state.isPinned(videoRig.state.currentEntry))
        videoRig.close()
    }

    @Test
    fun `unpinning drops the flag`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        rig.controller.unpin(state.historyEntries.single())

        assertFalse(rig.rateLater.isFlagged(UID_A))
    }

    @Test
    fun `pinning flags the video`() {
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        rig.controller.pin(state.historyEntries.single())

        assertTrue(rig.rateLater.isFlagged(UID_A))
    }

    @Test
    fun `a note on an unflagged video flags it`() {
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        rig.controller.setNote(state.historyEntries.single(), "why")

        assertTrue(rig.rateLater.isFlagged(UID_A))
        assertEquals("why", rig.rateLater.noteOf(UID_A))
    }

    @Test
    fun `an empty note on an unflagged video changes nothing`() {
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        rig.controller.setNote(state.historyEntries.single(), "")

        assertTrue(rig.rateLater.entries().isEmpty())
    }

    @Test
    fun `editing a note keeps an inactive bookmark inactive`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)
        rig.rateLater.unflag(UID_A)
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        rig.controller.setNote(state.historyEntries.single(), "why")

        assertFalse(rig.rateLater.isFlagged(UID_A))
        assertEquals("why", rig.rateLater.noteOf(UID_A))
    }

    @Test
    fun `unpinning keeps the video as an inactive bookmark`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))

        rig.controller.unpin(state.historyEntries.first())
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))

        assertEquals(listOf(URL_B, URL_A), shownUrls())
        assertEquals(listOf(false, false), state.historyEntries.map(state::isPinned))
        assertEquals(listOf(false, true), state.historyEntries.map(state::isBookmarked))
    }

    @Test
    fun `comparing keeps the video as an inactive bookmark`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))
        rig.selectPair(PAIR_AB)
        rig.deliver()

        rig.submitCriterion(COMPACT_MAIN_CRITERION_ID, 30) {}
        rig.deliver()
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))

        assertEquals(1, rig.rateLater.entries().size)
        assertFalse(rig.rateLater.entries().single().active)
        assertEquals(listOf(false, true), state.historyEntries.map(state::isBookmarked))
    }

    @Test
    fun `an inactive bookmark missing from history is listed at its flag date`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t2)
        rig.rateLater.unflag(UID_A)

        rig.historyChanged(listOf(historyEntry(URL_B, 2, t1), historyEntry(URL_C, 3, t3)))

        assertEquals(listOf(URL_C, URL_A, URL_B), shownUrls())
        assertEquals(listOf(false, true, false), state.historyEntries.map(state::isBookmarked))
    }

    @Test
    fun `deleting a bookmark forgets it`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)
        rig.rateLater.unflag(UID_A)
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        rig.controller.deleteBookmark(state.historyEntries.single())
        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1)))

        assertTrue(rig.rateLater.entries().isEmpty())
        assertFalse(state.isBookmarked(state.historyEntries.single()))
    }

    @Test
    fun `reflagging an inactive bookmark pins it again`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t1)
        rig.rateLater.unflag(UID_A)

        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        assertTrue(rig.rateLater.isFlagged(UID_A))
    }

    @Test
    fun `inactive bookmarks survive a reload from storage`() {
        val backend = InMemoryRateLaterBackend()
        RateLaterStore(backend).apply {
            flag(UID_A, streamEntity(URL_A), t4)
            unflag(UID_A)
        }

        val reloaded = RateLaterStore(backend)

        assertFalse(reloaded.isFlagged(UID_A))
        assertFalse(reloaded.entries().single().active)
    }

    @Test
    fun `flags survive a reload from storage`() {
        val backend = InMemoryRateLaterBackend()
        RateLaterStore(backend).flag(UID_A, streamEntity(URL_A), t4)

        val reloaded = RateLaterStore(backend).entries().single()

        assertEquals(UID_A, reloaded.uid)
        assertEquals(URL_A, reloaded.stream.url)
        assertEquals(t4.toInstant(), reloaded.flaggedAt.toInstant())
    }

    @Test
    fun `an entry stored before bookmarks and notes existed loads as flagged without a note`() {
        val backend = InMemoryRateLaterBackend()
        backend.write("[${firstFormatEntry(UID_A, URL_A)}]")

        val reloaded = RateLaterStore(backend)

        assertTrue(reloaded.isFlagged(UID_A))
        assertTrue(reloaded.isBookmarked(UID_A))
        assertEquals("", reloaded.noteOf(UID_A))
        assertEquals(URL_A, reloaded.entries().single().stream.url)
        assertEquals(t4.toInstant(), reloaded.entries().single().flaggedAt.toInstant())
    }

    @Test
    fun `stored entries without a uid or url are skipped and the others are kept`() {
        val backend = InMemoryRateLaterBackend()
        backend.write("""[{"url":"$URL_B"},{"uid":"$UID_C"},7,${firstFormatEntry(UID_A, URL_A)}]""")

        assertEquals(listOf(UID_A), RateLaterStore(backend).entries().map { it.uid })
    }

    @Test
    fun `unreadable storage starts empty and still saves new flags`() {
        val backend = InMemoryRateLaterBackend()
        backend.write("{not json")

        val store = RateLaterStore(backend)
        assertTrue(store.entries().isEmpty())
        store.flag(UID_A, streamEntity(URL_A), t4)

        assertTrue(RateLaterStore(backend).isFlagged(UID_A))
    }

    @Test
    fun `a note survives a reload and a plain reflag`() {
        val backend = InMemoryRateLaterBackend()
        RateLaterStore(backend).apply {
            flag(UID_A, streamEntity(URL_A), t3, "check the sources")
            unflag(UID_A)
        }

        val reloaded = RateLaterStore(backend)
        reloaded.flag(UID_A, streamEntity(URL_A), t4)

        assertEquals("check the sources", reloaded.noteOf(UID_A))
    }

    @Test
    fun `a note is exposed on its history entry`() {
        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4, "check the sources")

        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))

        assertEquals(listOf("check the sources", ""), state.historyEntries.map(state::noteOf))
    }

    @Test
    fun `a note-only entry is neither flagged nor bookmarked`() {
        rig.rateLater.setNote(UID_A, streamEntity(URL_A), t4, "why", bookmark = false)

        rig.historyChanged(listOf(historyEntry(URL_A, 1, t1), historyEntry(URL_B, 2, t2)))

        assertFalse(rig.rateLater.isFlagged(UID_A))
        assertFalse(rig.rateLater.isBookmarked(UID_A))
        assertEquals(listOf(URL_B, URL_A), shownUrls())
        assertEquals(listOf(false, false), state.historyEntries.map(state::isBookmarked))
        assertEquals(listOf("", "why"), state.historyEntries.map(state::noteOf))
    }

    @Test
    fun `a note-only entry missing from history is not listed`() {
        rig.rateLater.setNote(UID_A, streamEntity(URL_A), t4, "why", bookmark = false)

        rig.historyChanged(listOf(historyEntry(URL_B, 2, t2)))

        assertEquals(listOf(URL_B), shownUrls())
    }

    @Test
    fun `a note-only entry survives a reload and is forgotten once cleared`() {
        val backend = InMemoryRateLaterBackend()
        RateLaterStore(backend).setNote(UID_A, streamEntity(URL_A), t4, "why", bookmark = false)

        val reloaded = RateLaterStore(backend)

        assertEquals("why", reloaded.noteOf(UID_A))
        assertFalse(reloaded.isBookmarked(UID_A))
        reloaded.setNote(UID_A, streamEntity(URL_A), t4, "", bookmark = false)
        assertTrue(reloaded.entries().isEmpty())
    }

    @Test
    fun `bookmarking a note-only entry keeps its note`() {
        rig.rateLater.setNote(UID_A, streamEntity(URL_A), t3, "why", bookmark = false)

        rig.rateLater.flag(UID_A, streamEntity(URL_A), t4)

        assertTrue(rig.rateLater.isBookmarked(UID_A))
        assertEquals("why", rig.rateLater.noteOf(UID_A))
    }

    @Test
    fun `a video counts as compared once any pair with it is submitted`() {
        val store = CompareScoreStore(InMemoryScoreBackend())
        store.markSubmitted(KEY_AB)

        assertTrue(store.hasComparisonWith(UID_B))
        assertFalse(store.hasComparisonWith(UID_C))
    }
}
