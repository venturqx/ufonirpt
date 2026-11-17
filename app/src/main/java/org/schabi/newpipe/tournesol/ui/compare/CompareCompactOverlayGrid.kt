package org.schabi.newpipe.tournesol.ui.compare

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.schabi.newpipe.R
import org.schabi.newpipe.database.history.model.StreamHistoryEntry

internal val OVERLAY_ROW_SPACING = 0.dp
internal val OVERLAY_COLUMN_SPACING = 6.dp
internal val OVERLAY_CARD_HEIGHT = 62.dp

private fun Modifier.overlayGridGestures(
    overlay: CompareCompactOverlayState,
    choices: CompareCompactOverlayChoices,
    page: CompareCompactOverlayPage,
    metrics: CompareCompactOverlayGridMetrics,
    onPick: (Int) -> Unit
): Modifier {
    val hitTestOverlayIndex: (Offset) -> Int? = { localPosition ->
        metrics.hitOffsetInPage(
            localPosition.x,
            localPosition.y,
            overlay.gridSize.width.toFloat(),
            overlay.gridSize.height.toFloat(),
            page.pageEntries.size
        )?.let { offsetInPage ->
            page.absoluteIndex(offsetInPage)
                .takeUnless { isSameVideo(choices.entries[it], choices.against) }
        }
    }
    return pointerInput(
        overlay.show,
        page.pageStart,
        page.pageEnd,
        page.pageEntries.size,
        overlay.gridSize,
        COMPACT_OVERLAY_GRID_COLUMNS,
        metrics.cardHeightPx,
        metrics.rowSpacingPx,
        metrics.columnSpacingPx,
        choices.avoid,
        choices.against
    ) {
        if (!overlay.show) {
            return@pointerInput
        }
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var pointerId = down.id
            var releasedOnIndex: Int? = null
            var previewIndex = hitTestOverlayIndex(down.position)
            overlay.dragPreviewIndex = previewIndex
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes
                    .firstOrNull { it.id == pointerId }
                    ?: break
                pointerId = change.id
                val hoveredIndex = hitTestOverlayIndex(change.position)
                val insideGrid = isInsideOverlayGrid(
                    change.position.x,
                    change.position.y,
                    overlay.gridSize.width.toFloat(),
                    overlay.gridSize.height.toFloat()
                )
                previewIndex = when {
                    hoveredIndex != null -> hoveredIndex
                    insideGrid -> previewIndex
                    else -> null
                }
                overlay.dragPreviewIndex = previewIndex
                if (!change.pressed) {
                    releasedOnIndex = hoveredIndex.takeUnless { change.isConsumed }
                    break
                }
            }
            overlay.dragPreviewIndex = null
            if (releasedOnIndex != null) {
                onPick(releasedOnIndex)
            }
        }
    }
}

@Composable
internal fun CompareCompactOverlayGrid(
    state: CompareUiState,
    overlay: CompareCompactOverlayState,
    choices: CompareCompactOverlayChoices,
    page: CompareCompactOverlayPage,
    metrics: CompareCompactOverlayGridMetrics,
    isEntryCompared: (StreamHistoryEntry) -> Boolean,
    comparisonCountOf: (StreamHistoryEntry) -> Int,
    onPick: (Int) -> Unit,
    onPin: (StreamHistoryEntry) -> Unit,
    onDeleteBookmark: (StreamHistoryEntry) -> Unit,
    onNavigateToVideo: ((Int, String, String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val accentColor = compactAccent(overlay.target)
    val againstColor = if (overlay.target == OverlayTarget.RIGHT) {
        compactAccent(OverlayTarget.LEFT)
    } else {
        compactAccent(OverlayTarget.RIGHT)
    }
    val pageEntries = page.pageEntries
    Column(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                if (overlay.show) {
                    val bounds = coordinates.boundsInRoot()
                    overlay.gridBounds = bounds
                    overlay.gridSize = coordinates.size
                }
            }
            .overlayGridGestures(overlay, choices, page, metrics, onPick),
        verticalArrangement = Arrangement.spacedBy(OVERLAY_ROW_SPACING)
    ) {
        if (overlay.bookmarksTab && pageEntries.isEmpty()) {
            Text(
                text = stringResource(R.string.compare_bookmarks_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = colorResource(R.color.tournesol_on_overlay).copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                textAlign = TextAlign.Center
            )
        }
        for (row in 0 until page.pageRows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(OVERLAY_COLUMN_SPACING)
            ) {
                for (column in 0 until COMPACT_OVERLAY_GRID_COLUMNS) {
                    val offsetInPage = row * COMPACT_OVERLAY_GRID_COLUMNS + column
                    if (offsetInPage < pageEntries.size) {
                        val absoluteIndex = page.absoluteIndex(offsetInPage)
                        val overlayEntry = pageEntries[offsetInPage]
                        val against = isSameVideo(overlayEntry, choices.against)
                        CompareHistoryOverlayGridCard(
                            entry = overlayEntry,
                            against = against,
                            againstColor = againstColor,
                            playing = isSameVideo(overlayEntry, state.currentEntry),
                            selected = !against && offsetInPage == page.selectedOffsetInPage &&
                                (
                                    !overlay.bookmarksTab ||
                                        absoluteIndex == (overlay.dragPreviewIndex ?: overlay.index)
                                    ),
                            accentColor = accentColor,
                            bookmarked = state.isBookmarked(overlayEntry),
                            onRemoveBookmark = { onDeleteBookmark(overlayEntry) },
                            onPin = { onPin(overlayEntry) },
                            onNoteClick = { overlay.noteDialogEntry = overlayEntry },
                            hasNote = state.noteOf(overlayEntry).isNotBlank(),
                            compared = isEntryCompared(overlayEntry),
                            comparisonCount = comparisonCountOf(overlayEntry),
                            alternate = row % 2 == 1,
                            onClick = onClick@{
                                if (against) return@onClick
                                onPick(absoluteIndex)
                            },
                            onLongClick = {
                                overlay.show = false
                                overlayEntry.streamEntity.let {
                                    onNavigateToVideo?.invoke(it.serviceId, it.url, it.title)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(OVERLAY_CARD_HEIGHT)
                        )
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(OVERLAY_CARD_HEIGHT)
                        )
                    }
                }
            }
        }
    }
}
