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
 *   screen that has not touched it. The old screens see the new UI's writes the next time `FarmRepository` loads its
 *   farms from the database.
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
        }
    }

    /** Starts tracking a farm the caller just created with empty checklists. */
    fun track(farm: Farm) {
        val empty = V4IdMap.COLUMNS.associateWith { emptySet<String>() }
        synchronized(lock) {
            staged[farm.id] = empty
            persisted[farm.id] = empty
        }
    }

    fun forget(farmId: Long) {
        synchronized(lock) {
            staged.remove(farmId)
            persisted.remove(farmId)
        }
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
            staged[farm.id] = sets.mapValues { (_, set) -> set.filterTo(LinkedHashSet()) { it.isNotBlank() } }
        }
    }

    /** Writes the farm's last staged state to the database. Blocking; safe to call more than once. */
    fun persist(farmId: Long) {
        synchronized(lock) {
            val target = staged[farmId] ?: return
            val base = persisted[farmId] ?: V4IdMap.COLUMNS.associateWith { emptySet<String>() }
            if (target == base) return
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
