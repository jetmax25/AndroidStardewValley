package com.pickledgames.stardewvalleyguide.ui.explore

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
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.search.providers.FestivalSearchProvider
import com.pickledgames.stardewvalleyguide.search.providers.ShopsSearchProvider
import com.pickledgames.stardewvalleyguide.ui.calendar.CalendarRoutes
import com.pickledgames.stardewvalleyguide.ui.calendar.calendarDestinations
import com.pickledgames.stardewvalleyguide.ui.caveguide.CaveGuideRoutes
import com.pickledgames.stardewvalleyguide.ui.caveguide.caveGuideDestinations
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.island.IslandRoutes
import com.pickledgames.stardewvalleyguide.ui.island.islandDestinations
import com.pickledgames.stardewvalleyguide.ui.map.MapRoutes
import com.pickledgames.stardewvalleyguide.ui.map.mapDestinations
import com.pickledgames.stardewvalleyguide.ui.more.MoreRoutes
import com.pickledgames.stardewvalleyguide.ui.more.moreDestinations
import com.pickledgames.stardewvalleyguide.ui.pro.ProRoutes
import com.pickledgames.stardewvalleyguide.ui.pro.proDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shops.ShopsRoutes
import com.pickledgames.stardewvalleyguide.ui.shops.shopsDestinations
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver

/*
 * The Explore tab's features' routes in one place (ASV-500), as iOS's `AppShellCoordinator` builds the Explore hub
 * (`makeRootTabBarController`, `AppShellCoordinator.swift:191-205` at `034ccf35`) and pushes the Explore features from
 * Today (`:668-674`), search (`:2161-2167`, `:2211-2215`), the villager and item pages (the map), the monster page (a
 * cave floor) and Perfection (Ginger Island). The shell (`ui/shell/`) asks [exploreHubRowRoute] where an Explore hub
 * row goes and calls [exploreDestinations] in every tab's graph; after this ticket no Explore-feature ticket edits the
 * shell, the hubs or search routing for a route (sprint-7a LANES rule 14). Each feature's routes live in its own file
 * (`ui/map/MapRoutes.kt`, `ui/island/IslandRoutes.kt`, `ui/caveguide/CaveGuideRoutes.kt`,
 * `ui/calendar/CalendarRoutes.kt`, `ui/shops/ShopsRoutes.kt`, `ui/more/MoreRoutes.kt`), so the features build in
 * parallel; until its screen ticket lands, each route shows the shell's Coming soon screen naming its hub row
 * ([explorePlaceholder]).
 */

/**
 * What the Explore features' screens get from the shell, as `FarmDependencies`: the game tables ([guideData]), the farms
 * and their progress ([farmStore]), the feedback composer for a bar's **Report** ([feedback]; null in a host with no
 * shell), any route pushed on the opener's tab ([push]: a route built by a feature's route file with that tab), the item
 * detail on that tab ([openItem]), the villager page on that tab ([openVillager]: iOS `openVillager`, the Calendar's
 * birthdays), each list's saved Sort & filter choices ([listDisplayOptions]), the drawable for an iOS imageset name
 * ([sprite]), and the back-stack entry of a route or nested graph ([backStackEntry]: where a screen group's A14 holder
 * keeps its one source; null when the route is not on the back stack, or outside the shell). With these, an Explore
 * route file builds its screens and its group holder without editing this file.
 */
@Immutable
class ExploreDependencies(
    val guideData: GuideData,
    val farmStore: FarmStore,
    val feedback: FeedbackComposer? = null,
    val push: (route: String) -> Unit,
    val openItem: (id: String) -> Unit,
    val openVillager: (name: String) -> Unit,
    val listDisplayOptions: ListDisplayOptionsStore,
    val sprite: (iosName: String?) -> Int,
    val backStackEntry: (route: String) -> ViewModelStoreOwner? = { null },
    /** The app's one paywall opener (`ShellNavigator.openPro()`, ASV-602); nothing outside the shell. */
    val openPro: () -> Unit = {},
)

/**
 * The [ExploreDependencies] of an Explore feature screen on [tab]: the [LocalShellEnvironment]'s tables, farms and
 * feedback, [navigator]'s push and back-stack entries, its item detail and villager page bound to [tab], the app's list
 * options store and [SpriteResolver] (as `rememberFarmDependencies`). Read inside a destination, so only an opened
 * screen needs a shell environment.
 */
@Composable
fun rememberExploreDependencies(tab: ShellTab, navigator: ShellNavigator): ExploreDependencies {
    val environment = LocalShellEnvironment.current
    val context = LocalContext.current.applicationContext
    return remember(environment, context, tab, navigator) {
        ExploreDependencies(
            guideData = environment.guideData,
            farmStore = environment.farmStore,
            feedback = environment.feedback,
            push = navigator::push,
            openItem = { id -> navigator.openItem(tab, id) },
            openVillager = { name -> navigator.openVillager(tab, name) },
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = exploreSpriteLookup(context),
            backStackEntry = navigator::backStackEntry,
            openPro = navigator::openPro,
        )
    }
}

