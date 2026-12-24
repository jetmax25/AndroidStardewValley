package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.quests.QuestsDomains
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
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
 * The raccoon request models (ASV-257): iOS `RaccoonRow`, `RaccoonCatalog` (`Packages/ExtrasFeature/Sources/
 * ExtrasFeature/ExtrasRows.swift:105-195` at `034ccf35`), `RaccoonListViewModel`, `ExtrasItemLine` / `ExtrasItemGroup`
 * and `RaccoonRequestDetailViewModel` (`ExtrasViewModels.swift:167-329`) over the ASV-256 [ExtrasTables] /
 * [ExtrasProgress], the ASV-248 quest flag and the ASV-241 tracker list. Screens are ASV-260's.
 */

/** One raccoon request as the tracker list draws it (iOS `RaccoonRow`, gate G1). */
data class RaccoonTrackerRow(
    /** `"1"`…`"5"`. */
    override val id: String,
    override val title: String,
    /** What it asks for: the slots' labels. */
    override val subtitle: String?,
    /** Done on this farm ([ExtrasDomains.RACCOON_REQUEST]). */
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    /** Gate G1: only the next request once the Giant Stump is done. */
    override val relevantNow: Boolean?,
    /** A box only on the next request (once the stump is done) and on done ones. */
    override val isToggleable: Boolean,
    /** "After The Giant Stump" while the quest is not done. */
    override val badge: String?,
) : TrackerRow

/**
 * The requests table with one read of the farm's flags (iOS `RaccoonCatalog`): [doneRequestIds] and the quests **any**
 * player of the farm has finished ([doneQuestIds], for the Giant Stump gate: one player's done stump opens the requests
 * for all, iOS `anyPlayerHasCompleted`, `AppShellCoop.swift:182-192`; ASV-412). Pure: every write goes through
 * [RaccoonSource.write].
 */
class RaccoonCatalog(
    val requests: List<RaccoonRequestRow>,
    val doneRequestIds: Set<String> = emptySet(),
    val doneQuestIds: Set<String> = emptySet(),
    private val items: ItemGraph? = null,
) {
    fun request(id: String): RaccoonRequestRow? = requests.firstOrNull { it.id == id }

    /** The numbered requests, 1…5, in number order. */
    val numbered: List<RaccoonRequestRow> =
        requests.filter { it.kind == RaccoonRequestKind.REQUEST }.sortedBy { it.number ?: 0 }

    /** The quest the first request waits for (`"the-giant-stump"`), read from the table. */
    val stumpQuestId: String? get() = numbered.firstNotNullOfOrNull { it.questId }

    /** Gate G1: the Giant Stump quest is done on this farm by any player (a table with no quest has no gate). */
    val isStumpDone: Boolean get() = stumpQuestId?.let { it in doneQuestIds } ?: true

    fun isRequestDone(id: String): Boolean = id in doneRequestIds

    /** The lowest-numbered request not done: unticking 2 makes 2 the next again. */
    val next: RaccoonRequestRow? get() = numbered.firstOrNull { !isRequestDone(it.id) }

    /** The repeat row's card: "After request 5: <note>"; null when the table has none. */
    val repeatLine: String?
        get() = requests.firstOrNull { it.kind == RaccoonRequestKind.REPEAT }?.let { row ->
            row.note?.let { "$REPEAT_TITLE: $it" } ?: REPEAT_TITLE
        }

    fun title(request: RaccoonRequestRow): String = request.number?.let(::requestTitle) ?: REPEAT_TITLE

    fun isRelevantNow(request: RaccoonRequestRow): Boolean? {
        if (request.kind != RaccoonRequestKind.REQUEST) return null
        return isStumpDone && request.id == next?.id
    }

    /** The box: the next request once the stump is done, or a done request (so it can be unticked). Never the repeat. */
    fun isToggleable(request: RaccoonRequestRow): Boolean {
        if (request.kind != RaccoonRequestKind.REQUEST) return false
        if (isRequestDone(request.id)) return true
        return isStumpDone && request.id == next?.id
    }

    /** Requests 1…5 only: the repeat row is a pinned card, so the plank counts real requests. */
    fun rows(): List<RaccoonTrackerRow> = requests.filter { it.kind == RaccoonRequestKind.REQUEST }.map { request ->
        val done = isRequestDone(request.id)
        RaccoonTrackerRow(
            id = request.id,
            title = title(request),
            subtitle = request.slots.joinToString(" · ") { it.label },
            isCompleted = done,
            inGameOrder = request.inGameOrder,
            relevantNow = isRelevantNow(request),
            isToggleable = isToggleable(request),
            badge = if (!done && !isStumpDone) STUMP_BADGE else null,
        )
    }

    /** The item graph's name, else the id. */
    fun itemName(id: String): String = items?.item(id)?.name ?: id

    companion object {
        val STUMP_BADGE: String get() = tr("After The Giant Stump")
        val REPEAT_TITLE: String get() = tr("After request 5")

        /** "Request 3" (iOS interpolates `String(n)`). */
        fun requestTitle(number: Int): String = tr("Request %@", number)
    }
}

