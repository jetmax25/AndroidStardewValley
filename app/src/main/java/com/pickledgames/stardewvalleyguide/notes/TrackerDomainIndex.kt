package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okio.Buffer
import java.io.IOException

/**
 * The id index a JSON domain (`todo`, `note`, later `goal`) keeps under the text id [INDEX_ID] on farm [farmId]: iOS
 * `TrackerDomainIndex` (`NotesTodos.swift` at `034ccf35`, SVG-530). Persisted: never change the id or the format.
 *
 * It reads as the union of the stored index and the domain's live rows (entity ids holding a text): the stored index
 * in its own order first, then every live id it lacks, sorted. Sync can keep one device's `index` text over another's,
 * and an entry added on the other device must still show; a removed entry has no text, so it stays gone. A row with
 * no text (a flag or a value alone) is not live.
 *
 * Reads go through [FarmStore.progress] (one Room flow per domain). The lock around a read-modify-write of the index
 * belongs to the store that owns the domain (ASV-426), not to this class.
 */
class TrackerDomainIndex(
        private val store: FarmStore,
        private val farmId: Long,
        private val domain: String
) {
    init {
        require(ProgressScope.of(domain) == ProgressScope.SHARED) { "The index of $domain must be a shared domain" }
    }

    /**
     * The index as it reads now and after every change of it (iOS `ids`, read on demand). A row change that leaves the
     * ids as they were (a completion flag, an edited text) emits nothing (LANES rule 3, ASV-542).
     */
    fun ids(): Flow<List<String>> = store.progress(farmId, domain).map(::union).distinctUntilChanged()

    /** The index as it reads now. */
    suspend fun current(): List<String> = ids().first()

    /** Stores [ids] as a JSON array in iOS's bytes, or clears the index row when [ids] is empty (iOS `write`). */
    suspend fun write(ids: List<String>) = store.setText(farmId, domain, INDEX_ID, encode(ids))

    companion object {
        /** The text id of the index entry. Persisted: never change it. */
        const val INDEX_ID = "index"

        /**
         * The union read over one domain's rows: the decoded [INDEX_ID] text (empty when missing or not a JSON array
         * of strings, as iOS's `try?` decode), then every other id with a non-null text that the index lacks, sorted.
         */
        fun union(rows: Map<String, TrackerSlots>): List<String> {
            val stored = decode(rows[INDEX_ID]?.textValue) ?: emptyList()
            val known = stored.toSet()
            val live = rows.filter { (id, slots) -> slots.textValue != null && id != INDEX_ID && id !in known }
                    .keys.sorted()
            return stored + live
        }

        /** The stored index text for [ids], or null (clear the row) when [ids] is empty. */
        fun encode(ids: List<String>): String? =
                if (ids.isEmpty()) null else ids.joinToString(",", "[", "]") { IosJson.quote(it) }

        /** [text] as a JSON array of strings; null when it is null or anything else. */
        fun decode(text: String?): List<String>? {
            if (text == null) return null
            return try {
                JsonReader.of(Buffer().writeUtf8(text)).use { reader ->
                    val ids = ArrayList<String>()
                    reader.beginArray()
                    while (reader.hasNext()) {
                        // Strings only: Moshi would read a number as its text, iOS's `[String]` decode fails on it.
                        if (reader.peek() != JsonReader.Token.STRING) return null
                        ids += reader.nextString()
                    }
                    reader.endArray()
                    if (reader.peek() != JsonReader.Token.END_DOCUMENT) return null
                    ids
                }
            } catch (_: IOException) {
                null
            } catch (_: JsonDataException) {
                null
            }
        }
    }
}

/**
 * JSON string text as iOS's `JSONEncoder` writes it (LANES rule 10): `"` and `\` escaped, `/` escaped as `\/`, the
 * control characters with a short escape written that way, every other one below U+0020 as `\u00xx`, and everything
 * else (non-ASCII included) written as is.
 *
 * The one escaper for iOS's JSON bytes: the index here, [IosJsonObject.write]'s keys and the payloads of [TodoStore] and
 * [NotesStore], the animals' roster entries (`animals/RosterEntry`), and (ASV-542) the co-op roster's rows (`farm/CoopRoster.encode`) and the plantings
 * (`crops/Planting.encode`), both through [IosJsonObject.write]. A new writer of iOS JSON text uses these two, never
 * its own escaper.
 */
internal object IosJson {
    private const val HEX = "0123456789abcdef"

    fun quote(value: String): String = buildString(value.length + 2) {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '/' -> append("\\/")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (c < ' ') append("\\u00").append(HEX[c.code shr 4]).append(HEX[c.code and 0xF]) else append(c)
            }
        }
        append('"')
    }
}
