package com.pickledgames.stardewvalleyguide.itemdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.ItemSource
import com.pickledgames.stardewvalleyguide.guidedata.ItemUse
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.notes.TodoStore
import com.pickledgames.stardewvalleyguide.ui.design.launchEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

/** One sell price row: "Regular" / "35g". */
data class SellPrice(val quality: String, val price: String)

/** A "How to get it now" row. [itemId] is set when the detail names another item: a seed to grow, a geode to crack. */
data class ItemSourceRow(val title: String, val conditions: String, val itemId: String? = null)

/** A "Needed for" row. [itemId] is set when the owner is an item with its own screen (a recipe's dish). */
data class NeededForRow(val text: String, val itemId: String?)

data class NeededForGroup(val title: String, val rows: List<NeededForRow>)

/**
 * Everything the item detail screen shows, as text (iOS `ItemDetailViewModel` at `034ccf35`). [loaded] is false
 * until the tables are read. An id with no item ([item] null) has the title "Item" and no sections: every list is
 * empty and every message null.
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
    /** "Your status" rows on the current farm (ASV-133); the fixed "Shipped" row is the screen's. */
    val status: List<ItemStatusEntry> = emptyList(),
    /** The domain button ("Fishing details"); null hides it. iOS `domainDetailTitle`. */
    val domainDetailTitle: String? = null,
    /**
     * "Add to to-do", or "Added" once an open to-do on the current farm links the item; null hides the button (no
     * link: no farm; an id the item graph does not know; an `UNSOURCED` id, designed to change). iOS `addToTodoTitle`.
     */
    val addToTodoTitle: String? = null,
)

