package org.schabi.newpipe.tournesol.ui.compare

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import org.schabi.newpipe.R
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.tournesol.ui.LocalCompareScale
import org.schabi.newpipe.ui.components.items.Stream
import org.schabi.newpipe.ui.components.items.stream.StreamThumbnail

@Composable
@OptIn(ExperimentalFoundationApi::class)
internal fun CompareHistoryOverlayGridCard(
    entry: StreamHistoryEntry,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    alternate: Boolean = false,
    bookmarked: Boolean = false,
    onRemoveBookmark: () -> Unit = {},
    onPin: () -> Unit = {},
    onNoteClick: () -> Unit = {},
    compared: Boolean = false,
    comparisonCount: Int = 0,
    hasNote: Boolean = false,
    against: Boolean = false,
    againstColor: Color = accentColor,
    playing: Boolean = false
) {
    val playingPulse = if (compareHistoryCardShowsPlayingPulse(playing, selected, against)) rememberPlayingPulse() else null
    val scale = LocalCompareScale.current
    val contentAlpha = compareHistoryCardContentAlpha(against)
    val rowBackground = compareHistoryCardBackground(
        highlight = compareHistoryCardHighlight(selected, against, alternate),
        accentColor = accentColor,
        againstColor = againstColor
    )
    Row(
        modifier = Modifier
            .then(modifier)
            .background(rowBackground)
            .drawBehind {
                val barAlpha = playingPulse?.value ?: 1f
                if (selected) {
                    drawRect(accentColor, size = Size(3.dp.toPx(), size.height), alpha = barAlpha)
                }
                if (against) {
                    drawRect(againstColor, size = Size(3.dp.toPx(), size.height), alpha = barAlpha)
                }
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 8.dp * scale),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompareHistoryCardThumbnail(
            entry = entry,
            compared = compared,
            modifier = Modifier
                .padding(vertical = 6.dp * scale)
                .alpha(contentAlpha)
        )
        CompareHistoryCardMeta(
            entry = entry,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp * scale)
                .padding(vertical = 6.dp * scale)
                .alpha(contentAlpha)
        )
        if (comparisonCount > 0) {
            CompareHistoryCardComparisonCount(
                comparisonCount = comparisonCount,
                modifier = Modifier
                    .padding(start = 6.dp * scale)
                    .alpha(contentAlpha)
            )
        }
        CompareHistoryCardActions(
            bookmarked = bookmarked,
            hasNote = hasNote,
            accentColor = accentColor,
            onBookmarkClick = if (bookmarked) onRemoveBookmark else onPin,
            onNoteClick = onNoteClick
        )
    }
}

@Composable
private fun compareHistoryCardBackground(
    highlight: CompareHistoryCardHighlight,
    accentColor: Color,
    againstColor: Color
): Color = when (highlight) {
    CompareHistoryCardHighlight.SELECTED -> accentColor.copy(alpha = 0.14f)
    CompareHistoryCardHighlight.AGAINST -> againstColor.copy(alpha = 0.08f)
    CompareHistoryCardHighlight.ALTERNATE -> colorResource(R.color.tournesol_on_overlay).copy(alpha = 0.025f)
    CompareHistoryCardHighlight.NONE -> Color.Transparent
}

@Composable
private fun CompareHistoryCardThumbnail(
    entry: StreamHistoryEntry,
    compared: Boolean,
    modifier: Modifier = Modifier
) {
    val scale = LocalCompareScale.current
    val stream = remember(entry) { Stream(entry.toStreamInfoItem()) }
    Box(modifier = modifier) {
        StreamThumbnail(
            stream = stream,
            showProgress = false,
            showDuration = true,
            durationTextStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(6.dp * scale))
        )
        if (compared) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.compare_already_compared),
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(3.dp * scale)
                    .size(16.dp * scale)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            )
        }
    }
}

