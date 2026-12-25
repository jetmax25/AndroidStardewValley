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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pickledgames.stardewvalleyguide.buildings.UpgradeMaterialRow
import com.pickledgames.stardewvalleyguide.buildings.UpgradePlannerModel
import com.pickledgames.stardewvalleyguide.buildings.UpgradePlannerState
import com.pickledgames.stardewvalleyguide.buildings.UpgradeRef
import com.pickledgames.stardewvalleyguide.buildings.UpgradeTargetRow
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
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * The upgrade planner, `buildings/planner` on any tab (ASV-472): iOS `UpgradePlannerHostingController` /
 * `UpgradePlannerView` / `UpgradePlannerContent` (`BuildingsFeature.swift`, `BuildingsViews.swift` at `034ccf35`) over
 * ASV-470's [UpgradePlannerModel]. The bar "Upgrade planner" with the farm line (iOS
 * `setStardewBarTitle(screen:farm:)`, unlike the upgrade page); then, with no target, the one card
 * [UpgradePlannerModel.EMPTY_TEXT]; else the "Targets" plank over a row per target (its cost text, " · Done" when the
 * farm has it; it pushes its page `upgrade/{rowId}` on [tab]), the "Clint's Blacksmith" plank over one card of a line
 * per target tool upgrade (only when there is one; the lines count from the farm's date and follow it), and the
 * "Shopping list" plank over the gold card and a row per material, each opening its item on [tab]
 * ([FarmDependencies.openItem]).
 *
 * - Read-only: no write, so no lock and no edit scope. The rows follow the store (the model reads per farm id and viewed
 *   player, [com.pickledgames.stardewvalleyguide.buildings.BuildingsReads]: `ChecklistPlayer` on the app's
 *   `CoopPlayers`, A20), so a target ticked on a page shows here on Back.
 * - The source is the Buildings group's ([rememberBuildingsSource], A14): the planner sits in the group's nested graph,
 *   under the list or alone (pushed from the list drawn in place of an unknown upgrade, it is the group's only screen),
 *   so it never reads the group's list model. The planner model is this visit's, on the screen's scope, and carries
 *   this visit's openers; nothing holder-lived keeps a callback of this screen.
 * - Until the catalog is loaded and the farm's progress read once, the bar alone (LANES rule 6).
 *
 * No Report button: iOS's planner is not a `ReportableScreen` (LANES rule 7).
 */
@Composable
fun UpgradePlannerScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberBuildingsSource(deps, tab)
    val loaded = holder.source.collectAsState().value
    val scope = rememberCoroutineScope()
    val model = remember(loaded, deps, tab) {
        loaded?.let { source ->
            UpgradePlannerModel(source.reads, scope, openItem = deps.openItem).also { planner ->
                planner.openRow = { rowId ->
                    // iOS `makeDetail(rowID:)`: nil (nothing pushed) for an id the tables do not hold.
                    if (UpgradeRef.parse(rowId)?.let(source.catalog::name) != null) deps.push(BuildingsRoutes.upgrade(tab, rowId))
                }
            }
        }
    }
    UpgradePlanner(
        state = model?.state?.collectAsState()?.value,
        graph = loaded?.graph,
        farmName = rememberShellFarmName(),
        onOpenTarget = { row -> model?.open(row.id) },
        onOpenMaterial = { row -> model?.open(row) },
        modifier = modifier,
    )
}

/**
 * The bar and the planner under it: the content once [state] is loaded, else the bar alone (LANES rule 6; [state] is
 * null while the catalog loads).
 */
@Composable
internal fun UpgradePlanner(
    state: UpgradePlannerState?,
    graph: ItemGraph?,
    farmName: String?,
    onOpenTarget: (UpgradeTargetRow) -> Unit,
    onOpenMaterial: (UpgradeMaterialRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(UpgradePlannerModel.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            // The planner waits for the farm's progress, so the empty text never shows before the targets are read.
            if (state != null && state.isLoaded) {
                UpgradePlannerContent(state, graph, onOpenTarget, onOpenMaterial, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/** The planner's column (iOS `UpgradePlannerContent`): `space.l` at the sides, `space.m` on top and apart. */
@Composable
private fun UpgradePlannerContent(
    state: UpgradePlannerState,
    graph: ItemGraph?,
    onOpenTarget: (UpgradeTargetRow) -> Unit,
    onOpenMaterial: (UpgradeMaterialRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
        modifier = modifier
            .verticalScroll(rememberScrollState()).clearOfAskBubble()
            .testTag(UpgradePlannerMetric.SCREEN_TAG)
            .padding(start = StardewSpace.l, end = StardewSpace.l, top = StardewSpace.m, bottom = StardewSpace.l),
    ) {
        if (state.targets.isEmpty()) {
            PlannerFactCard(UpgradePlannerModel.EMPTY_TEXT, Modifier.testTag(UpgradePlannerMetric.EMPTY_TAG))
            return@Column
        }
        StardewPlank(StardewPlankForm.Plain(UpgradePlannerModel.TARGETS_TITLE))
        Column {
            state.targets.forEach { target ->
                StardewRow(
                    title = target.title,
                    subtitle = target.subtitle,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = { onOpenTarget(target) },
                    modifier = Modifier.testTag(UpgradePlannerMetric.targetTag(target.id)),
                )
            }
        }
        if (state.clintLines.isNotEmpty()) {
            StardewPlank(StardewPlankForm.Plain(UpgradePlannerModel.CLINT_TITLE))
            PlannerFactCard(state.clintLines.joinToString("\n"), Modifier.testTag(UpgradePlannerMetric.CLINT_TAG))
        }
        StardewPlank(StardewPlankForm.Plain(UpgradePlannerModel.SHOPPING_TITLE))
        PlannerFactCard(state.goldText, Modifier.testTag(UpgradePlannerMetric.GOLD_TAG))
        Column {
            state.materials.forEach { row ->
                StardewRow(
                    title = row.title,
                    sprite = ItemSprite.of(graph, row.itemId, row.name),
                    showsSprite = true,
                    accessory = StardewRowAccessory.Opens,
                    onOpen = { onOpenMaterial(row) },
                    modifier = Modifier.testTag(UpgradePageMetric.materialTag(row)),
                )
            }
        }
    }
}

/** iOS `BuildingsFactCard`: one card, one TalkBack stop (as the upgrade page's facts card). */
@Composable
private fun PlannerFactCard(text: String, modifier: Modifier = Modifier) {
    StardewCard(modifier.clearAndSetSemantics { contentDescription = text }) {
        Text(
            text,
            style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The planner's tags (iOS accessibility identifiers; a material row's is [UpgradePageMetric.materialTag]). */
object UpgradePlannerMetric {
    const val SCREEN_TAG: String = "buildings.planner.content"
    const val EMPTY_TAG: String = "buildings.planner.empty"
    const val CLINT_TAG: String = "buildings.clint"
    const val GOLD_TAG: String = "buildings.gold"

    /** The tag of the target row [rowId] (`buildings.target.building:coop`). */
    fun targetTag(rowId: String): String = "buildings.target.$rowId"
}
