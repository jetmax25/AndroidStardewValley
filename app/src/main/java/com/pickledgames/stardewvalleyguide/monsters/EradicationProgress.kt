package com.pickledgames.stardewvalleyguide.monsters

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * One farm's eradication progress as [playerId] sees it (iOS `EradicationProgress`,
 * `Packages/MonstersFeature/Sources/MonstersFeature/MonstersProgress.swift:10-50` at `034ccf35`), over [FarmStore].
 *
 * Storage shapes (persisted; never change them), all in domain [DOMAIN] (per-player, `ProgressScope.swift:49`):
 * - kills: the int slot of entity id `<goalId>` (`"slimes"`); absent = 0; never below 0. An edit ([FarmStore.setValue]).
 * - "Reward claimed": the completion flag of entity id `claimed.<goalId>`. A check-off ([FarmStore.toggleCompleted]).
 *
 * One [Mutex] per farm and player ([lockFor]) serializes [setKills], [step] and [toggleClaimed], so two quick `+1`
 * taps never lose one, and a "Set kills" never lands inside a step (DECISIONS A14; [setKills] took the lock in
 * ASV-302, review of #158). The lock belongs to the farm and player, not to the instance (ASV-445, sprint-6a LANES
 * rule 2): a monster page on another tab holds its own source and so its own instance (DECISIONS A18), and its steps
 * still wait on the Kill goals list's.
 *
 * A save import writes kills inside its own Room transaction without the lock ([FarmStore.applyImport]: its block
 * cannot suspend to take a [Mutex]). Room's transaction, not the lock, orders a step against an import: [step]'s read
 * of the stored count and its write are one transaction ([FarmStore.updateValue], ASV-549, BACKLOG 14.1.3), so the
 * import lands wholly before the read or wholly after the write, and a step never overwrites an imported count. Each
 * step reads the stored count fresh, never the count a screen drew. Reading never writes.
 */
class EradicationProgress(
    private val store: FarmStore,
    private val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
) {
    /** Shared by every instance on this farm and player ([lockFor]). */
    private val lock: Mutex = lockFor(farmId, playerId)

    /** Every goal's kill count, by goal id; a goal with no stored count is absent (= 0). */
    fun kills(): Flow<Map<String, Int>> =
        store.progress(farmId, DOMAIN, playerId)
            .map { slots ->
                slots.mapNotNull { (id, slot) ->
                    slot.intValue?.takeUnless { id.startsWith(CLAIMED_PREFIX) }?.let { id to maxOf(0, it) }
                }.toMap()
            }
            .distinctUntilChanged()

    fun kills(goalId: String): Flow<Int> = kills().map { it[goalId] ?: 0 }.distinctUntilChanged()

    /** The goal ids whose reward is claimed (the `claimed.` prefix removed). */
    fun claimedGoalIds(): Flow<Set<String>> =
        store.completedIds(farmId, DOMAIN, playerId)
            .map { ids -> ids.filter { it.startsWith(CLAIMED_PREFIX) }.map { it.removePrefix(CLAIMED_PREFIX) }.toSet() }
            .distinctUntilChanged()

    fun isClaimed(goalId: String): Flow<Boolean> = claimedGoalIds().map { goalId in it }.distinctUntilChanged()

    /** [goalId]'s kill count as the store holds it now; never below 0. */
    suspend fun currentKills(goalId: String): Int =
        maxOf(0, store.slots(farmId, DOMAIN, goalId, playerId).intValue ?: 0)

    /** Writes [kills], clamped at 0 (iOS `setKills`). Locked, as [step]. */
    suspend fun setKills(goalId: String, kills: Int) = lock.withLock { write(goalId, kills) }

    /**
     * Adds [delta] (negative removes) to the count the store holds now, clamped at 0 and saturating at [Int.MAX_VALUE]
     * (iOS `add`, `addingReportingOverflow`). Locked, and the read (fresh from the store) and the write are one Room
     * transaction ([FarmStore.updateValue]), so an import never lands between them.
     */
    suspend fun step(goalId: String, delta: Int) {
        lock.withLock {
            store.updateValue(farmId, DOMAIN, goalId, playerId) { old ->
                val sum = maxOf(0, old ?: 0).toLong() + delta
                sum.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            }
        }
    }

    /** Flips [goalId]'s "Reward claimed" flag: a check-off. */
    suspend fun toggleClaimed(goalId: String) = lock.withLock {
        store.toggleCompleted(farmId, DOMAIN, CLAIMED_PREFIX + goalId, playerId)
    }

    /** The unlocked write: callers hold [lock] ([Mutex] is not re-entrant). */
    private suspend fun write(goalId: String, kills: Int) =
        store.setValue(farmId, DOMAIN, goalId, maxOf(0, kills), playerId)

    companion object {
        /** iOS `TrackerDomain.eradication`. Raw value persisted in `tracker_progress.domain`: never change it. */
        const val DOMAIN = "eradication"

        /** iOS `EradicationProgress.claimedPrefix`. */
        const val CLAIMED_PREFIX = "claimed."

        /**
         * One lock per farm and player, kept for as long as the process runs (one small entry per farm and player), as
         * `SkillsProgress.lockFor`: keyed, so writes on different farms or players never wait on each other.
         */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /** The lock every [EradicationProgress] on farm [farmId] for [playerId] writes under. */
        internal fun lockFor(farmId: Long, playerId: String): Mutex = locks.computeIfAbsent(farmId to playerId) { Mutex() }
    }
}
