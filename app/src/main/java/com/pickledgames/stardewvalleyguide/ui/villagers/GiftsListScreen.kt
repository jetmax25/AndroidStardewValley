package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.pickledgames.stardewvalleyguide.farm.farmDisplayName
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheet
import com.pickledgames.stardewvalleyguide.ui.design.StardewListScreen
import com.pickledgames.stardewvalleyguide.ui.design.StardewListSearch
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlankForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileForm
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileItem
import com.pickledgames.stardewvalleyguide.ui.design.StardewTileSection
import com.pickledgames.stardewvalleyguide.ui.design.rememberStardewTileColumns
import com.pickledgames.stardewvalleyguide.ui.design.stardewBackground
import com.pickledgames.stardewvalleyguide.ui.design.stardewTileItems
import com.pickledgames.stardewvalleyguide.villagers.GiftCategory
import com.pickledgames.stardewvalleyguide.villagers.GiftsModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The Gifts list (ASV-171), iOS `GiftsListViewController` (`Packages/GiftsFeature/Sources/GiftsFeature/
 * GiftsListViewController.swift` at `034ccf35`, [L05], SVG-486/492): `Patterns/List`'s header ("Search gifts",
 * "Sort & filter" in the controls row, no pill row: the sheet holds Sort alone), then every gift item once as a name
 * tile under its category's plain plank (A–Z, "Other" last), the items in list `gifts`' sort. A tile opens the item
 * detail on the Villagers tab ([VillagersDependencies.openItem]) when the guide has an item by that name; else it is
 * inert, as iOS `GiftTiles.tile`. Item-keyed, so no "Gave as gift today" (that is a villager's gift, ASV-169).
 *
 * One `LazyColumn` with no paging (ASV-164, ASV-166): it composes only the rows on screen, which is what iOS's pages
 * bought. The model is built off the main thread ([GiftsListContent.load]): `GiftTastes.json` maps to about 16k
 * reactions.
 */
@Composable
fun GiftsListScreen(deps: VillagersDependencies, modifier: Modifier = Modifier) {
    val content by produceState<GiftsListContent?>(null, deps.guideData) { value = GiftsListContent.load(deps.guideData) }
    // The bar's farm line, as every list's (iOS `installBarTitle`): blank until the store's first emission.
    val farmName by produceState<String?>(null, deps.farmStore) {
        deps.farmStore.currentFarm().collect { farm -> value = farmDisplayName(farm?.name.orEmpty()) }
    }
    GiftsList(content, deps.listDisplayOptions, deps.openItem, modifier, farmName = farmName)
}

/**
 * What the list reads once from the tables: the [model], the item id for a gift's name ([itemIdForName], iOS
 * `deps.itemIDForName`), the tile's art for an item id and name ([sprite], iOS `deps.sprite(id, name)`), and
 * [measure], the forms the columns are counted over: every item's name with no sprite (iOS `GiftTiles.measure`), so
 * neither the search nor the sort changes the count.
 */
class GiftsListContent(
    val model: GiftsModel,
    val itemIdForName: (String) -> String?,
    val sprite: (id: String?, name: String) -> String? = { id, name -> GiftsListSections.sprite(null, id, name) },
) {
    val measure: List<StardewTileForm> by lazy {
        model.uniqueItems.map { StardewTileForm.Name(it.name, sprite = null) }
    }

    companion object {
        /**
         * The model over the bundled tables, built on [dispatcher] (not the main thread): the tables load on IO
         * ([GuideData]), and mapping the reactions and listing the unique items happen here too.
         */
        suspend fun load(guideData: GuideData, dispatcher: CoroutineDispatcher = Dispatchers.Default): GiftsListContent =
            withContext(dispatcher) {
                val graph = guideData.itemGraph()
                val content = GiftsListContent(
                    model = GiftsModel.load(guideData),
                    itemIdForName = { name -> graph.itemNamed(name)?.id },
                    sprite = { id, name -> GiftsListSections.sprite(graph, id, name) },
                )
                content.measure
                content
            }
    }
}

/**
 * The list over [content] (null while it loads: the header without tiles or the empty row), under the bar title
 * "Gifts" with [farmName] under it (null draws no farm line). Split from [GiftsListScreen] so tests and goldens hand
 * over the model and the farm.
 */
@Composable
internal fun GiftsList(
    content: GiftsListContent?,
    store: ListDisplayOptionsStore,
    onOpenItem: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    farmName: String? = null,
) {
    // A new screen (back from an item, another tab) reads the store again, so it shows what another copy saved.
    val menu = remember(store) { giftsListMenu(store) }
    val options by menu.options.collectAsState()
    val layout = remember(options) { menu.layout() }
    var search by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val listSearch = StardewListSearch(search)

    val categories = remember(content, options.sort) { content?.model?.itemCategories(options.sort) }
    val sections = remember(categories, listSearch, content, onOpenItem) {
        content?.let { loaded -> GiftsListSections.of(categories.orEmpty(), listSearch, loaded.itemIdForName, loaded.sprite, onOpenItem) }
    }
    // iOS: `emptyState = sources.isEmpty ? .noMatches : nil`; the search is the list's only narrowing.
    val emptyState = if (sections != null && sections.isEmpty()) ListEmptyState.NoMatches else null
    val measure = content?.measure.orEmpty()

    Box(modifier.fillMaxSize().stardewBackground()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            StardewBarTitle(GiftsListStrings.TITLE, Modifier.padding(vertical = StardewSpace.s), farm = farmName)
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val columns = rememberStardewTileColumns(measure, maxWidth)
                StardewListScreen(
                    placeholder = GiftsListStrings.SEARCH_PLACEHOLDER,
                    search = search,
                    onSearchChange = { search = it },
                    changedCount = layout.changedCount,
                    onOpenSheet = { sheetOpen = true },
                    emptyState = emptyState,
                    // The way out clears the search, the list's only narrowing (iOS `clearListSearch`).
                    onEmptyState = { search = "" },
                    modifier = Modifier.fillMaxSize().testTag(GiftsListMetric.LIST_TAG),
                ) {
                    stardewTileItems(sections.orEmpty(), columns, keyPrefix = GiftsListMetric.KEY_PREFIX)
                }
            }
        }
    }
    if (sheetOpen) {
        StardewFilterSheet(menu, onDismiss = { sheetOpen = false })
    }
}

