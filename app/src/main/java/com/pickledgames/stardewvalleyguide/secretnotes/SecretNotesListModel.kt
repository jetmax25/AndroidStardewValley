package com.pickledgames.stardewvalleyguide.secretnotes

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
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
 * The notes models (ASV-254): iOS `SecretNotesListViewModel` and `SecretNoteDetailViewModel`
 * (`Packages/SecretNotesFeature/Sources/SecretNotesFeature/SecretNotesViewModels.swift:24-232` at `034ccf35`) and
 * `SecretNotesCatalog` (`SecretNotesRows.swift:23-60`) over the ASV-241 tracker list. Screens are ASV-255's.
 */

/**
 * One checklist row (iOS `SecretNoteRow`, `SecretNotesRows.swift:7-21`): a note, its hint under its name, "Solved" once
 * solved. Never its solution.
 */
data class SecretNoteListRow(
    override val id: String,
    /** "Secret Note #3". */
    override val title: String,
    /** The note's hint. */
    override val subtitle: String?,
    /** Found on this farm. */
    override val isCompleted: Boolean,
    /** The note's number. */
    override val inGameOrder: Int,
    override val relevantNow: Boolean?,
    /** [SecretNotesListModel.SOLVED_BADGE] once solved. */
    override val badge: String?,
) : TrackerRow

/** The notes table read against one read of a farm's flags and context (iOS `SecretNotesCatalog`). */
data class SecretNotesCatalog(
    val notes: List<SecretNoteRow>,
    val flags: SecretNotesFlags = SecretNotesFlags(),
    val gingerIslandUnlocked: Boolean = false,
) {
    fun note(id: String): SecretNoteRow? = notes.firstOrNull { it.id == id }

    fun isFound(id: String): Boolean = flags.isFound(id)

    fun isSolved(id: String): Boolean = flags.isSolved(id)

    /**
     * Gate G2: a valley note has no context (null); a note that needs Ginger Island is relevant only once the farm's
     * island is open.
     */
    fun relevantNow(note: SecretNoteRow): Boolean? = if (note.requiresGingerIsland) gingerIslandUnlocked else null

    /** Every note, by number (in-game order is the note number). */
    val rows: List<SecretNoteListRow>
        get() = notes.sortedBy { it.number }.map { note ->
            SecretNoteListRow(
                id = note.id,
                title = note.drawnTitle,
                subtitle = note.hint,
                isCompleted = isFound(note.id),
                inGameOrder = note.number,
                relevantNow = relevantNow(note),
                badge = if (isSolved(note.id)) SecretNotesListModel.SOLVED_BADGE else null,
            )
        }
}

