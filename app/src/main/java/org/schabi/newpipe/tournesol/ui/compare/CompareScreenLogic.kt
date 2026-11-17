package org.schabi.newpipe.tournesol.ui.compare

import kotlin.math.roundToInt
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.tournesol.CompareComparisonVideo
import org.schabi.newpipe.tournesol.ComparePairSelection
import org.schabi.newpipe.tournesol.suggestionServiceId

internal const val OVERLAY_GRID_COLUMNS = 1

internal class CompareSide(
    val target: OverlayTarget,
    val entries: List<StreamHistoryEntry>,
    val selected: StreamHistoryEntry?,
    val suggested: CompareComparisonVideo?,
    val avoid: StreamHistoryEntry?,
    val stepAvoid: StreamHistoryEntry?,
    val stepUp: Int?,
    val stepDown: Int?,
    val isCurrent: Boolean
) {
    val slot: SuggestionSlot
        get() = when (target) {
            OverlayTarget.LEFT -> SuggestionSlot.LEFT
            OverlayTarget.RIGHT -> SuggestionSlot.RIGHT
        }
    val hasSuggested: Boolean
        get() = suggested != null
    val showContent: Boolean
        get() = hasSuggested || selected != null
    val title: String
        get() = if (hasSuggested) {
            suggested?.title.orEmpty()
        } else {
            selected?.streamEntity?.title.orEmpty()
        }
    val uploader: String
        get() = if (hasSuggested) {
            suggested?.uploader.orEmpty()
        } else {
            selected?.streamEntity?.uploader.orEmpty()
        }
}

internal class ComparePair(
    val left: CompareSide,
    val right: CompareSide,
    val selection: ComparePairSelection?
) {
    fun side(target: OverlayTarget): CompareSide = when (target) {
        OverlayTarget.LEFT -> left
        OverlayTarget.RIGHT -> right
    }

    fun other(target: OverlayTarget): CompareSide = when (target) {
        OverlayTarget.LEFT -> right
        OverlayTarget.RIGHT -> left
    }
}

internal data class HistoryIndices(
    val left: Int,
    val right: Int,
    val initialPairSeeded: Boolean
)

internal fun leftEntriesWithCurrent(
    historyEntries: List<StreamHistoryEntry>,
    current: StreamHistoryEntry?
): List<StreamHistoryEntry> = if (current == null) {
    historyEntries
} else {
    listOf(current) + historyEntries
}

internal fun isSideCurrent(
    hasSuggested: Boolean,
    selected: StreamHistoryEntry?,
    currentEntry: StreamHistoryEntry?
): Boolean = !hasSuggested && selected != null &&
    currentEntry != null &&
    selected.streamEntity.serviceId == currentEntry.streamEntity.serviceId &&
    selected.streamEntity.url == currentEntry.streamEntity.url