/**
 * The farm a [RaccoonSource] reads: its request flags (shared) and the quests any of its players has done
 * ([doneQuestIds], the stump gate: [ChecklistPlayer.completedByAnyPlayer], ASV-412). Each call of [doneQuestIds] reads
 * afresh, so a write's guard sees the store as it is now.
 */
class RaccoonFarm(val progress: ExtrasProgress, val doneQuestIds: () -> Flow<Set<String>>) {
    /** A farm whose stump gate reads [quests]' player alone (a single-player farm, as before sprint 6). */
    constructor(progress: ExtrasProgress, quests: QuestsProgress) : this(progress, quests::doneQuestIds)
}

/**
 * What the raccoon models read: the table, the current farm's [RaccoonFarm] and the item graph. Every model reads
 * [catalogs]; every write goes through [write]: the farm's process-wide lock ([lockFor]), the same [ExtrasProgress] the
 * models observe, and a fresh read of it inside the lock to guard the write, so a fast double tap never acts on a read
 * the first tap made stale, from this source or from another source of the same farm (a screen on another tab holds
 * its own, DECISIONS A18): a tick of 2 that runs after an untick of 1 is decided from a read made after that untick,
 * so it never ticks 2 past the next.
 *
 * Lifecycle: [scope] belongs to the screen group (the Raccoon Requests list and the request pages pushed from it), not
 * to one screen. One source serves the list and its pages so they share one progress instance; cancel the scope when
 * the group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RaccoonSource(
    val requests: List<RaccoonRequestRow>,
    farm: Flow<RaccoonFarm?>,
    scope: CoroutineScope,
    val items: ItemGraph? = null,
) {
    /** The current farm (null with no farm): one instance per farm, shared by reads and writes. */
    val farm: SharedFlow<RaccoonFarm?> = farm.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The catalog as the farm and its flags change; with no farm nothing is done and the stump gate is shut. */
    fun catalogs(): Flow<RaccoonCatalog> = farm.flatMapLatest { current ->
        if (current == null) {
            flowOf(RaccoonCatalog(requests, items = items))
        } else {
            combine(current.progress.doneRequestIds(), current.doneQuestIds()) { done, quests ->
                RaccoonCatalog(requests, done, quests, items)
            }
        }
    }

    /** One write on the current farm, guarded by a fresh read under the farm's lock ([lockFor]); nothing with no farm. */
    suspend fun write(action: suspend (ExtrasProgress, RaccoonCatalog) -> Unit) {
        val current = farm.first() ?: return
        lockFor(current.progress.farmId).withLock {
            val catalog = RaccoonCatalog(
                requests, current.progress.doneRequestIds().first(), current.doneQuestIds().first(), items,
            )
            action(current.progress, catalog)
        }
    }

    companion object {
        /**
         * One lock per farm, kept for as long as the process runs (the `SkillsProgress.lockFor` shape). Keyed on the farm
         * alone: `raccoonRequest` is shared ([ProgressScope]), one set of rows per farm whoever is viewed.
         */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every [RaccoonSource] on farm [farmId] writes under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /**
         * Over [store]'s current farm: a farm switch re-reads its flags. The requests are shared (the host's rows,
         * whoever is viewed); the Giant Stump gate reads every player of the farm through [player]'s co-op service
         * ([ChecklistPlayer.completedByAnyPlayer]), and a single-player farm (or no co-op service) the host's quests as
         * before.
         */
        fun forCurrentFarm(
            requests: List<RaccoonRequestRow>,
            store: FarmStore,
            scope: CoroutineScope,
            items: ItemGraph? = null,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): RaccoonSource = RaccoonSource(
            requests = requests,
            farm = store.currentFarm().map { it?.id }.distinctUntilChanged().map { id ->
                id?.let { farmId ->
                    RaccoonFarm(ExtrasProgress(store, farmId)) {
                        player.completedByAnyPlayer(store, farmId, QuestsDomains.QUEST, ProgressScope.HOST)
                    }
                }
            },
            scope = scope,
            items = items,
        )

        /** [forCurrentFarm] with the bundled table and item graph. Throws when either fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): RaccoonSource =
            forCurrentFarm(ExtrasTables(guideData).raccoonRequests(), store, scope, guideData.itemGraph(), player)
    }
}

/** One snapshot of the raccoon list: iOS `RaccoonListViewModel` after `reload()`. */
data class RaccoonListState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    /** Requests 1…5. */
    val rows: List<RaccoonTrackerRow> = emptyList(),
    val visibleRows: List<RaccoonTrackerRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Raccoon Requests, 0 of 5". */
    val progress: StardewPlankForm.Progress? = null,
    /** The pinned card ([RaccoonListModel.STUMP_NOTE]) while The Giant Stump is not done. */
    val showsStumpNote: Boolean = false,
    /** The repeat row's pinned card ("After request 5: …"). */
    val repeatLine: String? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): RaccoonTrackerRow? = rows.firstOrNull { it.id == id }

    /** The ids "Relevant now" keeps (iOS test bed `relevantRequests`). */
    val relevantIds: List<String> get() = rows.filter { it.relevantNow == true }.map { it.id }
}

