package com.pickledgames.stardewvalleyguide.ui.perfection

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListTrackers
import com.pickledgames.stardewvalleyguide.perfection.StardropsListModel
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Stardrops list, `perfection/stardrops` (ASV-321): iOS `StardropsListView` and `PerfectionFeatureFactory
 * .makeStardrops` (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionListViews.swift:8-24, 77-90` at
 * `034ccf35`) over ASV-319's [StardropsListModel]. The bar "Stardrops" with the farm line, then the tracker
 * ([StardewTrackerList]): search, "Sort & filter" (Sort, Completed, Relevant now), the plank "Stardrops, 0 of 7" and
 * the seven rows. A row's box is its hand tick, a check-off that stays on the list; a computed stardrop (museum
 * collection, Master Angler) reads "Computed" and trailing "Done", with no box.
 *
 * The trackers are the Perfection group's ([rememberPerfectionListTrackers], DECISIONS A14), so a tick here writes
 * through the Perfection screen's source and Back shows the new count there. The model is this visit's (its scope the
 * screen's), so each appearance reads the saved choices again, as iOS `viewWillAppear` reloads its menu; the search
 * text is the screen's saved state. Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun StardropsListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val trackers = rememberPerfectionListTrackers(deps)
    val farmName = rememberShellFarmName()
    val data by rememberPerfectionListData(deps)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(StardropsListModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val loaded = data
            if (trackers != null && loaded != null) {
                StardropsList(loaded, trackers, deps, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun StardropsList(
    data: PerfectionListData,
    trackers: PerfectionListTrackers,
    deps: ChecklistsDependencies,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(data, trackers, deps) {
        StardropsListModel(data, trackers, deps.listDisplayOptions, scope).also { it.search.value = search }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = StardropsListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = StardropsListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = StardropsListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        modifier = modifier,
    )
}

/**
 * The two lists' tables ([PerfectionListData.load]): null while they load, and for good when one fails to load (the
 * bar alone, as a list whose table is missing).
 */
@Composable
internal fun rememberPerfectionListData(deps: ChecklistsDependencies): State<PerfectionListData?> =
    produceState<PerfectionListData?>(null, deps.guideData) {
        value = runCatching { PerfectionListData.load(deps.guideData) }.getOrNull()
    }
