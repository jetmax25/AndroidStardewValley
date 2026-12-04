package com.pickledgames.stardewvalleyguide.ui.equipment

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
import com.pickledgames.stardewvalleyguide.equipment.EquipmentCollection
import com.pickledgames.stardewvalleyguide.equipment.EquipmentListModel
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerList
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * One collection's list, `equipment/list/{collection}` (ASV-315): iOS `EquipmentListView` and
 * `EquipmentFeatureFactory.makeList` (`Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViews.swift:52-68`,
 * `EquipmentFeature.swift:104-112, 191` at `034ccf35`) over ASV-313's [EquipmentListModel]. The bar is the collection's
 * title ("Weapons") with the farm line, then the tracker ([StardewTrackerList]): the plank "Weapons, 0 of 62", the
 * sections (Swords, Daggers, Clubs, Slingshots for weapons; one unnamed section otherwise), each row's badge, and
 * "Relevant now" in the menu while a row is gated.
 *
 * A row's box is the owned flag (a check-off; the list stays). A row's tap opens its item on the Checklists tab
 * (`deps.openItem`, whose "Equipment details" opens `equipment/item/<id>`), or, for a row with no item (a party hat),
 * pushes its own page `equipment/row/<rowId>`. A [collection] no route names (null) shows the bar "Equipment" over the
 * backdrop alone.
 *
 * The source is the group's ([rememberEquipmentSource]); the model is this visit's, so each appearance reads the saved
 * choices again. The search text is held in the screen's saved state, so it lasts while the screen is on the back
 * stack. Writes run as edits a quick Back press cannot cancel ([launchEdit]).
 */
@Composable
fun EquipmentListScreen(deps: ChecklistsDependencies, collection: EquipmentCollection?, modifier: Modifier = Modifier) {
    val source = rememberEquipmentSource(deps)
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                collection?.title ?: EquipmentScreenStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
            )
            if (source != null && collection != null) {
                EquipmentList(collection, source, deps, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun EquipmentList(
    collection: EquipmentCollection,
    source: EquipmentScreenSource,
    deps: ChecklistsDependencies,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    val model = remember(collection, source, deps) {
        EquipmentListModel(collection, source, deps.listDisplayOptions, scope).also { model ->
            model.search.value = search
            model.openItem = deps.openItem
            model.openDetail = { rowId -> deps.push(EquipmentRoutes.row(rowId)) }
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    StardewTrackerList(
        listId = model.listId,
        rows = state.rows,
        menu = model.menu,
        placeholder = model.placeholder,
        search = search,
        onSearchChange = { search = it },
        progressTitle = collection.title,
        onToggle = { id -> scope.launchEdit { model.toggle(id) } },
        onOpen = model::open,
        modifier = modifier,
    )
}
