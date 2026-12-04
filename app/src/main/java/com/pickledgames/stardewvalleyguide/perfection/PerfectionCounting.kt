package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.CraftingRecipeRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlin.math.floor

/**
 * Completed of total for something the app has a checklist for: iOS `ProgressCount`
 * (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionProgress.swift:56-78` at `034ccf35`).
 * Build one through [counted], which gives no count for an empty table.
 */
data class ProgressCount(val completed: Int, val total: Int) {

    /** [completed] over [total]; 0 for a total of 0. */
    val fraction: Double get() = if (total > 0) completed.toDouble() / total else 0.0

    /** Rounded down, like the in-game tracker, so 100 % only shows when everything is done. */
    val wholePercent: Int get() = wholePercent(fraction)

    val isComplete: Boolean get() = total > 0 && completed >= total

    companion object {
        /**
         * A count only when there is something to count (iOS SVG-321 G3): a total of 0 means the table is empty or
         * missing, which is "Unavailable" (null), never 0 %.
         */
        fun counted(completed: Int, total: Int): ProgressCount? =
            if (total > 0) ProgressCount(completed, total) else null

        /**
         * [fraction] as a whole percent, rounded down. The epsilon keeps values like 0.29 × 100 = 28.999… from flooring
         * to 28. iOS `PerfectionSummary.wholePercent` (`PerfectionProgress.swift:121-124`).
         */
        fun wholePercent(fraction: Double): Int = floor(fraction * 100 + 1e-9).toInt()
    }
}

/**
 * The counts Perfection makes from the shipped checklists, shared with Achievements ("one fact, one place"): iOS
 * `PerfectionCounting` (`PerfectionProgress.swift:128-188`) and the crafting count of `AppShellPerfectionCounts`
 * (`Packages/AppShell/Sources/AppShell/PerfectionCounts.swift:40-43`), at `034ccf35`.
 *
 * Every figure reads the same domain and entity ids as its checklist does (ASV-008), as [playerId] sees it
 * ([ProgressScope]; the host until co-op, S6). Reads only. Each flow re-emits on every write to its domain and
 * emits null when its table is empty ([ProgressCount.counted]).
 *
 * - [fishCaught]: [TrackerDomains.FISH] over `Fish.json` (ids as `FishingModel.caught`), less the five
 *   [FISH_EXCLUDED_FROM_PERFECTION] (matched by name, as iOS does): 72 of 77.
 * - [dishesCooked]: [TrackerDomains.COOKED_DISHES] (`eventIds`) over [CookingModel.dishRows], keyed by [Dish.entityId]
 *   as the Cooking list is: 81.
 * - [museumDonations]: [TrackerDomains.MUSEUM] over the `Museum.json` rows the Museum list shows (`MuseumModel`), less
 *   [MuseumCategory.LOST_BOOK] ([MuseumModel.countsAsDonation]): 95.
 * - [craftedRecipes]: [CraftingProgress.craftedCount] over `CraftingRecipes.json` (`countsForPerfection`): 149.
 */
class PerfectionCounting(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val playerId: String = ProgressScope.HOST,
) {
    /** Fish caught on farm [farmId], over the fish that count. iOS `fishCaught(progress:fishNames:)`. */
    fun fishCaught(farmId: Long): Flow<ProgressCount?> = flow {
        val ids = countedFishIds(guideData)
        emitAll(store.completedIds(farmId, TrackerDomains.FISH, playerId).map { caught -> count(ids, caught) })
    }.distinctUntilChanged()

    /** Dishes cooked on farm [farmId], over every dish. iOS `dishesCooked(progress:dishIds:)`. */
    fun dishesCooked(farmId: Long): Flow<ProgressCount?> = flow {
        val ids = dishIds(guideData)
        emitAll(store.completedIds(farmId, TrackerDomains.COOKED_DISHES, playerId).map { cooked -> count(ids, cooked) })
    }.distinctUntilChanged()

    /**
     * Museum donations on farm [farmId]: every museum row but the Lost Books. iOS `museumDonations(museum:)`. The domain
     * is shared, so every player reads the host's donations.
     */
    fun museumDonations(farmId: Long): Flow<ProgressCount?> = flow {
        val ids = museumDonationIds(guideData)
        emitAll(store.completedIds(farmId, TrackerDomains.MUSEUM, playerId).map { donated -> count(ids, donated) })
    }.distinctUntilChanged()

    /** Recipes crafted on farm [farmId], over the recipes that count. iOS `AppShellPerfectionCounts.craftingRecipes`. */
    fun craftedRecipes(farmId: Long): Flow<ProgressCount?> = flow {
        val recipes = guideData.craftingRecipes().rows
        emitAll(
            CraftingProgress(store, farmId, playerId).snapshot().map { snapshot ->
                val (crafted, total) = CraftingProgress.craftedCount(recipes, snapshot.crafted)
                ProgressCount.counted(crafted, total)
            },
        )
    }.distinctUntilChanged()

    /**
     * The id lists and recipes every count here is over, read once (ASV-414): what a count made from one
     * [FarmStore.progressByDomain] query per player needs ([CoopPerfection.playerCounts]), with the same ids each flow
     * above reads.
     */
    data class Tables(
        /** [countedFishIds]. */
        val countedFish: List<String>,
        /** [dishIds]. */
        val dishIds: List<String>,
        /** [museumDonationIds]. */
        val museumIds: List<String>,
        /** `CraftingRecipes.json`, as [craftedRecipes] reads it. */
        val craftingRecipes: List<CraftingRecipeRow>,
    ) {
        companion object {
            suspend fun load(guideData: GuideData): Tables = Tables(
                countedFishIds(guideData), dishIds(guideData), museumDonationIds(guideData), guideData.craftingRecipes().rows,
            )
        }
    }

    companion object {
        /** The dish ids [dishesCooked] counts over: every dish, keyed by [Dish.entityId] as the Cooking list is. */
        suspend fun dishIds(guideData: GuideData): List<String> =
            CookingModel.dishRows(guideData).map { Dish.of(it, isCompleted = false).entityId }

        /** The fish ids [fishCaught] counts over: `Fish.json` less [FISH_EXCLUDED_FROM_PERFECTION]. */
        suspend fun countedFishIds(guideData: GuideData): List<String> =
            guideData.fish().rows.filter { it.name !in FISH_EXCLUDED_FROM_PERFECTION }.map { it.id }

        /** The museum ids [museumDonations] counts over: the rows [MuseumModel.countsAsDonation] keeps. */
        suspend fun museumDonationIds(guideData: GuideData): List<String> =
            guideData.museum().rows.filter(MuseumModel::countsAsDonation).map { it.id }

        /** [completed] ∩ [ids] of [ids] ([ProgressCount.counted]): the figure every count here makes. */
        fun count(ids: List<String>, completed: Set<String>): ProgressCount? =
            ProgressCount.counted(ids.count { it in completed }, ids.size)

        /**
         * The legendary fish of Qi's "Extended Family" quest. They are not in the Fish collection tab, so the wiki's
         * 72-fish Perfection total leaves them out. iOS `fishExcludedFromPerfection`, by name.
         */
        val FISH_EXCLUDED_FROM_PERFECTION: Set<String> = setOf(
            "Son of Crimsonfish", "Ms. Angler", "Legend II", "Radioactive Carp", "Glacierfish Jr.",
        )
    }
}
