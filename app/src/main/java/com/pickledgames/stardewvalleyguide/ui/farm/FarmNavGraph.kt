package com.pickledgames.stardewvalleyguide.ui.farm

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.pro.ProEntitlement
import com.pickledgames.stardewvalleyguide.ui.animals.AnimalsRoutes
import com.pickledgames.stardewvalleyguide.ui.animals.animalsDestinations
import com.pickledgames.stardewvalleyguide.ui.buildings.BuildingsRoutes
import com.pickledgames.stardewvalleyguide.ui.buildings.buildingsDestinations
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.CropsRoutes
import com.pickledgames.stardewvalleyguide.ui.crops.cropsDestinations
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.machines.MachinesRoutes
import com.pickledgames.stardewvalleyguide.ui.machines.machinesDestinations
import com.pickledgames.stardewvalleyguide.ui.notes.NotesRoutes
import com.pickledgames.stardewvalleyguide.ui.notes.notesDestinations
import com.pickledgames.stardewvalleyguide.ui.planner.PlannerRoutes
import com.pickledgames.stardewvalleyguide.ui.planner.plannerDestinations
import com.pickledgames.stardewvalleyguide.ui.saveimport.SaveImportRoutes
import com.pickledgames.stardewvalleyguide.ui.saveimport.saveImportDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/*
 * The Farm tab's features' routes in one place (ASV-400), as iOS's `AppShellCoordinator` builds the Farm hub
 * (`makeRootTabBarController`, `AppShellCoordinator.swift:243-273` at `034ccf35`) and pushes the farm features from
 * Today, search and an item's domain button. The shell (`ui/shell/`) asks [farmHubRowRoute] where a Farm hub row goes
 * and calls [farmDestinations] in every tab's graph; after this ticket no Farm-feature ticket edits the shell for a
 * route. Each feature's routes live in its own file (`ui/farm/FarmRoutes.kt`, `ui/saveimport/`, `ui/crops/`,
 * `ui/machines/`, `ui/animals/`, `ui/buildings/`, `ui/notes/`, `ui/planner/`), so the features build in parallel; until its screen
 * ticket lands, each route shows the shell's Coming soon screen naming its hub row ([farmPlaceholder]).
 */

/**
 * What the Farm features' screens get from the shell, as `ChecklistsDependencies`: the game tables ([guideData]), the
 * farms and their progress ([farmStore]), the feedback composer for a bar's **Report** ([feedback]; null in a host with
 * no shell), any route pushed on the opener's tab ([push]: a route built by a feature's route file with that tab), the
 * item detail on that tab ([openItem]), each list's saved Sort & filter choices ([listDisplayOptions]), the drawable for
 * an iOS imageset name ([sprite]), and the back-stack entry of a route or nested graph ([backStackEntry]: where a screen
 * group's A14 holder keeps its one source, as `MonstersRoutes`' `deps.backStackEntry(group)`; null when the route is
 * not on the back stack, or outside the shell), the app's Pro flag ([isPro]: a `StateFlow`, so an owner never sees a
 * lock before it is read) and the shell's one paywall opener ([onShowPaywall]). With these, a Farm route file builds its
 * screens and its group holder without editing this file.
 */
@Immutable
class FarmDependencies(
    val guideData: GuideData,
    val farmStore: FarmStore,
    val feedback: FeedbackComposer? = null,
    val push: (route: String) -> Unit,
    val openItem: (id: String) -> Unit,
    val listDisplayOptions: ListDisplayOptionsStore,
    val sprite: (iosName: String?) -> Int,
    val backStackEntry: (route: String) -> ViewModelStoreOwner? = { null },
    val isPro: StateFlow<Boolean> = MutableStateFlow(false),
    val onShowPaywall: () -> Unit = {},
)

/**
 * The [FarmDependencies] of a Farm feature screen on [tab]: the [LocalShellEnvironment]'s tables, farms and feedback,
 * [navigator]'s push, back-stack entries and its item detail bound to [tab], the app's list options store and
 * [SpriteResolver] (as `rememberChecklistsDependencies`), the [ProEntitlement]'s flag and [ShellNavigator.openPro].
 * Read inside a destination, so only an opened screen needs a
 * shell environment.
 */
