package com.pickledgames.stardewvalleyguide.ui.planner

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.planner.CoverageTool
import com.pickledgames.stardewvalleyguide.planner.CropGridStore
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutItemRow
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutModel
import com.pickledgames.stardewvalleyguide.planner.FarmLayoutState
import com.pickledgames.stardewvalleyguide.planner.GridPoint
import com.pickledgames.stardewvalleyguide.planner.LayoutText
import com.pickledgames.stardewvalleyguide.ui.design.PlanGridCell
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewMenuOption
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlanGrid
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlanGridSample
import com.pickledgames.stardewvalleyguide.ui.design.StardewProGate
import com.pickledgames.stardewvalleyguide.ui.design.StardewRadius
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowAccessory
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.StateFlow
import com.pickledgames.stardewvalleyguide.ui.design.clearOfAskBubble

/**
 * What the Farm Layout keeps in its own back-stack entry: the one [model] (DECISIONS A22), and the shell's paywall
 * opener, set while the screen is composed and cleared when it leaves.
 */
internal class FarmLayoutScreenHolder(store: FarmStore, isPro: StateFlow<Boolean>) : ViewModel() {
    var onShowPaywall: (() -> Unit)? = null
    val model = FarmLayoutModel(
        store.currentFarm(), isPro, { onShowPaywall?.invoke() }, CropGridStore(store), viewModelScope,
    )
}

/** The Farm Layout, `cropPlanner/layout` on any tab (ASV-617; iOS `FarmLayoutView.swift` at `034ccf35`). */
@Composable
fun FarmLayoutScreen(deps: FarmDependencies, modifier: Modifier = Modifier) {
    val owner = checkNotNull(LocalViewModelStoreOwner.current) { "The Farm Layout needs a ViewModelStoreOwner" }
    val holder = remember(owner) {
        val factory = viewModelFactory { initializer { FarmLayoutScreenHolder(deps.farmStore, deps.isPro) } }
        ViewModelProvider.create(owner, factory)["farmLayout", FarmLayoutScreenHolder::class]
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(holder) {
        holder.onShowPaywall = { currentDeps.onShowPaywall() }
        onDispose { holder.onShowPaywall = null }
    }
    val model = holder.model
    val configuration = LocalConfiguration.current
    LaunchedEffect(model, configuration) { model.retranslate() }
    val state by model.state.collectAsState()
    val isPro by model.isPro.collectAsState()
    FarmLayoutContent(
        isPro = isPro,
        state = state,
        farmName = rememberShellFarmName(),
        actions = remember(model) {
            FarmLayoutActions(
                showPaywall = model::showPaywall,
                selectTool = model::selectTool,
                setWidth = model::setWidth,
                setHeight = model::setHeight,
                tap = model::tap,
                remove = model::remove,
                clear = model::clear,
            )
        },
        modifier = modifier,
    )
}

/** What the screen's controls call. */
internal class FarmLayoutActions(
    val showPaywall: () -> Unit,
    val selectTool: (CoverageTool) -> Unit,
    val setWidth: (Int) -> Unit,
    val setHeight: (Int) -> Unit,
    val tap: (Int, Int) -> Unit,
    val remove: (FarmLayoutItemRow) -> Unit,
    val clear: () -> Unit,
)

/** The bar and everything under it. */
@Composable
internal fun FarmLayoutContent(
    isPro: Boolean,
    state: FarmLayoutState,
    farmName: String?,
    actions: FarmLayoutActions,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(FarmLayoutStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            val body = Modifier.weight(1f).fillMaxWidth()
            StardewProGate(
                isPro = isPro,
                featureName = LayoutText.SCREEN_TITLE,
                onShowPaywall = actions.showPaywall,
                modifier = body.verticalScroll(rememberScrollState()).clearOfAskBubble()
                    .padding(horizontal = StardewSpace.m, vertical = StardewSpace.s),
            ) {
                // Nothing until the farm's layout is read, so an unread one is never drawn as empty.
                if (state.isLoaded) LayoutList(state, actions, body)
            }
        }
    }
}

