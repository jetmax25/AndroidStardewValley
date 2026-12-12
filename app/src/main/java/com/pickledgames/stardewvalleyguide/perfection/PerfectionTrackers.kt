package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.buildings.BuildingsDomains
import com.pickledgames.stardewvalleyguide.buildings.BuildingsTables
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.FishRow
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// ASV-317: Perfection's own trackers and its doable-now rule, ports of iOS
// `Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionTrackers.swift` and the Great Friends and building
// counts of `PerfectionFeature.swift:131-134, 163-175, 181-182` at `034ccf35`. Counts are plain (completed, total)
// numbers here: `PerfectionCalculator` (ASV-318) turns them into `ProgressCount.counted`, which reads a total of 0 as
// "Unavailable".

/** Perfection's tracker domains (iOS `TrackerDomain.stardrop` / `.shipped`, `PerfectionTrackers.swift:11, 19`). */
object PerfectionTrackers {
    /**
     * The stardrops a farm has found: a completion flag per [StardropRow.id], the row's own slug (`mines-floor-100`).
     * Per-player (`ProgressScope.swift:64`). Raw value persisted in `tracker_progress.domain`: never change it.
     */
    const val STARDROP = "stardrop"

    /**
     * The shipping-collection slots a farm has shipped: a completion flag per [ShippingRow.id], the row's own slug
     * (`brown-egg`). Per-player (`ProgressScope.swift:61`). The save import (S6) will also write it. Raw value
     * persisted: never change it.
     */
    const val SHIPPED = "shipped"
}

/**
 * What the farm can do today (iOS `PerfectionDoableNow`, `PerfectionTrackers.swift:22-100`): the one doable-now rule for
 * the stardrop, shipping and fish rows. Every threshold is the row's data (the Fair's date from [festivals], Krobus's
 * donations from the row's [StardropRow.museumDonations]).
 *
 * - [spouseId]: the farm's spouse or roommate ([FriendshipProgress.spouseId]).
 * - [museumDonations]: museum donations on this farm (ASV-309's `PerfectionCounting.museumDonations`, passed in).
 */
data class PerfectionDoableNow(
    val context: FarmContext,
    val spouseId: String?,
    val museumDonations: Int,
    val festivals: List<FestivalRow>,
) {

    /**
     * - [StardropGate.NONE]: always.
     * - [StardropGate.FAIR_FALL_16]: from the row's festival's first day in year 1 on; never when the festival is
     *   missing from the table.
     * - [StardropGate.SPOUSE_OR_ROOMMATE]: once the farm has a spouse or roommate.
     * - [StardropGate.MUSEUM_DONATIONS_60]: once the donations reach the row's `museumDonations` (60, the Rusty Key).
     * - [StardropGate.GINGER_ISLAND]: once the farm has Ginger Island.
     */
    fun isDoable(stardrop: StardropRow): Boolean = when (stardrop.gate) {
        StardropGate.NONE -> true
        StardropGate.FAIR_FALL_16 -> {
            val festival = festivals.firstOrNull { it.id == stardrop.festivalId }
            val season = festival?.let { f -> Season.entries.firstOrNull { it.raw == f.season } }
            val day = festival?.days?.minOrNull()
            season != null && day != null && day in 1..FarmDate.DAYS_PER_SEASON &&
                FarmDate.of(context) >= FarmDate(day = day, season = season, year = 1)
        }
        StardropGate.SPOUSE_OR_ROOMMATE -> spouseId != null
        StardropGate.MUSEUM_DONATIONS_60 -> stardrop.museumDonations?.let { museumDonations >= it } ?: false
        StardropGate.GINGER_ISLAND -> context.gingerIslandUnlocked
    }

    /** Island-only rows need Ginger Island; a row with seasons needs the farm's season (no seasons: any day). */
    fun isDoable(row: ShippingRow): Boolean =
        (!row.islandOnly || context.gingerIslandUnlocked) &&
            (row.seasons.isEmpty() || context.clamped().season in row.seasons)

    /**
     * A fish is doable in its seasons; an island-only fish ([isIslandOnly]: Stingray, Blue Discus, Lionfish) also needs
     * Ginger Island (iOS gate N1, `PerfectionTrackers.swift:77-82`; ASV-353, for the next best step's fish candidate).
     */
    fun isDoable(fish: FishRow): Boolean {
        if (fish.seasons.none { it == context.season.raw }) return false
        return !isIslandOnly(fish) || context.gingerIslandUnlocked
    }

    /** Golden Walnuts are on Ginger Island. */
    val walnutsDoable: Boolean get() = context.gingerIslandUnlocked

    companion object {
        /** Ginger Island's fishing spots, as `Fish.json`'s `locations` name them (iOS `islandFishLocations`). */
        val ISLAND_FISH_LOCATIONS: List<String> = listOf("Ginger Island", "Pirate Cove")

        /**
         * Island-only fish whose `locations` also list a mainland spot (`Fish.json` gives Lionfish "Ocean" beside "Ginger
         * Island Ocean"; the game has it on the island only). iOS `islandOnlyFishDespiteLocations`: remove once the
         * data is corrected.
         */
        val ISLAND_ONLY_FISH_DESPITE_LOCATIONS: Set<String> = setOf("Lionfish")

        /**
         * Every location on Ginger Island (a location starting with one of [ISLAND_FISH_LOCATIONS]), or one of
         * [ISLAND_ONLY_FISH_DESPITE_LOCATIONS] (iOS `isIslandOnly`, `PerfectionTrackers.swift:84-89`).
         */
        fun isIslandOnly(fish: FishRow): Boolean {
            if (fish.name in ISLAND_ONLY_FISH_DESPITE_LOCATIONS) return true
            return fish.locations.isNotEmpty() &&
                fish.locations.all { location -> ISLAND_FISH_LOCATIONS.any { location.startsWith(it) } }
        }
    }
}