@Composable
fun rememberFarmDependencies(tab: ShellTab, navigator: ShellNavigator): FarmDependencies {
    val environment = LocalShellEnvironment.current
    val context = LocalContext.current.applicationContext
    return remember(environment, context, tab, navigator) {
        FarmDependencies(
            guideData = environment.guideData,
            farmStore = environment.farmStore,
            feedback = environment.feedback,
            push = navigator::push,
            openItem = { id -> navigator.openItem(tab, id) },
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = farmSpriteLookup(context),
            backStackEntry = navigator::backStackEntry,
            isPro = ProEntitlement.get(context).isPro,
            onShowPaywall = navigator::openPro,
        )
    }
}

private fun farmSpriteLookup(context: Context): (String?) -> Int = { name -> SpriteResolver.resolve(context, name) }

/** How a Farm feature screen gets its [FarmDependencies]: called inside the screen's destination. */
typealias FarmDependenciesProvider = @Composable (ShellTab) -> FarmDependencies

/**
 * The Farm hub's 11 rows, in iOS order (`ShellHubs.farm`, iOS lines 243-273); the [ordinal] is the hub row.
 */
enum class FarmHubRoute {
    FarmSettings,
    Farms,
    ImportFromSave,
    Crops,
    Machines,
    Animals,
    Buildings,
    FishPonds,
    NotesAndTodos,
    GoalPlanner,
    CropPlanner;

    /** The hub row's title, which a placeholder names: the row's own words in [ShellHubs]. */
    val title: String get() = ShellHubs.farm[ordinal].title

    /**
     * The row's route on [tab]: `<tab>/<slug>` for the eight S6 features and the two planners ([PlannerRoutes]), Fish
     * Ponds' own route (ASV-240).
     */
    fun route(tab: ShellTab): String = when (this) {
        FarmSettings -> FarmRoutes.farmSettings(tab)
        Farms -> FarmRoutes.farms(tab)
        ImportFromSave -> SaveImportRoutes.saveImport(tab)
        Crops -> CropsRoutes.crops(tab)
        Machines -> MachinesRoutes.machines(tab)
        Animals -> AnimalsRoutes.animals(tab)
        Buildings -> BuildingsRoutes.buildings(tab)
        FishPonds -> ChecklistsRoutes.fishPonds(tab)
        NotesAndTodos -> NotesRoutes.notes(tab)
        GoalPlanner -> PlannerRoutes.goalPlanner(tab)
        CropPlanner -> PlannerRoutes.cropPlanner(tab)
    }
}

/**
 * The route row [row] of the Farm hub opens on the Farm tab (`tab/Farm/farmSettings`, `tab/Farm/fishPonds`, …), or
 * null for a row the hub does not have.
 */
fun farmHubRowRoute(row: Int): String? = FarmHubRoute.entries.getOrNull(row)?.route(ShellTab.Farm)

/**
 * The Farm features' routes, on **every** tab's graph (sprint-6a README decision 3): an every-tab page, Today, a search
 * result or an item's domain button pushes them on the opener's tab, as iOS pushes on the opener's navigation stack,
 * and the Farm hub's rows open them on the Farm tab. Each route is registered once per graph and must stay so:
 * Navigation keeps the **last** registration of a duplicate route. None equals another feature's route.
 */
fun NavGraphBuilder.farmDestinations(tab: ShellTab, deps: FarmDependenciesProvider) {
    farmRoutesDestinations(tab, deps)
    saveImportDestinations(tab, deps)
    cropsDestinations(tab, deps)
    machinesDestinations(tab, deps)
    animalsDestinations(tab, deps)
    buildingsDestinations(tab, deps)
    notesDestinations(tab, deps)
    plannerDestinations(tab, deps)
}

/**
 * Registers [pattern] as Coming soon naming [row]'s hub title: a Farm feature's route until its screen ticket puts the
 * screen there (each route file then replaces its own calls).
 */
internal fun NavGraphBuilder.farmPlaceholder(
    pattern: String,
    row: FarmHubRoute,
    arguments: List<NamedNavArgument> = emptyList(),
) {
    composable(pattern, arguments = arguments) { ComingSoonScreen(feature = row.title) }
}