internal fun buildComparePair(
    leftEntries: List<StreamHistoryEntry>,
    rightEntries: List<StreamHistoryEntry>,
    leftHistoryIndex: Int,
    rightHistoryIndex: Int,
    suggestedLeft: CompareComparisonVideo?,
    suggestedRight: CompareComparisonVideo?,
    currentEntry: StreamHistoryEntry?
): ComparePair {
    val selectedHistoryEntryLeft = leftEntries.getOrNull(leftHistoryIndex)
        ?: leftEntries.firstOrNull()
    val selectedHistoryEntryRight = rightEntries.getOrNull(rightHistoryIndex)
        ?: rightEntries.firstOrNull()
    val hasSuggestedLeft = suggestedLeft != null
    val hasSuggestedRight = suggestedRight != null
    val leftAvoid = selectedHistoryEntryRight.takeIf { !hasSuggestedRight }
    val rightAvoid = selectedHistoryEntryLeft.takeIf { !hasSuggestedLeft }
    val leftStepAvoid = suggestedRight?.let { leftEntries.getOrNull(historyIndexOf(leftEntries, it)) } ?: leftAvoid
    val rightStepAvoid = suggestedLeft?.let { rightEntries.getOrNull(historyIndexOf(rightEntries, it)) } ?: rightAvoid
    return ComparePair(
        left = CompareSide(
            target = OverlayTarget.LEFT,
            entries = leftEntries,
            selected = selectedHistoryEntryLeft,
            suggested = suggestedLeft,
            avoid = leftAvoid,
            stepAvoid = leftStepAvoid,
            stepUp = stepUpIndex(leftEntries, leftHistoryIndex, suggestedLeft, leftStepAvoid),
            stepDown = stepDownIndex(leftEntries, leftHistoryIndex, suggestedLeft, leftStepAvoid),
            isCurrent = isSideCurrent(hasSuggestedLeft, selectedHistoryEntryLeft, currentEntry)
        ),
        right = CompareSide(
            target = OverlayTarget.RIGHT,
            entries = rightEntries,
            selected = selectedHistoryEntryRight,
            suggested = suggestedRight,
            avoid = rightAvoid,
            stepAvoid = rightStepAvoid,
            stepUp = stepUpIndex(rightEntries, rightHistoryIndex, suggestedRight, rightStepAvoid),
            stepDown = stepDownIndex(rightEntries, rightHistoryIndex, suggestedRight, rightStepAvoid),
            isCurrent = isSideCurrent(hasSuggestedRight, selectedHistoryEntryRight, currentEntry)
        ),
        selection = comparePairSelection(
            suggestedLeft,
            suggestedRight,
            selectedHistoryEntryLeft,
            selectedHistoryEntryRight
        )
    )
}

internal fun overlayEntriesFor(
    target: OverlayTarget,
    leftEntries: List<StreamHistoryEntry>,
    rightEntries: List<StreamHistoryEntry>,
    rightAvoid: StreamHistoryEntry?,
    currentEntry: StreamHistoryEntry?
): List<StreamHistoryEntry> = if (target == OverlayTarget.RIGHT) {
    rightEntries + listOfNotNull(rightAvoid.takeIf { it === currentEntry })
} else {
    leftEntries
}

internal class CompareOverlayChoices(
    val entries: List<StreamHistoryEntry>,
    val avoid: StreamHistoryEntry?,
    val against: StreamHistoryEntry?
)

internal fun settledHistoryIndices(
    leftEntries: List<StreamHistoryEntry>,
    rightEntries: List<StreamHistoryEntry>,
    indices: HistoryIndices,
    seedAllowed: Boolean
): HistoryIndices {
    var leftHistoryIndex = indices.left
    var rightHistoryIndex = indices.right
    var initialPairSeeded = indices.initialPairSeeded
    if (leftEntries.isEmpty() && rightEntries.isEmpty()) {
        leftHistoryIndex = 0
        rightHistoryIndex = 0
        initialPairSeeded = false
    } else {
        if (leftEntries.isNotEmpty()) {
            val leftMax = leftEntries.lastIndex
            leftHistoryIndex = leftHistoryIndex.coerceIn(0, leftMax)
        } else {
            leftHistoryIndex = 0
        }
        if (rightEntries.isNotEmpty()) {
            val rightMax = rightEntries.lastIndex
            rightHistoryIndex = rightHistoryIndex.coerceIn(0, rightMax)
        } else {
            rightHistoryIndex = 0
        }
        if (!initialPairSeeded &&
            seedAllowed &&
            leftEntries.isNotEmpty() && rightEntries.size >= 2 &&
            leftHistoryIndex == 0 && rightHistoryIndex == 0
        ) {
            rightHistoryIndex = 1
            initialPairSeeded = true
        }
    }
    return HistoryIndices(leftHistoryIndex, rightHistoryIndex, initialPairSeeded)
}

internal fun separatedRightIndex(pair: ComparePair, rightHistoryIndex: Int): Int? = if (!pair.left.hasSuggested && !pair.right.hasSuggested &&
    isSameVideo(pair.left.selected, pair.right.selected)
) {
    distinctHistoryIndex(pair.right.entries, rightHistoryIndex, pair.left.selected)
} else {
    null
}