/** List `gifts`' menu: Sort alone, in the sheet, "In-game order" its default (iOS `displayMenu`, no Completed). */
private fun giftsListMenu(store: ListDisplayOptionsStore): ListDisplayOptionsMenu =
    ListDisplayOptionsMenu.saved(
        listId = GiftsListMetric.LIST_ID,
        store = store,
        showsCompletedSection = false,
    )

/** The tile sections the list draws (iOS `GiftTiles.itemSources`). */
internal object GiftsListSections {
    /**
     * One section per category with an item matching [search], under a plain plank of its title, in [categories]'
     * order. Each tile is a name tile with [sprite] of the item's id and name, and opens [openItem] with the item's
     * id when [itemIdForName] knows the name; else it is inert (iOS `GiftTiles.tile`).
     */
    fun of(
        categories: List<GiftCategory>,
        search: StardewListSearch,
        itemIdForName: (String) -> String?,
        sprite: (id: String?, name: String) -> String?,
        openItem: (String) -> Unit,
    ): List<StardewTileSection> = categories.mapNotNull { category ->
        val items = category.items.filter { search.matches(it.name) }
        if (items.isEmpty()) return@mapNotNull null
        StardewTileSection(
            header = StardewPlankForm.Plain(category.title),
            items = items.map { item ->
                val id = itemIdForName(item.name)
                StardewTileItem(
                    form = StardewTileForm.Name(item.name, sprite = sprite(id, item.name)),
                    onClick = id?.let { { openItem(it) } },
                )
            },
        )
    }
}

/**
 * A gift tile's art (iOS host's `ItemSpriteLookup.sprite(id:name:)`, as `CookingScreen`'s `itemSprite`): with an item
 * [id], that item's `Items.json` `spriteKey` (null, a blank as on iOS, when it has none or [graph] is null); with no id,
 * the [name] itself. Never the name when there is an id: for 7 gift items (Coffee Bean, Midnight Carp, ...) the name
 * resolves to another member of the sprite's collision group, and the item detail draws the `spriteKey`.
 */
internal fun GiftsListSections.sprite(graph: ItemGraph?, id: String?, name: String): String? =
    if (id == null) name else graph?.item(id)?.spriteKey

/** The list's fixed values. */
object GiftsListMetric {
    /** The list's saved entry (iOS `GiftsListViewController.listID`). */
    const val LIST_ID: String = "gifts"

    /** The list's test tag (its `LazyColumn`, header included). */
    const val LIST_TAG: String = "gifts_list"

    /** The tile rows' key prefix in the list. */
    const val KEY_PREFIX: String = "gifts.items"
}

/** The words the list says. English only until the languages ticket (S9, decision D9). */
object GiftsListStrings {
    const val TITLE: String = "Gifts"

    /** GUIDELINES' placeholder (iOS `StardewListHeaderView.Placeholder.gifts`). */
    const val SEARCH_PLACEHOLDER: String = "Search gifts"
}
