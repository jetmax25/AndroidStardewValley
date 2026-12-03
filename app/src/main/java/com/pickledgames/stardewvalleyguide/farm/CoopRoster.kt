package com.pickledgames.stardewvalleyguide.farm

import com.squareup.moshi.JsonReader
import okio.Buffer
import java.util.logging.Logger

/**
 * Reads a farm's co-op roster from its `coopPlayer` rows and checks a roster write before it is made: iOS `CoopRoster`
 * (`Packages/FarmStorage/Sources/FarmStorage/CoopPlayers.swift` at `034ccf35`).
 *
 * The rows are [TrackerDomains.COOP_PLAYER], a shared domain (`playerId = ""`): read them with
 * `FarmStore.progress(farmId, CoopRoster.DOMAIN)` and pass the map here. One row per stored player: entity id =
 * [PlayerRecord.id], text = [encode], a completion flag = removed (a tombstone; ids are never reused). Pure: nothing
 * here writes.
 */
object CoopRoster {
    /** The roster's domain (persisted: never change it). */
    const val DOMAIN = TrackerDomains.COOP_PLAYER

    /**
     * The most live players one read lists besides the host. The game's default limit is 8 players, which PC players
     * can raise by hand; 64 leaves room for that. Tombstones and unreadable rows never count against it.
     */
    const val ROW_LIMIT = 64

    /** The most roster rows one read scans. Ids are never reused, so tombstones accumulate; this bounds the walk. */
    const val SCAN_LIMIT = 4_096

    private val log = Logger.getLogger("CoopRoster")

    /**
     * Whether [domain] is the roster's, whose completion flag is a one-way tombstone: no write, daily reset or clear
     * may turn it back off, so a removed player never comes back (the store's guard is ASV-405's).
     */
    fun isTombstoneDomain(domain: String): Boolean = domain == DOMAIN

    /**
     * The row text for [record]: JSON with iOS's keys, sorted, a null [PlayerRecord.uniqueMultiplayerId] left out, and
     * strings escaped as Swift's `JSONEncoder` does (`/` as `\/`). The id is the row's entity id, so it is not repeated.
     * The exact bytes iOS writes: `{"isHost":false,"name":"Ben","uniqueMultiplayerID":"42"}`.
     */
    fun encode(record: PlayerRecord): String {
        val out = StringBuilder("{\"isHost\":").append(record.isHost)
        out.append(",\"name\":").appendJsonString(record.name)
        record.uniqueMultiplayerId?.let { out.append(",\"uniqueMultiplayerID\":").appendJsonString(it) }
        return out.append('}').toString()
    }

    /**
     * The record a row holds, or null when its text is not a JSON object of the record's shape (iOS: `JSONDecoder`
     * fails). A missing or null key takes its default; an unknown key is ignored; a key of the wrong type is unreadable.
     */
    fun decode(id: String, text: String): PlayerRecord? = try {
        val reader = JsonReader.of(Buffer().writeUtf8(text))
        var isHost: Boolean? = null
        var name: String? = null
        var umid: String? = null
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.skipValue()
                continue
            }
            when (key) {
                "isHost" -> isHost = reader.nextBoolean()
                "name" -> name = reader.nextStrictString()
                "uniqueMultiplayerID" -> umid = reader.nextStrictString()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if (reader.peek() != JsonReader.Token.END_DOCUMENT) null
        else PlayerRecord(id, name ?: "", isHost ?: false, umid)
    } catch (e: Exception) {
        null
    }

