package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumEntry
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumSnapshot
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.design.CoopChrome
import com.pickledgames.stardewvalleyguide.ui.design.ItemSprite
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlank
import com.pickledgames.stardewvalleyguide.ui.design.StardewRow
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewColumnItems
import com.pickledgames.stardewvalleyguide.ui.design.stardewRowInset
import com.pickledgames.stardewvalleyguide.ui.shell.CoopScreen
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.rememberCoopChrome
import com.pickledgames.stardewvalleyguide.ui.shell.rememberShellFarmName
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The Museum list (ASV-215), iOS `MuseumListViewController` (`Packages/MuseumFeature/Sources/MuseumFeature/
 * MuseumListViewController.swift:1-228` at `034ccf35`) over ASV-205's [MuseumModel]: the bar "Museum" with the farm
 * line, `Patterns/List`'s header ("Search donations", "Sort & filter", the pill rows Missing | All then Kind), then per
 * shown kind a progress plank (its icon and `donated / total`) over its rows (box, sprite, name, no price).
 *
 * The box donates in place ([MuseumModel.toggle] on the current farm). The row opens the item screen
 * ([ChecklistsDependencies.openItem], whose "Museum details" button leads to the museum detail) when the name has an
 * item, else the museum detail `museum/{rowId}` on [tab] (every lost book).
 *
 * With no farm yet the list shows its header and no rows: there is nowhere to store a donation.
 */
@Composable
fun MuseumScreen(deps: ChecklistsDependencies, tab: ShellTab, modifier: Modifier = Modifier) {
    val model = remember(deps.farmStore, deps.guideData) { MuseumModel(deps.farmStore, deps.guideData) }
    // The farm the donations are read from; the bar's farm line is the shell's (BACKLOG 10.1.8, ASV-412).
    val farm by produceState<FarmState?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { value = FarmState(it) }
    }
    val current = farm?.farm
    // The rows and the graph their sprites come from arrive together, so a row never redraws its art. Keyed on the
    // farm's id: a day or season change on the same farm keeps the list (the rows read only the id).
    val loaded by produceState<Loaded?>(null, model, current?.id) {
        value = null
        if (current != null) {
            val graph = deps.guideData.itemGraph()
            model.snapshot(current).collect { snapshot -> value = Loaded(snapshot, graph) }
        }
    }
    val scope = rememberCoroutineScope()
    MuseumList(
        snapshot = loaded?.snapshot,
        store = deps.listDisplayOptions,
        farmName = rememberShellFarmName(),
        sprite = { entry -> MuseumListMetric.sprite(entry, loaded?.graph) },
        // An edit leaving the page cannot cancel ([launchEdit]).
        onToggle = { entry -> current?.let { farm -> scope.launchEdit { model.toggle(farm, entry.id) } } },
        onOpen = { entry ->
            val itemId = entry.itemId
            if (itemId != null) deps.openItem(itemId) else deps.push(MuseumRoutes.museum(tab, entry.id))
        },
        modifier = modifier,
        // The Shared badge on a co-op farm: a donation is the farm's (ASV-412).
        coop = rememberCoopChrome(CoopScreen.MUSEUM),
    )
}

/** One emission of the current farm: [farm] null when there is none. */
private class FarmState(val farm: StoredFarm?)

/** One read of the farm's donations, with the item graph the rows' sprites are looked up in. */
private class Loaded(val snapshot: MuseumSnapshot, val graph: ItemGraph)

/**
 * The list over [snapshot] (null while it loads, or with no farm: the header without rows), under the bar title
 * "Museum" with [farmName] under it (null draws no farm line). Split from [MuseumScreen] so the list's rules can be
 * driven without a shell.
 *
 * The Kind choice is held here ([MuseumModel.menu]'s `kind`) and never written to the options store: its raw value is
 * kept in the screen's saved state, so it lasts while this Museum screen stays on the back stack (Back from a detail, a
 * tab switch, recreation), and a list opened fresh from the hub starts at "All", as iOS's view model holds it. It is
 * collected with the menu's saved options, so a Kind pill redraws the pills and the sections.
 */
