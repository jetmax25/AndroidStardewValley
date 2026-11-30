package com.pickledgames.stardewvalleyguide.itemdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemSource
import com.pickledgames.stardewvalleyguide.guidedata.ItemUse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/** One sell price row: "Regular" / "35g". */
data class SellPrice(val quality: String, val price: String)

/** A "How to get it now" row. [itemId] is set when the detail names another item: a seed to grow, a geode to crack. */
data class ItemSourceRow(val title: String, val conditions: String, val itemId: String? = null)

/** A "Needed for" row. [itemId] is set when the owner is an item with its own screen (a recipe's dish). */
data class NeededForRow(val text: String, val itemId: String?)

data class NeededForGroup(val title: String, val rows: List<NeededForRow>)

/**
 * Everything the item detail screen shows, as text (iOS `ItemDetailViewModel` at `034ccf35`, but status and the
 * domain row, which ASV-133 adds). [loaded] is false until the tables are read. An id with no item ([item] null)
 * has the title "Item" and no sections: every list is empty and every message null.
 */
data class ItemDetailState(
    val loaded: Boolean = false,
    val item: ItemRow? = null,
    val season: Season = Season.SPRING,
    val title: String = ItemDetailStrings.ITEM,
    val spriteKey: String? = null,
    val category: String = ItemDetailStrings.CATEGORY_NOT_LISTED,
    val sellPrices: List<SellPrice> = emptyList(),
    val sellPriceMissingMessage: String? = null,
    val showAllSeasons: Boolean = false,
    val sources: List<ItemSourceRow> = emptyList(),
    val canShowAllSeasons: Boolean = false,
    /** The tables list no source at all, which is not the same as out of season. */
    val noSourcesMessage: String? = null,
    val notInSeasonMessage: String? = null,
    /** Villager ids, taste "love" only. */
    val lovedBy: List<String> = emptyList(),
    val neededFor: List<NeededForGroup> = emptyList(),
    val reportContext: String = ItemDetailStrings.reportContext(ItemDetailStrings.ITEM),
)

/**
 * The item detail screen's state for [itemId]. The season follows the farm: [state] re-derives on every
 * [farmContext] emission (a date edit, a new day or a farm switch). The item itself is read once, off the main
 * thread, by [loadGraph] and [tablePrice] (iOS `fallbackSellPrice`: a dish's or a museum item's price).
 *
 * A table that fails to load reads as an unknown item rather than crashing the screen; cancellation (the screen
 * leaving) stops the collection quietly.
 */
