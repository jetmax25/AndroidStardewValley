package com.pickledgames.stardewvalleyguide.ui.caveguide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.caveguide.CaveAreaAction
import com.pickledgames.stardewvalleyguide.caveguide.CaveGuideTables
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreaRow
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreasModel
import com.pickledgames.stardewvalleyguide.caveguide.SecretAreasState
import com.pickledgames.stardewvalleyguide.farm.currentFarmId
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/*
 * ASV-579: the secret areas, iOS `SecretAreasView`, `SecretAreasRows` and `SecretAreaRowView`
 * (`Packages/CaveGuideFeature/Sources/CaveGuideFeature/CaveAreasViews.swift:225-288`, `CaveGuideFeature.swift:183-189` at
 * `034ccf35`) over ASV-577's [SecretAreasModel], drawing the shared [CaveAreaRow]. `StardewAdaptiveColumns` and
 * `bubbleClearance` are not ported (see ForgeScreen.kt: Android has no regular-width shell).
 */

/** The secret-areas screen's test tags (iOS accessibility identifiers, `caveGuide.secretArea.*`). */
object SecretAreasTags {
    /** The list under the bar. */
    const val LIST: String = "caveGuide.secretAreas.list"

    /** An area's row (iOS `caveGuide.secretArea.<id>`). */
    fun row(id: String): String = "caveGuide.secretArea.$id"
}

/** The opener the model's constructor takes, set from composition and dropped on dispose (A22). */
private class SecretAreasOpeners {
    var openItem: ((String) -> Unit)? = null
}

/**
 * The secret areas: bar "Secret areas" with the farm line (a pushed page carries no co-op chrome), then `Patterns/List`:
 * "Search areas", "Sort & filter" (A-Z, Completed), one row per cave (or the shared empty-state row). While the tables or
 * the farm's rows load only the list's header draws (LANES rule 6). Not a `ReportableScreen` (LANES rule 7, iOS
 * `AppShellCoordinator.swift:2823`: no Cave Guide screen conforms): no Report button.
 */
@Composable
fun SecretAreasScreen(deps: ExploreDependencies, modifier: Modifier = Modifier) {
    SecretAreasScreen(rememberCaveGuideTables(deps), deps, modifier)
}

/** The secret areas over [tables] (null while they load): the route's, or a test's over fixture tables. */
@Composable
internal fun SecretAreasScreen(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    /** Runs each time a model is built: a test reads it. */
    onModelBuilt: (SecretAreasModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(SecretAreasModel.SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            SecretAreas(tables, deps, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(SecretAreasTags.LIST))
        }
    }
}

/**
 * The list. The search text and the open "Sort & filter" sheet are the screen's saved state (A13). The model is this
 * visit's, built on a scope keyed as it is ([rememberKeyedScope], A14, A18): a farm switch builds a new model on a new
 * scope (a co-op player switch does not: the areas are the host's, and the player is asked at write time). Each time the screen comes into view it re-reads its saved choices
 * ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload], iOS `viewWillAppear`); the opened areas
 * are a flow, so a write made anywhere shows with nothing to re-read. The opener is set in a [DisposableEffect] and
 * cleared, by identity, when the screen leaves (A22). A box writes on the screen's own scope through [launchEdit] (A13),
 * the model looking the player up at write time (A20). `StardewListScreen` holds the scroll across Back itself; the list
 * is called once, whatever has loaded, so its saved scroll keeps one place from the header-only first frame to the rows.
 */
