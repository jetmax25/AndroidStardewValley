package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.BooksellerVisitRow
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
import com.pickledgames.stardewvalleyguide.ui.design.TrackerSection
import com.pickledgames.stardewvalleyguide.ui.design.trackerMenu
import com.pickledgames.stardewvalleyguide.ui.design.trackerResolve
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

/*
 * The books models (ASV-257): iOS `BookRow`, `BooksCatalog` (`Packages/ExtrasFeature/Sources/ExtrasFeature/
 * ExtrasRows.swift:35-100` at `034ccf35`), `BooksListViewModel` and `BookDetailViewModel` (`ExtrasViewModels.swift:19-152`)
 * over the ASV-256 [ExtrasTables] / [ExtrasProgress] and the ASV-241 tracker list. Screens are ASV-259's.
 */

/** One book as the tracker list draws it (iOS `BookRow`): its name, what reading it does, its kind's section. */
data class BookTrackerRow(
    /** [BookRow.id]. */
    override val id: String,
    override val title: String,
    override val subtitle: String?,
    /** Read on this farm ([ExtrasDomains.BOOK_READ]). */
    override val isCompleted: Boolean,
    override val inGameOrder: Int,
    /** "Power books" or "Skill books". */
    override val sectionTitle: String,
    /** iOS gate G3, R28 class "unread": true while unread, false once read. */
    override val relevantNow: Boolean,
) : TrackerRow

/**
 * The books table read as rows, with one read of the farm's flags ([readIds]) and its [season] (iOS `BooksCatalog`).
 * Pure: every write goes through [BooksSource.write].
 */
class BooksCatalog(
    val books: List<BookRow>,
    private val booksellerVisits: List<BooksellerVisitRow>,
    val readIds: Set<String> = emptySet(),
    /** The farm's season, for the Bookseller line. */
    val season: Season = Season.SPRING,
    private val items: ItemGraph? = null,
) {
    fun book(id: String): BookRow? = books.firstOrNull { it.id == id }

    fun isRead(id: String): Boolean = id in readIds

    /** The item graph's name, else the page's. */
    fun name(book: BookRow): String = items?.item(book.itemId)?.name ?: book.name

    /** Relevant now = unread (gate G3). */
    fun rows(): List<BookTrackerRow> = books.map { book ->
        val read = isRead(book.id)
        BookTrackerRow(
            id = book.id,
            title = name(book),
            subtitle = book.effect,
            isCompleted = read,
            inGameOrder = book.inGameOrder,
            sectionTitle = section(book.kind),
            relevantNow = !read,
        )
    }

    /**
     * The Bookseller's possible days in [season] as one line: "Bookseller in Spring: possible days 11, 12, 21, 22 and
     * 25. He comes on 2 of them; the days change each year." Null when the table has no row (or no day) for it.
     */
    fun booksellerLine(season: Season = this.season): String? {
        val visit = booksellerVisits.firstOrNull { it.season == season.raw } ?: return null
        if (visit.days.isEmpty()) return null
        return booksellerSentence(
            ExtrasStrings.season(season),
            ExtrasStrings.and(visit.days.map(Int::toString)),
            visit.visitsPerSeason,
            visit.datesVaryByYear,
        )
    }

    companion object {
        val POWER_SECTION: String get() = tr("Power books")
        val SKILL_SECTION: String get() = tr("Skill books")

        fun section(kind: BookKind): String = if (kind == BookKind.POWER) POWER_SECTION else SKILL_SECTION

        /** Whole sentences (iOS SVG-538: never concatenated); iOS interpolates `String(visits)`: no grouping. */
        fun booksellerSentence(season: String, days: String, visits: Int, datesVaryByYear: Boolean): String =
            if (datesVaryByYear) {
                tr("Bookseller in %@: possible days %@. He comes on %@ of them; the days change each year.", season, days, visits)
            } else {
                tr("Bookseller in %@: possible days %@. He comes on %@ of them.", season, days, visits)
            }
    }
}

