package com.pickledgames.stardewvalleyguide.ui.machines

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.machines.ArtisanText
import com.pickledgames.stardewvalleyguide.machines.MachineListModel
import com.pickledgames.stardewvalleyguide.machines.MachineListRow
import com.pickledgames.stardewvalleyguide.machines.MachineListState
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName

/**
 * The Machine list (ASV-463), iOS `MachineListHostingController` / `MachineListView` / `MachineListRows`
 * (`Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanFeature.swift`, `ArtisanViews.swift` at `034ccf35`) over
 * ASV-461's [MachineListModel]: the bar "Machine list" with the farm line, `Patterns/List`'s [StardewListScreen]
 * ("Search machines", "Sort & filter": Sort and Completed in the sheet, no pills), then one row per machine (its sprite,
 * name, "<source> · N recipes", the "Owned" box) or the empty-state row.
 *
 * - The rows are the model's ([MachineListState.rows]) as they are: its search (a name or anything the machine makes),
 *   its sort (Swift's `<`) and its hide-completed. Not `StardewTrackerList`, which would apply `TrackerListRules` again.
 * - The box is a check-off ([MachineListModel.toggleOwned]) run as an edit a quick Back press cannot cancel
 *   ([launchEdit]); a row opens its page `machine/{id}` on [tab].
 * - The model is the Machines group's ([rememberMachinesSource], A14), so Back from a page keeps the search, the
 *   options and the scroll. Each time the screen comes into view it re-reads its saved options
 *   ([ListDisplayOptionsMenu.reload], iOS `viewWillAppear`), as the list can be live on two tabs.
 * - While the tables load only the bar and the list's header draw (LANES rule 6); so too on a list entry opened again,
 *   until the shared model's state carries this entry's (empty) search, so the new entry never draws an earlier
 *   visit's results. The field reaches the model only when it changes, so a popped list fading out never writes its
 *   old search over the new entry's.
 *
 * No Report button (LANES rule 7); no co-op item (ASV-481): `machines` is shared.
 */
@Composable
fun MachineListScreen(deps: FarmDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val holder = rememberMachinesSource(deps, tab)
    val source by holder.source.collectAsState()
    val loaded = source
    val model = loaded?.list
    if (model != null) {
        LifecycleResumeEffect(model) {
            model.menu.reload()
            onPauseOrDispose { }
        }
    }
    val state = model?.state?.collectAsState()?.value
    val scope = rememberCoroutineScope()
    MachineList(
        state = state,
        menu = model?.menu,
        farmName = rememberShellFarmName(),
        graph = loaded?.graph,
        onSearch = { text -> model?.search?.value = text },
        onResolve = { empty -> model?.resolve(empty) },
        onToggle = { row -> if (model != null) scope.launchEdit { model.toggleOwned(row.id) } },
        onOpen = { row -> deps.push(MachinesRoutes.machine(tab, row.id)) },
        modifier = modifier,
    )
}

/**
 * The list under the bar: [state] null while it loads (the header alone), [menu] null until the model is built. The
 * search text is held here (saved) and handed to the model through [onSearch]; the empty row's "clear the search"
 * clears it here, its "show completed" goes to the model ([onResolve]).
 */
@Composable
internal fun MachineList(
    state: MachineListState?,
    menu: ListDisplayOptionsMenu?,
    farmName: String?,
    graph: ItemGraph?,
    onSearch: (String) -> Unit,
    onResolve: (ListEmptyState) -> Unit,
    onToggle: (MachineListRow) -> Unit,
    onOpen: (MachineListRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    // The field goes to the model only when it changes (or the model arrives, [menu] being the model's): a popped list
    // still composed through the NavHost crossfade never writes its own text again over the new entry's.
    val currentOnSearch by rememberUpdatedState(onSearch)
    LaunchedEffect(menu, search) { currentOnSearch(search) }
    // The model is the group's, so a list entry opened again can find it still holding an earlier entry's search: until
    // the model's state carries this screen's field once, only the header draws, so this entry never draws another
    // visit's results.
    var caughtUp by remember { mutableStateOf(false) }
    val shown = state?.takeIf { caughtUp || it.search == search }
    if (shown != null && !caughtUp) SideEffect { caughtUp = true }
    val layout = menu?.let { rememberLayout(it) }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(ArtisanText.LIST_SCREEN_NAME, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            StardewListScreen(
                placeholder = ArtisanText.PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout?.changedCount ?: 0,
                onOpenSheet = { if (menu != null) sheetOpen = true },
                emptyState = shown?.emptyState,
                onEmptyState = { empty ->
                    if (empty == ListEmptyState.NoMatches) search = "" else onResolve(empty)
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                if (shown == null) return@StardewListScreen
                stardewColumnItems(shown.rows, "artisan.machines", key = { "artisan.machines.${it.id}" }) { row, _ ->
                    StardewRow(
                        title = row.name,
                        subtitle = row.subtitle,
                        sprite = ItemSprite.of(graph, row.id, row.name),
                        showsSprite = true,
                        isChecked = row.isOwned,
                        onToggle = { onToggle(row) },
                        onOpen = { onOpen(row) },
                        modifier = Modifier.testTag(MachineListMetric.rowTag(row.id)).stardewRowInset(),
                    )
                }
            }
        }
    }
    if (sheetOpen && menu != null) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/** [menu]'s sheet split (no pills), redrawn on a saved choice. */
@Composable
private fun rememberLayout(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Layout {
    val options by menu.options.collectAsState()
    val revision by menu.revision.collectAsState()
    return remember(menu, options, revision, LocalConfiguration.current) { menu.layout() }
}

/** The list's tags. */
object MachineListMetric {
    /** Every machine row's tag prefix. */
    const val ROW_PREFIX: String = "artisan.machines."

    /** The row of machine [id] (iOS `artisan.machines.<id>`). */
    fun rowTag(id: String): String = "$ROW_PREFIX$id"
}
