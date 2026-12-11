package com.pickledgames.stardewvalleyguide.ui.villagers

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.map.MapPlaces
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.map.MapRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellHubs
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellProgressKey
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/*
 * The Villagers feature's routes in one place (ASV-167), as iOS's `AppShellCoordinator` builds the
 * Villagers hub (`makeRootTabBarController`, lines 207–214) and `villagerDeps(on:)` (~2567). Every
 * Sprint 3 screen ticket edits only this file to put its screen on its route; the shell
 * (`ui/shell/`) calls [villagersTabDestinations] for the Villagers tab and [villagerDestinations]
 * for every tab. Each route showed the shell's `ComingSoonScreen` naming its feature until its ticket
 * landed; since ASV-171 every row has its screen. Routes are built only through [ShellRoutes],
 * which URL-encodes every name and id.
 */

/**
 * What the Villagers screens get from the shell, as iOS's `VillagersFeatureDependencies`: the farms
 * and their progress ([farmStore]), the game tables ([guideData]), each list's saved Sort & filter
 * choices ([listDisplayOptions], ASV-165), the drawable for an iOS imageset name ([sprite]), the item
 * detail pushed on the opener's tab ([openItem], ASV-131), and the "Show on map" link for a villager
 * ([showOnMap], ASV-524, iOS `VillagersFeatureDependencies.showOnMap`): asked with the villager's id (the villagers
 * table row's `id`, as iOS passes the `Villager`), it answers the link (its title naming the time the place is resolved at, and `open`, which pushes the
 * focused Map on the opener's tab) or null when the villager has no place on the map, and the page then draws no row.
 * A null hook (Perfection's grid, a host with no shell) draws no row either.
 *
 * [feedback] is the shell's feedback composer (ASV-351): the villager, schedule and heart event pages send their
 * bar's **Report** through it ("Villager: Abigail"). Null only in a host with no shell (most screen tests): those
 * pages then draw no Report button.
 *
 * Co-op and the farm line (ASV-411), from the shell's [ShellEnvironment]; their defaults are a host with no shell:
 * - [farmName]: the shell's farm line ([ShellEnvironment.farmName], ASV-346), there in a screen's first frame.
 * - [coop]: the co-op players service, read through the one viewed-player helper [player] (ASV-496). A screen keys its
 *   source on (farm id, viewed player) ([rememberVillagersProgressKey]: the farm's own `CoopPlayers.viewedPlayer(farmId)`,
 *   never the shell's flow) and reads that player's rows. A write asks for the player **at write time**
 *   ([writePlayer]: `CoopPlayers.viewedPlayerId(farmId)`, iOS `farmhandID()` in `SDTrackerProgressService.update`),
 *   never the player a screen drew. Null: the host. A root screen's bar draws [rememberCoopChrome] only when it is set
 *   (so a host with no shell draws none).
 */
@Immutable
class VillagersDependencies(
    val farmStore: FarmStore,
    val guideData: GuideData,
    val listDisplayOptions: ListDisplayOptionsStore,
    val sprite: (iosName: String?) -> Int,
    val openItem: (id: String) -> Unit,
    val showOnMap: (suspend (villagerId: String) -> VillagerMapLink?)? = null,
    val feedback: FeedbackComposer? = null,
    val farmName: StateFlow<String?> = MutableStateFlow(null),
    val coop: CoopPlayers? = null,
) {
    /** The viewed-player helper over [coop]: reads per farm, writes looked up at write time. */
    val player: ChecklistPlayer = ChecklistPlayer(coop)

    /**
     * The player a write on farm [farmId] lands on, asked when the write runs ([ChecklistPlayer.forWrite]:
     * [CoopPlayers.viewedPlayerId]), or the host with no co-op service.
     */
    suspend fun writePlayer(farmId: Long): String = player.forWrite(farmId)

    /**
     * Farm [farmId]'s friendship as a villager screen uses it: [playerId]'s rows read (the key the screen drew), every
     * write landing on [writePlayer] asked when it runs.
     */
    fun friendshipProgress(farmId: Long, playerId: String): FriendshipProgress =
        FriendshipProgress(farmStore, farmId, playerId) { writePlayer(farmId) }
}

/**
 * A villager page's "Show on map" link (ASV-524, iOS `VillagerMapLink`, `VillagersFeature.swift:135-146`): [title] is
 * the row's words and spoken label ("Show on map (9:00 AM)": the time the place was resolved at, so it is never read as
 * where the villager is right now); [open] pushes the focused Map.
 */
class VillagerMapLink(val title: String, val open: () -> Unit)

/**
 * What a villager screen's source is keyed on (LANES rule 3, A14): the current farm's id and the viewed player, each
 * distinct and the pair distinct, so a day change or a rename never rebuilds it and a farm or player switch does. Null
 * until the first read; a key whose `farmId` is null means no farm.
 */
