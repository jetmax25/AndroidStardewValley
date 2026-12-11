package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.calendar.CalendarEngine
import com.pickledgames.stardewvalleyguide.calendar.FestivalTables
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow

// ASV-510: the tables the Shops screens read, typed in the feature package as `buildings/BuildingsTables.kt` is. The
// types are iOS `GDShop` (`Packages/GuideData/Sources/GuideData/GDShop.swift:9-83` at `034ccf35`) and `GDShopClosure`,
// their decoders `ShopRow` (`PipelineRows.swift:1591-1633`) and `ShopClosureRow` (`:1159-1183`), read as
// `PipelineGuideDataLoader` reads them (`shops()` by id, `shopClosures()` by id, `openWeekdays(of:)`,
// `PipelineGuideDataLoader.swift:316-331, 735-736`). The festivals are ASV-502's `FestivalTables`.
// `search/providers/ProgressSearchRows.kt`'s `ShopSearchRow` stays the search's.

/** What a stock row sells (iOS `GDShop.Stock.Kind`). [raw] is the table's value. */
enum class StockKind(val raw: String) {
    ITEM("item"),
    RECIPE("recipe"),
    ANIMAL("animal"),
    BUILDING("building"),
    ;

    companion object {
        fun fromRaw(raw: String): StockKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** What a stock row is paid in (iOS `GDShop.Stock.Currency`). [raw] is the table's value. */
enum class StockCurrency(val raw: String) {
    /** Gold. */
    GOLD("gold"),

    /** The Casino's Qi Coins. */
    QI_COINS("qiCoins"),

    /** Paid in items ([ShopStock.currencyItemId]), as at the Desert Trader. */
    ITEM("item"),
    ;

    companion object {
        fun fromRaw(raw: String): StockCurrency? = entries.firstOrNull { it.raw == raw }
    }
}

/** One thing a shop sells (iOS `GDShop.Stock`). */
data class ShopStock(
    val kind: StockKind,
    /** [StockKind.ITEM] only: the item, or null when no single item is meant (furniture, clothing, a shared name). */
    val itemId: String?,
    /**
     * [StockKind.RECIPE]: a dish or crafting recipe id; [StockKind.ANIMAL]: an animal id, or null when the name covers
     * several breeds; [StockKind.BUILDING]: a building id. Null for [StockKind.ITEM].
     */
    val refId: String?,
    val name: String,
    val price: Int,
    val currency: StockCurrency,
    val currencyItemId: String?,
    /** The seasons it is sold in; empty means all year. */
    val seasons: List<Season>,
    /** When it is sold ("From year 2", "Mondays"), or null for always. */
    val condition: String?,
)

/**
 * A shop: who runs it, where, its hours and its fixed stock (iOS `GDShop`). Closures are not here: they are its
 * [ShopClosure] (same [id]); a shop with no closure row never closes. Its open weekdays are [ShopsTables.openWeekdays].
 */
data class Shop(
    /** ShopClosures' slugs (`"pierres-general-store"`) plus `traveling-cart`, `krobus`, `dwarf`, `casino`. */
    val id: String,
    val name: String,
    /** A villager id, or null when the owner is not a villager ([ownerName] is always set). */
    val ownerVillagerId: String?,
    val ownerName: String,
    val location: String,
    /** Opening time on the game clock, HHMM: 600 is 6:00 AM, 2600 is 2:00 AM ([ShopTime]). */
    val open: Int,
    /** Closing time, HHMM, after [open]. */
    val close: Int,
    /** The app's note on hours or how the shop works. */
    val note: String?,
    /** Part of the stock is random and not listed (the Traveling Cart: all of it). */
    val stockRotates: Boolean,
    val stock: List<ShopStock>,
)

/** When a shop is shut (iOS `GDShopClosure`), [ShopClosureRow] with its weekdays and seasons typed. */
data class ShopClosure(
    /** The shop's [Shop.id]. */
    val id: String,
    val shopName: String,
    /** Weekly days off. A condition on one is in [note] ([ShopRules] computes the ones it restates). */
    val closedWeekdays: List<FarmWeekday>,
    /** Shut on every festival day whose `FestivalRow.shopsClosed` is true. */
    val closedOnFestivals: Boolean,
    val extraClosures: List<ExtraClosure>,
    val note: String?,
) {
    /** A dated closure: a villager's check-up, a festival the shop closes for, a short day. */
    data class ExtraClosure(val season: Season, val day: Int, val note: String)

    companion object {
        /** iOS `ShopClosureRow.dto`: null (the row is dropped) for an unknown weekday or an extra closure's season. */
        fun of(row: ShopClosureRow): ShopClosure? {
            val weekdays = weekdaysOf(row.closedWeekdays) ?: return null
            val extra = row.extraClosures.map { closure ->
                val season = seasonOf(closure.season) ?: return null
                ExtraClosure(season, closure.day, closure.note)
            }
            return ShopClosure(row.id, row.shopName, weekdays, row.closedOnFestivals, extra, row.note)
        }
    }
}

/**
 * The Shops screens' tables (iOS `ShopsFeatureDependencies`' `shops`, `closures`, `festivals`, `openWeekdays`): every
 * decodable shop by id, every decodable closure by id, each shop's open weekdays, and the year's festivals.
 */
class ShopsTables(
    val shops: List<Shop>,
    val closures: List<ShopClosure>,
    /** One entry per shop in [shops]: [openWeekdays] of its id, in weekday order. */
    val openWeekdays: Map<String, List<FarmWeekday>>,
    val festivals: List<FestivalRow>,
) {
    private val byId: Map<String, Shop> = shops.associateBy { it.id }

    /** The shop with [id], or null when the table holds none (iOS `shops.first { $0.id == id }`). */
    fun shop(id: String): Shop? = byId[id]

    /** "Open now?" over these tables (iOS `ShopHours(festivals:openWeekdays:)`). */
    val hours: ShopHours = ShopHours(festivals, openWeekdays)

    companion object {
        const val SHOPS = "Shops"

        /**
         * The bundled tables: `Shops.json`, `ShopClosures.json` and `RecurringEvents.json` (through [CalendarTables])
         * and `Festivals.json` under [FestivalTables.of]'s one drop rule. A file that cannot be read or decoded throws
         * here (the Android [GuideData] convention), where iOS reads no rows. The festivals are read without
         * `PrizeShops.json` (not [FestivalTables.load]), as iOS loads the two tables separately (ASV-511): a bad prize
         * shop file never breaks Shops.
         */
        suspend fun load(guideData: GuideData): ShopsTables {
            val calendar = CalendarTables(guideData)
            return of(
                shops = guideData.typedTable(SHOPS, ShopJson::class.java).rows,
                closures = calendar.shopClosures(),
                recurring = calendar.recurringEvents(),
                festivals = FestivalTables.of(guideData.festivals().rows).festivals,
            )
        }

        /** The rows as iOS reads them: an undecodable shop, closure or recurring event is dropped; shops by id. */
        internal fun of(
            shops: List<ShopJson>,
            closures: List<ShopClosureRow>,
            recurring: List<RecurringEventRow>,
            festivals: List<FestivalRow>,
        ): ShopsTables {
            val typedShops = shops.mapNotNull(ShopJson::toShop).sortedBy { it.id }
            val typedClosures = closures.mapNotNull(ShopClosure::of).sortedBy { it.id }
            val events = recurring.mapNotNull(::eventWeekdays).sortedBy { it.first }
            return ShopsTables(
                shops = typedShops,
                closures = typedClosures,
                openWeekdays = typedShops.associate { it.id to openWeekdays(it.id, events, typedClosures) },
                festivals = festivals,
            )
        }

        /**
         * iOS `openWeekdays(of:)`: the shop's recurring event's weekdays when it has one with weekdays (the Traveling
         * Cart: Friday, Sunday), otherwise every weekday but its closure's [ShopClosure.closedWeekdays] (all seven with
         * no closure row). A day off that holds only sometimes (Pierre's Wednesday before the Community Center) counts
         * as closed here; [ShopRules] lifts it. [events] are the decodable recurring events' ids and weekdays, by id.
         */
        internal fun openWeekdays(
            shopId: String,
            events: List<Pair<String, List<FarmWeekday>>>,
            closures: List<ShopClosure>,
        ): List<FarmWeekday> {
            val event = events.firstOrNull { it.first == shopId }
            if (event != null && event.second.isNotEmpty()) return FarmWeekday.entries.filter { it in event.second }
            val closed = closures.firstOrNull { it.id == shopId }?.closedWeekdays.orEmpty()
            return FarmWeekday.entries.filter { it !in closed }
        }

        /**
         * A recurring event's id and weekdays, or null when iOS `RecurringEventRow.dto` drops it (an unknown kind,
         * weekday or season). The kind is decoded by [CalendarEngine.RecurringKind], the one decoder (ASV-511).
         */
        private fun eventWeekdays(row: RecurringEventRow): Pair<String, List<FarmWeekday>>? {
            if (CalendarEngine.RecurringKind.fromRaw(row.kind) == null) return null
            val weekdays = weekdaysOf(row.weekdays) ?: return null
            if (row.season != null && seasonOf(row.season) == null) return null
            return row.id to weekdays
        }
    }
}

/** `Shops.json` as parsed: kinds, currencies and seasons stay strings so an unknown one drops the row. */
internal data class ShopJson(
    val id: String,
    val name: String,
    val ownerVillagerId: String?,
    val ownerName: String,
    val location: String,
    val open: Int,
    val close: Int,
    val note: String?,
    val stockRotates: Boolean,
    val stock: List<StockJson>,
) {
    data class StockJson(
        val kind: String,
        val itemId: String?,
        val refId: String?,
        val name: String,
        val price: Int,
        val currency: String,
        val currencyItemId: String?,
        val seasons: List<String>,
        val condition: String?,
    ) {
        /** iOS `ShopRow.Stock.dto`: null for an unknown kind, currency or season. */
        fun toStock(): ShopStock? {
            val kind = StockKind.fromRaw(kind) ?: return null
            val currency = StockCurrency.fromRaw(currency) ?: return null
            val seasons = seasons.map { seasonOf(it) ?: return null }
            return ShopStock(kind, itemId, refId, name, price, currency, currencyItemId, seasons, condition)
        }
    }

    /** iOS `ShopRow.dto`: any dropped stock row drops the shop. */
    fun toShop(): Shop? {
        val decoded = stock.map { it.toStock() ?: return null }
        return Shop(id, name, ownerVillagerId, ownerName, location, open, close, note, stockRotates, decoded)
    }
}

/** iOS `GDSeason(rawValue:)`: null for a spelling the tables do not use (`Season.fromRaw` defaults to spring). */
private fun seasonOf(raw: String): Season? = Season.entries.firstOrNull { it.raw == raw }

/** iOS `decodeWeekdays`: null when any weekday is unknown. */
private fun weekdaysOf(raw: List<String>): List<FarmWeekday>? = raw.map { FarmWeekday.fromRaw(it) ?: return null }