/**
 * The item detail screen's state for [itemId]. The season and "Your status" follow the farm: [state] re-derives on
 * every [farmContext] emission and every [status] emission (a date edit, a new day, a farm switch, a check-off).
 * The item itself is read once, off the main thread, by [loadGraph], [tablePrice] (iOS `fallbackSellPrice`: a
 * dish's or a museum item's price) and [domainName] (iOS `domainName`, for the "<name> details" button).
 *
 * [status] is the current farm's rows as the viewed player holds them, re-subscribed after every [toggle] (iOS `toggle` re-reads), so the rows
 * re-read even from a source that does not notify. The app's [status] re-reads on a farm switch whatever the season,
 * and on a switch of the viewed player.
 *
 * [todoLink] is the current farm's "Add to to-do" link (ASV-430; null with none). Whether an open to-do links the item
 * ([TodoLink.isAdded], iOS `isOnTodoList`) is re-read on every link emission (a farm switch, a to-do change), on every
 * [farmContext] emission (iOS `reload`, with the status) and after every [addToTodo].
 *
 * A table or a status read that fails reads as an unknown item / no status rows rather than crashing the screen; a
 * failing toggle or link read or add changes nothing; cancellation (the screen leaving) stops the collection quietly.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ItemDetailViewModel(
    val itemId: String,
    farmContext: Flow<FarmContext>,
    private val loadGraph: suspend () -> ItemGraph,
    private val tablePrice: suspend (String) -> Int?,
    status: Flow<List<ItemStatusEntry>> = flowOf(emptyList()),
    private val toggleStatus: suspend (ItemStatusEntry) -> Unit = {},
    private val domainName: suspend (String) -> String? = { null },
    todoLink: Flow<TodoLink?> = flowOf(null),
) : ViewModel() {

    /**
     * The app's wiring: the tables from [guideData], the season and the status from [farmStore]'s current farm
     * (the status as [player] views it; a check-off writes the player viewed when it runs), the domain from [ItemDomain], the to-do link from
     * the current farm's [TodoStore] ([TodoLink.currentFarm]). A [domainName] the caller gives wins over [ItemDomain]'s
     * ([domainLookup]): iOS's `openFindingDetail` titles a detail the caller passes with the caller's `domainName`
     * (`AppShellCoordinator.swift:2362-2376` at `034ccf35`), as Crops' fruit trees do ("Crops details", ASV-540).
     */
    constructor(
        itemId: String,
        guideData: GuideData,
        farmStore: FarmStore,
        player: ChecklistPlayer,
        domainName: String? = null,
    ) : this(itemId, guideData, farmStore, player, ItemStatus(farmStore, guideData, player), domainName)

    private constructor(
        itemId: String,
        guideData: GuideData,
        farmStore: FarmStore,
        player: ChecklistPlayer,
        itemStatus: ItemStatus,
        domainName: String?,
    ) : this(
        itemId,
        currentFarmContext(farmStore),
        loadGraph = { guideData.itemGraph() },
        tablePrice = { id -> TablePrice.load(guideData)(id) },
        status = currentFarmStatus(farmStore, itemStatus, itemId, player),
        toggleStatus = itemStatus::toggle,
        domainName = domainLookup(guideData, domainName),
        todoLink = TodoLink.currentFarm(farmStore, itemId),
    )

    private val showAllSeasons = MutableStateFlow(false)

    /** Bumped after each toggle: re-subscribes the status. */
    private val statusReads = MutableStateFlow(0)

    private val loaded: Flow<Loaded> = flow {
        val result = try {
            val graph = loadGraph()
            val item = graph.item(itemId)
            Loaded(graph, item?.let { tablePrice(itemId) }, item?.let { domainOrNone() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Loaded(null, null, null)
        }
        emit(result)
    }

    /** A domain lookup that fails hides the domain button; the rest of the item still shows. */
    private suspend fun domainOrNone(): String? = try {
        domainName(itemId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private val statusRows: Flow<List<ItemStatusEntry>> = statusReads.flatMapLatest { status.orNoRows() }

    /** Bumped after each [addToTodo]: re-reads whether the item is on the to-do list. */
    private val todoReads = MutableStateFlow(0)

    /** Bumped on every [farmContext] emission ([seasons]' one subscription): re-reads the link as iOS `reload` does. */
    private val farmEmissions = MutableStateFlow(0)

    /** The current farm's link, one subscription for the state and [addToTodo]. A link read that fails is none. */
    private val links: SharedFlow<TodoLink?> = todoLink
        .catch { e ->
            if (e is CancellationException) throw e
            emit(null)
        }
        .shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    /** Whether an open to-do links the item (iOS `isOnTodoList`); null with no link. */
    private val onTodoList: Flow<Boolean?> =
        combine(links, todoReads, farmEmissions) { link, _, _ -> link }
            .mapLatest { link -> link?.let { isAdded(it) } }

    val state: StateFlow<ItemDetailState> =
        combine(loaded, seasons(farmContext), showAllSeasons, statusRows, onTodoList) { loaded, season, showAll, rows, added ->
            build(loaded, season, showAll, rows, added)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ItemDetailState())

    fun setShowAllSeasons(show: Boolean) {
        showAllSeasons.value = show
    }

    /**
     * Flips [entry]'s check-off, then re-reads the rows. A write that fails changes nothing. Leaving the page cannot
     * cancel it ([launchEdit], DECISIONS A13).
     */
    fun toggle(entry: ItemStatusEntry) {
        viewModelScope.launchEdit {
            try {
                toggleStatus(entry)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Nothing written: the re-read below shows the stored state.
            }
            statusReads.value++
        }
    }

    /**
     * Adds a to-do titled with the item's name, linked by its id, on the current farm (iOS `addToTodo`), then re-reads
     * "Added". Every tap goes to the link: [TodoStore.add] decides under its lock, so a repeat tap (or two quick taps)
     * returns the open to-do instead of adding a second. Nothing for an unknown or `UNSOURCED` id or with no link; an
     * add that fails changes nothing. The screen runs it through `launchEdit`.
     */
    suspend fun addToTodo() {
        if (UNSOURCED in itemId) return
        val name = state.value.item?.name ?: return
        val link = links.first() ?: return
        try {
            link.add(itemId, name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing written: the re-read below shows the stored state.
        }
        todoReads.value++
    }

    /** [link]'s read; one that fails reads as not added. */
    private suspend fun isAdded(link: TodoLink): Boolean = try {
        link.isAdded()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    /** The farm's season. A farm read that fails keeps the last season, or a new farm's before any. */
    private fun seasons(farmContext: Flow<FarmContext>): Flow<Season> {
        var emitted = false
        return farmContext.map { it.season }
            .onEach {
                emitted = true
                farmEmissions.value++
            }
            .catch { e ->
                if (e is CancellationException) throw e
                if (!emitted) emit(FarmContext.NEW_FARM_DEFAULT.season)
            }
            .distinctUntilChanged()
    }

    private class Loaded(val graph: ItemGraph?, val tablePrice: Int?, val domainName: String?)

    private fun build(
        loaded: Loaded,
        season: Season,
        showAll: Boolean,
        status: List<ItemStatusEntry>,
        onTodoList: Boolean?,
    ): ItemDetailState {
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
            status = status,
            domainDetailTitle = loaded.domainName?.let(ItemDetailStrings::domainDetails),
            addToTodoTitle = onTodoList?.takeUnless { UNSOURCED in itemId }
                ?.let { added -> if (added) TodoLink.ADDED_TITLE else TodoLink.ADD_TITLE },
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

        /** An id holding this is designed to change (sprint-6 R12): it never gets "Add to to-do". */
        private const val UNSOURCED = "UNSOURCED"

        private val NEEDED_FOR_KINDS get() = listOf(
            ItemUse.Kind.BUNDLE to ItemDetailStrings.BUNDLES,
            ItemUse.Kind.RECIPE to ItemDetailStrings.RECIPES,
            ItemUse.Kind.QUEST to ItemDetailStrings.QUESTS,
            ItemUse.Kind.SPECIAL_ORDER to ItemDetailStrings.SPECIAL_ORDERS,
            ItemUse.Kind.MUSEUM to ItemDetailStrings.MUSEUM,
            ItemUse.Kind.SHIPPING to ItemDetailStrings.SHIPPING,
        )

        /**
         * [itemStatus]'s rows on the current farm as [player] views it; none with no farm. Re-subscribes on every
         * current-farm emission (a switch, a settings edit), even when the season is unchanged, and on a switch of
         * the viewed player. A farm's failing read shows no rows until the next emission.
         */
        fun currentFarmStatus(
            farmStore: FarmStore,
            itemStatus: ItemStatus,
            itemId: String,
            player: ChecklistPlayer,
        ): Flow<List<ItemStatusEntry>> =
            farmStore.currentFarm().flatMapLatest { farm ->
                farm?.let {
                    player.viewedOn(it.id).flatMapLatest { playerId -> itemStatus.entries(farm, itemId, playerId) }.orNoRows()
                } ?: flowOf(emptyList())
            }

        /** A failing status read is no rows, never a crash; cancellation still stops the collection. */
        private fun Flow<List<ItemStatusEntry>>.orNoRows(): Flow<List<ItemStatusEntry>> = catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

        /**
         * The app's domain name for an item: [override] when the caller gives one (iOS: a caller-given detail wins over
         * `domainDetail(for:)`), else [ItemDomain]'s. The name titles the button only for an item the graph holds.
         */
        internal fun domainLookup(guideData: GuideData, override: String?): suspend (String) -> String? =
            { id -> override ?: ItemDomain(guideData).name(id) }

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
