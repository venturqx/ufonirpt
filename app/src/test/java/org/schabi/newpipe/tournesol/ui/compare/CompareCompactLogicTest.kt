package org.schabi.newpipe.tournesol.ui.compare

import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.tournesol.CompareComparisonVideo
import org.schabi.newpipe.tournesol.ComparePairSelection

class CompareCompactLogicTest {
    private val day = OffsetDateTime.parse("2026-01-01T00:00:00Z")

    private fun entry(
        name: String,
        streamId: Long = name.hashCode().toLong().coerceAtLeast(1),
        daysAgo: Long = 0,
        thumbnail: String? = null
    ) = StreamHistoryEntry(
        streamEntity = StreamEntity(
            serviceId = 0,
            url = "https://www.youtube.com/watch?v=$name",
            title = "title $name",
            streamType = StreamType.VIDEO_STREAM,
            duration = 0,
            uploader = "uploader $name",
            thumbnailUrl = thumbnail
        ),
        streamId = streamId,
        accessDate = day.minusDays(daysAgo),
        repeatCount = 1
    )

    private fun suggestion(name: String, serviceId: Int? = 0, url: Boolean = true) = CompareComparisonVideo(
        uid = "yt:$name",
        title = "suggested $name",
        uploader = "channel $name",
        thumbnailUrl = null,
        videoUrl = if (url) "https://www.youtube.com/watch?v=$name" else null,
        serviceId = serviceId
    )

    private val a = entry("a", 1)
    private val b = entry("b", 2)
    private val c = entry("c", 3)
    private val d = entry("d", 4)
    private val entries = listOf(a, b, c, d)

    private fun pair(
        left: List<StreamHistoryEntry> = entries,
        right: List<StreamHistoryEntry> = entries,
        leftIndex: Int = 0,
        rightIndex: Int = 1,
        suggestedLeft: CompareComparisonVideo? = null,
        suggestedRight: CompareComparisonVideo? = null,
        current: StreamHistoryEntry? = null
    ) = compareCompactPair(left, right, leftIndex, rightIndex, suggestedLeft, suggestedRight, current)

    @Test
    fun `left entries are the history itself without a current video`() {
        assertSame(entries, compactLeftEntries(entries, null))
    }

    @Test
    fun `left entries start with the current video`() {
        val current = entry("now", -5)
        assertEquals(listOf(current, a, b, c, d), compactLeftEntries(entries, current))
    }

    @Test
    fun `a side is current when its history entry is the current video and no suggestion covers it`() {
        val current = entry("a", -9)
        assertTrue(isCompactSideCurrent(false, a, current))
        assertFalse(isCompactSideCurrent(true, a, current))
        assertFalse(isCompactSideCurrent(false, b, current))
        assertFalse(isCompactSideCurrent(false, null, current))
        assertFalse(isCompactSideCurrent(false, a, null))
    }

    @Test
    fun `history pair selects by index and avoids the other side`() {
        val pair = pair(leftIndex = 0, rightIndex = 1)
        assertSame(a, pair.left.selected)
        assertSame(b, pair.right.selected)
        assertSame(b, pair.left.avoid)
        assertSame(a, pair.right.avoid)
        assertSame(b, pair.left.stepAvoid)
        assertSame(a, pair.right.stepAvoid)
        assertNull(pair.left.stepUp)
        assertEquals(2, pair.left.stepDown)
        assertNull(pair.right.stepUp)
        assertEquals(2, pair.right.stepDown)
        assertEquals(
            ComparePairSelection(0, a.streamEntity.url, 0, b.streamEntity.url),
            pair.selection
        )
        assertEquals(OverlayTarget.LEFT, pair.left.target)
        assertEquals(SuggestionSlot.RIGHT, pair.right.slot)
        assertSame(pair.right, pair.side(OverlayTarget.RIGHT))
        assertSame(pair.left, pair.other(OverlayTarget.RIGHT))
    }

    @Test
    fun `an out of range index falls back to the first entry`() {
        val pair = pair(leftIndex = 9, rightIndex = -1)
        assertSame(a, pair.left.selected)
        assertSame(a, pair.right.selected)
        assertNull(pair.selection)
    }

