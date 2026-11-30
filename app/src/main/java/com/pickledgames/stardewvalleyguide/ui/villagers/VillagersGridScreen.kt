package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewArtImage
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTextRole
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileColumns
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewTileColumns
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.villagers.Villager
import com.pickledgames.stardewvalleyguide.villagers.VillagerListModel
import com.pickledgames.stardewvalleyguide.villagers.VillagerRomanceFilter

/**
 * The Villagers grid (ASV-168), iOS `VillagersListViewController` (`Packages/VillagersFeature/Sources/
 * VillagersFeature/VillagersListViewController.swift` at `034ccf35`): `Patterns/List`'s header ("Search
 * villagers", "Sort & filter"), Romance as the one inline pill row and Sort in the filter sheet, then the
 * villagers' quick-info tiles, a tile opening that villager through [onOpenVillager].
 *
 * The choices are list `villagers`' entry in [VillagersDependencies.listDisplayOptions] (the sort, and the
 * Romance choice as extra [VillagerRomanceFilter.EXTRA_KEY]); Romance "All" is the default. The search lasts
 * while the screen is on the back stack and is never saved.
 */
@Composable
fun VillagersGridScreen(deps: VillagersDependencies, onOpenVillager: (name: String) -> Unit, modifier: Modifier = Modifier) {
    val rows by produceState<List<VillagerRow>?>(null, deps.guideData) { value = deps.guideData.villagers().rows }
    // The bar's farm line: blank until the store's first emission, then the farm's display name ("Unnamed Farm"
    // with none), as Today's bar (`TodayViewModel`).
    val farmName by produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { farm -> value = farmDisplayName(farm?.name.orEmpty()) }
    }
    VillagersGrid(rows, deps.listDisplayOptions, onOpenVillager, modifier, farmName = farmName)
}

/**
 * The grid over [rows] (`Villagers.json` order; null while they load: the header without tiles or the
 * empty row), under the bar title "Villagers" with [farmName] under it (iOS `installBarTitle`; null draws no
 * farm line). Split from [VillagersGridScreen] so tests and goldens hand over the rows and the farm.
 */
