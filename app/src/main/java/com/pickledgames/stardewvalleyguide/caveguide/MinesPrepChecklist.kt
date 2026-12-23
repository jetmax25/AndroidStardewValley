package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.notes.IosJson
import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonReader
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okio.Buffer
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * One read of farm [MinesPrepChecklist]'s rows: the checked flag ids and the user's own lines, in the order added.
 */
data class MinesPrepSnapshot(
    /** Every completed `minesPrep` flag id (`item.<id>`, `custom.<line>`). */
    val checkedIds: Set<String> = emptySet(),
    /** The user's own lines, in the order added (iOS `customItems`). */
    val customItems: List<String> = emptyList(),
) {
    /** iOS `isChecked(_:)`. */
    fun isChecked(itemId: String): Boolean = MinesPrepChecklist.itemCheckId(itemId) in checkedIds

    /** iOS `isCustomChecked(_:)`. */
    fun isCustomChecked(line: String): Boolean = MinesPrepChecklist.customCheckId(line) in checkedIds
}

/**
 * What to bring into the Mines today on farm [farmId]: the prep categories plus the user's own lines (iOS
 * `MinesPrepChecklist`, `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPrepChecklist.swift:10-105` at
 * `034ccf35`).
 *
 * Checks live in the daily domain [CaveGuideDomains.MINES_PREP], so the farm's "Next day" clears them
 * ([com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations]); the custom lines are a text slot of the same
 * domain, and a day advance clears flags only, so they stay.
 *
 * Storage shapes (persisted; never change them):
 * - a suggested item's check: completion flag `item.<item id>` ([itemCheckId]);
 * - a custom line's check: completion flag `custom.<line>` ([customCheckId]);
 * - the custom lines: the text of id [CUSTOM_ID], a JSON array of strings as Foundation's `JSONEncoder` writes it
 *   (unsorted, `/` escaped as `\/`: [encode]); absent or unreadable = none; an empty list stores null.
 *
 * `minesPrep` is shared ([ProgressScope]), so every row is the host's; writes still ask [player] at write time
 * ([ChecklistPlayer.forWrite], DECISIONS A20). [addCustomItem], [removeCustomItem] and [resetChecks] read, decide and
 * write under the process-wide per-farm [lockFor], deciding from a read taken inside it.
 *
 * iOS counts a box (suggested or custom) as a check-off and writes a line's add or removal and Reset as edits: each
 * write says which it is, and the edits pass `checkOff = false` ([FarmStore.writes]).
 */
