package com.pickledgames.stardewvalleyguide.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel.Destination
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerState
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.rememberKeyedScope
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/** The Ginger Island root's test tags (iOS accessibility identifiers). */
object IslandRootTags {
    /** The header row to Parrot unlocks (iOS `IslandText.browseIdentifier(.parrotUnlocks)`). */
    const val PARROT_UNLOCKS: String = "island.parrotUnlocks"

    /** The header row to the Island Trader. */
    const val TRADER: String = "island.trader"

    /** The header row to the Field Office. */
    const val FIELD_OFFICE: String = "island.fieldOffice"

    /** The header row to Journal Scraps. */
    const val JOURNAL_SCRAPS: String = "island.journalScraps"

    /** The locked banner (iOS `island.lockedBanner`). */
    const val LOCKED_BANNER: String = "island.lockedBanner"

    /** The failure row under the bar when the island tables failed to load. */
    const val LOAD_FAILED: String = "island.loadFailed"

    /** The list under the bar (Android only: what a test scrolls). */
    const val LIST: String = "island.list"

    /** A header row's tag (iOS `IslandText.browseIdentifier`). */
    fun browse(destination: Destination): String = when (destination) {
        Destination.PARROT_UNLOCKS -> PARROT_UNLOCKS
        Destination.TRADER -> TRADER
        Destination.FIELD_OFFICE -> FIELD_OFFICE
        Destination.JOURNAL_SCRAPS -> JOURNAL_SCRAPS
    }
}

/** The words the root says beyond its model's. */
object IslandRootStrings {
    /** The row drawn under the bar when the island tables failed to load (Android only; ASV-537, 13.4.3). */
    val LOAD_FAILED: String get() = tr("Ginger Island could not be loaded.")
}

/**
 * The Ginger Island root (ASV-586): iOS `IslandFeatureFactory.make`, `IslandListHostingController`, `WalnutTrackerView`
 * and `WalnutRows` (`Packages/IslandFeature/Sources/IslandFeature/IslandFeature.swift:66-95, 136-169`,
 * `IslandViews.swift:18-86` at `034ccf35`) over ASV-581's [WalnutTrackerModel] and the group's one [IslandSource]
 * ([rememberIslandSource]).
 *
 * The bar "Ginger Island" with the farm line and the co-op switcher (`journalScraps` is per player; iOS
 * `coopScoped(.gingerIsland, …)`), no Report button (no iOS `ReportableScreen` in IslandFeature). Then `Patterns/List`:
 * "Search walnuts", the "Group by" pills, "Sort & filter" over the rest of the model's menu; the locked banner while the
 * farm's Ginger Island flag is off, the counter card with the Field Office hint, the four header rows (each pushes its
 * screen on [tab]), the shared empty-state row, and a plank per section of walnut rows. While the source loads only the
 * header draws (LANES rule 6). A chip opens its item on [tab] ([ExploreDependencies.openItem]).
 */
@Composable
fun IslandRootScreen(deps: ExploreDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberIslandHolder(deps, tab)
    IslandRootScreen(holder.source.collectAsState().value, deps, tab, modifier, loadFailed = holder.loadFailed.collectAsState().value)
}

/** The root over [source] (null while it loads): the route's, or a test's over fixture tables. */
@Composable
internal fun IslandRootScreen(
    source: IslandSource?,
    deps: ExploreDependencies,
    tab: ShellTab,
    modifier: Modifier = Modifier,
    loadFailed: Boolean = false,
    /** Runs each time a model is built: a test counts them (one per visit) and reads the model. */
    onModelBuilt: (WalnutTrackerModel) -> Unit = {},
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(
                WalnutTrackerModel.SCREEN_NAME,
                Modifier.padding(vertical = StardewSpace.s),
                farm = farmName,
                coop = rememberCoopChrome(CoopScreen.GINGER_ISLAND),
            )
            if (loadFailed) {
                StardewCenteredRow(
                    IslandRootStrings.LOAD_FAILED,
                    Modifier.padding(horizontal = StardewSpace.s, vertical = StardewSpace.m).testTag(IslandRootTags.LOAD_FAILED),
                )
            } else {
                // Never the header's search field and inert "Sort & filter" under the failure row (as the other roots).
                WalnutTracker(source, deps, tab, onModelBuilt, Modifier.weight(1f).fillMaxWidth().testTag(IslandRootTags.LIST))
            }
        }
    }
}