/** One stardrop's state (iOS `StardropProgress.isManual` / `isComputed` / `isDone`). */
data class StardropStatus(
    /** Ticked by the user (domain [PerfectionTrackers.STARDROP]). */
    val handTicked: Boolean,
    /** Proven by the farm's other progress; writes nothing. */
    val computed: Boolean,
) {
    val done: Boolean get() = handTicked || computed
}

/**
 * The farm's stardrops (iOS `StardropProgress`, `PerfectionTrackers.swift:102-153`) for farm [farmId] as [playerId]
 * sees it: the hand-ticked flag, what the farm's progress already proves, and done = either. The museum and fish
 * counts are ASV-309's, passed in as plain values.
 */
class StardropProgress(
    private val store: FarmStore,
    private val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
) {
    /** The ids the user ticked. */
    fun handTickedIds(): Flow<Set<String>> = store.completedIds(farmId, PerfectionTrackers.STARDROP, playerId)

    /** Every row's status, by id. */
    fun statuses(
        rows: List<StardropRow>, museumDonated: Int, museumTotal: Int, allFishCaught: Boolean,
    ): Flow<Map<String, StardropStatus>> = handTickedIds().map { ticked ->
        rows.associate { it.id to status(it, ticked, museumDonated, museumTotal, allFishCaught) }
    }.distinctUntilChanged()

    /** How many of [rows] are done (iOS `count(of:)`'s completed; its total is `rows.size`). */
    fun doneCount(rows: List<StardropRow>, museumDonated: Int, museumTotal: Int, allFishCaught: Boolean): Flow<Int> =
        statuses(rows, museumDonated, museumTotal, allFishCaught).map { all -> all.values.count { it.done } }
            .distinctUntilChanged()

    /** The row's box: a check-off. */
    suspend fun toggle(id: String) = store.toggleCompleted(farmId, PerfectionTrackers.STARDROP, id, playerId)

    companion object {
        /** The Master Angler row's `achievementId` (iOS `isComputed`, `PerfectionTrackers.swift:134`). */
        const val MASTER_ANGLER_ACHIEVEMENT_ID = "master-angler"

        /**
         * Proven by the farm's other progress (iOS `isComputed`):
         * - a row with `museumDonations` and no Krobus gate (the museum collection) once the donations reach both that
         *   number and the whole collection ([museumTotal] > 0);
         * - the Master Angler row once every counted fish is caught.
         * Krobus (gate [StardropGate.MUSEUM_DONATIONS_60]) is never computed: its 60 is a gate.
         */
        fun isComputed(row: StardropRow, museumDonated: Int, museumTotal: Int, allFishCaught: Boolean): Boolean {
            val needed = row.museumDonations
            if (row.gate != StardropGate.MUSEUM_DONATIONS_60 && needed != null) {
                return museumTotal > 0 && museumDonated >= maxOf(needed, museumTotal)
            }
            return row.achievementId == MASTER_ANGLER_ACHIEVEMENT_ID && allFishCaught
        }

        fun status(
            row: StardropRow, handTicked: Set<String>, museumDonated: Int, museumTotal: Int, allFishCaught: Boolean,
        ): StardropStatus = StardropStatus(row.id in handTicked, isComputed(row, museumDonated, museumTotal, allFishCaught))
    }
}

