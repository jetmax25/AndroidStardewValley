package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.buildings.BuildingsTables
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.island.IslandCounter
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.island.IslandWalnut
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.monsters.EradicationGoalRow
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import com.pickledgames.stardewvalleyguide.secretnotes.LostBooks
import com.pickledgames.stardewvalleyguide.skills.SkillRow
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.skills.SkillsTables
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

// ASV-318: the Perfection calculator, a port of iOS `PerfectionCategory`, `PerfectionCategoryProgress`,
// `ChecklistGoalProgress`, `PerfectionSummary` and `PerfectionProgressCalculator`
// (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:18-124, 186-246`), the production
// providers (`PerfectionFeature.swift:131-134, 163-196`) and the host's counts
// (`Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:20-57`), at `034ccf35`.

/**
 * The kinds the game's `percentGameComplete` scores all-or-nothing (iOS `PerfectionCategory.allOrNothingKinds`, G7):
 * the full weight once every unit is done, nothing before. Obelisks score per obelisk, every other kind per unit.
 */
val ALL_OR_NOTHING_KINDS: Set<PerfectionCategoryKind> = setOf(
    PerfectionCategoryKind.STARDROPS, PerfectionCategoryKind.MONSTER_SLAYER, PerfectionCategoryKind.GOLDEN_CLOCK,
)

/** One category with this farm's count (iOS `PerfectionCategoryProgress`). */
data class PerfectionCategoryProgress(
    val category: PerfectionCategoryRow,
    /** null when the category has no count ("Unavailable"); left out of the overall percent. */
    val count: ProgressCount?,
) {
    val isTracked: Boolean get() = count != null

    val isAllOrNothing: Boolean get() = category.kind in ALL_OR_NOTHING_KINDS

    /**
     * The share of the category's weight [count] earns in the game's score (iOS `scoredFraction`): n / total per unit,
     * or 1 / 0 for an all-or-nothing kind; 0 with no count.
     */
    val scoredFraction: Double
        get() = count?.let { if (isAllOrNothing) (if (it.isComplete) 1.0 else 0.0) else it.fraction } ?: 0.0

    /** "3 / 7 · 42%", or "Unavailable" (iOS `PerfectionViewController.swift:126-130`). */
    val valueText: String get() = PerfectionText.count(count)

    /** "10% of Perfection" (iOS `PerfectionViewController.swift:260`). */
    val weightCaption: String get() = PerfectionText.weight(category.weight)
}

/** A checklist the app tracks that is not a Perfection category (iOS `ChecklistGoalProgress`). */
data class ChecklistGoalProgress(val title: String, val count: ProgressCount) {
    val valueText: String get() = PerfectionText.count(count)
}

/** The Perfection screen's figures (iOS `PerfectionSummary`). */
data class PerfectionSummary(
    /** By `inGameOrder`. */
    val categories: List<PerfectionCategoryProgress>,
    /** Community Center Bundles, Museum Donations, Lost Books. */
    val otherGoals: List<ChecklistGoalProgress>,
) {
    val trackedCategories: List<PerfectionCategoryProgress> get() = categories.filter { it.isTracked }

    /** The row for [kind], or null when the categories table has none. */
    fun progress(kind: PerfectionCategoryKind): PerfectionCategoryProgress? = categories.firstOrNull { it.category.kind == kind }

    /** The other checklist titled [title]. */
    fun goal(title: String): ChecklistGoalProgress? = otherGoals.firstOrNull { it.title == title }

    /** Sum of the weights of the categories with a count (100 when every category has one). */
    val trackedWeight: Int get() = trackedCategories.sumOf { it.category.weight }

    /**
     * Weighted average over the categories with a count, with the game's scoring ([PerfectionCategoryProgress.scoredFraction]);
     * null when nothing is tracked, so no made-up 0 % is ever shown.
     */
    val overallTrackedFraction: Double?
        get() {
            val weight = trackedWeight
            if (weight <= 0) return null
            return trackedCategories.sumOf { it.category.weight * it.scoredFraction } / weight
        }

    /** [overallTrackedFraction] rounded down with the epsilon ([ProgressCount.wholePercent]). */
    val overallTrackedWholePercent: Int? get() = overallTrackedFraction?.let(ProgressCount::wholePercent)

    /**
     * "N of M categories tracked in this app": [trackedCategories] (those with a count) of all [categories], counted,
     * never a fixed number (iOS counts it, `PerfectionViewController.swift:424`).
     */
    val trackedCaption: String get() = PerfectionText.tracked(trackedCategories.size, categories.size)

    companion object {
        /**
         * iOS `PerfectionProgressCalculator.summary()`: [categories] in `inGameOrder`, each with its count from
         * [counts] re-read through [ProgressCount.counted] (a total of 0 is "Unavailable", never 0 %, G3); a kind
         * missing from [counts] is "Unavailable" too.
         */
        fun of(
            categories: List<PerfectionCategoryRow>,
            counts: Map<PerfectionCategoryKind, ProgressCount?>,
            otherGoals: List<ChecklistGoalProgress>,
        ): PerfectionSummary = PerfectionSummary(
            categories = categories.sortedBy { it.inGameOrder }.map { row ->
                PerfectionCategoryProgress(row, counts[row.kind]?.let { ProgressCount.counted(it.completed, it.total) })
            },
            otherGoals = otherGoals,
        )
    }
}

