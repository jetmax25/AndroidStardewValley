package com.pickledgames.stardewvalleyguide.map

import android.util.Log
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ScheduleRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import com.pickledgames.stardewvalleyguide.villagers.HeartEventProgress
import com.pickledgames.stardewvalleyguide.villagers.ScheduleFlag
import com.pickledgames.stardewvalleyguide.villagers.VillagerTables
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleFilters
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleResolver
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleTime
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException

/**
 * ASV-522: what the map shows on the current farm and the pin "Show on map" opens. iOS `AppShellCoordinator`'s map
 * wiring at `034ccf35` (`AppShellCoordinator.swift:2647-2737`: `scheduleProgress`, `scheduleResolver`,
 * `mapVillagerLocation`, `scheduleEntry(on:)`, `scheduleVariant(on:)`, `mapDeps`, `villagerMapLinkTitle`,
 * `villagerMapFocus`, `forageMapFocus`).
 *
 * Every answer reads the current farm of [farmStore] when asked, and the per-player facts (hearts, heart events seen,
 * the spouse) of the player [player] views on it at that read (DECISIONS A20; iOS's tracker resolves `farmhandID()` at
 * each read). Each answer reads the farm's date once: the map is opened for one date. Nothing here writes, so no lock.
 *
 * A failed read gives that answer's empty value (no farm or no pins: null; a failed schedules table: no villagers and
 * no places; a failed hearts, events-seen or spouse read: none, as `FarmTodayDataSource.scheduleResolver` does; a failed
 * item graph: no item names); the failure goes to [onReadError] and cancellation is rethrown.
 */
class MapPlaces(
    private val guideData: GuideData,
    private val farmStore: FarmStore,
    private val player: ChecklistPlayer,
    private val onReadError: (String) -> Unit = ::logReadError,
) {
    private val tables = MapTables(guideData)

    /** The map's inputs on the current farm (iOS `mapDeps`); null with no farm or no pins table. */
    suspend fun inputs(): MapInputs? {
        val farm = currentFarm() ?: return null
        val pins = pins() ?: return null
        val schedules = safely("schedules", emptyList()) { VillagerTables(guideData).schedules() }
        val scheduled = schedules.mapTo(HashSet()) { it.id }
        val villagers = safely("villagers", emptyList()) { guideData.villagers().rows }
            .filter { it.id in scheduled }
            .map { MapVillager(it.id, it.name) }
        val graph = safely("item graph", null) { guideData.itemGraph() }
        return MapInputs(
            pins = pins,
            season = FarmDate.of(farm.context).season,
            villagers = villagers,
            villagerLocation = villagerLocation(farm, schedules),
            itemName = { id -> graph?.item(id)?.name },
            timeTitle = ScheduleTime::display,
        )
    }

    /**
     * The villager's location pin at [MapTime.DEFAULT] on the farm's date (iOS `villagerMapFocus`); null, so no link,
     * when the villager has no entry then, is somewhere the map does not show, or there is no pin, no farm or no table.
     */
    suspend fun villagerMapFocus(villagerId: String): MapFocus? {
        val farm = currentFarm() ?: return null
        val pins = pins() ?: return null
        val schedules = safely("schedules", emptyList()) { VillagerTables(guideData).schedules() }
        val locationId = villagerLocation(farm, schedules)(villagerId, MapTime.DEFAULT) ?: return null
        if (locationId in pins.offMapLocationIds) return null
        val pin = pins.pin(locationId) ?: return null
        return MapFocus(pin.id, MapLayer.VILLAGERS)
    }

    /**
     * A forage item's pin (iOS `forageMapFocus`): the first by id that spawns in the farm's season, else its first;
     * null with no pin, no farm or no table.
     */
    suspend fun forageMapFocus(itemId: String): MapFocus? {
        val farm = currentFarm() ?: return null
        val pins = pins() ?: return null
        val mine = pins.pins.filter { it.kind == MapPinKind.FORAGE && it.itemId == itemId }.sortedBy { it.id }
        val season = FarmDate.of(farm.context).season
        val pin = mine.firstOrNull { season in it.seasons } ?: mine.firstOrNull() ?: return null
        return MapFocus(pin.id, MapLayer.FORAGE)
    }

    private suspend fun currentFarm(): StoredFarm? = safely("farm", null) { farmStore.currentFarm().first() }

    /** The pins, or null for a table [MapTables] could not read (it answers [MapPins.EMPTY] itself, by identity). */
    private suspend fun pins(): MapPins? = tables.mapPins().takeUnless { it === MapPins.EMPTY }

    /**
     * Where each villager is at a game time on [farm]'s date (iOS `mapVillagerLocation` over `scheduleEntry(on:)` and
     * `scheduleVariant(on:)`): one resolver over [schedules] with the viewed player's stored hearts (only the villagers a
     * condition names) and heart events seen, the Schedule screen's defaults for the farm (dry, no world fact), and
     * `married` for the viewed player's spouse. Read once here; the function answers from what was read.
     */
    private suspend fun villagerLocation(farm: StoredFarm, schedules: List<ScheduleRow>): (String, Int) -> String? {
        val viewed = safely("viewed player", null) { player.viewedOn(farm.id).first() }
            ?: return { _, _ -> null }
        val friendship = FriendshipProgress.readOnly(farmStore, farm.id, viewed)
        val events = HeartEventProgress.readOnly(farmStore, farm.id, viewed)
        val named = schedules.flatMap { row -> row.variants.flatMap { v -> v.condition.hearts.map { it.villagerId } } }.toSet()
        val hearts = safely("hearts", null) { named.associateWith { friendship.storedHearts(it).first() } }
        val seen = safely("heart events seen", null) { events.seenIds().first() }
        val spouse = safely("spouse", null) { friendship.spouseId().first() }
        val resolver = ScheduleResolver(
            schedules,
            hearts = { hearts?.get(it) },
            eventSeen = { id -> seen != null && id.toIntOrNull()?.let { it in seen } ?: false },
        )
        val base = ScheduleFilters.default(farm.context).context
        return { villagerId, time ->
            val context = if (spouse == villagerId) base.copy(flags = base.flags + ScheduleFlag.MARRIED) else base
            resolver.variant(villagerId, context)?.let { ScheduleResolver.entry(it, time) }?.locationId
        }
    }

    /** [block]'s answer, or [fallback] when it fails; cancellation is rethrown. */
    private suspend inline fun <T> safely(what: String, fallback: T, crossinline block: suspend () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onReadError("$what: ${e.message ?: e.javaClass.simpleName}")
            fallback
        }

    companion object {
        /** The words of the villager page's link: the time the place is resolved at (iOS `villagerMapLinkTitle`). */
        val VILLAGER_MAP_LINK_TITLE: String get() = tr("Show on map (%@)", ScheduleTime.display(MapTime.DEFAULT))

        private const val TAG = "MapPlaces"

        private fun logReadError(message: String) {
            try {
                Log.w(TAG, message)
            } catch (_: RuntimeException) {
                // Plain JVM tests have no android.util.Log.
            }
        }
    }
}
