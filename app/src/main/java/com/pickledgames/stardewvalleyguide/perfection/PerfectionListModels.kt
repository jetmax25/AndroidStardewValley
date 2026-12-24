package com.pickledgames.stardewvalleyguide.perfection

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * ASV-319: Perfection's own checklists, the Stardrops (7) and the Shipping collection (154), on the tracker list
 * rules (`ui/design/TrackerList.kt`): ports of iOS `PerfectionLists.swift` (`PerfectionLists`, `StardropRow`,
 * `ShippingRow`, `PerfectionListCatalog`, `StardropsListViewModel`, `ShippingListViewModel`) at `034ccf35`. Completion,
 * the computed stardrops and the doable-now rule are ASV-317's (`StardropProgress`, `ShippedProgress`,
 * `PerfectionDoableNow`) over ASV-309's counts: these lists read them and restate no rule. The screens are ASV-321's.
 *
 * - Stardrops (iOS G4, G8): a row the farm cannot get today is not relevant now and has no box, unless it is done or
 *   ticked. A computed stardrop (museum collection, Master Angler) is done with no box, badge "Computed", trailing
 *   "Done": unticking it by hand would contradict the farm's own progress.
 * - Shipping (iOS G4, D4): an island-only row on a farm without Ginger Island is not relevant and has no box unless
 *   shipped. A row out of season keeps its box (a crop kept in a chest ships any day); only "Relevant now" hides it.
 * - The only writes are the boxes, check-offs through the [PerfectionListTrackers] the screen group hands in (DECISIONS
 *   A14: ASV-321 delegates them to its `PerfectionSource`), never a tracker of the models' own.
 * - A box's guard is a read then a write: the models own the lock ([PerfectionListModels.toggleLock]), so a double tap
 *   on a row whose box exists only because it is ticked unticks it once and stops (iOS runs both on the main actor).
 */

/** One stardrop row (iOS `StardropRow`, `PerfectionLists.swift:44-60`). */
data class StardropTrackerRow(
    /** [StardropRow.id], the [PerfectionTrackers.STARDROP] domain's id. */
    override val id: String,
    override val title: String,
    /** The row's `source`. */
    override val subtitle: String?,
    /** Ticked or computed ([StardropStatus.done]). */
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    /** Doable today, or done. */
    override val relevantNow: Boolean,
    /** A box only when it can be had today or is ticked by hand; never on a computed row. */
    override val isToggleable: Boolean,
    /** [PerfectionListModels.COMPUTED_BADGE] on a computed row. */
    override val badge: String?,
    /** [PerfectionListModels.DONE_TEXT] on a computed row. */
    override val trailingText: String?,
) : TrackerRow

/**
 * One shipping-collection row (iOS `ShippingRow`, `PerfectionLists.swift:62-74`): the item's name, its seasons / "Ginger
 * Island" / "Any flavour", and its item when the item graph holds it (an `(UNSOURCED)` id is text, never a link).
 */
data class ShippingTrackerRow(
    /** [ShippingRow.id], the [PerfectionTrackers.SHIPPED] domain's id. */
    override val id: String,
    override val title: String,
    override val subtitle: String?,
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    /** Doable today (island, season), or shipped. */
    override val relevantNow: Boolean,
    /** Shipped, or not island-only, or the farm has Ginger Island. */
    override val isToggleable: Boolean,
    override val linkedItemId: String?,
) : TrackerRow

/**
 * One read of what both lists draw from, for the current farm: the ticked stardrops and shipped slots (ASV-317's
 * domains), the farm's context and spouse (the doable-now rule), and ASV-309's museum and fish counts (the computed
 * stardrops and Krobus's gate). With no farm: nothing ticked, a new farm's context, no counts.
 */
