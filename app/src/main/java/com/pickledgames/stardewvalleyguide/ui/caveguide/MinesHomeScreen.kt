package com.pickledgames.stardewvalleyguide.ui.caveguide

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeModel
import com.pickledgames.stardewvalleyguide.caveguide.MinesHomeState
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewSwitch
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.monsters.MonstersRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.CancellationException
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/*
 * ASV-569: the Mines home, iOS `MinesHomeView`, `MinesProgressCard` and `MinesHostingController`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/MinesViews.swift:41-161`, `CaveGuideFeature.swift:271-307` at
 * `034ccf35`) over ASV-564's [MinesHomeModel].
 */

/** The Mines home's test tags (iOS accessibility identifiers, `caveGuide.*`). */
object MinesHomeTags {
    const val CLOSED_BANNER: String = "caveGuide.closedBanner"
    const val DEEPEST_FLOOR: String = "caveGuide.deepestFloor"
    const val PROGRESS: String = "caveGuide.progress"
    const val NEXT_ELEVATOR: String = "caveGuide.nextElevator"
    const val NEW_AREA_WARNING: String = "caveGuide.newAreaWarning"
    const val DANGEROUS_MODE: String = "caveGuide.dangerousMode"

    /** A gear row's tag. */
    fun gear(id: String): String = "caveGuide.gear.$id"

    /** A "Browse" row's tag. */
    fun browse(destination: MinesHomeModel.Destination): String = "caveGuide.browse.${destination.name}"
}

/** The words the Mines home says beyond its model's (iOS string catalog keys). */
object MinesHomeStrings {
    val NEXT_FLOORS: String get() = tr("Next floors")
    val RECOMMENDED_GEAR: String get() = tr("Recommended gear")
    val BROWSE: String get() = tr("Browse")
    val JUMP_TO_ELEVATOR: String get() = tr("Jump to elevator")
    val ENTRANCE: String get() = tr("Entrance")
    val DEEPEST_FLOOR_NAME: String get() = tr("Deepest floor reached")
    val DANGEROUS_MODE: String get() = tr("Dangerous mode")

    fun deepestFloor(floor: Int): String = tr("Deepest floor reached: %@", floor)

    /** An elevator stop's name: "Entrance" for 0, else "Floor N". */
    fun stop(floor: Int): String = if (floor == 0) ENTRANCE else tr("Floor %@", floor)

    /** A "Browse" row's route on [tab]. */
    fun route(tab: ShellTab, destination: MinesHomeModel.Destination): String = when (destination) {
        MinesHomeModel.Destination.FLOOR_BROWSER -> CaveGuideRoutes.floors(tab)
        MinesHomeModel.Destination.TREASURE -> CaveGuideRoutes.treasure(tab)
        MinesHomeModel.Destination.RESOURCE_FINDER -> CaveGuideRoutes.finder(tab)
        MinesHomeModel.Destination.PREP -> CaveGuideRoutes.prep(tab)
    }
}

/**
 * The Mines home on [tab]: bar "The Mines" with the farm line (every pushed Cave Guide page shows it, none shows co-op
 * chrome; iOS mounts that on the root only), then, once the tables and the farm's Mines are read, the closed banner, the
 * progress card, the next-elevator line, the "Next floors" plank with the new-area warning and five floor rows, the
 * "Recommended gear" plank and the "Browse" plank. While they load only the bar draws (LANES rule 6). Not a
 * `ReportableScreen` (LANES rule 7): no Report button.
 *
 * The model is this entry's, built on [rememberKeyedScope] keyed as its own `remember` is: the tables, the farm id and the player (A13, A14, A18): a farm switch builds a
 * new model on a new scope. Writes run on the screen's own scope through [launchEdit] and stay on the page (iOS stays).
 * The model is a flow over the farm's rows and date, so a write made on a pushed page shows on Back with nothing to
 * re-read (iOS `viewWillAppear` calls `viewModel.reload()`; [MinesHomeModel] has no saved list choices to reload).
 * The openers are set in a [DisposableEffect] and cleared, by identity, when the screen leaves (A22).
 */