internal fun randomHistoryPool(
    entries: List<StreamHistoryEntry>,
    index: Int,
    otherEntries: List<StreamHistoryEntry>,
    otherIndex: Int
): List<Int> {
    val excluded = otherIndex
        .takeIf { otherEntries.isNotEmpty() }
        ?.let { otherEntries.getOrNull(it)?.streamId }
    val candidates = entries.indices.filter { idx ->
        idx != index &&
            (excluded == null || entries[idx].streamId != excluded)
    }
    return if (candidates.isNotEmpty()) {
        candidates
    } else {
        entries.indices.filter { it != index }
    }
}

internal fun openSideVideo(
    side: CompareSide,
    onNavigateToVideo: ((Int, String, String) -> Unit)?
) {
    val suggested = side.suggested
    if (suggested != null) {
        val serviceId = suggestionServiceId(suggested)
        val url = suggested.videoUrl
        if (url != null && serviceId != null) {
            onNavigateToVideo?.invoke(
                serviceId,
                url,
                suggested.title
            )
        }
    } else {
        side.selected?.streamEntity?.let {
            onNavigateToVideo?.invoke(it.serviceId, it.url, it.title)
        }
    }
}

internal class CompareOverlayGridMetrics(
    val cardHeightPx: Int,
    val rowSpacingPx: Int,
    val columnSpacingPx: Int
) {
    fun visibleRowsPerPage(gridHeight: Float?, rowsPerPage: Int): Int = if (gridHeight == null) {
        rowsPerPage.coerceAtLeast(1).coerceAtMost(16)
    } else {
        val gridViewportHeightPx = gridHeight
            .roundToInt()
            .coerceAtLeast(0)
        (
            (gridViewportHeightPx + rowSpacingPx) /
                (cardHeightPx + rowSpacingPx)
            )
            .coerceAtLeast(1)
            .coerceAtMost(16)
    }

    fun hitOffsetInPage(
        x: Float,
        y: Float,
        gridWidthPx: Float,
        gridHeightPx: Float,
        pageEntryCount: Int
    ): Int? {
        if (gridWidthPx <= 0f ||
            gridHeightPx <= 0f ||
            x < 0f ||
            y < 0f ||
            x > gridWidthPx ||
            y > gridHeightPx
        ) {
            return null
        }
        val rowStridePx = cardHeightPx + rowSpacingPx
        val row = (y / rowStridePx).toInt()
        val yInRow = y - row * rowStridePx
        if (yInRow > cardHeightPx) {
            return null
        }
        val cardWidthPx = (
            gridWidthPx - columnSpacingPx * (OVERLAY_GRID_COLUMNS - 1)
            ) / OVERLAY_GRID_COLUMNS
        if (cardWidthPx <= 0f) {
            return null
        }
        val colStridePx = cardWidthPx + columnSpacingPx
        val col = (x / colStridePx).toInt()
        if (col < 0 || col >= OVERLAY_GRID_COLUMNS) {
            return null
        }
        val xInCol = x - col * colStridePx
        if (xInCol > cardWidthPx) {
            return null
        }
        val offsetInPage = row * OVERLAY_GRID_COLUMNS + col
        return offsetInPage.takeUnless { it < 0 || it >= pageEntryCount }
    }
}

internal fun isInsideOverlayGrid(x: Float, y: Float, gridWidthPx: Float, gridHeightPx: Float): Boolean = x >= 0f &&
    y >= 0f &&
    x <= gridWidthPx &&
    y <= gridHeightPx

internal fun overlayCandidatePair(
    target: OverlayTarget,
    entry: StreamHistoryEntry,
    pair: ComparePair
): ComparePairSelection? = when (target) {
    OverlayTarget.LEFT -> comparePairSelection(
        null,
        pair.right.suggested,
        entry,
        pair.right.selected
    )

    OverlayTarget.RIGHT -> comparePairSelection(
        pair.left.suggested,
        null,
        pair.left.selected,
        entry
    )
}

