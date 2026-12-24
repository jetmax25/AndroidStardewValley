package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.pickledgames.stardewvalleyguide.island.JournalScrapRow
import com.pickledgames.stardewvalleyguide.island.JournalScrapsModel
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab

/** A journal scrap row's test tag (iOS `accessibilityIdentifier("island.scrap.<id>")`). */
fun journalScrapTag(id: String): String = "island.scrap.$id"

/**
 * The Journal Scraps page (ASV-587): iOS `makeJournalScraps`, `JournalScrapsView` and `JournalScrapRows`
 * (`IslandFeature.swift:106-130`, `IslandChecklistViews.swift:126-205` at `034ccf35`) over ASV-582's
 * [JournalScrapsModel] and the group's one [IslandSource].
 *
 * The bar "Journal Scraps" with the farm line, no co-op chrome and no Report button ([IslandPage]). Then
 * `Patterns/List`: "Search scraps", "Sort & filter" with no pills, the shared empty-state row and the numbered scraps.
 * A box finds or un-finds a scrap **for the player viewed when it is tapped** (A20; the page has no switcher of its
 * own: the player chosen on the root) and the page stays open (A12). While the source loads only the header draws
 * (LANES rule 6).
 */
@Composable
fun JournalScrapsScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberIslandHolder(deps, tab)
    JournalScrapsScreen(holder.source.collectAsState().value, deps, modifier, loadFailed = holder.loadFailed.collectAsState().value)
}

/** The page over [source] (null while it loads): the route's, or a test's over fixture tables. */
@Composable
internal fun JournalScrapsScreen(
    source: IslandSource?,
    deps: ExploreDependencies,
    modifier: Modifier = Modifier,
    loadFailed: Boolean = false,
    /** Runs each time a model is built: a test counts them (one per visit) and reads the model. */
    onModelBuilt: (JournalScrapsModel) -> Unit = {},
) {
    IslandPage(JournalScrapsModel.SCREEN_NAME, loadFailed, modifier) { list ->
        JournalScrapsList(source, deps, onModelBuilt, list)
    }
}

/** The list, built as the Parrot unlocks' is ([ParrotUnlocksScreen]). */
@Composable
private fun JournalScrapsList(
    source: IslandSource?,
    deps: ExploreDependencies,
    onModelBuilt: (JournalScrapsModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    if (source == null) {
        IslandLoadingHeader(JournalScrapsModel.PLACEHOLDER, search, onSearchChange = { search = it }, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(source, deps)
    val model = remember(source, deps) {
        JournalScrapsModel(source, deps.listDisplayOptions, modelScope).also {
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
        IslandLoadingHeader(JournalScrapsModel.PLACEHOLDER, search, onSearchChange = { search = it }, modifier)
        return
    }
    val options by model.menu.options.collectAsState()
    val layout = remember(model, options) { model.menu.layout() }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    StardewListScreen(
        placeholder = JournalScrapsModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        modifier = modifier,
    ) {
        val empty = state.emptyState
        if (empty != null) {
            item(key = "island.scraps.empty") {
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
        stardewColumnItems(state.rows, "island.scraps", key = { "island.scraps.row.${it.id}" }) { row, _ ->
            JournalScrapRowView(row, toggle = { scope.launchEdit { model.toggle(row.id) } }, modifier = Modifier.stardewRowInset())
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false })
}

/**
 * One scrap (iOS `JournalScrapRowView`): the box (found), "Journal Scrap 10" and its clue. One TalkBack stop (iOS R2)
 * labelled "Journal Scrap 10, <clue>" ([IslandCheckRow]).
 */
@Composable
fun JournalScrapRowView(row: JournalScrapRow, toggle: () -> Unit, modifier: Modifier = Modifier) {
    IslandCheckRow(
        tag = journalScrapTag(row.id),
        label = "${row.title}, ${row.location}",
        boxLabel = row.title,
        isDone = row.isFound,
        toggle = toggle,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StardewSpace.xxs), modifier = Modifier.weight(1f)) {
            Text(row.title, style = StardewTheme.textStyle(StardewTextRole.RowTitle))
            Text(
                row.location,
                style = StardewTheme.textStyle(StardewTextRole.Body).copy(color = StardewTheme.colors.textSecondary),
            )
        }
    }
}
