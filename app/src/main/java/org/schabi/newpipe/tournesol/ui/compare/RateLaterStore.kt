package org.schabi.newpipe.tournesol.ui.compare

import android.content.Context
import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonParserException
import com.grack.nanojson.JsonWriter
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.schedulers.Schedulers
import io.reactivex.rxjava3.subjects.PublishSubject
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.extractor.stream.StreamType
import org.schabi.newpipe.tournesol.CompareKey

internal data class RateLaterEntry(
    val uid: String,
    val stream: StreamEntity,
    val flaggedAt: OffsetDateTime,
    val active: Boolean = true,
    val note: String = "",
    val noteOnly: Boolean = false
)

internal interface RateLaterBackend {
    fun read(): String?

    fun write(json: String)
}

internal class RateLaterStore(private val backend: RateLaterBackend) {
    private val entries = parseEntries(backend.read()).associateByTo(LinkedHashMap()) { it.uid }
    private val changeEvents = PublishSubject.create<Unit>().toSerialized()

    @Synchronized
    fun isFlagged(uid: String): Boolean = entries[uid]?.active == true

    @Synchronized
    fun isBookmarked(uid: String): Boolean = entries[uid]?.noteOnly == false

    @Synchronized
    fun entries(): List<RateLaterEntry> = entries.values.toList()

    @Synchronized
    fun noteOf(uid: String): String = entries[uid]?.note.orEmpty()

    fun flag(uid: String, stream: StreamEntity, now: OffsetDateTime, note: String? = null) {
        synchronized(this) {
            entries[uid] = RateLaterEntry(uid, stream, now, note = note ?: entries[uid]?.note.orEmpty())
            save()
        }
        changeEvents.onNext(Unit)
    }

    fun setNote(uid: String, stream: StreamEntity, now: OffsetDateTime, note: String, bookmark: Boolean = true) {
        synchronized(this) {
            val existing = entries[uid]
            if (existing == null && note.isBlank()) {
                return
            }
            if (existing?.noteOnly == true && note.isBlank()) {
                entries.remove(uid)
            } else {
                entries[uid] = existing?.copy(note = note)
                    ?: RateLaterEntry(uid, stream, now, active = bookmark, note = note, noteOnly = !bookmark)
            }
            save()
        }
        changeEvents.onNext(Unit)
    }

    fun unflag(uid: String) {
        synchronized(this) {
            if (!deactivate(uid)) {
                return
            }
            save()
        }
        changeEvents.onNext(Unit)
    }

    fun delete(uid: String) {
        synchronized(this) {
            if (entries.remove(uid) == null) {
                return
            }
            save()
        }
        changeEvents.onNext(Unit)
    }

    fun onCompared(key: CompareKey) {
        synchronized(this) {
            val removedA = deactivate(key.entityA)
            val removedB = deactivate(key.entityB)
            if (removedA || removedB) {
                save()
            }
        }
        changeEvents.onNext(Unit)
    }

    private fun deactivate(uid: String): Boolean {
        val entry = entries[uid]?.takeIf { it.active } ?: return false
        entries[uid] = entry.copy(active = false)
        return true
    }

    fun changes(): Observable<Unit> = changeEvents.observeOn(Schedulers.io())

    private fun save() {
        val writer = JsonWriter.string().array()
        entries.values.forEach { entry ->
            val stream = entry.stream
            writer.`object`()
                .value("uid", entry.uid)
                .value("serviceId", stream.serviceId)
                .value("url", stream.url)
                .value("title", stream.title)
                .value("streamType", stream.streamType.name)
                .value("duration", stream.duration)
                .value("uploader", stream.uploader)
                .value("thumbnailUrl", stream.thumbnailUrl)
                .value("flaggedAt", entry.flaggedAt.toInstant().toEpochMilli())
                .value("active", entry.active)
                .value("note", entry.note)
                .value("noteOnly", entry.noteOnly)
                .end()
        }
        backend.write(writer.end().done())
    }

    companion object {
        private const val PREFS_FILE = "tournesol_rate_later"
        private const val PREF_ENTRIES = "entries_v1"

        private var shared: RateLaterStore? = null

        @JvmStatic
        @Synchronized
        fun shared(context: Context): RateLaterStore = shared ?: create(context).also { shared = it }

        private fun create(context: Context): RateLaterStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
            return RateLaterStore(
                object : RateLaterBackend {
                    override fun read(): String? = prefs.getString(PREF_ENTRIES, null)

                    override fun write(json: String) {
                        prefs.edit().putString(PREF_ENTRIES, json).apply()
                    }
                }
            )
        }
    }
}

private fun parseEntries(raw: String?): List<RateLaterEntry> {
    if (raw.isNullOrBlank()) {
        return emptyList()
    }
    val array = try {
        JsonParser.array().from(raw)
    } catch (_: JsonParserException) {
        return emptyList()
    }
    return array.mapNotNull { (it as? JsonObject)?.let(::parseEntry) }
}

private fun parseEntry(json: JsonObject): RateLaterEntry? {
    val uid = json.getString("uid") ?: return null
    val url = json.getString("url") ?: return null
    val streamType = StreamType.entries.firstOrNull { it.name == json.getString("streamType") }
        ?: StreamType.VIDEO_STREAM
    return RateLaterEntry(
        uid = uid,
        stream = StreamEntity(
            serviceId = json.getInt("serviceId"),
            url = url,
            title = json.getString("title", ""),
            streamType = streamType,
            duration = json.getLong("duration"),
            uploader = json.getString("uploader", ""),
            thumbnailUrl = json.getString("thumbnailUrl")
        ),
        flaggedAt = Instant.ofEpochMilli(json.getLong("flaggedAt")).atOffset(ZoneOffset.UTC),
        active = json.getBoolean("active", true),
        note = json.getString("note", ""),
        noteOnly = json.getBoolean("noteOnly", false)
    )
}
