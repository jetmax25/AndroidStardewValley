package com.pickledgames.stardewvalleyguide.ui.map

import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.map.MapFocus
import com.pickledgames.stardewvalleyguide.map.MapInputs
import com.pickledgames.stardewvalleyguide.map.MapLayer
import com.pickledgames.stardewvalleyguide.map.MapPlaces
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.villagers.schedule.ScheduleTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

/*
 * The Map's route (ASV-500; iOS the Explore hub's "Map" row and "Show on map", `AppShellCoordinator.swift:459-466`:
 * one `makeMapScreen(focus:)` with an optional `MapFocus`; `:2739-2741`, a focus pushes a new Map on the current
 * stack). Registered on every tab's graph by `exploreDestinations`, so the villager and item pages push it on their own
 * tab (ASV-524). ASV-523 draws the Map ([MapScreen]) there.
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

    /** The focus a route's arguments name: both given and the layer known ([MapLayer.fromRaw]), else none. */
    internal fun focus(arguments: Bundle?): MapFocus? {
        val pin = arguments?.getString(PIN) ?: return null
        val layer = MapLayer.fromRaw(arguments.getString(LAYER)) ?: return null
        return MapFocus(pin, layer)
    }
}

/**
 * `map?pin={pin}&layer={layer}` on [tab]: one destination, both arguments optional (null for the unfocused Map). Each
 * visit is its own back-stack entry, so a new visit opens on None at 9:00 AM (iOS gate G4), and a focus pushed over a
 * Map is a new Map.
 */
fun NavGraphBuilder.mapDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    val optional = listOf(MapRoutes.PIN, MapRoutes.LAYER).map { name ->
        navArgument(name) {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        }
    }
    composable(MapRoutes.mapPattern(tab), arguments = optional) { entry ->
        val explore = deps(tab)
        val focus = remember(entry) { MapRoutes.focus(entry.arguments) }
        MapDestination(explore.guideData, explore.farmStore, focus)
    }
}

/**
 * The Map with its inputs, from the entry's [MapInputsHolder]: the bar alone while they load (the first read), then
 * the screen. The co-op service comes from the shell environment (ASV-500's `ExploreDependencies` has none).
 */
@Composable
private fun MapDestination(guideData: GuideData, farmStore: FarmStore, focus: MapFocus?) {
    val coop = LocalShellEnvironment.current.coop
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Map needs a ViewModelStoreOwner" }
    val holder = remember(owner, guideData, farmStore, coop) {
        val factory = viewModelFactory { initializer { MapInputsHolder(guideData, farmStore, coop) } }
        ViewModelProvider.create(owner, factory)[MapInputsHolder.KEY, MapInputsHolder::class]
    }
    val inputs by holder.inputs.collectAsState()
    val loaded = inputs
    if (loaded == null) {
        MapLoading()
        return
    }
    MapScreen(rememberMapState(loaded, focus), loaded.pins, MapScreenMetric.IMAGE_NAME, focus)
}

/**
 * The Map's inputs ([MapPlaces.inputs]) held on the screen's own back-stack entry (DECISIONS A22), read once per entry
 * and per current farm and viewed player ([ChecklistPlayer.keys]; A13, A20): a farm switch or a co-op player switch
 * reads them again and redraws the pins; a tab switch or a rotation does not. With no farm or no pins table the map is
 * drawn with no pins ([EMPTY]), as iOS draws its map over an empty `MapPins`.
 */
internal class MapInputsHolder(guideData: GuideData, farmStore: FarmStore, coop: CoopPlayers?) : ViewModel() {
    private val player = ChecklistPlayer(coop)
    private val places = MapPlaces(guideData, farmStore, player)

    @OptIn(ExperimentalCoroutinesApi::class)
    val inputs: StateFlow<MapInputs?> = player.keys(farmStore)
        .mapLatest { places.inputs() ?: EMPTY }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its entry's ViewModel store. */
        const val KEY: String = "map/inputs"

        /** No pins, the times in words: the map with nothing on it. */
        val EMPTY: MapInputs = MapInputs(timeTitle = ScheduleTime::display)
    }
}
