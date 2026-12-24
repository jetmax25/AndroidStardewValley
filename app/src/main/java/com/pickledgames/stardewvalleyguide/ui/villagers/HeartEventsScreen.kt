package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeaderFooter
import com.pickledgames.stardewvalleyguide.ui.design.StardewHeartMeter
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewMessage
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextStyle
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.villagers.HeartEventRow
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsModel
import com.pickledgames.stardewvalleyguide.villagers.HeartEventsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Heart Events (ASV-173), iOS `EventsListViewController` (`Packages/EventsFeature/Sources/EventsFeature/
 * EventsListViewController.swift` at `034ccf35`) over ASV-162's [HeartEventsModel]: under the bar ("Heart Events", or
 * "Abigail's Events" for one villager, over the farm line), one lazy list of `Patterns/List`'s header ("Search by
 * villager", "Sort & filter", the pill rows "Missing | All" and "Relevant now | Show all"; the sort, A–Z | Hearts, in
 * the sheet), then a glass row per event: the box, the villager's face and name, heart-number-heart, the arrow. No
 * plank (iOS SVG-484). List `events` holds the choices, for the whole list and for one villager's alike.
 *
 * The box marks the event seen in place ([HeartEventsModel.toggle], an edit run by [launchEdit]); a row that cannot be
 * ticked now ([HeartEventsState.lockReason]: a 14-heart event of someone not the spouse, Leo's before Ginger Island)
 * draws no box (iOS lines 187-188), and its page says why in place of **Mark Seen**. The row opens the event's page
 * through [onOpenEvent].
 *
 * [villagerName] keeps the list to that villager (route `villager/{name}/events`) and adds the hearts line under the
 * header ("Hearts: 4 of 10" / "Hearts: not set"); a villager the guide lists no events for says so. With no farm yet
 * the list shows its header and no rows, as Cooking does: there is nowhere to store a tick.
 */
@Composable
fun HeartEventsScreen(
    deps: VillagersDependencies,
    onOpenEvent: (id: Int) -> Unit,
    modifier: Modifier = Modifier,
    villagerName: String? = null,
) {
    // ASV-411: keyed on (farm id, viewed player): the viewed player's seen events, a tick landing on the player viewed
    // when it is written. The whole list (a root screen) draws the co-op chrome; one villager's (pushed) draws none.
    val key = rememberVillagersProgressKey(deps)
    // A new screen (back from an event) reads the store again, so it shows what another copy saved (iOS
    // `viewWillAppear`'s `displayMenu.reload()`).
    val menu = remember(deps.listDisplayOptions) { heartEventsMenu(deps.listDisplayOptions) }
    val model = remember(deps, key, villagerName) {
        key?.farmId?.let { farmId ->
            HeartEventsModel.forFarm(
                deps.guideData, deps.farmStore, farmId,
                playerId = key.playerId,
                villagerName = villagerName,
                writePlayer = { deps.writePlayer(farmId) },
            ).also { model -> model.show(menu.options.value) }
        }
    }
    LaunchedEffect(model, menu) { model?.let { m -> menu.options.collect { m.show(it) } } }
    val stateFlow: Flow<HeartEventsState?> = remember(model) { model?.state ?: flowOf(null) }
    val state by stateFlow.collectAsState(null)
    val scope = rememberCoroutineScope()
    HeartEventsList(
        state = state,
        menu = menu,
        title = HeartEventsStrings.title(villagerName),
        farmName = rememberVillagersFarmLine(deps),
        coop = if (villagerName == null) rememberVillagersCoopChrome(deps, CoopScreen.HEART_EVENTS) else null,
        onToggle = { event -> model?.let { scope.launchEdit { it.toggle(event) } } },
        onOpen = { event -> onOpenEvent(event.id) },
        modifier = modifier,
    )
}

/** Hands the list's saved choices to the model (iOS `apply(_:)`). */
private fun HeartEventsModel.show(options: ListDisplayOptions) {
    sort.value = options.sort
    showOnlyIncomplete.value = !options.showCompleted
    relevantNow.value = TrackerListState.relevantNow(options)
}

/**
 * List `events`' menu (iOS `displayMenu`): the sort with in-game titled "Hearts" after A–Z, A–Z until a choice is
 * saved; "Completed"; then "Relevant now" (extra `relevantNow`, `off` when off). The first two of [HeartEventsMetric.PILL_SECTIONS]
 * are pill rows, so the sheet holds the sort alone.
 */
internal fun heartEventsMenu(store: ListDisplayOptionsStore): ListDisplayOptionsMenu = ListDisplayOptionsMenu.saved(
    listId = HeartEventsMetric.LIST_ID,
    store = store,
    inGameSort = ListDisplayOptionsMenu.InGameSort.HEARTS,
    fallback = HeartEventsMetric.UNSAVED_OPTIONS,
    extraSections = { listOf(TrackerListState.relevantNowSection(it)) },
)

/**
 * The list over [state] (null while it loads, or with no farm: the bar and header only). Split from
 * [HeartEventsScreen] so goldens hand over a state. The search narrows the rows by the villager's name, the text a row
 * shows (iOS `matching`); then "Missing | All" applies ([HeartEventsState.visible]).
 */
@Composable
internal fun HeartEventsList(
    state: HeartEventsState?,
    menu: ListDisplayOptionsMenu,
    title: String,
    farmName: String?,
    onToggle: (HeartEventRow) -> Unit,
    onOpen: (HeartEventRow) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    val options by menu.options.collectAsState()
    val layout = remember(menu, options) { menu.layout(HeartEventsMetric.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val listSearch = StardewListSearch(search)
    val matching = state?.events?.filter { listSearch.matches(it.villagerName) }.orEmpty()
    val shown = state?.visible(matching).orEmpty()
    val emptyState = when {
        state == null || state.villagers.isEmpty() || shown.isNotEmpty() -> null
        listSearch.isActive && matching.isEmpty() && state.events.isNotEmpty() -> ListEmptyState.NoMatches
        else -> state.emptyState(matching)
    }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(title, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            StardewListScreen(
                placeholder = HeartEventsStrings.SEARCH_PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                pills = layout.pillSections(),
                onSelectPill = { section, choice -> layout.select(section, choice) },
                emptyState = emptyState,
                onEmptyState = { empty ->
                    // iOS `didSelectRowAt` on the message: all done shows completed again; no matches clears the
                    // search, or with no search turns "Relevant now" off.
                    when {
                        empty == ListEmptyState.AllDone -> menu.update { it.copy(showCompleted = true) }
                        listSearch.isActive -> search = ""
                        else -> menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF) }
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                // None for a villager the guide lists no events for, as iOS draws no section there.
                val heartsLine = state?.takeIf { it.villagers.isNotEmpty() }?.heartsLine
                if (heartsLine != null) {
                    // One villager's list says the hearts "Relevant now" reads: text over the rows, not a plank.
                    item(key = HeartEventsMetric.HEARTS_LINE_KEY) {
                        StardewHeaderFooter(
                            heartsLine,
                            Modifier.testTag(HeartEventsMetric.HEARTS_LINE_TAG),
                            style = StardewTextStyle.Footnote,
                            inset = false,
                        )
                    }
                }
                if (state != null && state.villagers.isEmpty()) {
                    // A villager the guide lists no heart events for.
                    item(key = HeartEventsMetric.NO_EVENTS_KEY) { StardewMessage(HeartEventsStrings.NO_EVENTS) }
                }
                stardewColumnItems(shown, "events", key = { "${HeartEventsMetric.ROW_KEY_PREFIX}${it.id}" }) { event, _ ->
                    StardewRow(
                        title = event.villagerName,
                        sprite = event.villagerName,
                        showsSprite = true,
                        // Gate G3: no box while the row cannot be ticked (iOS lines 187-188).
                        isChecked = if (state?.canTick(event) == true) event.isSeen else null,
                        onToggle = { onToggle(event) },
                        onOpen = { onOpen(event) },
                        hearts = event.hearts,
                        heartIcon = StardewHeartMeter.HEART_ICON,
                        modifier = Modifier.testTag(HeartEventsMetric.ROW_TAG).stardewRowInset(),
                    )
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = HeartEventsMetric.PILL_SECTIONS)
    }
}

/** Heart Events' fixed values. */
object HeartEventsMetric {
    /** One id for the whole list and for one villager's (iOS `EventsListViewController.listID`). Persisted. */
    const val LIST_ID: String = "events"

    /** "Missing | All", then "Relevant now | Show all" (iOS `pillSections`); the sort is in the sheet. */
    val PILL_SECTIONS: List<String> =
        listOf(ListDisplayOptionsMenu.COMPLETED_SECTION_KEY, TrackerListState.RELEVANT_NOW_SECTION_KEY)

    /** Before anything is saved: A–Z (iOS `unsavedOptions`). A saved choice, in-game included, still wins. */
    val UNSAVED_OPTIONS: ListDisplayOptions = ListDisplayOptions(sort = ListSort.ALPHABETICAL)

    const val HEARTS_LINE_KEY: String = "events.hearts"
    const val NO_EVENTS_KEY: String = "events.none"
    const val ROW_KEY_PREFIX: String = "events.row."

    /** Every event row's test tag; its content description is "Abigail, 2 hearts". */
    const val ROW_TAG: String = "heart_events_row"

    /** The one-villager list's hearts line. */
    const val HEARTS_LINE_TAG: String = "heart_events_hearts"
}

/** The words Heart Events says. English only until the languages ticket (S9, decision D9). */
object HeartEventsStrings {
    /** The whole list's bar (iOS `makeEventsScreen`'s title). */
    val TITLE: String get() = tr("Heart Events")

    /** iOS `StardewListHeaderView.Placeholder.heartEvents`. */
    val SEARCH_PLACEHOLDER: String get() = tr("Search by villager")

    /** iOS `emptyMessage()`. */
    val NO_EVENTS: String get() = tr("No heart events listed in the guide yet.")

    /** The bar: "Heart Events", or "Abigail's Events" for one villager's list (iOS `title`). */
    fun title(villagerName: String?): String = villagerName?.let { tr("%@'s Events", it) } ?: TITLE
}
