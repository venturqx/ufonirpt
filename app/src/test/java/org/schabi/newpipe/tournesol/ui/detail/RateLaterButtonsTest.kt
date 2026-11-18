package org.schabi.newpipe.tournesol.ui.detail

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.R
import org.schabi.newpipe.tournesol.ui.compare.InMemoryRateLaterBackend
import org.schabi.newpipe.tournesol.ui.compare.RateLaterStore
import org.schabi.newpipe.tournesol.ui.compare.UID_A
import org.schabi.newpipe.tournesol.ui.compare.URL_A
import org.schabi.newpipe.tournesol.ui.compare.streamEntity

class RateLaterButtonsTest {
    private val store = RateLaterStore(InMemoryRateLaterBackend())
    private val now = OffsetDateTime.parse("2024-01-01T00:00:00Z")

    private fun toggle(compared: Boolean) = RateLaterButtons.toggle(store, UID_A, compared, streamEntity(URL_A), now)

    @Test
    fun `toggling an uncompared video flags it, then unflags it`() {
        toggle(compared = false)
        assertTrue(store.isFlagged(UID_A))

        toggle(compared = false)
        assertFalse(store.isFlagged(UID_A))
    }

    @Test
    fun `toggling a compared video deletes its entry`() {
        store.flag(UID_A, streamEntity(URL_A), now)

        toggle(compared = true)

        assertTrue(store.entries().isEmpty())
    }

    @Test
    fun `the rate-later button is filled when an uncompared video is flagged`() {
        assertEquals(R.drawable.ic_bookmark_border, RateLaterButtons.rateLaterIcon(store, UID_A, compared = false))

        store.flag(UID_A, streamEntity(URL_A), now)

        assertEquals(R.drawable.ic_bookmark, RateLaterButtons.rateLaterIcon(store, UID_A, compared = false))
    }

    @Test
    fun `a compared video shows the button only while it is bookmarked`() {
        assertFalse(RateLaterButtons.showsRateLater(store, UID_A, compared = true))

        store.flag(UID_A, streamEntity(URL_A), now)
        store.unflag(UID_A)

        assertTrue(RateLaterButtons.showsRateLater(store, UID_A, compared = true))
        assertEquals(R.drawable.ic_bookmark, RateLaterButtons.rateLaterIcon(store, UID_A, compared = true))
    }

    @Test
    fun `a note-only entry does not count as bookmarked`() {
        store.setNote(UID_A, streamEntity(URL_A), now, "later", bookmark = false)

        assertFalse(RateLaterButtons.showsRateLater(store, UID_A, compared = true))
        assertTrue(RateLaterButtons.showsRateLater(store, UID_A, compared = false))
    }

    @Test
    fun `the note button shows whether a note exists`() {
        assertEquals(R.drawable.ic_note_add, RateLaterButtons.noteIcon(store, UID_A))

        store.setNote(UID_A, streamEntity(URL_A), now, "later", bookmark = false)

        assertEquals(R.drawable.ic_edit_note, RateLaterButtons.noteIcon(store, UID_A))
    }
}
