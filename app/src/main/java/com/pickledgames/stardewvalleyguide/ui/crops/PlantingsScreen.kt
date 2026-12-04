package com.pickledgames.stardewvalleyguide.ui.crops

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.pickledgames.stardewvalleyguide.crops.PlantingRow
import com.pickledgames.stardewvalleyguide.crops.PlantingsModel
import com.pickledgames.stardewvalleyguide.crops.PlantingsState
import com.pickledgames.stardewvalleyguide.crops.PlantingsText
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewButton
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.notes.NotesPopupMenu
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull

/**
 * My plantings (ASV-424), iOS `PlantingsHostingController` / `PlantingsView` / `PlantingsRows` / `PlantingRowView`
 * (`Packages/CropsFeature/Sources/CropsFeature/PlantingsView.swift` at `034ccf35`) over [PlantingsModel], on
 * `crops/plantings` of [tab] (pushed from the Crops list's "My plantings" row and from the harvest calculator).
 *
 * - The bar is "My plantings" with the farm line ([rememberShellFarmName]) from the **first frame**. No Report: only the
 *   crop page is a `ReportableScreen` (LANES rule 7).
 * - `Patterns/List` ([StardewListScreen]): "Search plantings", "Sort & filter" (Sort: Next harvest / A–Z; Show or Hide
 *   completed, hidden by default). While the plantings load only the header draws (LANES rule 6); then the shared
 *   empty-state row, or "No plantings yet…" when the farm has none, or the rows. iOS draws this list on its
 *   `StardewListScreen`, not on the tracker list (which has no sprite, remove action or "none yet" line).
 * - A row ([PlantingRowItem]): the "Harvested" box on a one-shot crop only, the crop's sprite, "Cauliflower ×10" over its
 *   status; one TalkBack stop whose actions are "Mark done" / "Mark not done" and "Remove planting". The row's tap
 *   opens the crop's item page on [tab] ([FarmDependencies.openItem]). "Remove planting" is the long-press menu, a
 *   leftward swipe's button and the custom action; not confirmed, as iOS (D1).
 * - Writes go through [launchEdit]; the box and Remove decide from the store's fresh read under its per-farm lock
 *   ([PlantingsModel.toggleHarvested]), never from the row drawn, so a quick second tap acts on the first one's write.
 * - The model lives in this page's back-stack entry ([rememberPlantingsSource], DECISIONS A18), keyed on the farm id
 *   inside ([PlantingsModel]); the search text is `rememberSaveable` (A13). Each time the page comes back into view
 *   the menu re-reads its saved choices (iOS `viewWillAppear`), as the list can be open on two tabs.
 */
@Composable
fun PlantingsScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val source = rememberPlantingsSource(deps, tab)
    val loaded by source.loaded.collectAsState()
    val state by source.state.collectAsState()
    val model = loaded?.model
    val scope = rememberCoroutineScope()
    var search by rememberSaveable { mutableStateOf("") }
    if (model != null) {
        SideEffect { model.search.value = search }
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
    }
    PlantingsList(
        state = state,
        menu = model?.menu,
        farmName = rememberShellFarmName(),
        graph = loaded?.graph,
        search = search,
        onSearchChange = { search = it },
        onToggle = { id -> model?.let { scope.launchEdit { it.toggleHarvested(id) } } },
        onOpen = { row -> deps.openItem(row.cropItemId) },
        onRemove = { id -> model?.let { scope.launchEdit { it.remove(id) } } },
        onEmptyState = { empty ->
            if (empty == ListEmptyState.NoMatches) {
                search = ""
            } else {
                model?.resolve(empty)
            }
        },
        modifier = modifier,
    )
}

/**
 * The page under [state] (null while the tables load) and [menu] (null until the model is built: the header with no
 * sheet), split from [PlantingsScreen] so a test drives it without a shell.
 */
