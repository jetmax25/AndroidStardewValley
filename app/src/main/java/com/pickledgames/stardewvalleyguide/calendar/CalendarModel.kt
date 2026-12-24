package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// ASV-504: the Calendar screen's model, iOS `CalendarViewModel` (`CalendarViewModel.swift:12-35, 67-158, 177-226,
// 291-363` at `034ccf35`). The days come from [CalendarEngine]; this decides which season the grid shows, which cell
// is today, each cell's words, the "Upcoming 7 days" rows and the Festivals row. The kind filters are
// [CalendarFilters] in the `calendar` list's saved extras, device-wide (no farm). ASV-505 adds the day sheet
// (`:37-64, 228-289, 309-320`) and the farm's to-dos due on each day (`:160-175`, SVG-414).

/** One day of the grid (iOS `CalendarCell`): its number, the kinds drawn as icons, and what TalkBack reads. */
data class CalendarCell(
    val day: Int,
    val weekday: FarmWeekday,
    /** The kinds the day has after the filters, each once, in [CalendarEntryKind] order. */
    val kinds: List<CalendarEntryKind>,
    /** The farm's own day, on the season and year the grid shows. */
    val isToday: Boolean,
    /** "Spring 4, Monday, today: Vera's birthday; Traveling Cart" (iOS `accessibilityLabel`). */
    val label: String,
) {
    val id: Int get() = day
}

/** One "Upcoming 7 days" row (iOS `CalendarUpcomingDay`): the date and what is on it. */
data class CalendarUpcomingDay(
    val day: CalendarDay,
    /** "Spring 12 · Tuesday". */
    val title: String,
    /** The entries' names, "Vera's birthday, Traveling Cart". */
    val subtitle: String,
) {
    val id: String get() = "${day.season.raw}-${day.day}-${day.year}"
}

/** A season of a farm year: the month the grid shows. */
data class CalendarMonth(val season: Season, val year: Int)

/** One date of a farm year: the day a sheet is open on. */
data class CalendarDate(val season: Season, val day: Int, val year: Int)

/**
 * A day's sheet (iOS `CalendarDaySheet`): the entries a tap can follow, as [rows], and the rest as one card of [facts].
 */
data class CalendarDaySheet(
    val day: CalendarDay,
    /** "Spring 4 · Monday". */
    val title: String,
    val rows: List<Row>,
    /**
     * Lines with no tap: closures with their notes, the cart, the Bookseller, Krobus, the Night Market, a rerun, a
     * to-do, a festival with no opener; [NOTHING] when the day has nothing on.
     */
    val facts: List<String>,
) {
    val id: String get() = "${day.season.raw}-${day.day}-${day.year}"

    /** A line that opens something: a birthday's villager, a named recipe's item, a festival. */
    data class Row(val title: String, val subtitle: String?, val target: Target) {
        val id: String get() = title
    }

    /** Where a [Row] goes (iOS `Row.Target`). */
    sealed interface Target {
        /** [id] is the villager's name, as `CalendarEntry.Birthday.villagerId`. */
        data class Villager(val id: String) : Target

        /** [id] is the recipe's item id. */
        data class Item(val id: String) : Target

        /** [id] is `FestivalRow.id`. */
        data class Festival(val id: String) : Target
    }

    companion object {
        val NOTHING: String get() = tr("Nothing on this day")
    }
}

/** One snapshot of the Calendar screen: iOS `CalendarViewModel`'s published values after `reload()`. */
data class CalendarModelState(
    /** False until the current farm has been read once: the screen draws only its header. */
    val isLoaded: Boolean = false,
    /** The farm whose date is today; null with no farm (the new-farm default date is used). */
    val farmId: Long? = null,
    val season: Season = Season.SPRING,
    val year: Int = 1,
    /** "Spring · Year 1": the season and year on the grid. */
    val monthTitle: String = CalendarText.month(Season.SPRING, 1),
    val cells: List<CalendarCell> = emptyList(),
    val upcoming: List<CalendarUpcomingDay> = emptyList(),
    /** The grid shows a season other than the farm's, so "Back to today" is offered. */
    val isPagedAway: Boolean = false,
    /** False on Spring of year 1: no season before it. */
    val canGoBack: Boolean = false,
    /** The Festivals row's second line, "Next: Luau · in 5 days"; null with no festivals. */
    val festivalsSubtitle: String? = null,
    /** The kind filters as saved (device-wide). */
    val filters: CalendarFilters = CalendarFilters(),
)

