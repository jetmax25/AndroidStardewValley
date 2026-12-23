package com.pickledgames.stardewvalleyguide.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.farm.CcKey
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlotResolver
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.farm.toggleCommunityCenter
import com.pickledgames.stardewvalleyguide.guidedata.BundleItem
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** One Community Center room: iOS `Room` (`CommunityCenterModels.swift` at `034ccf35`). [name] is also its id. */
data class CcRoom(val name: String, val reward: String, val bundles: List<CcBundle>) {
    val completedBundles: Int get() = bundles.count { it.isCompleted }
}

/**
 * One bundle as the Community Center screen shows it: iOS `CommunityCenterBundle`.
 *
 * [id] is stable across re-reads: [bundleId] on a standard farm, `<slotId>.<bundleId>` on a remixed one.
 * [slotId] is null on a standard farm. [needed] is the table's `needed`, capped at [itemPickCount] for a remixed-only
 * bundle (iOS `init(remixed:)`). [itemPickCount] is set only for a remixed-only bundle that lists more items than the
 * game draws.
 */
data class CcBundle(
        val id: String,
        val name: String,
        val bundleId: String,
        val slotId: String?,
        val needed: Int,
        val itemPickCount: Int?,
        val items: List<CcItem>
) {
    /** Checked slots, the checked rows of one `alternativeGroup` counting once (iOS `numItemsCompleted`). */
    val completedCount: Int
        get() {
            val checked = items.filter { it.isCompleted }
            return checked.count { it.alternativeGroup == null } + checked.mapNotNull { it.alternativeGroup }.toSet().size
        }

    val isCompleted: Boolean get() = completedCount >= needed
}

/**
 * One row of a bundle: iOS `BundleItem`. [itemId] is the row's own, else the item graph's for [name], else, for a
 * quality row, its base item's ([BundleItemNames.itemId], ASV-264: "Parsnip High Quality" sorts and draws as Parsnip);
 * null for a money row. [guide] is the row's non-empty lines joined by newline. [key] is where its check-off is stored
 * (ASV-008); it never depends on [itemId].
 */
data class CcItem(
        val name: String,
        val quantity: Int,
        val itemId: String?,
        val seasons: List<String>,
        val guide: String,
        val travelingMerchant: Boolean,
        val alternativeGroup: Int?,
        val key: CcKey,
        val isCompleted: Boolean
) {
    val displayLabel: String get() = if (quantity > 1) "$name ×$quantity" else name
}

/** One entry of a slot's "Change" menu. */
data class CcChangeOption(val bundleId: String, val name: String, val isChosen: Boolean)

/**
 * The Community Center screen's rooms, bundles and slot choices over [FarmStore] and the guide tables (ASV-201):
 * iOS `CommunityCenterViewModel.rooms` / `changeOptions` / `choose` / `toggleItem` (`CommunityCenterViewModel.swift`
 * `46-121`, `211-219` at `034ccf35`).
 *
 * Built beside [CommunityCenterSlots] (ASV-123) with the same keys, order and placement: a standard bundle's rows in
 * [TrackerDomains.CC_STANDARD], a remixed-only bundle's in [TrackerDomains.CC_REMIXED], slot choices in
 * [CommunityCenterSlots.CC_REMIX] `slot.<slotId>`.
 *
 * Settings snapshot: every call reads the farm's Remixed Bundles setting from the [StoredFarm] passed in; [rooms]
 * follows check-offs and slot choices only. Callers re-subscribe with `flatMapLatest` over
 * [FarmStore.currentFarm]. The Joja route is not applied here (the screen switches, ASV-203).
 */
class CommunityCenterRooms(private val store: FarmStore, private val guideData: GuideData) {

    /**
     * Standard farm: the 31 standard bundles in iOS record order (room, bundle, item by name), grouped by room.
     * Remixed farm (Remixed Bundles on and a non-empty slot table): one bundle per slot, rooms in record order then
     * any only the slot table has, each room's bundles in slot order; a room with no bundle is left out.
     */
    fun rooms(farm: StoredFarm): Flow<List<CcRoom>> =
            combine(
                    store.completedIds(farm.id, TrackerDomains.CC_STANDARD),
                    store.completedIds(farm.id, TrackerDomains.CC_REMIXED),
                    store.progress(farm.id, CommunityCenterSlots.CC_REMIX)
            ) { standard, remixed, choices ->
                build(farm, standard, remixed, choices.mapValues { it.value.textValue })
            }

    /**
     * The "Change" menu of [slotId] on [farm]: the slot's options in table order less those a sibling slot holds,
     * the slot's own marked. Empty on a standard farm, for an unknown slot and for a slot with one option.
     */
    suspend fun changeOptions(farm: StoredFarm, slotId: String): List<CcChangeOption> {
        val resolver = remixResolver(farm) ?: return emptyList()
        val placement = placement(farm, resolver)
        val byId = guideData.bundles().rows.associateBy { it.id }
        return resolver.changeOptions(slotId, placement).mapNotNull { id ->
            byId[id]?.let { CcChangeOption(id, it.name, placement[slotId] == id) }
        }
    }

