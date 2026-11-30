package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.database.LegacyUnmappedEntry
import com.pickledgames.stardewvalleyguide.database.TrackerProgressDao
import com.pickledgames.stardewvalleyguide.migration.TrackerKey
import com.pickledgames.stardewvalleyguide.migration.V4IdMap
import com.pickledgames.stardewvalleyguide.models.Farm

/**
 * Lets the old screens keep their v4 checklist ids (`Farm.communityCenterItems`, `museumItems`, `fishes`) while the
 * progress lives in `tracker_progress` (ASV-006). `FarmRepository` is its only caller.
 *
 * - **Read** ([load]): a host row (`playerId = ""`) that is completed shows as every v4 id that maps to its key
 *   (`V4IdMap.displayIds`); a `legacy_unmapped` row shows as its own id.
 * - **Write** ([stage] on the caller's thread, then [persist] off the main thread): the change since the last stage is
 *   found by comparing the farm's sets with the adapter's own snapshot. An id with a key checks or unchecks that key's
 *   host row; any other id is kept in `legacy_unmapped`. [persist] always writes the latest staged state, so writes
 *   that run out of order still end with the last one, as the old whole-row update did.
 * - **Merged copies**: a `Remix:` bundle iOS treats as standard shares its key with the standard copy (ASV-008), so
 *   [stage] checks or unchecks every id of a key together, in the farm's own sets, on the caller's thread. Unchecking
 *   one copy therefore clears both (accepted behaviour, recorded in the ticket); the migration itself never unchecks
 *   anything.
 * - Only keys the old screens changed are written, so a tracker row the new UI wrote is never cleared by an old
 *   screen that has not touched it.
 * - **Refresh** ([version], [read], [apply]; ASV-104): `FarmRepository` re-reads a farm when Room reports a write and
 *   hands the result to [apply], which updates the farm's own sets in place. [apply] refuses while the old screens
 *   have a change staged and not yet persisted, or when anything was staged, persisted or applied since the caller
 *   took [version]; that persist invalidates the tables again, so the next refresh picks the farm up. An old screen's
 *   own write reads back equal to [persisted] and changes nothing.
 */
