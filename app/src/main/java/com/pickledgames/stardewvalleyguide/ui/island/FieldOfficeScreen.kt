package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.island.FieldOfficeModel
import com.pickledgames.stardewvalleyguide.island.FieldOfficeSlotRow
import com.pickledgames.stardewvalleyguide.island.FieldOfficeState
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.ui.design.StardewCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** The Field Office rewards card's test tag (iOS `accessibilityIdentifier("island.fieldOffice.rewards")`). */
const val FIELD_OFFICE_REWARDS_TAG: String = "island.fieldOffice.rewards"

/** A Field Office slot row's test tag (iOS `accessibilityIdentifier("island.fieldOffice.<slotId>")`). */
fun fieldOfficeSlotTag(id: String): String = "island.fieldOffice.$id"

/**
 * The Field Office page (ASV-587): iOS `makeFieldOffice`, `FieldOfficeView` and `FieldOfficeRows`
 * (`IslandFeature.swift:106-130`, `IslandChecklistViews.swift:1-124` at `034ccf35`) over ASV-583's [FieldOfficeModel]
 * and the group's one [IslandSource].
 *
 * The bar "Field Office" with the farm line, no co-op chrome and no Report button ([IslandPage]). Then `Patterns/List`:
 * "Search fossils", "Sort & filter" with no pills, the rewards card (the total, then a line per collection), the shared
 * empty-state row, and a plank per collection with its "X of Y donated" progress over its slots. A slot's box donates
 * it (the host's row, whoever is viewed) and its chip opens the item ([ExploreDependencies.openItem]); the page stays
 * open (A12). While the source loads only the header draws (LANES rule 6).
 */
@Composable
fun FieldOfficeScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberIslandHolder(deps, tab)
    FieldOfficeScreen(holder.source.collectAsState().value, deps, modifier, loadFailed = holder.loadFailed.collectAsState().value)
}

/** The page over [source] (null while it loads): the route's, or a test's over fixture tables. */
@Composable
internal fun FieldOfficeScreen(
    source: IslandSource?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    loadFailed: Boolean = false,
    /** Runs each time a model is built: a test counts them (one per visit) and reads the model. */
    onModelBuilt: (FieldOfficeModel) -> Unit = {},
) {
    IslandPage(FieldOfficeModel.SCREEN_NAME, loadFailed, modifier) { list ->
        FieldOfficeList(source, deps, onModelBuilt, list)
    }
}

/**
 * The list, built as the Parrot unlocks' is ([ParrotUnlocksScreen]); a slot's chip opener is set in a
 * [DisposableEffect] and dropped, by identity, when the page leaves (A22).
 */
@Composable
private fun FieldOfficeList(
    source: IslandSource?,
    deps: ExploreDependencies,
    onModelBuilt: (FieldOfficeModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    if (source == null) {
        IslandLoadingHeader(FieldOfficeModel.PLACEHOLDER, search, onSearchChange = { search = it }, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(source, deps)
    val model = remember(source, deps) {
        FieldOfficeModel(source, deps.listDisplayOptions, modelScope).also {
            it.search.value = search
            onModelBuilt(it)
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    LifecycleResumeEffect(model) {
        model.menu.reload()
        onPauseOrDispose { }
    }
    val currentDeps by rememberUpdatedState(deps)
    DisposableEffect(model) {
        val openItem: (String) -> Unit = { id -> currentDeps.openItem(id) }
        model.openItem = openItem
        onDispose { if (model.openItem === openItem) model.openItem = null }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) {
        IslandLoadingHeader(FieldOfficeModel.PLACEHOLDER, search, onSearchChange = { search = it }, modifier)
        return
    }
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    StardewListScreen(
        placeholder = FieldOfficeModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
    ) {
        item(key = "island.fieldOffice.rewards") {
            FieldOfficeRewards(state, Modifier.stardewRowInset().padding(bottom = StardewSpace.m))
        }
        val empty = state.emptyState
        if (empty != null) {
            item(key = "island.fieldOffice.empty") {
                StardewListEmptyState(
                    empty,
                    onClick = {
                        model.resolve(empty)
                        // The no-matches way out clears the model's search: the saved field follows (iOS binds one).
                        search = model.search.value
                    },
                    modifier = Modifier.stardewRowInset(),
                )
            }
        }
        state.sections.forEach { section ->
            item(key = "island.fieldOffice.plank.${section.id}") {
                StardewPlank(StardewPlankForm.Progress(section.title, icon = null, numerator = section.donated, denominator = section.total))
            }
            stardewColumnItems(section.rows, "island.fieldOffice.${section.id}", key = { "island.fieldOffice.row.${it.id}" }) { row, _ ->
                FieldOfficeSlotRowView(
                    row,
                    toggle = { scope.launchEdit { model.toggle(row.id) } },
                    open = { model.open(row.itemId) },
                    modifier = Modifier.stardewRowInset(),
                )
            }
            // iOS: `space.m` under each collection's slots.
            item(key = "island.fieldOffice.gap.${section.id}") { Spacer(Modifier.height(StardewSpace.m)) }
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/** The rewards card (iOS `FieldOfficeRows`' `StardewCard`): the total in the row-title role, then a line per collection. */
@Composable
private fun FieldOfficeRewards(state: FieldOfficeState, modifier: Modifier) {
    StardewCard(modifier.testTag(FIELD_OFFICE_REWARDS_TAG)) {
        Text(state.rewardTotal, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
        state.rewardLines.forEach { line ->
            Spacer(Modifier.height(StardewSpace.xs))
            Text(line, style = StardewTheme.textStyle(StardewTextRole.Body))
        }
    }
}

/**
 * One slot (iOS `FieldOfficeSlotRowView`): the box (donated), the item's chip and its quantity. One TalkBack stop (iOS
 * R2) labelled [FieldOfficeSlotRow.accessibilityLabel]; activating it ticks the box; "Open <item>" is a named custom
 * action after the box's. The drawn chip stays for touch, cleared from TalkBack ([IslandCheckRow]).
 */
@Composable
fun FieldOfficeSlotRowView(row: FieldOfficeSlotRow, toggle: () -> Unit, open: () -> Unit, modifier: Modifier = Modifier) {
    IslandCheckRow(
        tag = fieldOfficeSlotTag(row.id),
        label = row.accessibilityLabel,
        boxLabel = row.name,
        isDone = row.isDonated,
        toggle = toggle,
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        extraActions = listOf(CustomAccessibilityAction(row.actionName) { open(); true }),
    ) {
        FieldOfficeSlotControls(row, open)
        Spacer(Modifier.weight(1f))
    }
}

/**
 * A slot's drawn parts besides the box (iOS `FieldOfficeSlotControls`): the item's chip and, only above one, its
 * "×N". Its own composable so a test can host it apart from the row, whose one stop clears them.
 */
@Composable
fun FieldOfficeSlotControls(row: FieldOfficeSlotRow, open: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        IslandChip(row.name, onClick = open)
        row.quantityText?.let { quantity -> Text(quantity, style = StardewTheme.textStyle(StardewTextRole.RowTitle)) }
    }
}
