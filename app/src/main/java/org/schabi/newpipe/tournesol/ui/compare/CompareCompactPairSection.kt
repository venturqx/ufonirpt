package org.schabi.newpipe.tournesol.ui.compare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import org.schabi.newpipe.R
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.ui.components.items.Stream
import org.schabi.newpipe.ui.components.items.stream.StreamThumbnail

internal fun compactAccent(target: OverlayTarget): Color = when (target) {
    OverlayTarget.LEFT -> Color(0xFF42A5F5)
    OverlayTarget.RIGHT -> Color(0xFFE57373)
}

@Composable
private fun HistoryStepButtons(
    tint: Color,
    canStepUp: Boolean,
    canStepDown: Boolean,
    playing: Boolean,
    playOnEnd: Boolean,
    randomizeDescription: String,
    onStepUp: () -> Unit,
    onRandomize: () -> Unit,
    onStepDown: () -> Unit
) {
    Box {
        Column(modifier = Modifier.height(80.dp)) {
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = canStepUp, onClick = onStepUp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.compare_history_previous),
                    tint = tint.copy(alpha = if (canStepUp) 0.85f else 0.25f),
                    modifier = Modifier.size(26.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onRandomize),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_casino),
                    contentDescription = randomizeDescription,
                    tint = tint.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = canStepDown, onClick = onStepDown),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.compare_history_next),
                    tint = tint.copy(alpha = if (canStepDown) 0.85f else 0.25f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        if (playing) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(R.string.compare_playing),
                tint = tint,
                modifier = Modifier
                    .align(if (playOnEnd) Alignment.CenterEnd else Alignment.CenterStart)
                    .offset(x = if (playOnEnd) 5.dp else (-7).dp)
                    .size(16.dp)
            )
        }
    }
}

private fun Modifier.pulsingBorder(color: Color, alpha: State<Float>): Modifier = drawWithContent {
    drawContent()
    val stroke = 2.dp.toPx()
    drawRoundRect(
        color = color.copy(alpha = alpha.value),
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(10.dp.toPx() - stroke / 2),
        style = Stroke(stroke)
    )
}

