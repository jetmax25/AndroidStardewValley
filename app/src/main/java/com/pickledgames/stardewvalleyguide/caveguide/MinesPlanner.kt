package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.FarmContext

/**
 * What the player can do next in the Mines, from ASV-560's tables and one farm's progress (iOS `MinesPlanner`,
 * `Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesPlanner.swift` at `034ccf35`).
 *
 * Pure and deterministic: tables and state in, answers out. No storage, no loader.
 */
class MinesPlanner(
    floors: List<MineFloor>,
    private val guildShop: List<GuildShopUnlock>,
    private val rules: MinesRules?,
    val state: MinesState,
) {
    /** One floor of the upcoming window, with the monster list Dangerous mode selects (iOS `UpcomingFloor`). */
    data class UpcomingFloor(
        val floor: Int,
        val band: MineBand,
        val subTheme: String?,
        val isElevatorStop: Boolean,
        val ores: List<String>,
        val gems: List<String>,
        val geodes: List<String>,
        /** Monster ids: the floor's dangerous list when Dangerous mode is on, else its normal list. */
        val monsterIds: List<String>,
        val possibleSpecialFloors: List<MineSpecialFloor>,
        /** The floor's chest; null when it has none or it is already collected. */
        val treasure: MineTreasure?,
    )

    /** The upcoming window crosses from one band into another at [floor] (iOS `BandChange`). */
    data class BandChange(val floor: Int, val from: MineBand, val to: MineBand)

    /** One Guild category's best buy now and its next unlock (iOS `GearRecommendation`). */
    data class GearRecommendation(
        val category: GuildShopCategory,
        /** Best item with `unlockFloor <= deepestFloor`: highest unlock floor, then higher price. */
        val current: GuildShopUnlock?,
        /** The item that unlocks next (lowest `unlockFloor > deepestFloor`, then higher price). */
        val next: GuildShopUnlock?,
    )

    /** A treasure chest on a floor the player has already reached (iOS `ReachedTreasure`). */
    data class ReachedTreasure(val floor: Int, val treasure: MineTreasure, val collected: Boolean)

    /** iOS `Gear`. */
    data class Gear(
        /** One entry per [GEAR_CATEGORIES], in that order. */
        val guild: List<GearRecommendation>,
        /** Chests on floors `<= deepestFloor`, by floor. */
        val treasures: List<ReachedTreasure>,
    )

    /** iOS `Dictionary(…, uniquingKeysWith: { first, _ in first })`: the first row of a floor number wins. */
    private val floorsByNumber: Map<Int, MineFloor> = LinkedHashMap<Int, MineFloor>().apply {
        floors.forEach { putIfAbsent(it.floor, it) }
    }

    /** Elevator stops from the floor table, ascending, with 0 (the entrance) first. */
    val elevatorStops: List<Int> = listOf(0) + floors.filter { it.isElevatorStop }.map { it.floor }.sorted()

    // Elevator

    /** The deepest elevator stop at or above the deepest floor reached, i.e. `<= deepestFloor` (0 = the entrance). */
    val elevatorStart: Int
        get() = elevatorStops.lastOrNull { it <= state.deepestFloor } ?: 0

    /** The first elevator stop deeper than the deepest floor reached (`> deepestFloor`); null at the bottom. */
    val nextElevator: Int?
        get() = elevatorStops.firstOrNull { it > state.deepestFloor }

    /** Floors left to reach [nextElevator]; 0 at the bottom. */
    val floorsToNextElevator: Int
        get() = nextElevator?.let { it - state.deepestFloor } ?: 0

    // Upcoming floors

    /** The [count] floors after [elevatorStart] (where the elevator drops the player), bottom-capped. */
    fun upcomingFloors(count: Int = 5): List<UpcomingFloor> {
        if (count <= 0) return emptyList()
        val start = elevatorStart + 1
        val end = minOf(elevatorStart + count, MinesState.MAX_FLOOR)
        if (start > end) return emptyList()
        return (start..end).mapNotNull { number -> floorsByNumber[number]?.let(::upcoming) }
    }

    /**
     * The first band change inside the upcoming window, compared with the floor the player starts from
     * ([elevatorStart], or the window's first floor from the entrance); null when there is none.
     */
    fun bandChangeAhead(count: Int = 5): BandChange? {
        val window = upcomingFloors(count)
        var previous = floorsByNumber[elevatorStart]?.band ?: window.firstOrNull()?.band ?: return null
        for (floor in window) {
            if (floor.band != previous) return BandChange(floor.floor, from = previous, to = floor.band)
            previous = floor.band
        }
        return null
    }

    /**
     * Any floor of the table, as the upcoming window draws it (the floor browser, ASV-565); null for a floor the table
     * lacks. iOS `detail(ofFloor:)`, internal there too.
     */
    internal fun detail(ofFloor: Int): UpcomingFloor? = floorsByNumber[ofFloor]?.let(::upcoming)

    private fun upcoming(floor: MineFloor): UpcomingFloor {
        val treasure = if (floor.floor in state.treasureCollected) null else floor.treasure
        return UpcomingFloor(
            floor = floor.floor,
            band = floor.band,
            subTheme = floor.subTheme,
            isElevatorStop = floor.isElevatorStop,
            ores = floor.ores,
            gems = floor.gems,
            geodes = floor.geodes,
            monsterIds = if (state.dangerousMode) floor.dangerousMonsterIds else floor.monsterIds,
            possibleSpecialFloors = floor.possibleSpecialFloors,
            treasure = treasure,
        )
    }

    // Gear

    /**
     * What the Guild sells now per category, what unlocks next, and the chests already reached. Facts from the tables
     * only: no invented stats.
     */
    val recommendedGear: Gear
        get() {
            val deepest = state.deepestFloor
            val guild = GEAR_CATEGORIES.map { category ->
                val items = guildShop.filter { it.category == category }
                val current = items.filter { it.unlockFloor <= deepest }.maxWithOrNull(BEST)
                val next = items.filter { it.unlockFloor > deepest }.minWithOrNull(SOONEST)
                GearRecommendation(category, current, next)
            }
            val treasures = floorsByNumber.values
                .filter { it.floor <= deepest }
                .mapNotNull { floor ->
                    floor.treasure?.let { ReachedTreasure(floor.floor, it, floor.floor in state.treasureCollected) }
                }
                .sortedBy { it.floor }
            return Gear(guild, treasures)
        }

    // Opening

    /**
     * False before the rules' open date; true on and after it. True when the rules failed to load (null), so a content
     * error never hides the Mines. Seasons compare in `farm.Season` declaration order (iOS `GDSeason.allCases`).
     */
    fun isOpen(on: FarmContext): Boolean {
        val open = rules?.openDate ?: return true
        val today = Triple(on.year, on.season.ordinal, on.day)
        val opening = Triple(open.year, open.season.ordinal, open.day)
        return DATE_ORDER.compare(today, opening) >= 0
    }

    companion object {
        /** The Guild categories [recommendedGear] covers, in order (iOS `gearCategories`). */
        val GEAR_CATEGORIES: List<GuildShopCategory> =
            listOf(GuildShopCategory.WEAPON, GuildShopCategory.BOOTS, GuildShopCategory.RING)

        /** iOS `isWorse` as an ascending order: higher unlock floor, then higher price, then the earlier id is best. */
        private val BEST: Comparator<GuildShopUnlock> =
            compareBy<GuildShopUnlock>({ it.unlockFloor }, { it.price }).thenByDescending { it.id }

        /** iOS `isSooner`: lower unlock floor first, then higher price, then the earlier id. */
        private val SOONEST: Comparator<GuildShopUnlock> =
            compareBy<GuildShopUnlock> { it.unlockFloor }.thenByDescending { it.price }.thenBy { it.id }

        /** iOS's tuple `>=`: year, then season, then day. */
        private val DATE_ORDER: Comparator<Triple<Int, Int, Int>> =
            compareBy({ it.first }, { it.second }, { it.third })
    }
}
