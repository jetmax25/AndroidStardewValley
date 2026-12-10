package com.pickledgames.stardewvalleyguide.ui.map

import android.net.Uri
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreHubRoute
import com.pickledgames.stardewvalleyguide.ui.explore.explorePlaceholder
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/*
 * The Map's route (ASV-500; iOS the Explore hub's "Map" row and "Show on map", `AppShellCoordinator.swift:459-466`:
 * one `makeMapScreen(focus:)` with an optional `MapFocus`). Registered on every tab's graph by `exploreDestinations`, so
 * the villager and item pages push it on their own tab (ASV-524). Coming soon until ASV-523 puts the Map here.
 */

/** The Map's route, built with the tab it is pushed on. Each argument is URL-encoded with [Uri.encode]. */
object MapRoutes {
    /** The focus's query keys and arguments. Part of a route: never change them. */
    const val PIN: String = "pin"
    const val LAYER: String = "layer"

    /** The Map, unfocused, on [tab]. */
    fun map(tab: ShellTab): String = "${tab.route}/map"

    /**
     * The Map on [tab], opened on pin [pinId] (a `MapPins` id: `location:<id>`, `forage:<area>:<item>`) in [layer]
     * (the layer's raw name, iOS `MapFocus.layer`): the same destination as [map], its two optional arguments given.
     */
    fun mapFocus(tab: ShellTab, pinId: String, layer: String): String =
        "${map(tab)}?$PIN=${Uri.encode(pinId)}&$LAYER=${Uri.encode(layer)}"

    internal fun mapPattern(tab: ShellTab): String = "${map(tab)}?$PIN={$PIN}&$LAYER={$LAYER}"
}

/** `map?pin={pin}&layer={layer}` on [tab]: one destination, both arguments optional (null for the unfocused Map). */
fun NavGraphBuilder.mapDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    val optional = listOf(MapRoutes.PIN, MapRoutes.LAYER).map { name ->
        navArgument(name) {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
    }
    explorePlaceholder(MapRoutes.mapPattern(tab), ExploreHubRoute.Map, optional)
}
