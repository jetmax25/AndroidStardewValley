package com.pickledgames.stardewvalleyguide.ui.calendar

import android.net.Uri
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.calendar.CalendarEngine
import com.pickledgames.stardewvalleyguide.calendar.CalendarModel
import com.pickledgames.stardewvalleyguide.calendar.CalendarMonth
import com.pickledgames.stardewvalleyguide.calendar.CalendarTodoSource
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * The Calendar's routes (ASV-500; iOS the Explore hub's "Calendar" row, `makeCalendarScreen`,
 * `AppShellCoordinator.swift:575-582`, Today's `openFestival`, `:668-674`, and a festival search result, `:2161-2167`).
 * Registered on every tab's graph by `exploreDestinations`, so Today and search push a festival on their own tab.
 * ASV-506 puts the Calendar here; ASV-508 the festival page ([FestivalDetailDestination]) and the Festivals list
 * ([FestivalsListDestination]), each over a holder in its own entry (A22).
 */

/** The Calendar's routes, each built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object CalendarRoutes {
    const val ID: String = "id"

    /** The Calendar, on [tab]. */
    fun calendar(tab: ShellTab): String = "${tab.route}/calendar"

    /** The festival [id] (`Festivals.json`, `egg-festival`), on [tab]. */
    fun festival(tab: ShellTab, id: String): String = "${tab.route}/festival/${Uri.encode(id)}"

    /** The Festivals list, on [tab]. */
    fun festivals(tab: ShellTab): String = "${tab.route}/festivals"

    internal fun festivalPattern(tab: ShellTab): String = "${tab.route}/festival/{$ID}"
}

/** `calendar`, `festival/{id}` and `festivals` on [tab]. */
fun NavGraphBuilder.calendarDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    composable(CalendarRoutes.calendar(tab)) {
        val dependencies = deps(tab)
        CalendarScreen(
            model = rememberCalendarModel(dependencies, tab),
            farmName = rememberShellFarmName(),
            coop = rememberCoopChrome(CoopScreen.CALENDAR),
        )
    }
    composable(
        CalendarRoutes.festivalPattern(tab),
        arguments = listOf(navArgument(CalendarRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        FestivalDetailDestination(deps(tab), tab, entry.arguments?.getString(CalendarRoutes.ID).orEmpty())
    }
    composable(CalendarRoutes.festivals(tab)) {
        FestivalsListDestination(deps(tab), tab)
    }
}

/**
 * Where the Calendar keeps its [CalendarModel] (A22, as `SaveImportModelHolder`): a [ViewModel] in the screen's own
 * back-stack entry, whose [viewModelScope] is the model's scope, so a tab switch, Back from a page pushed over it or a
 * rotation keeps the paged season and the open day. Built once the tables are read ([model] null until then: the bar
 * alone draws, LANES rule 6), as iOS `calendarDeps` builds the model's inputs (`AppShellCoordinator.swift:584-614`):
 * the engine, the shop closures and recurring events (with their notes), the festivals, the items' names, the farms,
 * the device-wide list options and the farms' to-dos ([CalendarTodoSource.forFarms], passed once: the model reads the
 * current farm and its to-dos itself and follows a farm switch, ASV-505), so the holder keys on no farm.
 * [initialPage] is the season the screen had paged to before the process was killed (saved by the screen).
 */
internal class CalendarModelHolder(
    guideData: GuideData,
    farmStore: FarmStore,
    displayOptions: ListDisplayOptionsStore,
    initialPage: CalendarMonth?,
) : ViewModel() {
    /**
     * Where the model's festival opener pushes while the Calendar is drawn; null while it is covered or off screen. The
     * model's [CalendarModel.showFestival] is set once, to a forwarder to this, so its presence never toggles: a day's
     * festival stays a sheet row across a tab switch (a null opener would redraw it as a fact until the screen set it
     * again), while a hidden holder still keeps no navigator and pushes nothing (A22).
     */
    @Volatile
    var festivalTarget: ((String) -> Unit)? = null

    val model: StateFlow<CalendarModel?> = flow {
        val engine = CalendarEngine.from(guideData)
        val tables = CalendarTables(guideData)
        val festivals = FestivalTables.load(guideData)
        val items = guideData.itemGraph()
        emit(
            CalendarModel(
                engine = engine,
                festivals = festivals,
                shopClosures = tables.shopClosures(),
                recurringEvents = tables.recurringEvents(),
                itemName = { id -> items.item(id)?.name },
                store = farmStore,
                displayOptions = displayOptions,
                scope = viewModelScope,
                pagedTo = initialPage,
                todos = CalendarTodoSource.forFarms(farmStore),
            ).also { model -> model.showFestival = { id -> festivalTarget?.invoke(id) } },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "calendar/model"
    }
}

/**
 * The Calendar's [CalendarModel] from its [CalendarModelHolder] in the screen's entry (the holder itself remembered
 * once per screen, A14), null while the tables load. The paged season is also saved with the screen (A13), so a
 * process death keeps it. The model's openers are this screen's only while it is drawn (A22): set in a
 * [DisposableEffect] and dropped, by identity, when it leaves, so a hidden holder never pushes over another screen:
 * the Festivals row pushes the list, a birthday row the villager, a recipe row the item and a festival row its page,
 * all on [tab] (iOS pushes on the Calendar's own stack). The festival row's opener is the holder's
 * [CalendarModelHolder.festivalTarget], behind the model's one forwarder (ASV-508: its presence never toggles).
 */
@Composable
internal fun rememberCalendarModel(deps: ExploreDependencies, tab: ShellTab): CalendarModel? {
    var savedPage by rememberSaveable { mutableStateOf<String?>(null) }
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Calendar needs a ViewModelStoreOwner" }
    val holder = remember(deps, owner) {
        val initialPage = savedPage?.let(::decodePage)
        val factory = viewModelFactory {
            initializer { CalendarModelHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions, initialPage) }
        }
        ViewModelProvider.create(owner, factory)[CalendarModelHolder.KEY, CalendarModelHolder::class]
    }
    val model by holder.model.collectAsState()
    val current = model ?: return null
    LaunchedEffect(current) { current.pagedTo.collect { savedPage = it?.let(::encodePage) } }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(current, holder, tab) {
        val openFestivals: () -> Unit = { currentDeps.push(CalendarRoutes.festivals(tab)) }
        val showFestival: (String) -> Unit = { id -> currentDeps.push(CalendarRoutes.festival(tab, id)) }
        val showVillager: (String) -> Unit = { name -> currentDeps.openVillager(name) }
        val openItem: (String) -> Unit = { id -> currentDeps.openItem(id) }
        current.openFestivals = openFestivals
        holder.festivalTarget = showFestival
        current.showVillager = showVillager
        current.openItem = openItem
        onDispose {
            if (current.openFestivals === openFestivals) current.openFestivals = null
            if (holder.festivalTarget === showFestival) holder.festivalTarget = null
            if (current.showVillager === showVillager) current.showVillager = null
            if (current.openItem === openItem) current.openItem = null
        }
    }
    return current
}

/** "summer/2": a paged season as the screen saves it. */
internal fun encodePage(month: CalendarMonth): String = "${month.season.raw}/${month.year}"

internal fun decodePage(saved: String): CalendarMonth? {
    val (season, year) = saved.split("/").takeIf { it.size == 2 } ?: return null
    val decoded = Season.entries.firstOrNull { it.raw == season } ?: return null
    return year.toIntOrNull()?.let { CalendarMonth(decoded, it) }
}