@Composable
fun MinesHomeScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MinesHomeModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            MinesHome(deps, tab, Modifier.weight(1f).fillMaxWidth())
        }
    }
}

/**
 * The Cave Guide's tables, read once per visit (null while they load, or when they cannot be read: the screen then
 * draws its bar alone and the process does not crash). The one loader every Cave Guide screen takes ([CaveGuideTables.of]).
 */
@Composable
internal fun rememberCaveGuideTables(deps: ExploreDependencies): CaveGuideTables? =
    produceState<CaveGuideTables?>(initialValue = null, deps.guideData) {
        value = try {
            CaveGuideTables.of(deps.guideData)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e("CaveGuide", "Cave Guide tables failed to load", error)
            null
        }
    }.value

/**
 * A monster name's tap (iOS `pushMonsterDetail`, `AppShellCoordinator.swift:620-624`): pushes the monster's page on [tab]
 * through [push], on the same stack, only when [id] is in the monster table; an unknown id pushes nothing.
 */
internal fun pushMonster(tables: CaveGuideTables, tab: ShellTab, id: String, push: (String) -> Unit) {
    if (tables.monsters.none { it.id == id }) return
    push(MonstersRoutes.monster(tab, id))
}

/** The openers the model's constructor takes, set from composition and dropped on dispose (A22). */
private class MinesHomeOpeners {
    var openItem: ((String) -> Unit)? = null
    var showMonster: ((String) -> Unit)? = null
}

@Composable
private fun MinesHome(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier) {
    val tables = rememberCaveGuideTables(deps)
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    if (tables == null || id == null) return
    val player = rememberChecklistPlayer()
    val modelScope = rememberKeyedScope(tables, id, player)
    val openers = remember(id) { MinesHomeOpeners() }
    val model = remember(tables, id, player) {
        MinesHomeModel(
            tables = tables,
            store = deps.farmStore,
            farmId = id,
            scope = modelScope,
            player = player,
            openItem = { itemId -> openers.openItem?.invoke(itemId) },
            showMonster = { monsterId -> openers.showMonster?.invoke(monsterId) },
        )
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(openers, tab, tables) {
        val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
        val showMonster: (String) -> Unit = { monsterId -> pushMonster(tables, tab, monsterId) { route -> currentDeps.push(route) } }
        openers.openItem = openItem
        openers.showMonster = showMonster
        onDispose {
            if (openers.openItem === openItem) openers.openItem = null
            if (openers.showMonster === showMonster) openers.showMonster = null
        }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) return
    val scope = rememberCoroutineScope()
    Column(modifier.verticalScroll(rememberScrollState()).clearOfAskBubble()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
            modifier = Modifier.stardewRowInset().padding(vertical = StardewSpace.m),
        ) {
            state.closedBanner?.let { StardewCenteredRow(it, Modifier.testTag(MinesHomeTags.CLOSED_BANNER)) }
            MinesProgressCard(
                state,
                onStep = { up -> scope.launchEdit { if (up) model.stepUp() else model.stepDown() } },
                onJump = { floor -> scope.launchEdit { model.jumpToElevator(floor) } },
                onDangerous = { on -> scope.launchEdit { model.setDangerousMode(on) } },
            )
            StardewCenteredRow(state.nextElevatorText, Modifier.testTag(MinesHomeTags.NEXT_ELEVATOR))
        }
        StardewPlank(StardewPlankForm.Plain(MinesHomeStrings.NEXT_FLOORS))
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            state.newAreaWarning?.let { StardewCenteredRow(it, Modifier.testTag(MinesHomeTags.NEW_AREA_WARNING)) }
            state.upcoming.forEach { row ->
                MinesFloorRowView(
                    row,
                    sprite = { itemId, name -> ItemSprite.of(tables.items, itemId, name) },
                    perform = model::perform,
                )
            }
        }
        StardewPlank(StardewPlankForm.Plain(MinesHomeStrings.RECOMMENDED_GEAR))
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            state.gear.forEach { line -> GearRow(line, tables, model) }
        }
        StardewPlank(StardewPlankForm.Plain(MinesHomeStrings.BROWSE))
        Column(Modifier.stardewRowInset().padding(bottom = StardewSpace.m)) {
            MinesHomeModel.BROWSE_ROWS.forEach { row ->
                StardewRow(
                    title = row.title,
                    onOpen = { currentDeps.push(MinesHomeStrings.route(tab, row.destination)) },
                    modifier = Modifier.testTag(MinesHomeTags.browse(row.destination)),
                )
            }
        }
    }
}

