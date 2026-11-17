package org.schabi.newpipe.tournesol.ui.compare

internal enum class CompareHistoryCardHighlight { SELECTED, AGAINST, ALTERNATE, NONE }

internal fun compareHistoryCardHighlight(
    selected: Boolean,
    against: Boolean,
    alternate: Boolean
): CompareHistoryCardHighlight = when {
    selected -> CompareHistoryCardHighlight.SELECTED
    against -> CompareHistoryCardHighlight.AGAINST
    alternate -> CompareHistoryCardHighlight.ALTERNATE
    else -> CompareHistoryCardHighlight.NONE
}

internal fun compareHistoryCardShowsPlayingPulse(
    playing: Boolean,
    selected: Boolean,
    against: Boolean
): Boolean = playing && (selected || against)

internal fun compareHistoryCardContentAlpha(against: Boolean): Float = if (against) 0.35f else 1f