/** One placed tool's row, in reading order. While a recount runs, its title has no count, never an old one. */
private fun itemRows(state: FarmLayoutState): List<FarmLayoutItemRow> {
    val counted = if (state.isCounting) emptyMap() else state.rows.associateBy { it.point }
    return state.placements.entries
        .sortedWith(compareBy({ it.key.y }, { it.key.x }))
        .map { (point, tool) ->
            counted[point]?.takeIf { it.tool == tool }
                ?: FarmLayoutItemRow(point, tool, LayoutText.name(tool), LayoutText.rowSubtitle(point))
        }
}

private fun gridTiles(state: FarmLayoutState): Map<GridPoint, PlanGridCell> {
    val tiles = HashMap<GridPoint, PlanGridCell>()
    for (point in state.watered) if (state.size.contains(point)) tiles[point] = PlanGridCell(watered = true)
    for (point in state.protected) {
        if (state.size.contains(point)) tiles[point] = (tiles[point] ?: PlanGridCell()).copy(protected = true)
    }
    // A placed tool's tile shows the tool alone, even while the tiles of the last count still hold its own.
    for ((point, tool) in state.placements) tiles[point] = PlanGridCell(mark = LayoutText.mark(tool))
    return tiles
}

@Composable
private fun LayoutList(state: FarmLayoutState, actions: FarmLayoutActions, modifier: Modifier) {
    val farmId = state.farmId
    // Keyed on the farm: a switch closes an open dialog, even one too quick to show the unread state between.
    var clearing by rememberSaveable(farmId) { mutableStateOf(false) }
    var placing by rememberSaveable(farmId) { mutableStateOf(false) }
    var column by rememberSaveable(farmId) { mutableIntStateOf(1) }
    var row by rememberSaveable(farmId) { mutableIntStateOf(1) }
    val tiles = remember(state.watered, state.protected, state.placements) { gridTiles(state) }
    val rows = remember(state.placements, state.rows, state.isCounting) { itemRows(state) }
    // The dialog reopens on the last column and row used.
    val openPlace = { placing = true }
    val controls = Modifier.padding(horizontal = StardewSpace.m, vertical = StardewSpace.xs)
    LazyColumn(
        modifier.testTag(FarmLayoutTags.LIST),
        contentPadding = PaddingValues(bottom = StardewSpace.m).clearOfAskBubble(),
    ) {
        item(key = "tool") { ToolMenu(state.tool, actions.selectTool, controls) }
        item(key = "width") {
            SideStepper(LayoutText.WIDTH_TITLE, state.width, actions.setWidth, controls.testTag(FarmLayoutTags.WIDTH))
        }
        item(key = "height") {
            SideStepper(
                LayoutText.HEIGHT_TITLE, state.height, actions.setHeight, controls.testTag(FarmLayoutTags.HEIGHT),
            )
        }
        item(key = "shrink") { StardewCenteredRow(LayoutText.SHRINK_NOTE, Modifier.stardewRowInset()) }
        item(key = "summary") {
            StardewCenteredRow(
                if (state.isCounting) FarmLayoutStrings.COUNTING else state.summaryText,
                Modifier.stardewRowInset().testTag(FarmLayoutTags.SUMMARY),
            )
        }
        item(key = "hint") { StardewCenteredRow(LayoutText.HINT, Modifier.stardewRowInset()) }
        item(key = "grid") {
            StardewPlanGrid(
                width = state.width,
                height = state.height,
                tiles = tiles,
                label = LayoutText.GRID_LABEL,
                value = state.sizeText,
                // What the click does: it opens the dialog, which only places. Removing is each item row's action.
                onClickLabel = FarmLayoutStrings.PLACE_ON_TILE,
                onAccessibilityClick = openPlace,
                onTap = actions.tap,
                modifier = controls.testTag(FarmLayoutTags.GRID),
                actions = listOf(CustomAccessibilityAction(FarmLayoutStrings.PLACE_ON_TILE) { openPlace(); true }),
            )
        }
        item(key = "legend") { Legend(controls) }
        if (state.placements.isEmpty()) {
            item(key = "empty") {
                StardewCenteredRow(LayoutText.EMPTY_TEXT, Modifier.stardewRowInset().testTag(FarmLayoutTags.EMPTY))
            }
        } else {
            items(rows, key = { "item|${it.id}" }) { item ->
                StardewRow(
                    title = item.title,
                    subtitle = item.subtitle,
                    accessory = StardewRowAccessory.None,
                    actions = listOf(
                        CustomAccessibilityAction(LayoutText.REMOVE_TITLE) { actions.remove(item); true },
                    ),
                    modifier = Modifier.stardewRowInset().testTag(FarmLayoutTags.item(item.point)),
                )
            }
            item(key = "clear") {
                Box(
                    Modifier.fillMaxWidth().stardewRowInset().padding(top = StardewSpace.s),
                    contentAlignment = Alignment.Center,
                ) {
                    StardewButton(LayoutText.CLEAR_TITLE, { clearing = true }, Modifier.testTag(FarmLayoutTags.CLEAR))
                }
            }
        }
    }
    if (clearing) {
        LayoutPrompt(
            title = "${LayoutText.CLEAR_TITLE}?",
            confirm = LayoutText.CLEAR_TITLE,
            onConfirm = {
                clearing = false
                actions.clear()
            },
            onCancel = { clearing = false },
        )
    }
    if (placing) {
        val x = column.coerceIn(1, state.width)
        val y = row.coerceIn(1, state.height)
        val taken = GridPoint(x - 1, y - 1) in state.placements
        LayoutPrompt(
            title = FarmLayoutStrings.PLACE_ON_TILE,
            confirm = FarmLayoutStrings.PLACE,
            // A tap on a placed tool removes it, so "Place" never taps one.
            confirmEnabled = !taken,
            onConfirm = {
                placing = false
                actions.tap(x - 1, y - 1)
            },
            onCancel = { placing = false },
        ) {
            TileStepper(FarmLayoutStrings.COLUMN, x, state.width, { column = it }, FarmLayoutTags.COLUMN)
            TileStepper(FarmLayoutStrings.ROW, y, state.height, { row = it }, FarmLayoutTags.ROW)
            if (taken) {
                Text(
                    FarmLayoutStrings.TAKEN,
                    style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textPrimary),
                )
            }
        }
    }
}

