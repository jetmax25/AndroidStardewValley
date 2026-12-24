package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.guidedata.BundleItem
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.BundleSlotRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Where one Community Center check-off is stored: `tracker_progress` [domain] and [entityId] (ASV-008 keys). */
data class CcKey(val domain: String, val entityId: String)

/**
 * One slot of the farm's Community Center checklist: iOS `AppShellCoordinator.ChecklistSlot` at `034ccf35`.
 * [itemId] is the row's own, else the standard table's for the same bundle and item name; null for a row with none
 * (money, a quality-only row).
 */
data class ChecklistSlot(
        val bundleId: String,
        val bundleName: String,
        val room: String,
        val itemName: String,
        val itemId: String?,
        val travelingMerchant: Boolean,
        val key: CcKey,
        val completed: Boolean,
        val bundleCompleted: Boolean
)

/** An open slot of an unfinished bundle, one per graph item: iOS `AppShellCoordinator.OpenBundleSlot`. */
data class OpenBundleSlot(
        val item: ItemRow,
        val bundleId: String,
        val bundleName: String,
        val travelingMerchant: Boolean
)

/**
 * One row of the 31 standard bundles (iOS `communityCenterService.rooms()` records), always keyed in
 * [TrackerDomains.CC_STANDARD]. [itemId] is the graph's item for the row's name, else the row's own id.
 */
data class StandardRecord(
        val bundleId: String,
        val bundleName: String,
        val room: String,
        val itemName: String,
        val itemId: String?,
        val key: CcKey,
        val completed: Boolean
)

/**
 * The farm's Community Center bundle slots, read from [FarmStore] and the guide tables (ASV-123): iOS
 * `communityCenterChecklistSlots` / `openBundleSlots` (`AppShellCoordinator.swift:1880-1957` at `034ccf35`) and
 * `forageCheckOff` (`:696-708`).
 *
 * Keys are the ASV-008 ones ([recordKeys]): `<bundleId>.<itemId ?: name>`, `#n` for the n-th row of one key in a
 * bundle; a standard bundle's rows in [TrackerDomains.CC_STANDARD], a remixed-only bundle's in
 * [TrackerDomains.CC_REMIXED]. A remixed farm's slot choices are [CC_REMIX] `slot.<slotId>` texts (read only).
 * The only write is [toggle].
 *
 * Settings snapshot: the read functions take the farm's settings (route, Remixed Bundles) from the [StoredFarm]
 * passed in, at call time; their Flows follow check-offs and slot choices only. Callers re-subscribe with
 * `flatMapLatest` over [FarmStore.currentFarm] so a farm or settings change is picked up.
 */
class CommunityCenterSlots(private val store: FarmStore, private val guideData: GuideData) {

    /**
     * Every slot of every bundle on the Community Center route; empty on the Joja route. Standard farm: the 31
     * standard bundles in iOS record order ([standardBundles]). Remixed farm: one bundle per slot
     * ([CommunityCenterSlotResolver]), rooms in record order then any only the slot table has, each room's slots in
     * game order; a placed standard bundle's rows in record order, a remixed-only bundle's in table order.
     * The farm's settings are [farm]'s at call time: re-subscribe (`flatMapLatest` over [FarmStore.currentFarm]).
     */
    fun checklistSlots(farm: StoredFarm): Flow<List<ChecklistSlot>> =
            combine(
                    store.progress(farm.id, TrackerDomains.CC_STANDARD),
                    store.progress(farm.id, TrackerDomains.CC_REMIXED),
                    store.progress(farm.id, CC_REMIX)
            ) { standard, remixed, choices ->
                Progress(
                        standard.filterValues { it.completed }.keys,
                        remixed.filterValues { it.completed }.keys,
                        choices.mapValues { it.value.textValue }
                )
            }.map { progress -> slots(farm.context, progress) }

