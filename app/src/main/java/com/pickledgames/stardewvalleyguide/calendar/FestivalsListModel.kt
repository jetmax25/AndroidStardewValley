package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One festival in the list: its name, its dates and when it next happens (iOS `FestivalListRow`). */
data class FestivalListRow(
    val festivalId: String,
    val name: String,
    /** "Summer 11 · in 5 days". */
    val subtitle: String,
    val daysUntil: Int,
) {
    val id: String get() = festivalId
}

/** One snapshot of the Festivals list: iOS `FestivalsViewModel` after `reload()`. */
data class FestivalsListState(
    /** False until the current farm has been read once: the list draws only its header. */
    val isLoaded: Boolean = false,
    /** The farm whose date the countdowns count from; null with no farm (the new-farm default date is used). */
    val farmId: Long? = null,
    val rows: List<FestivalListRow> = emptyList(),
    val emptyState: ListEmptyState? = null,
    val search: String = "",
    /** Whether past festivals are hidden (saved). */
    val hidesPast: Boolean = false,
    val options: ListDisplayOptions = ListDisplayOptions(),
)

/**
 * The year's festivals, the next one first (from the farm's date) with "in N days", or A–Z: iOS `FestivalsViewModel`
 * (`FestivalViewModels.swift:16-131` at `034ccf35`) without the view. "Hide past festivals" drops the ones this year
 * has already had. Display choices are device-wide, under [LIST_ID] (sort and the [HIDE_PAST_EXTRA] extra); the menu
 * has no Completed section and calls its in-game order "Next first".
 *
 * The farm's date is re-read on every change of the current farm (iOS `CalendarFarmObserver`: a new day, a date edit
 * or a farm switch); the tables never change, so nothing else is loaded per farm.
 */
