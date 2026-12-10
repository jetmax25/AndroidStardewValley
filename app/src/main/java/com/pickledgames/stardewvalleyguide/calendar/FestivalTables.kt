package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-502: the Festivals table as the festival screens read it: iOS `festivals()` (`PipelineGuideDataLoader.swift:638-639`
// at `034ccf35`, by `inGameOrder`) over `FestivalRow.dto` (`PipelineRows.swift:1039-1057`), which drops a festival with an
// unknown season, shop-stock kind or bring purpose. The row type is `guidedata.FestivalRow` (its `endTime` KDoc states
// the next-day rule); `search/providers/WorldSearchRows.kt` keeps its own `festivalRows()` (sprint 6b README decision 10).
// ASV-503 adds the prize shops: iOS `prizeShops()` (`PipelineGuideDataLoader.swift:472-474, 640-641`, by id) over
// `PrizeShopRow.dto` (`PipelineRows.swift:1059-1083`, an unknown mode drops the row) into `GDPrizeShop`
// (`GDFestivals.swift:93-137`).

/** A festival shop row's kind: iOS `GDFestival.ShopItem.Kind`. [raw] is the table's value. */
enum class FestivalStockKind(val raw: String) {
    ITEM("item"),

    /** The recipe for the row's item, not the item itself. */
    RECIPE("recipe"),
    ;

    companion object {
        fun fromRaw(raw: String): FestivalStockKind? = entries.firstOrNull { it.raw == raw }
    }
}

/**
 * What a bring entry is for: iOS `GDFestival.BringEntry.Purpose`. [raw] is the table's value and the last part of a
 * `festivalBring` id (ASV-503): persisted, never change it.
 */
enum class FestivalBringPurpose(val raw: String) {
    EGG_HUNT("eggHunt"),
    LUAU_SOUP("luauSoup"),
    GRANGE_DISPLAY("grangeDisplay"),
    OTHER("other"),
    ;

    companion object {
        fun fromRaw(raw: String): FestivalBringPurpose? = entries.firstOrNull { it.raw == raw }
    }
}

/** How a prize shop pays out: iOS `GDPrizeShop.Mode`. [raw] is the table's value. */
enum class PrizeShopMode(val raw: String) {
    /** Spend the currency on any row. */
    BUY("buy"),

    /** Each currency item pays out the next row, in order (the Trout Derby booth). */
    SEQUENCE("sequence"),
    ;

    companion object {
        fun fromRaw(raw: String?): PrizeShopMode? = entries.firstOrNull { it.raw == raw }
    }
}

/** One prize-shop row: iOS `GDPrizeShop.Stock`. */
data class PrizeShopStock(
    val itemId: String,
    /** Currency items per purchase. */
    val cost: Int,
    /** How many of the item one purchase gives. */
    val quantity: Int,
    /** Most you can get; null when the wiki gives no limit. */
    val limit: Int?,
    /** One of a marked group is sold each day. */
    val rotating: Boolean,
)

/** A festival shop that takes a festival currency (Golden Tags, Calico Eggs) instead of gold: iOS `GDPrizeShop`. */
data class PrizeShopRow(
    /** `"goldenTag"`, `"calicoEgg"`. */
    val id: String,
    /** The [FestivalRow.id] it belongs to. */
    val festivalId: String,
    val currencyItemId: String,
    val mode: PrizeShopMode,
    val stock: List<PrizeShopStock>,
)

/** The festival's season; null for a spelling this build does not know (a row [FestivalTables.of] drops). */
val FestivalRow.seasonOrNull: Season? get() = Season.entries.firstOrNull { it.raw == season }

/**
 * The year's festivals, by `inGameOrder` as [load] reads them (iOS `festivals()`), and the prize shops, by id (iOS
 * `prizeShops()`).
 */
class FestivalTables(
    val festivals: List<FestivalRow>,
    val prizeShops: List<PrizeShopRow> = emptyList(),
) {

    private val byId: Map<String, FestivalRow> = festivals.associateBy { it.id }

    /** The festival with [id], or null when the tables hold none (iOS `festivals.first { $0.id == id }`). */
    fun festival(id: String): FestivalRow? = byId[id]

    /** The prize shop of festival [festivalId], or null (iOS `prizeShops.first { $0.festivalID == festivalID }`). */
    fun prizeShop(festivalId: String): PrizeShopRow? = prizeShops.firstOrNull { it.festivalId == festivalId }

    companion object {
        const val PRIZE_SHOPS: String = "PrizeShops"

        /**
         * iOS `festivals()` and `prizeShops()`: `Festivals.json`'s rows that decode, by `inGameOrder`, and
         * `PrizeShops.json`'s rows with a known mode, by id. A file that cannot be read or decoded throws here (the
         * Android [GuideData] convention), where iOS reads no rows.
         */
        suspend fun load(guideData: GuideData): FestivalTables = of(
            guideData.festivals().rows,
            prizeShopsOf(guideData.typedTable(PRIZE_SHOPS, PrizeShopJson::class.java).rows),
        )

        /**
         * [rows] as iOS reads them: a row [isDecodable] refuses is dropped, the rest by `inGameOrder`; [prizeShops] as
         * given (already decoded, [prizeShopsOf]).
         */
        fun of(rows: List<FestivalRow>, prizeShops: List<PrizeShopRow> = emptyList()): FestivalTables =
            FestivalTables(rows.filter(::isDecodable).sortedBy { it.inGameOrder }, prizeShops)

        /** iOS `cachedPrizeShops`: a row with an unknown mode is dropped (`PrizeShopRow.dto` nil), the rest by id. */
        internal fun prizeShopsOf(rows: List<PrizeShopJson>): List<PrizeShopRow> =
            rows.mapNotNull(PrizeShopJson::toRow).sortedBy { it.id }

        /** iOS `FestivalRow.dto` is non-nil: a known season, every stock kind known, every bring purpose known. */
        fun isDecodable(row: FestivalRow): Boolean =
            row.seasonOrNull != null &&
                row.shopStock.all { FestivalStockKind.fromRaw(it.kind) != null } &&
                row.bringList.all { FestivalBringPurpose.fromRaw(it.purpose) != null }
    }
}

/** `PrizeShops.json` as parsed (iOS `PrizeShopRow`): the mode stays a string so an unknown one drops the row. */
internal data class PrizeShopJson(
    val id: String,
    val festivalId: String,
    val currencyItemId: String,
    val mode: String,
    val stock: List<StockJson>,
) {
    data class StockJson(val itemId: String, val cost: Int, val quantity: Int, val limit: Int?, val rotating: Boolean)

    fun toRow(): PrizeShopRow? {
        val mode = PrizeShopMode.fromRaw(mode) ?: return null
        return PrizeShopRow(
            id, festivalId, currencyItemId, mode,
            stock.map { PrizeShopStock(it.itemId, it.cost, it.quantity, it.limit, it.rotating) },
        )
    }
}