@Composable
internal fun rememberVillagersProgressKey(deps: VillagersDependencies): ShellProgressKey? {
    val key by remember(deps.farmStore, deps.player) {
        deps.player.keys(deps.farmStore)
            .map { ShellProgressKey(it?.farmId, it?.playerId ?: ProgressScope.HOST) }
            .distinctUntilChanged()
    }.collectAsState(initial = null)
    return key
}

/** [screen]'s co-op bar item on a root screen: [rememberCoopChrome] when the shell has a co-op service, else none. */
@Composable
internal fun rememberVillagersCoopChrome(deps: VillagersDependencies, screen: CoopScreen): CoopChrome? =
    if (deps.coop != null) rememberCoopChrome(screen) else null

/**
 * The bar's farm line (BACKLOG 10.1.8): the shell's ([VillagersDependencies.farmName]), so it draws in the first frame,
 * else the store's current farm (a host with no shell farm name).
 */
@Composable
internal fun rememberVillagersFarmLine(deps: VillagersDependencies): String? {
    val shell by deps.farmName.collectAsState()
    val stored by produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = farmDisplayName(it?.name.orEmpty()) }
    }
    return shell ?: stored
}

/**
 * The [VillagersDependencies] of a villager screen on [tab]: the [LocalShellEnvironment]'s farms and
 * tables, the app's list options store, [SpriteResolver], [navigator]'s item detail bound to
 * [tab], and the "Show on map" link pushing the focused Map on [tab] (ASV-524). Read inside a destination,
 * so only an opened villager screen needs a shell environment.
 */
@Composable
fun rememberVillagersDependencies(tab: ShellTab, navigator: ShellNavigator): VillagersDependencies {
    val environment = LocalShellEnvironment.current
    val context = LocalContext.current.applicationContext
    return remember(environment, context, tab, navigator) {
        VillagersDependencies(
            farmStore = environment.farmStore,
            guideData = environment.guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = spriteLookup(context),
            openItem = { id -> navigator.openItem(tab, id) },
            // ASV-524 (iOS `AppShellCoordinator.swift:2616-2622`): the villager's place at 9:00 AM on the current farm,
            // pushed as the focused Map on this tab.
            showOnMap = { villagerId ->
                MapPlaces(environment.guideData, environment.farmStore, ChecklistPlayer(environment.coop))
                    .villagerMapFocus(villagerId)
                    ?.let { focus ->
                        VillagerMapLink(MapPlaces.VILLAGER_MAP_LINK_TITLE) {
                            navigator.push(MapRoutes.mapFocus(tab, focus.pinId, focus.layer.raw))
                        }
                    }
            },
            feedback = environment.feedback,
            farmName = environment.farmName,
            coop = environment.coop,
        )
    }
}

private fun spriteLookup(context: Context): (String?) -> Int = { name -> SpriteResolver.resolve(context, name) }

/** How a Villagers screen gets its [VillagersDependencies]: called inside the screen's destination. */
typealias VillagersDependenciesProvider = @Composable (ShellTab) -> VillagersDependencies

/**
 * The Villagers hub's rows, in iOS order (`ShellHubs.villagers`, iOS lines 208–213), each with the
 * route it opens on the Villagers tab.
 */
enum class VillagersHubRoute(val route: (ShellTab) -> String) {
    Villagers(ShellRoutes::villagerList),
    Gifts(ShellRoutes::gifts),
    Birthdays(ShellRoutes::birthdays),
    HeartEvents(ShellRoutes::events),
    Friendship(ShellRoutes::friendshipList);

    /** The hub row's title: the row's own words in [ShellHubs]. */
    val title: String get() = ShellHubs.villagers[ordinal].title
}

/** The route row [row] of the Villagers hub opens, or null for a row the hub does not have. */
fun villagersHubRowRoute(row: Int): String? =
    VillagersHubRoute.entries.getOrNull(row)?.route?.invoke(ShellTab.Villagers)

/**
 * The Villagers tab's own destinations, on that tab's graph only: the five hub rows ([VillagersHubRoute])
 * and the friendship editor `friendship/{name}`. The Villagers row is the grid ([VillagersGridScreen],
 * ASV-168), whose tiles push `villager/{name}` on this tab; the Birthdays row is [BirthdaysScreen] (ASV-172), whose
 * faces and rows push `villager/{name}` on this tab too; the Heart Events row is [HeartEventsScreen] (ASV-173), whose
 * rows push `event/{id}` on this tab; the Friendship row is the tracker ([FriendshipScreen], ASV-176), whose rows push
 * the villager's page `friendship/{name}` ([FriendshipEditorScreen]) on this tab, its **Gifts** row pushing
 * `villager/{name}` there; the Gifts row is the item-keyed list ([GiftsListScreen], ASV-171), whose tiles push the item
 * detail `item/{id}` on this tab ([VillagersDependencies.openItem]).
 */
