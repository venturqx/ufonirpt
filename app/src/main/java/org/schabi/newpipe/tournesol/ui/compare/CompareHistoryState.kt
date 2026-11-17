package org.schabi.newpipe.tournesol.ui.compare

import androidx.annotation.StringRes
import java.time.OffsetDateTime
import kotlin.math.abs
import org.schabi.newpipe.R
import org.schabi.newpipe.database.history.model.StreamHistoryEntry
import org.schabi.newpipe.tournesol.CompareComparisonVideo
import org.schabi.newpipe.tournesol.CompareRepository
import org.schabi.newpipe.tournesol.ui.TournesolVideoRef

internal sealed interface CompareHistoryState {
    val entries: List<StreamHistoryEntry>
        get() = emptyList()

    val pinned: Set<Pair<Int, String>>
        get() = emptySet()

    val bookmarked: Set<Pair<Int, String>>
        get() = emptySet()

    val notes: Map<Pair<Int, String>, String>
        get() = emptyMap()

    @get:StringRes
    val noPairMessageRes: Int

    data object Loading : CompareHistoryState {
        override val noPairMessageRes = R.string.compare_loading_history
    }

    data object Unavailable : CompareHistoryState {
        override val noPairMessageRes = R.string.compare_history_unavailable
    }

    data object Empty : CompareHistoryState {
        override val noPairMessageRes = R.string.compare_history_empty
    }

    data class Ready(
        override val entries: List<StreamHistoryEntry>,
        override val pinned: Set<Pair<Int, String>> = emptySet(),
        override val bookmarked: Set<Pair<Int, String>> = pinned,
        override val notes: Map<Pair<Int, String>, String> = emptyMap()
    ) : CompareHistoryState {
        override val noPairMessageRes = R.string.compare_history_unavailable
    }
}

internal fun CompareHistoryState.released(): CompareHistoryState = if (this is CompareHistoryState.Ready) CompareHistoryState.Unavailable else this

internal fun prepareHistory(
    entries: List<StreamHistoryEntry>,
    current: TournesolVideoRef?,
    rateLater: List<RateLaterEntry> = emptyList(),
    uidOf: (url: String, serviceId: Int) -> String? = CompareRepository::buildTournesolUid
): CompareHistoryState {
    val merged = withRateLaterFirst(
        entries.sortedByDescending { it.accessDate },
        rateLater.filterNot { it.noteOnly },
        uidOf
    )
    val sorted = merged.entries
    val active = rateLater.filter { it.active }
    val filtered = if (current == null) {
        sorted
    } else {
        sorted.filterNot { entry ->
            entry.streamEntity.serviceId == current.serviceId &&
                entry.streamEntity.url == current.url
        }
    }
    val pinned = sorted.take(active.size).mapTo(HashSet(), ::streamKey) +
        active.map { it.stream.serviceId to it.stream.url }
    return if (filtered.isEmpty()) {
        CompareHistoryState.Empty
    } else {
        val notes = rateLater.filter { it.note.isNotBlank() }
            .associate { (it.stream.serviceId to it.stream.url) to it.note }
        CompareHistoryState.Ready(filtered, pinned, pinned + merged.inactiveKeys, notes)
    }
}

internal fun streamKey(entry: StreamHistoryEntry): Pair<Int, String> = entry.streamEntity.serviceId to entry.streamEntity.url

private class RateLaterMerge(
    val entries: List<StreamHistoryEntry>,
    val inactiveKeys: Set<Pair<Int, String>>
)

private fun withRateLaterFirst(
    sorted: List<StreamHistoryEntry>,
    rateLater: List<RateLaterEntry>,
    uidOf: (url: String, serviceId: Int) -> String?
): RateLaterMerge {
    if (rateLater.isEmpty()) {
        return RateLaterMerge(sorted, emptySet())
    }
    val flaggedByUid = rateLater.associateBy { it.uid }
    val flaggedHistory = HashMap<String, StreamHistoryEntry>()
    val inactiveKeys = HashSet<Pair<Int, String>>()
    val rest = sorted.filterNot { entry ->
        val uid = uidOf(entry.streamEntity.url, entry.streamEntity.serviceId) ?: return@filterNot false
        val flagged = flaggedByUid[uid] ?: return@filterNot false
        flaggedHistory.putIfAbsent(uid, entry)
        if (!flagged.active) {
            inactiveKeys += streamKey(entry)
        }
        flagged.active
    }
    val (active, inactive) = rateLater.partition { it.active }
    val pinned = active.sortedByDescending { it.flaggedAt }.map { flagged ->
        flaggedHistory[flagged.uid] ?: syntheticEntry(flagged)
    }
    val missingInactive = inactive.filter { it.uid !in flaggedHistory }.map(::syntheticEntry)
    inactive.mapTo(inactiveKeys) { it.stream.serviceId to it.stream.url }
    val history = if (missingInactive.isEmpty()) {
        rest
    } else {
        (rest + missingInactive).sortedByDescending { it.accessDate }
    }
    return RateLaterMerge(pinned + history, inactiveKeys)
}

private fun syntheticEntry(flagged: RateLaterEntry): StreamHistoryEntry = StreamHistoryEntry(
    streamEntity = flagged.stream,
    streamId = syntheticStreamId(flagged.stream.url),
    accessDate = flagged.flaggedAt,
    repeatCount = 0
)

internal fun nextSelectedStream(selected: Long?, entries: List<StreamHistoryEntry>): Long? {
    val existing = selected?.takeIf { id -> entries.any { it.streamId == id } }
    return existing ?: entries.firstOrNull()?.streamId
}

internal fun buildCurrentEntry(video: TournesolVideoRef, now: OffsetDateTime): StreamHistoryEntry {
    return StreamHistoryEntry(
        streamEntity = video.stream,
        streamId = syntheticStreamId(video.url),
        accessDate = now,
        repeatCount = 0
    )
}

private fun syntheticStreamId(url: String): Long {
    val hash = url.hashCode().toLong()
    return if (hash == 0L) -1L else -abs(hash)
}

internal fun buildHistorySuggestion(
    entry: StreamHistoryEntry,
    uidOf: (url: String, serviceId: Int) -> String?
): CompareComparisonVideo {
    val entity = entry.streamEntity
    val uid = uidOf(entity.url, entity.serviceId)
        ?: "history:${entity.serviceId}:${entry.streamId}"
    return CompareComparisonVideo(
        uid = uid,
        title = entity.title,
        uploader = entity.uploader,
        thumbnailUrl = entity.thumbnailUrl,
        videoUrl = entity.url,
        serviceId = entity.serviceId
    )
}