@Composable
internal fun MuseumList(
    snapshot: MuseumSnapshot?,
    store: ListDisplayOptionsStore,
    farmName: String?,
    sprite: (MuseumEntry) -> String?,
    onToggle: (MuseumEntry) -> Unit,
    onOpen: (MuseumEntry) -> Unit,
    modifier: Modifier = Modifier,
    coop: CoopChrome? = null,
) {
    var kindRaw by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = remember { MutableStateFlow(kindRaw?.let(MuseumCategory::fromRaw)) }
    // A new screen (back from a detail, another tab) reads the store again, so it shows what another copy saved.
    val menu = remember(store, kind) { MuseumModel.menu(store, kind) }
    val options by menu.options.collectAsState()
    val shownKind by kind.collectAsState()
    SideEffect { kindRaw = shownKind?.raw }
    val layout = remember(options, shownKind) { menu.layout(MuseumModel.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val listSearch = StardewListSearch(search)
    val sections = remember(snapshot, options, shownKind, listSearch) {
        snapshot?.sections(options, shownKind, listSearch)
    }
    // iOS `showsNoResults`: the search left no row in any shown kind; one no-matches row, no plank.
    val noResults = sections != null && sections.isEmpty() && listSearch.isActive

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(MuseumStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName, coop = coop)
            StardewListScreen(
                placeholder = MuseumStrings.SEARCH_PLACEHOLDER,
                search = search,
                onSearchChange = { search = it },
                changedCount = layout.changedCount,
                onOpenSheet = { sheetOpen = true },
                pills = layout.pillSections(),
                onSelectPill = { section, choice -> layout.select(section, choice) },
                emptyState = if (noResults) ListEmptyState.NoMatches else null,
                onEmptyState = { search = "" },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                sections.orEmpty().forEach { section ->
                    stickyHeader(key = "museum.plank.${section.category.raw}") { StardewPlank(section.plank) }
                    val empty = section.emptyState
                    if (empty != null) {
                        item(key = "museum.empty.${section.category.raw}") {
                            // iOS `didSelectRowAt` on a section's message: show completed again; opens nothing.
                            StardewListEmptyState(empty, onClick = { menu.update { it.copy(showCompleted = true) } })
                        }
                    } else {
                        stardewColumnItems(section.rows, "museum.${section.category.raw}", key = { "museum.row.${it.id}" }) { entry, _ ->
                            StardewRow(
                                title = entry.name,
                                sprite = sprite(entry),
                                showsSprite = true,
                                isChecked = entry.isCompleted,
                                onToggle = { onToggle(entry) },
                                onOpen = { onOpen(entry) },
                                modifier = Modifier.testTag(MuseumListMetric.ROW_TAG).stardewRowInset(),
                            )
                        }
                    }
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = MuseumModel.PILL_SECTIONS)
    }
}

/** The list's fixed values. */
object MuseumListMetric {
    /** Every donation row's test tag; its content description is the row's name. */
    const val ROW_TAG: String = "museum_list_row"

    /** The art every lost book draws: the books have no item (iOS host's `Lost Book` stand-in). */
    const val LOST_BOOK_SPRITE: String = "Lost Book"

    /**
     * A row's sprite (iOS `sprite(for:)` through the host's `deps.sprite(id, name)`): a lost book draws
     * [LOST_BOOK_SPRITE]; any other row goes through [ItemSprite.of]: an item its `Items.json` `spriteKey` through
     * [graph], null (the blank frame, as iOS) when the item has none; a row with no item its name.
     */
    fun sprite(entry: MuseumEntry, graph: ItemGraph?): String? =
        if (entry.category == MuseumCategory.LOST_BOOK) LOST_BOOK_SPRITE else ItemSprite.of(graph, entry.itemId, entry.name)
}
