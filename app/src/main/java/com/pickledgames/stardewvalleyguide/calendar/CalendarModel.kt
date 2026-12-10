package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

// ASV-504: the Calendar screen's model, iOS `CalendarViewModel` (`CalendarViewModel.swift:12-35, 67-158, 177-226,
// 291-363` at `034ccf35`) without the day sheet and the to-dos (ASV-505). The days come from [CalendarEngine]; this
// decides which season the grid shows, which cell is today, each cell's words, the "Upcoming 7 days" rows and the
// Festivals row. The kind filters are [CalendarFilters] in the `calendar` list's saved extras, device-wide (no farm).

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
 */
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
    ) : this(
        engine, festivals, shopClosures, recurringEvents, itemName, store.currentFarm(), displayOptions, scope, pagedTo,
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

    private val pagedState = MutableStateFlow(pagedTo)

    /** The month the user paged to; null while the grid follows the farm's season (iOS `followsFarm`). */
    val pagedTo: StateFlow<CalendarMonth?> = pagedState.asStateFlow()

    /** The latest farm read: its id and date. Null until the farm flow first emits. */
    private val today = MutableStateFlow<Pair<Long?, FarmContext>?>(null)

    val state: StateFlow<CalendarModelState>

    init {
        farm.map { stored -> stored?.id to (stored?.context ?: FarmContext.NEW_FARM_DEFAULT) }
            .distinctUntilChanged()
            .onEach { today.value = it }
            .launchIn(scope)
        // A save by another copy of the list (the same id) moves this menu's options too.
        displayOptions.observe(LIST_ID).onEach { menu.reload() }.launchIn(scope)
        state = combine(today.filterNotNull(), menu.options, pagedState) { (farmId, context), options, paged ->
            state(farmId, context, options, paged)
        }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, CalendarModelState())
    }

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
        is CalendarEntry.Birthday -> "${entry.villagerId}'s birthday"
        is CalendarEntry.Festival -> festivals.festival(entry.festivalId)?.name ?: entry.festivalId
        is CalendarEntry.ShopClosure -> "${entry.shopName} closed"
        is CalendarEntry.QueenOfSauce -> entry.recipeItemId
            ?.let { "Queen of Sauce: ${itemName(it) ?: it}" }
            ?: "Queen of Sauce rerun"
        CalendarEntry.Bookseller -> "Bookseller may visit"
        CalendarEntry.TravelingCart -> "Traveling Cart"
        CalendarEntry.KrobusSpecial -> "Krobus's special"
        CalendarEntry.NightMarket -> "Night Market"
    }

    /** "Spring 4, Thursday, today: Vera's birthday; Traveling Cart" (iOS `cellLabel`). */
    fun cellLabel(day: CalendarDay, isToday: Boolean): String {
        val date = "${CalendarText.season(day.season)} ${day.day}, ${CalendarText.weekday(day.weekday)}"
        val head = if (isToday) "$date, today" else date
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
                "Next: ${festival.name} · ${FestivalText.countdown(occurrence, today.year)}"
            }

    /** Everything the screen shows, as iOS `reload()` (`:131-158`) leaves it. */
    private fun state(
        farmId: Long?,
        today: FarmContext,
        options: ListDisplayOptions,
        paged: CalendarMonth?,
    ): CalendarModelState {
        val season = paged?.season ?: today.season
        val year = paged?.year ?: today.year
        val filters = CalendarFilters.fromExtras(options.extras)
        val showingToday = season == today.season && year == today.year
        val cells = engine.month(season, year, filters).map { day ->
            val isToday = showingToday && day.day == today.day
            CalendarCell(day.day, day.weekday, kinds(day), isToday, cellLabel(day, isToday))
        }
        val upcoming = engine.days(after = today, count = UPCOMING_DAYS, filters = filters)
            .filter { it.entries.isNotEmpty() }
            .map { day ->
                CalendarUpcomingDay(day, CalendarText.date(day), day.entries.joinToString(", ") { name(it) })
            }
        return CalendarModelState(
            isLoaded = true,
            farmId = farmId,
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

        const val SCREEN_TITLE: String = "Calendar"
        const val UPCOMING_TITLE: String = "Upcoming 7 days"
        const val UPCOMING_EMPTY: String = "Nothing in the next 7 days"
        const val PREVIOUS_TITLE: String = "Previous season"
        const val NEXT_TITLE: String = "Next season"
        const val TODAY_TITLE: String = "Back to today"

        /** The row that opens the festival list: its title is that screen's bar title. */
        const val FESTIVALS_TITLE: String = FestivalsListModel.SCREEN_TITLE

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