/**
 * The raccoon's requests (iOS `RaccoonListViewModel`, `ExtrasViewModels.swift:167-224`). Saved choices: sort,
 * show-completed and "Relevant now" under [LIST_ID]. Before The Giant Stump is done no request has a box and each
 * carries the badge; after it only the next request (the lowest-numbered not done) is relevant and has a box, and a
 * done request keeps its box so it can be unticked. The repeat row is a pinned card, never a row. The only store write
 * is the box ([toggle], a check-off).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RaccoonListModel(
    private val source: RaccoonSource,
    displayOptions: ListDisplayOptionsStore,
    /** The page's own scope (its `rememberCoroutineScope()`), not [source]'s: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    private val reads = MutableStateFlow(0)

    /** Sort, Completed and "Relevant now", saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(listId = LIST_ID, store = displayOptions, rows = { state.value.rows })

    /** Where the host pushes a request's page. */
    var openDetail: ((String) -> Unit)? = null

    val state: StateFlow<RaccoonListState> =
        combine(reads.flatMapLatest { source.catalogs() }, menu.options, search) { catalog, options, text ->
            state(catalog, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, RaccoonListState())

    /** The box: a check-off, only where a fresh read draws one. Then re-read. */
    suspend fun toggle(id: String) {
        source.write { progress, catalog -> toggleRequest(progress, catalog, id) }
        reads.value += 1
    }

    fun open(id: String) {
        if (source.requests.none { it.id == id }) return
        openDetail?.invoke(id)
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        val way = trackerResolve(empty, search.value)
        way.take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R24). */
        const val LIST_ID: String = "extras.raccoon"

        val PLACEHOLDER: String get() = tr("Search requests")

        /** The progress plank: "Raccoon Requests, 0 of 5". */
        val PROGRESS_TITLE: String get() = tr("Raccoon Requests")

        val STUMP_NOTE: String get() = tr(
            "The raccoon's requests start once The Giant Stump quest is done (Checklists → Quests).")

        /** The list as [catalog], [options] and [searchText] leave it: iOS `reload()` plus `visibleRows`. */
        fun state(catalog: RaccoonCatalog, options: ListDisplayOptions, searchText: String): RaccoonListState {
            val rows = catalog.rows()
            val rules = TrackerListRules(options)
            return RaccoonListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, PROGRESS_TITLE),
                showsStumpNote = !catalog.isStumpDone,
                repeatLine = catalog.repeatLine,
                options = options,
                search = searchText,
            )
        }

        /** The box's write: nothing unless the fresh read draws a box on [id]. */
        internal suspend fun toggleRequest(progress: ExtrasProgress, catalog: RaccoonCatalog, id: String) {
            val request = catalog.request(id) ?: return
            if (!catalog.isToggleable(request)) return
            progress.toggleRequest(id)
        }
    }
}

