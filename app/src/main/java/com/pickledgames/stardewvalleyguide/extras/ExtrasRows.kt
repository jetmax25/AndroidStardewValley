package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.BooksellerVisitRow
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.GuideData

// ASV-256: the Books, RaccoonRequests and FishPonds tables, typed through `GuideData.typedTable`. Field names are the
// JSON's (`itemId`, not iOS's `itemID`), as in `Rows.kt`; the types and the drop rules are iOS `GDBook`,
// `GDRaccoonRequest`, `GDFishPond` (`Packages/GuideData/Sources/GuideData/GDExtras.swift` at `034ccf35`) and their
// `dto` (`PipelineRows.swift:2032-2178`).

/** iOS `GDBook.Kind`. [raw] is `Books.json`'s `kind`. */
enum class BookKind(val raw: String) {
    POWER("power"),
    SKILL("skill");

    companion object {
        fun fromRaw(raw: String): BookKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDBook.Source.Kind`. */
enum class BookSourceKind(val raw: String) {
    /** Sold by the Bookseller ([BookSource.price] is set; the days are [ExtrasTables.booksellerVisits]). */
    BOOKSELLER("bookseller"),

    /** Sold by a shop ([BookSource.shopId]). */
    SHOP("shop"),

    /** A raccoon request's reward ([BookSource.requestId], a `RaccoonRequests.json` id). */
    RACCOON_REQUEST("raccoonRequest"),
    OTHER("other");

    companion object {
        fun fromRaw(raw: String): BookSourceKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** iOS `GDBook.Source.Price.Currency`. */
enum class BookCurrency(val raw: String) {
    GOLD("gold"),
    CALICO_EGG("calicoEgg");

    companion object {
        fun fromRaw(raw: String): BookCurrency? = entries.firstOrNull { it.raw == raw }
    }
}

/** One of the 26 books (iOS `GDBook`): 19 power books, then 7 skill books. */
data class BookRow(
    /** A slug of the name (`"price-catalogue"`), persisted by [ExtrasDomains.BOOK_READ]: never an item id. */
    val id: String,
    val itemId: String,
    val name: String,
    val kind: BookKind,
    /** App-written: what reading it does. */
    val effect: String,
    /** 1…26: power books, then skill books. */
    val inGameOrder: Int,
    val sources: List<BookSource>,
)

/** One location bullet (iOS `GDBook.Source`). */
data class BookSource(
    val kind: BookSourceKind,
    /** App-written line. */
    val text: String,
    val shopId: String?,
    val requestId: String?,
    val price: BookPrice?,
    /** The first year it is offered; null when the page states none. */
    val fromYear: Int?,
)

data class BookPrice(
    val amount: Int,
    /** The top of a range; null for one price. */
    val maxAmount: Int?,
    val currency: BookCurrency,
)

/** iOS `GDRaccoonRequest.Kind`. */
enum class RaccoonRequestKind(val raw: String) {
    REQUEST("request"),

    /** "Sixth Request and Beyond": information only, no box. */
    REPEAT("repeat");

    companion object {
        fun fromRaw(raw: String): RaccoonRequestKind? = entries.firstOrNull { it.raw == raw }
    }
}

/** One of the raccoon's requests (iOS `GDRaccoonRequest`): requests 1…5, then the repeat row. */
data class RaccoonRequestRow(
    /** `"1"`…`"5"` (persisted by [ExtrasDomains.RACCOON_REQUEST]) or `"repeat"`. */
    val id: String,
    val kind: RaccoonRequestKind,
    /** 1…5; null on the repeat row. */
    val number: Int?,
    /** The `Quests.json` id request 1 waits for (`"the-giant-stump"`); null otherwise. */
    val questId: String?,
    /** App-written line on the repeat row. */
    val note: String?,
    val slots: List<RaccoonSlot>,
    /** "One of" these. */
    val rewards: List<RaccoonReward>,
    /** 1…6. */
    val inGameOrder: Int,
)

/** One thing the raccoon asks for: [choose] of [options], each [quantity] or, when null, the option's own. */
data class RaccoonSlot(
    /** App-written ("Smoked fish"). */
    val label: String,
    val choose: Int,
    val quantity: Int?,
    val options: List<RaccoonOption>,
)

data class RaccoonOption(
    /** Empty for an option given without one item ([label]). */
    val baseItemIds: List<String>,
    val label: String?,
    val quantity: Int?,
    /** The seasons it is asked in; empty = any season. */
    val seasons: List<Season>,
)

data class RaccoonReward(
    val itemIds: List<String>,
    val label: String?,
    val quantity: Int?,
)

/** One fish pond (iOS `GDFishPond`). */
data class FishPondRow(
    /** A slug of the fish name (`"goby"`), persisted by [ExtrasDomains.FISH_POND]. */
    val id: String,
    val fishItemId: String,
    val name: String,
    val legendary: Boolean,
    /** 1, 3 or 10 (legendary: 1). */
    val initialCapacity: Int,
    /** 10 (legendary: 1). */
    val maxCapacity: Int,
    /** Ascending by population; empty when the fish has no quests. */
    val gates: List<FishPondGate>,
    val produce: List<FishPondProduce>,
    val inGameOrder: Int,
) {
    /** iOS `gate(atCapacity:)`: the quest open at [capacity], if any. */
    fun gate(atCapacity: Int): FishPondGate? = gates.firstOrNull { it.population == atCapacity }
}

/** The quest that opens at [population]; the fish asks for one of [options]. */
data class FishPondGate(
    val population: Int,
    val options: List<FishPondGateOption>,
)

data class FishPondGateOption(
    val itemId: String,
    val minQuantity: Int,
    val maxQuantity: Int,
)

data class FishPondProduce(
    val itemId: String,
    val minPopulation: Int,
    val minQuantity: Int,
    val maxQuantity: Int,
    /** A legendary pond's second Roe roll, only when the first fails. */
    val fallback: Boolean,
)

/**
 * The extras tables in iOS `PipelineGuideDataLoader` order at `034ccf35` (`:650-652`, `:698-704`): books, requests and
 * ponds by `inGameOrder`; Bookseller visits spring → winter.
 */
class ExtrasTables(private val guideData: GuideData) {

    /** iOS `books()`: a row with an unknown kind, source kind or currency is dropped. */
    suspend fun books(): List<BookRow> =
        guideData.typedTable(BOOKS, BookJson::class.java).rows.mapNotNull(BookJson::toRow).sortedBy { it.inGameOrder }

    /** iOS `raccoonRequests()`: a row with an unknown kind or season is dropped. */
    suspend fun raccoonRequests(): List<RaccoonRequestRow> =
        guideData.typedTable(RACCOON_REQUESTS, RaccoonRequestJson::class.java).rows
            .mapNotNull(RaccoonRequestJson::toRow).sortedBy { it.inGameOrder }

    /** iOS `fishPonds()`: every row kept, gates sorted by population. */
    suspend fun fishPonds(): List<FishPondRow> =
        guideData.typedTable(FISH_PONDS, FishPondRow::class.java).rows
            .map { it.copy(gates = it.gates.sortedBy(FishPondGate::population)) }
            .sortedBy { it.inGameOrder }

    /** iOS `booksellerVisits()`: the existing calendar loader (S2-122), spring → winter. */
    suspend fun booksellerVisits(): List<BooksellerVisitRow> = CalendarTables(guideData).booksellerVisits()

    /** `Books.json` as parsed: kinds stay strings so an unknown one drops the row instead of failing the table. */
    internal data class BookJson(
        val id: String,
        val name: String,
        val itemId: String,
        val kind: String,
        val inGameOrder: Int,
        val effect: String,
        val sources: List<SourceJson>,
    ) {
        data class SourceJson(
            val kind: String,
            val text: String,
            val shopId: String?,
            val requestId: String?,
            val price: PriceJson?,
            val fromYear: Int?,
        ) {
            fun toSource(): BookSource? {
                val kind = BookSourceKind.fromRaw(kind) ?: return null
                val decodedPrice = price?.let {
                    BookPrice(it.amount, it.maxAmount, BookCurrency.fromRaw(it.currency) ?: return null)
                }
                return BookSource(kind, text, shopId, requestId, decodedPrice, fromYear)
            }
        }

        data class PriceJson(val amount: Int, val maxAmount: Int?, val currency: String)

        fun toRow(): BookRow? {
            val kind = BookKind.fromRaw(kind) ?: return null
            val decoded = sources.map { it.toSource() ?: return null }
            return BookRow(id, itemId, name, kind, effect, inGameOrder, decoded)
        }
    }

    /** `RaccoonRequests.json` as parsed: kind and seasons stay strings (see [BookJson]). */
    internal data class RaccoonRequestJson(
        val id: String,
        val number: Int?,
        val kind: String,
        val inGameOrder: Int,
        val questId: String?,
        val note: String?,
        val slots: List<SlotJson>,
        val rewards: List<RaccoonReward>,
    ) {
        data class SlotJson(val label: String, val quantity: Int?, val choose: Int, val options: List<OptionJson>)

        data class OptionJson(
            val seasons: List<String>,
            val baseItemIds: List<String>,
            val quantity: Int?,
            val label: String?,
        )

        fun toRow(): RaccoonRequestRow? {
            val kind = RaccoonRequestKind.fromRaw(kind) ?: return null
            val decodedSlots = slots.map { slot ->
                val options = slot.options.map { option ->
                    val seasons = option.seasons.map { raw -> Season.entries.firstOrNull { it.raw == raw } ?: return null }
                    RaccoonOption(option.baseItemIds, option.label, option.quantity, seasons)
                }
                RaccoonSlot(slot.label, slot.choose, slot.quantity, options)
            }
            return RaccoonRequestRow(id, kind, number, questId, note, decodedSlots, rewards, inGameOrder)
        }
    }

    companion object {
        const val BOOKS = "Books"
        const val RACCOON_REQUESTS = "RaccoonRequests"
        const val FISH_PONDS = "FishPonds"
    }
}