class FestivalsListModel(
    private val tables: FestivalTables,
    /** The current farm, re-emitted on every change; null with no farm. */
    farm: Flow<StoredFarm?>,
    displayOptions: ListDisplayOptionsStore,
    /** The screen's own scope (A14): the state is collected there. */
    scope: CoroutineScope,
) {
    constructor(
        tables: FestivalTables,
        store: FarmStore,
        displayOptions: ListDisplayOptionsStore,
        scope: CoroutineScope,
    ) : this(tables, store.currentFarm(), displayOptions, scope)

    /** The search field's text ([PLACEHOLDER]); matched against the name only. */
    val search = MutableStateFlow("")

    /** Sort ("Next first" / A–Z) and the "Past festivals" section, saved under [LIST_ID]. */
    val menu: ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
        listId = LIST_ID,
        store = displayOptions,
        inGameSort = NEXT_FIRST_SORT,
        showsCompletedSection = false,
        extraSections = { listOf(pastSection(it)) },
    )

    /** The host pushes the festival's page here (iOS `openFestival`), with its id. */
    var openFestival: ((String) -> Unit)? = null

    val state: StateFlow<FestivalsListState> =
        combine(
            farm.map { stored -> stored?.id to (stored?.context ?: FarmContext.NEW_FARM_DEFAULT) }.distinctUntilChanged(),
            menu.options,
            search,
        ) { (farmId, today), options, text -> state(tables, farmId, today, options, text) }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, FestivalsListState())

    /** Whether past festivals are hidden (saved): [HIDE_PAST_EXTRA] is [HIDE_PAST_ON]. */
    val hidesPast: Boolean get() = hidesPast(menu.options.value)

    fun open(festivalId: String) {
        openFestival?.invoke(festivalId)
    }

    /** The no-matches row's way out: clear the search and show past festivals again. */
    @Suppress("UNUSED_PARAMETER")
    fun resolve(empty: ListEmptyState) {
        search.value = ""
        if (hidesPast) setHidesPast(false)
    }

    /** "Hide past festivals": saves [HIDE_PAST_EXTRA] = [HIDE_PAST_ON], or removes it. */
    fun setHidesPast(on: Boolean) {
        menu.update { it.withExtra(HIDE_PAST_EXTRA, if (on) HIDE_PAST_ON else null) }
    }

    private fun pastSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
        val hides = hidesPast(menu.options.value)
        return ListDisplayOptionsMenu.Section(
            key = PAST_SECTION_KEY,
            title = PAST_SECTION_TITLE,
            choices = listOf(
                ListDisplayOptionsMenu.Choice(SHOW_PAST_TITLE, pillTitle = tr("Show"), isOn = !hides, isDefault = true) {
                    setHidesPast(false)
                },
                ListDisplayOptionsMenu.Choice(HIDE_PAST_TITLE, pillTitle = tr("Hide"), isOn = hides) {
                    setHidesPast(true)
                },
            ),
        )
    }

    companion object {
        /** The saved list id. Persisted: never change it (iOS `listID`). */
        const val LIST_ID: String = "calendar.festivals"

        val PLACEHOLDER: String get() = tr("Search festivals")

        val SCREEN_TITLE: String get() = tr("Festivals")

        /** The extra saved while past festivals are hidden (absent: shown). Persisted: never change it. */
        const val HIDE_PAST_EXTRA: String = "hidePast"

        /** [HIDE_PAST_EXTRA]'s value when hidden. Persisted: never change it. */
        const val HIDE_PAST_ON: String = "on"

        /** The section's stable key (pill and menu identity, never localized). iOS `pastSectionTitle`. */
        val PAST_SECTION_KEY: String = L("Past festivals")

        /** The section's words. iOS `pastSectionName`. */
        val PAST_SECTION_TITLE: String get() = tr("Past festivals")

        val SHOW_PAST_TITLE: String get() = tr("Show past festivals")

        val HIDE_PAST_TITLE: String get() = tr("Hide past festivals")

        /** The in-game order here is "next first": the sort section names it so. */
        val NEXT_FIRST_SORT: ListDisplayOptionsMenu.InGameSort
            get() = ListDisplayOptionsMenu.InGameSort(title = tr("Next first"), pillTitle = trc("CalendarFeature", "Next"))

        fun hidesPast(options: ListDisplayOptions): Boolean = options.extras[HIDE_PAST_EXTRA] == HIDE_PAST_ON

        /** The list as [today], [options] and [searchText] leave it (iOS `reload()`, `FestivalViewModels.swift:78-103`). */
        fun state(
            tables: FestivalTables,
            farmId: Long?,
            today: FarmContext,
            options: ListDisplayOptions,
            searchText: String,
        ): FestivalsListState {
            val hidesPast = hidesPast(options)
            val query = StardewListSearch(searchText)
            val alphabetical = options.sort == ListSort.ALPHABETICAL
            val shown = tables.festivals
                .map { it to FestivalOccurrence.of(it, today) }
                .filter { !hidesPast || !it.second.isPastThisYear }
                .filter { query.matches(it.first.name) }
                .sortedWith(
                    if (alphabetical) {
                        compareBy<Pair<FestivalRow, FestivalOccurrence>>({ it.first.name }, { it.first.inGameOrder })
                    } else {
                        compareBy<Pair<FestivalRow, FestivalOccurrence>>({ it.second.daysUntil }, { it.first.inGameOrder })
                    },
                )
            val rows = shown.map { (festival, occurrence) ->
                FestivalListRow(
                    festivalId = festival.id,
                    name = festival.name,
                    subtitle = "${FestivalText.dates(festival)} · ${FestivalText.countdown(occurrence, today.year)}",
                    daysUntil = occurrence.daysUntil,
                )
            }
            val emptyState = if (rows.isEmpty()) {
                ListEmptyState.resolve(
                    hidingCompleted = false,
                    matchesWithCompleted = false,
                    filtersActive = query.isActive || hidesPast,
                )
            } else {
                null
            }
            return FestivalsListState(true, farmId, rows, emptyState, searchText, hidesPast, options)
        }
    }
}