@Composable
internal fun CompareCompactPairSection(
    pair: CompareCompactPair,
    selection: CompareCompactSelectionState,
    overlay: CompareCompactOverlayState,
    isDraggingLeft: State<Boolean>,
    isDraggingRight: State<Boolean>,
    playingPulse: State<Float>?,
    onNavigateToVideo: ((Int, String, String) -> Unit)?,
    onRandomizeLeft: () -> Unit,
    onRandomizeRight: () -> Unit,
    onDropSuggestion: (SuggestionSlot) -> Unit
) {
    val scale = LocalCompareScale.current
    val left = pair.left
    val right = pair.right
    val showLeftContent = left.showContent
    val showRightContent = right.showContent
    val openHistoryOverlay: (CompareCompactSide) -> Unit = { side ->
        overlay.open(side.target, side.entries, selection.historyIndex(side.target))
    }
    if (showLeftContent || showRightContent) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp * scale)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (showLeftContent) {
                            CompareCompactStepButtons(
                                side = left,
                                other = right,
                                selection = selection,
                                onRandomizeSuggestion = onRandomizeLeft,
                                onDropSuggestion = onDropSuggestion
                            )
                            CompareCompactThumbnail(
                                side = left,
                                dragging = isDraggingLeft.value,
                                playingPulse = playingPulse,
                                onClick = { openHistoryOverlay(left) },
                                onLongClick = { openCompactSideVideo(left, onNavigateToVideo) },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }

                        if (showLeftContent && showRightContent) {
                            Text(
                                text = stringResource(R.string.compare_vs),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colorResource(R.color.tournesol_chip_bg_selected)
                            )
                        }

                        if (showRightContent) {
                            CompareCompactThumbnail(
                                side = right,
                                dragging = isDraggingRight.value,
                                playingPulse = playingPulse,
                                onClick = { openHistoryOverlay(right) },
                                onLongClick = { openCompactSideVideo(right, onNavigateToVideo) },
                                modifier = Modifier.weight(1f)
                            )
                            CompareCompactStepButtons(
                                side = right,
                                other = left,
                                selection = selection,
                                onRandomizeSuggestion = onRandomizeRight,
                                onDropSuggestion = onDropSuggestion
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompareCompactSideLabel(
                    side = left,
                    onClick = { openHistoryOverlay(left) },
                    onLongClick = { openCompactSideVideo(left, onNavigateToVideo) },
                    modifier = Modifier.weight(1f)
                )
                CompareCompactSideLabel(
                    side = right,
                    onClick = { openHistoryOverlay(right) },
                    onLongClick = { openCompactSideVideo(right, onNavigateToVideo) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompareCompactStepButtons(
    side: CompareCompactSide,
    other: CompareCompactSide,
    selection: CompareCompactSelectionState,
    onRandomizeSuggestion: () -> Unit,
    onDropSuggestion: (SuggestionSlot) -> Unit
) {
    val isLeft = side.target == OverlayTarget.LEFT
    val stepTo: (Int?) -> Unit = { index ->
        index?.let {
            selection.select(side.target, it)
            if (side.hasSuggested) onDropSuggestion(side.slot)
        }
    }
    HistoryStepButtons(
        tint = compactAccent(side.target),
        canStepUp = side.stepUp != null,
        canStepDown = side.stepDown != null,
        playing = side.isCurrent,
        playOnEnd = isLeft,
        randomizeDescription = stringResource(
            if (isLeft) R.string.compare_randomize_left else R.string.compare_randomize_right
        ),
        onStepUp = { stepTo(side.stepUp) },
        onRandomize = {
            if (side.hasSuggested || other.hasSuggested) {
                onRandomizeSuggestion()
            } else {
                selection.randomize(side, other)
            }
        },
        onStepDown = { stepTo(side.stepDown) }
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CompareCompactThumbnail(
    side: CompareCompactSide,
    dragging: Boolean,
    playingPulse: State<Float>?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = LocalCompareScale.current
    val accent = compactAccent(side.target)
    val isCurrent = side.isCurrent
    val suggested = side.suggested
    val selected = side.selected
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (dragging) {
            Image(
                painter = painterResource(R.drawable.ic_arrow_drop_down),
                contentDescription = null,
                colorFilter = ColorFilter.tint(accent),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-18).dp)
                    .size(28.dp)
                    .zIndex(2f)
            )
        }
        Surface(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                )
                .then(
                    if (isCurrent && playingPulse != null) {
                        Modifier.pulsingBorder(accent, playingPulse)
                    } else {
                        Modifier
                    }
                ),
            shape = RoundedCornerShape(10.dp),
            border = if (isCurrent) null else BorderStroke(2.dp, accent),
            color = MaterialTheme.colorScheme.surface
        ) {
            Box(
                modifier = Modifier
                    .padding(2.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                if (suggested != null) {
                    SuggestedVideoThumbnail(
                        thumbnailUrl = suggested.thumbnailUrl,
                        thumbnailHeight = 52.dp * scale
                    )
                } else if (selected != null) {
                    CompareVideoThumbnailCard(
                        entry = selected,
                        thumbnailHeight = 52.dp * scale,
                        showMeta = false,
                        contentScale = ContentScale.Fit
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CompareCompactSideLabel(
    side: CompareCompactSide,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        CompareSideLabel(
            title = side.title,
            uploader = side.uploader,
            textAlign = TextAlign.Start,
            fixedTitleLines = 2
        )
    }
}

@Composable
internal fun CompareCompactNotes(state: CompareUiState, pair: CompareCompactPair) {
    val scale = LocalCompareScale.current
    val leftNote = pair.left.selected?.takeIf { !pair.left.hasSuggested }?.let(state::noteOf).orEmpty()
    val rightNote = pair.right.selected?.takeIf { !pair.right.hasSuggested }?.let(state::noteOf).orEmpty()
    if (leftNote.isNotBlank() || rightNote.isNotBlank()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp * scale)
        ) {
            CompareNoteLabel(
                note = leftNote,
                color = shadedAccent(compactAccent(OverlayTarget.LEFT)),
                iconSize = 18.dp * scale,
                mirrored = false,
                modifier = Modifier.weight(1f)
            )
            CompareNoteLabel(
                note = rightNote,
                color = shadedAccent(compactAccent(OverlayTarget.RIGHT)),
                iconSize = 18.dp * scale,
                mirrored = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CompareNoteLabel(
    note: String,
    color: Color,
    iconSize: Dp,
    mirrored: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(
            6.dp,
            if (mirrored) Alignment.End else Alignment.Start
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (note.isNotBlank()) {
            val icon = @Composable {
                Icon(
                    painter = painterResource(R.drawable.ic_edit_note),
                    contentDescription = stringResource(R.string.rate_later_note_label),
                    tint = color,
                    modifier = Modifier.size(iconSize)
                )
            }
            if (!mirrored) icon()
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = color,
                textAlign = if (mirrored) TextAlign.End else TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (mirrored) icon()
        }
    }
}

@Composable
internal fun CompareSideLabel(
    title: String,
    uploader: String,
    textAlign: TextAlign,
    fixedTitleLines: Int? = null
) {
    val titleColor = compareMetaTitleColor()
    val uploaderColor = compareMetaUploaderColor()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = titleColor,
            textAlign = textAlign,
            modifier = Modifier.fillMaxWidth(),
            minLines = fixedTitleLines ?: 1,
            maxLines = fixedTitleLines ?: 3,
            overflow = TextOverflow.Ellipsis
        )
        if (uploader.isNotBlank() || fixedTitleLines != null) {
            Text(
                text = uploader,
                style = MaterialTheme.typography.labelSmall,
                color = uploaderColor,
                textAlign = textAlign,
                modifier = Modifier.fillMaxWidth(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CompareVideoThumbnailCard(
    entry: StreamHistoryEntry,
    thumbnailHeight: androidx.compose.ui.unit.Dp = 88.dp,
    showMeta: Boolean = true,
    contentScale: ContentScale = ContentScale.Crop
) {
    val stream = remember(entry) { Stream(entry.toStreamInfoItem()) }
    val thumbnailDescription = stringResource(R.string.compare_thumbnail_description)
    Column(modifier = if (showMeta) Modifier.fillMaxWidth() else Modifier) {
        Box {
            StreamThumbnail(
                stream = stream,
                showProgress = false,
                durationAlignment = Alignment.BottomEnd,
                durationTextStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                contentScale = contentScale,
                modifier = Modifier
                    .then(
                        if (showMeta) {
                            Modifier.fillMaxWidth()
                        } else {
                            Modifier.aspectRatio(16f / 9f)
                        }
                    )
                    .height(thumbnailHeight)
                    .semantics {
                        contentDescription = thumbnailDescription
                    }
            )
        }
        if (showMeta) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stream.name,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stream.uploaderName.orEmpty(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color(0xFF64B5F6),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SuggestedVideoThumbnail(
    thumbnailUrl: String?,
    thumbnailHeight: androidx.compose.ui.unit.Dp = 52.dp
) {
    val context = LocalContext.current
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(thumbnailUrl)
            .build(),
        imageLoader = context.imageLoader,
        contentDescription = stringResource(R.string.compare_thumbnail_description),
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .aspectRatio(16f / 9f)
            .height(thumbnailHeight)
    )
}