/** The Perfection screen's app-written words, English (iOS `Localizable.xcstrings` of PerfectionFeature). */
object PerfectionText {
    val UNAVAILABLE: String get() = tr("Unavailable")
    val COMMUNITY_CENTER_BUNDLES: String = L("Community Center Bundles")
    val MUSEUM_DONATIONS: String = L("Museum Donations")
    val LOST_BOOKS: String = L("Lost Books")

    /** "3 / 7 · 42%", or [UNAVAILABLE] for no count. */
    fun count(count: ProgressCount?): String =
        count?.let { "${it.completed} / ${it.total} · ${it.wholePercent}%" } ?: UNAVAILABLE

    fun weight(weight: Int): String = tr("%@%% of Perfection", weight)

    fun tracked(tracked: Int, categories: Int): String = tr("%@ of %@ categories tracked in this app", tracked, categories)
}

/** The tables the calculator counts over, read once (iOS `PerfectionFeatureDependencies` and the host's tables). */
data class PerfectionData(
    val categories: List<PerfectionCategoryRow>,
    val stardrops: List<StardropRow>,
    val shipping: List<ShippingRow>,
    val friendship: List<PerfectionFriendshipRow>,
    /** Monster Slayer Hero's goals. */
    val eradicationGoals: List<EradicationGoalRow>,
    /** The skills the farmer level sums. */
    val skills: List<SkillRow>,
    /** The ids the Buildings table holds ([BuildingsTables.buildings]): Obelisks and the Gold Clock count theirs present. */
    val buildingIds: Set<String>,
    /**
     * Ginger Island's walnut sources ([IslandTables.walnuts], ASV-580) in the tracker's order: Golden Walnuts are the
     * found of their total. Required, no default: a default of none would read "Unavailable" with no compile error
     * (ASV-473's reasoning).
     */
    val walnuts: List<IslandWalnut>,
) {
    companion object {
        /** The bundled tables. Throws when one fails to load. */
        suspend fun load(guideData: GuideData): PerfectionData {
            val perfection = PerfectionTables(guideData)
            return PerfectionData(
                categories = perfection.categories(),
                stardrops = perfection.stardrops(),
                shipping = perfection.shippingCollection(),
                friendship = perfection.friendship(),
                eradicationGoals = MonstersTables(guideData).eradicationGoals(),
                skills = SkillsTables(guideData).skills(),
                buildingIds = BuildingsTables.of(guideData).buildings.mapTo(LinkedHashSet()) { it.id },
                walnuts = IslandTables.of(guideData).walnuts,
            )
        }
    }
}

/**
 * The Perfection summary of a farm as [playerId] sees it (iOS `PerfectionProgressCalculator` with the production
 * providers). Reads only. Every count re-emits on a write to its domain.
 *
 * One count per category kind, each through [ProgressCount.counted]:
 * - Produce & Forage Shipped: [ShippedProgress] over [PerfectionData.shipping] (ASV-317).
 * - Obelisks, Golden Clock: [PerfectionBuildings.count] over the farm's raw `building` flags
 *   ([PerfectionBuildings.tickedIds], ASV-473): built of the ids [PerfectionData.buildingIds] holds, no tier logic. The
 *   domain is shared, so every player reads the host's rows.
 * - Golden Walnuts: the [IslandCounter] found of its total over the farm's `walnuts` completed ids ([walnutIds]; the
 *   domain is shared, so the host's rows whoever is viewing, counted once on a co-op farm), null for an empty table
 *   (iOS `PerfectionCounts.goldenWalnuts`, `PerfectionCounts.swift:44-47`; ASV-589).
 * - Monster Slayer Hero: the goals whose kills ([EradicationProgress.kills]) reach their `killTarget`; a claimed
 *   reward plays no part (iOS `PerfectionCounts.swift:34-38`).
 * - Great Friends: [greatFriendsCount] (ASV-317).
 * - Farmer Level: [SkillsProgress.farmerLevel] over the stored levels, of every skill at its maximum (25).
 * - Stardrops: [StardropProgress.status] done = hand-ticked or computed from the museum and fish counts (ASV-317).
 * - Cooking, crafting, fish: [PerfectionCounting] (ASV-309).
 *
 * Other checklists (iOS `otherGoals()`): Community Center Bundles over the **standard** bundle set on every farm,
 * a remixed one included ([CommunityCenterRooms.rooms] read as a standard farm; [standardBundles]), Museum Donations
 * ([PerfectionCounting.museumDonations]) and Lost Books ([LostBooks]).
 *
 * Co-op (ASV-414): on a farm with two or more players every category is the highest count any one player reached
 * ([CoopPerfection]), whoever [playerId] is; [playerId] still decides [stardropStatuses] (the Stardrops list).
 */