@Composable
private fun CompareHistoryCardMeta(
    entry: StreamHistoryEntry,
    modifier: Modifier = Modifier
) {
    val titleColor = compareMetaTitleColor()
    val uploaderColor = compareMetaUploaderColor()
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = entry.streamEntity.title,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 12.sp
            ),
            color = titleColor,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        if (entry.streamEntity.uploader.isNotBlank()) {
            Text(
                text = entry.streamEntity.uploader,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = uploaderColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompareHistoryCardComparisonCount(
    comparisonCount: Int,
    modifier: Modifier = Modifier
) {
    val uploaderColor = compareMetaUploaderColor()
    val countDescription = pluralStringResource(
        R.plurals.compare_comparison_count,
        comparisonCount,
        comparisonCount
    )
    Text(
        text = comparisonCount.toString(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = uploaderColor,
        maxLines = 1,
        modifier = modifier.semantics { contentDescription = countDescription }
    )
}

@Composable
private fun CompareHistoryCardActions(
    bookmarked: Boolean,
    hasNote: Boolean,
    accentColor: Color,
    onBookmarkClick: () -> Unit,
    onNoteClick: () -> Unit
) {
    val scale = LocalCompareScale.current
    val uploaderColor = compareMetaUploaderColor()
    Column(
        modifier = Modifier
            .width(40.dp * scale)
            .fillMaxHeight()
    ) {
        val inactiveTint = uploaderColor.copy(alpha = 0.45f)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(onClick = onBookmarkClick),
            contentAlignment = Alignment.Center
        ) {
            if (bookmarked) {
                Icon(
                    imageVector = Icons.Rounded.Bookmark,
                    contentDescription = stringResource(R.string.rate_later_delete),
                    tint = accentColor,
                    modifier = Modifier.size(24.dp * scale)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.BookmarkBorder,
                    contentDescription = stringResource(R.string.rate_later),
                    tint = inactiveTint,
                    modifier = Modifier.size(24.dp * scale)
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(onClick = onNoteClick),
            contentAlignment = Alignment.Center
        ) {
            if (hasNote) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = stringResource(R.string.rate_later_note),
                    tint = accentColor,
                    modifier = Modifier.size(24.dp * scale)
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.NoteAdd,
                    contentDescription = stringResource(R.string.rate_later_note_add),
                    tint = inactiveTint,
                    modifier = Modifier.size(24.dp * scale)
                )
            }
        }
    }
}

@Composable
internal fun RateLaterNoteDialog(
    entry: StreamHistoryEntry,
    initialNote: String,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val stream = remember(entry) { Stream(entry.toStreamInfoItem()) }
    var text by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialNote, TextRange(initialNote.length)))
    }
    val focusRequester = remember { FocusRequester() }
    val onSurface = MaterialTheme.colorScheme.onSurface
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        shape = RoundedCornerShape(12.dp),
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StreamThumbnail(
                    stream = stream,
                    showProgress = false,
                    showDuration = false,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(64.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(6.dp))
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = entry.streamEntity.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.streamEntity.uploader.isNotBlank()) {
                        Text(
                            text = entry.streamEntity.uploader,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurface.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        text = {
            val windowFocused = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(windowFocused) {
                if (windowFocused) focusRequester.requestFocus()
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = {
                    Text(
                        text = stringResource(R.string.rate_later_note_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = onSurface.copy(alpha = 0.4f)
                    )
                },
                minLines = 5,
                maxLines = 12,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    cursorColor = accentColor
                )
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text.text.trim()) },
                colors = ButtonDefaults.textButtonColors(contentColor = accentColor)
            ) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = onSurface.copy(alpha = 0.7f))
            ) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
internal fun CompareHistoryOverlayTab(
    @DrawableRes icon: Int,
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val tint = colorResource(R.color.tournesol_on_overlay)
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) accentColor.copy(alpha = 0.2f) else Color.Transparent)
            .border(1.dp, if (selected) accentColor.copy(alpha = 0.5f) else tint.copy(alpha = 0.2f), shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}
