package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewColumnsLazyColumn
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListHeader
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowLeading
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.rememberLateRowsScrollState
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.villagers.BirthdayEntry
import com.pickledgames.stardewvalleyguide.villagers.BirthdaysModel
import kotlinx.coroutines.flow.first

/**
 * Birthdays (ASV-172), iOS `BirthdaysListViewController` (`Packages/BirthdaysFeature/Sources/BirthdaysFeature/
 * BirthdaysListViewController.swift` at `034ccf35`): under the bar ("Birthdays" over the farm line), one lazy list of
 * `Patterns/List`'s header ("Search villagers", "Sort & filter"), the season's calendar ([BirthdaysCalendar]), then a
 * row per birthday of that season (day, face, name), sorted by list `birthdays`' saved choice (in-game by day, or A–Z).
 * A face or a row opens that villager through [onOpenVillager].
 *
 * It opens on the current farm's season (Spring with no farm), read once, so a season stepped to survives a trip to a
 * villager and back. The search narrows the rows by name and never the calendar, and stepping the season keeps it; a
 * search that leaves no row in the season shows the no-matches row, whose tap clears the search.
 */
@Composable
fun BirthdaysScreen(deps: VillagersDependencies, onOpenVillager: (name: String) -> Unit, modifier: Modifier = Modifier) {
    // ASV-409: re-read on a content-pack change, so a pack villager's birthday follows the farm's packs.
    val model by produceState<BirthdaysModel?>(null, deps.guideData) {
        BirthdaysModel.follow(deps.guideData).collect { value = it }
    }
    // The bar's farm line: the shell's, drawn in the first frame (BACKLOG 10.1.8; iOS `installBarTitle`).
    val farmLine = rememberVillagersFarmLine(deps)
    // iOS `dependencies.currentSeason()`, read once when the screen is made.
    var season by rememberSaveable { mutableStateOf<Season?>(null) }
    LaunchedEffect(deps.farmStore) {
        if (season == null) season = deps.farmStore.currentFarm().first()?.context?.season ?: Season.SPRING
    }
    Birthdays(
        model = model,
        season = season,
        onSeasonChange = { season = it },
        store = deps.listDisplayOptions,
        onOpenVillager = onOpenVillager,
        modifier = modifier,
        farmName = farmLine,
    )
}

/**
 * The screen over [model] at [season] (either null while loading: the bar and header only). Split from
 * [BirthdaysScreen] so tests and goldens hand over the season and the farm line.
 */