class MinesPrepChecklist(
    private val store: FarmStore,
    private val farmId: Long,
    categories: List<MinePrepCategory>,
    /** Who a write lands on, asked at write time; the host with no co-op service. */
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) {
    /** The categories by `inGameOrder` (iOS `categories`). */
    val categories: List<MinePrepCategory> = categories.sortedBy { it.inGameOrder }

    /** The farm's checks and lines, now and after every change. Reading never writes. */
    fun observe(): Flow<MinesPrepSnapshot> =
        store.progress(farmId, CaveGuideDomains.MINES_PREP, ProgressScope.HOST).map(::snapshot).distinctUntilChanged()

    // Suggested items

    suspend fun isChecked(itemId: String): Boolean =
        store.slots(farmId, CaveGuideDomains.MINES_PREP, itemCheckId(itemId)).completed

    /** A check-off (iOS counts the box through its wrapper). */
    suspend fun setChecked(itemId: String, checked: Boolean) {
        store.setCompleted(farmId, CaveGuideDomains.MINES_PREP, itemCheckId(itemId), checked, player.forWrite(farmId))
    }

    /** A check-off (iOS counts the box through its wrapper): the read and the write in one transaction. */
    suspend fun toggle(itemId: String) {
        store.toggleCompleted(farmId, CaveGuideDomains.MINES_PREP, itemCheckId(itemId), player.forWrite(farmId))
    }

    // Custom lines

    /** The user's own lines, in the order added (iOS `customItems`), read now. */
    suspend fun customItems(): List<String> = decode(
        store.slots(farmId, CaveGuideDomains.MINES_PREP, CUSTOM_ID).textValue,
    )

    /**
     * An edit (iOS writes it past the check-off wrapper): adds a trimmed, non-empty line that is not already listed.
     * Returns whether it was added. A read-modify-write of the whole array: under [lockFor], from the lines read inside
     * it, so two adds at once (two screens, two quick taps) each keep the other's line.
     */
    suspend fun addCustomItem(line: String): Boolean {
        val trimmed = line.trim()
        return lockFor(farmId).withLock {
            val writePlayer = player.forWrite(farmId)
            val lines = customItemsFor(writePlayer)
            if (trimmed.isEmpty() || trimmed in lines) return@withLock false
            saveCustomItems(lines + trimmed, writePlayer)
            true
        }
    }

    /**
     * An edit, not a check-off (iOS sends it through its edit store, past the ad hook): drops
     * [line] from the array, then clears its check only when it is set ([FarmStore.toggleCompletedIf], one
     * transaction). Under [lockFor], from the lines read inside it.
     */
    suspend fun removeCustomItem(line: String) {
        lockFor(farmId).withLock {
            val writePlayer = player.forWrite(farmId)
            saveCustomItems(customItemsFor(writePlayer).filter { it != line }, writePlayer)
            // An edit (iOS `editStore.setCompleted`, `MinesPrepChecklist.swift:70-77`).
            store.toggleCompletedIf(farmId, CaveGuideDomains.MINES_PREP, customCheckId(line), writePlayer, checkOff = false) { it }
        }
    }

    suspend fun isCustomChecked(line: String): Boolean =
        store.slots(farmId, CaveGuideDomains.MINES_PREP, customCheckId(line)).completed

    /** A check-off (iOS counts the box through its wrapper). */
    suspend fun setCustomChecked(line: String, checked: Boolean) {
        store.setCompleted(farmId, CaveGuideDomains.MINES_PREP, customCheckId(line), checked, player.forWrite(farmId))
    }

    /**
     * A check-off (iOS counts the box through its wrapper): flips [line]'s check, the read and the write in one
     * transaction (iOS reads then sets; the result is the same).
     */
    suspend fun toggleCustom(line: String) {
        store.toggleCompleted(farmId, CaveGuideDomains.MINES_PREP, customCheckId(line), player.forWrite(farmId))
    }

    // Reset

    /**
     * An edit (the "Reset" button; iOS `store.resetDaily(.minesPrep)`): clears every check now; the custom lines stay.
     * Android's `FarmStore` has no one-domain reset, so this reads the domain's completed ids under [lockFor] and clears
     * each one that is still set ([FarmStore.toggleCompletedIf]).
     */
    suspend fun resetChecks() {
        lockFor(farmId).withLock {
            val writePlayer = player.forWrite(farmId)
            val checked = store.rows(farmId, CaveGuideDomains.MINES_PREP, writePlayer).filterValues { it.completed }.keys
            for (id in checked) {
                // An edit (iOS `store.resetDaily`, which its wrapper passes through, `CheckOffServices.swift:191`).
                store.toggleCompletedIf(farmId, CaveGuideDomains.MINES_PREP, id, writePlayer, checkOff = false) { it }
            }
        }
    }

    private suspend fun customItemsFor(playerId: String): List<String> =
        decode(store.slots(farmId, CaveGuideDomains.MINES_PREP, CUSTOM_ID, playerId).textValue)

    private suspend fun saveCustomItems(lines: List<String>, playerId: String) {
        store.setText(farmId, CaveGuideDomains.MINES_PREP, CUSTOM_ID, encode(lines), playerId)
    }

    companion object {
        /** The text slot of the custom lines, and the prefix of a line's check. Persisted: never change it. */
        const val CUSTOM_ID = "custom"

        /** The prefix of a suggested item's check. Persisted: never change it. */
        const val ITEM_PREFIX = "item."

        /** One lock per farm for the life of the process: `minesPrep` is shared, so not per player. */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock [addCustomItem], [removeCustomItem] and [resetChecks] write farm [farmId]'s prep rows under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** Item [itemId]'s check id, `item.<item id>` (iOS `itemCheckID`). */
        fun itemCheckId(itemId: String): String = "$ITEM_PREFIX$itemId"

        /** Line [line]'s check id, `custom.<line>` (iOS `customCheckID`). */
        fun customCheckId(line: String): String = "$CUSTOM_ID.$line"

        /** The snapshot the `minesPrep` rows hold. */
        fun snapshot(rows: Map<String, TrackerSlots>): MinesPrepSnapshot = MinesPrepSnapshot(
            checkedIds = rows.filterValues { it.completed }.keys,
            customItems = decode(rows[CUSTOM_ID]?.textValue),
        )

        /**
         * The lines as Foundation's `JSONEncoder` writes `[String]`: `["Torches","Ladder \"spare\""]`, in order,
         * strings escaped by [IosJson.quote] (`/` as `\/`). An empty list is null (iOS clears the text).
         */
        fun encode(lines: List<String>): String? =
            if (lines.isEmpty()) null else lines.joinToString(",", "[", "]") { IosJson.quote(it) }

        /** iOS `JSONDecoder().decode([String].self, …)`: a JSON array of strings, or none for anything else. */
        fun decode(json: String?): List<String> {
            if (json == null) return emptyList()
            return try {
                JsonReader.of(Buffer().writeUtf8(json)).use { reader ->
                    val lines = mutableListOf<String>()
                    reader.beginArray()
                    while (reader.hasNext()) {
                        if (reader.peek() != JsonReader.Token.STRING) return emptyList()
                        lines += reader.nextString()
                    }
                    reader.endArray()
                    if (reader.peek() != JsonReader.Token.END_DOCUMENT) return emptyList()
                    lines
                }
            } catch (_: IOException) {
                emptyList()
            } catch (_: JsonDataException) {
                emptyList()
            }
        }
    }
}