    /**
     * Slots of unfinished bundles not yet done, in [checklistSlots] order, one per graph item (the first wins); a
     * slot whose item the graph lacks is left out. iOS `openBundleSlots` (`AppShellCoordinator.swift:1947-1957`).
     * The farm's settings are [farm]'s at call time: re-subscribe (`flatMapLatest` over [FarmStore.currentFarm]).
     */
    fun openBundleSlots(farm: StoredFarm): Flow<List<OpenBundleSlot>> = checklistSlots(farm).map { slots ->
        val graph = guideData.itemGraph()
        val seen = HashSet<String>()
        slots.filter { !it.bundleCompleted && !it.completed }.mapNotNull { slot ->
            val id = slot.itemId ?: return@mapNotNull null
            if (id in seen) return@mapNotNull null
            val item = graph.item(id) ?: return@mapNotNull null
            seen += id
            OpenBundleSlot(item, slot.bundleId, slot.bundleName, slot.travelingMerchant)
        }
    }

    /**
     * Every row of the 31 standard bundles with its [TrackerDomains.CC_STANDARD] key and done flag, in iOS record
     * order ([standardBundles]), whatever the farm's remix setting or route: a Joja or remixed farm keeps its
     * standard records (`AppShellCoordinator.swift:696-708`). For Today's forage boxes and item detail's status rows.
     * Reads only [farm]'s id, so a settings change needs no re-subscribe; a farm change does.
     */
    fun standardRecords(farm: StoredFarm): Flow<List<StandardRecord>> =
            store.completedIds(farm.id, TrackerDomains.CC_STANDARD).map { done ->
                val graph = guideData.itemGraph()
                standardBundles().flatMap { (bundle, rows) ->
                    rows.map { (item, entityId) ->
                        StandardRecord(
                                bundle.id, bundle.name, bundle.room, item.name,
                                graph.itemNamed(item.name)?.id ?: item.itemId,
                                CcKey(TrackerDomains.CC_STANDARD, entityId), entityId in done
                        )
                    }
                }
            }

    /**
     * The record Today's forage box for [itemId] checks off: one in a bundle whose name contains "Foraging" first,
     * else the item's first standard record; null when no standard record has the item. iOS `forageCheckOff`.
     */
    fun forageRecord(farm: StoredFarm, itemId: String): Flow<StandardRecord?> =
            standardRecords(farm).map { records -> forageRecordIn(records, itemId) }

    /**
     * A check-off: flips the flag at [key] on [farm], the read and the write in one transaction. With [from], only while
     * the stored flag is still [from] (ASV-671: a box that asks for one state never undoes a write made meanwhile).
     */
    suspend fun toggle(farm: StoredFarm, key: CcKey, from: Boolean? = null) {
        store.toggleCommunityCenter(guideData, farm.id, key, from)
    }

    private data class Progress(val standard: Set<String>, val remixed: Set<String>, val choices: Map<String, String?>)

    /** A bundle with its rows, each paired with its entity id (computed from table position), in display order. */
    private data class KeyedBundle(val bundle: BundleRow, val rows: List<Pair<BundleItem, String>>)

