package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * A snapshot of one farm's Mines progress: the planner's input (iOS `MinesState`, `MinesProgress.swift:27-46` at
 * `034ccf35`). Pure value, no storage. [deepestFloor] is clamped to `0..MAX_FLOOR` by the constructor.
 */
class MinesState(
    deepestFloor: Int,
    val dangerousMode: Boolean = false,
    /** Floors whose treasure chest has been opened. */
    val treasureCollected: Set<Int> = emptySet(),
) {
    /** 0 means the player has not gone below the entrance. */
    val deepestFloor: Int = clamp(deepestFloor)

    override fun equals(other: Any?): Boolean = other is MinesState && deepestFloor == other.deepestFloor &&
        dangerousMode == other.dangerousMode && treasureCollected == other.treasureCollected

    override fun hashCode(): Int = (deepestFloor * 31 + dangerousMode.hashCode()) * 31 + treasureCollected.hashCode()

    override fun toString(): String =
        "MinesState(deepestFloor=$deepestFloor, dangerousMode=$dangerousMode, treasureCollected=$treasureCollected)"

    companion object {
        /** The Mines' floor count; [deepestFloor] is clamped to `0..MAX_FLOOR`. */
        const val MAX_FLOOR = 120

        fun clamp(floor: Int): Int = minOf(maxOf(floor, 0), MAX_FLOOR)
    }
}

/**
 * Farm [farmId]'s Mines progress in the tracker store, domain [CaveGuideDomains.MINES] (iOS `MinesProgress`,
 * `MinesProgress.swift:55-99` at `034ccf35`).
 *
 * Storage shapes (persisted; never change them):
 * - deepest floor: the int slot of id [DEEPEST_FLOOR_ID]; absent = 0; clamped to `0..120` on read and on write.
 * - Dangerous mode: the text slot of id [DANGEROUS_MODE_ID], `"true"` or `"false"`; absent = false.
 * - collected treasure: completion flags with ids `treasure.<floor>` ([treasureId]).
 *
 * `mines` is shared ([ProgressScope]), so every row is the host's whoever is viewed. Writes still ask [player] at write
 * time ([ChecklistPlayer.forWrite], DECISIONS A20), so a later change of scope needs no edit to the writes (the reads
 * in [observe] name the host and would need one).
 *
 * iOS counts the treasure box as a check-off and the floor stepper and Dangerous switch as edits; Android has no
 * check-off hook until S8 (BACKLOG 8.3.6, 10.5.1): each write says which it is.
 */
class MinesProgress(
    private val store: FarmStore,
    private val farmId: Long,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    /** The farm's Mines state, now and after every change (iOS `state`). Reading never writes. */
    fun observe(): Flow<MinesState> =
        store.progress(farmId, CaveGuideDomains.MINES, ProgressScope.HOST).map(::state).distinctUntilChanged()

    /**
     * An edit (iOS writes it past the check-off wrapper): stores [floor] clamped to `0..120`. Lowering it is allowed
     * (the user correcting a mistake). Under [lockFor], so it never lands between a [stepDeepestFloor]'s read and write
     * (the step would overwrite it with a floor computed from the old value).
     */
    suspend fun setDeepestFloor(floor: Int) = lockFor(farmId).withLock {
        store.setValue(farmId, CaveGuideDomains.MINES, DEEPEST_FLOOR_ID, MinesState.clamp(floor), player.forWrite(farmId))
    }

    /**
     * An edit (the stepper's ±1; iOS writes it past the check-off wrapper): the stored floor plus [delta], clamped. A
     * read-modify-write: it runs under the per-farm [lockFor] and reads the floor fresh inside it, never a value a
     * screen drew, so two quick taps (or two screens) each step from what the other wrote. Returns the floor written.
     */
    suspend fun stepDeepestFloor(delta: Int): Int = lockFor(farmId).withLock {
        val writePlayer = player.forWrite(farmId)
        val stored = store.slots(farmId, CaveGuideDomains.MINES, DEEPEST_FLOOR_ID, writePlayer).intValue ?: 0
        val next = MinesState.clamp(MinesState.clamp(stored) + delta)
        store.setValue(farmId, CaveGuideDomains.MINES, DEEPEST_FLOOR_ID, next, writePlayer)
        next
    }

    /** An edit (iOS writes it past the check-off wrapper): text `"true"` or `"false"`, never cleared. */
    suspend fun setDangerousMode(on: Boolean) {
        store.setText(farmId, CaveGuideDomains.MINES, DANGEROUS_MODE_ID, if (on) TRUE else FALSE, player.forWrite(farmId))
    }

    /** A check-off (iOS counts the treasure box through its wrapper): floor [floor]'s chest flag. */
    suspend fun setTreasureCollected(floor: Int, collected: Boolean) {
        store.setCompleted(farmId, CaveGuideDomains.MINES, treasureId(floor), collected, player.forWrite(farmId))
    }

    /**
     * A check-off (iOS counts the treasure box through its wrapper): flips floor [floor]'s chest flag, the read and the
     * write in one transaction ([FarmStore.toggleCompleted]), never from a flag a screen drew.
     */
    suspend fun toggleTreasure(floor: Int) {
        store.toggleCompleted(farmId, CaveGuideDomains.MINES, treasureId(floor), player.forWrite(farmId))
    }

    companion object {
        /** The int slot of the deepest floor. Persisted: never change it. */
        const val DEEPEST_FLOOR_ID = "deepestFloor"

        /** The text slot of Dangerous mode. Persisted: never change it. */
        const val DANGEROUS_MODE_ID = "dangerousMode"

        /** The prefix of a treasure chest's flag id. Persisted: never change it. */
        const val TREASURE_PREFIX = "treasure."

        private const val TRUE = "true"
        private const val FALSE = "false"

        /** One lock per farm for the life of the process: `mines` is shared, so not per player. */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock [stepDeepestFloor] and [setDeepestFloor] write farm [farmId]'s deepest floor under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** Floor [floor]'s treasure flag id, `treasure.<floor>`. */
        fun treasureId(floor: Int): String = "$TREASURE_PREFIX$floor"

        /** The state the `mines` rows hold: absent deepest = 0, clamped; dangerous only for text `"true"`. */
        fun state(rows: Map<String, TrackerSlots>): MinesState = MinesState(
            deepestFloor = rows[DEEPEST_FLOOR_ID]?.intValue ?: 0,
            dangerousMode = rows[DANGEROUS_MODE_ID]?.textValue == TRUE,
            treasureCollected = rows.filter { it.value.completed && it.key.startsWith(TREASURE_PREFIX) }
                .keys.mapNotNullTo(HashSet()) { it.removePrefix(TREASURE_PREFIX).toIntOrNull() },
        )
    }
}