    @Test
    fun `empty history shows nothing`() {
        val pair = pair(left = emptyList(), right = emptyList())
        assertNull(pair.left.selected)
        assertFalse(pair.left.showContent)
        assertFalse(pair.right.showContent)
        assertEquals("", pair.left.title)
        assertEquals("", pair.left.uploader)
        assertNull(pair.selection)
    }

    @Test
    fun `a suggested side is not avoided, but its history twin is stepped over`() {
        val pair = pair(leftIndex = 0, rightIndex = 3, suggestedRight = suggestion("b"))
        assertNull(pair.left.avoid)
        assertSame(b, pair.left.stepAvoid)
        assertEquals(2, pair.left.stepDown)
        assertSame(a, pair.right.avoid)
        assertSame(a, pair.right.stepAvoid)
        assertNull(pair.right.stepUp)
        assertEquals(2, pair.right.stepDown)
        assertTrue(pair.right.hasSuggested)
        assertEquals("suggested b", pair.right.title)
        assertEquals("channel b", pair.right.uploader)
        assertEquals("title a", pair.left.title)
        assertEquals("uploader a", pair.left.uploader)
    }

    @Test
    fun `a suggestion missing from history steps down to the first distinct entry and never up`() {
        val pair = pair(leftIndex = 2, rightIndex = 0, suggestedLeft = suggestion("zz"))
        assertNull(pair.right.avoid)
        assertNull(pair.right.stepAvoid)
        assertNull(pair.left.stepUp)
        assertEquals(1, pair.left.stepDown)
        assertTrue(pair.left.showContent)
    }

    @Test
    fun `two suggestions pair the suggestions`() {
        val pair = pair(suggestedLeft = suggestion("x"), suggestedRight = suggestion("y"))
        assertEquals(
            ComparePairSelection(0, "https://www.youtube.com/watch?v=x", 0, "https://www.youtube.com/watch?v=y"),
            pair.selection
        )
        assertNull(pair.left.avoid)
        assertNull(pair.right.avoid)
    }

    @Test
    fun `the current video marks its side as playing unless a suggestion replaces it`() {
        val current = entry("now", -5)
        val left = compactLeftEntries(entries, current)
        val playing = pair(left = left, leftIndex = 0, rightIndex = 0, current = current)
        assertTrue(playing.left.isCurrent)
        assertFalse(playing.right.isCurrent)
        val suggested = pair(left = left, leftIndex = 0, rightIndex = 0, suggestedLeft = suggestion("x"), current = current)
        assertFalse(suggested.left.isCurrent)
    }

    @Test
    fun `overlay lists the side being picked`() {
        val current = entry("now", -5)
        val left = compactLeftEntries(entries, current)
        assertSame(left, compactOverlayEntries(OverlayTarget.LEFT, left, entries, current, current))
        assertEquals(
            entries + current,
            compactOverlayEntries(OverlayTarget.RIGHT, left, entries, current, current)
        )
        assertEquals(entries, compactOverlayEntries(OverlayTarget.RIGHT, left, entries, a, current))
        assertEquals(entries, compactOverlayEntries(OverlayTarget.RIGHT, left, entries, null, null))
    }

    @Test
    fun `settling empty history resets the indices and the seed`() {
        assertEquals(
            CompactHistoryIndices(0, 0, false),
            settledHistoryIndices(emptyList(), emptyList(), CompactHistoryIndices(3, 2, true), true)
        )
    }

    @Test
    fun `settling clamps indices to the lists`() {
        assertEquals(
            CompactHistoryIndices(3, 0, true),
            settledHistoryIndices(entries, listOf(a), CompactHistoryIndices(7, 5, true), true)
        )
        assertEquals(
            CompactHistoryIndices(0, 1, true),
            settledHistoryIndices(emptyList(), entries, CompactHistoryIndices(2, 1, true), true)
        )
    }

    @Test
    fun `settling seeds the right side with the second video once`() {
        assertEquals(
            CompactHistoryIndices(0, 1, true),
            settledHistoryIndices(entries, entries, CompactHistoryIndices(0, 0, false), true)
        )
        assertEquals(
            CompactHistoryIndices(0, 0, true),
            settledHistoryIndices(entries, entries, CompactHistoryIndices(0, 0, true), true)
        )
    }