internal fun overlayVisibleIndices(
    overlayEntries: List<StreamHistoryEntry>,
    bookmarksTab: Boolean,
    currentEntry: StreamHistoryEntry?,
    isBookmarked: (StreamHistoryEntry) -> Boolean,
    isEntryCompared: (StreamHistoryEntry) -> Boolean
): List<Int> = overlayEntries.indices.toList().let { indices ->
    if (bookmarksTab) {
        indices.filter { isBookmarked(overlayEntries[it]) }
            .sortedBy { isEntryCompared(overlayEntries[it]) }
    } else {
        recentHistoryIndices(overlayEntries, indices, currentEntry)
    }
}

internal fun overlayPositionOf(visibleIndices: List<Int>, index: Int): Int = visibleIndices.indexOf(index)
    .let { if (it < 0) visibleIndices.indexOfFirst { visible -> visible >= index } else it }
    .let { if (it < 0) visibleIndices.lastIndex else it }
    .coerceAtLeast(0)

internal class CompareOverlayPage(
    val overlayEntries: List<StreamHistoryEntry>,
    val visibleIndices: List<Int>,
    visibleRowsPerPage: Int,
    historyOverlayIndex: Int,
    overlayDragPreviewIndex: Int?
) {
    val visiblePageSize = OVERLAY_GRID_COLUMNS * visibleRowsPerPage
    val pageCount = ((visibleIndices.size + visiblePageSize - 1) / visiblePageSize)
        .coerceAtLeast(1)
    val currentPage = (overlayPositionOf(visibleIndices, historyOverlayIndex) / visiblePageSize)
        .coerceIn(0, pageCount - 1)
    val pageStart = currentPage * visiblePageSize
    val pageEnd = kotlin.math.min(pageStart + visiblePageSize, visibleIndices.size)
    val pageEntries = visibleIndices.subList(pageStart, pageEnd).map { overlayEntries[it] }
    private val selectedPosition = overlayPositionOf(visibleIndices, overlayDragPreviewIndex ?: historyOverlayIndex)
        .coerceIn(pageStart, (pageEnd - 1).coerceAtLeast(pageStart))
    val selectedOffsetInPage = (selectedPosition - pageStart)
        .coerceIn(0, (pageEntries.size - 1).coerceAtLeast(0))
    val pageRows = ((pageEntries.size + OVERLAY_GRID_COLUMNS - 1) / OVERLAY_GRID_COLUMNS)
        .coerceAtLeast(1)

    fun absoluteIndex(offsetInPage: Int): Int = visibleIndices[pageStart + offsetInPage]

    fun indexOnPage(targetPage: Int): Int {
        val targetStart = targetPage * visiblePageSize
        val targetPageCount = kotlin.math.min(
            visiblePageSize,
            visibleIndices.size - targetStart
        ).coerceAtLeast(1)
        val targetOffset = selectedOffsetInPage.coerceIn(
            0,
            targetPageCount - 1
        )
        return visibleIndices[targetStart + targetOffset]
    }

    fun prefetchUrls(): Set<String> {
        val pagesToPrefetch = LinkedHashSet<Int>().apply {
            add(currentPage)
            if (currentPage < pageCount - 1) {
                add(currentPage + 1)
            }
        }
        val urlsToPrefetch = LinkedHashSet<String>()
        pagesToPrefetch.forEach { page ->
            val start = page * visiblePageSize
            val end = kotlin.math.min(start + visiblePageSize, visibleIndices.size)
            for (index in start until end) {
                val url = overlayEntries[visibleIndices[index]].streamEntity.thumbnailUrl
                if (!url.isNullOrBlank()) {
                    urlsToPrefetch.add(url)
                }
            }
        }
        return urlsToPrefetch
    }
}