class ItemDetailViewModel(
    val itemId: String,
    farmContext: Flow<FarmContext>,
    private val loadGraph: suspend () -> ItemGraph,
    private val tablePrice: suspend (String) -> Int?,
) : ViewModel() {

    /** The app's wiring: the tables from [guideData], the season from [farmStore]'s current farm. */
    constructor(itemId: String, guideData: GuideData, farmStore: FarmStore) : this(
        itemId,
        currentFarmContext(farmStore),
        loadGraph = { guideData.itemGraph() },
        tablePrice = { id -> TablePrice.load(guideData)(id) },
    )

    private val showAllSeasons = MutableStateFlow(false)

    private val loaded: Flow<Loaded> = flow {
        val result = try {
            val graph = loadGraph()
            Loaded(graph, graph.item(itemId)?.let { tablePrice(itemId) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Loaded(null, null)
        }
        emit(result)
    }

    val state: StateFlow<ItemDetailState> =
        combine(loaded, seasons(farmContext), showAllSeasons) { loaded, season, showAll ->
            build(loaded, season, showAll)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemDetailState())

    fun setShowAllSeasons(show: Boolean) {
        showAllSeasons.value = show
    }

    /** The farm's season. A farm read that fails keeps the last season, or a new farm's before any. */
    private fun seasons(farmContext: Flow<FarmContext>): Flow<Season> {
        var emitted = false
        return farmContext.map { it.season }
            .onEach { emitted = true }
            .catch { e ->
                if (e is CancellationException) throw e
                if (!emitted) emit(FarmContext.NEW_FARM_DEFAULT.season)
            }
            .distinctUntilChanged()
    }

    private class Loaded(val graph: ItemGraph?, val tablePrice: Int?)

    private fun build(loaded: Loaded, season: Season, showAll: Boolean): ItemDetailState {
        val graph = loaded.graph
        val item = graph?.item(itemId)
        if (graph == null || item == null) {
            return ItemDetailState(loaded = true, season = season, showAllSeasons = showAll)
        }
        val all = graph.sources(itemId, null)
        val inSeason = graph.sources(itemId, season)
        val sellPrices = sellPrices(item, loaded.tablePrice)
        return ItemDetailState(
            loaded = true,
            item = item,
            season = season,
            title = item.name,
            spriteKey = item.spriteKey,
            category = item.category ?: ItemDetailStrings.CATEGORY_NOT_LISTED,
            sellPrices = sellPrices,
            sellPriceMissingMessage = if (sellPrices.isEmpty()) ItemDetailStrings.SELL_PRICE_NOT_LISTED else null,
            showAllSeasons = showAll,
            sources = (if (showAll) all else inSeason).map { sourceRow(graph, it) },
            canShowAllSeasons = all.size > inSeason.size,
            noSourcesMessage = if (all.isEmpty()) ItemDetailStrings.NO_SOURCE_LISTED else null,
            notInSeasonMessage = notInSeasonMessage(all, inSeason, season),
            lovedBy = graph.lovedBy(itemId).filter { it.taste == LOVE }.map { it.villagerId },
            neededFor = neededFor(graph),
            reportContext = ItemDetailStrings.reportContext(item.name),
        )
    }

    /** Only the qualities that have a price; with none of its own, the table price as Regular. */
    private fun sellPrices(item: ItemRow, tablePrice: Int?): List<SellPrice> {
        val prices = item.sellPrices
        val own = listOf(
            ItemDetailStrings.REGULAR to prices.base, ItemDetailStrings.SILVER to prices.silver,
            ItemDetailStrings.GOLD to prices.gold, ItemDetailStrings.IRIDIUM to prices.iridium,
        ).mapNotNull { (quality, price) -> price?.let { SellPrice(quality, ItemDetailStrings.price(it)) } }
        if (own.isEmpty() && tablePrice != null) {
            return listOf(SellPrice(ItemDetailStrings.REGULAR, ItemDetailStrings.price(tablePrice)))
        }
        return own
    }

    // "Not available" would overclaim: the tables list only some places, so this says what the season list covers.
    private fun notInSeasonMessage(all: List<ItemSource>, inSeason: List<ItemSource>, season: Season): String? {
        if (all.isEmpty() || inSeason.isNotEmpty()) return null
        val seasons = Season.entries.filter { s -> all.any { s.raw in it.seasons } }
        return ItemDetailStrings.notInSeason(seasonName(season), ItemDetailStrings.list(seasons.map(::seasonName)))
    }

    private fun sourceRow(graph: ItemGraph, source: ItemSource): ItemSourceRow {
        val kind = when (source.kind) {
            "fish" -> ItemDetailStrings.FISHING
            "grow" -> ItemDetailStrings.GROW
            "forage" -> ItemDetailStrings.FORAGE
            "museum-find" -> ItemDetailStrings.FOUND
            else -> capitalized(source.kind)
        }
        val conditions = mutableListOf(
            if (source.seasons.isEmpty()) ItemDetailStrings.ALL_SEASONS
            else source.seasons.joinToString(", ") { capitalized(it) },
        )
        source.times.orEmpty().forEach { conditions += ItemDetailStrings.hours(hour(it.start), hour(it.end)) }
        source.weather?.takeIf { it != ANY_WEATHER }?.let { conditions += capitalized(it) }
        return ItemSourceRow(
            title = source.detail?.let { ItemDetailStrings.sourceTitle(kind, it) } ?: kind,
            conditions = conditions.joinToString(ItemDetailStrings.CONDITION_SEPARATOR),
            itemId = sourceItem(graph, source),
        )
    }

    /** The exact name of another item, so a detail with a drop rate or a place stays text. Never this item. */
    private fun sourceItem(graph: ItemGraph, source: ItemSource): String? {
        val named = source.detail?.let(graph::itemNamed)?.id
        return if (named == itemId) null else named
    }

    private fun neededFor(graph: ItemGraph): List<NeededForGroup> {
        val uses = graph.neededFor(itemId)
        return NEEDED_FOR_KINDS.mapNotNull { (kind, title) ->
            val rows = uses.filter { it.kind == kind }.map { use ->
                NeededForRow(
                    text = if (use.quantity > 1) ItemDetailStrings.quantity(use.ownerName, use.quantity) else use.ownerName,
                    // A recipe's owner id is its dish's item id; a bundle's and a museum entry's are not.
                    itemId = graph.item(use.ownerId)?.id,
                )
            }
            if (rows.isEmpty()) null else NeededForGroup(title, rows)
        }
    }

    companion object {
        private const val LOVE = "love"
        private const val ANY_WEATHER = "any"

        private val NEEDED_FOR_KINDS = listOf(
            ItemUse.Kind.BUNDLE to ItemDetailStrings.BUNDLES,
            ItemUse.Kind.RECIPE to ItemDetailStrings.RECIPES,
            ItemUse.Kind.QUEST to ItemDetailStrings.QUESTS,
            ItemUse.Kind.SPECIAL_ORDER to ItemDetailStrings.SPECIAL_ORDERS,
            ItemUse.Kind.MUSEUM to ItemDetailStrings.MUSEUM,
            ItemUse.Kind.SHIPPING to ItemDetailStrings.SHIPPING,
        )

        /** The current farm's context; a new farm's default when there is no farm. */
        fun currentFarmContext(farmStore: FarmStore): Flow<FarmContext> =
            farmStore.currentFarm().map { it?.context ?: FarmContext.NEW_FARM_DEFAULT }

        private fun seasonName(season: Season): String = capitalized(season.raw)

        /** Swift `String.capitalized`: each word's first letter upper case, the rest lower case. */
        internal fun capitalized(text: String): String {
            val out = StringBuilder(text.length)
            var startOfWord = true
            for (c in text) {
                out.append(if (startOfWord) c.uppercaseChar() else c.lowercaseChar())
                startOfWord = !c.isLetterOrDigit()
            }
            return out.toString()
        }

        /** Game hours run past midnight: 26 is 2am. */
        internal fun hour(hour: Int): String {
            val wrapped = hour % 24
            val twelveHour = if (wrapped % 12 == 0) 12 else wrapped % 12
            return "$twelveHour${if (wrapped < 12) "am" else "pm"}"
        }
    }
}
