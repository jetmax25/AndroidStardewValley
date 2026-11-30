package com.pickledgames.stardewvalleyguide.ui.shell

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.design.HubRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubRowAction
import com.pickledgames.stardewvalleyguide.ui.design.StardewHubScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTab
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStrip
import com.pickledgames.stardewvalleyguide.ui.itemdetail.ItemDetailScreen
import com.pickledgames.stardewvalleyguide.ui.today.TodayRoute
import com.pickledgames.stardewvalleyguide.ui.villagers.VillagersDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.villagers.rememberVillagersDependencies
import com.pickledgames.stardewvalleyguide.ui.villagers.villagerDestinations
import com.pickledgames.stardewvalleyguide.ui.villagers.villagersTabDestinations

/** The words the shell says itself. English only until the languages ticket (S9, decision D9). */
object ShellStrings {
    /** The placeholder's second line, naming the feature. */
    fun comingSoon(feature: String): String = "Coming soon: $feature is not in the new app yet."

    /** The villager route's placeholder title, until S3 renders the villager detail there. */
    const val VILLAGERS: String = "Villagers"

    /** The villager schedule route's placeholder title, until S3 renders the schedule there. */
    const val SCHEDULE: String = "Schedule"
}

/**
 * The new app's root (ASV-007, iOS `AppShellCoordinator.makeRootTabBarController`): the five
 * tabs' screens over the wooden tab strip. Each tab is its own back stack, as each iOS tab is its
 * own navigation stack: switching tabs keeps each tab's place, and tapping the chosen tab again
 * returns it to its first screen (`UITabBarController`'s behaviour).
 *
 * The four hubs draw every iOS row ([ShellHubs]); each row opens a "Coming soon" screen naming its
 * feature until that feature is built, except the Villagers hub's, which open the Villagers tab's own
 * routes ([villagersTabDestinations], ASV-167). Today's root is [todayRoot]: the Today screen
 * ([TodayRoute], ASV-136), its rows pushing on the Today tab. [farmName] is the current farm's
 * display name (`FarmStore.currentFarm`), shown under Farm Settings, as iOS shows it; null when
 * there is no farm.
 *
 * Every tab's graph also holds the shared destinations ([sharedTabDestinations]: the item detail and
 * the named Coming soon) and the villager pages ([villagerDestinations], ASV-167), which need a
 * [LocalShellEnvironment] around the shell once they are opened.
 *
 * Hubs have no search slot yet: the global search is S2 (decision D12).
 */