/**
 * What both notes models read: the table, the current farm's [SecretNotesProgress], its [FarmContext] and the Museum's
 * [LostBooks]. Every write goes through [write]: the farm and player's process-wide lock ([lockFor]) and the same
 * [SecretNotesProgress] instance the models observe; each progress write guards itself with a fresh read made inside
 * that lock, so a fast double tap never acts on a stale read, from this source or from another source of the same farm
 * and player (a screen on another tab holds its own, DECISIONS A18).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SecretNotesSource(
    val notes: List<SecretNoteRow>,
    progress: Flow<SecretNotesProgress?>,
    private val context: Flow<FarmContext>,
    /** The Museum's Lost Books on the current farm (read only). */
    val lostBooks: Flow<LostBooks>,
    scope: CoroutineScope,
    /** The item graph, for reward names. */
    val items: ItemGraph? = null,
    /** Villager names by `Villagers.json` id; an id it lacks is left out. */
    val villagerNames: Map<String, String> = emptyMap(),
) {
    /** The current farm's progress (null with no farm): one instance per farm, shared by reads and writes. */
    val progress: SharedFlow<SecretNotesProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The catalog as the farm, its context and its flags change; with no farm nothing is found. */
    fun catalogs(): Flow<SecretNotesCatalog> =
        combine(progress.flatMapLatest { it?.flags() ?: flowOf(SecretNotesFlags()) }, context) { flags, ctx ->
            SecretNotesCatalog(notes, flags, ctx.gingerIslandUnlocked)
        }

    /** The item graph's name for [id], else the raw id: no invented name. */
    fun itemName(id: String): String = items?.item(id)?.name ?: id

    /**
     * One write on the current farm, for the player viewed **when it runs** ([SecretNotesProgress.forWrite], ASV-412),
     * under that farm and player's lock ([lockFor]); nothing with no farm.
     */
    suspend fun write(action: suspend (SecretNotesProgress) -> Unit) {
        val current = progress.first()?.forWrite() ?: return
        lockFor(current.farmId, current.playerId).withLock { action(current) }
    }

    companion object {
        /**
         * One lock per farm and player, kept for as long as the process runs (the `SkillsProgress.lockFor` shape): both
         * notes domains are per-player ([com.pickledgames.stardewvalleyguide.farm.ProgressScope]), so writes for two
         * players never wait on each other.
         */
        private val locks = ConcurrentHashMap<Pair<Long, String>, Mutex>()

        /** The lock every [SecretNotesSource] on farm [farmId] for [playerId] writes under. */
        internal fun lockFor(farmId: Long, playerId: String): Mutex = locks.computeIfAbsent(farmId to playerId) { Mutex() }

        /**
         * Over [store]'s current farm as [player] views it: a farm switch re-reads its progress, context and books, a
         * player switch its progress; a write lands on the player viewed when it runs.
         */
        fun forCurrentFarm(
            notes: List<SecretNoteRow>,
            store: FarmStore,
            lostBooks: Flow<LostBooks>,
            scope: CoroutineScope,
            items: ItemGraph? = null,
            villagerNames: Map<String, String> = emptyMap(),
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): SecretNotesSource {
            val farm = store.currentFarm()
            return SecretNotesSource(
                notes = notes,
                progress = SecretNotesProgress.forCurrentFarm(store, player),
                context = farm.map { it?.context ?: FarmContext.NEW_FARM_DEFAULT }.distinctUntilChanged(),
                lostBooks = lostBooks,
                scope = scope,
                items = items,
                villagerNames = villagerNames,
            )
        }

        /** [forCurrentFarm] with the bundled tables, item graph, villager names and the Museum's Lost Books. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): SecretNotesSource = forCurrentFarm(
            notes = guideData.secretNoteRows(),
            store = store,
            lostBooks = LostBooks.forCurrentFarm(store, guideData),
            scope = scope,
            items = guideData.itemGraph(),
            villagerNames = guideData.villagers().rows.associate { it.id to it.name },
            player = player,
        )
    }
}

/** One snapshot of the notes checklist: iOS `SecretNotesListViewModel` after `reload()`. */
data class SecretNotesListState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    /** Every note, by number. */
    val rows: List<SecretNoteListRow> = emptyList(),
    /** [rows] as the search and the saved choices leave them. */
    val visibleRows: List<SecretNoteListRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Found, 3 of 27". */
    val progress: StardewPlankForm.Progress? = null,
    val lostBooks: LostBooks = LostBooks(0, 0),
    /** "Lost Books, 4 of 21". */
    val lostBooksPlank: StardewPlankForm.Progress = lostBooksPlank(lostBooks),
    /** "Show solutions" is on: `spoilers.showAll` = `on` under [SecretNotesListModel.LIST_ID]. */
    val showsAllSolutions: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
)

/** The Lost Books plank: the Museum's numbers, stacked (iOS `lostBooksPlank`). */
fun lostBooksPlank(books: LostBooks): StardewPlankForm.Progress =
    StardewPlankForm.Progress(SecretNotesListModel.LOST_BOOKS_TITLE, null, books.found, books.total)

/**
 * The notes checklist (iOS `SecretNotesListViewModel`, `SecretNotesViewModels.swift:24-122`): one row per note in note
 * order, its box the note's found flag, its hint under its name and "Solved" once solved; the Lost Books plank and a
 * "Museum" row over the rows.
 *
 * Saved under [LIST_ID]: sort, show-completed, "Relevant now" (offered only while a note needs Ginger Island, none in the
 * bundled table) and [SHOW_ALL_EXTRA] = [SHOW_ALL_ON] (absent: off), the "Show solutions" switch in the [SOLUTIONS_KEY]
 * section. That switch is a display choice only: it never writes the tracker store.
 *
 * The screen collects [state], sets [search], draws [menu] and wires [openDetail] / [openMuseum].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SecretNotesListModel(
    private val source: SecretNotesSource,
    displayOptions: ListDisplayOptionsStore,
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Bumped after each write: the list then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** Sort, Completed, "Relevant now" (while some row has a relevance), then Solutions; saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = LIST_ID,
        store = displayOptions,
        rows = { state.value.rows },
        extraSections = { menu -> listOf(showAllSection(menu)) },
    )

    /** Where the host pushes a note's page. */
    var openDetail: ((String) -> Unit)? = null

    /** Where the host opens the Museum screen (Lost Books are ticked there). */
    var onOpenMuseum: (() -> Unit)? = null

    val state: StateFlow<SecretNotesListState> =
        combine(
            reads.flatMapLatest { source.catalogs() },
            source.lostBooks,
            menu.options,
            search,
        ) { catalog, books, options, text -> state(catalog, books, options, text) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, SecretNotesListState())

    /** The row's box: the note's found flag, a check-off; nothing for an id the table lacks. Then re-read. */
    suspend fun toggle(id: String) {
        if (source.notes.none { it.id == id }) return
        source.write { it.toggleFound(id) }
        reads.value += 1
    }

    /** The row's own tap: the note's page. */
    fun open(id: String) {
        openDetail?.invoke(id)
    }

    /** The "Museum" row. */
    fun openMuseum() {
        onOpenMuseum?.invoke()
    }

    /** "Show solutions": saves [SHOW_ALL_EXTRA] = [SHOW_ALL_ON], or removes it. A display choice, never a check-off. */
    fun setShowsAllSolutions(on: Boolean) {
        menu.update { it.withExtra(SHOW_ALL_EXTRA, if (on) SHOW_ALL_ON else null) }
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        trackerResolve(empty, search.value).take(menu = menu, clearSearch = { search.value = "" })
    }

    /** The Solutions section: "Hide solutions" (the default) or "Show solutions" (iOS `showAllSection`). */
    fun showAllSection(menu: ListDisplayOptionsMenu = this.menu): ListDisplayOptionsMenu.Section {
        val on = showsAllSolutions(menu.options.value)
        return ListDisplayOptionsMenu.Section(
            key = SOLUTIONS_KEY,
            title = SOLUTIONS_TITLE,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(HIDE_SOLUTIONS_TITLE, isOn = !on, isDefault = true) {
                    setShowsAllSolutions(false)
                },
                ListDisplayOptionsMenu.Choice(SHOW_SOLUTIONS_TITLE, isOn = on) { setShowsAllSolutions(true) },
            ),
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS R17). */
        const val LIST_ID: String = "secretNotes"

        val PLACEHOLDER: String get() = tr("Search notes")

        /** The "Show solutions" extra. Persisted: the same key and value as Island's walnuts (iOS gate G1). */
        const val SHOW_ALL_EXTRA: String = "spoilers.showAll"
        const val SHOW_ALL_ON: String = "on"

        /** The progress plank: "Found, 3 of 27". */
        val PROGRESS_TITLE: String get() = trc("SecretNotesFeature", "Found")

        /** The row's badge once solved. */
        val SOLVED_BADGE: String get() = tr("Solved")

        /** The Solutions section's stable key (never localized) and its words. */
        const val SOLUTIONS_KEY: String = "Solutions"
        val SOLUTIONS_TITLE: String get() = tr("Solutions")
        val HIDE_SOLUTIONS_TITLE: String get() = tr("Hide solutions")
        val SHOW_SOLUTIONS_TITLE: String get() = tr("Show solutions")

        /** The Lost Books plank: "Lost Books, 4 of 21". */
        val LOST_BOOKS_TITLE: String get() = tr("Lost Books")
        val MUSEUM_ROW_TITLE: String get() = tr("Museum")
        val MUSEUM_ROW_SUBTITLE: String get() = tr("Lost Books are ticked in the Museum")

        /** Whether [options] turn the spoiler guard off for every note. */
        fun showsAllSolutions(options: ListDisplayOptions): Boolean = options.extras[SHOW_ALL_EXTRA] == SHOW_ALL_ON

        /** The list as [catalog], [books], [options] and [searchText] leave it: iOS `reload()` plus `visibleRows`. */
        fun state(
            catalog: SecretNotesCatalog,
            books: LostBooks,
            options: ListDisplayOptions,
            searchText: String,
        ): SecretNotesListState {
            val rows = catalog.rows
            val rules = TrackerListRules(options)
            return SecretNotesListState(
                isLoaded = true,
                rows = rows,
                visibleRows = rules.visibleRows(rows, searchText),
                emptyState = rules.emptyState(rows, searchText),
                progress = TrackerListRules.progress(rows, PROGRESS_TITLE),
                lostBooks = books,
                lostBooksPlank = lostBooksPlank(books),
                showsAllSolutions = showsAllSolutions(options),
                options = options,
                search = searchText,
            )
        }
    }
}