@Composable
private fun ToolMenu(tool: CoverageTool, onSelect: (CoverageTool) -> Unit, modifier: Modifier) {
    StardewCard(modifier) {
        val name = LayoutText.name(tool)
        StardewMenuButton(
            title = trc("FarmPlannerFeature", "%@: %@", LayoutText.TOOL_TITLE, name),
            options = CoverageTool.values().map { StardewMenuOption(it.kind, LayoutText.name(it), isChosen = it == tool) },
            // The title says the value, so TalkBack gets no state as well.
            value = null,
            onChoose = { kind -> CoverageTool.ofKind(kind)?.let(onSelect) },
            modifier = Modifier.fillMaxWidth().testTag(FarmLayoutTags.TOOL),
        )
    }
}

@Composable
private fun SideStepper(title: String, value: Int, onChange: (Int) -> Unit, modifier: Modifier) {
    StardewStepperCard(
        text = trc("FarmPlannerFeature", "%@: %@", title, value),
        name = title,
        value = "$value",
        canDecrement = value > FarmLayoutModel.MIN_SIDE,
        canIncrement = value < FarmLayoutModel.MAX_SIDE,
        onStep = { up -> onChange(if (up) value + 1 else value - 1) },
        modifier = modifier,
    )
}

@Composable
private fun TileStepper(title: String, value: Int, last: Int, onChange: (Int) -> Unit, tag: String) {
    StardewStepperCard(
        text = trc("FarmPlannerFeature", "%@: %@", title, value),
        name = title,
        value = "$value",
        canDecrement = value > 1,
        canIncrement = value < last,
        onStep = { up -> onChange(if (up) value + 1 else value - 1) },
        modifier = Modifier.testTag(tag),
    )
}

/** What each mark means: the watered and protected tiles, then each tool's letter. */
@Composable
private fun Legend(modifier: Modifier) {
    val entries = listOf(
        PlanGridCell(watered = true) to FarmLayoutStrings.WATERED,
        PlanGridCell(protected = true) to FarmLayoutStrings.PROTECTED,
    ) + CoverageTool.values().map { PlanGridCell(mark = LayoutText.mark(it)) to LayoutText.name(it) }
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs),
        modifier = modifier
            .fillMaxWidth()
            .background(StardewTheme.colors.surfaceOnArt)
            .padding(StardewSpace.s),
    ) {
        entries.forEach { (cell, text) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                StardewPlanGridSample(cell)
                Text(text, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            }
        }
    }
}

