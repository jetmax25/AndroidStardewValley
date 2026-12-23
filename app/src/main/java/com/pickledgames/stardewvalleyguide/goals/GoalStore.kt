package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.notes.IosJson
import com.pickledgames.stardewvalleyguide.notes.IosJsonObject
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.notes.TrackerDomainIndex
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
import java.util.concurrent.ConcurrentHashMap

/**
 * One chosen goal of a farm (iOS `GoalRecord`, `Goals.swift` at `034ccf35`). [id] is its entity id in
 * [GoalStore.DOMAIN]; [kind] is a [GoalKind.raw]; both target fields null = no deadline; [created] is a real date, to
 * the second.
 */
data class GoalRecord(
        val id: String,
        val kind: String,
        val targetSeason: Season?,
        val targetYear: Int?,
        val created: Instant
)

/**
 * The planner goals of farm [farmId] over the tracker store (iOS `GoalStore`, `Goals.swift` at `034ccf35`). One goal
 * per kind.
 *
 * Under each goal's id in [DOMAIN] the text is the JSON [encode] writes (`{created, kind, targetSeason?,
 * targetYear?}`, iOS's bytes); the text id [TrackerDomainIndex.INDEX_ID] holds the ids, oldest first. Every write is a
 * text: none writes a completion flag or a value. Readers skip a goal of an unknown kind or with an undecodable text;
 * nothing deletes it.
 *
 * **Lock.** [add], [update] and [remove] run under the process-wide [Mutex] of this farm ([lockFor]), shared by every
 * instance, and decide from one [FarmStore.progress] snapshot read inside it.
 */
class GoalStore(
        private val store: FarmStore,
        private val farmId: Long,
        private val now: () -> Instant = Instant::now,
        private val newId: () -> String = { TodoStore.newUuid() }
) {
    private val index = TrackerDomainIndex(store, farmId, DOMAIN)
    private val writes: Mutex = lockFor(farmId)

    /** Every readable goal, oldest first, now and after every change. */
    fun goals(): Flow<List<GoalRecord>> = store.progress(farmId, DOMAIN).map(::records).distinctUntilChanged()

    /** Every readable goal as it reads now. */
    suspend fun all(): List<GoalRecord> = goals().first()

    /** The goal [id], or null when it is gone or unreadable. */
    suspend fun goal(id: String): GoalRecord? =
            if (id == TrackerDomainIndex.INDEX_ID) null else record(id, store.slots(farmId, DOMAIN, id).textValue)

    /** The farm's goal of [kind], if it has one. */
    suspend fun goalOfKind(kind: String): GoalRecord? = all().firstOrNull { it.kind == kind }

    /**
     * Chooses a goal. A blank or unknown kind adds nothing (null); a kind the farm already has returns that goal
     * unchanged. A deadline needs both its season and a year of at least 1: otherwise it is stored as no deadline.
     */
    suspend fun add(kind: String, targetSeason: Season?, targetYear: Int?): GoalRecord? {
        val trimmed = TodoStore.trimmed(kind)?.takeIf { GoalKind.fromRaw(it) != null } ?: return null
        val id = writes.withLock {
            val rows = snapshot()
            records(rows).firstOrNull { it.kind == trimmed }?.let { return it }
            val id = newId()
            val deadline = deadline(targetSeason, targetYear)
            val stamp = Instant.ofEpochSecond(now().epochSecond)
            writePayload(id, Payload(trimmed, deadline?.first, deadline?.second, stamp))
            index.write(TodoStore.liveIds(rows).filter { it != id } + id)
            id
        }
        return goal(id)
    }

    /** Changes a goal's deadline (null, null = none); its kind and `created` stay. False when the goal is gone. */
    suspend fun update(id: String, targetSeason: Season?, targetYear: Int?): Boolean = writes.withLock {
        if (id == TrackerDomainIndex.INDEX_ID) return@withLock false
        val payload = decode(snapshot()[id]?.textValue) ?: return@withLock false
        val deadline = deadline(targetSeason, targetYear)
        writePayload(id, payload.copy(targetSeason = deadline?.first, targetYear = deadline?.second))
        true
    }

    /** Drops the goal: the index first, then its text. */
    suspend fun remove(id: String) = writes.withLock {
        if (id == TrackerDomainIndex.INDEX_ID) return@withLock
        index.write(TodoStore.liveIds(snapshot()).filter { it != id })
        store.setText(farmId, DOMAIN, id, null)
    }

    private suspend fun snapshot(): Map<String, TrackerSlots> = store.progress(farmId, DOMAIN).first()

    private suspend fun writePayload(id: String, payload: Payload) = store.setText(farmId, DOMAIN, id, encode(payload))

    /** The JSON stored as a goal's text (iOS `GoalStore.Payload`). Every key is persisted: never change them. */
    internal data class Payload(val kind: String, val targetSeason: Season?, val targetYear: Int?, val created: Instant)

    companion object {
        /** The domain's raw value. Persisted: never change it. Shared (one list per farm, `ProgressScope.of`). */
        const val DOMAIN = "goal"

        /** One lock per farm, on the companion so every [GoalStore] of that farm shares it. */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every goal store of farm [farmId] writes under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** Swift's `.iso8601` strategy reads `yyyy-MM-ddTHH:mm:ss` and a `Z` or `±hh:mm` offset; no fraction. */
        private val ISO_8601 = Regex("""\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(Z|[+-]\d{2}:\d{2})""")

        /** The readable goals of one read of the domain, in index order. */
        private fun records(rows: Map<String, TrackerSlots>): List<GoalRecord> =
                TrackerDomainIndex.union(rows).mapNotNull { id ->
                    if (id == TrackerDomainIndex.INDEX_ID) null else record(id, rows[id]?.textValue)
                }

        private fun record(id: String, text: String?): GoalRecord? {
            val payload = decode(text) ?: return null
            if (GoalKind.fromRaw(payload.kind) == null) return null
            return GoalRecord(id, payload.kind, payload.targetSeason, payload.targetYear, payload.created)
        }

        private fun deadline(season: Season?, year: Int?): Pair<Season, Int>? =
                if (season == null || year == null || year < 1) null else season to year

        /** [payload] as Swift's `JSONEncoder` with `.sortedKeys` and `.iso8601` writes it; a nil key is left out. */
        internal fun encode(payload: Payload): String = IosJsonObject.write(
                listOfNotNull(
                        "created" to IosJson.quote(DateTimeFormatter.ISO_INSTANT.format(payload.created)),
                        "kind" to IosJson.quote(payload.kind),
                        payload.targetSeason?.let { "targetSeason" to IosJson.quote(it.raw) },
                        payload.targetYear?.let { "targetYear" to it.toString() }
                )
        )

        /**
         * [text] as a payload, or null when it is null or not one, as iOS's `try?` decode: `kind` and `created` are
         * required, `targetSeason` an optional season, `targetYear` an optional whole number; other keys are ignored.
         */
        internal fun decode(text: String?): Payload? {
            val fields = IosJsonObject.read(text) ?: return null
            val kind = fields["kind"] as? String ?: return null
            val created = (fields["created"] as? String)?.let(::parseIso) ?: return null
            val rawSeason = fields["targetSeason"]
            val season = if (rawSeason == null) null else Season.entries.firstOrNull { it.raw == rawSeason } ?: return null
            val rawYear = fields["targetYear"]
            val year = if (rawYear == null) null else IosJsonObject.wholeInt(rawYear) ?: return null
            return Payload(kind, season, year, created)
        }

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
