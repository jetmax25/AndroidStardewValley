package com.pickledgames.stardewvalleyguide.ui.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.calendar.FestivalsListModel
import com.pickledgames.stardewvalleyguide.calendar.FestivalsListState
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** The Festivals list's test tags (iOS accessibility identifiers). */
object FestivalsListMetric {
    /** The list under the bar. */
    const val LIST_TAG: String = "calendar.festivals.list"

    /** A festival's row (iOS `calendar.festival.<id>`). */
    fun rowTag(festivalId: String): String = "calendar.festival.$festivalId"
}

/**
 * The Festivals list (ASV-508): iOS `FestivalsView` / `FestivalRows` (`FestivalViews.swift:10-46` at `034ccf35`) and
 * `FestivalsHostingController` (`CalendarFeature.swift:183-212`) over ASV-502's [FestivalsListModel]. The bar
 * "Festivals" with the farm line and no co-op chrome (a pushed page, LANES rule 15), then `Patterns/List`: "Search
 * festivals", "Sort & filter" (the [StardewFilterSheet] over the model's menu: "Next first" / A–Z and "Past
 * festivals"), a row per festival ("<name>, <subtitle>", one stop, a tap opens its page) or the shared no-matches row,
 * whose tap clears the search and shows past festivals again ([FestivalsListModel.resolve]).
 *
 * [model] null (the tables load) or not yet loaded draws the list's header alone (LANES rule 6). The search text is the
 * screen's saved state ([search], A13), handed to the model. No Report button: not a `ReportableScreen` on iOS.
 */
@Composable
fun FestivalsListScreen(
    model: FestivalsListModel?,
    farmName: String?,
    search: String,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (model != null) LaunchedEffect(model, search) { model.search.value = search }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(FestivalsListModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val listModifier = Modifier.weight(1f).fillMaxWidth().testTag(FestivalsListMetric.LIST_TAG)
            val state = model?.state?.collectAsState()?.value
            if (model == null || state == null || !state.isLoaded) {
                StardewListScreen(
                    placeholder = FestivalsListModel.PLACEHOLDER,
                    search = search,
                    onSearchChange = onSearchChange,
                    changedCount = 0,
                    onOpenSheet = {},
                    modifier = listModifier,
                ) {}
            } else {
                FestivalsList(model, state, search, onSearchChange, listModifier)
            }
        }
    }
}

/** The loaded list: the header with its "Sort & filter" sheet, then the rows or the no-matches row. */
@Composable
private fun FestivalsList(
    model: FestivalsListModel,
    state: FestivalsListState,
    search: String,
    onSearchChange: (String) -> Unit,
    modifier: Modifier,
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val options by model.menu.options.collectAsState()
    val layout = remember(options) { model.menu.layout() }
    StardewListScreen(
        placeholder = FestivalsListModel.PLACEHOLDER,
        search = search,
        onSearchChange = onSearchChange,
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        emptyState = state.emptyState,
        onEmptyState = { empty ->
            onSearchChange("")
            model.resolve(empty)
        },
        modifier = modifier,
    ) {
        stardewColumnItems(state.rows, "festivals", key = { it.id }) { row, _ ->
            StardewRow(
                title = row.name,
                subtitle = row.subtitle,
                onOpen = { model.open(row.festivalId) },
                modifier = Modifier.stardewRowInset().testTag(FestivalsListMetric.rowTag(row.festivalId)),
            )
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/**
 * The Festivals list on [tab] over the entry's [FestivalsListHolder]: `festivals`, and `festival/{id}` for an id the
 * tables do not hold (LANES rule 16). Each time it comes into view it re-reads its saved choices
 * ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload], iOS `viewWillAppear`); the farm's date
 * is a flow the model follows. A row's opener pushes the festival's page on [tab]: set in a [DisposableEffect] and
 * dropped, by identity, on dispose (A22), so a covered list pushes nothing.
 */
@Composable
internal fun FestivalsListDestination(deps: ExploreDependencies, tab: ShellTab) {
    var search by rememberSaveable { mutableStateOf("") }
    val holder = rememberFestivalsListHolder(deps)
    val model by holder.model.collectAsState()
    val current = model
    if (current != null) {
        LifecycleResumeEffect(current) {
            current.menu.reload()
            onPauseOrDispose { }
        }
        val push by rememberUpdatedState(deps.push)
        DisposableEffect(current, tab) {
            val open: (String) -> Unit = { id -> push(CalendarRoutes.festival(tab, id)) }
            current.openFestival = open
            onDispose { if (current.openFestival === open) current.openFestival = null }
        }
    }
    FestivalsListScreen(current, rememberShellFarmName(), search, onSearchChange = { search = it })
}

/**
 * Where the Festivals list keeps its [FestivalsListModel] (A22): a [ViewModel] in the screen's own back-stack entry,
 * whose [viewModelScope] is the model's scope, so a tab switch or Back from a festival keeps the sort and the scroll.
 * Built once the tables are read ([model] null until then); the model follows the store's current farm (its date, a
 * switch) itself, so the holder keys on no farm.
 */
internal class FestivalsListHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
) : ViewModel() {
    val model: StateFlow<FestivalsListModel?> = flow {
        emit(FestivalsListModel(FestivalTables.load(guideData), store, displayOptions, viewModelScope))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "calendar/festivals"
    }
}

/** The screen's [FestivalsListHolder] in [LocalViewModelStoreOwner], remembered once per screen (A14). */
@Composable
private fun rememberFestivalsListHolder(deps: ExploreDependencies): FestivalsListHolder {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Festivals list needs a ViewModelStoreOwner" }
    return remember(deps.guideData, deps.farmStore, deps.listDisplayOptions, owner) {
        val factory = viewModelFactory {
            initializer { FestivalsListHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions) }
        }
        ViewModelProvider.create(owner, factory)[FestivalsListHolder.KEY, FestivalsListHolder::class]
    }
}
