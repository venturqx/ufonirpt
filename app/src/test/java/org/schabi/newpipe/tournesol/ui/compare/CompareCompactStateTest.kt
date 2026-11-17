package org.schabi.newpipe.tournesol.ui.compare

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import java.time.OffsetDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.extractor.stream.StreamType

class CompareCompactStateTest {
    private fun entry(name: String, streamId: Long) = StreamHistoryEntry(
        streamEntity = StreamEntity(
            serviceId = 0,
            url = "https://www.youtube.com/watch?v=$name",
            title = "title $name",
            streamType = StreamType.VIDEO_STREAM,
            duration = 0,
            uploader = "uploader"
        ),
        streamId = streamId,
        accessDate = OffsetDateTime.MIN,
        repeatCount = 1
    )

    private val a = entry("a", 1)
    private val b = entry("b", 2)
    private val c = entry("c", 3)
    private val d = entry("d", 4)
    private val entries = listOf(a, b, c, d)

    private fun selection(left: Int = 0, right: Int = 0, seeded: Boolean = false, seed: Int = 0) = CompareCompactSelectionState(
        mutableIntStateOf(left),
        mutableIntStateOf(right),
        mutableStateOf(seeded),
        CompareHistoryPicker(Random(seed))
    )

    private fun overlay(rowsPerPage: Int = 4, index: Int = 0, page: Int = 0) = CompareCompactOverlayState(
        mutableStateOf(false),
        mutableIntStateOf(rowsPerPage),
        mutableIntStateOf(index),
        mutableIntStateOf(page),
        mutableStateOf(false)
    )

    private fun pairOf(
        selection: CompareCompactSelectionState,
        left: List<StreamHistoryEntry> = entries,
        right: List<StreamHistoryEntry> = entries
    ) = compareCompactPair(left, right, selection.leftHistoryIndex, selection.rightHistoryIndex, null, null, null)

    @Test
    fun `select and historyIndex address one side`() {
        val selection = selection()
        selection.select(OverlayTarget.LEFT, 2)
        selection.select(OverlayTarget.RIGHT, 3)
        assertEquals(2, selection.leftHistoryIndex)
        assertEquals(3, selection.rightHistoryIndex)
        assertEquals(2, selection.historyIndex(OverlayTarget.LEFT))
        assertEquals(3, selection.historyIndex(OverlayTarget.RIGHT))
    }

    @Test
    fun `selection follows its videos when the lists are replaced`() {
        val selection = selection(left = 1, right = 2)
        selection.followEntries(entries, entries)
        selection.anchorTo(pairOf(selection))
        val reordered = listOf(d, c, b, a)
        selection.followEntries(reordered, reordered)
        assertEquals(2, selection.leftHistoryIndex)
        assertEquals(1, selection.rightHistoryIndex)
    }

    @Test
    fun `selection keeps its index while the same list instance is shown`() {
        val selection = selection(left = 1, right = 2)
        selection.followEntries(entries, entries)
        selection.anchorTo(pairOf(selection))
        selection.select(OverlayTarget.LEFT, 3)
        selection.followEntries(entries, entries)
        assertEquals(3, selection.leftHistoryIndex)
    }

    @Test
    fun `selection keeps its index when its video left the new list or nothing was anchored`() {
        val selection = selection(left = 1, right = 2)
        selection.followEntries(entries, entries)
        assertEquals(1, selection.leftHistoryIndex)
        selection.anchorTo(pairOf(selection))
        selection.followEntries(listOf(a, c, d), listOf(a, b, d))
        assertEquals(1, selection.leftHistoryIndex)
        assertEquals(2, selection.rightHistoryIndex)
    }

    @Test
    fun `settle seeds the first pair and clamps`() {
        val selection = selection()
        selection.settle(entries, entries, seedAllowed = true)
        assertEquals(0, selection.leftHistoryIndex)
        assertEquals(1, selection.rightHistoryIndex)
        assertTrue(selection.initialPairSeeded)
        selection.select(OverlayTarget.RIGHT, 9)
        selection.settle(entries, entries, seedAllowed = true)
        assertEquals(3, selection.rightHistoryIndex)
        selection.settle(emptyList(), emptyList(), seedAllowed = true)
        assertEquals(0, selection.rightHistoryIndex)
        assertFalse(selection.initialPairSeeded)
    }

