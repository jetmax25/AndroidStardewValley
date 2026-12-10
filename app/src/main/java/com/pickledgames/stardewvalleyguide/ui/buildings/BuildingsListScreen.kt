package com.pickledgames.stardewvalleyguide.ui.buildings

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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListModel
import com.pickledgames.stardewvalleyguide.buildings.BuildingsListState
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Buildings checklist, `buildings` on any tab (ASV-471): iOS `BuildingsListHostingController` / `BuildingsListView` /
 * `BuildingsPlannerHeader` (`Packages/BuildingsFeature/Sources/BuildingsFeature/BuildingsFeature.swift`,
 * `BuildingsViews.swift` at `034ccf35`) over ASV-470's [BuildingsListModel]. The bar "Buildings" with the farm line, then
 * the tracker ([StardewTrackerList], list id `buildings`, "Search buildings", Sort / Completed / Relevant now in the
 * sheet): the "Built, N of M" plank, the pinned "Upgrade planner" row (its summary under it; it pushes the planner on
 * [tab]), then the Buildings, Tool upgrades and House & renovations planks over their rows.
 *
 * - A row's box is [BuildingsListModel.toggle], an edit a quick Back press cannot cancel ([launchEdit]); a lower tier
 *   shown built by a later one draws no box. A row's tap pushes its page `upgrade/{rowId}` on [tab]
 *   ([BuildingsListModel.openRow]); an id the tables do not hold pushes nothing (iOS `make`'s `guard`).
 * - The model is the group's ([rememberBuildingsSource], A14), so Back from a page keeps the options and the scroll; each
 *   time the screen comes into view it re-reads its saved options ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload],
 *   iOS `viewWillAppear`). The rows follow the store (Room flows), so an edit on a page shows here on Back.
 * - Until the catalog is loaded and the farm's progress read once, only the bar and the list's header draw (LANES
 *   rule 6).
 *
 * [shareGroup] false keeps the source in this screen's own entry: the list drawn in place of an unknown upgrade.
 * No Report button (LANES rule 7).
 *
 * Co-op (ASV-481, iOS `coopScoped(.buildings, …)`, `AppShellCoordinator.swift:798`): on a farm with more than one
 * player the bar carries the player switcher ([CoopScreen.BUILDINGS]: `toolUpgrade` and `renovation` are a player's
 * own), on whichever tab the list is pushed (the Farm hub, Perfection on Checklists, search). An upgrade's page and the
 * planner carry no co-op item; they follow the viewed player through the group's reads (`ChecklistPlayer`).
 */
@Composable
fun BuildingsListScreen(
    deps: FarmDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
    shareGroup: Boolean = true,
) {
    val holder = rememberBuildingsSource(deps, tab, shareGroup)
    val source by holder.source.collectAsState()
    val loaded = source
    val model = loaded?.list
    if (loaded != null && model != null) {
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        SideEffect {
            model.openRow = { rowId ->
                // iOS `makeDetail(rowID:)`: nil (nothing pushed) for an id the tables do not hold.
                if (UpgradeRef.parse(rowId)?.let(loaded.catalog::name) != null) currentDeps.push(BuildingsRoutes.upgrade(tab, rowId))
            }
            model.openPlanner = { currentDeps.push(BuildingsRoutes.planner(tab)) }
        }
        // The model outlives this screen (it is the group's): once the list leaves composition (covered by a page,
        // or popped), drop the openers, so the holder keeps no navigator (and no Activity) of a screen not drawn.
        DisposableEffect(model) {
            onDispose {
                model.openRow = null
                model.openPlanner = null
            }
        }
    }
    val state = model?.state?.collectAsState()?.value
    val scope = rememberCoroutineScope()
    BuildingsList(
        model = model,
        state = state,
        farmName = rememberShellFarmName(),
        coop = rememberCoopChrome(CoopScreen.BUILDINGS),
        onToggle = { id -> if (model != null) scope.launchEdit { model.toggle(id) } },
        modifier = modifier,
    )
}

/**
 * The bar and the list under it: the tracker once [model] is built and [state] loaded, else the list's header alone
 * (LANES rule 6). The search text is held here (saved) and handed to the model. [coop] is the bar's co-op item (the
 * switcher on a co-op farm, else null).
 */
@Composable
internal fun BuildingsList(
    model: BuildingsListModel?,
    state: BuildingsListState?,
    farmName: String?,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    var search by rememberSaveable { mutableStateOf("") }
    if (model != null) LaunchedEffect(model, search) { model.search.value = search }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(BuildingsListModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            val listModifier = Modifier.weight(1f).fillMaxWidth()
            if (model == null || state == null || !state.isLoaded) {
                StardewListScreen(
                    placeholder = BuildingsListModel.PLACEHOLDER,
                    search = search,
                    onSearchChange = { search = it },
                    changedCount = 0,
                    onOpenSheet = {},
                    modifier = listModifier,
                ) {}
            } else {
                StardewTrackerList(
                    listId = BuildingsListModel.LIST_ID,
                    rows = state.rows,
                    menu = model.menu,
                    placeholder = BuildingsListModel.PLACEHOLDER,
                    search = search,
                    onSearchChange = { search = it },
                    progressTitle = BuildingsListModel.PROGRESS_TITLE,
                    onToggle = onToggle,
                    onOpen = model::open,
                    header = { BuildingsPlannerRow(state.plannerSummary, model::openPlannerScreen) },
                    modifier = listModifier,
                )
            }
        }
    }
}

/**
 * The pinned "Upgrade planner" row (iOS `BuildingsPlannerHeader`): an opening row, its summary under the title
 * ("No targets yet", "2 targets · 14,000g"), `space.s` in from the list on every side.
 */
@Composable
private fun BuildingsPlannerRow(summary: String, onOpen: () -> Unit) {
    StardewRow(
        title = BuildingsListModel.PLANNER_ROW_TITLE,
        subtitle = summary,
        accessory = StardewRowAccessory.Opens,
        onOpen = onOpen,
        modifier = Modifier.testTag(BuildingsListMetric.PLANNER_TAG).padding(horizontal = StardewSpace.s, vertical = StardewSpace.s),
    )
}

/** The list's tags. */
object BuildingsListMetric {
    /** The pinned planner row (iOS `buildings.planner`). */
    const val PLANNER_TAG: String = "buildings.planner"
}
