package org.schabi.newpipe.tournesol.ui.compare

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlin.random.Random
import org.schabi.newpipe.database.history.model.StreamHistoryEntry

private const val BOOKMARKS_TAB_PREF = "compare_picker_bookmarks_tab"

internal fun readBookmarksTabPref(context: Context): Boolean = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
    .getBoolean(BOOKMARKS_TAB_PREF, false)

internal fun writeBookmarksTabPref(context: Context, bookmarksTab: Boolean) {
    androidx.preference.PreferenceManager.getDefaultSharedPreferences(context)
        .edit().putBoolean(BOOKMARKS_TAB_PREF, bookmarksTab).apply()
}

internal class CompareCompactSelectionState(
    leftHistoryIndex: MutableIntState,
    rightHistoryIndex: MutableIntState,
    initialPairSeeded: MutableState<Boolean>,
    private val historyPicker: CompareHistoryPicker
) {
    var leftHistoryIndex by leftHistoryIndex
    var rightHistoryIndex by rightHistoryIndex
    var initialPairSeeded by initialPairSeeded
    private val leftAnchor = HistoryAnchor()
    private val rightAnchor = HistoryAnchor()

    fun historyIndex(target: OverlayTarget): Int = when (target) {
        OverlayTarget.LEFT -> leftHistoryIndex
        OverlayTarget.RIGHT -> rightHistoryIndex
    }

    fun select(target: OverlayTarget, index: Int) {
        when (target) {
            OverlayTarget.LEFT -> leftHistoryIndex = index
            OverlayTarget.RIGHT -> rightHistoryIndex = index
        }
    }

    fun followEntries(leftEntries: List<StreamHistoryEntry>, rightEntries: List<StreamHistoryEntry>) {
        if (leftAnchor.entries !== leftEntries) {
            leftAnchor.entries = leftEntries
            leftHistoryIndex = anchoredHistoryIndex(leftEntries, leftHistoryIndex, leftAnchor.entry)
        }
        if (rightAnchor.entries !== rightEntries) {
            rightAnchor.entries = rightEntries
            rightHistoryIndex = anchoredHistoryIndex(rightEntries, rightHistoryIndex, rightAnchor.entry)
        }
    }

    fun anchorTo(pair: CompareCompactPair) {
        leftAnchor.entry = pair.left.selected
        rightAnchor.entry = pair.right.selected
    }

    fun settle(
        leftEntries: List<StreamHistoryEntry>,
        rightEntries: List<StreamHistoryEntry>,
        seedAllowed: Boolean
    ) {
        val settled = settledHistoryIndices(
            leftEntries,
            rightEntries,
            CompactHistoryIndices(leftHistoryIndex, rightHistoryIndex, initialPairSeeded),
            seedAllowed
        )
        leftHistoryIndex = settled.left
        rightHistoryIndex = settled.right
        initialPairSeeded = settled.initialPairSeeded
    }

    fun keepSidesDistinct(pair: CompareCompactPair) {
        separatedRightIndex(pair, rightHistoryIndex)
            ?.let { rightHistoryIndex = it }
    }

    fun randomize(side: CompareCompactSide, other: CompareCompactSide) {
        val entries = side.entries
        if (entries.size >= 2) {
            val pool = randomHistoryPool(
                entries,
                historyIndex(side.target),
                other.entries,
                historyIndex(other.target)
            )
            historyPicker.pickIndex(pool.map { entries[it] })
                ?.let { select(side.target, pool[it]) }
        }
    }
}

internal class CompareCompactOverlayState(
    hasOpened: MutableState<Boolean>,
    rowsPerPage: MutableIntState,
    index: MutableIntState,
    page: MutableIntState,
    bookmarksTab: MutableState<Boolean>
) {
    var show by mutableStateOf(false)
    var hasOpened by hasOpened
    var rowsPerPage by rowsPerPage
    val pageSize: Int
        get() = COMPACT_OVERLAY_GRID_COLUMNS * rowsPerPage
    var index by index
    var page by page
    var bookmarksTab by bookmarksTab
    var noteDialogEntry by mutableStateOf<StreamHistoryEntry?>(null)
    var target by mutableStateOf(OverlayTarget.LEFT)
    var gridBounds by mutableStateOf<Rect?>(null)
    var gridSize by mutableStateOf(IntSize.Zero)
    var dragPreviewIndex by mutableStateOf<Int?>(null)

    fun open(target: OverlayTarget, targetEntries: List<StreamHistoryEntry>, selectedIndex: Int) {
        if (targetEntries.isNotEmpty()) {
            this.target = target
            index = selectedIndex.coerceIn(0, targetEntries.lastIndex)
            page = index / pageSize.coerceAtLeast(1)
            hasOpened = true
            show = true
        }
    }

    fun onShowChanged() {
        if (show) {
            hasOpened = true
        } else {
            gridBounds = null
            gridSize = IntSize.Zero
            dragPreviewIndex = null
        }
    }

    fun resetPosition() {
        index = 0
        page = 0
    }

    fun keepInRange(entryCount: Int, overlayPageSize: Int) {
        if (show && entryCount > 0) {
            index = index.coerceIn(0, entryCount - 1)
            val maxPage = ((entryCount - 1) / overlayPageSize).coerceAtLeast(0)
            page = (index / overlayPageSize).coerceIn(0, maxPage)
        }
    }

    fun goToPage(overlayPage: CompareCompactOverlayPage, targetPage: Int) {
        page = targetPage
        index = overlayPage.indexOnPage(targetPage)
    }
}

@Composable
internal fun rememberCompareCompactSelectionState(): CompareCompactSelectionState {
    val leftHistoryIndex = rememberSaveable { mutableIntStateOf(0) }
    val rightHistoryIndex = rememberSaveable { mutableIntStateOf(0) }
    val initialPairSeeded = rememberSaveable { mutableStateOf(false) }
    val historyPicker = remember { CompareHistoryPicker(Random.Default) }
    return remember {
        CompareCompactSelectionState(leftHistoryIndex, rightHistoryIndex, initialPairSeeded, historyPicker)
    }
}

@Composable
internal fun rememberCompareCompactOverlayState(context: Context): CompareCompactOverlayState {
    val hasOpened = rememberSaveable { mutableStateOf(false) }
    val rowsPerPage = rememberSaveable { mutableIntStateOf(4) }
    val index = rememberSaveable { mutableIntStateOf(0) }
    val page = rememberSaveable { mutableIntStateOf(0) }
    val bookmarksTab = rememberSaveable {
        mutableStateOf(
            readBookmarksTabPref(context)
        )
    }
    return remember {
        CompareCompactOverlayState(hasOpened, rowsPerPage, index, page, bookmarksTab)
    }
}