@Composable
internal fun PlantingsList(
    state: PlantingsState?,
    menu: ListDisplayOptionsMenu?,
    farmName: String?,
    graph: ItemGraph?,
    search: String,
    onSearchChange: (String) -> Unit,
    onToggle: (String) -> Unit,
    onOpen: (PlantingRow) -> Unit,
    onRemove: (String) -> Unit,
    onEmptyState: (ListEmptyState) -> Unit,
    modifier: Modifier = Modifier,
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val layout = menu?.let {
        val options by it.options.collectAsState()
        remember(it, options) { it.layout() }
    }
    val loaded = state?.takeIf { it.isLoaded }
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(PlantingsText.SCREEN_TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            StardewListScreen(
                placeholder = PlantingsText.PLACEHOLDER,
                search = search,
                onSearchChange = onSearchChange,
                changedCount = layout?.changedCount ?: 0,
                onOpenSheet = { if (menu != null) sheetOpen = true },
                emptyState = loaded?.emptyState,
                onEmptyState = onEmptyState,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag(PlantingsMetric.SCREEN_TAG),
            ) {
                if (loaded == null) return@StardewListScreen
                if (loaded.hasNone) {
                    item(key = PlantingsMetric.NONE_YET_TAG) {
                        StardewCenteredRow(PlantingsText.NONE_YET, Modifier.testTag(PlantingsMetric.NONE_YET_TAG).stardewRowInset())
                    }
                }
                items(loaded.rows, key = { "crops.planting.${it.id}" }) { row ->
                    PlantingRowItem(row, graph, onToggle, onOpen, onRemove)
                }
            }
        }
    }
    if (sheetOpen && menu != null) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/**
 * One planting (iOS `PlantingRowView`): the box on a one-shot crop, the crop's sprite, the title over its status. One
 * TalkBack stop, read "Cauliflower ×1, Ready in 12 days", with "Mark done" (a box only) and "Remove planting".
 */
@Composable
private fun PlantingRowItem(
    row: PlantingRow,
    graph: ItemGraph?,
    onToggle: (String) -> Unit,
    onOpen: (PlantingRow) -> Unit,
    onRemove: (String) -> Unit,
) {
    PlantingRemovable(onRemove = { onRemove(row.id) }, modifier = Modifier.testTag(PlantingsMetric.rowTag(row.id))) { actions ->
        StardewRow(
            title = row.title,
            subtitle = row.status,
            sprite = ItemSprite.of(graph, row.cropItemId, row.cropName),
            showsSprite = true,
            isChecked = if (row.canMarkHarvested) row.isHarvested else null,
            onToggle = if (row.canMarkHarvested) ({ onToggle(row.id) }) else null,
            onOpen = { onOpen(row) },
            actions = actions,
        )
    }
}

/**
 * A row's "Remove planting" (iOS `.contextMenu` and `.accessibilityAction(named:)`; the swipe as ASV-428's Notes rows):
 * the accessibility action handed to [content] (the row clears and sets its own semantics, so it carries the action
 * itself), a long press that opens a menu with "Remove planting", and a leftward swipe past
 * [PlantingsMetric.swipeThreshold] that shows a "Remove planting" button beside the row (a rightward one hides it). No
 * confirmation, as iOS (README decision 7).
 */
