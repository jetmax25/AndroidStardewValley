package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerSlots
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

/** My plantings' words (iOS `PlantingsViewModel`, `PlantingsViewModel.swift` at `034ccf35`). English until S9 (D9). */
object PlantingsText {
    /** The bar's title (iOS `screenName`). */
    val SCREEN_TITLE: String get() = tr("My plantings")
    val PLACEHOLDER: String get() = tr("Search plantings")

    /** The in-game sort's name on this list (iOS `nextHarvestSortTitle`); stored as `inGame`. */
    val NEXT_HARVEST_SORT_TITLE: String get() = tr("Next harvest")

    /** The farm has no planting at all (iOS `noneYet`). */
    val NONE_YET: String get() = tr("No plantings yet. Add one from a crop's harvest calculator.")

    /** A row's long-press menu item and custom action (iOS `PlantingRow.removeActionName`). */
    val REMOVE_ACTION: String get() = tr("Remove planting")

    val READY_TODAY: String get() = tr("Ready today")
    val READY_TO_HARVEST: String get() = tr("Ready to harvest")
    val SEASON_OVER: String get() = tr("Season over")
    val HARVESTED: String get() = tr("Harvested")

    /** "1 day" / "3 days" (iOS `dayCount`: the catalog's plural variation). */
    fun dayCount(days: Int): String = trn(days, "%lld day", "%lld days")

    /** "Ready in 3 days". */
    fun readyIn(days: Int): String = tr("Ready in %@", dayCount(days))

    /** "Next regrow: Spring 14, year 1 (in 2 days)". */
    fun nextRegrow(next: FarmDate, days: Int): String = tr("Next regrow: %@ (in %@)", CropsText.date(next), dayCount(days))

    /** "Cauliflower ×10"; the name alone when no quantity was stored. */
    fun title(cropName: String, quantity: Int?): String = cropName + (quantity?.let { " ×$it" } ?: "")
}

/** One planting on My plantings, as drawn (iOS `PlantingRow`). */
data class PlantingRow(
    val id: String,
    val cropName: String,
    val cropItemId: String,
    /** "Cauliflower ×10". */
    val title: String,
    /** "Ready today", "Ready in 3 days", "Ready to harvest", "Next regrow: …", "Season over" or "Harvested". */
    val status: String,
    /** A one-shot crop has the "Harvested" box; a regrowing one keeps producing, so it has none. */
    val canMarkHarvested: Boolean,
    val isHarvested: Boolean,
    /** Days to the next harvest (0 is today); null when none is coming. */
    val daysUntilNext: Int?,
) {
    /** What TalkBack reads: the planting, then its status (iOS `accessibilityLabel`). */
    val accessibilityLabel: String get() = "$title, $status"
}

/** One snapshot of My plantings (iOS `PlantingsViewModel` after `reload()`). */
data class PlantingsState(
    /** False until the current farm's plantings have been read once: the list draws only its header (LANES rule 6). */
    val isLoaded: Boolean = false,
    /** The farm the rows were read on; null with no farm. */
    val farmId: Long? = null,
    val rows: List<PlantingRow> = emptyList(),
    /** The shared empty-state row, when the filters hide every planting. */
    val emptyState: ListEmptyState? = null,
    /** The farm has no (drawable) planting at all: the list shows [PlantingsText.NONE_YET], not an empty state. */
    val hasNone: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(showCompleted = false),
    val search: String = "",
) {
    val shownTitles: List<String> get() = rows.map { it.title }
}