class LegacyChecklistAdapter(
        private val dao: TrackerProgressDao,
        idMap: () -> V4IdMap,
        private val clock: () -> Long = System::currentTimeMillis
) {

    private val map: V4IdMap by lazy(idMap)

    private val lock = Any()

    /** Per farm, column -> ids: the state last staged (what the old screens show). */
    private val staged = HashMap<Long, Map<String, Set<String>>>()

    /** Per farm, column -> ids: the state last written to (or read from) the database. */
    private val persisted = HashMap<Long, Map<String, Set<String>>>()

    /** Per farm, a counter bumped on every change of [staged] or [persisted] (ASV-104). */
    private val versions = HashMap<Long, Long>()

    /** What [apply] did. */
    enum class Refresh {
        /** Nothing touched: a change is staged and not persisted, or one happened since [version] was taken. */
        SKIPPED,
        /** The read state equals the persisted one (for example the old screens' own write): nothing touched. */
        UNCHANGED,
        /** The farm's sets now show the read state. */
        APPLIED
    }

    /** The farm's checklists as the old screens show them, read from the database. Blocking. */
    fun read(farmId: Long): Map<String, Set<String>> {
        val out = V4IdMap.COLUMNS.associateWith { linkedSetOf<String>() }
        for (row in dao.completedRows(farmId, ProgressScope.HOST)) {
            val key = TrackerKey(row.domain, row.entityId)
            for (column in V4IdMap.COLUMNS) {
                if (row.domain in map.domains[column].orEmpty()) out.getValue(column) += map.displayIds(column, key)
            }
        }
        for (row in dao.legacyRows(farmId)) out[row.v4Column]?.add(row.v4Id)
        return out
    }

    /** Fills [farm]'s three sets from the database, replacing what they held. Blocking; call before the UI has it. */
    fun load(farm: Farm) {
        val state = read(farm.id)
        farm.communityCenterItems.replaceWith(state.getValue(V4IdMap.COMMUNITY_CENTER))
        farm.museumItems.replaceWith(state.getValue(V4IdMap.MUSEUM))
        farm.fishes.replaceWith(state.getValue(V4IdMap.FISHES))
        synchronized(lock) {
            staged[farm.id] = state
            persisted[farm.id] = state
            bump(farm.id)
        }
    }

    /** Starts tracking a farm the caller just created with empty checklists. */
    fun track(farm: Farm) {
        val empty = V4IdMap.COLUMNS.associateWith { emptySet<String>() }
        synchronized(lock) {
            staged[farm.id] = empty
            persisted[farm.id] = empty
            bump(farm.id)
        }
    }

    fun forget(farmId: Long) {
        synchronized(lock) {
            staged.remove(farmId)
            persisted.remove(farmId)
            versions.remove(farmId)
        }
    }

    /**
     * The farm's current version, or -1 when the farm is not tracked. Take it before [read]ing the farm for [apply];
     * it changes on every stage that changes the staged state, every persist that writes, and every load or apply.
     */
    fun version(farmId: Long): Long = synchronized(lock) { versions[farmId] ?: -1 }

    /** Whether the old screens have a change of farm [farmId] staged and not yet persisted. */
    fun isPending(farmId: Long): Boolean = synchronized(lock) { staged[farmId] != persisted[farmId] }

    /**
     * Shows [state] (a [read] of [farm] begun at [version]) in [farm]'s own sets, in place, and records it as both
     * staged and persisted. Skipped when the farm is not tracked, its version moved past [version], a change is
     * staged and not persisted, or its sets hold a change not yet staged. Call on the thread the old screens change
     * the sets on.
     */
    fun apply(farm: Farm, state: Map<String, Set<String>>, version: Long): Refresh = synchronized(lock) {
        val current = staged[farm.id] ?: return Refresh.SKIPPED
        if (versions[farm.id] != version || current != persisted[farm.id]) return Refresh.SKIPPED
        val sets = mapOf(
                V4IdMap.COMMUNITY_CENTER to farm.communityCenterItems,
                V4IdMap.MUSEUM to farm.museumItems,
                V4IdMap.FISHES to farm.fishes
        )
        if (sets.any { (column, set) -> set.filterTo(HashSet()) { it.isNotBlank() } != current.getValue(column) }) {
            return Refresh.SKIPPED
        }
        if (state == current) return Refresh.UNCHANGED
        for ((column, set) in sets) set.replaceWith(state.getValue(column))
        staged[farm.id] = state
        persisted[farm.id] = state
        bump(farm.id)
        Refresh.APPLIED
    }

    private fun bump(farmId: Long) {
        versions[farmId] = (versions[farmId] ?: 0) + 1
    }

    /**
     * Records the farm's sets as the state to persist. Any id checked or unchecked since the last stage takes every
     * other id of its key with it, in the farm's own sets. Not blocking; call on the thread that changed the sets.
     */
    fun stage(farm: Farm) {
        val sets = mapOf(
                V4IdMap.COMMUNITY_CENTER to farm.communityCenterItems,
                V4IdMap.MUSEUM to farm.museumItems,
                V4IdMap.FISHES to farm.fishes
        )
        synchronized(lock) {
            val before = staged[farm.id]
            if (before != null) {
                for ((column, set) in sets) {
                    val previous = before.getValue(column)
                    val removed = previous.filterNot { it in set }
                    val added = set.filterNot { it in previous }
                    for (id in removed) map.key(column, id)?.let { set.removeAll(map.displayIds(column, it)) }
                    for (id in added) map.key(column, id)?.let { set.addAll(map.displayIds(column, it)) }
                }
            }
            val next = sets.mapValues { (_, set) -> set.filterTo(LinkedHashSet()) { it.isNotBlank() } }
            if (next != before) {
                staged[farm.id] = next
                bump(farm.id)
            }
        }
    }

    /**
     * Writes the farm's last staged state to the database. Blocking; safe to call more than once. Returns whether it
     * wrote anything (false when the farm is not tracked or its staged state is already persisted).
     */
    fun persist(farmId: Long): Boolean {
        synchronized(lock) {
            val target = staged[farmId] ?: return false
            val base = persisted[farmId] ?: V4IdMap.COLUMNS.associateWith { emptySet<String>() }
            if (target == base) return false
            val now = clock()
            dao.inTransaction {
                for (column in V4IdMap.COLUMNS) {
                    val (targetKeys, targetLegacy) = split(column, target.getValue(column))
                    val (baseKeys, baseLegacy) = split(column, base.getValue(column))
                    for (key in baseKeys - targetKeys) setCompleted(farmId, key, false, now)
                    for (key in targetKeys - baseKeys) setCompleted(farmId, key, true, now)
                    for (id in baseLegacy - targetLegacy) dao.deleteLegacy(farmId, column, id)
                    for (id in targetLegacy - baseLegacy) {
                        dao.insertLegacy(LegacyUnmappedEntry(farmId = farmId, v4Column = column, v4Id = id))
                    }
                }
            }
            persisted[farmId] = target
            bump(farmId)
            return true
        }
    }

    private fun setCompleted(farmId: Long, key: TrackerKey, done: Boolean, now: Long) {
        dao.writeSlots(farmId, key.domain, key.entityId, ProgressScope.HOST, now) { it.copy(completed = done) }
    }

    /** The keys of the mapped ids, and the ids with no key. */
    private fun split(column: String, ids: Set<String>): Pair<Set<TrackerKey>, Set<String>> {
        val keys = HashSet<TrackerKey>()
        val legacy = HashSet<String>()
        for (id in ids) {
            if (id.isBlank()) continue
            val key = map.key(column, id)
            if (key != null) keys += key else legacy += id
        }
        return keys to legacy
    }

    private fun MutableSet<String>.replaceWith(ids: Set<String>) {
        clear()
        addAll(ids)
    }
}