/**
 * The Calendar screen's model. The farm's date is re-read on every change of the current farm (iOS
 * `CalendarFarmObserver`: a new day, a date edit or a farm switch); the saved filters are observed, so a filter saved
 * by another copy of the `calendar` list redraws the grid (iOS re-reads on appearance).
 *
 * The grid follows the farm's season until the user pages away ([pagedTo] non-null); paging back onto the farm's
 * season, or [showToday], follows it again. A holder that outlives the screen (A22) keeps the model, and with it
 * [pagedTo], across a configuration change; [pagedTo]'s first value is the constructor's.
 *
 * The farm's to-dos (ASV-505): every cell, upcoming day and sheet gets the to-dos due that day appended last while
 * `filter.todo` is on (iOS `withTodos`), read from `todos(farmId)` for the farm the state is built for; the model
 * re-reads when that farm's to-dos change (iOS re-reads on appearance), and a farm switch drops the old farm's watch.
 * With no farm there are none. The month and the open sheet are built apart from the same inputs, so opening or
 * closing a sheet builds one day (iOS `select` builds one), never the month.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarModel(
    private val engine: CalendarEngine,
    private val festivals: FestivalTables,
    /** The calendar tables' shop closures, with their notes: the day sheet's facts (ASV-505). */
    internal val shopClosures: List<ShopClosureRow>,
    /** The calendar tables' recurring events, with their notes: the day sheet's facts (ASV-505). */
    internal val recurringEvents: List<RecurringEventRow>,
    /** An item's name from the item graph, or null when it has none (the recipe's id is shown then). */
    private val itemName: (String) -> String?,
    /** The current farm, re-emitted on every change; null with no farm. */
    farm: Flow<StoredFarm?>,
    displayOptions: ListDisplayOptionsStore,
    /** The holder's scope (A22): the state and the saved-filter watch are collected there. */
    scope: CoroutineScope,
    pagedTo: CalendarMonth? = null,
    /** Farm id → its to-dos ([CalendarTodoSource.forFarms] in the app); none by default. */
    private val todos: (Long) -> CalendarTodoSource? = { null },
) {
    constructor(
        engine: CalendarEngine,
        festivals: FestivalTables,
        shopClosures: List<ShopClosureRow>,
        recurringEvents: List<RecurringEventRow>,
        itemName: (String) -> String?,
        store: FarmStore,
        displayOptions: ListDisplayOptionsStore,
        scope: CoroutineScope,
        pagedTo: CalendarMonth? = null,
        todos: (Long) -> CalendarTodoSource? = { null },
    ) : this(
        engine, festivals, shopClosures, recurringEvents, itemName, store.currentFarm(), displayOptions, scope, pagedTo,
        todos,
    )

    /** No Sort and no Completed section: one Show / Hide section per kind, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        showsSortSection = false,
        showsCompletedSection = false,
        extraSections = ::filterSections,
    )

    /** The host pushes the festival list here (the Festivals row; iOS `openFestivals`). */
    var openFestivals: (() -> Unit)? = null

    /** The host pushes villager [id]'s page here (a birthday row; iOS `showVillager`). */
    var showVillager: ((String) -> Unit)? = null

    /** The host opens item [id]'s page here (a named recipe's row; iOS `openItem`). */
    var openItem: ((String) -> Unit)? = null

    private val festivalOpener = MutableStateFlow(false)

    /**
     * The host pushes festival [id]'s page here (iOS `showFestival`, optional as there). While it is null a festival is
     * a sheet fact, not a row; setting or clearing it rebuilds the open sheet.
     */
    var showFestival: ((String) -> Unit)? = null
        set(value) {
            field = value
            festivalOpener.value = value != null
        }

    /** The day whose sheet is open; null when closed. */
    private val openDay = MutableStateFlow<CalendarDate?>(null)

    private val pagedState = MutableStateFlow(pagedTo)

    /** The month the user paged to; null while the grid follows the farm's season (iOS `followsFarm`). */
    val pagedTo: StateFlow<CalendarMonth?> = pagedState.asStateFlow()

    /** The latest farm read: its id and date. Null until the farm flow first emits. */
    private val today = MutableStateFlow<Pair<Long?, FarmContext>?>(null)

    val state: StateFlow<CalendarModelState>

    /**
     * The open day's sheet (iOS `daySheet`); null when closed. Built apart from the month, for the open day only, and
     * rebuilt on every change of the farm read, its to-dos, the saved filters or the festival opener.
     */
    val daySheet: StateFlow<CalendarDaySheet?>

    init {
        farm.map { stored -> stored?.id to (stored?.context ?: FarmContext.NEW_FARM_DEFAULT) }
            .distinctUntilChanged()
            .onEach { today.value = it }
            .launchIn(scope)
        // A save by another copy of the list (the same id) moves this menu's options too.
        displayOptions.observe(LIST_ID).onEach { menu.reload() }.launchIn(scope)
        // The farm, then its to-dos: a farm switch drops the old farm's watch; every change of the to-dos re-reads.
        val farmAndTodos = today.filterNotNull().flatMapLatest { (farmId, context) ->
            val source = farmId?.let(todos)
            (source?.changes ?: flowOf(null)).map { due -> FarmRead(farmId, context, due) }
        }
        val inputs = combine(farmAndTodos, menu.options) { farm, options ->
            Inputs(farm, CalendarFilters.fromExtras(options.extras))
        }.stateIn(scope, SharingStarted.Eagerly, null)
        state = combine(inputs.filterNotNull(), pagedState) { inputs, paged -> state(inputs, paged) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, CalendarModelState())
        daySheet = combine(inputs.filterNotNull(), openDay, festivalOpener) { inputs, open, opensFestivals ->
            open?.let { date ->
                val day = engine.day(date.season, date.day, date.year, inputs.filters)
                sheet(withTodos(day, inputs.filters, inputs.farm.due), opensFestivals)
            }
        }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, null)
    }

    /** One read of the farm: its id and date, and its to-dos due as last read (null with no farm). */
    private class FarmRead(val farmId: Long?, val context: FarmContext, val due: CalendarTodosDue?)

    /** What both the month and the open sheet are built from: the farm read and the saved filters. */
    private class Inputs(val farm: FarmRead, val filters: CalendarFilters)

    /** Whether the grid follows the farm's season (iOS `followsFarm`). */
    val followsFarm: Boolean get() = pagedState.value == null

    // Paging (iOS `:194-226`)

    fun showPreviousSeason() {
        pagedState.update { paged ->
            val shown = paged ?: farmMonth() ?: return@update paged
            if (!canGoBack(shown)) return@update paged
            val index = shown.season.ordinal
            if (index == 0) page(Season.WINTER, shown.year - 1) else page(Season.entries[index - 1], shown.year)
        }
    }

    fun showNextSeason() {
        pagedState.update { paged ->
            val shown = paged ?: farmMonth() ?: return@update paged
            val index = shown.season.ordinal
            if (index == Season.entries.size - 1) {
                page(Season.SPRING, shown.year + 1)
            } else {
                page(Season.entries[index + 1], shown.year)
            }
        }
    }

    /** Back to the farm's season, following it again. */
    fun showToday() {
        pagedState.value = null
    }

    /** Landing on the farm's own season follows it again (iOS `followsFarm = !isPagedAway`). */
    private fun page(season: Season, year: Int): CalendarMonth? {
        val month = CalendarMonth(season, maxOf(year, 1))
        return if (month == farmMonth()) null else month
    }

    private fun farmMonth(): CalendarMonth? = today.value?.second?.let { CalendarMonth(it.season, it.year) }

    // Day sheet (iOS `:228-289`)

    /**
     * Opens day [day] of the season on the grid: the month [state] draws (iOS `season` / `year`), which a tapped cell
     * belongs to. Not the page or the farm's date: after a page or a new day they move first, and [state] follows one
     * build later, so a cell tapped in between would open the next month's day.
     */
    fun select(day: Int) {
        val drawn = state.value
        openDay.value = CalendarDate(drawn.season, day, drawn.year)
    }

    /** Opens an upcoming day's sheet. */
    fun open(upcoming: CalendarUpcomingDay) {
        openDay.value = CalendarDate(upcoming.day.season, upcoming.day.day, upcoming.day.year)
    }

    /** Closes the sheet (Done, a swipe down). [daySheet] reads null from its next value. */
    fun closeSheet() {
        openDay.value = null
    }

    /**
     * Follows a sheet row: closes the sheet, then the villager's page, the recipe's item or the festival. Once per open
     * sheet: [daySheet] still shows the closed sheet until its next value, and a second tap in that gap (iOS clears at
     * once) does nothing.
     */
    fun perform(row: CalendarDaySheet.Row) {
        if (openDay.getAndUpdate { null } == null) return
        when (val target = row.target) {
            is CalendarDaySheet.Target.Villager -> showVillager?.invoke(target.id)
            is CalendarDaySheet.Target.Item -> openItem?.invoke(target.id)
            is CalendarDaySheet.Target.Festival -> showFestival?.invoke(target.id)
        }
    }

    /**
     * [day]'s sheet (iOS `sheet(for:)`): a birthday, a named recipe and (with a festival opener, [opensFestivals]) a
     * festival are rows, the festival's subtitle its location; everything else is a fact, "<name> · <note>"; "Nothing on
     * this day" when the day has nothing on.
     */
    fun sheet(day: CalendarDay, opensFestivals: Boolean): CalendarDaySheet {
        val rows = mutableListOf<CalendarDaySheet.Row>()
        val facts = mutableListOf<String>()
        for (entry in day.entries) {
            when (entry) {
                is CalendarEntry.Birthday ->
                    rows += CalendarDaySheet.Row(name(entry), null, CalendarDaySheet.Target.Villager(entry.villagerId))
                is CalendarEntry.Festival -> if (opensFestivals) {
                    rows += CalendarDaySheet.Row(
                        name(entry), festivals.festival(entry.festivalId)?.location,
                        CalendarDaySheet.Target.Festival(entry.festivalId),
                    )
                } else {
                    facts += name(entry)
                }
                is CalendarEntry.QueenOfSauce -> if (entry.recipeItemId != null) {
                    rows += CalendarDaySheet.Row(name(entry), null, CalendarDaySheet.Target.Item(entry.recipeItemId))
                } else {
                    facts += fact(entry)
                }
                is CalendarEntry.ShopClosure -> facts += closureFact(entry.shopName, day)
                // Listed with the day's other entries; ticking it stays Notes & To-dos' box (iOS SVG-414).
                is CalendarEntry.Todo -> facts += name(entry)
                CalendarEntry.Bookseller, CalendarEntry.TravelingCart -> facts += fact(entry)
                CalendarEntry.KrobusSpecial, CalendarEntry.NightMarket -> facts += fact(entry)
            }
        }
        if (rows.isEmpty() && facts.isEmpty()) facts += CalendarDaySheet.NOTHING
        return CalendarDaySheet(day, CalendarText.date(day), rows, facts)
    }

    /** "<name> · <note>", the note left out when there is none or it is empty. */
    private fun fact(entry: CalendarEntry): String =
        listOfNotNull(name(entry), note(entry)).filter { it.isNotEmpty() }.joinToString(" · ")

    /**
     * "Blacksmith closed · Clint's check-up · The Friday closure starts only after …": the day's dated note, then the
     * shop's own note, shown whatever the condition (iOS `closureFact`).
     */
    private fun closureFact(shopName: String, day: CalendarDay): String {
        val shop = shopClosures.firstOrNull { it.shopName == shopName }
        val dated = shop?.extraClosures?.firstOrNull { it.season == day.season.raw && it.day == day.day }?.note
        return listOfNotNull(tr("%@ closed", shopName), dated, shop?.note).filter { it.isNotEmpty() }.joinToString(" · ")
    }

    /** A fact's note (iOS `note(of:)`): fixed words for a rerun and the Bookseller, else the recurring event's own. */
    private fun note(entry: CalendarEntry): String? {
        when (entry) {
            is CalendarEntry.QueenOfSauce -> return if (entry.recipeItemId == null) RERUN_NOTE else null
            CalendarEntry.Bookseller -> return BOOKSELLER_NOTE
            else -> Unit
        }
        // The engine's one decoder of a row's kind (sprint-7a README decision 10): a row whose kind it does not know,
        // or `other`, names no entry, so it never gives a note.
        val kind = CalendarEngine.RecurringKind.entries.firstOrNull { it.entry != null && it.entry == entry }
            ?: return null
        return recurringEvents.firstOrNull { CalendarEngine.RecurringKind.fromRaw(it.kind) == kind }?.note
    }

    // To-dos (iOS `:160-175`, SVG-414)

    /**
     * [day] with the to-dos [todosDue] answers for it appended (iOS `withTodos`): `TODO` is the last kind, so the kind
     * order holds. Nothing is asked while `filter.todo` is off, or with no farm.
     */
    private fun withTodos(day: CalendarDay, filters: CalendarFilters, todosDue: CalendarTodosDue?): CalendarDay {
        if (todosDue == null || !filters.isEnabled(CalendarEntryKind.TODO)) return day
        val due = todosDue(day.season, day.day, day.year)
        if (due.isEmpty()) return day
        return day.copy(entries = day.entries + due.map { CalendarEntry.Todo(it.id, it.title) })
    }

    // Festivals (iOS `:177-192`)

    /** Opens the festival list. */
    fun showFestivals() {
        openFestivals?.invoke()
    }

    // Filters (iOS `:338-363`)

    /**
     * Saves one kind's filter: `filter.<kind>` = `"off"` when hidden, no key when shown. Decided inside the menu's
     * `update` from the options it holds then, so two choices in a row both land.
     */
    fun setShown(shown: Boolean, kind: CalendarEntryKind) {
        menu.update { options ->
            val filters = CalendarFilters.fromExtras(options.extras).withEnabled(kind, shown)
            options.copy(extras = filters.encodedInto(options.extras))
        }
    }

    /** One sheet section per kind, "Show birthdays" (the default) or "Hide birthdays". */
    private fun filterSections(menu: ListDisplayOptionsMenu): List<ListDisplayOptionsMenu.Section> {
        val filters = CalendarFilters.fromExtras(menu.options.value.extras)
        return CalendarEntryKind.entries.map { kind ->
            ListDisplayOptionsMenu.Section(
                key = CalendarText.kindKey(kind),
                title = CalendarText.kindTitle(kind),
                choices = listOf(
                    ListDisplayOptionsMenu.Choice(
                        CalendarText.showChoice(kind), isOn = filters.isEnabled(kind), isDefault = true,
                    ) { setShown(true, kind) },
                    ListDisplayOptionsMenu.Choice(CalendarText.hideChoice(kind), isOn = !filters.isEnabled(kind)) {
                        setShown(false, kind)
                    },
                ),
            )
        }
    }

    // Words (iOS `:291-336`)

    /** What a cell, an upcoming row and TalkBack call an entry (iOS `name(of:)`). */
    fun name(entry: CalendarEntry): String = when (entry) {
        is CalendarEntry.Birthday -> trc("CalendarFeature", "%@'s birthday", entry.villagerId)
        is CalendarEntry.Festival -> festivals.festival(entry.festivalId)?.name ?: entry.festivalId
        is CalendarEntry.ShopClosure -> tr("%@ closed", entry.shopName)
        is CalendarEntry.QueenOfSauce -> entry.recipeItemId
            ?.let { tr("Queen of Sauce: %@", itemName(it) ?: it) }
            ?: tr("Queen of Sauce rerun")
        CalendarEntry.Bookseller -> tr("Bookseller may visit")
        CalendarEntry.TravelingCart -> tr("Traveling Cart")
        CalendarEntry.KrobusSpecial -> tr("Krobus's special")
        CalendarEntry.NightMarket -> tr("Night Market")
        is CalendarEntry.Todo -> tr("To-do: %@", entry.title)
    }

    /** "Spring 4, Thursday, today: Vera's birthday; Traveling Cart" (iOS `cellLabel`). */
    fun cellLabel(day: CalendarDay, isToday: Boolean): String {
        val date = "${CalendarText.season(day.season)} ${day.day}, ${CalendarText.weekday(day.weekday)}"
        val head = if (isToday) tr("%@, today", date) else date
        if (day.entries.isEmpty()) return head
        return "$head: " + day.entries.joinToString("; ") { name(it) }
    }

    /**
     * The Festivals row's second line: the next festival, by (days until, in-game order), and when (iOS
     * `festivalsSubtitle`). The festivals are [FestivalTables]' (its one drop rule).
     */
    fun festivalsSubtitle(today: FarmContext): String? =
        festivals.festivals
            .map { it to FestivalOccurrence.of(it, today) }
            .minWithOrNull(compareBy({ it.second.daysUntil }, { it.first.inGameOrder }))
            ?.let { (festival, occurrence) ->
                tr("Next: %@ · %@", festival.name, FestivalText.countdown(occurrence, today.year))
            }

    /** Everything the screen shows, as iOS `reload()` (`:131-158`) leaves it. */
    private fun state(inputs: Inputs, paged: CalendarMonth?): CalendarModelState {
        val farm = inputs.farm
        val today = farm.context
        val season = paged?.season ?: today.season
        val year = paged?.year ?: today.year
        val filters = inputs.filters
        val showingToday = season == today.season && year == today.year
        val cells = engine.month(season, year, filters).map { engineDay ->
            val day = withTodos(engineDay, filters, farm.due)
            val isToday = showingToday && day.day == today.day
            CalendarCell(day.day, day.weekday, kinds(day), isToday, cellLabel(day, isToday))
        }
        val upcoming = engine.days(after = today, count = UPCOMING_DAYS, filters = filters)
            .map { withTodos(it, filters, farm.due) }
            .filter { it.entries.isNotEmpty() }
            .map { day ->
                CalendarUpcomingDay(day, CalendarText.date(day), day.entries.joinToString(", ") { name(it) })
            }
        return CalendarModelState(
            isLoaded = true,
            farmId = farm.farmId,
            season = season,
            year = year,
            monthTitle = CalendarText.month(season, year),
            cells = cells,
            upcoming = upcoming,
            isPagedAway = !showingToday,
            canGoBack = canGoBack(CalendarMonth(season, year)),
            festivalsSubtitle = festivalsSubtitle(today),
            filters = filters,
        )
    }

    companion object {
        /** The list id the kind filters are saved under. Persisted: never change it (iOS `listID`). */
        const val LIST_ID: String = "calendar"

        val SCREEN_TITLE: String get() = tr("Calendar")
        val UPCOMING_TITLE: String get() = tr("Upcoming 7 days")
        val UPCOMING_EMPTY: String get() = tr("Nothing in the next 7 days")
        val PREVIOUS_TITLE: String get() = tr("Previous season")
        val NEXT_TITLE: String get() = tr("Next season")
        val TODAY_TITLE: String get() = tr("Back to today")

        /** A rerun's note: it names no recipe. */
        val RERUN_NOTE: String get() = tr("An earlier recipe, chosen at random")

        /** The Bookseller's note: the data lists each season's possible days. */
        val BOOKSELLER_NOTE: String get() = tr("One of the season's possible days; the visit days are random")

        /** The row that opens the festival list: its title is that screen's bar title. */
        val FESTIVALS_TITLE: String get() = FestivalsListModel.SCREEN_TITLE

        /** How many days after the farm's day "Upcoming" looks at. */
        const val UPCOMING_DAYS: Int = 7

        /** No season before Spring of year 1. */
        fun canGoBack(month: CalendarMonth): Boolean = !(month.season == Season.SPRING && month.year == 1)

        /** The kinds [day] has, each once, in [CalendarEntryKind] order (iOS `kinds(of:)`). */
        fun kinds(day: CalendarDay): List<CalendarEntryKind> {
            val present = day.entries.mapTo(HashSet()) { it.kind }
            return CalendarEntryKind.entries.filter { it in present }
        }
    }
}