    @Test
    fun `keepSidesDistinct moves only the right side`() {
        val selection = selection(left = 2, right = 2)
        selection.keepSidesDistinct(pairOf(selection))
        assertEquals(2, selection.leftHistoryIndex)
        assertEquals(3, selection.rightHistoryIndex)
        selection.keepSidesDistinct(pairOf(selection))
        assertEquals(3, selection.rightHistoryIndex)
    }

    @Test
    fun `randomize picks another video that the other side does not show`() {
        repeat(50) { seed ->
            val selection = selection(left = 0, right = 2, seed = seed)
            val pair = pairOf(selection)
            selection.randomize(pair.left, pair.right)
            assertTrue(selection.leftHistoryIndex in setOf(1, 3))
            assertEquals(2, selection.rightHistoryIndex)
            selection.randomize(pair.right, pair.left)
            assertTrue(selection.rightHistoryIndex != 2)
            assertTrue(selection.rightHistoryIndex != selection.leftHistoryIndex)
        }
    }

    @Test
    fun `randomize needs two videos`() {
        val selection = selection()
        val pair = pairOf(selection, left = listOf(a), right = entries)
        selection.randomize(pair.left, pair.right)
        assertEquals(0, selection.leftHistoryIndex)
    }

    @Test
    fun `opening the overlay targets a side at its selected video`() {
        val overlay = overlay(rowsPerPage = 2)
        overlay.open(OverlayTarget.RIGHT, entries, 3)
        assertEquals(OverlayTarget.RIGHT, overlay.target)
        assertEquals(3, overlay.index)
        assertEquals(1, overlay.page)
        assertTrue(overlay.show)
        assertTrue(overlay.hasOpened)
        overlay.open(OverlayTarget.LEFT, entries, 12)
        assertEquals(OverlayTarget.LEFT, overlay.target)
        assertEquals(3, overlay.index)
    }

    @Test
    fun `the overlay does not open on an empty side`() {
        val overlay = overlay()
        overlay.open(OverlayTarget.RIGHT, emptyList(), 0)
        assertFalse(overlay.show)
        assertFalse(overlay.hasOpened)
        assertEquals(OverlayTarget.LEFT, overlay.target)
    }

    @Test
    fun `closing the overlay forgets the measured grid and the drag preview`() {
        val overlay = overlay()
        overlay.show = true
        overlay.onShowChanged()
        assertTrue(overlay.hasOpened)
        overlay.gridBounds = Rect(0f, 0f, 10f, 10f)
        overlay.gridSize = IntSize(10, 10)
        overlay.dragPreviewIndex = 2
        overlay.onShowChanged()
        assertEquals(Rect(0f, 0f, 10f, 10f), overlay.gridBounds)
        overlay.show = false
        overlay.onShowChanged()
        assertNull(overlay.gridBounds)
        assertEquals(IntSize.Zero, overlay.gridSize)
        assertNull(overlay.dragPreviewIndex)
        assertTrue(overlay.hasOpened)
    }

    @Test
    fun `page size follows the rows per page`() {
        val overlay = overlay(rowsPerPage = 7)
        assertEquals(7, overlay.pageSize)
    }

    @Test
    fun `keepInRange clamps the index and derives the page only while shown`() {
        val overlay = overlay(index = 9, page = 5)
        overlay.keepInRange(4, 2)
        assertEquals(9, overlay.index)
        overlay.show = true
        overlay.keepInRange(0, 2)
        assertEquals(9, overlay.index)
        overlay.keepInRange(4, 2)
        assertEquals(3, overlay.index)
        assertEquals(1, overlay.page)
    }

    @Test
    fun `resetPosition and goToPage move the overlay cursor`() {
        val overlay = overlay(index = 5, page = 1)
        val page = CompareCompactOverlayPage(List(10) { entry("v$it", it + 1L) }, (0 until 10).toList(), 4, 5, null)
        overlay.goToPage(page, 2)
        assertEquals(2, overlay.page)
        assertEquals(9, overlay.index)
        overlay.resetPosition()
        assertEquals(0, overlay.page)
        assertEquals(0, overlay.index)
    }
}
