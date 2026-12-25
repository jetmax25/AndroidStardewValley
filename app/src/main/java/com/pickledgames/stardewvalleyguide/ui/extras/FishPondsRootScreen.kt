package com.pickledgames.stardewvalleyguide.ui.extras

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.extras.FishPondSource
import com.pickledgames.stardewvalleyguide.extras.FishPondsRootModel
import com.pickledgames.stardewvalleyguide.extras.FishPondsRootRow
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/** The Fish Ponds root's test tags (iOS accessibility identifiers). */
object FishPondsRootTags {
    /** A row: `extras.ponds.root.<key>` (`My ponds`, `Fish`). */
    fun row(row: FishPondsRootRow): String = "extras.ponds.root.${row.key}"
}

/**
 * The Fish Ponds screen, `fishPonds` (ASV-261): iOS `FishPondsRootView` and `ExtrasFeatureFactory.makeFishPonds`
 * (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasViews.swift:229-250`, `ExtrasFeature.swift:126-136` at
 * `034ccf35`) over ASV-258's [FishPondsRootModel]. The bar "Fish Ponds" with the farm line, then two rows: "My ponds"
 * with the farm's pond count ("No ponds yet", "1 pond") and "Fish" with the table's ("73 fish"), each opening its list
 * (`fishPonds/list/{kind}`, [PondListScreen]) on [tab].
 *
 * The source is the group's ([rememberFishPondSource]) and follows the current farm itself; the model is this screen's.
 */
@Composable
fun FishPondsRootScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val source = rememberFishPondSource(deps, tab)
    // The shell's farm line, in the first frame (BACKLOG 10.1.8, ASV-412).
    val farmName = rememberShellFarmName()
    val coop = rememberCoopChrome(CoopScreen.FISH_PONDS)
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                FishPondsStrings.TITLE,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = coop,
            )
            if (source != null) FishPondsRootRows(source, deps, tab, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/** The rows (iOS `FishPondsRootView.rows`): `space.s` at the sides, `space.m` above and below. */
@Composable
private fun FishPondsRootRows(
    source: FishPondSource,
    deps: ChecklistsDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val model = remember(source, deps, tab) {
        FishPondsRootModel(source, scope).also { model ->
            model.openDestination = { destination -> deps.push(FishPondsRoutes.list(tab, destination)) }
        }
    }
    val rows by model.rows.collectAsState()
    Column(
        modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .padding(horizontal = StardewSpace.s, vertical = StardewSpace.m),
    ) {
        rows.forEach { row ->
            StardewRow(
                title = row.title,
                subtitle = row.subtitle,
                accessory = StardewRowAccessory.Opens,
                onOpen = { model.open(row) },
                modifier = Modifier.testTag(FishPondsRootTags.row(row)),
            )
        }
    }
}