data class PerfectionListSnapshot(
    val context: FarmContext = FarmContext.NEW_FARM_DEFAULT,
    val stardropTicked: Set<String> = emptySet(),
    val shipped: Set<String> = emptySet(),
    val spouseId: String? = null,
    /** [PerfectionCounting.museumDonations]; null with an empty table. */
    val museum: ProgressCount? = null,
    /** [PerfectionCounting.fishCaught]; null with an empty table. */
    val fish: ProgressCount? = null,
) {
    /** Master Angler's condition: every fish Perfection counts is caught (iOS `fishCount()?.isComplete ?? false`). */
    val allFishCaught: Boolean get() = fish?.isComplete == true

    /** Today's doable-now rule for this farm (iOS `PerfectionProviders.doableNow`). */
    fun doableNow(festivals: List<FestivalRow>): PerfectionDoableNow =
        PerfectionDoableNow(context, spouseId, museum?.completed ?: 0, festivals)

    /** The row's hand-ticked, computed and done (iOS `StardropProgress.isManual` / `isComputed`). */
    fun status(row: StardropRow): StardropStatus =
        StardropProgress.status(row, stardropTicked, museum?.completed ?: 0, museum?.total ?: 0, allFishCaught)

    companion object {
        /** Farm [farmId] as [playerId] sees it, re-read on every write to a domain it reads. */
        fun observe(
            store: FarmStore,
            guideData: GuideData,
            farmId: Long,
            playerId: String = ProgressScope.HOST,
        ): Flow<PerfectionListSnapshot> {
            val counting = PerfectionCounting(store, guideData, playerId)
            val context = store.farms()
                .map { farms -> farms.firstOrNull { it.id == farmId }?.context ?: FarmContext.NEW_FARM_DEFAULT }
                .distinctUntilChanged()
            val ticks = combine(
                StardropProgress(store, farmId, playerId).handTickedIds(),
                ShippedProgress(store, farmId, playerId).shippedIds(),
                FriendshipProgress.readOnly(store, farmId, playerId).spouseId(),
            ) { ticked, shipped, spouse -> Triple(ticked, shipped, spouse) }
            val counts = combine(counting.museumDonations(farmId), counting.fishCaught(farmId)) { m, f -> m to f }
            return combine(context, ticks, counts) { farmContext, (ticked, shipped, spouse), (museum, fish) ->
                PerfectionListSnapshot(farmContext, ticked, shipped, spouse, museum, fish)
            }.distinctUntilChanged()
        }

        /** [observe] over [store]'s current farm: a farm switch reads the other farm. */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun forCurrentFarm(
            store: FarmStore,
            guideData: GuideData,
            playerId: String = ProgressScope.HOST,
        ): Flow<PerfectionListSnapshot> = store.currentFarm().map { it?.id }.distinctUntilChanged()
            .flatMapLatest { id -> id?.let { observe(store, guideData, it, playerId) } ?: flowOf(PerfectionListSnapshot()) }
    }
}

/**
 * The trackers the two lists read and write: the Perfection screen group hands them in (DECISIONS A14), so a tick on a
 * list and the Perfection screen's counts come from one place. The models hold no tracker of their own.
 *
 * ASV-321's adapter: [toggleStardrop] and [toggleShipped] delegate 1:1 to `PerfectionSource`'s; [snapshots] is one
 * [PerfectionListSnapshot.forCurrentFarm] flow built in the group's holder (shared in its scope), since the source
 * exposes no spouse or museum count; [snapshot] is a fresh `forCurrentFarm(…).first()`. The trackers need no lock:
 * the models hold [PerfectionListModels.toggleLock] around the guard and the write.
 */
interface PerfectionListTrackers {
    /** The current farm's [PerfectionListSnapshot] as it changes (e.g. [PerfectionListSnapshot.forCurrentFarm]). */
    fun snapshots(): Flow<PerfectionListSnapshot>

    /** A fresh read of the current farm from the store, never a replayed value: the box's guard reads it. */
    suspend fun snapshot(): PerfectionListSnapshot

    /** Flips stardrop [id]'s hand tick on the current farm (a check-off); nothing with no farm. */
    suspend fun toggleStardrop(id: String)

    /** Flips shipping slot [id] on the current farm (a check-off); nothing with no farm. */
    suspend fun toggleShipped(id: String)
}

/** The tables the two lists draw: the stardrops, the shipping collection, the festivals, and the item graph's ids. */
data class PerfectionListData(
    val stardrops: List<StardropRow>,
    val shipping: List<ShippingRow>,
    val festivals: List<FestivalRow>,
    /** Whether the item graph holds the id: only then does a shipping row link it. */
    val holdsItem: (String) -> Boolean,
) {
    companion object {
        /** The bundled tables and item graph. Throws when any of them fails to load. */
        suspend fun load(guideData: GuideData): PerfectionListData {
            val tables = PerfectionTables(guideData)
            val items = guideData.itemGraph()
            return PerfectionListData(
                tables.stardrops(), tables.shippingCollection(), guideData.festivals().rows,
            ) { id -> items.item(id) != null }
        }
    }
}

