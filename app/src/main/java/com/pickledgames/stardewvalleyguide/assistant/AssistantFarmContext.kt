package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.OpenBundleSlot
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.displayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import com.pickledgames.stardewvalleyguide.today.TodayAggregator
import com.pickledgames.stardewvalleyguide.today.TodayItemRef
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The current farm's day for the assistant: a port of iOS `AppShellCoordinator.assistantTodayContext`
 * (`AppShellCoordinator.swift:1582-1655` at `034ccf35`). Read only. Gifts and hearts are the viewed player's
 * ([player], DECISIONS A20); to-dos and bundles are the farm's (shared domains).
 */
class AssistantFarmContext(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val player: ChecklistPlayer,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** The current farm's day as stored now; null when there is no farm. */
    suspend fun context(): AssistantTodayContext? = withContext(dispatcher) {
        val farm = store.currentFarm().first() ?: return@withContext null
        // One read of every friendship domain, not one per villager.
        val friendship = FriendshipProgress.readOnly(store, farm.id, player.viewedOn(farm.id).first()).snapshot().first()
        val date = FarmDate.of(farm.context)
        val today = date.absoluteDay
        val island = farm.context.gingerIslandUnlocked
        val graph = guideData.itemGraph()
        val villagers = guideData.villagers().rows.filter { FriendshipRules.isAvailable(it.id, today, island) }

        val birthdays = villagers
            .filter { TodayAggregator.isBirthdayAndAround(it.id, it.birthday, date, island) }
            .map { villager ->
                AssistantTodayContext.Birthday(
                    villager.name,
                    AssistantFacts.lovedGiftItems(graph, villager.id).map { AssistantTodayContext.Item(it.id, it.name) },
                )
            }
        val notGifted = villagers
            .filter { FriendshipRules.giftsThisWeek(friendship.giftStamps[it.id].orEmpty(), today) == 0 }
            .map { it.name to (friendship.storedHearts(it.id) ?: 0) }
            .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
            .map { it.first }

        AssistantTodayContext(
            farmName = farm.displayName,
            day = date.day,
            season = date.season,
            year = date.year,
            birthdays = birthdays,
            notGiftedThisWeek = notGifted,
            todos = todos(farm, today, graph),
            bundleItems = bundleItems(farm, date.season, graph),
        )
    }

    private suspend fun todos(farm: StoredFarm, today: Int, graph: ItemGraph): List<AssistantTodayContext.Todo> {
        val records = TodoStore(store, farm.id, today = { today }).all()
        return FarmTodayDataSource.openTodoEntries(records, today, today) { id ->
            graph.item(id)?.let { TodayItemRef(it.id, it.name) }
        }.map { todo ->
            AssistantTodayContext.Todo(
                todo.title,
                todo.isOverdue,
                todo.isDueToday,
                todo.linkedItem?.let { AssistantTodayContext.Item(it.id, it.name) },
            )
        }
    }

    /**
     * Open bundle slots whose item [season] can give. Those only part of the year gives come first, then the others,
     * each in the checklist's order.
     */
    private suspend fun bundleItems(farm: StoredFarm, season: Season, graph: ItemGraph): List<AssistantTodayContext.BundleItem> {
        fun isSeasonal(slot: OpenBundleSlot) =
            graph.sources(slot.item.id, season).all { it.seasons.isNotEmpty() && it.seasons.size < Season.entries.size }

        val open = CommunityCenterSlots(store, guideData).openBundleSlots(farm).first()
            .filter { AssistantFacts.isObtainable(graph, it.item.id, season) }
        val (seasonal, others) = open.partition(::isSeasonal)
        return (seasonal + others).map { slot ->
            AssistantTodayContext.BundleItem(
                AssistantTodayContext.Item(slot.item.id, slot.item.name),
                slot.bundleName,
                isFish = graph.sources(slot.item.id, season).any { it.kind == FISH },
            )
        }
    }

    private companion object {
        const val FISH = "fish"
    }
}
