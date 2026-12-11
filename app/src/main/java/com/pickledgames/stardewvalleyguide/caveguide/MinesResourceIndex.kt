package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.monsters.MonsterDrop
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch

// ASV-566: iOS `MinesResourceIndex` (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesResourceIndex.swift`
// at `034ccf35`). Item ids stay `String` (no `GDItemID` on Android); `ClosedRange<Int>` is `IntRange`.

/**
 * Where in the Mines an item can be found: built once from the floor table ([MineFloor]) and the monster table
 * ([MonsterRow]).
 *
 * Pure: tables in, lookups out. Floors come from the floor table only; a monster's drop floors are the floors whose
 * monster list (normal, or dangerous when built with `dangerousMode`) names it, so the finder and the floor list never
 * disagree.
 *
 * [items] names the items for [searchItems] (the item graph's `allItems`); an item it lacks is still indexed under its
 * id.
 */
class MinesResourceIndex(
    floors: List<MineFloor>,
    monsters: List<MonsterRow>,
    items: List<ItemRow> = emptyList(),
    dangerousMode: Boolean = false,
) {
    /** iOS `Kind`; the declaration order is iOS's `allCases`, which breaks ties in [hits]. */
    enum class Kind(val raw: String) {
        ORE_NODE("oreNode"),
        GEM_NODE("gemNode"),
        GEODE("geode"),
        FORAGE("forage"),
        MONSTER_DROP("monsterDrop"),
        TREASURE("treasure"),
    }

    /** One way to get an item, over merged contiguous floor ranges (iOS `ResourceHit`). */
    data class ResourceHit(
        val kind: Kind,
        /** Ascending, non-overlapping, non-adjacent. */
        val floorRanges: List<IntRange>,
        /** Set for [Kind.MONSTER_DROP] only. */
        val monsterId: String?,
        /**
         * The monster's drop entry, with its chance and any condition: set for [Kind.MONSTER_DROP] only. A conditional
         * drop is still a hit; the finder labels it with `drop?.conditionNote`.
         */
        val drop: MonsterDrop?,
    ) {
        val lowestFloor: Int get() = floorRanges.firstOrNull()?.first ?: 0
    }

    /** A hit annotated against one farm's progress (iOS `Annotated`). */
    data class Annotated(
        val hit: ResourceHit,
        /** The player has already reached the hit's first floor (`lowestFloor <= deepestFloor`). */
        val reachableNow: Boolean,
        /**
         * The hit's first floor lies between the current elevator start (exclusive) and the next elevator stop
         * (inclusive): reachable on this elevator run.
         */
        val inCurrentWindow: Boolean,
        /** The elevator stop at or above the hit's first floor (0 = the entrance). */
        val nearestElevator: Int,
    )

    /** An item with at least one hit, for the finder's search box (iOS `Item`). */
    data class Item(val id: String, val name: String)

    private val hitsByItem: Map<String, List<ResourceHit>>
    private val searchable: List<Item>

    /** Elevator stops from the floor table, ascending, with 0 first. */
    val elevatorStops: List<Int>

    init {
        val floorsByKey = LinkedHashMap<HitKey, MutableSet<Int>>()
        val dropsByKey = HashMap<HitKey, MonsterDrop>()
        fun add(ids: List<String>, kind: Kind, floor: Int, monster: String? = null) {
            for (id in ids) floorsByKey.getOrPut(HitKey(id, kind, monster)) { mutableSetOf() }.add(floor)
        }
        val monstersById = LinkedHashMap<String, MonsterRow>().apply { for (m in monsters) putIfAbsent(m.id, m) }
        for (floor in floors) {
            add(floor.ores, Kind.ORE_NODE, floor.floor)
            add(floor.gems, Kind.GEM_NODE, floor.floor)
            add(floor.geodes, Kind.GEODE, floor.floor)
            add(floor.forage, Kind.FORAGE, floor.floor)
            floor.treasure?.let { add(listOf(it.itemId), Kind.TREASURE, floor.floor) }
            for (monsterId in if (dangerousMode) floor.dangerousMonsterIds else floor.monsterIds) {
                val monster = monstersById[monsterId] ?: continue
                add(monster.drops.map { it.itemId }, Kind.MONSTER_DROP, floor.floor, monster = monsterId)
                for (drop in monster.drops) {
                    dropsByKey.putIfAbsent(HitKey(drop.itemId, Kind.MONSTER_DROP, monsterId), drop)
                }
            }
        }

        val hits = LinkedHashMap<String, MutableList<ResourceHit>>()
        for ((key, floorSet) in floorsByKey) {
            val hit = ResourceHit(key.kind, merge(floorSet), key.monsterId, dropsByKey[key])
            hits.getOrPut(key.itemId) { mutableListOf() }.add(hit)
        }
        hitsByItem = hits.mapValues { (_, list) -> list.sortedWith(ORDERED) }

        val names = HashMap<String, String>().apply { for (item in items) putIfAbsent(item.id, item.name) }
        searchable = hits.keys.mapNotNull { id -> names[id]?.let { Item(id, it) } }
            .sortedWith(compareBy<Item>({ it.name }, { it.id }))
        elevatorStops = listOf(0) + floors.filter { it.isElevatorStop }.map { it.floor }.sorted()
    }

    /** Every hit for [itemId], by lowest floor, without progress. */
    fun hits(itemId: String): List<ResourceHit> = hitsByItem[itemId].orEmpty()

    /** Every hit for [itemId], by lowest floor, annotated for a player whose deepest floor is [deepestFloor]. */
    fun find(itemId: String, deepestFloor: Int): List<Annotated> {
        val deepest = MinesState.clamp(deepestFloor)
        val windowStart = elevatorStops.lastOrNull { it <= deepest } ?: 0
        val windowEnd = elevatorStops.firstOrNull { it > deepest } ?: MinesState.MAX_FLOOR
        return hits(itemId).map { hit ->
            val start = hit.lowestFloor
            Annotated(
                hit = hit,
                reachableNow = start <= deepest,
                inCurrentWindow = start > windowStart && start <= windowEnd,
                nearestElevator = elevatorStops.lastOrNull { it <= start } ?: 0,
            )
        }
    }

    /**
     * Items with at least one hit whose name contains [text] (case- and diacritic-insensitive, as
     * [StardewListSearch.matches]), by name. Empty or blank text returns every such item.
     */
    fun searchItems(text: String): List<Item> {
        val search = StardewListSearch(text)
        if (!search.isActive) return searchable
        return searchable.filter { search.matches(it.name) }
    }

    private data class HitKey(val itemId: String, val kind: Kind, val monsterId: String?)

    companion object {
        /** iOS `merge`: joins only contiguous floors into one range. */
        internal fun merge(floors: Set<Int>): List<IntRange> {
            val ranges = mutableListOf<IntRange>()
            for (floor in floors.sorted()) {
                val last = ranges.lastOrNull()
                if (last != null && last.last + 1 == floor) {
                    ranges[ranges.lastIndex] = last.first..floor
                } else {
                    ranges.add(floor..floor)
                }
            }
            return ranges
        }

        /** iOS `ordered`: lowest floor first; ties by kind order, then monster id, so the order is deterministic. */
        private val ORDERED: Comparator<ResourceHit> =
            compareBy<ResourceHit>({ it.lowestFloor }, { it.kind.ordinal }, { it.monsterId ?: "" })
    }
}