private fun exploreSpriteLookup(context: Context): (String?) -> Int = { name -> SpriteResolver.resolve(context, name) }

/** How an Explore feature screen gets its [ExploreDependencies]: called inside the screen's destination. */
typealias ExploreDependenciesProvider = @Composable (ShellTab) -> ExploreDependencies

/**
 * The Explore hub's 7 rows, in iOS order (`ShellHubs.explore`, iOS lines 191-205); the [ordinal] is the hub row.
 */
enum class ExploreHubRoute {
    Map,
    GingerIsland,
    CaveGuide,
    Calendar,
    Shops,
    Pro,
    More;

    /** The hub row's title, which a placeholder names: the row's own words in [ShellHubs]. */
    val title: String get() = ShellHubs.explore[ordinal].title

    /**
     * The row's route on [tab]: each feature's first screen (**Pro**'s is the Pro page, ASV-602).
     */
    fun route(tab: ShellTab): String = when (this) {
        Map -> MapRoutes.map(tab)
        GingerIsland -> IslandRoutes.island(tab)
        CaveGuide -> CaveGuideRoutes.caveGuide(tab)
        Calendar -> CalendarRoutes.calendar(tab)
        Shops -> ShopsRoutes.shops(tab)
        Pro -> ProRoutes.pro(tab)
        More -> MoreRoutes.more(tab)
    }
}

/**
 * The route row [row] of the Explore hub opens on the Explore tab (`tab/Explore/map`, …, `tab/Explore/more`), or null
 * for a row the hub does not have.
 */
fun exploreHubRowRoute(row: Int): String? = ExploreHubRoute.entries.getOrNull(row)?.route(ShellTab.Explore)

/** Where the Explore kinds of search result open (iOS `openSearchResult`, `AppShellCoordinator.swift:2161-2215`). */
object ExploreRoutes {
    /**
     * The route [entity] opens on [tab], the tab it was searched from, or null for a kind not routed here:
     *
     * - a festival opens its page, `festival/<id>`, the id read as [FestivalSearchProvider] writes it; an entity id that
     *   does not parse opens the festival list, `festivals` (iOS `:2161-2167`);
     * - a shop opens its stock, `shop/<id>`, the id read as [ShopsSearchProvider] writes it; one that does not parse
     *   opens Shops, `shops` (`:2211-2215`).
     *
     * An id that parses but the tables no longer hold is drawn as the list in place by the page itself (ASV-508,
     * ASV-514; sprint-7a LANES rule 16), as iOS falls back when its factory returns nil.
     */
    fun searchRoute(entity: SearchEntity, tab: ShellTab): String? = when (entity.kind) {
        SearchKind.FESTIVAL ->
            FestivalSearchProvider.festivalId(entity.id)?.let { CalendarRoutes.festival(tab, it) }
                ?: CalendarRoutes.festivals(tab)
        SearchKind.SHOP ->
            ShopsSearchProvider.shopId(entity.id)?.let { ShopsRoutes.shop(tab, it) } ?: ShopsRoutes.shops(tab)
        else -> null
    }
}

/**
 * The Explore features' routes, on **every** tab's graph (DECISIONS A11, A18; sprint-6a README decision 3): Today pushes
 * a festival, search pushes a festival or a shop on the searched tab, the villager and item pages push the map, the
 * monster page pushes a cave floor and Perfection pushes Ginger Island, each on the opener's tab, as iOS pushes on the
 * opener's navigation stack; the Explore hub's rows open them on the Explore tab. Each route is registered once per
 * graph and must stay so: Navigation keeps the **last** registration of a duplicate route. None equals another
 * feature's route.
 */
fun NavGraphBuilder.exploreDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    mapDestinations(tab, deps)
    islandDestinations(tab, deps)
    caveGuideDestinations(tab, deps)
    calendarDestinations(tab, deps)
    shopsDestinations(tab, deps)
    moreDestinations(tab, deps)
    proDestinations(tab)
}

/**
 * Registers [pattern] as Coming soon naming [row]'s hub title: an Explore feature's route until its screen ticket puts
 * the screen there (each route file then replaces its own calls).
 */
internal fun NavGraphBuilder.explorePlaceholder(
    pattern: String,
    row: ExploreHubRoute,
    arguments: List<NamedNavArgument> = emptyList(),
) {
    composable(pattern, arguments = arguments) { ComingSoonScreen(feature = row.title) }
}
