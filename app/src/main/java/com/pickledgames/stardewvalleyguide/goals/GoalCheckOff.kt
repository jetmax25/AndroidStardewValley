package com.pickledgames.stardewvalleyguide.goals

import android.util.Log
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.farm.CommunityCenterSlots
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.BundleRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.island.IslandDomains
import com.pickledgames.stardewvalleyguide.island.IslandTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The goal planner's one check-off (iOS `checkOffGoalRequirement`, `AppShellGoalPlanner.swift:91-150` at `034ccf35`):
 * marks the requirement [GoalData] named done in the tracker it comes from. Sets done and never unticks; an unknown or
 * already done id writes nothing. A per-player domain is written for the player viewed at write time (A20). Not
 * cancellable, so leaving the page never loses it (A13).
 */
class GoalCheckOff(
    private val store: FarmStore,
    private val guideData: GuideData,
    private val player: ChecklistPlayer = ChecklistPlayer.HOST,
    /** The bundle table the milestone is read from; a test's to fail. */
    private val bundleRows: suspend () -> List<BundleRow> = { guideData.bundles().rows },
) {
    suspend operator fun invoke(farm: StoredFarm, kind: GoalKind, id: String) = withContext(NonCancellable) {
        when (kind) {
            GoalKind.COMMUNITY_CENTER -> communityCenter(farm, id)
            GoalKind.PERFECTION -> perfection(farm, id)
            GoalKind.WALNUT_ROOM -> walnut(farm, id)
        }
    }

    /** `<bundle>|<slot>`: the first open slot of that name; none on the Joja route. */
    private suspend fun communityCenter(farm: StoredFarm, id: String) {
        val (bundle, name) = split(id) ?: return
        val slots = CommunityCenterSlots(store, guideData)
        val slot = slots.checklistSlots(farm).first()
            .firstOrNull { it.bundleName == bundle && it.itemName == name && !it.completed } ?: return
        val milestone = slot.key.domain == TrackerDomains.CC_STANDARD &&
            completesBundle(farm, slot.key.domain, slot.key.entityId)
        // check-off
        store.setCompleted(farm.id, slot.key.domain, slot.key.entityId, true, completedMilestone = milestone)
    }

    /** Whether this tick fills its bundle. A failed read answers no: it must never lose the tick. */
    private suspend fun completesBundle(farm: StoredFarm, domain: String, entityId: String): Boolean = try {
        CommunityCenterSlots.completesBundle(bundleRows(), store.completedIds(farm.id, domain).first(), entityId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("GoalCheckOff", "bundle milestone not read", e)
        false
    }

    /** `<category kind>|<row>`. */
    private suspend fun perfection(farm: StoredFarm, id: String) {
        val (kindRaw, row) = split(id) ?: return
        val (domain, entityId) = when (PerfectionCategoryKind.fromRaw(kindRaw)) {
            PerfectionCategoryKind.PRODUCE_SHIPPED -> PerfectionTrackers.SHIPPED to
                row.takeIf { slug -> PerfectionTables(guideData).shippingCollection().any { it.id == slug } }

            PerfectionCategoryKind.COOKING_RECIPES -> TrackerDomains.COOKED_DISHES to
                row.takeIf { dish -> CookingModel.dishRows(guideData).any { it.legacyKey.toString() == dish } }

            PerfectionCategoryKind.CRAFTING_RECIPES -> CraftingProgress.CRAFTING to
                row.takeIf { recipe ->
                    guideData.craftingRecipes().rows.any { it.id == recipe && it.countsForPerfection }
                }

            PerfectionCategoryKind.FISH_CAUGHT ->
                TrackerDomains.FISH to guideData.fish().rows.firstOrNull { it.name == row }?.id

            else -> return
        }
        if (entityId == null) return
        val playerId = player.forWrite(farm.id)
        if (store.slots(farm.id, domain, entityId, playerId).completed) return
        // check-off
        store.setCompleted(farm.id, domain, entityId, true, playerId)
    }

    private suspend fun walnut(farm: StoredFarm, id: String) {
        if (IslandTables.of(guideData).walnuts.none { it.id == id }) return
        if (store.slots(farm.id, IslandDomains.WALNUTS, id).completed) return
        // check-off
        store.setCompleted(farm.id, IslandDomains.WALNUTS, id, true)
    }

    /** `"a|b|c"` → `("a", "b|c")`: the first `|` splits a requirement id. */
    private fun split(id: String): Pair<String, String>? {
        val bar = id.indexOf('|')
        return if (bar < 0) null else id.substring(0, bar) to id.substring(bar + 1)
    }
}
