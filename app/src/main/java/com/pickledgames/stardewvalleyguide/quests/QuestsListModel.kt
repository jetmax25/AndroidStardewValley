package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/*
 * The quests models (ASV-250): iOS `QuestsListViewModel`, `SpecialOrdersListViewModel` and `QuestDetailViewModel`
 * (`Packages/QuestsFeature/Sources/QuestsFeature/QuestsViewModels.swift:21-359` at `034ccf35`) over the ASV-249
 * [QuestsCatalog] and the ASV-241 tracker list. "Add to to-do" (iOS 234-326) is the page's, in [QuestDetailModel]
 * (ASV-431).
 */

/**
 * What the three quests models read: the two tables, the current farm's [QuestsProgress] and [FarmContext]. iOS builds
 * one `QuestsCatalog` per model and re-reads it in `reload()`; here every model reads [catalogs], and every write goes
 * through [write]: the farm's process-wide lock ([lockFor]), the same [QuestsProgress] instance the models observe, and
 * a fresh read of it inside the lock to guard the write, so a fast double tap never acts on a read the first tap made
 * stale, from this source or from another source of the same farm (a screen on another tab holds its own, DECISIONS
 * A18).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuestsSource(
    val quests: List<QuestRow>,
    val specialOrders: List<SpecialOrderRow>,
    progress: Flow<QuestsProgress?>,
    private val context: Flow<FarmContext>,
    scope: CoroutineScope,
    /** The item graph, for requirement and reward names. */
    val items: ItemGraph? = null,
) {
    /** The current farm's progress (null with no farm): one instance per farm, shared by reads and writes. */
    val progress: SharedFlow<QuestsProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The catalog as the farm, its context and its progress change; with no farm nothing is done or under way. */
    fun catalogs(): Flow<QuestsCatalog> = progress.flatMapLatest { p ->
        if (p == null) {
            context.map { QuestsCatalog(quests, specialOrders, it, items = items) }
        } else {
            QuestsCatalog.observe(p, quests, specialOrders, context, items)
        }
    }

    /** One fresh read of [progress] (the same instance the models observe). */
    suspend fun read(progress: QuestsProgress): QuestsCatalog =
        QuestsCatalog.observe(progress, quests, specialOrders, context, items).first()

    /**
     * One write on the current farm, guarded by a fresh read; nothing with no farm. The write and its read are the
     * player's viewed **when it runs** ([QuestsProgress.forWrite], ASV-412), never the player the screen drew; the read
     * and the write run under the farm's lock ([lockFor]), shared by every source of the farm.
     */
    suspend fun write(action: suspend (QuestsProgress, QuestsCatalog) -> Unit) {
        val current = progress.first()?.forWrite() ?: return
        lockFor(current.farmId).withLock { action(current, read(current)) }
    }

    companion object {
        /**
         * One lock per farm, kept for as long as the process runs (the `SkillsProgress.lockFor` shape). Keyed on the farm
         * alone: a write touches `specialOrder` and `activeSpecialOrder`, shared by every player of the farm, beside the
         * per-player `quest` ([com.pickledgames.stardewvalleyguide.farm.ProgressScope]), so two players' screens of one
         * farm wait on each other rather than lose a write.
         */
        private val locks = ConcurrentHashMap<Long, Mutex>()

        /** The lock every [QuestsSource] on farm [farmId] writes under. */
        internal fun lockFor(farmId: Long): Mutex = locks.computeIfAbsent(farmId) { Mutex() }

        /**
         * Over [store]'s current farm as [player] views it: a farm switch re-reads its progress and context, a player
         * switch its progress; a write lands on the player viewed when it runs.
         */
        fun forCurrentFarm(
            quests: List<QuestRow>,
            specialOrders: List<SpecialOrderRow>,
            store: FarmStore,
            scope: CoroutineScope,
            items: ItemGraph? = null,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): QuestsSource {
            val farm = store.currentFarm()
            return QuestsSource(
                quests = quests,
                specialOrders = specialOrders,
                progress = QuestsProgress.forCurrentFarm(store, player),
                context = farm.map { it?.context ?: FarmContext.NEW_FARM_DEFAULT }.distinctUntilChanged(),
                scope = scope,
                items = items,
            )
        }

        /** [forCurrentFarm] with the bundled tables and item graph. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): QuestsSource = forCurrentFarm(
            guideData.questRows(), guideData.specialOrderRows(), store, scope, guideData.itemGraph(), player,
        )
    }
}

/** One board's row on the story list (iOS `QuestsListViewModel.BoardRow`). */
data class QuestsBoardRow(
    val board: SpecialOrderBoard,
    /** "Town special orders". */
    val title: String,
    /** "2 of 18 done". */
    val subtitle: String,
) {
    val id: String get() = board.raw
}

/** One snapshot of the story-quest list: iOS `QuestsListViewModel` after `reload()`. */
data class QuestsListState(
    /** False until the farm's progress has been read once. */
    val isLoaded: Boolean = false,
    /** Every story quest, in-game order. */
    val rows: List<QuestsRow> = emptyList(),
    /** [rows] as the search and the saved choices leave them. */
    val visibleRows: List<QuestsRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Story quests, 3 of 54". */
    val progress: StardewPlankForm.Progress? = null,
    /** Every order under way, both boards (gate G2). */
    val activeCards: List<ActiveOrderCard> = emptyList(),
    val boards: List<QuestsBoardRow> = emptyList(),
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/**
 * The story-quest checklist with every order under way pinned over it and one row per board (iOS
 * `QuestsListViewModel`, `QuestsViewModels.swift:21-114`). Saved choices: sort, show-completed and "Relevant now" under
 * [LIST_ID]. A quest's box and a card's "Complete" are check-offs; "Remove" is an edit.
 *
 * The screen collects [state], sets [search], draws [menu] and wires [openDetail] / [openBoard] / [openItem].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class QuestsListModel(
    private val source: QuestsSource,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Bumped after each write: the list then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** Sort, Completed and "Relevant now" (while some row has a relevance), saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(listId = LIST_ID, store = displayOptions, rows = { state.value.rows })

    /** Where the host pushes a quest's or order's page. */
    var openDetail: ((String) -> Unit)? = null

    /** Where the host pushes a board's list. */
    var openBoard: ((SpecialOrderBoard) -> Unit)? = null

    /** Where the host opens an item's detail. */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<QuestsListState> =
        combine(reads.flatMapLatest { source.catalogs() }, menu.options, search) { catalog, options, text ->
            state(catalog, options, text)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, QuestsListState())

    /** A quest's box: a check-off, only when the quest has a box on a fresh read. Then re-read. */
    suspend fun toggle(id: String) = written { progress, catalog -> catalog.toggleQuest(progress, id) }

    /** An active card's "Complete": ticks the order (a check-off) and unpins it. Then re-read. */
    suspend fun complete(id: String) = written { progress, catalog -> completeOrder(progress, catalog, id) }

    /** An active card's "Remove": unpins it, an edit. Then re-read. */
    suspend fun remove(id: String) = written { progress, catalog -> removeOrder(progress, catalog, id) }

    fun open(id: String) {
        openDetail?.invoke(id)
    }

    fun openBoardList(board: SpecialOrderBoard) {
        openBoard?.invoke(board)
    }

    fun open(row: QuestItemRow) {
        row.itemId?.let { openItem?.invoke(it) }
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    private suspend fun written(action: suspend (QuestsProgress, QuestsCatalog) -> Unit) {
        source.write(action)
        reads.value += 1
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R17). */
        const val LIST_ID: String = "quests"

        val PLACEHOLDER: String get() = tr("Search quests")

        /** The progress plank: "Story quests, 3 of 54". */
        val PROGRESS_TITLE: String get() = tr("Story quests")

        val ACTIVE_TITLE: String get() = tr("Active special orders")

        /** "2 of 18 done" (iOS interpolates `String(n)`: no grouping). */
        fun boardDone(done: Int, count: Int): String = tr("%@ of %@ done", done, count)

        /** The list as [catalog], [options] and [searchText] leave it: iOS `reload()` plus `visibleRows`. */
        fun state(catalog: QuestsCatalog, options: ListDisplayOptions, searchText: String): QuestsListState {
            val rows = catalog.questRows
            val rules = TrackerListRules(options)
            return QuestsListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, PROGRESS_TITLE),
                activeCards = catalog.activeCards(),
                boards = SpecialOrderBoard.entries.map { board ->
                    val orders = catalog.orders(board)
                    QuestsBoardRow(
                        board = board,
                        title = QuestsStrings.boardList(board),
                        subtitle = boardDone(orders.count { catalog.isOrderDone(it.id) }, orders.size),
                    )
                },
                options = options,
                search = searchText,
            )
        }

        /**
         * "Complete": ticks and unpins an order under way. Only a card offers it, so nothing happens unless the fresh
         * read has the order under way (a second tap on a card already gone writes nothing).
         */
        internal suspend fun completeOrder(progress: QuestsProgress, catalog: QuestsCatalog, id: String) {
            val order = catalog.order(id) ?: return
            if (!catalog.isActive(order)) return
            progress.complete(id)
        }

        /** "Remove": unpins an order under way, an edit; nothing unless the fresh read has it under way. */
        internal suspend fun removeOrder(progress: QuestsProgress, catalog: QuestsCatalog, id: String) {
            val order = catalog.order(id) ?: return
            if (!catalog.isActive(order)) return
            progress.remove(id)
        }
    }
}