fun NavGraphBuilder.villagersTabDestinations(navigator: ShellNavigator, deps: VillagersDependenciesProvider) {
    val tab = ShellTab.Villagers
    VillagersHubRoute.entries.forEach { row ->
        composable(row.route(tab)) {
            when (row) {
                VillagersHubRoute.Villagers ->
                    VillagersGridScreen(deps(tab), onOpenVillager = { name -> navigator.openVillager(tab, name) })
                VillagersHubRoute.Birthdays ->
                    BirthdaysScreen(deps(tab), onOpenVillager = { name -> navigator.openVillager(tab, name) })
                VillagersHubRoute.HeartEvents ->
                    HeartEventsScreen(deps(tab), onOpenEvent = { id -> navigator.openEvent(tab, "$id") })
                VillagersHubRoute.Gifts -> GiftsListScreen(deps(tab))
                VillagersHubRoute.Friendship ->
                    FriendshipScreen(deps(tab), onOpenVillager = { name -> navigator.openFriendship(name) })
            }
        }
    }
    composable(
        ShellRoutes.friendshipPattern(tab),
        arguments = listOf(navArgument(ShellRoutes.NAME) { type = NavType.StringType }),
    ) { entry ->
        FriendshipEditorScreen(
            name = entry.arguments?.getString(ShellRoutes.NAME).orEmpty(),
            deps = deps(tab),
            onOpenVillager = { name -> navigator.openVillager(tab, name) },
        )
    }
}

/**
 * The villager pages, on **every** tab's graph, because Sprint 2 links (Today's rows, the item
 * detail's "Loved by", search results) open a villager from any tab and push it there, as iOS
 * pushes on the opener's navigation stack (`pushVillagerDetail(name:on:)`). Each route is registered
 * once per tab graph and must stay so: Navigation 2.10.2 keeps the **last** registration of a duplicate
 * route (a later `composable` with the same route replaces the earlier destination), so a second
 * registration elsewhere would silently take these pages over. {name} is the `Villagers.json` row `name`:
 *
 * - `villager/{name}`: the villager's page ([VillagerDetailScreen], ASV-169), its Schedule and Events buttons pushing
 *   the two routes below on the same tab, its gift tiles and marriage item rows the item detail
 *   ([VillagersDependencies.openItem]), its Children row `children` on the same tab (ASV-170).
 * - `villager/{name}/schedule`: the villager's text schedule ([ScheduleScreen], ASV-174), "Abigail — Schedule" over the
 *   farm line; its filters start from the farm each time it opens.
 * - `villager/{name}/events`: that villager's Heart Events ([HeartEventsScreen], ASV-173), "Abigail's Events" with
 *   the hearts line; a row pushes `event/{id}` on the same tab.
 * - `event/{id}`: the heart event's page ([HeartEventScreen], ASV-173), also a `heartEvent` search result's
 *   destination; an id no villager lists shows the whole Heart Events list.
 * - `children`: the Children screen ([ChildrenScreen], ASV-170), "Children" over the farm line.
 */
fun NavGraphBuilder.villagerDestinations(tab: ShellTab, navigator: ShellNavigator, deps: VillagersDependenciesProvider) {
    val name = listOf(navArgument(ShellRoutes.NAME) { type = NavType.StringType })
    composable(ShellRoutes.villagerPattern(tab), arguments = name) { entry ->
        val villager = entry.arguments?.getString(ShellRoutes.NAME).orEmpty()
        VillagerDetailScreen(
            name = villager,
            deps = deps(tab),
            onOpenSchedule = { navigator.openVillagerSchedule(tab, villager) },
            onOpenEvents = { navigator.openVillagerEvents(tab, villager) },
            onOpenChildren = { navigator.openChildren(tab) },
        )
    }
    composable(ShellRoutes.villagerSchedulePattern(tab), arguments = name) { entry ->
        ScheduleScreen(name = entry.arguments?.getString(ShellRoutes.NAME).orEmpty(), deps = deps(tab))
    }
    composable(ShellRoutes.villagerEventsPattern(tab), arguments = name) { entry ->
        HeartEventsScreen(
            deps(tab),
            onOpenEvent = { id -> navigator.openEvent(tab, "$id") },
            villagerName = entry.arguments?.getString(ShellRoutes.NAME).orEmpty(),
        )
    }
    composable(
        ShellRoutes.eventPattern(tab),
        arguments = listOf(navArgument(ShellRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        HeartEventScreen(
            id = entry.arguments?.getString(ShellRoutes.ID).orEmpty(),
            deps = deps(tab),
            onOpenEvent = { id -> navigator.openEvent(tab, "$id") },
        )
    }
    composable(ShellRoutes.children(tab)) { ChildrenScreen(deps(tab)) }
}
