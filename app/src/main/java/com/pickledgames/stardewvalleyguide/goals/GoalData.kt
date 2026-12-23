package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleItemNames
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcBundle
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.island.IslandCounter
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCalculator
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCounting
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter.CommunityCenterStrings
import kotlinx.coroutines.flow.first

/** What a goal still needs, read for one farm (iOS `GoalDataSource`). Reads only. */
interface GoalDataSource {
    suspend fun requirements(kind: GoalKind): List<GoalRequirement>

    suspend fun milestones(kind: GoalKind): List<GoalMilestone>
}

/**
 * [GoalDataSource] over the bundled tables and [farm]'s progress (iOS `AppShellGoalDataSource`,
 * `AppShellGoalPlanner.swift` at `034ccf35`). Per-player domains read the player viewed on [farm] when the call runs
 * ([ChecklistPlayer.viewedOn], A20); shared ones the host's rows. Writes nothing.
 *
 * A requirement's seasons are the ones its item has a source in ([FarmTodayDataSource.seasons]); no item, no seasons.
 * Requirement ids are what [GoalCheckOff] takes.
 */
class GoalData(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val farm: StoredFarm,
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
) : GoalDataSource {

    override suspend fun requirements(kind: GoalKind): List<GoalRequirement> = when (kind) {
        GoalKind.COMMUNITY_CENTER -> communityCenter()
        GoalKind.PERFECTION -> perfection()
        GoalKind.WALNUT_ROOM -> walnutRoom()
    }

    override suspend fun milestones(kind: GoalKind): List<GoalMilestone> = when (kind) {
        GoalKind.COMMUNITY_CENTER -> emptyList()
        GoalKind.PERFECTION -> perfectionMilestones()
        GoalKind.WALNUT_ROOM -> listOf(walnutMilestone())
    }

    /** One per slot of the farm's own bundles; none on the Joja route ([CommunityCenterRooms] does not apply it). */
    private suspend fun communityCenter(): List<GoalRequirement> {
        if (farm.context.route != FarmRoute.COMMUNITY_CENTER) return emptyList()
        val rooms = CommunityCenterRooms(store, guideData).rooms(farm).first()
        val graph = guideData.itemGraph()
        return rooms.flatMap { room ->
            room.bundles.flatMap { bundle ->
                val note = note(bundle)
                bundle.items.map { slot ->
                    // A quality row ("Parsnip High Quality") has no item here, as on iOS, whose goal planner reads the
                    // checklist slots' ids, not the screen's base item (ASV-264).
                    val itemId = slot.itemId.takeIf { BundleItemNames.baseName(slot.name) == null }
                    requirement(
                        graph, "${bundle.name}|${slot.name}", slot.name, itemId, bundle.name,
                        done = slot.isCompleted || bundle.isCompleted,
                        locked = GoalStrings.NEEDS_COMMUNITY_CENTER.takeIf { room.name == MISSING_BUNDLE_ROOM },
                        note = note,
                    )
                }
            }
        }
    }

    /** The checklist's own note for a remixed pick bundle, else "any N of M" for a bundle that takes N of its M. */
    private fun note(bundle: CcBundle): String? {
        bundle.itemPickCount?.let { return CommunityCenterStrings.pickNote(it) }
        val slots = bundle.items.count { it.alternativeGroup == null } +
            bundle.items.mapNotNull { it.alternativeGroup }.toSet().size
        return if (bundle.needed > 0 && bundle.needed < slots) GoalStrings.anyOf(bundle.needed, slots) else null
    }

    /** Shipping, cooking, crafting and fish: the categories whose units are items. */
    private suspend fun perfection(): List<GoalRequirement> {
        val graph = guideData.itemGraph()
        val tables = PerfectionTables(guideData)
        val titles = tables.categories().associate { it.kind to it.name }
        val playerId = player.viewedOn(farm.id).first()
        suspend fun done(domain: String) = store.completedIds(farm.id, domain, playerId).first()

        fun rows(kind: PerfectionCategoryKind, rows: List<Triple<String, String, String?>>, done: (String) -> Boolean) =
            rows.map { (id, name, itemId) ->
                requirement(
                    graph, "${kind.raw}|$id", name, itemId, titles[kind] ?: GoalStrings.PERFECTION, done(id),
                )
            }

        val shipped = done(PerfectionTrackers.SHIPPED)
        val cooked = done(TrackerDomains.COOKED_DISHES)
        val crafted = done(CraftingProgress.CRAFTING)
        val caught = done(TrackerDomains.FISH)
        val counted = PerfectionCounting.countedFishIds(guideData).toSet()
        val fish = guideData.fish().rows.filter { it.id in counted }
        // A fish's requirement id is its name, as iOS; it is stored by its `Fish.json` id.
        val caughtNames = fish.filter { it.id in caught }.mapTo(HashSet()) { it.name }

        return rows(
            PerfectionCategoryKind.PRODUCE_SHIPPED,
            tables.shippingCollection().sortedBy { it.inGameOrder }.map { Triple(it.id, it.name, it.itemId) },
        ) { it in shipped } +
            rows(
                PerfectionCategoryKind.COOKING_RECIPES,
                CookingModel.dishRows(guideData).map { Triple(it.legacyKey.toString(), it.name, it.id) },
            ) { it in cooked } +
            rows(
                PerfectionCategoryKind.CRAFTING_RECIPES,
                guideData.craftingRecipes().rows.filter { it.countsForPerfection }
                    .map { Triple(it.id, it.name, it.outputItemId) },
            ) { it in crafted } +
            rows(PerfectionCategoryKind.FISH_CAUGHT, fish.map { Triple(it.name, it.name, it.itemId) }) {
                it in caughtNames
            }
    }

    /** Every other category that has a count, with the Perfection screen's own figure. */
    private suspend fun perfectionMilestones(): List<GoalMilestone> {
        val playerId = player.viewedOn(farm.id).first()
        val calculator = PerfectionCalculator(store, guideData, PerfectionData.load(guideData), playerId)
        return calculator.summary(farm).first().categories
            .filter { it.category.kind !in ITEM_CATEGORIES }
            .mapNotNull { row ->
                row.count?.let { GoalMilestone(row.category.kind.raw, row.category.name, it.completed, it.total) }
            }
    }

    /** The walnut sources in the tracker's order; none once Qi's room is open. */
    private suspend fun walnutRoom(): List<GoalRequirement> {
        val tables = IslandTables.of(guideData)
        val found = store.completedIds(farm.id, IslandDomains.WALNUTS).first()
        val bought = store.completedIds(farm.id, IslandDomains.PARROT_UNLOCKS).first()
        if (IslandCounter.of(tables.walnuts, tables.parrotUnlocks, found, bought).qiUnlocked) return emptyList()
        val unlockNames = tables.parrotUnlocks.associate { it.id to it.name }
        return tables.walnuts.sortedBy { it.inGameOrder }.map { walnut ->
            val unlock = walnut.requiresUnlockId
            val locked = when {
                !farm.context.gingerIslandUnlocked -> GoalStrings.NEEDS_ISLAND
                unlock != null && unlock !in bought -> GoalStrings.needs(unlockNames[unlock] ?: unlock)
                else -> null
            }
            GoalRequirement(
                walnut.id, walnut.hint, null, GoalStrings.GOLDEN_WALNUTS, Season.entries.toSet(),
                walnut.id in found, locked,
            )
        }
    }

    private suspend fun walnutMilestone(): GoalMilestone {
        val tables = IslandTables.of(guideData)
        val found = store.completedIds(farm.id, IslandDomains.WALNUTS).first()
        val counter = IslandCounter.of(tables.walnuts, tables.parrotUnlocks, found, emptySet())
        return GoalMilestone(
            WALNUTS_FOUND_ID, GoalStrings.WALNUTS_FOUND, minOf(counter.found, IslandCounter.QI_ROOM_TARGET),
            IslandCounter.QI_ROOM_TARGET,
        )
    }

    private fun requirement(
        graph: ItemGraph,
        id: String,
        name: String,
        itemId: String?,
        group: String,
        done: Boolean,
        locked: String? = null,
        note: String? = null,
    ): GoalRequirement {
        val item = itemId?.let(graph::item)
        return GoalRequirement(
            id = id,
            title = item?.name ?: name,
            itemId = item?.id,
            group = group,
            seasons = item?.let(FarmTodayDataSource::seasons).orEmpty(),
            isComplete = done,
            lockedReason = locked,
            groupNote = note,
        )
    }

    companion object {
        /** The room of the Missing Bundle, open only once the Community Center is complete. */
        private const val MISSING_BUNDLE_ROOM = "Abandoned JojaMart"

        private const val WALNUTS_FOUND_ID = "walnutsFound"

        private val ITEM_CATEGORIES = setOf(
            PerfectionCategoryKind.PRODUCE_SHIPPED, PerfectionCategoryKind.COOKING_RECIPES,
            PerfectionCategoryKind.CRAFTING_RECIPES, PerfectionCategoryKind.FISH_CAUGHT,
        )
    }
}