@Composable
fun StardewShell(
    farmName: String?,
    modifier: Modifier = Modifier,
    startTab: ShellTab = ShellTab.Today,
    navController: NavHostController = rememberNavController(),
    todayRoot: @Composable (ShellNavigator) -> Unit = { navigator -> TodayRoute(navigator) },
) {
    val navigator = remember(navController) { ShellNavigator(navController) }
    // Read only inside a villager destination once it is opened, so a shell drawn without a
    // ShellEnvironment (the hub screenshots) never builds one.
    val villagersDependencies: VillagersDependenciesProvider =
        remember(navigator) { { tab -> rememberVillagersDependencies(tab, navigator) } }
    val entry by navController.currentBackStackEntryAsState()
    val selected = entry?.destination?.hierarchy
        ?.firstNotNullOfOrNull { destination -> ShellTab.entries.firstOrNull { it.route == destination.route } }
        ?: startTab
    Column(
        modifier
            .fillMaxSize()
            .background(StardewTheme.colors.surfaceScreen),
    ) {
        NavHost(
            navController = navController,
            startDestination = startTab.route,
            // No status-bar padding here: each destination insets its own content, so a backdrop
            // (the item screen's) can draw under the status bar, as iOS's ignores the safe area.
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            ShellTab.entries.forEach { tab ->
                navigation(route = tab.route, startDestination = tab.rootRoute) {
                    composable(tab.rootRoute) {
                        if (tab == ShellTab.Today) {
                            todayRoot(navigator)
                        } else {
                            ShellTabRoot(tab, farmName) { row -> navController.navigate(tab.hubRowRoute(row)) }
                        }
                    }
                    composable(
                        tab.comingSoonPattern,
                        arguments = listOf(navArgument(ShellTab.ROW_ARGUMENT) { type = NavType.IntType }),
                    ) { backStackEntry ->
                        val row = backStackEntry.arguments?.getInt(ShellTab.ROW_ARGUMENT) ?: 0
                        ComingSoonScreen(feature = tab.hubRows.getOrNull(row)?.title ?: tab.title)
                    }
                    if (tab == ShellTab.Villagers) villagersTabDestinations(navigator, villagersDependencies)
                    villagerDestinations(tab, navigator, villagersDependencies)
                    sharedTabDestinations(tab, navigator)
                }
            }
        }
        StardewWoodTabStrip(
            tabs = ShellTab.entries.map { StardewTab(it.title, it.key) },
            selectedIndex = selected.ordinal,
            onSelect = { index ->
                val tab = ShellTab.entries[index]
                if (tab == selected) {
                    navController.popBackStack(tab.rootRoute, inclusive = false)
                } else {
                    navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
        )
    }
}

/** A hub tab's first screen: its hub. Today's is the shell's `todayRoot`. */
@Composable
private fun ShellTabRoot(tab: ShellTab, farmName: String?, onOpenRow: (Int) -> Unit) {
    val rows = tab.hubRows.mapIndexed { index, row ->
        HubRow(
            title = row.title,
            icon = row.icon,
            group = row.group,
            action = StardewHubRowAction.Push,
            subtitle = if (row.showsCurrentFarm) farmName else null,
            onClick = { onOpenRow(index) },
        )
    }
    StardewHubScreen(
        title = tab.title,
        rows = rows,
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars).testTag(hubTestTag(tab)),
    )
}

/** The tag of [tab]'s hub screen. */
fun hubTestTag(tab: ShellTab): String = "shell_hub_${tab.key}"

/**
 * The shared placeholder for a feature not built yet: the bar title naming [feature] (with
 * [farmName] under it, when given: the current farm, or the villager a villager route names) and a
 * line saying it is coming.
 */
@Composable
fun ComingSoonScreen(feature: String, modifier: Modifier = Modifier, farmName: String? = null) {
    Column(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).testTag(COMING_SOON_TAG)) {
        StardewBarTitle(feature, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
        Text(
            ShellStrings.comingSoon(feature),
            style = StardewTheme.textStyle(StardewTextRole.Body),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StardewSpace.l, vertical = StardewSpace.m),
        )
    }
}

/** The tag of [ComingSoonScreen]. */
const val COMING_SOON_TAG: String = "shell_coming_soon"

/**
 * The destinations every tab's graph holds besides its own (ASV-131), each under the tab's route so
 * a result pushes on the tab it was opened from and back returns to the screen under it, as iOS
 * pushes on the opener's navigation stack (`AppShellCoordinator.openItem(_:on:)`,
 * `pushVillagerDetail(name:on:)`):
 *
 * - `tab/<key>/item/{id}`: the universal item detail; its links open further items on the same tab.
 * - `tab/<key>/soon/named/{feature}`: Coming soon naming the feature, for a destination no sprint
 *   has built yet (never for villagers).
 *
 * The villager routes (`tab/<key>/villager/{name}`, its schedule and events, `event/{id}`,
 * `children`) moved to [villagerDestinations] (ASV-167), which every tab's graph also calls. Never
 * register them here as well: a route is registered once per graph, because when two destinations
 * share a route, Navigation (2.10.2) keeps the **last** one registered, silently replacing the other.
 */
fun NavGraphBuilder.sharedTabDestinations(tab: ShellTab, navigator: ShellNavigator) {
    composable(
        ShellRoutes.itemPattern(tab),
        arguments = listOf(navArgument(ShellRoutes.ID) { type = NavType.StringType }),
    ) { entry ->
        ItemDetailScreen(
            itemId = entry.arguments?.getString(ShellRoutes.ID).orEmpty(),
            onOpenItem = { id -> navigator.openItem(tab, id) },
            // No domain screen is in the new app yet: "Fishing details" opens Coming soon naming it,
            // until that domain's sprint binds its screen here.
            onOpenDomain = { title -> navigator.openComingSoon(tab, title) },
            onOpenVillager = { name -> navigator.openVillager(tab, name) },
        )
    }
    composable(
        ShellRoutes.comingSoonPattern(tab),
        arguments = listOf(navArgument(ShellRoutes.FEATURE) { type = NavType.StringType }),
    ) { entry ->
        ComingSoonScreen(feature = entry.arguments?.getString(ShellRoutes.FEATURE).orEmpty())
    }
}