    @Test
    fun `settling does not seed when disallowed, moved, or short of videos`() {
        val unseeded = CompactHistoryIndices(0, 0, false)
        assertEquals(unseeded, settledHistoryIndices(entries, entries, unseeded, false))
        assertEquals(unseeded, settledHistoryIndices(entries, listOf(a), unseeded, true))
        assertEquals(unseeded, settledHistoryIndices(emptyList(), entries, unseeded, true))
        assertEquals(
            CompactHistoryIndices(1, 0, false),
            settledHistoryIndices(entries, entries, CompactHistoryIndices(1, 0, false), true)
        )
    }

    @Test
    fun `the right side moves off a video shown on both sides`() {
        assertEquals(1, separatedRightIndex(pair(leftIndex = 0, rightIndex = 0), 0))
        assertEquals(2, separatedRightIndex(pair(leftIndex = 3, rightIndex = 3), 3))
        assertNull(separatedRightIndex(pair(left = listOf(a), right = listOf(a), leftIndex = 0, rightIndex = 0), 0))
    }

    @Test
    fun `the right side stays when the videos differ or a suggestion is shown`() {
        assertNull(separatedRightIndex(pair(leftIndex = 0, rightIndex = 1), 1))
        assertNull(separatedRightIndex(pair(leftIndex = 0, rightIndex = 0, suggestedLeft = suggestion("x")), 0))
        assertNull(separatedRightIndex(pair(leftIndex = 0, rightIndex = 0, suggestedRight = suggestion("x")), 0))
    }

    @Test
    fun `random pool leaves out the shown video and the other side's video`() {
        assertEquals(listOf(1, 3), randomHistoryPool(entries, 0, entries, 2))
        assertEquals(listOf(0, 1, 3), randomHistoryPool(entries, 2, emptyList(), 0))
        assertEquals(listOf(0, 1, 3), randomHistoryPool(entries, 2, entries, 9))
    }

    @Test
    fun `random pool falls back to the other side's video when nothing else is left`() {
        assertEquals(listOf(1), randomHistoryPool(listOf(a, b), 0, listOf(a, b), 1))
        assertEquals(emptyList<Int>(), randomHistoryPool(listOf(a), 0, listOf(a), 0))
    }

    @Test
    fun `long press opens the suggestion or the history entry`() {
        val opened = mutableListOf<Triple<Int, String, String>>()
        val open: (Int, String, String) -> Unit = { serviceId, url, title -> opened += Triple(serviceId, url, title) }
        openCompactSideVideo(pair(suggestedLeft = suggestion("x")).left, open)
        openCompactSideVideo(pair().right, open)
        assertEquals(
            listOf(
                Triple(0, "https://www.youtube.com/watch?v=x", "suggested x"),
                Triple(0, b.streamEntity.url, "title b")
            ),
            opened
        )
    }