/**
 * My plantings (ASV-424): iOS `PlantingsViewModel` (`Packages/CropsFeature/Sources/CropsFeature/
 * PlantingsViewModel.swift` at `034ccf35`) over ASV-418's [PlantingsStore] and [PlantingHarvests].
 *
 * - The current farm's plantings, each with its next harvest worded relative to the farm's date, so Next day moves
 *   them. A planting whose crop is not in [crops] (by item id) is not drawn; its record stays.
 * - `Patterns/List`: saved list [LIST_ID], search [PlantingsText.PLACEHOLDER] (over the crop's name); the sort is the
 *   next harvest (the list's in-game order, stored as `IN_GAME`, "Next harvest") or A–Z; hide-completed hides
 *   Harvested plantings and is the list's default.
 * - A one-shot planting past its first harvest day and not marked Harvested reads "Ready to harvest" until its season
 *   ends ("Season over"); "Ready today" is its harvest day only. A regrowing planting has no box.
 * - [toggleHarvested] (the box, a check-off) and [remove] (an edit) go through the store under its per-farm lock, each
 *   deciding from a fresh read inside it ([PlantingsStore.toggleHarvested], [PlantingsStore.remove]); the farm is the
 *   current one **when the write runs**.
 *
 * **One source per farm id (A14, LANES rule 3).** The plantings are read per `currentFarm().map { it?.id }
 * .distinctUntilChanged()`, so a day change or a rename never re-reads them; the date comes from the same farm's rows
 * (filtered on that id), so a farm switch never draws one farm's plantings with another farm's day. `plantings` is a
 * shared domain (one list per farm), so the model takes no player (LANES rule 12 binds per-player domains).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlantingsModel(
    private val store: FarmStore,
    crops: List<CropRow>,
    private val catalog: FarmCalcCatalog,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    /** The search field's text. */
    val search = MutableStateFlow("")

    /** Sort and show-completed, saved under [LIST_ID]; hide-completed until the player chooses. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        LIST_ID,
        displayOptions,
        inGameSort = ListDisplayOptionsMenu.InGameSort(title = PlantingsText.NEXT_HARVEST_SORT_TITLE),
        fallback = FALLBACK,
    )

    private val plantings = PlantingsStore(store)

    /** iOS `cropsByItemID`: the first crop row of each item id. */
    private val cropsByItemId: Map<String, CropRow> = LinkedHashMap<String, CropRow>().apply {
        crops.forEach { putIfAbsent(it.itemId, it) }
    }

    private val farm: SharedFlow<StoredFarm?> = store.currentFarm().shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The list after every planting, farm date, choice and keystroke. */
    val state: StateFlow<PlantingsState> =
        combine(snapshots(), menu.options, search) { snapshot, options, text ->
            if (snapshot == null) PlantingsState(isLoaded = true, hasNone = true, options = options, search = text)
            else state(snapshot.farmId, rows(snapshot.plantings, snapshot.slots, snapshot.today), options, text)
        }.distinctUntilChanged().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, PlantingsState())

    /**
     * The box (iOS `toggleHarvested`): a check-off, only on a one-shot crop's planting still listed. What it did is
     * decided by the store from its fresh read under the farm's lock; returns the new flag, or null when nothing was
     * written (no farm, a removed planting, a regrowing crop).
     */
    suspend fun toggleHarvested(id: String): Boolean? {
        val farmId = store.currentFarm().first()?.id ?: return null
        return plantings.toggleHarvested(farmId, id) { planting -> cropsByItemId[planting.cropItemId]?.let(::isOneShot) == true }
    }

    /**
     * "Remove planting" (a long press or the custom action; no swipe, as iOS, ASV-541): an edit, never a check-off; not
     * confirmed (D1).
     */
    suspend fun remove(id: String) {
        val farmId = store.currentFarm().first()?.id ?: return
        plantings.remove(farmId, id)
    }

    /** The empty state's way out: clear the search, or show completed again. Never a completion write. */
    fun resolve(empty: ListEmptyState) {
        when (empty) {
            ListEmptyState.NoMatches -> search.value = ""
            ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
        }
    }

    /** The rows of [plantings] (index order) on [today], [slots] holding their Harvested flags; unknown crops left out. */
    fun rows(plantings: List<Planting>, slots: Map<String, TrackerSlots>, today: FarmDate): List<PlantingRow> =
        plantings.mapNotNull { planting ->
            val crop = cropsByItemId[planting.cropItemId] ?: return@mapNotNull null
            row(crop, planting, slots[planting.id]?.completed == true, today, catalog)
        }

    private class Snapshot(val farmId: Long, val plantings: List<Planting>, val slots: Map<String, TrackerSlots>, val today: FarmDate)

    /** Per farm id: its plantings and slots, with its own date; null with no farm. */
    private fun snapshots(): Flow<Snapshot?> = farm.map { it?.id }.distinctUntilChanged().flatMapLatest { id ->
        if (id == null) return@flatMapLatest flowOf(null)
        val today = farm.filter { it?.id == id }.map { FarmDate.of(it!!.context) }.distinctUntilChanged()
        combine(store.progress(id, CropsDomains.PLANTINGS), today) { slots, date ->
            Snapshot(id, PlantingsStore.plantings(slots), slots, date)
        }
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`, R12). */
        const val LIST_ID: String = "crops.plantings"

        /** The list's own defaults: next harvest, Harvested hidden. */
        val FALLBACK = ListDisplayOptions(sort = ListSort.IN_GAME, showCompleted = false)

        /** A crop with no regrowth is picked once (iOS `!crop.canRegrow`). */
        fun isOneShot(crop: CropRow): Boolean = (crop.regrowthDays ?: 0) <= 0

        /** [planting] of [crop] as drawn on [today] (iOS `row(for:today:)`). */
        fun row(crop: CropRow, planting: Planting, harvested: Boolean, today: FarmDate, catalog: FarmCalcCatalog): PlantingRow {
            val oneShot = isOneShot(crop)
            val (status, days) =
                if (oneShot && harvested) PlantingsText.HARVESTED to null
                else nextHarvest(crop, planting, today, catalog)
            return PlantingRow(
                id = planting.id,
                cropName = crop.name,
                cropItemId = crop.itemId,
                title = PlantingsText.title(crop.name, planting.quantity),
                status = status,
                canMarkHarvested = oneShot,
                isHarvested = oneShot && harvested,
                daysUntilNext = days,
            )
        }

        /**
         * The planting's next harvest from [today], worded, and the days to it (iOS `nextHarvest`): FarmCalc's dates for
         * the planting's own modifiers and place ([PlantingHarvests]).
         */
        fun nextHarvest(crop: CropRow, planting: Planting, today: FarmDate, catalog: FarmCalcCatalog): Pair<String, Int?> {
            val schedule = PlantingHarvests.of(crop, planting, catalog)
            if (schedule == null || today.absoluteDay > schedule.lastDay) return PlantingsText.SEASON_OVER to null
            val first = schedule.first
            if (!schedule.canRegrow) {
                val days = today.daysUntil(first)
                return when {
                    days == 0 -> PlantingsText.READY_TODAY to 0
                    days > 0 -> PlantingsText.readyIn(days) to days
                    else -> PlantingsText.READY_TO_HARVEST to 0
                }
            }
            val next = schedule.dates.firstOrNull { it >= today } ?: return PlantingsText.SEASON_OVER to null
            val days = today.daysUntil(next)
            return when {
                days == 0 -> PlantingsText.READY_TODAY to 0
                next == first -> PlantingsText.readyIn(days) to days
                else -> PlantingsText.nextRegrow(next, days) to days
            }
        }

        /** The list as [all] (every drawable row, index order), [options] and [searchText] leave it (iOS `reload()`). */
        fun state(farmId: Long?, all: List<PlantingRow>, options: ListDisplayOptions, searchText: String): PlantingsState {
            val query = StardewListSearch(searchText)
            fun shown(showCompleted: Boolean) = all.filter { (showCompleted || !it.isHarvested) && query.matches(it.cropName) }
            val visible = shown(options.showCompleted)
            val rows = if (options.sort == ListSort.ALPHABETICAL) {
                visible.sortedWith(compareBy<PlantingRow>({ it.cropName }, { it.id }))
            } else {
                visible.sortedWith(compareBy<PlantingRow>({ it.daysUntilNext ?: Int.MAX_VALUE }, { it.cropName }))
            }
            val hasNone = all.isEmpty()
            val empty = if (rows.isEmpty() && !hasNone) {
                ListEmptyState.resolve(
                    hidingCompleted = !options.showCompleted,
                    matchesWithCompleted = shown(showCompleted = true).isNotEmpty(),
                    filtersActive = query.isActive,
                )
            } else {
                null
            }
            return PlantingsState(
                isLoaded = true, farmId = farmId, rows = rows, emptyState = empty, hasNone = hasNone, options = options,
                search = searchText,
            )
        }
    }
}
