package com.pickledgames.stardewvalleyguide.ui.shell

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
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

/** The words the shell says itself. English only until the languages ticket (S9, decision D9). */
object ShellStrings {
    /** The placeholder's second line, naming the feature. */
    fun comingSoon(feature: String): String = "Coming soon: $feature is not in the new app yet."
}

/**
 * The new app's root (ASV-007, iOS `AppShellCoordinator.makeRootTabBarController`): the five
 * tabs' screens over the wooden tab strip. Each tab is its own back stack, as each iOS tab is its
 * own navigation stack: switching tabs keeps each tab's place, and tapping the chosen tab again
 * returns it to its first screen (`UITabBarController`'s behaviour).
 *
 * The four hubs draw every iOS row ([ShellHubs]); each row opens a "Coming soon" screen naming its
 * feature until that feature is built. Today is a placeholder. [farmName] is the current farm's
 * display name (`FarmStore.currentFarm`), shown under Farm Settings, as iOS shows it, and under
 * Today's title; null when there is no farm.
 *
 * Hubs have no search slot yet: the global search is S2 (decision D12).
 */
@Composable
fun StardewShell(
    farmName: String?,
    modifier: Modifier = Modifier,
    startTab: ShellTab = ShellTab.Today,
    navController: NavHostController = rememberNavController(),
) {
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
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            ShellTab.entries.forEach { tab ->
                navigation(route = tab.route, startDestination = tab.rootRoute) {
                    composable(tab.rootRoute) {
                        ShellTabRoot(tab, farmName) { row -> navController.navigate(tab.comingSoonRoute(row)) }
                    }
                    composable(
                        tab.comingSoonPattern,
                        arguments = listOf(navArgument(ShellTab.ROW_ARGUMENT) { type = NavType.IntType }),
                    ) { backStackEntry ->
                        val row = backStackEntry.arguments?.getInt(ShellTab.ROW_ARGUMENT) ?: 0
                        ComingSoonScreen(feature = tab.hubRows.getOrNull(row)?.title ?: tab.title)
                    }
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

/** A tab's first screen: its hub, or for Today the placeholder with the current farm. */
@Composable
private fun ShellTabRoot(tab: ShellTab, farmName: String?, onOpenRow: (Int) -> Unit) {
    if (tab == ShellTab.Today) {
        ComingSoonScreen(feature = tab.title, farmName = farmName)
        return
    }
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
    StardewHubScreen(title = tab.title, rows = rows, modifier = Modifier.testTag(hubTestTag(tab)))
}

/** The tag of [tab]'s hub screen. */
fun hubTestTag(tab: ShellTab): String = "shell_hub_${tab.key}"

/**
 * The shared placeholder for a feature not built yet: the bar title naming [feature] (with
 * [farmName] under it, when given) and a line saying it is coming.
 */
@Composable
fun ComingSoonScreen(feature: String, modifier: Modifier = Modifier, farmName: String? = null) {
    Column(modifier.fillMaxSize().testTag(COMING_SOON_TAG)) {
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