/** The farm's shipping collection (iOS `ShippedProgress`, `PerfectionTrackers.swift:155-178`), domain `shipped`. */
class ShippedProgress(
    private val store: FarmStore,
    private val farmId: Long,
    private val playerId: String = ProgressScope.HOST,
) {
    fun shippedIds(): Flow<Set<String>> = store.completedIds(farmId, PerfectionTrackers.SHIPPED, playerId)

    fun isShipped(id: String): Flow<Boolean> = shippedIds().map { id in it }.distinctUntilChanged()

    /** Shipped ∩ [rows] (a stored id no row has is not counted); the total is `rows.size`. */
    fun shippedCount(rows: List<ShippingRow>): Flow<Int> =
        shippedIds().map { shipped -> rows.count { it.id in shipped } }.distinctUntilChanged()

    /** The row's box: a check-off. */
    suspend fun toggle(id: String) = store.toggleCompleted(farmId, PerfectionTrackers.SHIPPED, id, playerId)
}

/**
 * Great Friends (iOS `greatFriendsCount`, `PerfectionFeature.swift:163-169`) on farm [farmId] as [playerId] sees it: the
 * villagers of [rows] whose stored hearts reach the row's hearts; nothing stored counts as 0. The total is `rows.size`.
 *
 * The hearts are read once for the whole table (ASV-318, review of #160): one query of the
 * [TrackerDomains.FRIENDSHIP_HEARTS] domain and one of the spouse slot, clamped as [FriendshipProgress.storedHearts]
 * clamps them (0…14 for the spouse or roommate, 0…10 for anyone else), never one live query per villager.
 */
fun greatFriendsCount(
    store: FarmStore,
    farmId: Long,
    rows: List<PerfectionFriendshipRow>,
    playerId: String = ProgressScope.HOST,
): Flow<Int> {
    if (rows.isEmpty()) return flowOf(0)
    return combine(
        store.progress(farmId, TrackerDomains.FRIENDSHIP_HEARTS, playerId),
        FriendshipProgress.readOnly(store, farmId, playerId).spouseId(),
    ) { hearts, spouse ->
        rows.count { row ->
            val cap = if (row.villagerId == spouse) FriendshipProgress.MAX_PARTNER_HEARTS else FriendshipProgress.MAX_HEARTS
            (hearts[row.villagerId]?.intValue?.coerceIn(0, cap) ?: 0) >= row.hearts
        }
    }.distinctUntilChanged()
}

/**
 * Obelisks and the Gold Clock count `Buildings` ids (iOS `PerfectionProviders`, `PerfectionFeature.swift:131-134,
 * 171-175, 181-182`) by Buildings' `building` flag ([BuildingsDomains.BUILDING], ASV-469; ASV-473). Golden Walnuts
 * are not counted here: [PerfectionCalculator] counts them over the `walnuts` flags (ASV-589).
 */
object PerfectionBuildings {
    /** The four obelisks' Buildings ids. */
    val OBELISK_IDS = listOf("earthObelisk", "waterObelisk", "desertObelisk", "islandObelisk")

    /** The Gold Clock's Buildings id. */
    const val GOLD_CLOCK_ID = "goldClock"

    /**
     * The building ids whose own box is ticked on farm [farmId]: the **raw** `building` completion flags, re-emitted on
     * every write to the domain. `building` is shared ([ProgressScope]), so these are the host's rows whoever is
     * viewing. No tier logic (sprint 6b README decision 9): a later tier never ticks an earlier one here, as iOS
     * `tracker.isCompleted(.building, id:)` (`PerfectionCounts.swift:49-52`).
     */
    fun tickedIds(store: FarmStore, farmId: Long): Flow<Set<String>> =
        store.completedIds(farmId, BuildingsDomains.BUILDING).distinctUntilChanged()

    /**
     * iOS `AppShellPerfectionCounts.isBuilt` (`PerfectionCounts.swift:49-52`): null for an id the Buildings table
     * ([tableIds], the ids of [BuildingsTables.buildings]) lacks, else whether its own `building` flag is set
     * ([tickedIds]).
     */
    fun isBuilt(tableIds: Set<String>, tickedIds: Set<String>): (String) -> Boolean? =
        { id -> if (id in tableIds) id in tickedIds else null }

    /**
     * (built, present) over [ids] (iOS `buildingCount`): [isBuilt] answers null for an id the Buildings table lacks,
     * and such an id is left out of both numbers.
     */
    fun count(ids: List<String>, isBuilt: (String) -> Boolean?): Pair<Int, Int> {
        val present = ids.mapNotNull(isBuilt)
        return present.count { it } to present.size
    }
}