@Composable
private fun PlantingRemovable(
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (actions: List<CustomAccessibilityAction>) -> Unit,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val threshold = with(LocalDensity.current) { PlantingsMetric.swipeThreshold.toPx() }
    val across = remember { FloatArray(1) }
    val actions = remember(onRemove) { listOf(CustomAccessibilityAction(PlantingsText.REMOVE_ACTION) { onRemove(); true }) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        // The inset is inside the gestures, so a swipe that starts at the row's edge is still the row's.
        modifier = modifier
            .draggable(
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta -> across[0] += delta },
                onDragStarted = { across[0] = 0f },
                onDragStopped = {
                    if (across[0] < -threshold) revealed = true else if (across[0] > threshold) revealed = false
                },
            )
            .pointerInput(Unit) {
                // On the Initial pass, before the row's own tap: a press held past the long-press timeout without
                // moving opens the menu, and the rest of that gesture is consumed so the row does not open too.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val change = awaitPointerEvent(PointerEventPass.Initial).changes
                                .firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed || (change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                        }
                    }
                    if (released == null) {
                        menuOpen = true
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { it.consume() }
                        } while (event.changes.any { it.pressed })
                    }
                }
            }
            .stardewRowInset(),
    ) {
        Box(Modifier.weight(1f)) {
            content(actions)
            if (menuOpen) {
                NotesPopupMenu(
                    options = listOf(PlantingsText.REMOVE_ACTION to { menuOpen = false; onRemove() }),
                    onDismiss = { menuOpen = false },
                )
            }
        }
        if (revealed) {
            StardewButton(
                title = PlantingsText.REMOVE_ACTION,
                onClick = {
                    revealed = false
                    onRemove()
                },
                // As wide as its words: the button fills the width it is given.
                modifier = Modifier.width(IntrinsicSize.Max).testTag(PlantingsMetric.SWIPE_REMOVE_TAG),
            )
        }
    }
}

/** My plantings' fixed values. */
object PlantingsMetric {
    /** The list's test tag. */
    const val SCREEN_TAG: String = "crops.plantings"

    /** "No plantings yet…". */
    const val NONE_YET_TAG: String = "crops.plantings.noneYet"

    /** The button a leftward swipe shows. */
    const val SWIPE_REMOVE_TAG: String = "crops.plantings.swipeRemove"

    /** How far a row is dragged sideways before the swipe counts (ASV-428's Notes rows: 50 dp). */
    val swipeThreshold = 50.dp

    /** A planting row's test tag: iOS's accessibility identifier `crops.planting.<id>`. */
    fun rowTag(id: String): String = "crops.planting.$id"
}

/** The model with the item graph its rows' sprites come from, read together so a row never redraws its art. */
internal class PlantingsLoaded(val model: PlantingsModel, val graph: ItemGraph)

/**
 * Where My plantings keeps its one [PlantingsModel]: a [ViewModel] in the page's back-stack entry. It reads `Crops.json`,
 * FarmCalc's catalog and the item graph once, builds the model (which follows the current farm by id itself), and
 * collects [PlantingsModel.state] once, for as long as the entry lives.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PlantingsHolder(
    guideData: GuideData,
    store: FarmStore,
    displayOptions: ListDisplayOptionsStore,
) : ViewModel() {
    /** Null until the tables are read. */
    val loaded: StateFlow<PlantingsLoaded?> = flow {
        val model = PlantingsModel(
            store = store,
            crops = guideData.crops().rows,
            catalog = FarmCalcCatalog.load(guideData),
            displayOptions = displayOptions,
            scope = viewModelScope,
        )
        emit(PlantingsLoaded(model, guideData.itemGraph()))
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The model's state; null while the tables load. */
    val state: StateFlow<PlantingsState?> = loaded
        .flatMapLatest { it?.model?.state ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "crops/plantings"
    }
}

/**
 * My plantings' [PlantingsHolder], in the back-stack entry of [CropsRoutes.plantings] on [tab] (the page's own:
 * DECISIONS A18), or the screen's [LocalViewModelStoreOwner] outside the shell. The **holder itself** is remembered
 * once per screen, so a screen still recomposing while it fades out never reads a popped entry.
 */
@Composable
internal fun rememberPlantingsSource(deps: FarmDependencies, tab: ShellTab): PlantingsHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "My plantings needs a ViewModelStoreOwner" }
    return remember(deps, local) {
        val owner = deps.backStackEntry(CropsRoutes.plantings(tab)) ?: local
        val factory = viewModelFactory {
            initializer { PlantingsHolder(deps.guideData, deps.farmStore, deps.listDisplayOptions) }
        }
        ViewModelProvider.create(owner, factory)[PlantingsHolder.KEY, PlantingsHolder::class]
    }
}