@Composable
internal fun VillagersGrid(
    rows: List<VillagerRow>?,
    store: ListDisplayOptionsStore,
    onOpenVillager: (name: String) -> Unit,
    modifier: Modifier = Modifier,
    farmName: String? = null,
) {
    // A new screen (back from a villager, another tab) reads the store again, so it shows what another copy saved.
    val menu = remember(store) { villagersMenu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(options) { menu.layout(VillagersGridMetric.PILL_SECTIONS) }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val romance = VillagerRomanceFilter.fromRaw(options.extras[VillagerRomanceFilter.EXTRA_KEY])
    val listSearch = StardewListSearch(search)
    val villagers = remember(rows, options.sort, romance) {
        rows?.let { VillagerListModel.villagers(it, options.sort, romance) }
    }
    val shown = villagers?.filter { listSearch.matches(it.name) }
    val emptyState = if (shown != null && shown.isEmpty()) ListEmptyState.NoMatches else null
    // The columns are counted over the tiles shown, as iOS counts them over `tileSections`
    // (`StardewTileTableViewController.swift:131-135`).
    val forms = remember(shown) { shown.orEmpty().map { StardewTileForm.Villager(it.name, portrait = null) } }

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(VillagersGridStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val columns = rememberStardewTileColumns(forms, maxWidth)
                StardewListScreen(
                    placeholder = VillagersGridStrings.SEARCH_PLACEHOLDER,
                    search = search,
                    onSearchChange = { search = it },
                    changedCount = layout.changedCount,
                    onOpenSheet = { sheetOpen = true },
                    pills = layout.pillSections(),
                    onSelectPill = { section, choice -> layout.select(section, choice) },
                    emptyState = emptyState,
                    onEmptyState = {
                        // iOS `takeTheWayOut`: the search first; with the field empty, Romance back to All.
                        if (listSearch.isActive) {
                            search = ""
                        } else {
                            menu.update { it.withExtra(VillagerRomanceFilter.EXTRA_KEY, null) }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    StardewTileColumns.rows(shown.orEmpty(), columns).forEach { row ->
                        item(key = "villagers-${row.first().id}-$columns") {
                            VillagerTileRow(row, columns, onOpenVillager)
                        }
                    }
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false }, pills = VillagersGridMetric.PILL_SECTIONS)
    }
}

/** List `villagers`' menu: Sort (in the sheet) and Romance (the pill row); no Completed section, as iOS. */
private fun villagersMenu(store: ListDisplayOptionsStore): ListDisplayOptionsMenu =
    ListDisplayOptionsMenu.saved(
        listId = VillagersGridMetric.LIST_ID,
        store = store,
        showsCompletedSection = false,
        extraSections = { menu -> listOf(romanceSection(menu)) },
    )

/** iOS `romanceSections`: All (the default) and Romanceable, a choice saving its raw value under `romance`. */
private fun romanceSection(menu: ListDisplayOptionsMenu): ListDisplayOptionsMenu.Section {
    val current = VillagerRomanceFilter.fromRaw(menu.options.value.extras[VillagerRomanceFilter.EXTRA_KEY])
    return ListDisplayOptionsMenu.Section(
        key = VillagersGridMetric.ROMANCE_SECTION_KEY,
        title = VillagersGridStrings.ROMANCE,
        choices = VillagerRomanceFilter.entries.map { filter ->
            ListDisplayOptionsMenu.Choice(
                title = filter.title,
                isOn = filter == current,
                isDefault = filter == VillagerRomanceFilter.ALL,
            ) {
                menu.update { it.withExtra(VillagerRomanceFilter.EXTRA_KEY, filter.raw) }
            }
        },
    )
}

/**
 * One row of up to [columns] tiles at one shared height, a short row keeping the column width, inset as
 * `stardewTileItems` insets its rows (iOS `StardewTileRowCell`).
 */
@Composable
private fun VillagerTileRow(villagers: List<Villager>, columns: Int, onOpenVillager: (String) -> Unit) {
    val n = maxOf(columns, 1)
    Row(
        horizontalArrangement = Arrangement.spacedBy(StardewSpace.s),
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = StardewSpace.s, vertical = StardewSpace.s / 2),
    ) {
        villagers.take(n).forEach { villager ->
            VillagerQuickInfoTile(villager.name, onClick = { onOpenVillager(villager.name) }, Modifier.weight(1f).fillMaxHeight())
        }
        repeat(n - minOf(villagers.size, n)) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * A villager's tile as iOS's list draws it (`StardewTileView`, the `.villager` case with no gifts, SVG-170):
 * the name in `villagerTileName` over legacy's `Villager_<Name>` quick-info art (portrait and two gifts in its
 * own frame), at its own aspect, filling the tile's width, with no frame of the tile's around it. One TalkBack
 * button named by the villager.
 */
@Composable
private fun VillagerQuickInfoTile(name: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .clearAndSetSemantics {
                contentDescription = name
                role = Role.Button
                testTag = VillagersGridMetric.TILE_TAG
                onClick { onClick(); true }
            },
    ) {
        Text(
            name,
            style = StardewTheme.textStyle(StardewTextRole.VillagerTileName),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        // One hairline under the name (iOS `StardewTiles.swift:531`); a taller row's slack goes above the art.
        Spacer(Modifier.height(StardewSpace.hairline))
        Spacer(Modifier.weight(1f))
        StardewArtImage(
            VillagersGridMetric.quickInfoArt(name),
            Modifier.fillMaxWidth().aspectRatio(VillagersGridMetric.QUICK_INFO_ASPECT),
        )
    }
}

/** The grid's fixed values. */
object VillagersGridMetric {
    /** The list's saved entry (iOS `VillagersListViewController.listID`). */
    const val LIST_ID: String = "villagers"

    /** The Romance section's stable key (iOS `romanceSectionTitle`). */
    const val ROMANCE_SECTION_KEY: String = "Romance"

    /** The one inline pill row; Sort is in the sheet (iOS `pillSections`). */
    val PILL_SECTIONS: List<String> = listOf(ROMANCE_SECTION_KEY)

    /** Every tile's test tag; its content description is the villager's name. */
    const val TILE_TAG: String = "villagers_grid_tile"

    /**
     * Width over height of the quick-info art: every `Villager_<Name>` imageset exported at `034ccf35` is
     * 300 × 152. iOS reads it from the image (0.5 tall without one); a fixed ratio lays the tile out before the
     * art decodes, so the grid does not jump.
     */
    const val QUICK_INFO_ASPECT: Float = 300f / 152f

    /** The tile's art: legacy's quick-info composite (iOS `VillagerQuickInfo.xcassets`), not the plain portrait. */
    fun quickInfoArt(name: String): String = "Villager_$name"
}

/** The words the grid says. English only until the languages ticket (S9, decision D9). */
object VillagersGridStrings {
    const val TITLE: String = "Villagers"

    /** GUIDELINES' placeholder (iOS `StardewListHeaderView.Placeholder.villagers`). */
    const val SEARCH_PLACEHOLDER: String = "Search villagers"

    /** The Romance section's words (iOS `romanceSectionText`). */
    const val ROMANCE: String = "Romance"
}