@Composable
private fun SecretAreas(
    tables: CaveGuideTables?,
    deps: ExploreDependencies,
    onModelBuilt: (SecretAreasModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val farmId by remember(deps.farmStore) { deps.farmStore.currentFarmId() }.collectAsState(initial = null)
    val id = farmId
    val player = rememberChecklistPlayer()
    val editScope = rememberCoroutineScope()
    val model: SecretAreasModel? = if (tables != null && id != null) {
        val modelScope = rememberKeyedScope(tables, id, player, deps.farmStore, deps.listDisplayOptions)
        val openers = remember(id) { SecretAreasOpeners() }
        val built = remember(tables, id, player, deps.farmStore, deps.listDisplayOptions) {
            SecretAreasModel(
                tables = tables,
                store = deps.farmStore,
                farmId = id,
                displayOptions = deps.listDisplayOptions,
                scope = modelScope,
                player = player,
                openItem = { itemId -> openers.openItem?.invoke(itemId) },
            ).also { model ->
                model.search.value = search
                onModelBuilt(model)
            }
        }
        LaunchedEffect(built, search) { built.search.value = search }
        LifecycleResumeEffect(built) {
            built.menu.reload()
            onPauseOrDispose { }
        }
        val currentDeps by rememberUpdatedState(deps)
        DisposableEffect(built) {
            val openItem: (String) -> Unit = { itemId -> currentDeps.openItem(itemId) }
            openers.openItem = openItem
            onDispose { if (openers.openItem === openItem) openers.openItem = null }
        }
        built
    } else {
        null
    }
    val state: SecretAreasState? = if (model != null) model.state.collectAsState().value else null
    // LANES rule 6: the header alone until the farm's rows are read (no empty-state row either).
    val loaded = model != null && state != null && state.isLoaded
    val changedCount = if (model != null) {
        val options by model.menu.options.collectAsState()
        remember(model, options) { model.menu.layout().changedCount }
    } else {
        0
    }
    StardewListScreen(
        placeholder = SecretAreasModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = changedCount,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
        emptyState = if (loaded) state?.emptyState else null,
        onEmptyState = { empty ->
            model?.resolve(empty)
            // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
            if (model != null) search = model.search.value
        },
    ) {
        if (loaded && model != null && state != null) {
            secretAreaRows(
                state = state,
                // A check-off (LANES rule 17: iOS counts the box through its check-off wrapper; a test
                // asserts the completion flag written); no go-back (iOS reloads in place).
                onToggle = { areaId -> editScope.launchEdit { model.toggle(areaId) } },
                perform = model::perform,
            )
        }
    }
    if (sheetOpen && model != null) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/** The rows under the header (iOS `SecretAreasRows`; the empty-state row is the list's own). */
private fun LazyListScope.secretAreaRows(
    state: SecretAreasState,
    onToggle: (id: String) -> Unit,
    perform: (CaveAreaAction) -> Unit,
) {
    stardewColumnItems(state.rows, "secretAreas", key = { "caveGuide.secretArea.row.${it.id}" }) { row, inLastLine ->
        val bottom = if (inLastLine) StardewSpace.m else 0.dp
        Box(Modifier.stardewRowInset().padding(bottom = bottom)) {
            SecretAreaRowView(row = row, toggle = { onToggle(row.id) }, perform = perform)
        }
    }
}

/**
 * One cave (iOS `SecretAreaRowView`): the box, the name, how it opens, and a chip per item it needs. One TalkBack stop
 * (R2): its click checks the box, its state is "Done" / "Not done" (spoken only, never drawn), and each chip is an "Open
 * <item>" custom action.
 */
@Composable
internal fun SecretAreaRowView(
    row: SecretAreaRow,
    toggle: () -> Unit,
    perform: (CaveAreaAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tag = SecretAreasTags.row(row.id)
    CaveAreaRow(
        title = row.name,
        lines = listOf(row.unlockText),
        label = row.accessibilityLabel,
        actions = row.actions,
        perform = perform,
        modifier = modifier.testTag(tag),
        isChecked = row.isOpened,
        stateText = row.stateText,
        onToggle = toggle,
        boxTag = CaveAreaTags.box(tag),
    ) {
        CaveAreaItemChips(
            items = row.unlockItems.map { CaveAreaItemChip(it.itemId, it.name, it.name) },
            perform = perform,
            tagFor = { index -> CaveAreaTags.itemChip(tag, index) },
        )
    }
}