/** One snapshot of a Perfection list: iOS `reload()` plus `visibleRows` and the plank. */
data class PerfectionListState<R : TrackerRow>(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** Every row, in-game order. */
    val rows: List<R> = emptyList(),
    /** [rows] as the search, hide-completed, "Relevant now" and the sort leave them. */
    val visibleRows: List<R> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Stardrops, 0 of 7" / "Shipped, 3 of 154". */
    val progress: StardewPlankForm.Progress? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): R? = rows.firstOrNull { it.id == id }
}

/** The two lists' fixed names (iOS `PerfectionLists`, `PerfectionLists.swift:25-40`). */
object PerfectionListModels {
    /**
     * Serializes every box's guard and write across both lists and every instance (as `FriendshipProgress.giftLock`):
     * the guard reads a fresh [PerfectionListTrackers.snapshot] inside it, so a second tap sees the first one's write.
     */
    internal val toggleLock = Mutex()

    /** A computed stardrop's badge (as Achievements' computed rows say it). */
    val COMPUTED_BADGE: String get() = tr("Computed")

    /** A computed stardrop's trailing word: it is done, with no box. */
    val DONE_TEXT: String get() = trc("PerfectionFeature", "Done")

    val ISLAND_TEXT: String get() = tr("Ginger Island")
    val ANY_FLAVOR_TEXT: String get() = tr("Any flavour")

    /** iOS `stardropRows`, in-game order. */
    fun stardropRows(data: PerfectionListData, snapshot: PerfectionListSnapshot): List<StardropTrackerRow> {
        val doable = snapshot.doableNow(data.festivals)
        return data.stardrops.sortedBy { it.inGameOrder }.map { stardrop ->
            val status = snapshot.status(stardrop)
            val canGet = doable.isDoable(stardrop)
            StardropTrackerRow(
                id = stardrop.id,
                title = stardrop.name,
                subtitle = stardrop.source,
                isCompleted = status.done,
                inGameOrder = stardrop.inGameOrder,
                relevantNow = canGet || status.done,
                isToggleable = !status.computed && (canGet || status.handTicked),
                badge = if (status.computed) COMPUTED_BADGE else null,
                trailingText = if (status.computed) DONE_TEXT else null,
            )
        }
    }

    /** iOS `shippingRows`, in-game order. */
    fun shippingRows(data: PerfectionListData, snapshot: PerfectionListSnapshot): List<ShippingTrackerRow> {
        val doable = snapshot.doableNow(data.festivals)
        val island = snapshot.context.gingerIslandUnlocked
        return data.shipping.sortedBy { it.inGameOrder }.map { row ->
            val done = row.id in snapshot.shipped
            ShippingTrackerRow(
                id = row.id,
                title = row.name,
                subtitle = shippingSubtitle(row),
                isCompleted = done,
                inGameOrder = row.inGameOrder,
                relevantNow = doable.isDoable(row) || done,
                isToggleable = done || !row.islandOnly || island,
                linkedItemId = row.itemId.takeIf(data.holdsItem),
            )
        }
    }

    /** "Spring, Summer", "Ginger Island", "Any flavour", joined " · "; null when none applies (iOS `subtitle`). */
    fun shippingSubtitle(row: ShippingRow): String? {
        val parts = buildList {
            if (row.seasons.isNotEmpty()) add(row.seasons.joinToString(", ") { it.displayName })
            if (row.islandOnly) add(ISLAND_TEXT)
            if (row.anyFlavor) add(ANY_FLAVOR_TEXT)
        }
        return if (parts.isEmpty()) null else parts.joinToString(" · ")
    }