class PerfectionCalculator(
    private val store: FarmStore,
    private val guideData: GuideData,
    val data: PerfectionData,
    private val playerId: String = ProgressScope.HOST,
    /**
     * Farm id → its co-op players, host first ([CoopPlayers.players]; ASV-405). The default reads the same roster rows
     * through [CoopRoster.players], so a roster change made anywhere re-emits it.
     */
    private val roster: (Long) -> Flow<List<PlayerRecord>> = { farmId ->
        store.progress(farmId, CoopRoster.DOMAIN).map { CoopRoster.players(farmId, it) }
    },
) {
    private val counting = PerfectionCounting(store, guideData, playerId)
    private val communityCenter = CommunityCenterRooms(store, guideData)
    private val museum = MuseumModel(store, guideData)

    /** [farm]'s summary with its co-op players read from [roster]. */
    fun summary(farm: StoredFarm): Flow<PerfectionSummary> = summary(farm, roster(farm.id))

    /**
     * [farm]'s summary, re-emitted when any domain it reads or the roster's player ids ([players]) change (LANES rule
     * 3: a rename re-reads nothing). One player: the single-player summary as [playerId] sees it, as before. Two or
     * more (at most `CoopRoster.ROW_LIMIT + 1`): each category is [CoopPerfection.highest] over every player's count
     * (iOS `scoredCounts`, ASV-414), each player read by one [FarmStore.progressByDomain] query; the other checklists
     * are shared, so they read the same for every player. The Community Center row counts the standard set whatever
     * [farm]'s Remixed Bundles setting ([standardBundles]), on both paths.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun summary(farm: StoredFarm, players: Flow<List<PlayerRecord>>): Flow<PerfectionSummary> =
        players.map { roster -> roster.take(CoopRoster.ROW_LIMIT + 1).map { PlayerRecord.progressPlayerId(it.id, farm.id) } }
            .distinctUntilChanged()
            .flatMapLatest { ids -> if (ids.size >= 2) coopSummary(farm, ids) else singlePlayerSummary(farm) }
            .distinctUntilChanged()

    /** The farm as [playerId] sees it (the summary before co-op). */
    private fun singlePlayerSummary(farm: StoredFarm): Flow<PerfectionSummary> = combine(
        fishMuseumStardrops(farm.id),
        perUnitCounts(farm.id),
        hostCounts(farm.id),
        standardBundles(farm),
        LostBooks.observe(museum, farm),
    ) { fishMuseum, perUnit, host, bundles, lostBooks ->
        val counts = buildMap {
            put(PerfectionCategoryKind.FISH_CAUGHT, fishMuseum.fish)
            put(PerfectionCategoryKind.STARDROPS, fishMuseum.stardrops)
            putAll(perUnit)
            putAll(host)
        }
        PerfectionSummary.of(data.categories, counts, otherGoals(bundles, fishMuseum.museum, lostBooks))
    }

    /** Every player of [playerIds] (progress ids, the host first) scored per category at the highest one reached. */
    private fun coopSummary(farm: StoredFarm, playerIds: List<String>): Flow<PerfectionSummary> = flow {
        val tables = PerfectionCounting.Tables.load(guideData)
        val each = playerIds.map { id ->
            store.progressByDomain(farm.id, CoopPerfection.DOMAINS, id)
                .map { byDomain -> CoopPerfection.playerCounts(data, tables, byDomain) }
                .distinctUntilChanged()
        }
        emitAll(
            combine(
                combine(each) { it.toList() },
                standardBundles(farm),
                counting.museumDonations(farm.id),
                LostBooks.observe(museum, farm),
                sharedCounts(farm.id),
            ) { players, bundles, donations, lostBooks, shared ->
                // Shared categories read the same for every player, so they are counted once, outside `highest`.
                val counts = PerfectionCategoryKind.entries.associateWith { kind ->
                    CoopPerfection.highest(players.map { it[kind] }, kind)
                } + shared
                PerfectionSummary.of(data.categories, counts, otherGoals(bundles, donations, lostBooks))
            },
        )
    }

    /**
     * The categories every player shares, read from the host's rows: Obelisks and the Gold Clock from the farm's
     * `building` flags (ASV-473), re-emitted when a box on Buildings is ticked, and Golden Walnuts from its `walnuts`
     * flags ([walnutCount], ASV-589), re-emitted when a walnut is ticked. Both domains are shared ([ProgressScope]).
     */
    private fun sharedCounts(farmId: Long): Flow<Map<PerfectionCategoryKind, ProgressCount?>> = combine(
        PerfectionBuildings.tickedIds(store, farmId),
        walnutIds(farmId),
    ) { ticked, walnuts ->
        val isBuilt = PerfectionBuildings.isBuilt(data.buildingIds, ticked)
        mapOf(
            PerfectionCategoryKind.OBELISKS to buildingCount(PerfectionBuildings.OBELISK_IDS, isBuilt),
            PerfectionCategoryKind.GOLDEN_CLOCK to buildingCount(listOf(PerfectionBuildings.GOLD_CLOCK_ID), isBuilt),
            PerfectionCategoryKind.GOLDEN_WALNUTS to walnutCount(walnuts),
        )
    }.distinctUntilChanged()

    /**
     * The walnut source ids found on farm [farmId]: the raw `walnuts` completion flags, re-emitted only when a walnut
     * flag changes (a write to another island domain re-emits nothing). Shared, so the host's rows (ASV-589).
     */
    private fun walnutIds(farmId: Long): Flow<Set<String>> =
        store.completedIds(farmId, IslandDomains.WALNUTS).distinctUntilChanged()

    /**
     * Golden Walnuts (iOS `goldenWalnuts()`): [IslandCounter.found] of [IslandCounter.total] over [foundIds], through
     * [ProgressCount.counted] (null for an empty table). iOS passes the Parrot unlocks too, but `found` and `total`
     * read only the walnuts, so none are passed here.
     */
    private fun walnutCount(foundIds: Set<String>): ProgressCount? =
        IslandCounter.of(data.walnuts, emptyList(), foundIds, emptySet()).let { ProgressCount.counted(it.found, it.total) }

    /** Community Center Bundles, Museum Donations, Lost Books (iOS `otherGoals()`): shared on a co-op farm. */
    private fun otherGoals(bundles: List<CcBundle>, museum: ProgressCount?, lostBooks: LostBooks): List<ChecklistGoalProgress> =
        listOf(
            ChecklistGoalProgress(
                PerfectionText.COMMUNITY_CENTER_BUNDLES, ProgressCount(bundles.count { it.isCompleted }, bundles.size),
            ),
            ChecklistGoalProgress(PerfectionText.MUSEUM_DONATIONS, museum ?: ProgressCount(0, 0)),
            ChecklistGoalProgress(PerfectionText.LOST_BOOKS, ProgressCount(lostBooks.found, lostBooks.total)),
        )

    /**
     * The 31 standard bundles of [farm] with its check-offs, on a remixed farm too (BACKLOG 11.0.1: The Developer chose
     * "Match iOS", 2026-12-03; ASV-448). iOS's row reads `communityCenterService.rooms().flatMap(\.bundles)`
     * (`PerfectionProgress.swift:231-240`), and `SDCommunityCenterService.rooms()` (`SDCommunityCenterService.swift:24-28`)
     * lists the farm's seeded rooms, which hold the standard bundles only (`ContentFarmSeeder.swift:47-55`,
     * `bundles().filter(\.isStandard)`), at `034ccf35`. A standard bundle's rows are `ccStandard` on
     * either set, so a standard bundle ticked while the farm shows the Remixed set counts; a remixed-only bundle does not.
     */
    private fun standardBundles(farm: StoredFarm): Flow<List<CcBundle>> =
        communityCenter.rooms(farm.copy(context = farm.context.copy(remixedBundles = false)))
            .map { rooms -> rooms.flatMap { it.bundles } }.distinctUntilChanged()

    /** Every stardrop's status on farm [farmId] (ASV-317's rule over ASV-309's museum and fish counts), by id. */
    fun stardropStatuses(farmId: Long): Flow<Map<String, StardropStatus>> = combine(
        StardropProgress(store, farmId, playerId).handTickedIds(),
        counting.museumDonations(farmId),
        counting.fishCaught(farmId),
    ) { ticked, museum, fish -> statuses(ticked, museum, fish) }.distinctUntilChanged()

    private class FishMuseumStardrops(val fish: ProgressCount?, val museum: ProgressCount?, val stardrops: ProgressCount?)

    /** Fish and museum are read once and shared with the stardrops they prove (museum collection, Master Angler). */
    private fun fishMuseumStardrops(farmId: Long): Flow<FishMuseumStardrops> = combine(
        counting.fishCaught(farmId),
        counting.museumDonations(farmId),
        StardropProgress(store, farmId, playerId).handTickedIds(),
    ) { fish, museum, ticked ->
        val done = statuses(ticked, museum, fish).values.count { it.done }
        FishMuseumStardrops(fish, museum, ProgressCount.counted(done, data.stardrops.size))
    }

    private fun statuses(ticked: Set<String>, museum: ProgressCount?, fish: ProgressCount?): Map<String, StardropStatus> =
        stardropStatuses(data.stardrops, ticked, museum, fish?.isComplete == true)

    /** Shipping, Great Friends, cooking and crafting. */
    private fun perUnitCounts(farmId: Long): Flow<Map<PerfectionCategoryKind, ProgressCount?>> = combine(
        ShippedProgress(store, farmId, playerId).shippedCount(data.shipping),
        greatFriendsCount(store, farmId, data.friendship, playerId),
        counting.dishesCooked(farmId),
        counting.craftedRecipes(farmId),
    ) { shipped, friends, dishes, crafted ->
        mapOf(
            PerfectionCategoryKind.PRODUCE_SHIPPED to ProgressCount.counted(shipped, data.shipping.size),
            PerfectionCategoryKind.GREAT_FRIENDS to ProgressCount.counted(friends, data.friendship.size),
            PerfectionCategoryKind.COOKING_RECIPES to dishes,
            PerfectionCategoryKind.CRAFTING_RECIPES to crafted,
        )
    }

    /**
     * The counts iOS's host hands in (`AppShellPerfectionCounts`): Monster Slayer Hero, the farmer level, and the
     * `building` flags' Obelisks and Gold Clock and the `walnuts` flags' Golden Walnuts ([sharedCounts]; here, not in
     * [singlePlayerSummary]'s `combine`, so that one keeps its five typed flows).
     */
    private fun hostCounts(farmId: Long): Flow<Map<PerfectionCategoryKind, ProgressCount?>> = combine(
        EradicationProgress(store, farmId, playerId).kills(),
        SkillsProgress(store, farmId, emptyList(), playerId).levels(),
        sharedCounts(farmId),
    ) { kills, levels, shared ->
        val goals = data.eradicationGoals
        val skills = data.skills
        mapOf(
            PerfectionCategoryKind.MONSTER_SLAYER to
                ProgressCount.counted(goals.count { (kills[it.id] ?: 0) >= it.killTarget }, goals.size),
            PerfectionCategoryKind.FARMER_LEVEL to ProgressCount.counted(
                SkillsProgress.farmerLevel(skills.map { levels[it.id] ?: 0 }),
                SkillsProgress.farmerLevel(skills.map { SkillsProgress.MAX_LEVEL }),
            ),
        ) + shared
    }

    /** Built of present over [ids] (iOS `buildingCount`); null when the Buildings table has none of them. */
    private fun buildingCount(ids: List<String>, isBuilt: (String) -> Boolean?): ProgressCount? =
        PerfectionBuildings.count(ids, isBuilt).let { (built, present) -> ProgressCount.counted(built, present) }

    companion object {
        /**
         * The one stardrop status rule (BACKLOG 13.4.4): each of [rows] by id, [StardropProgress.status] over the hand
         * ticks [ticked], the museum count [museum] (none is 0 of 0) and whether every counted fish is caught
         * ([fishComplete]). The calculator's [stardropStatuses] and [NextBestStepFeed.state] both build theirs here.
         */
        internal fun stardropStatuses(
            rows: List<StardropRow>,
            ticked: Set<String>,
            museum: ProgressCount?,
            fishComplete: Boolean,
        ): Map<String, StardropStatus> = rows.associate {
            it.id to StardropProgress.status(it, ticked, museum?.completed ?: 0, museum?.total ?: 0, fishComplete)
        }
    }
}
