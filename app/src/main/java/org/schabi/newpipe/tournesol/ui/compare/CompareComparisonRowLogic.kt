package org.schabi.newpipe.tournesol.ui.compare

internal fun comparisonLeftWins(score: Int?): Boolean = score != null && score < 0

internal fun comparisonRightWins(score: Int?): Boolean = score != null && score > 0