    /**
     * The 31 standard bundles as iOS lists its records (`SDCommunityCenterService.rooms()`, `:28-36` at
     * `034ccf35`): by room name, then bundle name, then item name. Each key is computed from table position first.
     */
    private suspend fun standardBundles(): List<KeyedBundle> =
            guideData.bundles().rows
                    .filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }
                    .sortedWith(compareBy({ it.room }, { it.name }))
                    .map { bundle -> KeyedBundle(bundle, bundle.items.zip(recordKeys(bundle)).sortedBy { it.first.name }) }

    private suspend fun slots(context: FarmContext, progress: Progress): List<ChecklistSlot> {
        if (context.route != FarmRoute.COMMUNITY_CENTER) return emptyList()
        val standard = standardBundles()
        // iOS keys the standard table by "<bundle name>|<item name>", the first row with an id winning.
        val table = HashMap<String, Pair<String?, Boolean>>()
        for ((bundle, rows) in standard) {
            for ((item, _) in rows) {
                val k = "${bundle.name}|${item.name}"
                if (table[k]?.first == null) table[k] = item.itemId to item.travelingMerchant
            }
        }
        val slotTable = guideData.bundleSlots().rows
        val bundles: List<Pair<KeyedBundle, String>> = if (context.remixedBundles && slotTable.isNotEmpty()) {
            val standardById = standard.associateBy { it.bundle.id }
            val byId = guideData.bundles().rows.associateBy { it.id }
            val resolver = CommunityCenterSlotResolver(slotTable)
            val placement = resolver.placement { progress.choices[slotKey(it)] }
            val rooms = (standard.map { it.bundle.room } + resolver.roomsInOrder).distinct()
            rooms.flatMap { room ->
                resolver.slotsIn(room).mapNotNull { slot ->
                    val id = placement[slot.id] ?: return@mapNotNull null
                    val keyed = standardById[id] ?: byId[id]?.let { KeyedBundle(it, it.items.zip(recordKeys(it))) }
                    keyed?.let { it to room }
                }
            }
        } else {
            standard.map { it to it.bundle.room }
        }
        return bundles.flatMap { (keyed, room) ->
            val bundle = keyed.bundle
            val remixedOnly = bundle.variant != GuideData.STANDARD_BUNDLE_VARIANT
            val domain = if (remixedOnly) TrackerDomains.CC_REMIXED else TrackerDomains.CC_STANDARD
            val done = if (remixedOnly) progress.remixed else progress.standard
            val bundleDone = completedCount(keyed.rows.filter { it.second in done }.map { it.first }) >=
                    neededCount(bundle, remixedOnly)
            keyed.rows.map { (item, entityId) ->
                val row = table["${bundle.name}|${item.name}"]
                ChecklistSlot(
                        bundleId = bundle.id,
                        bundleName = bundle.name,
                        room = room,
                        itemName = item.name,
                        itemId = item.itemId ?: row?.first,
                        travelingMerchant = item.travelingMerchant || (row?.second ?: false),
                        key = CcKey(domain, entityId),
                        completed = entityId in done,
                        bundleCompleted = bundleDone
                )
            }
        }
    }

    companion object {
        /** A remixed farm's slot choices: entity `slot.<slotId>`, text the chosen bundle id (iOS `ccRemix`). */
        const val CC_REMIX = "ccRemix"
        private const val FORAGING = "Foraging"

        /**
         * [forageRecord]'s pick among [records] (a [standardRecords] emission), for a caller that reads the records once
         * for many items (Today's forage boxes, ASV-136).
         */
        fun forageRecordIn(records: List<StandardRecord>, itemId: String): StandardRecord? {
            val matches = records.filter { it.itemId == itemId }
            return matches.firstOrNull { it.bundleName.contains(FORAGING) } ?: matches.firstOrNull()
        }

        /** iOS `CommunityCenterRemixKeys.slot`. Persisted: never change it. */
        fun slotKey(slotId: String): String = "slot.$slotId"

        /**
         * Each row's entity id, in row order: `<bundleId>.<itemId ?: name>`, `#n` for the n-th (n ≥ 2) row of the
         * same key in the bundle. The ASV-008 form (`tools/build_v4_id_map.py` `cc_key`): never change it.
         */
        fun recordKeys(bundle: BundleRow): List<String> {
            val seen = HashMap<String, Int>()
            return bundle.items.map { item ->
                val key = item.itemId ?: item.name
                val n = (seen[key] ?: 0) + 1
                seen[key] = n
                "${bundle.id}.$key" + if (n > 1) "#$n" else ""
            }
        }

        /**
         * Whether ticking [entityId] newly completes its standard bundle of [bundles], with [done] the
         * [TrackerDomains.CC_STANDARD] ids ticked now: iOS's `completedMilestoneCount` rises then (the bundle, and
         * with a room's last bundle the room too). The Community Center screen's "bundle complete" rule. False for an
         * id already ticked, an extra slot of a complete bundle, or an id of no standard bundle.
         */
        fun completesBundle(bundles: List<BundleRow>, done: Set<String>, entityId: String): Boolean {
            if (entityId in done) return false
            return bundles.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }.any { bundle ->
                val rows = bundle.items.zip(recordKeys(bundle))
                if (rows.none { it.second == entityId }) return@any false
                val needed = neededCount(bundle, remixedOnly = false)
                completedCount(rows.filter { it.second in done }.map { it.first }) < needed &&
                        completedCount(rows.filter { it.second in done || it.second == entityId }.map { it.first }) >= needed
            }
        }

        /** Done rows, the rows of one `alternativeGroup` counting once (iOS `CommunityCenterBundle.numItemsCompleted`). */
        internal fun completedCount(checked: List<BundleItem>): Int =
                checked.count { it.alternativeGroup == null } + checked.mapNotNull { it.alternativeGroup }.toSet().size

        /** A remixed-only bundle needs `needed` capped at its pick count (iOS `init(remixed:)`); a standard one `needed`. */
        internal fun neededCount(bundle: BundleRow, remixedOnly: Boolean): Int =
                if (remixedOnly) minOf(bundle.needed, bundle.itemPickCount ?: bundle.needed) else bundle.needed
    }
}