@Composable
internal fun Birthdays(
    model: BirthdaysModel?,
    season: Season?,
    onSeasonChange: (Season) -> Unit,
    store: ListDisplayOptionsStore,
    onOpenVillager: (name: String) -> Unit,
    modifier: Modifier = Modifier,
    farmName: String? = null,
) {
    // A new screen (back from a villager) reads the store again, so it shows what another copy saved.
    val menu = remember(store) { birthdaysMenu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(options) { menu.layout(BirthdaysMetric.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val listSearch = StardewListSearch(search)
    val days = remember(model, season) { if (model != null && season != null) model.days(season) else null }
    val all = remember(model, season, options.sort) {
        if (model != null && season != null) model.rows(season, options.sort) else null
    }
    val rows = all?.filter { listSearch.matches(it.name) }
    val emptyState = if (rows != null && rows.isEmpty() && listSearch.isActive) ListEmptyState.NoMatches else null
    val open: (BirthdayEntry) -> Unit = { onOpenVillager(it.id) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(BirthdaysStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val scroll = rememberLateRowsScrollState(ready = rows != null && days != null)
            StardewColumnsLazyColumn(scroll, Modifier.weight(1f).fillMaxWidth()) {
                item(key = BirthdaysMetric.HEADER_KEY) {
                    StardewListHeader(
                        placeholder = BirthdaysStrings.SEARCH_PLACEHOLDER,
                        search = search,
                        onSearchChange = { search = it },
                        changedCount = layout.changedCount,
                        onOpenSheet = { sheetOpen = true },
                    )
                }
                if (season != null && days != null) {
                    item(key = BirthdaysMetric.CALENDAR_KEY) {
                        BirthdaysCalendar(season, days, onSeasonChange = onSeasonChange, onSelect = open)
                    }
                }
                if (emptyState != null) {
                    item(key = BirthdaysMetric.EMPTY_KEY) {
                        // iOS: the tap clears the query; the season stays.
                        StardewListEmptyState(emptyState, onClick = { search = "" })
                    }
                } else if (rows != null) {
                    stardewColumnItems(rows, "birthdays", key = { "${BirthdaysMetric.ROW_KEY_PREFIX}${it.id}" }) { entry, _ ->
                        BirthdayRow(entry, onClick = { open(entry) })
                    }
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = BirthdaysMetric.PILL_SECTIONS)
    }
}

/** List `birthdays`' menu: Sort only (in the sheet), no Completed section and no pill row: the arrows are the season. */
private fun birthdaysMenu(store: ListDisplayOptionsStore): ListDisplayOptionsMenu =
    ListDisplayOptionsMenu.saved(listId = BirthdaysMetric.LIST_ID, store = store, showsCompletedSection = false)

/**
 * A birthday's glass row, iOS `StardewRowContent` `.leading(day, accessibilityLabel: "Spring 4")`: the day, the
 * villager's face, the name and the arrow (it opens the villager). One TalkBack button: "Kent, Spring 4".
 */
@Composable
private fun BirthdayRow(entry: BirthdayEntry, onClick: () -> Unit) {
    StardewRow(
        title = entry.name,
        leading = StardewRowLeading("${entry.day}", entry.dateDisplay),
        sprite = entry.name,
        onOpen = onClick,
        modifier = Modifier.stardewRowInset().testTag(BirthdaysMetric.ROW_TAG),
    )
}

/** Birthdays' fixed values. */
object BirthdaysMetric {
    /** The list's saved entry (iOS `BirthdaysListViewController.listID`). */
    const val LIST_ID: String = "birthdays"

    /** No inline pill row (iOS `pills: []`): Sort is in the sheet. */
    val PILL_SECTIONS: List<String> = emptyList()

    const val HEADER_KEY: String = "birthdays.header"
    const val CALENDAR_KEY: String = "birthdays.calendar"
    const val EMPTY_KEY: String = "birthdays.empty"
    const val ROW_KEY_PREFIX: String = "birthdays.row."

    /** The calendar's test tag. */
    const val CALENDAR_TAG: String = "birthdays_calendar"

    /** Every list row's test tag; its content description is "Kent, Spring 4". */
    const val ROW_TAG: String = "birthdays_row"

    /** The plank's season name. */
    const val SEASON_TITLE_TAG: String = "birthdays_season"

    const val PREVIOUS_TAG: String = "birthdays_previous_season"
    const val NEXT_TAG: String = "birthdays_next_season"

    /** Day [day]'s test tag; its content description is its date ("Spring 4, Kent's birthday"). */
    fun dayTag(day: Int): String = "birthdays_day_$day"
}

/** The words Birthdays says. English only until the languages ticket (S9, decision D9). */
object BirthdaysStrings {
    val TITLE: String get() = tr("Birthdays")

    /** iOS `StardewListHeaderView.Placeholder.birthdays`. */
    val SEARCH_PLACEHOLDER: String get() = tr("Search villagers")

    val PREVIOUS_SEASON: String get() = tr("Previous season")
    val NEXT_SEASON: String get() = tr("Next season")

    /** Three letters each (iOS `BirthdaysCalendarView.weekdays`): "Thurs" would break mid-word in a narrow column. */
    val WEEKDAYS: List<String>
        get() = listOf(tr("Mon"), tr("Tue"), tr("Wed"), tr("Thu"), tr("Fri"), tr("Sat"), tr("Sun"))
}
