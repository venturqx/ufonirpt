package org.schabi.newpipe.tournesol.ui.feed

import java.time.Duration
import java.time.OffsetDateTime
import org.schabi.newpipe.database.stream.StreamWithState

object ChronoFair {
    fun rank(streams: List<StreamWithState>, now: OffsetDateTime = OffsetDateTime.now()): List<StreamWithState> {
        val (undated, dated) = streams.partition { it.stream.uploadDate == null }
        val countPerChannel = HashMap<String, Long>()
        val scored = dated.sortedByDescending { it.stream.uploadDate }.map { item ->
            val channel = item.stream.uploaderUrl ?: item.stream.uploader
            val rankInChannel = (countPerChannel[channel] ?: 0L) + 1
            countPerChannel[channel] = rankInChannel
            val ageSeconds = Duration.between(item.stream.uploadDate, now).seconds.coerceAtLeast(0)
            item to ageSeconds * rankInChannel
        }
        return undated + scored.sortedBy { it.second }.map { it.first }
    }
}
