package org.schabi.newpipe.tournesol.ui.feed

import android.os.Bundle
import org.schabi.newpipe.database.stream.StreamWithState

enum class FeedOrder {
    CHRONOLOGICAL,
    CHRONO_FAIR;

    fun sort(streams: List<StreamWithState>): List<StreamWithState> = when (this) {
        CHRONOLOGICAL -> streams
        CHRONO_FAIR -> ChronoFair.rank(streams)
    }

    fun putInto(arguments: Bundle) = arguments.putString(KEY, name)

    companion object {
        private const val KEY = "ARG_FEED_ORDER"

        fun from(arguments: Bundle?): FeedOrder = arguments?.getString(KEY)?.let(::valueOf) ?: CHRONOLOGICAL
    }
}