/**
 * The routes of the shell's destinations: [sharedTabDestinations], [villagerDestinations] (every
 * tab) and [villagersTabDestinations] (the Villagers tab only: its five hub rows and the friendship
 * editor). Each argument is URL-encoded with [Uri.encode] (a villager name can hold spaces, dots and
 * apostrophes, an item id parentheses); Navigation decodes it back.
 */
object ShellRoutes {
    const val ID: String = "id"
    const val NAME: String = "name"
    const val FEATURE: String = "feature"

    fun item(tab: ShellTab, id: String): String = "${tab.route}/item/${Uri.encode(id)}"
    fun villager(tab: ShellTab, name: String): String = "${tab.route}/villager/${Uri.encode(name)}"
    fun villagerSchedule(tab: ShellTab, name: String): String = "${villager(tab, name)}/schedule"
    fun comingSoon(tab: ShellTab, feature: String): String = "${tab.route}/soon/named/${Uri.encode(feature)}"

    // ASV-167: the villager pages, on every tab.
    fun villagerEvents(tab: ShellTab, name: String): String = "${villager(tab, name)}/events"
    fun event(tab: ShellTab, id: String): String = "${tab.route}/event/${Uri.encode(id)}"
    fun children(tab: ShellTab): String = "${tab.route}/children"

    // ASV-167: the Villagers tab's hub rows (iOS order) and the friendship editor, on that tab only.
    fun villagerList(tab: ShellTab): String = "${tab.route}/villagers"
    fun gifts(tab: ShellTab): String = "${tab.route}/gifts"
    fun birthdays(tab: ShellTab): String = "${tab.route}/birthdays"
    fun events(tab: ShellTab): String = "${tab.route}/events"
    fun friendshipList(tab: ShellTab): String = "${tab.route}/friendship"
    fun friendship(tab: ShellTab, name: String): String = "${friendshipList(tab)}/${Uri.encode(name)}"

    internal fun itemPattern(tab: ShellTab): String = "${tab.route}/item/{$ID}"
    internal fun villagerPattern(tab: ShellTab): String = "${tab.route}/villager/{$NAME}"
    internal fun villagerSchedulePattern(tab: ShellTab): String = "${villagerPattern(tab)}/schedule"
    internal fun villagerEventsPattern(tab: ShellTab): String = "${villagerPattern(tab)}/events"
    internal fun eventPattern(tab: ShellTab): String = "${tab.route}/event/{$ID}"
    internal fun friendshipPattern(tab: ShellTab): String = "${friendshipList(tab)}/{$NAME}"
    internal fun comingSoonPattern(tab: ShellTab): String = "${tab.route}/soon/named/{$FEATURE}"
}

/**
 * Pushes the shared destinations on a tab's back stack (iOS `AppShellCoordinator.openItem(_:on:)`
 * and friends). Screens get these as callbacks bound to their own tab; nothing here picks a tab.
 */
@Stable
class ShellNavigator(private val navController: NavHostController) {
    /** The universal item detail for [id], pushed on [tab]. */
    fun openItem(tab: ShellTab, id: String) = navController.navigate(ShellRoutes.item(tab, id))

    /** The villager detail for the `Villagers.json` row [name], pushed on [tab]. */
    fun openVillager(tab: ShellTab, name: String) = navController.navigate(ShellRoutes.villager(tab, name))

    /** [name]'s schedule, pushed on [tab]. */
    fun openVillagerSchedule(tab: ShellTab, name: String) =
        navController.navigate(ShellRoutes.villagerSchedule(tab, name))

    /** [name]'s heart events, pushed on [tab] (ASV-167). */
    fun openVillagerEvents(tab: ShellTab, name: String) =
        navController.navigate(ShellRoutes.villagerEvents(tab, name))

    /** The heart event [id] (`Events.json`), pushed on [tab] (ASV-167). */
    fun openEvent(tab: ShellTab, id: String) = navController.navigate(ShellRoutes.event(tab, id))

    /** The children page (`Children.json`), pushed on [tab] (ASV-167). */
    fun openChildren(tab: ShellTab) = navController.navigate(ShellRoutes.children(tab))

    /**
     * [name]'s friendship editor, pushed on the Villagers tab, the only graph that holds it: it is
     * opened from the Friendship list, a Villagers hub row (ASV-167).
     */
    fun openFriendship(name: String) = navController.navigate(ShellRoutes.friendship(ShellTab.Villagers, name))

    /** Coming soon naming [feature], pushed on [tab]. */
    fun openComingSoon(tab: ShellTab, feature: String) = navController.navigate(ShellRoutes.comingSoon(tab, feature))
}