/**
 * One item line on a request's or a fish pond's page (iOS `ExtrasItemLine`): a name, maybe a note, and the item it
 * opens. ASV-261 folded ASV-258's pond-only `FishPondLine` into it, so both pages draw through `ExtrasItemGroupView`.
 */
data class ExtrasItemLine(
    val id: String,
    val title: String,
    val subtitle: String?,
    /** Null: text only (an option the page gives without one item). */
    val itemId: String?,
)

/** A titled block of item lines: a request's slot or rewards, a pond's quest or produce (iOS `ExtrasItemGroup`). */
data class ExtrasItemGroup(
    val id: String,
    val title: String,
    val lines: List<ExtrasItemLine>,
)

/** One snapshot of a request's page: iOS `RaccoonRequestDetailViewModel`'s published values after `reload()`. */
data class RaccoonRequestDetailState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    val isDone: Boolean = false,
    /** The Done box shows. */
    val isToggleable: Boolean = false,
    /** Why there is no box yet: [RaccoonRequestDetailModel.EARLIER_FIRST] or [RaccoonListModel.STUMP_NOTE]. */
    val waitNote: String? = null,
)

/**
 * One request's page (iOS `RaccoonRequestDetailViewModel`, `ExtrasViewModels.swift:245-329`): what it asks for, slot by
 * slot ("<label>: one of" when a slot has several lines), its rewards ("Reward: one of"), and its Done box while the
 * row has one, else the wait note. The repeat row's page is its [note]. Built with [of]: null for an id the table
 * lacks.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RaccoonRequestDetailModel private constructor(
    val requestId: String,
    val title: String,
    val note: String?,
    val slots: List<ExtrasItemGroup>,
    val rewards: ExtrasItemGroup?,
    private val source: RaccoonSource,
    /** The page's own scope (its `rememberCoroutineScope()`), not [source]'s: the state is collected there. */
    scope: CoroutineScope,
) {
    private val reads = MutableStateFlow(0)

    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<RaccoonRequestDetailState> =
        reads.flatMapLatest { source.catalogs() }
            .map { state(it) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, RaccoonRequestDetailState())

    /** The box: the same write as the list row's (a check-off), only while a fresh read draws it. Then re-read. */
    suspend fun toggle() {
        source.write { progress, catalog -> RaccoonListModel.toggleRequest(progress, catalog, requestId) }
        reads.value += 1
    }

    /** An item line: its item. Writes nothing. */
    fun open(line: ExtrasItemLine) {
        line.itemId?.let { openItem?.invoke(it) }
    }

    private fun state(catalog: RaccoonCatalog): RaccoonRequestDetailState {
        val request = catalog.request(requestId) ?: return RaccoonRequestDetailState(isLoaded = true)
        val toggleable = catalog.isToggleable(request)
        val waitNote = when {
            request.kind == RaccoonRequestKind.REPEAT || toggleable -> null
            catalog.isStumpDone -> EARLIER_FIRST
            else -> RaccoonListModel.STUMP_NOTE
        }
        return RaccoonRequestDetailState(
            isLoaded = true,
            isDone = request.kind == RaccoonRequestKind.REQUEST && catalog.isRequestDone(requestId),
            isToggleable = toggleable,
            waitNote = waitNote,
        )
    }

    companion object {
        val DONE_TITLE: String get() = trc("ExtrasFeature", "Done")
        val REWARDS_TITLE: String get() = tr("Reward: one of")
        val ONE_OF: String get() = tr("one of")
        val EARLIER_FIRST: String get() = tr("Finish the earlier requests first.")

        /** The page for [requestId] over [source]; null when the table lacks it. */
        fun of(requestId: String, source: RaccoonSource, scope: CoroutineScope): RaccoonRequestDetailModel? {
            val request = source.requests.firstOrNull { it.id == requestId } ?: return null
            val names = RaccoonCatalog(source.requests, items = source.items)
            return RaccoonRequestDetailModel(
                requestId = requestId,
                title = names.title(request),
                note = request.note,
                slots = slotGroups(request, names::itemName),
                rewards = rewardGroup(request, names::itemName),
                source = source,
                scope = scope,
            )
        }

        /** iOS `slots`: one group per slot; a choose-N slot's label already says how many. */
        fun slotGroups(request: RaccoonRequestRow, name: (String) -> String): List<ExtrasItemGroup> =
            request.slots.mapIndexed { index, slot ->
                val lines = slot.options.withIndex().flatMap { (optionIndex, option) ->
                    val quantity = option.quantity ?: slot.quantity ?: 1
                    val seasons = option.seasons.takeIf { it.isNotEmpty() }
                        ?.joinToString(", ") { ExtrasStrings.season(it) }
                    if (option.baseItemIds.isEmpty()) {
                        val text = ExtrasStrings.quantity(option.label ?: slot.label, quantity)
                        listOf(ExtrasItemLine("$index.$optionIndex", text, seasons, null))
                    } else {
                        option.baseItemIds.map { item ->
                            val base = ExtrasStrings.quantity(name(item), quantity)
                            val text = option.label?.let { "$it: $base" } ?: base
                            ExtrasItemLine("$index.$optionIndex.$item", text, seasons, item)
                        }
                    }
                }
                val head = if (slot.choose <= 1 && lines.size > 1) ONE_OF else null
                ExtrasItemGroup("slot.$index", head?.let { "${slot.label}: $it" } ?: slot.label, lines)
            }

        /** iOS `rewards`: "Reward: one of" over every reward line; null when there are none. */
        fun rewardGroup(request: RaccoonRequestRow, name: (String) -> String): ExtrasItemGroup? {
            val lines = request.rewards.withIndex().flatMap { (index, reward) ->
                if (reward.itemIds.isEmpty()) {
                    listOf(ExtrasItemLine("reward.$index", reward.label ?: "", null, null))
                } else {
                    reward.itemIds.map { item ->
                        val base = ExtrasStrings.quantity(name(item), reward.quantity ?: 1)
                        ExtrasItemLine("reward.$index.$item", reward.label?.let { "$it: $base" } ?: base, null, item)
                    }
                }
            }
            return if (lines.isEmpty()) null else ExtrasItemGroup("rewards", REWARDS_TITLE, lines)
        }
    }
}
