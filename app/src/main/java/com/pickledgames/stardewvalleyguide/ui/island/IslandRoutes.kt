package com.pickledgames.stardewvalleyguide.ui.island

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.island.IslandSource
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel
import com.pickledgames.stardewvalleyguide.island.WalnutTrackerModel.Destination
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewCenteredRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewCheckbox
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependencies
import com.pickledgames.stardewvalleyguide.ui.explore.ExploreDependenciesProvider
import com.pickledgames.stardewvalleyguide.ui.shell.ComingSoonScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/*
 * Ginger Island's routes (ASV-500; iOS the Explore hub's "Ginger Island" row, `makeGingerIslandScreen`,
 * `AppShellCoordinator.swift:513-540` at `034ccf35`, and `IslandFeatureFactory.make` / `screen(for:)`,
 * `IslandFeature.swift:66-95`). Registered on every tab's graph by `exploreDestinations`, so Perfection's Golden Walnuts
 * row pushes it on the Checklists tab (S7b-ASV-589). ASV-586 puts the walnut tracker ([IslandRootScreen]) on `island`,
 * in one nested graph per tab whose entry holds the group's one [IslandSource] ([rememberIslandSource], A14), with the
 * four screens its header rows push registered in that graph: ASV-587 draws the Parrot unlocks, Field Office and
 * Journal Scraps; the Island Trader stays Coming soon until ASV-588.
 */

/** Ginger Island's routes, built with the tab they are pushed on. */
object IslandRoutes {
    /** The walnut tracker, on [tab]. */
    fun island(tab: ShellTab): String = "${tab.route}/island"

    /** The Parrot unlocks list, on [tab]. */
    fun parrotUnlocks(tab: ShellTab): String = "${island(tab)}/parrotUnlocks"

    /** The Island Trader, on [tab]. */
    fun trader(tab: ShellTab): String = "${island(tab)}/trader"

    /** The Field Office, on [tab]. */
    fun fieldOffice(tab: ShellTab): String = "${island(tab)}/fieldOffice"

    /** The Journal Scraps list, on [tab]. */
    fun journalScraps(tab: ShellTab): String = "${island(tab)}/journalScraps"

    /** Where a header row of the root goes, on [tab] (iOS `IslandFeatureFactory.screen(for:)`). */
    fun route(tab: ShellTab, destination: Destination): String = when (destination) {
        Destination.PARROT_UNLOCKS -> parrotUnlocks(tab)
        Destination.TRADER -> trader(tab)
        Destination.FIELD_OFFICE -> fieldOffice(tab)
        Destination.JOURNAL_SCRAPS -> journalScraps(tab)
    }

    /**
     * The nested graph on [tab] holding the root and the four screens it pushes; its entry holds their one source
     * ([rememberIslandSource]). `islandGroup`, a sibling of `island`, never a child of it.
     */
    internal fun group(tab: ShellTab): String = "${tab.route}/islandGroup"
}

/**
 * `island` and the four screens its header rows push on [tab], in the nested graph [IslandRoutes.group]: the walnut
 * tracker ([IslandRootScreen]), the Parrot unlocks ([ParrotUnlocksScreen]), the Field Office ([FieldOfficeScreen]) and
 * the Journal Scraps ([JournalScrapsScreen]), and, until ASV-588, Coming soon naming the trader's bar title with the
 * farm line. Every screen reads the group's one [IslandSource]; the three checklist pages carry no co-op chrome (iOS
 * `coopScoped` registers only the root, `AppShellCoordinator.swift:520`).
 */
fun NavGraphBuilder.islandDestinations(tab: ShellTab, deps: ExploreDependenciesProvider) {
    navigation(route = IslandRoutes.group(tab), startDestination = IslandRoutes.island(tab)) {
        composable(IslandRoutes.island(tab)) { IslandRootScreen(deps(tab), tab) }
        composable(IslandRoutes.parrotUnlocks(tab)) { ParrotUnlocksScreen(deps(tab), tab) }
        composable(IslandRoutes.fieldOffice(tab)) { FieldOfficeScreen(deps(tab), tab) }
        composable(IslandRoutes.journalScraps(tab)) { JournalScrapsScreen(deps(tab), tab) }
        composable(IslandRoutes.trader(tab)) {
            ComingSoonScreen(feature = WalnutTrackerModel.TRADER_TITLE, farmName = rememberShellFarmName())
        }
    }
}

/**
 * Where the Ginger Island screen group keeps its one [IslandSource] (A14): a [ViewModel] whose [viewModelScope] is the
 * source's scope, so the source's shared progress stops when the holder is cleared.
 *
 * Built once, never per player: the source keys itself on the current farm's id (inside [IslandSource.snapshots]) and,
 * within that farm, follows its viewed player ([ChecklistPlayer.viewedOn], `coop.viewedPlayer(farmId)`, 6a LANES rule
 * 12, A20); its writes ask [ChecklistPlayer.forWrite] at write time. So no `CoopViewer.sourcePerPlayer` here: that
 * would follow the same per-farm flow twice and rebuild a source that already re-keys itself.
 */
internal class IslandSourceHolder(guideData: GuideData, store: FarmStore, player: ChecklistPlayer) : ViewModel() {
    private val failed = MutableStateFlow(false)

    /** True once the island tables failed to load; the group then never gets a source. */
    val loadFailed: StateFlow<Boolean> = failed.asStateFlow()