    /**
     * The players of farm [farmId] from its roster [rows] (entity id → slots): the live (not tombstoned, readable) rows,
     * the host first, then by id. The host is the row stored under [PlayerRecord.hostId] when there is one (read
     * directly, so no cap or scan can drop it; read as the host whatever its `isHost` says), else the first other live
     * host row, else the derived host ([PlayerRecord.host]), so a single-player farm reads exactly one player. Other
     * rows are scanned by id, at most [SCAN_LIMIT]; tombstones and unreadable rows are skipped before the [ROW_LIMIT]
     * cap, so they never use it up. At most `ROW_LIMIT + 1` players.
     */
    fun players(farmId: Long, rows: Map<String, TrackerSlots>): List<PlayerRecord> {
        val hostId = PlayerRecord.hostId(farmId)
        val storedHost = rows[hostId]?.takeUnless { it.completed }?.textValue
                ?.let { decode(hostId, it) }
                ?.copy(isHost = true)
        val live = ArrayList<PlayerRecord>()
        var scanned = 0
        for (id in rows.keys.filter { it != hostId && rows.getValue(it).textValue != null }.sorted()) {
            if (scanned >= SCAN_LIMIT) {
                log.warning("CoopRoster: more than $SCAN_LIMIT roster rows; the rest are not read")
                break
            }
            scanned++
            val slots = rows.getValue(id)
            if (slots.completed) continue
            live += decode(id, slots.textValue ?: continue) ?: continue
        }
        val hosts = live.filter { it.isHost }
        val farmhands = live.filter { !it.isHost }
        val host = storedHost ?: hosts.firstOrNull() ?: PlayerRecord.host(farmId)
        val others = (if (storedHost == null) hosts.drop(1) else hosts) + farmhands
        return listOf(host) + others.take(ROW_LIMIT)
    }

    /** Why a roster write may not be made (iOS `CoopRoster.WriteError`). */
    enum class WriteError {
        /** The id is empty. */
        EMPTY_ID,

        /** A farmhand may not take the host's derived id: it would read as a second host. */
        FARMHAND_USES_HOST_ID,

        /** A host row other than the derived host id: the farm has one host. */
        SECOND_HOST,

        /** A live player already has this id. */
        DUPLICATE_ID,

        /** The id belonged to a removed player; ids are never reused. */
        REMOVED_ID,

        /** No live player has this id. */
        UNKNOWN_ID,

        /** The host cannot be removed. */
        REMOVING_HOST,

        /** [ROW_LIMIT] live players already. */
        FULL
    }

    /**
     * Checks adding [record] to farm [farmId] whose roster is [rows]: one host, only under the derived host id; no
     * farmhand under the host id; no live or removed id reused; at most [ROW_LIMIT] farmhands. Null = the write may be
     * made. The writer (ASV-405) calls it on a fresh read inside its lock.
     */
    fun checkAdd(record: PlayerRecord, farmId: Long, rows: Map<String, TrackerSlots>): WriteError? {
        val hostId = PlayerRecord.hostId(farmId)
        if (record.id.isEmpty()) return WriteError.EMPTY_ID
        if (record.id == hostId && !record.isHost) return WriteError.FARMHAND_USES_HOST_ID
        if (record.isHost && record.id != hostId) return WriteError.SECOND_HOST
        if (rows[record.id]?.completed == true) return WriteError.REMOVED_ID
        if (record.id == hostId) {
            // The derived host may be named once; a stored host row is renamed, not added again.
            return if (rows[hostId]?.textValue == null) null else WriteError.DUPLICATE_ID
        }
        val current = players(farmId, rows)
        if (current.any { it.id == record.id }) return WriteError.DUPLICATE_ID
        if (current.size - 1 >= ROW_LIMIT) return WriteError.FULL
        return null
    }

    /** A string value as Swift's `JSONEncoder` writes it: `"`, `\`, `/` and control characters escaped. */
    private fun StringBuilder.appendJsonString(value: String): StringBuilder {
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
                else -> if (c < ' ') append("\\u").append(String.format("%04x", c.code)) else append(c)
            }
        }
        return append('"')
    }

    /** A JSON string, never a number read as one (Swift's `JSONDecoder` refuses a number for a `String`). */
    private fun JsonReader.nextStrictString(): String {
        if (peek() != JsonReader.Token.STRING) throw IllegalStateException("expected a string at $path")
        return nextString()
    }
}
