package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * The fish pond models (ASV-258): iOS `FishPondRow`, `MyPondRow`, `FishPondCatalog`
 * (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasRows.swift:200-323` at `034ccf35`) and `FishPondsRootViewModel`,
 * `PondListViewModel`, `FishPondDetailViewModel` (`ExtrasViewModels.swift:335-542`), over the ASV-256 table and
 * [ExtrasProgress] and the ASV-241 tracker list. Screens are ASV-261's. One pond per species (iOS known limit).
 */

// MARK: - Rows

/** One fish in the pond lookup (iOS `FishPondRow`): its quests' populations. A reference row: no box, never hidden. */
data class FishPondFishRow(
    /** [FishPondRow.id]. */
    override val id: String,
    override val title: String,
    /** "Quests at 3, 5 and 7", "Quest at 5" or "No quests". */
    override val subtitle: String,
    override val inGameOrder: Int,
    /** "Legendary", "In my ponds", or both joined by " · ". */
    override val badge: String?,
) : TrackerRow {
    override val isCompleted: Boolean get() = false
    override val isToggleable: Boolean get() = false
}

/** One of the farm's ponds (iOS `MyPondRow`): its capacity and the quest open at it. */
data class MyPondRow(
    override val id: String,
    override val title: String,
    /** "Capacity 3 · Quest, one of: Coral ×3, …" or "Capacity 10 · No quest open". */
    override val subtitle: String,
    override val inGameOrder: Int,
    /** iOS R28 "capacity gate": true while a quest is open at the pond's capacity. */
    override val relevantNow: Boolean,
) : TrackerRow {
    override val isCompleted: Boolean get() = false
    override val isToggleable: Boolean get() = false
}

// MARK: - Catalog

/**
 * The ponds table with the farm's ponds ([capacities], pond id → capacity) as one read: iOS `FishPondCatalog`. Names
 * come from [items] (the fish's item name, else the row's; an item's name, else its id).
 */
class FishPondCatalog(
    val ponds: List<FishPondRow>,
    val capacities: Map<String, Int>,
    private val items: ItemGraph? = null,
) {
    fun pond(id: String): FishPondRow? = ponds.firstOrNull { it.id == id }

    /** The farm's pond of [pondId]: its capacity, null when there is none. */
    fun capacity(pondId: String): Int? = capacities[pondId]

    fun name(pond: FishPondRow): String = items?.item(pond.fishItemId)?.name ?: pond.name

    fun itemName(id: String): String = items?.item(id)?.name ?: id

    /** "Coral ×3". */
    fun optionText(option: FishPondGateOption): String =
        ExtrasStrings.quantity(itemName(option.itemId), option.minQuantity, option.maxQuantity)

    /** "Coral ×3, Sea Urchin, …": a gate's options, as [oneOfLine] and a pond's quest line name them. */
    fun optionsList(gate: FishPondGate): String = gate.options.joinToString(", ") { optionText(it) }

    /** "One of: Coral ×3, Sea Urchin, …". */
    fun oneOfLine(gate: FishPondGate): String = tr("One of: %@", optionsList(gate))

    /** Every fish, in the table's order (iOS `fishRows`). */
    fun fishRows(): List<FishPondFishRow> = ponds.map { pond ->
        val badges = listOfNotNull(
            LEGENDARY_BADGE.takeIf { pond.legendary },
            OWNED_BADGE.takeIf { capacity(pond.id) != null },
        )
        FishPondFishRow(
            id = pond.id,
            title = name(pond),
            subtitle = gatesLine(pond),
            inGameOrder = pond.inGameOrder,
            badge = badges.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        )
    }

    /** The ponds the farm has, in the table's order (iOS `myPondRows`). */
    fun myPondRows(): List<MyPondRow> = ponds.mapNotNull { pond ->
        val capacity = capacity(pond.id) ?: return@mapNotNull null
        val gate = nextGate(pond, capacity)
        val quest = gate?.let { tr("Quest, one of: %@", optionsList(it)) } ?: NO_QUEST_OPEN
        MyPondRow(pond.id, name(pond), "${capacityText(capacity)} · $quest", pond.inGameOrder, relevantNow = gate != null)
    }

    /** How many ponds the farm has. */
    val myPondCount: Int get() = ponds.count { capacity(it.id) != null }

    companion object {
        val LEGENDARY_BADGE: String get() = tr("Legendary")
        val OWNED_BADGE: String get() = tr("In my ponds")
        val NO_QUEST_OPEN: String get() = tr("No quest open")

        /**
         * The capacities a pond of this fish can have: 1, each gate population and the max, ascending, once each.
         * Goby (gates 3/5/7, max 10): 1/3/5/7/10; a legendary fish: 1.
         */
        fun capacities(pond: FishPondRow): List<Int> =
            (listOf(1) + pond.gates.map { it.population } + pond.maxCapacity).toSortedSet().toList()

        /** The capacity a newly added pond starts at: the fish's initial capacity, snapped into [capacities]. */
        fun startingCapacity(pond: FishPondRow): Int = snap(pond.initialCapacity, capacities(pond))

        /** The nearest allowed capacity at or below [value] (else the smallest; 1 when [allowed] is empty). */
        fun snap(value: Int, allowed: List<Int>): Int = allowed.lastOrNull { it <= value } ?: allowed.firstOrNull() ?: 1

        /** iOS gate G2: the quest open at [capacity] is the gate whose population equals it; none at max or between. */
        fun nextGate(pond: FishPondRow, capacity: Int): FishPondGate? = pond.gate(atCapacity = capacity)

        /** "Quests at 3, 5 and 7", "Quest at 5" or "No quests". */
        fun gatesLine(pond: FishPondRow): String {
            val populations = pond.gates.map { it.population.toString() }
            return when (populations.size) {
                0 -> tr("No quests")
                1 -> tr("Quest at %@", populations[0])
                else -> tr("Quests at %@", ExtrasStrings.and(populations))
            }
        }

        /** "Capacity 5" (iOS interpolates `String(n)`: no grouping). */
        fun capacityText(capacity: Int): String = tr("Capacity %@", capacity)
    }
}

// MARK: - Source

/**
 * What the pond models read: the table, the current farm's [ExtrasProgress] and the item graph. Every model reads
 * [catalogs]; every write goes through [write]: the farm's process-wide lock ([lockFor]), the same [ExtrasProgress] the
 * models observe, and a fresh read of it inside the lock to guard the write, so a fast double tap never acts on a read
 * the first tap made stale.
 *
 * **Scope.** [scope] keeps [progress] shared (eagerly, replaying the latest farm) for as long as it lives. One source
 * serves one Fish Ponds screen group: the root, both lists and every pond page opened above them read and write through
 * it (ASV-261 keeps it in the group's nested-graph entry, `rememberFishPondSource`, whose holder's `viewModelScope` is
 * [scope]). The lock is not the instance's: two sources over the same farm (a group on another tab, DECISIONS A18)
 * share it, so they never interleave a step. Cancelling [scope] stops [progress]; the source is then not used again.
 * The models' own scopes (a page's, a list's) only collect from it and may be shorter.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FishPondSource(
    val ponds: List<FishPondRow>,
    progress: Flow<ExtrasProgress?>,
    scope: CoroutineScope,
    val items: ItemGraph? = null,
) {
    /** The current farm's progress (null with no farm): one instance per farm, shared by reads and writes. */
    val progress: SharedFlow<ExtrasProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The catalog as the farm and its ponds change; with no farm there is no pond. */
    fun catalogs(): Flow<FishPondCatalog> = progress
        .flatMapLatest { it?.capacities() ?: flowOf(emptyMap()) }
        .map { FishPondCatalog(ponds, it, items) }

    /** One write on the current farm, guarded by a fresh read under the farm's lock ([lockFor]); nothing with no farm. */
    suspend fun write(action: suspend (ExtrasProgress, FishPondCatalog) -> Unit) {
        val current = progress.first() ?: return
        lockFor(current.farmId).withLock {
            action(current, FishPondCatalog(ponds, current.capacities().first(), items))
        }
    }

    companion object {
        /**
         * One lock per farm, kept for as long as the process runs (the `SkillsProgress.lockFor` shape). Keyed on the farm
         * alone: `fishPond` is shared ([ProgressScope]), one set of rows per farm whoever is viewed.
         */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every [FishPondSource] on farm [farmId] writes under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /** Over [store]'s current farm as [playerId] sees it: a farm switch re-reads its ponds. */
        fun forCurrentFarm(
            ponds: List<FishPondRow>,
            store: FarmStore,
            scope: CoroutineScope,
            items: ItemGraph? = null,
            playerId: String = ProgressScope.HOST,
        ): FishPondSource = FishPondSource(
            ponds = ponds,
            progress = store.currentFarm().map { it?.id }.distinctUntilChanged()
                .map { id -> id?.let { ExtrasProgress(store, it, playerId) } },
            scope = scope,
            items = items,
        )

        /** [forCurrentFarm] with the bundled table and item graph. Throws when either fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            playerId: String = ProgressScope.HOST,
        ): FishPondSource =
            forCurrentFarm(ExtrasTables(guideData).fishPonds(), store, scope, guideData.itemGraph(), playerId)
    }
}

// MARK: - Root

/** The two pond lists (iOS `ExtrasFeatureFactory.PondDestination`). */
enum class PondDestination { MY_PONDS, FISH }

/** One row of the Fish Ponds root (iOS `FishPondsRootViewModel.Row`). */
data class FishPondsRootRow(
    val destination: PondDestination,
    /** The stable English name: the row's identity, never localized (iOS SVG-538, R51). */
    val key: String,
    val title: String,
    val subtitle: String,
) {
    val id: String get() = key
}

/**
 * The Fish Ponds root: "My ponds" with the farm's count, then "Fish" (iOS `FishPondsRootViewModel`,
 * `ExtrasViewModels.swift:335-376`). Writes nothing. The host wires [openDestination].
 */
class FishPondsRootModel(private val source: FishPondSource, scope: CoroutineScope) {

    /** Where the host pushes a list. */
    var openDestination: ((PondDestination) -> Unit)? = null

    /** Empty until the farm's ponds have been read once. */
    val rows: StateFlow<List<FishPondsRootRow>> =
        source.catalogs().map { rows(it) }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, emptyList())

    fun open(row: FishPondsRootRow) {
        openDestination?.invoke(row.destination)
    }

    companion object {
        val MY_PONDS_TITLE: String get() = tr("My ponds")
        val FISH_TITLE: String get() = tr("Fish")

        /** "No ponds yet", "1 pond", "3 ponds". */
        fun pondCount(count: Int): String = when (count) {
            0 -> tr("No ponds yet")
            else -> trn(count, "%lld pond", "%lld ponds")
        }

        /** "73 fish". */
        fun fishCount(count: Int): String = tr("%@ fish", count)

        fun rows(catalog: FishPondCatalog): List<FishPondsRootRow> = listOf(
            FishPondsRootRow(PondDestination.MY_PONDS, "My ponds", MY_PONDS_TITLE, pondCount(catalog.myPondCount)),
            FishPondsRootRow(PondDestination.FISH, "Fish", FISH_TITLE, fishCount(catalog.ponds.size)),
        )
    }
}

// MARK: - Lists

/** One snapshot of a pond list: iOS `PondListViewModel` after `reload()`. */
data class PondListState(
    /** False until the farm's ponds have been read once. */
    val isLoaded: Boolean = false,
    /** Every fish, in the table's order. */
    val fishRows: List<FishPondFishRow> = emptyList(),
    /** The farm's ponds, in the table's order. */
    val pondRows: List<MyPondRow> = emptyList(),
    /** This list's rows as the search and the saved choices leave them. */
    val visibleRows: List<TrackerRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** The pinned card on an empty "My ponds" ([PondListModel.NO_PONDS_NOTE]). */
    val showsNoPondsNote: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/**
 * One of the two pond lists on the tracker list, neither with boxes, a progress plank or a "Completed" section (iOS
 * `PondListViewModel`, `ExtrasViewModels.swift:387-438`):
 * - [PondDestination.FISH]: [FISH_LIST_ID], "Search fish": every fish, a reference; `relevantNow` null, so the filter
 *   never hides a fish.
 * - [PondDestination.MY_PONDS]: [MY_PONDS_LIST_ID], "Search ponds": the farm's ponds; Relevant now = a quest is open.
 *
 * Both save sort and "Relevant now". Nothing here writes the store. The host wires [openDetail].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PondListModel(
    val kind: PondDestination,
    private val source: FishPondSource,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    /** The search field's text ([placeholder]). */
    val search = MutableStateFlow("")

    val title: String get() = if (kind == PondDestination.FISH) FishPondsRootModel.FISH_TITLE else FishPondsRootModel.MY_PONDS_TITLE
    val listId: String get() = if (kind == PondDestination.FISH) FISH_LIST_ID else MY_PONDS_LIST_ID
    val placeholder: String get() = if (kind == PondDestination.FISH) FISH_PLACEHOLDER else MY_PONDS_PLACEHOLDER

    /** Sort and "Relevant now" (while some row has a relevance), saved under [listId]; no Completed section. */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = listId,
        store = displayOptions,
        rows = { rows(state.value) },
        showsCompletedSection = false,
    )

    /** Where the host pushes a fish's pond page. */
    var openDetail: ((String) -> Unit)? = null

    val state: StateFlow<PondListState> =
        combine(source.catalogs(), menu.options, search) { catalog, options, text -> state(catalog, options, text) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, PondListState())

    /** A row: the fish's pond page; nothing for an id the table does not hold. */
    fun open(id: String) {
        if (source.ponds.none { it.id == id }) return
        openDetail?.invoke(id)
    }

    /** The empty state's way out: a display-choice change, never a write. */
    fun resolve(empty: ListEmptyState) {
        val wayOut = trackerResolve(empty, search.value)
        wayOut.take(menu = menu, clearSearch = { search.value = "" })
    }

    private fun rows(state: PondListState): List<TrackerRow> =
        if (kind == PondDestination.FISH) state.fishRows else state.pondRows

    private fun state(catalog: FishPondCatalog, options: ListDisplayOptions, text: String): PondListState {
        val fishRows = catalog.fishRows()
        val pondRows = catalog.myPondRows()
        val rows: List<TrackerRow> = if (kind == PondDestination.FISH) fishRows else pondRows
        val rules = TrackerListRules(options)
        return PondListState(
            isLoaded = true,
            fishRows = fishRows,
            pondRows = pondRows,
            visibleRows = rules.visibleRows(rows, text),
            emptyState = rules.emptyState(rows, text),
            showsNoPondsNote = kind == PondDestination.MY_PONDS && pondRows.isEmpty(),
            options = options,
            search = text,
        )
    }

    companion object {
        /** Saved list ids. Persisted: never change them (iOS R24). */
        const val FISH_LIST_ID: String = "extras.fishPonds"
        const val MY_PONDS_LIST_ID: String = "extras.myPonds"

        val FISH_PLACEHOLDER: String get() = tr("Search fish")
        val MY_PONDS_PLACEHOLDER: String get() = tr("Search ponds")

        val NO_PONDS_NOTE: String get() = tr("No ponds yet. Open a fish under Fish and tap \"Add to my ponds\".")
    }
}

// MARK: - Pond page

/** One snapshot of a pond page: iOS `FishPondDetailViewModel`'s published values after `reload()`. */
data class FishPondDetailState(
    /** False until the farm's ponds have been read once. */
    val isLoaded: Boolean = false,
    /** Null: the farm has no pond of this fish. */
    val capacity: Int? = null,
    /** The quest open at [capacity] ("Quest at this capacity: one of"); null when none or no pond. */
    val openQuest: ExtrasItemGroup? = null,
) {
    /** "Capacity 5"; empty with no pond. */
    val capacityText: String get() = capacity?.let(FishPondCatalog::capacityText) ?: ""

    /** With a pond and no quest open, the page says [FishPondDetailModel.NO_QUEST_NOTE]. */
    val showsNoQuestNote: Boolean get() = capacity != null && openQuest == null
}

/**
 * A fish's pond page: the farm's pond of it (add, capacity, remove), the quest open at its capacity, every quest by
 * population, and the produce (iOS `FishPondDetailViewModel`, `ExtrasViewModels.swift:444-542`). Add, the capacity
 * step and remove are edits (`setValue` through [ExtrasProgress.setCapacity]), never check-offs; each is guarded by a
 * fresh read and followed by a re-read. Made through [of]: null for an unknown pond id. The host wires [openItem].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FishPondDetailModel private constructor(
    private val pond: FishPondRow,
    val title: String,
    /** Every quest, "At N fish: one of", by population. */
    val gates: List<ExtrasItemGroup>,
    /** "Produce"; null when the fish has none. */
    val produce: ExtrasItemGroup?,
    private val names: FishPondCatalog,
    private val source: FishPondSource,
    scope: CoroutineScope,
) {
    val pondId: String get() = pond.id

    /** Every capacity a pond of this fish can have, ascending. */
    val capacities: List<Int> = FishPondCatalog.capacities(pond)

    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    private val reads = MutableStateFlow(0)

    val state: StateFlow<FishPondDetailState> =
        reads.flatMapLatest { source.catalogs() }
            .map { state(it.capacity(pond.id)) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, FishPondDetailState())

    /** Adds the pond at the fish's starting capacity (an edit); nothing when a fresh read already has one. */
    suspend fun addPond() = written { progress, catalog ->
        if (catalog.capacity(pond.id) == null) progress.setCapacity(pond.id, FishPondCatalog.startingCapacity(pond))
    }

    /** Moves the capacity one allowed step up or down (an edit); nothing past either end or with no pond. */
    suspend fun step(up: Boolean) = written { progress, catalog ->
        val capacity = catalog.capacity(pond.id) ?: return@written
        val index = capacities.indexOf(FishPondCatalog.snap(capacity, capacities))
        val next = index + if (up) 1 else -1
        if (index >= 0 && next in capacities.indices) progress.setCapacity(pond.id, capacities[next])
    }

    /** Removes the pond (an edit); nothing when a fresh read has none. */
    suspend fun removePond() = written { progress, catalog ->
        if (catalog.capacity(pond.id) != null) progress.setCapacity(pond.id, null)
    }

    fun open(line: ExtrasItemLine) {
        line.itemId?.let { openItem?.invoke(it) }
    }

    private suspend fun written(action: suspend (ExtrasProgress, FishPondCatalog) -> Unit) {
        source.write(action)
        reads.value += 1
    }

    private fun state(capacity: Int?): FishPondDetailState = FishPondDetailState(
        isLoaded = true,
        capacity = capacity,
        openQuest = capacity?.let { FishPondCatalog.nextGate(pond, it) }?.let { group(it, OPEN_QUEST_TITLE, names) },
    )

    companion object {
        val ADD_TITLE: String get() = tr("Add to my ponds")
        val REMOVE_TITLE: String get() = tr("Remove from my ponds")
        val CAPACITY_NAME: String get() = tr("Pond capacity")
        val QUESTS_TITLE: String get() = tr("Quests")
        val PRODUCE_TITLE: String get() = tr("Produce")
        val OPEN_QUEST_TITLE: String get() = tr("Quest at this capacity: one of")
        val NO_QUEST_NOTE: String get() = tr("No quest is open at this capacity.")
        val ONE_POND_NOTE: String get() = tr("One pond per fish is tracked.")

        /** "At 3 fish: one of". */
        fun gateTitle(population: Int): String = tr("At %@ fish: one of", population)

        /** "From 1 fish", or "From 1 fish, when the first roll fails" for a legendary pond's second roll. */
        fun produceNote(produce: FishPondProduce): String =
            if (produce.fallback) {
                tr("From %@ fish, when the first roll fails", produce.minPopulation)
            } else {
                tr("From %@ fish", produce.minPopulation)
            }

        internal fun group(gate: FishPondGate, title: String, names: FishPondCatalog): ExtrasItemGroup =
            ExtrasItemGroup(
                id = "gate.${gate.population}",
                title = title,
                lines = gate.options.map { option ->
                    ExtrasItemLine("gate.${gate.population}.${option.itemId}", names.optionText(option), null, option.itemId)
                },
            )

        /** The page for [pondId] over [source]; null when the table does not hold it. */
        fun of(pondId: String, source: FishPondSource, scope: CoroutineScope): FishPondDetailModel? {
            val pond = source.ponds.firstOrNull { it.id == pondId } ?: return null
            // Names only: a catalog over the table answers them whatever the farm's ponds.
            val names = FishPondCatalog(source.ponds, emptyMap(), source.items)
            val produceLines = pond.produce.mapIndexed { index, produce ->
                ExtrasItemLine(
                    id = "produce.$index.${produce.itemId}",
                    title = ExtrasStrings.quantity(names.itemName(produce.itemId), produce.minQuantity, produce.maxQuantity),
                    subtitle = produceNote(produce),
                    itemId = produce.itemId,
                )
            }
            return FishPondDetailModel(
                pond = pond,
                title = names.name(pond),
                gates = pond.gates.map { group(it, gateTitle(it.population), names) },
                produce = produceLines.takeIf { it.isNotEmpty() }?.let { ExtrasItemGroup("produce", PRODUCE_TITLE, it) },
                names = names,
                source = source,
                scope = scope,
            )
        }
    }
}