/**
 * The list. The search text is the screen's saved state (A13), pushed into the model. The model is this visit's, built
 * on a scope keyed as it is ([rememberKeyedScope]: the source and the dependencies, never the farm id: that is null
 * until Room answers and would build the model twice per visit; the source follows the farm itself); writes run on the screen's own scope through [launchEdit] (A13). Each time the root comes into
 * view it re-reads its saved choices ([com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu.reload],
 * iOS `viewWillAppear`); the store is a flow, so a write made on a pushed screen shows on Back by construction. The
 * openers are set in a [DisposableEffect] and dropped, by identity, when the screen leaves (A22).
 */
@Composable
private fun WalnutTracker(
    source: IslandSource?,
    deps: ExploreDependencies,
    tab: ShellTab,
    onModelBuilt: (WalnutTrackerModel) -> Unit,
    modifier: Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    if (source == null) {
        LoadingHeader(search, onSearchChange = { search = it }, modifier)
        return
    }
    val scope = rememberCoroutineScope()
    val modelScope = rememberKeyedScope(source, deps)
    val model = remember(source, deps) {
        WalnutTrackerModel(source, deps.listDisplayOptions, modelScope).also {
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
    DisposableEffect(model, tab) {
        val openItem: (String) -> Unit = { id -> currentDeps.openItem(id) }
        val onOpen: (Destination) -> Unit = { destination -> currentDeps.push(IslandRoutes.route(tab, destination)) }
        model.openItem = openItem
        model.onOpen = onOpen
        onDispose {
            if (model.openItem === openItem) model.openItem = null
            if (model.onOpen === onOpen) model.onOpen = null
        }
    }
    val state by model.state.collectAsState()
    if (!state.isLoaded) {
        LoadingHeader(search, onSearchChange = { search = it }, modifier)
        return
    }
    val options by model.menu.options.collectAsState()
    val revision by model.menu.revision.collectAsState()
    val layout = remember(model, options, revision) { model.menu.layout(PILLS) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    StardewListScreen(
        placeholder = WalnutTrackerModel.PLACEHOLDER,
        search = search,
        onSearchChange = { search = it },
        changedCount = layout.changedCount,
        onOpenSheet = { sheetOpen = true },
        pills = layout.pillSections(),
        onSelectPill = { section, choice -> layout.select(section, choice) },
        modifier = modifier,
    ) {
        item(key = "island.header") { WalnutHeader(model, state) }
        val empty = state.emptyState
        if (empty != null) {
            item(key = "island.empty") {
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
            item(key = "island.plank.${section.id}") { StardewPlank(StardewPlankForm.Plain(section.title)) }
            stardewColumnItems(section.rows, "island.${section.id}", key = { "island.row.${it.id}" }) { row, _ ->
                WalnutRowView(
                    row,
                    toggle = { scope.launchEdit { model.toggle(row.id) } },
                    perform = { model.perform(it, row.id) },
                    modifier = Modifier.stardewRowInset(),
                )
            }
            // iOS: `space.m` under each section's rows.
            item(key = "island.gap.${section.id}") { Spacer(Modifier.height(StardewSpace.m)) }
        }
    }
    if (sheetOpen) StardewFilterSheet(model.menu, onDismiss = { sheetOpen = false }, pills = PILLS)
}

/** The banner, the counter card and the four header rows, `space.s` apart, `space.m` above the planks (iOS). */
@Composable
private fun WalnutHeader(model: WalnutTrackerModel, state: WalnutTrackerState) {
    Column(
        verticalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier.stardewRowInset().padding(bottom = StardewSpace.m),
    ) {
        state.lockedBanner?.let { banner ->
            StardewCenteredRow(banner, Modifier.testTag(IslandRootTags.LOCKED_BANNER))
        }
        IslandCounterCard(state.counter, hint = state.fieldOfficeHint)
        WalnutTrackerModel.browseRows.forEach { row ->
            StardewRow(
                title = row.title,
                subtitle = state.browseSubtitles[row.destination],
                onOpen = { model.open(row.destination) },
                modifier = Modifier.testTag(IslandRootTags.browse(row.destination)),
            )
        }
    }
}

/** The list's header alone, while the source or the model's first read loads (LANES rule 6). */
@Composable
private fun LoadingHeader(search: String, onSearchChange: (String) -> Unit, modifier: Modifier) {
    StardewListScreen(
        placeholder = WalnutTrackerModel.PLACEHOLDER,
        search = search,
        onSearchChange = onSearchChange,
        changedCount = 0,
        onOpenSheet = {},
        modifier = modifier,
    ) {}
}

/** "Group by" is the inline pills (iOS `pills: [WalnutTrackerViewModel.groupSectionTitle]`). */
private val PILLS: List<String> = listOf(WalnutTrackerModel.GROUP_SECTION_KEY)