/**
 * What the books models read: the two tables, the current farm's [ExtrasProgress] and [FarmContext], and the item graph.
 * Every model reads [catalogs]; every write goes through [write]: the same [ExtrasProgress] the models observe and a
 * fresh read of it. No lock: the only guard is that the book id is in the table (a static check), and the toggle is
 * one transaction ([FarmStore.toggleCompleted] reads and writes the flag in one Room transaction), so two taps from
 * any sources each flip what the other wrote (ASV-535).
 *
 * Lifecycle: [scope] belongs to the screen group (the Books list and the book pages pushed from it), not to one
 * screen. One source serves the list and its pages so they share one progress instance; cancel the scope when the
 * group closes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BooksSource(
    val books: List<BookRow>,
    val booksellerVisits: List<BooksellerVisitRow>,
    progress: Flow<ExtrasProgress?>,
    private val context: Flow<FarmContext>,
    scope: CoroutineScope,
    val items: ItemGraph? = null,
) {
    /** The current farm's progress (null with no farm): one instance per farm, shared by reads and writes. */
    val progress: SharedFlow<ExtrasProgress?> = progress.shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The catalog as the farm, its season and its read flags change; with no farm nothing is read. */
    fun catalogs(): Flow<BooksCatalog> =
        combine(progress.flatMapLatest { it?.readIds() ?: flowOf(emptySet()) }, context) { ids, farm ->
            BooksCatalog(books, booksellerVisits, ids, farm.season, items)
        }

    /**
     * One write on the current farm, guarded by a fresh read; nothing with no farm. The read and the write are the
     * player's viewed **when it runs** ([ExtrasProgress.forWrite], ASV-412), never the player the screen drew.
     */
    suspend fun write(action: suspend (ExtrasProgress, BooksCatalog) -> Unit) {
        val current = progress.first()?.forWrite() ?: return
        val catalog = BooksCatalog(books, booksellerVisits, current.readIds().first(), context.first().season, items)
        action(current, catalog)
    }

    companion object {
        /**
         * Over [store]'s current farm as [player] views it: a farm switch re-reads its flags and season, a player switch
         * its flags; a write lands on the player viewed when it runs.
         */
        fun forCurrentFarm(
            books: List<BookRow>,
            booksellerVisits: List<BooksellerVisitRow>,
            store: FarmStore,
            scope: CoroutineScope,
            items: ItemGraph? = null,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): BooksSource {
            val farm = store.currentFarm()
            return BooksSource(
                books = books,
                booksellerVisits = booksellerVisits,
                progress = ExtrasProgress.forCurrentFarm(store, player),
                context = farm.map { it?.context ?: FarmContext.NEW_FARM_DEFAULT }.distinctUntilChanged(),
                scope = scope,
                items = items,
            )
        }

        /** [forCurrentFarm] with the bundled tables and item graph. Throws when any of them fails to load. */
        suspend fun load(
            guideData: GuideData,
            store: FarmStore,
            scope: CoroutineScope,
            player: ChecklistPlayer = ChecklistPlayer.HOST,
        ): BooksSource {
            val tables = ExtrasTables(guideData)
            return forCurrentFarm(tables.books(), tables.booksellerVisits(), store, scope, guideData.itemGraph(), player)
        }
    }
}

/** One snapshot of the books list: iOS `BooksListViewModel` after `reload()`. */
data class BooksListState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    /** Every book, in-game order. */
    val rows: List<BookTrackerRow> = emptyList(),
    /** [rows] of the kind shown: what the list and its plank count. */
    val kindRows: List<BookTrackerRow> = emptyList(),
    /** [kindRows] as the search and the saved choices leave them. */
    val visibleRows: List<BookTrackerRow> = emptyList(),
    val sections: List<TrackerSection<BookTrackerRow>> = emptyList(),
    val emptyState: ListEmptyState? = null,
    /** "Books, 0 of 26": the kind shown. */
    val progress: StardewPlankForm.Progress? = null,
    /** Session state: null is both kinds. */
    val kind: BookKind? = null,
    val options: ListDisplayOptions = ListDisplayOptions(),
    val search: String = "",
) {
    fun row(id: String): BookTrackerRow? = rows.firstOrNull { it.id == id }
}

