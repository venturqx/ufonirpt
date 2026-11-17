package org.schabi.newpipe.tournesol.ui.lollipop

internal fun selectionAfterTap(selected: Int?, hit: Int?): Int? = when (hit) {
    null -> selected
    selected -> null
    else -> hit
}