/** A gear line: the item's row, opening it, or a row with no arrow while the line has no item yet (iOS `gearRow`). */
@Composable
private fun GearRow(line: MinesHomeModel.GearLine, tables: CaveGuideTables, model: MinesHomeModel) {
    val itemId = line.itemId
    if (itemId != null) {
        StardewRow(
            title = line.title,
            subtitle = line.subtitle,
            sprite = ItemSprite.of(tables.items, itemId, line.title),
            showsSprite = true,
            onOpen = { model.openItem(itemId) },
            modifier = Modifier.testTag(MinesHomeTags.gear(line.id)),
        )
    } else {
        StardewRow(
            title = line.title,
            subtitle = line.subtitle,
            accessory = StardewRowAccessory.None,
            modifier = Modifier.testTag(MinesHomeTags.gear(line.id)),
        )
    }
}

/**
 * Deepest floor (the stepper, the elevator jump, the progress bar) and Dangerous mode (iOS `MinesProgressCard`). The
 * stepper is 0…[MinesHomeState.maxFloor]; the menu is "Jump to elevator" with the shown stop as its value.
 */
@Composable
private fun MinesProgressCard(
    state: MinesHomeState,
    onStep: (up: Boolean) -> Unit,
    onJump: (Int) -> Unit,
    onDangerous: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
        StardewStepperCard(
            text = MinesHomeStrings.deepestFloor(state.deepestFloor),
            name = MinesHomeStrings.DEEPEST_FLOOR_NAME,
            value = state.deepestFloor.toString(),
            canDecrement = state.deepestFloor > 0,
            canIncrement = state.deepestFloor < state.maxFloor,
            onStep = onStep,
            modifier = Modifier.testTag(MinesHomeTags.DEEPEST_FLOOR),
        )
        StardewCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.s)) {
                StardewMenuButton(
                    title = MinesHomeStrings.JUMP_TO_ELEVATOR,
                    options = state.elevatorStops.map { stop ->
                        StardewMenuOption(stop.toString(), MinesHomeStrings.stop(stop), isChosen = stop == state.elevatorStart)
                    },
                    value = MinesHomeStrings.stop(state.elevatorStart),
                    onChoose = { stop -> onJump(stop.toInt()) },
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
                    modifier = Modifier.testTag(MinesHomeTags.PROGRESS).clearAndSetSemantics {
                        contentDescription = state.progressText
                        progressBarRangeInfo = ProgressBarRangeInfo(state.progressFraction.toFloat(), 0f..1f)
                    },
                ) {
                    Text(state.progressText, style = StardewTheme.textStyle(StardewTextRole.Body))
                    MinesProgressBar(state.progressFraction.toFloat())
                }
            }
        }
        StardewSwitch(
            title = MinesHomeStrings.DANGEROUS_MODE,
            checked = state.dangerousMode,
            onCheckedChange = onDangerous,
            modifier = Modifier.testTag(MinesHomeTags.DANGEROUS_MODE),
        )
    }
}

/** The progress bar (iOS a linear `ProgressView` tinted `progressTint`): a 4 dp rounded track filled to [fraction]. */
@Composable
private fun MinesProgressBar(fraction: Float) {
    val colors = StardewTheme.colors
    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
        val radius = CornerRadius(size.height / 2, size.height / 2)
        drawRoundRect(colors.progressTrack, cornerRadius = radius)
        val filled = size.width * fraction.coerceIn(0f, 1f)
        if (filled > 0f) drawRoundRect(colors.progressFill, size = Size(filled, size.height), cornerRadius = radius)
    }
}
