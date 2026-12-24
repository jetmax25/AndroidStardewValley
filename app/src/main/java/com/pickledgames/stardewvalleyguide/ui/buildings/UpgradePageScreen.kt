package com.pickledgames.stardewvalleyguide.ui.buildings

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.pickledgames.stardewvalleyguide.buildings.UpgradeMaterialRow
import com.pickledgames.stardewvalleyguide.buildings.UpgradePageModel
import com.pickledgames.stardewvalleyguide.buildings.UpgradePageState
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * A building's, tool level's or renovation's page, `upgrade/{rowId}` on any tab (ASV-471): iOS
 * `UpgradeDetailHostingController` / `UpgradeDetailView` / `UpgradeDetailContent` (`BuildingsFeature.swift`,
 * `BuildingsViews.swift` at `034ccf35`) over ASV-470's [UpgradePageModel]. The bar is the row's name alone (iOS sets only
 * `title`); then the page title, the done row ("Built", "Upgraded" or "Done": the checklist row's own box, not drawn for
 * a lower tier shown built by a later one), "In upgrade plan", the "About" plank over the facts card, and, when the row
 * has any, the "Materials" plank over a row per material, each opening its item on [tab] ([FarmDependencies.openItem]).
 *
 * - Both boxes stay on the page, as iOS reloads in place (DECISIONS A12): each write is an edit a quick Back press
 *   cannot cancel ([launchEdit]); the rows follow the store (the model reads per farm id and viewed player).
 * - The source is the Buildings group's when the page is pushed over the list on [tab], else the page's own (A18,
 *   [rememberBuildingsSource]); the model is this visit's, on the page's scope (A14). While the catalog loads, the
 *   backdrop alone, then the bar alone until the farm's progress is read once.
 * - An id the tables do not hold (or one that does not parse) draws the Buildings list in place, on this route, with its
 *   own source (iOS `openSearchResult`: "an id the tables no longer hold falls back to Buildings").
 *
 * No Report button: iOS's upgrade detail is not a `ReportableScreen` (LANES rule 7).
 */
@Composable
fun UpgradePageScreen(deps: FarmDependencies, tab: ShellTab, rowId: String, modifier: Modifier = Modifier) {
    val holder = rememberBuildingsSource(deps, tab)
    val source by holder.source.collectAsState()
    val loaded = source
    if (loaded == null) {
        Box(modifier.fillMaxSize().stardewBackground())
        return
    }
    val scope = rememberCoroutineScope()
    val model = remember(loaded, rowId, deps) {
        UpgradeRef.parse(rowId)?.let { ref -> UpgradePageModel.of(ref, loaded.reads, scope, openItem = deps.openItem) }
    }
    if (model == null) {
        BuildingsListScreen(deps, tab, modifier, shareGroup = false)
        return
    }
    val state by model.state.collectAsState()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(model.title, Modifier.padding(vertical = StardewSpace.s))
            // The page waits for the farm's progress, so nothing below the bar jumps and no box shows empty first.
            if (state.isLoaded) {
                UpgradePage(
                    model = model,
                    state = state,
                    graph = loaded.graph,
                    onToggleDone = { scope.launchEdit { model.toggleDone() } },
                    onTogglePlanned = { scope.launchEdit { model.togglePlanned() } },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
}

/** The page's column (iOS `UpgradeDetailContent`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
internal fun UpgradePage(
    model: UpgradePageModel,
    state: UpgradePageState,
    graph: ItemGraph?,
    onToggleDone: () -> Unit,
    onTogglePlanned: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val textColor = StardewTheme.colors.textPrimary
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(UpgradePageMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        Text(
            model.title,
            style = StardewTheme.textStyle(StardewTextRole.ScreenTitle).copy(color = textColor),
            modifier = Modifier.semantics { heading() },
        )
        Column {
            if (state.canToggleDone) {
                StardewRow(
                    title = model.doneTitle,
                    isChecked = state.isDone,
                    accessory = StardewRowAccessory.InPlace,
                    onToggle = onToggleDone,
                    onOpen = onToggleDone,
                    modifier = Modifier.testTag(UpgradePageMetric.DONE_TAG),
                )
            }
            StardewRow(
                title = UpgradePageModel.PLAN_TITLE,
                isChecked = state.isPlanned,
                accessory = StardewRowAccessory.InPlace,
                onToggle = onTogglePlanned,
                onOpen = onTogglePlanned,
                modifier = Modifier.testTag(UpgradePageMetric.PLAN_TAG),
            )
        }
        StardewPlank(StardewPlankForm.Plain(UpgradePageModel.ABOUT_TITLE))
        // iOS `BuildingsFactCard`: one card, one TalkBack stop.
        StardewCard(Modifier.testTag(UpgradePageMetric.FACTS_TAG).clearAndSetSemantics { contentDescription = state.facts }) {
            Text(
                state.facts,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = textColor),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (model.materials.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(UpgradePageModel.MATERIALS_TITLE))
            Column {
                model.materials.forEach { row ->
                    StardewRow(
                        title = row.title,
                        sprite = ItemSprite.of(graph, row.itemId, row.name),
                        showsSprite = true,
                        accessory = StardewRowAccessory.Opens,
                        onOpen = { model.open(row) },
                        modifier = Modifier.testTag(UpgradePageMetric.materialTag(row)),
                    )
                }
            }
        }
    }
}

/** The page's tags (iOS accessibility identifiers). */
object UpgradePageMetric {
    const val SCREEN_TAG: String = "buildings.detail"
    const val DONE_TAG: String = "buildings.detail.done"
    const val PLAN_TAG: String = "buildings.detail.plan"
    const val FACTS_TAG: String = "buildings.detail.facts"

    /** A material row's tag (`buildings.material.(O)388`). */
    fun materialTag(row: UpgradeMaterialRow): String = "buildings.material.${row.itemId}"
}
