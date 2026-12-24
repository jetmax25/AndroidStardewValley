package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.ParrotUnlockRow
import com.pickledgames.stardewvalleyguide.island.ParrotUnlocksModel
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

/** A parrot unlock row's test tag (iOS `accessibilityIdentifier("island.unlock.<id>")`). */
fun parrotUnlockTag(id: String): String = "island.unlock.$id"

/**
 * The Parrot unlocks page (ASV-587): iOS `makeParrotUnlocks`, `ParrotUnlocksView` and `ParrotUnlockRows`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandFeature.swift:106-130`, `IslandViews.swift:242-335` at
 * `034ccf35`) over ASV-582's [ParrotUnlocksModel] and the group's one [IslandSource] ([rememberIslandSource]).
 *
 * The bar "Parrot unlocks" with the farm line, no co-op chrome and no Report button ([IslandPage]). Then
 * `Patterns/List`: "Search unlocks", "Sort & filter" with no pills, the counter card without the Field Office hint, the
 * shared empty-state row, the pinned "Next" plank and unlock, and the "Unlocks" plank over the rest. A box buys or
 * un-buys an unlock and the page stays open (A12). While the source loads only the header draws (LANES rule 6).
 */
@Composable
fun ParrotUnlocksScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberIslandHolder(deps, tab)
    ParrotUnlocksScreen(holder.source.collectAsState().value, deps, modifier, loadFailed = holder.loadFailed.collectAsState().value)
}

/** The page over [source] (null while it loads): the route's, or a test's over fixture tables. */
@Composable
internal fun ParrotUnlocksScreen(
    source: IslandSource?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    loadFailed: Boolean = false,
    /** Runs each time a model is built: a test counts them (one per visit) and reads the model. */
    onModelBuilt: (ParrotUnlocksModel) -> Unit = {},
) {
    IslandPage(ParrotUnlocksModel.SCREEN_NAME, loadFailed, modifier) { list ->
        ParrotUnlocksList(source, deps, onModelBuilt, list)
    }
}

/**
 * The list. The search text is the page's saved state (A13), pushed into the model; the model is this visit's, on a
 * scope keyed as the root's is ([rememberKeyedScope]); the box writes through [launchEdit] (A13). Each time the page
 * comes into view it re-reads its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload],
 * iOS `viewWillAppear`).
 */
@Composable
private fun ParrotUnlocksList(
    source: IslandSource?,
    deps: ExploreDependencies,
    onModelBuilt: (ParrotUnlocksModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    if (source == null) {
        IslandLoadingHeader(ParrotUnlocksModel.PLACEHOLDER, search, onSearchChange = { search = it }, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(source, deps)
    val model = remember(source, deps) {
        ParrotUnlocksModel(source, deps.listDisplayOptions, modelScope).also {
            it.search.value = search
            onModelBuilt(it)
        }
    }
    LaunchedEffect(model, search) { model.search.value = search }
    LifecycleResumeEffect(model) {
        model.menu.reload()
        onPauseOrDispose { }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) {
        IslandLoadingHeader(ParrotUnlocksModel.PLACEHOLDER, search, onSearchChange = { search = it }, modifier)
        return
    }
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val toggle: (ParrotUnlockRow) -> Unit = { row -> scope.launchEdit { model.toggle(row.id) } }
    StardewListScreen(
        placeholder = ParrotUnlocksModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
    ) {
        // The counter without the Field Office hint: that line is the walnut screen's alone (iOS `IslandCounterCard(counter:)`).
        item(key = "island.unlocks.counter") {
            IslandCounterCard(state.counter, Modifier.stardewRowInset().padding(bottom = StardewSpace.m))
        }
        val empty = state.emptyState
        if (empty != null) {
            item(key = "island.unlocks.empty") {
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
        val next = state.next
        if (next != null) {
            item(key = "island.unlocks.nextPlank") { StardewPlank(StardewPlankForm.Plain(ParrotUnlocksModel.NEXT_TITLE)) }
            item(key = "island.unlocks.next.${next.id}") {
                ParrotUnlockRowView(next, toggle = { toggle(next) }, modifier = Modifier.stardewRowInset().padding(bottom = StardewSpace.m))
            }
        }
        if (state.rows.isNotEmpty()) {
            item(key = "island.unlocks.restPlank") { StardewPlank(StardewPlankForm.Plain(ParrotUnlocksModel.REST_TITLE)) }
            stardewColumnItems(state.rows, "island.unlocks", key = { "island.unlocks.row.${it.id}" }) { row, _ ->
                ParrotUnlockRowView(row, toggle = { toggle(row) }, modifier = Modifier.stardewRowInset())
            }
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/**
 * One parrot unlock (iOS `ParrotUnlockRowView`): the box (bought), the name, then "area · N walnuts · state"
 * ([ParrotUnlockRow.subtitle], which says "Affordable now" only when the farm can afford it). One TalkBack stop (iOS R2)
 * labelled "name, subtitle" ([IslandCheckRow]).
 */
@Composable
fun ParrotUnlockRowView(row: ParrotUnlockRow, toggle: () -> Unit, modifier: Modifier = Modifier) {
    IslandCheckRow(
        tag = parrotUnlockTag(row.id),
        label = "${row.name}, ${row.subtitle}",
        boxLabel = row.name,
        isDone = row.isBought,
        toggle = toggle,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs), modifier = Modifier.weight(1f)) {
            Text(row.name, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            Text(
                row.subtitle,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary),
            )
        }
    }
}
