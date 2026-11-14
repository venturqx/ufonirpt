package org.schabi.newpipe.tournesol.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FirstPage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil3.imageLoader
import coil3.request.ImageRequest
import org.schabi.newpipe.R
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.tournesol.ComparePairSelection

private val OVERLAY_ROW_SPACING = 0.dp
private val OVERLAY_COLUMN_SPACING = 6.dp
private val OVERLAY_CARD_HEIGHT = 62.dp

@Composable
internal fun CompareCompactHistoryOverlay(
    state: CompareUiState,
    pair: CompareCompactPair,
    selection: CompareCompactSelectionState,
    overlay: CompareCompactOverlayState,
    choices: CompareCompactOverlayChoices,
    context: Context,
    onDropSuggestion: (SuggestionSlot) -> Unit,
    onNavigateToVideo: ((Int, String, String) -> Unit)?,
    onPin: (StreamHistoryEntry) -> Unit,
    onDeleteBookmark: (StreamHistoryEntry) -> Unit,
    isPairCompared: (ComparePairSelection) -> Boolean,
    comparisonCountOf: (StreamHistoryEntry) -> Int
) {
    if (overlay.hasOpened) {
        val density = LocalDensity.current
        val overlayBackground = colorResource(R.color.tournesol_overlay_surface)
        val metrics = CompareCompactOverlayGridMetrics(
            cardHeightPx = with(density) { OVERLAY_CARD_HEIGHT.roundToPx() },
            rowSpacingPx = with(density) { OVERLAY_ROW_SPACING.roundToPx() },
            columnSpacingPx = with(density) { OVERLAY_COLUMN_SPACING.roundToPx() }
        )
        if (overlay.show) {
            Dialog(
                onDismissRequest = { overlay.show = false },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = false
                )
            ) {
                val overlayView = LocalView.current
                val lightOverlay = !isSystemInDarkTheme()
                SideEffect {
                    (overlayView.parent as? DialogWindowProvider)?.window?.let { window ->
                        WindowCompat.getInsetsController(window, overlayView)
                            .isAppearanceLightStatusBars = lightOverlay
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(overlayBackground)
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    CompareCompactHistoryOverlayBody(
                        state = state,
                        pair = pair,
                        selection = selection,
                        overlay = overlay,
                        choices = choices,
                        metrics = metrics,
                        context = context,
                        onDropSuggestion = onDropSuggestion,
                        onNavigateToVideo = onNavigateToVideo,
                        onPin = onPin,
                        onDeleteBookmark = onDeleteBookmark,
                        isPairCompared = isPairCompared,
                        comparisonCountOf = comparisonCountOf
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareCompactHistoryOverlayBody(
    state: CompareUiState,
    pair: CompareCompactPair,
    selection: CompareCompactSelectionState,
    overlay: CompareCompactOverlayState,
    choices: CompareCompactOverlayChoices,
    metrics: CompareCompactOverlayGridMetrics,
    context: Context,
    onDropSuggestion: (SuggestionSlot) -> Unit,
    onNavigateToVideo: ((Int, String, String) -> Unit)?,
    onPin: (StreamHistoryEntry) -> Unit,
    onDeleteBookmark: (StreamHistoryEntry) -> Unit,
    isPairCompared: (ComparePairSelection) -> Boolean,
    comparisonCountOf: (StreamHistoryEntry) -> Int
) {
    val overlayEntries = choices.entries
    val accentColor = compactAccent(overlay.target)
    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        val visibleRowsPerPage = metrics.visibleRowsPerPage(overlay.gridBounds?.height, overlay.rowsPerPage)
        LaunchedEffect(visibleRowsPerPage) {
            if (overlay.rowsPerPage != visibleRowsPerPage) {
                overlay.rowsPerPage = visibleRowsPerPage
            }
        }
        val isEntryCompared: (StreamHistoryEntry) -> Boolean = { entry ->
            overlayCandidatePair(overlay.target, entry, pair)?.let(isPairCompared) == true
        }
        val overlayOther = if (overlay.target == OverlayTarget.RIGHT) {
            pair.left.suggested to pair.left.selected
        } else {
            pair.right.suggested to pair.right.selected
        }
        val visibleIndices = remember(
            overlayEntries,
            choices.avoid,
            overlay.bookmarksTab,
            state.history.bookmarked,
            overlay.target,
            overlayOther
        ) {
            overlayVisibleIndices(
                overlayEntries,
                overlay.bookmarksTab,
                state.currentEntry,
                state::isBookmarked,
                isEntryCompared
            )
        }
        val page = CompareCompactOverlayPage(
            overlayEntries,
            visibleIndices,
            visibleRowsPerPage,
            overlay.index,
            overlay.dragPreviewIndex
        )
        val currentPage = page.currentPage
        LaunchedEffect(currentPage) {
            if (overlay.page != currentPage) {
                overlay.page = currentPage
            }
        }
        LaunchedEffect(
            overlay.show,
            overlay.target,
            currentPage,
            page.visiblePageSize,
            visibleIndices
        ) {
            if (!overlay.show || overlayEntries.isEmpty()) {
                return@LaunchedEffect
            }

            val imageLoader = context.imageLoader
            page.prefetchUrls().forEach { url ->
                imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .memoryCacheKey(url)
                        .diskCacheKey(url)
                        .build()
                )
            }
        }
        LaunchedEffect(page.pageStart, page.pageEnd) {
            overlay.dragPreviewIndex = null
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompareCompactOverlayHeader(
                bookmarksTab = overlay.bookmarksTab,
                accentColor = accentColor,
                pageLabel = "${currentPage + 1}/${page.pageCount}",
                onClose = { overlay.show = false }
            )
            CompareCompactOverlayGrid(
                state = state,
                overlay = overlay,
                choices = choices,
                page = page,
                metrics = metrics,
                isEntryCompared = isEntryCompared,
                comparisonCountOf = comparisonCountOf,
                onPick = { absoluteIndex ->
                    pickOverlayEntry(absoluteIndex, overlay, selection, onDropSuggestion)
                },
                onPin = onPin,
                onDeleteBookmark = onDeleteBookmark,
                onNavigateToVideo = onNavigateToVideo,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            CompareCompactOverlayFooter(
                overlay = overlay,
                page = page,
                accentColor = accentColor,
                context = context
            )
        }
    }
}

private fun pickOverlayEntry(
    absoluteIndex: Int,
    overlay: CompareCompactOverlayState,
    selection: CompareCompactSelectionState,
    onDropSuggestion: (SuggestionSlot) -> Unit
) {
    when (overlay.target) {
        OverlayTarget.LEFT -> {
            selection.leftHistoryIndex = absoluteIndex
            onDropSuggestion(SuggestionSlot.LEFT)
        }

        OverlayTarget.RIGHT -> {
            selection.rightHistoryIndex = absoluteIndex
            onDropSuggestion(SuggestionSlot.RIGHT)
        }
    }
    overlay.index = absoluteIndex
    overlay.show = false
}

@Composable
private fun CompareCompactOverlayHeader(
    bookmarksTab: Boolean,
    accentColor: Color,
    pageLabel: String,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                if (bookmarksTab) R.string.compare_tab_bookmarks else R.string.recent
            ),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = colorResource(R.color.tournesol_on_overlay),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 4.dp)
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accentColor.copy(alpha = 0.2f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Text(
                text = pageLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorResource(R.color.tournesol_on_overlay),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
            )
        }
        Image(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = stringResource(R.string.close),
            colorFilter = ColorFilter.tint(colorResource(R.color.tournesol_on_overlay)),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(48.dp)
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onClose)
                .padding(12.dp)
        )
    }
}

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
private fun CompareCompactOverlayGrid(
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

@Composable
private fun CompareCompactOverlayFooter(
    overlay: CompareCompactOverlayState,
    page: CompareCompactOverlayPage,
    accentColor: Color,
    context: Context
) {
    Box(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompareHistoryOverlayTab(
                icon = R.drawable.ic_history,
                label = stringResource(R.string.compare_tab_history),
                selected = !overlay.bookmarksTab,
                accentColor = accentColor,
                onClick = {
                    overlay.bookmarksTab = false
                    writeBookmarksTabPref(context, false)
                }
            )
            CompareHistoryOverlayTab(
                icon = R.drawable.ic_bookmark,
                label = stringResource(R.string.compare_tab_bookmarks),
                selected = overlay.bookmarksTab,
                accentColor = accentColor,
                onClick = {
                    overlay.bookmarksTab = true
                    writeBookmarksTabPref(context, true)
                }
            )
        }
        if (page.pageCount > 1) {
            CompareCompactOverlayPager(
                overlay = overlay,
                page = page,
                modifier = Modifier.fillMaxWidth().align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun CompareCompactOverlayPager(
    overlay: CompareCompactOverlayState,
    page: CompareCompactOverlayPage,
    modifier: Modifier = Modifier
) {
    val currentPage = page.currentPage
    val pageCount = page.pageCount
    val goToPage: (Int) -> Unit = { targetPage ->
        overlay.goToPage(page, targetPage)
    }
    val pagerTint = colorResource(R.color.tournesol_on_overlay)
    val pagerColors = IconButtonDefaults.iconButtonColors(
        contentColor = pagerTint,
        disabledContentColor = pagerTint.copy(alpha = 0.3f)
    )
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { goToPage(0) },
            enabled = currentPage > 0,
            colors = pagerColors
        ) {
            Icon(
                Icons.Rounded.FirstPage,
                contentDescription = stringResource(R.string.tournesol_page_first)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        IconButton(
            onClick = { goToPage((currentPage - 1).coerceAtLeast(0)) },
            enabled = currentPage > 0,
            colors = pagerColors
        ) {
            Icon(
                Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.tournesol_page_previous)
            )
        }
        IconButton(
            onClick = { goToPage((currentPage + 1).coerceAtMost(pageCount - 1)) },
            enabled = currentPage < pageCount - 1,
            colors = pagerColors
        ) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.tournesol_page_next)
            )
        }
        Spacer(modifier = Modifier.width(16.dp + 48.dp))
    }
}
