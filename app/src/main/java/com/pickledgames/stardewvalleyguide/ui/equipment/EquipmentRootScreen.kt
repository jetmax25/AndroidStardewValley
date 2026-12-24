package com.pickledgames.stardewvalleyguide.ui.equipment

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.equipment.EquipmentRootModel
import com.pickledgames.stardewvalleyguide.equipment.EquipmentRootRow
import com.pickledgames.stardewvalleyguide.equipment.EquipmentScreenSource
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The Equipment root's test tags (iOS accessibility identifiers). */
object EquipmentRootTags {
    /** A row: `equipment.root.<key>` (`Weapons` … `Trinkets`, `Compare weapons`), never localized (R51). */
    fun row(row: EquipmentRootRow): String = "equipment.root.${row.key}"

    /** The failure row under the bar ([EquipmentScreenStrings.LOAD_FAILED]). */
    const val LOAD_FAILED: String = "equipment.root.loadFailed"
}

/**
 * The Equipment hub row's screen, `equipment` (ASV-315): iOS `EquipmentRootView` and `EquipmentFeatureFactory.make`
 * (`Packages/EquipmentFeature/Sources/EquipmentFeature/EquipmentViews.swift:26-49`, `EquipmentFeature.swift:77-110` at
 * `034ccf35`) over ASV-313's [EquipmentRootModel]. The bar "Equipment" with the farm line, then one row per collection
 * ("Weapons", "0 / 62 owned" …) and "Compare weapons" with no subtitle; each row pushes its screen
 * ([EquipmentRoutes.route]: `equipment/list/<collection>`, `equipment/compare`) on the Checklists tab, the only tab the
 * root is on.
 *
 * The source is the group's ([rememberEquipmentSource]); the counts follow its flows, so they are fresh when the root
 * shows again after a tick in a list (iOS re-reads in `viewWillAppear`). The model is this screen's, one per source
 * ([rememberKeyedScope]: a co-op player switch stops the old player's model, ASV-537). Tables that fail to load draw
 * the failure row under the bar ([EquipmentScreenStrings.LOAD_FAILED]).
 */
@Composable
fun EquipmentRootScreen(deps: ChecklistsDependencies, modifier: Modifier = Modifier) {
    // One holder read (A14): the source and the failed flag both come from it.
    val holder = rememberEquipmentHolder(deps)
    val source = holder.source.collectAsState().value
    val loadFailed = holder.loadFailed.collectAsState().value
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                EquipmentScreenStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = rememberCoopChrome(CoopScreen.EQUIPMENT),
            )
            if (loadFailed) {
                StardewCenteredRow(
                    EquipmentScreenStrings.LOAD_FAILED,
                    Modifier
                        .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m)
                        .testTag(EquipmentRootTags.LOAD_FAILED),
                )
            }
            if (source != null) EquipmentRootRows(source, deps, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** The rows (iOS `EquipmentRootView.rows`): `space.s` at the sides, `space.m` above and below. */
@Composable
private fun EquipmentRootRows(
    source: EquipmentScreenSource,
    deps: ChecklistsDependencies,
    modifier: Modifier = Modifier,
) {
    // The model's collectors end with its source (ASV-537); the model writes nothing, so no write runs on this scope.
    val scope = rememberKeyedScope(source, deps)
    val model = remember(source, deps) {
        EquipmentRootModel(source, scope).also { model ->
            model.openDestination = { destination -> deps.push(EquipmentRoutes.route(destination)) }
        }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    Column(
        modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m),
    ) {
        state.rows.forEach { row ->
            StardewRow(
                title = row.title,
                subtitle = row.subtitle,
                accessory = StardewRowAccessory.Opens,
                onOpen = { model.open(row) },
                modifier = Modifier.testTag(EquipmentRootTags.row(row)),
            )
        }
    }
}