/**
 * Which bundle each slot shows on a remixed farm: iOS `CommunityCenterSlotResolver.placement`
 * (`CommunityCenterRemix.swift:40-80` at `034ccf35`). Pure. Room by room, slots in `inGameOrder`:
 * - a stored choice counts when it is one of the slot's options and no earlier slot of the room holds it;
 * - an unset slot shows its standard bundle when that is an option no slot of the room holds, else the first option
 *   no slot of the room holds (else the first option).
 */
class CommunityCenterSlotResolver(val slots: List<BundleSlotRow>) {

    /** Slot id → the bundle id it shows. [stored] is a slot id's saved choice, if any. */
    fun placement(stored: (String) -> String?): Map<String, String> {
        val placed = LinkedHashMap<String, String>()
        for (room in roomsInOrder) {
            val held = HashSet<String>()
            val unset = mutableListOf<BundleSlotRow>()
            for (slot in slotsIn(room)) {
                val choice = stored(slot.id)
                if (choice != null && choice in slot.remixOptionIds && choice !in held) {
                    placed[slot.id] = choice
                    held += choice
                } else {
                    unset += slot
                }
            }
            for (slot in unset) {
                val standard = slot.standardBundleId
                val pick = if (standard != null && standard in slot.remixOptionIds && standard !in held) {
                    standard
                } else {
                    slot.remixOptionIds.firstOrNull { it !in held } ?: slot.remixOptionIds.firstOrNull()
                } ?: continue
                placed[slot.id] = pick
                held += pick
            }
        }
        return placed
    }

    /**
     * The "Change" menu of [slotId]: its options in table order, less those a sibling slot of its room holds in
     * [placement]. The slot's own bundle stays. Empty for an unknown slot or one with fewer than two options. iOS
     * `CommunityCenterSlotResolver.changeOptions` (`CommunityCenterRemix.swift:83-89` at `034ccf35`).
     */
    fun changeOptions(slotId: String, placement: Map<String, String>): List<String> {
        val slot = slots.firstOrNull { it.id == slotId } ?: return emptyList()
        if (slot.remixOptionIds.size <= 1) return emptyList()
        val siblings = slotsIn(slot.room).filter { it.id != slotId }.mapNotNull { placement[it.id] }.toSet()
        return slot.remixOptionIds.filter { it !in siblings }
    }

    /** Rooms in the order their first slot appears. */
    val roomsInOrder: List<String> get() = slots.map { it.room }.distinct()

    fun slotsIn(room: String): List<BundleSlotRow> =
            slots.filter { it.room == room }.sortedWith(compareBy({ it.inGameOrder }, { it.id }))
}

/**
 * The one Community Center check-off write: [FarmStore.toggleCompleted] at [key], telling it whether a tick completes a
 * standard bundle ([CommunityCenterSlots.completesBundle], from the rows read just before). That read only feeds the
 * report: if it fails the flag is written all the same. Not cancellable, so the read adds no point where leaving a page
 * loses the check-off.
 */
internal suspend fun FarmStore.toggleCommunityCenter(guideData: GuideData, farmId: Long, key: CcKey, from: Boolean? = null) {
    withContext(NonCancellable) {
        val milestone = key.domain == TrackerDomains.CC_STANDARD && try {
            val done = rows(farmId, key.domain).filterValues { it.completed }.keys
            CommunityCenterSlots.completesBundle(guideData.bundles().rows, done, key.entityId)
        } catch (e: Exception) {
            false
        }
        if (from == null) {
            toggleCompleted(farmId, key.domain, key.entityId, completedMilestone = milestone)
        } else {
            toggleCompletedIf(farmId, key.domain, key.entityId, completedMilestone = milestone) { it == from }
        }
    }
}