    /**
     * Saves [bundleId] as [slotId]'s choice on [farm] (`ccRemix`, `slot.<slotId>`). Refused, with nothing written,
     * unless it is one of [changeOptions]. Check-offs are untouched, so switching back shows them again.
     */
    suspend fun choose(farm: StoredFarm, slotId: String, bundleId: String): Boolean {
        val resolver = remixResolver(farm) ?: return false
        if (bundleId !in resolver.changeOptions(slotId, placement(farm, resolver))) return false
        store.setText(farm.id, CommunityCenterSlots.CC_REMIX, CommunityCenterSlots.slotKey(slotId), bundleId)
        return true
    }

    /** A check-off: flips [item]'s flag on [farm], the read and the write in one transaction. */
    suspend fun toggle(farm: StoredFarm, item: CcItem) {
        store.toggleCommunityCenter(guideData, farm.id, item.key)
    }

    /** The resolver over the slot table when [farm] shows the Remixed set; null on the Standard set. */
    private suspend fun remixResolver(farm: StoredFarm): CommunityCenterSlotResolver? {
        if (!farm.context.remixedBundles) return null
        val table = guideData.bundleSlots().rows
        return if (table.isEmpty()) null else CommunityCenterSlotResolver(table)
    }

    private suspend fun placement(farm: StoredFarm, resolver: CommunityCenterSlotResolver): Map<String, String> {
        val choices = store.progress(farm.id, CommunityCenterSlots.CC_REMIX).first()
        return resolver.placement { choices[CommunityCenterSlots.slotKey(it)]?.textValue }
    }

    /** A bundle row with each of its rows paired with its entity id, in display order. */
    private data class Keyed(val bundle: BundleRow, val rows: List<Pair<BundleItem, String>>)

    /** The 31 standard bundles in iOS record order (`SDCommunityCenterService.rooms()`), as ASV-123 lists them. */
    private fun standardBundles(all: List<BundleRow>): List<Keyed> =
            all.filter { it.variant == GuideData.STANDARD_BUNDLE_VARIANT }
                    .sortedWith(compareBy({ it.room }, { it.name }))
                    .map { b -> Keyed(b, b.items.zip(CommunityCenterSlots.recordKeys(b)).sortedBy { it.first.name }) }

    private suspend fun build(
            farm: StoredFarm, standardDone: Set<String>, remixedDone: Set<String>, choices: Map<String, String?>
    ): List<CcRoom> {
        val all = guideData.bundles().rows
        val graph = guideData.itemGraph()
        val standard = standardBundles(all)

        fun bundle(keyed: Keyed, slotId: String?): CcBundle {
            val b = keyed.bundle
            val remixedOnly = b.variant != GuideData.STANDARD_BUNDLE_VARIANT
            val domain = if (remixedOnly) TrackerDomains.CC_REMIXED else TrackerDomains.CC_STANDARD
            val done = if (remixedOnly) remixedDone else standardDone
            return CcBundle(
                    id = slotId?.let { "$it.${b.id}" } ?: b.id,
                    name = b.name,
                    bundleId = b.id,
                    slotId = slotId,
                    needed = CommunityCenterSlots.neededCount(b, remixedOnly),
                    itemPickCount = if (remixedOnly) b.itemPickCount else null,
                    items = keyed.rows.map { (item, entityId) ->
                        CcItem(
                                name = item.name,
                                quantity = item.quantity,
                                itemId = item.itemId ?: BundleItemNames.itemId(item.name, graph),
                                seasons = item.seasons,
                                guide = item.guide.filter { it.isNotEmpty() }.joinToString("\n"),
                                travelingMerchant = item.travelingMerchant,
                                alternativeGroup = item.alternativeGroup,
                                key = CcKey(domain, entityId),
                                isCompleted = entityId in done
                        )
                    }
            )
        }

        fun reward(room: String): String =
                (standard.firstOrNull { it.bundle.room == room }?.bundle ?: all.firstOrNull { it.room == room })
                        ?.roomReward.orEmpty()

        val slotTable = guideData.bundleSlots().rows
        if (!farm.context.remixedBundles || slotTable.isEmpty()) {
            return standard.groupBy { it.bundle.room }.map { (room, bundles) ->
                CcRoom(room, reward(room), bundles.map { bundle(it, null) })
            }
        }
        val standardById = standard.associateBy { it.bundle.id }
        val byId = all.associateBy { it.id }
        val resolver = CommunityCenterSlotResolver(slotTable)
        val placement = resolver.placement { choices[CommunityCenterSlots.slotKey(it)] }
        val roomNames = (standard.map { it.bundle.room } + resolver.roomsInOrder).distinct()
        return roomNames.mapNotNull { room ->
            val bundles = resolver.slotsIn(room).mapNotNull { slot ->
                val id = placement[slot.id] ?: return@mapNotNull null
                val keyed = standardById[id]
                        ?: byId[id]?.let { Keyed(it, it.items.zip(CommunityCenterSlots.recordKeys(it))) }
                        ?: return@mapNotNull null
                bundle(keyed, slot.id)
            }
            if (bundles.isEmpty()) null else CcRoom(room, reward(room), bundles)
        }
    }
}