    internal fun <R : TrackerRow> state(
        rows: List<R>,
        progressTitle: String,
        options: ListDisplayOptions,
        searchText: String,
    ): PerfectionListState<R> {
        val rules = TrackerListRules(options)
        return PerfectionListState(
            isLoaded = true,
            rows = rows,
            visibleRows = rules.visibleRows(rows, searchText),
            emptyState = rules.emptyState(rows, searchText),
            progress = TrackerListRules.progress(rows, progressTitle),
            options = options,
            search = searchText,
        )
    }
}

/**
 * The Stardrops checklist (iOS `StardropsListViewModel`, `PerfectionLists.swift:130-178`). Saved under [LIST_ID]: sort,
 * show-completed and "Relevant now"; the search is session state. The only write is a row's box ([toggle]), ignored
 * while the box is not drawn.
 */
class StardropsListModel(
    private val data: PerfectionListData,
    private val trackers: PerfectionListTrackers,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Sort, Completed, "Relevant now" (saved under [LIST_ID]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(listId = LIST_ID, store = displayOptions, rows = { state.value.rows })

    val state: StateFlow<PerfectionListState<StardropTrackerRow>> =
        combine(trackers.snapshots(), menu.options, search) { snapshot, options, text ->
            PerfectionListModels.state(PerfectionListModels.stardropRows(data, snapshot), PROGRESS_TITLE, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, PerfectionListState())

    /**
     * The row's box: the hand-ticked flag, a check-off. Under [PerfectionListModels.toggleLock], on a fresh read, a row
     * with no box (not doable and not ticked, or computed) does nothing.
     */
    suspend fun toggle(id: String) {
        PerfectionListModels.toggleLock.withLock {
            val snapshot = trackers.snapshot()
            if (PerfectionListModels.stardropRows(data, snapshot).firstOrNull { it.id == id }?.isToggleable == true) {
                trackers.toggleStardrop(id)
            }
        }
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R24). */
        const val LIST_ID: String = "perfection.stardrops"

        val PLACEHOLDER: String get() = tr("Search stardrops")

        val SCREEN_TITLE: String get() = tr("Stardrops")

        /** The progress plank: "Stardrops, 3 of 7". */
        val PROGRESS_TITLE: String get() = tr("Stardrops")
    }
}

/**
 * The Shipping collection checklist (iOS `ShippingListViewModel`, `PerfectionLists.swift:180-231`). Saved under
 * [LIST_ID]: sort, show-completed and "Relevant now"; the search is session state. The only write is a row's box
 * ([toggle]), ignored while the box is not drawn. A row with an item opens it through [openItem].
 */
class ShippingListModel(
    private val data: PerfectionListData,
    private val trackers: PerfectionListTrackers,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's scope: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Where the host opens an item's detail (iOS `dependencies.openItem`). */
    var openItem: ((String) -> Unit)? = null

    /** Sort, Completed, "Relevant now" (saved under [LIST_ID]). */
    val menu: ListDisplayOptionsMenu = trackerMenu(listId = LIST_ID, store = displayOptions, rows = { state.value.rows })

    val state: StateFlow<PerfectionListState<ShippingTrackerRow>> =
        combine(trackers.snapshots(), menu.options, search) { snapshot, options, text ->
            PerfectionListModels.state(PerfectionListModels.shippingRows(data, snapshot), PROGRESS_TITLE, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, PerfectionListState())

    /**
     * The row's box: the `shipped` flag, a check-off. Under [PerfectionListModels.toggleLock], on a fresh read, an
     * island-only row without the island, not shipped, does nothing.
     */
    suspend fun toggle(id: String) {
        PerfectionListModels.toggleLock.withLock {
            val snapshot = trackers.snapshot()
            if (PerfectionListModels.shippingRows(data, snapshot).firstOrNull { it.id == id }?.isToggleable == true) {
                trackers.toggleShipped(id)
            }
        }
    }

    /** The row's item ([ShippingTrackerRow.linkedItemId]), through the host's one opener. */
    fun openLinkedItem(itemId: String) {
        openItem?.invoke(itemId)
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R24). */
        const val LIST_ID: String = "perfection.shipping"

        val PLACEHOLDER: String get() = tr("Search shipped items")

        val SCREEN_TITLE: String get() = tr("Shipping Collection")

        /** The progress plank: "Shipped, 3 of 154". */
        val PROGRESS_TITLE: String get() = trc("PerfectionFeature", "Shipped")
    }
}