/**
 * The screen's two dialogs, drawn as Farm Settings' prompts draw theirs (a full-window [Dialog] with its own scrim and
 * an opaque `surfaceOnArt` card; not Material's `AlertDialog`, ASV-303): [title], [content], Cancel and [confirm].
 */
@Composable
private fun LayoutPrompt(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit = {},
) {
    BackHandler(onBack = onCancel)
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        val colors = StardewTheme.colors
        val buttonStyle = StardewTheme.textStyle(StardewTextRole.Body).copy(shadow = null)
        val buttonColors = ButtonDefaults.textButtonColors(
            contentColor = colors.tint,
            disabledContentColor = colors.tint.copy(alpha = DISABLED_ALPHA),
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(SCRIM)
                    .clearAndSetSemantics {}
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCancel,
                    ),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(StardewSpace.m),
                modifier = Modifier
                    .padding(StardewSpace.xl)
                    .widthIn(max = PROMPT_MAX_WIDTH)
                    .fillMaxWidth()
                    .background(colors.surfaceOnArt, RoundedCornerShape(StardewRadius.card))
                    .pointerInput(Unit) { detectTapGestures {} }
                    .semantics { paneTitle = title }
                    .testTag(FarmLayoutTags.PROMPT)
                    .verticalScroll(rememberScrollState())
                    .padding(StardewSpace.l),
            ) {
                Text(
                    title,
                    style = StardewTheme.textStyle(StardewTextRole.RowTitle).copy(color = colors.textPrimary),
                    modifier = Modifier.semantics { heading() },
                )
                content()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(StardewSpace.s, Alignment.End),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TextButton(onClick = onCancel, colors = buttonColors) {
                        Text(FarmLayoutStrings.CANCEL, style = buttonStyle.copy(color = colors.tint))
                    }
                    TextButton(
                        onClick = onConfirm,
                        enabled = confirmEnabled,
                        colors = buttonColors,
                        modifier = Modifier.testTag(FarmLayoutTags.CONFIRM),
                    ) {
                        val alpha = if (confirmEnabled) 1f else DISABLED_ALPHA
                        Text(confirm, style = buttonStyle.copy(color = colors.tint.copy(alpha = alpha)))
                    }
                }
            }
        }
    }
}

private val SCRIM = Color.Black.copy(alpha = 0.32f)
private val PROMPT_MAX_WIDTH = 320.dp
private const val DISABLED_ALPHA = 0.4f

/** The words only the screen says (the model's are [LayoutText]), translated on each read. */
object FarmLayoutStrings {
    /** The bar title. */
    val TITLE: String get() = tr("Farm Layout")
    val WATERED: String get() = tr("Watered (blue, drop)")
    val PROTECTED: String get() = tr("Protected (dashed outline, corner)")
    val PLACE_ON_TILE: String get() = tr("Place on a tile")
    val PLACE: String get() = tr("Place")
    val CANCEL: String get() = tr("Cancel")
    val COLUMN: String get() = tr("Column")
    val ROW: String get() = tr("Row")
    val TAKEN: String get() = tr("That tile already has a tool.")
    val COUNTING: String get() = tr("Counting tiles…")
}

/** The screen's tags, as iOS's accessibility identifiers. */
object FarmLayoutTags {
    const val LIST = "layout.list"
    const val TOOL = "layout.tool"
    const val WIDTH = "layout.width"
    const val HEIGHT = "layout.height"
    const val SUMMARY = "layout.summary"
    const val GRID = "layout.grid"
    const val EMPTY = "layout.empty"
    const val CLEAR = "layout.clear"
    const val PROMPT = "layout.prompt"
    const val CONFIRM = "layout.prompt.confirm"
    const val COLUMN = "layout.prompt.column"
    const val ROW = "layout.prompt.row"

    fun item(point: GridPoint): String = "layout.item.${point.x}.${point.y}"
}
