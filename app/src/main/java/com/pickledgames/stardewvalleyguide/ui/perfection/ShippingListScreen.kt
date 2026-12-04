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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListTrackers
import com.pickledgames.stardewvalleyguide.perfection.ShippingListModel
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Shipping Collection list, `perfection/shipping` (ASV-321): iOS `ShippingListView` and `PerfectionFeatureFactory
 * .makeShipping` (`Packages/PerfectionFeature/Sources/PerfectionFeature/PerfectionListViews.swift:26-41, 92-104` at
 * `034ccf35`) over ASV-319's [ShippingListModel]. The bar "Shipping Collection" with the farm line, then the tracker
 * ([StardewTrackerList]): search, "Sort & filter" (Sort, Completed, Relevant now), the plank "Shipped, 0 of 154" and
 * the rows. A row's box is its shipped flag, a check-off that stays on the list; an island-only row on a farm without
 * Ginger Island has no box unless shipped. A row whose item the item graph holds opens that item on the Checklists tab
 * (`deps.openItem`); a row without one has no item to open.
 *
 * The trackers are the Perfection group's ([rememberPerfectionListTrackers], DECISIONS A14), so a tick here writes
 * through the Perfection screen's source. The model is this visit's; the search text is the screen's saved state, so
 * it lasts while an item page is on top. Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun ShippingListScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    val trackers = rememberPerfectionListTrackers(deps)
    val farmName = rememberShellFarmName()
    val data by rememberPerfectionListData(deps)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ShippingListModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val loaded = data
            if (trackers != null && loaded != null) {
                ShippingList(loaded, trackers, deps, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun ShippingList(
    data: PerfectionListData,
    trackers: PerfectionListTrackers,
    deps: ChecklistsDependencies,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(data, trackers, deps) {
        ShippingListModel(data, trackers, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.openItem = deps.openItem
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = ShippingListModel.LIST_ID,
        rows = state.rows,
        menu = model.menu,
        placeholder = ShippingListModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        progressTitle = ShippingListModel.PROGRESS_TITLE,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpenItem = model::openLinkedItem,
        modifier = modifier,
    )
}
