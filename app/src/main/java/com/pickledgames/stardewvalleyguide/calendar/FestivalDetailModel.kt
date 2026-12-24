package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

// ASV-503: iOS `FestivalDetailViewModel` (`Packages/CalendarFeature/Sources/CalendarFeature/FestivalViewModels.swift:
// 9-14, 134-253` at `034ccf35`) without the view, English word for word.

/** One snapshot of a festival's page: iOS `FestivalDetailViewModel`'s published values after `reload()`. */
data class FestivalDetailState(
    /** False until the current farm and its "Bring this" checks have been read once. */
    val isLoaded: Boolean = false,
    /** The farm whose date and checks are shown; null with no farm (the new-farm default date, nothing checked). */
    val farmId: Long? = null,
    /** The farm year the checklist is for: this year's festival, or next year's once it has passed. */
    val year: Int = 1,
    /** "in 12 days", "Today", "Next year, in 98 days". */
    val countdown: String = "",
    /** The facts card's lines: "<dates> · <countdown>", hours, place, closures, summary. */
    val facts: List<String> = emptyList(),
    val bringRows: List<FestivalDetailModel.BringRow> = emptyList(),
)

/**
 * A festival's page: its facts (one card), the "Bring this" checklist (per farm, per year), its gold shop (rows open
 * the item), its prize shop when it has one ([prizeShop]), and the minigame tips (one card). Built with [of]: null for
 * an id the tables do not hold.
 *
 * The checklist's ids are `<festivalId>.<year>.<purpose>` in the [FESTIVAL_BRING] domain (shared on a co-op farm: the
 * store keeps it under the host, `ProgressScope.kt`), so next year's festival starts unchecked. The page re-reads on
 * every change of the farm (its date, a switch: iOS `CalendarFarmObserver`), its checks keyed on the farm id (A13) and
 * the viewed player (A20); a [toggle] lands through the store's flow, in place (iOS `toggle` then `reload`; A12: the
 * page stays).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FestivalDetailModel private constructor(
    val festival: FestivalRow,
    /** The festival's prize shop, or null when it has none. */
    val prizeShop: PrizeShopModel?,
    private val store: FarmStore,
    /** The current farm, re-emitted on every change; null with no farm. */
    private val farm: Flow<StoredFarm?>,
    private val player: ChecklistPlayer,
    private val itemName: (String) -> String?,
    scope: CoroutineScope,
) {
    /** An item a bring row names: drawn as a chip, and a named action on the row ("Open Strawberry Seeds"). */
    data class ItemChip(val itemId: String, val name: String) {
        val id: String get() = itemId
        val actionName: String get() = tr("Open %@", name)
    }

    /** A "Bring this" row: its box, its heading, the rule and note, the items it names. */
    data class BringRow(
        /** The tracker id, `<festivalId>.<year>.<purpose>`. */
        val id: String,
        /** The purpose's heading ("For the potluck soup"). */
        val title: String,
        /** The category rule, then the note; empty ones dropped. */
        val lines: List<String>,
        val chips: List<ItemChip>,
        val isChecked: Boolean,
    ) {
        /** The title, then each line, then the items: what a screen reader reads for the one stop. */
        val accessibilityLabel: String
            get() {
                val items = chips.joinToString(", ") { it.name }
                return (listOf(title) + lines + if (chips.isEmpty()) emptyList() else listOf(tr("Items: %@", items)))
                    .joinToString(", ")
            }
    }

    /** A shop row: the item (or its recipe) and its price; opens the item. */
    data class StockRow(val id: Int, val itemId: String, val title: String, val subtitle: String)

    /** Where the host opens an item's detail (iOS `dependencies.openItem`); the prize shop's rows open there too. */
    var openItem: ((String) -> Unit)? = null
        set(value) {
            field = value
            prizeShop?.openItem = value
        }

    /** The farm's id and date, distinct, one read shared by the date and the checks. */
    private val farmDates = farm
        .map { stored -> stored?.id to (stored?.context ?: FarmContext.NEW_FARM_DEFAULT) }
        .distinctUntilChanged()
        .shareIn(scope, SharingStarted.Eagerly, replay = 1)

    /** The farm's checked bring ids, keyed on the farm id and the viewed player, tagged with the farm they are for. */
    private val checked: Flow<Pair<Long?, Set<String>>> = farmDates
        .map { it.first }
        .distinctUntilChanged()
        .flatMapLatest { farmId ->
            if (farmId == null) {
                flowOf(null to emptySet())
            } else {
                player.viewedOn(farmId)
                    .flatMapLatest { playerId -> store.completedIds(farmId, FESTIVAL_BRING, playerId) }
                    .map { farmId to it }
            }
        }

    val state: StateFlow<FestivalDetailState> =
        combine(farmDates, checked) { (farmId, today), (checkedFarm, ids) ->
            // A farm switch reaches the date first: wait for the new farm's checks rather than show the old farm's.
            if (farmId != checkedFarm) null else state(farmId, today, ids)
        }
            .filterNotNull()
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, FestivalDetailState())

    /** The "Bring this" rows (iOS `bringRows`). */
    val bringRows: StateFlow<List<BringRow>> =
        state.map { it.bringRows }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** The farm year the checklist is for (iOS `year`). */
    val year: Int get() = state.value.year

    /** iOS `countdown`. */
    val countdown: String get() = state.value.countdown

    /** The facts card's lines (iOS `facts`). */
    val facts: List<String> get() = state.value.facts

    /** iOS `tips`. */
    val tips: List<String> get() = festival.minigameTips

    /** The gold shop (and any row paid in another currency, which names it): iOS `stockRows`. */
    val stockRows: List<StockRow> = festival.shopStock.mapIndexed { index, item ->
        val name = itemName(item.itemId) ?: item.itemId
        val title = if (FestivalStockKind.fromRaw(item.kind) == FestivalStockKind.RECIPE) tr("%@ recipe", name) else name
        val currency = item.currencyItemId?.let { FestivalText.plural(itemName(it) ?: it) }
        val price = currency?.let { "${item.price} $it" } ?: "${item.price}g"
        val limit = item.limit?.let { tr(" · up to %@", it) } ?: ""
        StockRow(index, item.itemId, title, price + limit)
    }

    /**
     * A bring row's box: flips [rowId]'s completion on the current farm, the read and the write in one Room
     * transaction ([FarmStore.toggleCompleted]), for the player viewed now ([ChecklistPlayer.forWrite], A20). A
     * check-off. Nothing with no farm. The page re-reads through the store's flow.
     */
    suspend fun toggle(rowId: String) {
        val farmId = farm.first()?.id ?: return
        store.toggleCompleted(farmId, FESTIVAL_BRING, rowId, player.forWrite(farmId))
    }

    fun open(itemId: String) {
        openItem?.invoke(itemId)
    }

    /** iOS `reload()`: the occurrence's year, the countdown, the facts and the bring rows for [today]. */
    private fun state(farmId: Long?, today: FarmContext, checked: Set<String>): FestivalDetailState {
        val occurrence = FestivalOccurrence.of(festival, today)
        val countdown = FestivalText.countdown(occurrence, today.year)
        val facts = listOfNotNull(
            "${FestivalText.dates(festival)} · $countdown",
            FestivalText.hours(festival),
            festival.location,
            if (festival.shopsClosed) SHOPS_CLOSED else null,
            festival.summary.ifEmpty { null },
        ).filter { it.isNotEmpty() }
        val rows = festival.bringList.mapNotNull { entry ->
            val purpose = FestivalBringPurpose.fromRaw(entry.purpose) ?: return@mapNotNull null
            val id = bringId(festival.id, occurrence.year, purpose)
            BringRow(
                id = id,
                title = FestivalText.purposeHeading(purpose),
                lines = listOfNotNull(entry.categoryRule, entry.note).filter { it.isNotEmpty() },
                chips = entry.itemIds.map { ItemChip(it, itemName(it) ?: it) },
                isChecked = id in checked,
            )
        }
        return FestivalDetailState(true, farmId, occurrence.year, countdown, facts, rows)
    }

    companion object {
        /**
         * A festival's "Bring this" checks, per farm, ids `<festivalId>.<year>.<purpose>`. The tracker domain: persisted,
         * never change it (iOS `TrackerDomain.festivalBring`).
         */
        const val FESTIVAL_BRING: String = "festivalBring"

        val BRING_TITLE: String get() = tr("Bring this")
        val SHOP_TITLE: String get() = trc("CalendarFeature", "Shop")
        val TIPS_TITLE: String get() = tr("Tips")
        val SHOPS_CLOSED: String get() = tr("Town shops are closed that day")

        /**
         * The bring-list id: `<festivalId>.<year>.<purpose raw value>` (iOS `bringID`). Never change it: saved per
         * farm.
         */
        fun bringId(festivalId: String, year: Int, purpose: FestivalBringPurpose): String =
            "$festivalId.$year.${purpose.raw}"

        /**
         * The page of festival [festivalId] over [tables], or null when the tables hold no such festival (iOS
         * `init?`). [itemName] is the item graph's name for an id (null: the raw id is shown). [farm] is the current
         * farm ([FarmStore.currentFarm] by default); [scope] the page's own (A14).
         */
        fun of(
            festivalId: String,
            tables: FestivalTables,
            store: FarmStore,
            player: ChecklistPlayer,
            itemName: (String) -> String?,
            scope: CoroutineScope,
            farm: Flow<StoredFarm?> = store.currentFarm(),
        ): FestivalDetailModel? {
            val festival = tables.festival(festivalId) ?: return null
            val prizeShop = tables.prizeShop(festivalId)?.let { PrizeShopModel(it, itemName) }
            return FestivalDetailModel(festival, prizeShop, store, farm, player, itemName, scope)
        }
    }
}