    /** Null until the island tables and the item graph are read. */
    val source: StateFlow<IslandSource?> =
        flow { emit(IslandSource.load(guideData, store, player, viewModelScope)) }
            .catch { error ->
                // A table that cannot be read must not escape `viewModelScope` and crash the process (ASV-537,
                // BACKLOG 13.4.3): the root draws its failure row instead.
                Log.e(TAG, "Island tables failed to load", error)
                failed.value = true
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    companion object {
        /** The holder's key in its owner's ViewModel store. */
        const val KEY: String = "island/source"

        private const val TAG = "IslandSource"
    }
}

/**
 * The Ginger Island group's one shared [IslandSource] on [tab] (null while it loads), as `rememberQuestsSource`
 * (A14). The holder lives in the back-stack entry of the nested graph [IslandRoutes.group], so the root and the
 * screens it pushes read and write through the same source, Back reuses it, and popping the group clears the holder
 * and cancels the source's scope. A screen outside the group (a test hosting it alone) keeps it in its own entry.
 *
 * The **holder itself** is remembered, once per screen: the group's entry is looked up only on first composition, so a
 * screen still recomposing while it fades out after its group's entry was popped never reads that destroyed entry.
 */
@Composable
internal fun rememberIslandSource(deps: ExploreDependencies, tab: ShellTab): IslandSource? =
    rememberIslandHolder(deps, tab).source.collectAsState().value

/** The group's [IslandSourceHolder] behind [rememberIslandSource], remembered as that says; the root also reads its failure. */
@Composable
internal fun rememberIslandHolder(deps: ExploreDependencies, tab: ShellTab): IslandSourceHolder {
    val local = checkNotNull(LocalViewModelStoreOwner.current) { "A Ginger Island screen needs a ViewModelStoreOwner" }
    val player = rememberChecklistPlayer()
    return remember(deps, tab, local, player) {
        val owner = deps.backStackEntry(IslandRoutes.group(tab)) ?: local
        val factory = viewModelFactory { initializer { IslandSourceHolder(deps.guideData, deps.farmStore, player) } }
        ViewModelProvider.create(owner, factory)[IslandSourceHolder.KEY, IslandSourceHolder::class]
    }
}

/** The three checklist pages' shared test tags. */
object IslandPageTags {
    /** The list under a page's bar (Android only: what a test scrolls). */
    const val LIST: String = "island.page.list"
}

/**
 * A pushed island page's frame (iOS `IslandListHostingController`: the bar title and the farm line, nothing else): the
 * bar [screen] with the farm line and **no co-op chrome** (LANES rule 15; iOS `installCoopChrome` returns early for any
 * screen but the root, `AppShellCoop.swift:141-142`) and no Report button (no iOS `ReportableScreen` in IslandFeature,
 * rule 7). When the island tables failed to load the failure row replaces the list ([IslandRootTags.LOAD_FAILED], as the
 * root draws it), never the list over it.
 */
@Composable
internal fun IslandPage(
    screen: String,
    loadFailed: Boolean,
    modifier: Modifier = Modifier,
    list: @Composable (Modifier) -> Unit,
) {
    val farmName = rememberShellFarmName()
    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(screen, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            if (loadFailed) {
                StardewCenteredRow(
                    IslandRootStrings.LOAD_FAILED,
                    Modifier.padding(horizontal = StardewSpace.s, vertical = StardewSpace.m).testTag(IslandRootTags.LOAD_FAILED),
                )
            } else {
                list(Modifier.weight(1f).fillMaxWidth().testTag(IslandPageTags.LIST))
            }
        }
    }
}

/** A page's list header alone, while the source or the model's first read loads (LANES rule 6). */
@Composable
internal fun IslandLoadingHeader(placeholder: String, search: String, onSearchChange: (String) -> Unit, modifier: Modifier) {
    StardewListScreen(
        placeholder = placeholder,
        search = search,
        onSearchChange = onSearchChange,
        changedCount = 0,
        onOpenSheet = {},
        modifier = modifier,
    ) {}
}

/**
 * One checkable island row on its glass (iOS `ParrotUnlockRowView`, `FieldOfficeSlotRowView`, `JournalScrapRowView`:
 * the same HStack, padding, 44 pt minimum height and background): the box, then [content]. One TalkBack stop (iOS R2):
 * its label is [label], its state "Done" / "Not done", a button (selected once [isDone]); activating it ticks the box
 * ([toggle]); its custom actions are the box's "Mark done" / "Mark not done", then [extraActions]. The drawn box and
 * [content] stay for touch, cleared from TalkBack.
 */
@Composable
internal fun IslandCheckRow(
    tag: String,
    label: String,
    boxLabel: String,
    isDone: Boolean,
    toggle: () -> Unit,
    modifier: Modifier = Modifier,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    extraActions: List<CustomAccessibilityAction> = emptyList(),
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        verticalAlignment = verticalAlignment,
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.xs),
        modifier = modifier
            .testTag(tag)
            .padding(vertical = StardewRowMetric.gap / 2)
            .fillMaxWidth()
            .defaultMinSize(minHeight = IslandMetric.target)
            .background(StardewTheme.colors.surfaceRow)
            .clearAndSetSemantics {
                contentDescription = label
                stateDescription = if (isDone) StardewComponentStrings.DONE else StardewComponentStrings.NOT_DONE
                role = Role.Button
                if (isDone) selected = true
                onClick { toggle(); true }
                customActions = listOf(
                    CustomAccessibilityAction(
                        if (isDone) StardewComponentStrings.MARK_NOT_DONE else StardewComponentStrings.MARK_DONE,
                    ) { toggle(); true },
                ) + extraActions
            }
            .padding(StardewSpace.xs),
    ) {
        StardewCheckbox(label = boxLabel, isChecked = isDone, onToggle = toggle)
        content()
    }
}