/**
 * The books checklist (iOS `BooksListViewModel`, `ExtrasViewModels.swift:19-97`). Saved choices: sort, show-completed
 * and "Relevant now" (= unread) under [LIST_ID]. The Kind filter (pill key [KIND_SECTION_KEY]) is session state: never
 * saved, and the plank counts the kind shown. The only store write is the box ([toggle], a check-off). A row opens the
 * book's item through [openItem].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BooksListModel(
    private val source: BooksSource,
    displayOptions: ListDisplayOptionsStore,
    /** The page's own scope (its `rememberCoroutineScope()`), not [source]'s: the state is collected there. */
    scope: CoroutineScope,
) {
    /** The search field's text ([PLACEHOLDER]). */
    val search = MutableStateFlow("")

    /** Session state: null is both kinds. */
    private val kind = MutableStateFlow<BookKind?>(null)

    /** Bumped after each write: the list then makes a fresh read, as iOS `reload()`. */
    private val reads = MutableStateFlow(0)

    /** Sort, Completed, "Relevant now" (saved under [LIST_ID]), then Kind (session only). */
    val menu: ListDisplayOptionsMenu = trackerMenu(
        listId = LIST_ID,
        store = displayOptions,
        rows = { state.value.rows },
        extraSections = { listOf(kindSection(kind.value, ::setKind)) },
    )

    /** Where the host opens an item's detail (the book's item). */
    var openItem: ((String) -> Unit)? = null

    val state: StateFlow<BooksListState> =
        combine(reads.flatMapLatest { source.catalogs() }, menu.options, search, kind) { catalog, options, text, k ->
            state(catalog, options, text, k)
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, BooksListState())

    /** The box: the read flag, a check-off; nothing for an id the table lacks. Then re-read. */
    suspend fun toggle(id: String) {
        source.write { progress, catalog -> toggleRead(progress, catalog, id) }
        reads.value += 1
    }

    /** The row's tap: the book's item. Writes nothing. */
    fun open(id: String) {
        val book = source.books.firstOrNull { it.id == id } ?: return
        openItem?.invoke(book.itemId)
    }

    /**
     * The Kind filter (session state; writes nothing). Then tells the menu's drawers (the open sheet) that its sections
     * changed, as iOS `setKind` calls `menu.refresh()` (`ExtrasViewModels.swift:85-88`) and `CraftingListModel`'s
     * filters do.
     */
    fun setKind(value: BookKind?) {
        kind.value = value
        menu.refresh()
    }

    /** The empty state's way out: a display-choice change, never a completion write. */
    fun resolve(empty: ListEmptyState) {
        val way = trackerResolve(empty, search.value)
        way.take(menu = menu, clearSearch = { search.value = "" })
    }

    companion object {
        /**
         * The box's write, the list row's and the page's: nothing for an id the table lacks (a static check), else
         * the read flag's toggle, a check-off and one Room transaction.
         */
        internal suspend fun toggleRead(progress: ExtrasProgress, catalog: BooksCatalog, id: String) {
            if (catalog.book(id) != null) progress.toggleRead(id)
        }

        /** The saved list id. Persisted: never change it (iOS R24). */
        const val LIST_ID: String = "extras.books"

        val PLACEHOLDER: String get() = tr("Search books")

        /** The progress plank: "Books, 0 of 26". */
        val PROGRESS_TITLE: String get() = tr("Books")

        /** The Kind section's stable pill key: never localized (iOS SVG-538, R51). */
        const val KIND_SECTION_KEY: String = "Kind"
        val KIND_TITLE: String get() = tr("Kind")
        val ALL_KINDS_TITLE: String get() = trc("ExtrasFeature", "All")
        val POWER_TITLE: String get() = tr("Power")
        val SKILL_TITLE: String get() = tr("Skill")

        /** The pill rows the list header shows (iOS `BooksListView.pills`). */
        val PILL_KEYS: List<String> = listOf(KIND_SECTION_KEY)

        /** All (the default), Power, Skill. iOS `kindSection`. */
        fun kindSection(kind: BookKind?, select: (BookKind?) -> Unit): ListDisplayOptionsMenu.Section =
            ListDisplayOptionsMenu.Section(
                key = KIND_SECTION_KEY,
                title = KIND_TITLE,
                choices = listOf(ALL_KINDS_TITLE to null, POWER_TITLE to BookKind.POWER, SKILL_TITLE to BookKind.SKILL)
                    .map { (title, value) ->
                        ListDisplayOptionsMenu.Choice(title, isOn = kind == value, isDefault = value == null) {
                            select(value)
                        }
                    },
            )

        /** The list as [catalog], [options], [searchText] and [kind] leave it: iOS `reload()` plus `visibleRows`. */
        fun state(
            catalog: BooksCatalog,
            options: ListDisplayOptions,
            searchText: String,
            kind: BookKind?,
        ): BooksListState {
            val rows = catalog.rows()
            val kindRows = if (kind == null) rows else rows.filter { catalog.book(it.id)?.kind == kind }
            val rules = TrackerListRules(options)
            return BooksListState(
                isLoaded = true,
                rows = rows,
                kindRows = kindRows,
                visibleRows = rules.visibleRows(kindRows, searchText),
                sections = rules.sections(kindRows, searchText),
                emptyState = rules.emptyState(kindRows, searchText),
                progress = TrackerListRules.progress(kindRows, PROGRESS_TITLE),
                kind = kind,
                options = options,
                search = searchText,
            )
        }
    }
}

