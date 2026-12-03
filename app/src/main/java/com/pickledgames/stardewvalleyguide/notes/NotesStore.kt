package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * One note of a farm (iOS `NoteRecord`, `NotesTodos.swift` at `034ccf35`). Its timestamps are real dates (a note is
 * not an in-game event), to the second. [id] is its entity id in [NotesStore.DOMAIN].
 */
data class NoteRecord(val id: String, val text: String, val created: Instant, val edited: Instant)

/**
 * The notes of farm [farmId] over the tracker store (iOS `NotesStore`, `NotesTodos.swift` at `034ccf35`, SVG-404 R31).
 *
 * Under each note's id in [DOMAIN] the text is the JSON [encode] writes (`{created, edited, text}`, dates ISO-8601
 * UTC to the second, iOS's bytes); the text id [TrackerDomainIndex.INDEX_ID] holds the ids, oldest first. Every write
 * is a text, an edit: none writes a completion flag.
 *
 * [now] stamps `created` and `edited`, cut to the whole second; [newId] names a new note (an upper-case UUID).
 *
 * **Lock.** [add], [update] and [remove] run under the process-wide [Mutex] of this farm's [DOMAIN]
 * ([TodoStore.lockFor], LANES rule 2), shared by every instance, and decide from one [FarmStore.progress] snapshot read
 * inside it.
 */
class NotesStore(
        private val store: FarmStore,
        private val farmId: Long,
        private val now: () -> Instant = Instant::now,
        private val newId: () -> String = { TodoStore.newUuid() }
) {
    private val index = TrackerDomainIndex(store, farmId, DOMAIN)
    private val writes: Mutex = TodoStore.lockFor(farmId, DOMAIN)

    /** Every readable note, in index order (oldest first), now and after every change (iOS `all()`). */
    fun notes(): Flow<List<NoteRecord>> = store.progress(farmId, DOMAIN).map(::records).distinctUntilChanged()

    /** Every readable note as it reads now. */
    suspend fun all(): List<NoteRecord> = notes().first()

    /** The note [id], or null when it is gone or its text cannot be decoded. */
    suspend fun note(id: String): NoteRecord? =
            if (id == TrackerDomainIndex.INDEX_ID) null else record(id, store.slots(farmId, DOMAIN, id).textValue)

    /** A blank (trimmed) text adds nothing (null). Else the text is written, then the index (`liveIDs − id + id`). */
    suspend fun add(text: String): NoteRecord? {
        val trimmed = TodoStore.trimmed(text) ?: return null
        val id = writes.withLock {
            val rows = snapshot()
            val id = newId()
            val stamp = wholeSecond(now())
            writePayload(id, Payload(trimmed, stamp, stamp))
            index.write(TodoStore.liveIds(rows).filter { it != id } + id)
            id
        }
        return note(id)
    }

    /** Rewrites the text and stamps `edited`; `created` stays. False when the note is gone or the text is blank. */
    suspend fun update(id: String, text: String): Boolean = writes.withLock {
        if (id == TrackerDomainIndex.INDEX_ID) return@withLock false
        val payload = decode(snapshot()[id]?.textValue) ?: return@withLock false
        val trimmed = TodoStore.trimmed(text) ?: return@withLock false
        writePayload(id, payload.copy(text = trimmed, edited = wholeSecond(now())))
        true
    }

    /** The index first, then the text. */
    suspend fun remove(id: String) = writes.withLock {
        index.write(TodoStore.liveIds(snapshot()).filter { it != id })
        store.setText(farmId, DOMAIN, id, null)
    }

    private suspend fun snapshot(): Map<String, TrackerSlots> = store.progress(farmId, DOMAIN).first()

    private suspend fun writePayload(id: String, payload: Payload) = store.setText(farmId, DOMAIN, id, encode(payload))

    /** The JSON stored as a note's text (iOS `NotesStore.Payload`). Every key is persisted: never change them. */
    internal data class Payload(val text: String, val created: Instant, val edited: Instant)

    companion object {
        /** The domain's raw value. Persisted: never change it. Shared (one list per farm, `ProgressScope.of`). */
        const val DOMAIN = "note"

        /** Swift's `.iso8601` strategy reads `yyyy-MM-ddTHH:mm:ss` and a `Z` or `±hh:mm` offset; no fraction. */
        private val ISO_8601 = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(Z|[+-]\d{2}:\d{2})""")

        /** The readable notes of one read of the domain, in index order; an undecodable one is skipped. */
        fun records(rows: Map<String, TrackerSlots>): List<NoteRecord> =
                TrackerDomainIndex.union(rows).mapNotNull { id ->
                    if (id == TrackerDomainIndex.INDEX_ID) null else record(id, rows[id]?.textValue)
                }

        private fun record(id: String, text: String?): NoteRecord? =
                decode(text)?.let { NoteRecord(id, it.text, it.created, it.edited) }

        /** ISO-8601 keeps whole seconds, so a stamp is cut to one (rounded down) before it is written and returned. */
        internal fun wholeSecond(instant: Instant): Instant = Instant.ofEpochSecond(instant.epochSecond)

        /** [payload] as Swift's `JSONEncoder` with `.sortedKeys` and `.iso8601` writes it. */
        internal fun encode(payload: Payload): String = IosJsonObject.write(
                listOf(
                        "created" to IosJson.quote(iso(payload.created)),
                        "edited" to IosJson.quote(iso(payload.edited)),
                        "text" to IosJson.quote(payload.text)
                )
        )

        /** [text] as a payload, or null when it is null or not one (three required strings, two ISO-8601 dates). */
        internal fun decode(text: String?): Payload? {
            val fields = IosJsonObject.read(text) ?: return null
            val body = fields["text"] as? String ?: return null
            val created = (fields["created"] as? String)?.let(::parseIso) ?: return null
            val edited = (fields["edited"] as? String)?.let(::parseIso) ?: return null
            return Payload(body, created, edited)
        }

        /** `2027-01-15T08:00:00Z`: UTC, whole seconds (Swift's `ISO8601DateFormatter` default). */
        private fun iso(instant: Instant): String = DateTimeFormatter.ISO_INSTANT.format(wholeSecond(instant))

        private fun parseIso(text: String): Instant? {
            if (!ISO_8601.matches(text)) return null
            return try {
                OffsetDateTime.parse(text).toInstant()
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }
}