    @Test
    fun `long press does nothing without a url, a service, an entry or a handler`() {
        val opened = mutableListOf<String>()
        val open: (Int, String, String) -> Unit = { _, url, _ -> opened += url }
        openCompactSideVideo(pair(suggestedLeft = suggestion("x", url = false)).left, open)
        openCompactSideVideo(
            pair(suggestedLeft = CompareComparisonVideo("opaque", "t", "u", null, "https://example.com/v")).left,
            open
        )
        openCompactSideVideo(pair(left = emptyList()).left, open)
        openCompactSideVideo(pair().left, null)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun `rows per page come from the stored value until the grid is measured`() {
        val metrics = CompareCompactOverlayGridMetrics(cardHeightPx = 100, rowSpacingPx = 0, columnSpacingPx = 10)
        assertEquals(4, metrics.visibleRowsPerPage(null, 4))
        assertEquals(1, metrics.visibleRowsPerPage(null, 0))
        assertEquals(16, metrics.visibleRowsPerPage(null, 40))
    }

    @Test
    fun `rows per page fill the measured grid height`() {
        val metrics = CompareCompactOverlayGridMetrics(cardHeightPx = 100, rowSpacingPx = 0, columnSpacingPx = 10)
        assertEquals(7, metrics.visibleRowsPerPage(799.4f, 4))
        assertEquals(8, metrics.visibleRowsPerPage(799.6f, 4))
        assertEquals(1, metrics.visibleRowsPerPage(20f, 4))
        assertEquals(1, metrics.visibleRowsPerPage(-50f, 4))
        assertEquals(16, metrics.visibleRowsPerPage(5000f, 4))
        val spaced = CompareCompactOverlayGridMetrics(cardHeightPx = 100, rowSpacingPx = 20, columnSpacingPx = 10)
        assertEquals(3, spaced.visibleRowsPerPage(340f, 4))
    }

    @Test
    fun `hit test maps a point to the row under it`() {
        val metrics = CompareCompactOverlayGridMetrics(cardHeightPx = 100, rowSpacingPx = 0, columnSpacingPx = 10)
        assertEquals(0, metrics.hitOffsetInPage(5f, 0f, 300f, 400f, 4))
        assertEquals(2, metrics.hitOffsetInPage(299f, 250f, 300f, 400f, 4))
        assertEquals(3, metrics.hitOffsetInPage(300f, 399f, 300f, 400f, 4))
    }

    @Test
    fun `hit test misses outside the grid, past the last entry and between rows`() {
        val metrics = CompareCompactOverlayGridMetrics(cardHeightPx = 100, rowSpacingPx = 0, columnSpacingPx = 10)
        assertNull(metrics.hitOffsetInPage(-1f, 50f, 300f, 400f, 4))
        assertNull(metrics.hitOffsetInPage(50f, -1f, 300f, 400f, 4))
        assertNull(metrics.hitOffsetInPage(301f, 50f, 300f, 400f, 4))
        assertNull(metrics.hitOffsetInPage(50f, 401f, 300f, 400f, 4))
        assertNull(metrics.hitOffsetInPage(50f, 50f, 0f, 400f, 4))
        assertNull(metrics.hitOffsetInPage(50f, 50f, 300f, 0f, 4))
        assertNull(metrics.hitOffsetInPage(50f, 250f, 300f, 400f, 2))
        assertNull(metrics.hitOffsetInPage(50f, 400f, 300f, 400f, 4))
        val spaced = CompareCompactOverlayGridMetrics(cardHeightPx = 100, rowSpacingPx = 20, columnSpacingPx = 10)
        assertNull(spaced.hitOffsetInPage(50f, 110f, 300f, 400f, 4))
        assertEquals(1, spaced.hitOffsetInPage(50f, 120f, 300f, 400f, 4))
    }

    @Test
    fun `inside grid includes the edges and excludes points beyond them`() {
        assertTrue(isInsideOverlayGrid(0f, 0f, 300f, 400f))
        assertTrue(isInsideOverlayGrid(300f, 400f, 300f, 400f))
        assertFalse(isInsideOverlayGrid(-0.1f, 10f, 300f, 400f))
        assertFalse(isInsideOverlayGrid(10f, -0.1f, 300f, 400f))
        assertFalse(isInsideOverlayGrid(300.1f, 10f, 300f, 400f))
        assertFalse(isInsideOverlayGrid(10f, 400.1f, 300f, 400f))
    }

    @Test
    fun `overlay candidate pairs the entry with what the other side shows`() {
        val history = pair(leftIndex = 0, rightIndex = 1)
        assertEquals(
            ComparePairSelection(0, c.streamEntity.url, 0, b.streamEntity.url),
            overlayCandidatePair(OverlayTarget.LEFT, c, history)
        )
        assertEquals(
            ComparePairSelection(0, a.streamEntity.url, 0, c.streamEntity.url),
            overlayCandidatePair(OverlayTarget.RIGHT, c, history)
        )
        assertNull(overlayCandidatePair(OverlayTarget.RIGHT, a, history))
        val suggested = pair(leftIndex = 0, rightIndex = 1, suggestedRight = suggestion("x"))
        assertEquals(
            ComparePairSelection(0, c.streamEntity.url, 0, "https://www.youtube.com/watch?v=x"),
            overlayCandidatePair(OverlayTarget.LEFT, c, suggested)
        )
    }

    @Test
    fun `recent tab lists watched videos newest first and keeps the current video`() {
        val current = entry("now", -5, daysAgo = 0)
        val list = listOf(
            entry("old", 1, daysAgo = 9),
            entry("bookmarkOnly", -2, daysAgo = 1),
            current,
            entry("new", 3, daysAgo = 2)
        )
        assertEquals(
            listOf(2, 3, 0),
            overlayVisibleIndices(list, false, current, { error("unused") }, { error("unused") })
        )
    }

    @Test
    fun `bookmarks tab lists bookmarks in order with compared ones last`() {
        val bookmarked = setOf(a, c, d)
        assertEquals(
            listOf(2, 3, 0),
            overlayVisibleIndices(entries, true, null, { it in bookmarked }, { it === a })
        )
        assertEquals(
            emptyList<Int>(),
            overlayVisibleIndices(entries, true, null, { false }, { false })
        )
    }

    @Test
    fun `position falls to the next visible index, then the last, then zero`() {
        val visible = listOf(4, 1, 7)
        assertEquals(1, overlayPositionOf(visible, 1))
        assertEquals(0, overlayPositionOf(visible, 3))
        assertEquals(2, overlayPositionOf(visible, 5))
        assertEquals(2, overlayPositionOf(visible, 9))
        assertEquals(0, overlayPositionOf(emptyList(), 2))
    }

    private val ten = List(10) { entry("v$it", it + 1L, thumbnail = "thumb$it") }

    private fun page(index: Int, drag: Int? = null, rows: Int = 4, visible: List<Int> = ten.indices.toList()) = CompareCompactOverlayPage(ten, visible, rows, index, drag)

    @Test
    fun `page shows the slice holding the selected index`() {
        val page = page(index = 5)
        assertEquals(4, page.visiblePageSize)
        assertEquals(3, page.pageCount)
        assertEquals(1, page.currentPage)
        assertEquals(4, page.pageStart)
        assertEquals(8, page.pageEnd)
        assertEquals(ten.subList(4, 8), page.pageEntries)
        assertEquals(1, page.selectedOffsetInPage)
        assertEquals(4, page.pageRows)
        assertEquals(6, page.absoluteIndex(2))
    }

    @Test
    fun `last page is short and an empty list still has one page`() {
        val last = page(index = 9)
        assertEquals(2, last.currentPage)
        assertEquals(ten.subList(8, 10), last.pageEntries)
        assertEquals(2, last.pageRows)
        assertEquals(1, last.selectedOffsetInPage)
        val empty = page(index = 3, visible = emptyList())
        assertEquals(1, empty.pageCount)
        assertEquals(0, empty.currentPage)
        assertEquals(emptyList<StreamHistoryEntry>(), empty.pageEntries)
        assertEquals(0, empty.selectedOffsetInPage)
        assertEquals(1, empty.pageRows)
        assertEquals(emptySet<String>(), empty.prefetchUrls())
    }

    @Test
    fun `drag preview moves the highlight within the page but not the page`() {
        val dragged = page(index = 5, drag = 7)
        assertEquals(1, dragged.currentPage)
        assertEquals(3, dragged.selectedOffsetInPage)
        val draggedOff = page(index = 5, drag = 0)
        assertEquals(1, draggedOff.currentPage)
        assertEquals(0, draggedOff.selectedOffsetInPage)
    }

    @Test
    fun `page follows filtered indices`() {
        val page = page(index = 6, rows = 2, visible = listOf(8, 6, 2, 0, 4))
        assertEquals(3, page.pageCount)
        assertEquals(0, page.currentPage)
        assertEquals(listOf(ten[8], ten[6]), page.pageEntries)
        assertEquals(1, page.selectedOffsetInPage)
        assertEquals(6, page.absoluteIndex(1))
    }

    @Test
    fun `going to a page keeps the offset when the page is long enough`() {
        val page = page(index = 5)
        assertEquals(1, page.indexOnPage(0))
        assertEquals(9, page.indexOnPage(2))
        assertEquals(3, page(index = 7).indexOnPage(0))
        assertEquals(9, page(index = 7).indexOnPage(2))
    }

    @Test
    fun `prefetch covers this page and the next, without blanks or repeats`() {
        assertEquals(
            setOf("thumb4", "thumb5", "thumb6", "thumb7", "thumb8", "thumb9"),
            page(index = 5).prefetchUrls()
        )
        assertEquals(setOf("thumb8", "thumb9"), page(index = 9).prefetchUrls())
        val mixed = listOf(entry("p", 1, thumbnail = "same"), entry("q", 2, thumbnail = " "), entry("r", 3), entry("s", 4, thumbnail = "same"))
        assertEquals(
            listOf("same"),
            CompareCompactOverlayPage(mixed, mixed.indices.toList(), 4, 0, null).prefetchUrls().toList()
        )
    }
}