/** One snapshot of a book's page: iOS `BookDetailViewModel`'s published values after `reload()`. */
data class BookDetailState(
    /** False until the farm's flags have been read once. */
    val isLoaded: Boolean = false,
    val isRead: Boolean = false,
    /** The farm season's possible Bookseller days; null for a book the Bookseller does not sell. */
    val booksellerLine: String? = null,
)

/**
 * One book's page (iOS `BookDetailViewModel`, `ExtrasViewModels.swift:102-152`): the Read box, its kind, what it does,
 * where it is had, and for a Bookseller-sold book the farm season's possible days. Built with [of]: null for an id
 * the table lacks.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BookDetailModel private constructor(
    val bookId: String,
    val title: String,
    /** "Power book" or "Skill book". */
    val kindLine: String,
    val effect: String,
    val sources: List<String>,
    val isSoldByBookseller: Boolean,
    private val source: BooksSource,
    /** The page's own scope (its `rememberCoroutineScope()`), not [source]'s: the state is collected there. */
    scope: CoroutineScope,
) {
    private val reads = MutableStateFlow(0)

    val state: StateFlow<BookDetailState> =
        reads.flatMapLatest { source.catalogs() }
            .map { catalog ->
                BookDetailState(
                    isLoaded = true,
                    isRead = catalog.isRead(bookId),
                    booksellerLine = if (isSoldByBookseller) catalog.booksellerLine() else null,
                )
            }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, BookDetailState())

    /** The box: the read flag, a check-off (the same write as the list row's). Then re-read. */
    suspend fun toggle() {
        source.write { progress, catalog -> BooksListModel.toggleRead(progress, catalog, bookId) }
        reads.value += 1
    }

    companion object {
        val READ_TITLE: String get() = tr("Read")
        val EFFECT_TITLE: String get() = tr("What it does")
        val SOURCES_TITLE: String get() = tr("Where to find")
        val BOOKSELLER_TITLE: String get() = tr("Bookseller")
        val POWER_BOOK: String get() = tr("Power book")
        val SKILL_BOOK: String get() = tr("Skill book")

        /** The page for [bookId] over [source]; null when the table lacks it. */
        fun of(bookId: String, source: BooksSource, scope: CoroutineScope): BookDetailModel? {
            val book = source.books.firstOrNull { it.id == bookId } ?: return null
            val names = BooksCatalog(source.books, source.booksellerVisits, items = source.items)
            return BookDetailModel(
                bookId = bookId,
                title = names.name(book),
                kindLine = if (book.kind == BookKind.POWER) POWER_BOOK else SKILL_BOOK,
                effect = book.effect,
                sources = book.sources.map { it.text },
                isSoldByBookseller = book.sources.any { it.kind == BookSourceKind.BOOKSELLER },
                source = source,
                scope = scope,
            )
        }
    }
}
