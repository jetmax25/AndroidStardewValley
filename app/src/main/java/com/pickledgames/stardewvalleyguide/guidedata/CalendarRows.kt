package com.pickledgames.stardewvalleyguide.guidedata

import com.pickledgames.stardewvalleyguide.farm.Season

// ASV-122: the recurring calendar tables (`QueenOfSauce`, `QueenOfSauceRules`, `BooksellerVisits`,
// `RecurringEvents`, `ShopClosures`), typed through `GuideData.typedTable`. Field names and nullability mirror the
// iOS decoders at `034ccf35` (`Packages/GuideData/Sources/GuideData/PipelineRows.swift:1085-1183`). Seasons, weekdays
// and kinds stay strings, as in `Rows.kt`: `CalendarEngine` drops a row with an unknown one, as the iOS `dto` does.

/** A new recipe the Queen of Sauce teaches on a Sunday (iOS `QueenOfSauceRow`). */
data class QueenOfSauceRow(
    /** `"qos-y<year>-<season>-<day>"`. */
    val id: String,
    /** The schedule year, 1 or 2; it repeats every [QueenOfSauceRulesRow.scheduleYears] years. */
    val year: Int,
    val season: String,
    /** Day of the season, 1-28 (always a Sunday). */
    val day: Int,
    /** The dish's item id, as the Recipes table keys it. */
    val recipeItemId: String,
)

/** How the Queen of Sauce reruns old recipes (iOS `QueenOfSauceRulesRow`); the table has one row. */
data class QueenOfSauceRulesRow(
    val id: String,
    val rerunWeekday: String,
    /** True: the rerun is a random earlier recipe, so the app names none. */
    val rerunIsRandom: Boolean,
    /** Farm year `y` airs schedule year `(y - 1) % scheduleYears + 1`. */
    val scheduleYears: Int,
    val note: String,
)

/** The days the Bookseller may visit in a season (iOS `BooksellerVisitRow`). */
data class BooksellerVisitRow(
    val id: String,
    val season: String,
    /** The possible visit days, ascending, 1-28. */
    val days: List<Int>,
    /** How many of [days] the Bookseller actually comes. */
    val visitsPerSeason: Int,
    val datesVaryByYear: Boolean,
)

/** Something that comes back on fixed weekdays, or on fixed days of one season (iOS `RecurringEventRow`). */
data class RecurringEventRow(
    /** `"traveling-cart"`, `"krobus-special"`, `"night-market"`. */
    val id: String,
    /** `travelingCart`, `krobusSpecial`, `nightMarket` or `other`. */
    val kind: String,
    /** Empty for a dated event. */
    val weekdays: List<String>,
    /** The season of a dated event; null for a weekday event. */
    val season: String?,
    /** The days of [season] (1-28); empty for a weekday event. */
    val days: List<Int>,
    /** The one item the event is about (Krobus's Friday item); null otherwise. */
    val itemId: String?,
    val note: String,
)

/** When a shop is shut (iOS `ShopClosureRow`). */
data class ShopClosureRow(
    /** The shop name's slug (`"pierres-general-store"`). */
    val id: String,
    val shopName: String,
    /** Weekly days off. A condition on one is in [note]. */
    val closedWeekdays: List<String>,
    /** Shut on every festival day whose `FestivalRow.shopsClosed` is true. */
    val closedOnFestivals: Boolean,
    val extraClosures: List<ShopExtraClosure>,
    val note: String?,
)

/** A dated closure: a villager's check-up, a festival the shop closes for, a short day. */
data class ShopExtraClosure(
    val season: String,
    val day: Int,
    val note: String,
)

/**
 * The five calendar tables, loaded with [GuideData.typedTable] in the order iOS `PipelineGuideDataLoader` keeps them
 * at `034ccf35` (`PipelineGuideDataLoader.swift:644-656`).
 */
class CalendarTables(private val guideData: GuideData) {

    /** Schedule order: year, season, day. */
    suspend fun queenOfSauce(): List<QueenOfSauceRow> =
        guideData.typedTable(QUEEN_OF_SAUCE, QueenOfSauceRow::class.java).rows
            .sortedWith(compareBy({ it.year }, { seasonIndex(it.season) }, { it.day }))

    /** The table's first row; null when it has none. */
    suspend fun queenOfSauceRules(): QueenOfSauceRulesRow? =
        guideData.typedTable(QUEEN_OF_SAUCE_RULES, QueenOfSauceRulesRow::class.java).rows.firstOrNull()

    /** Season order. */
    suspend fun booksellerVisits(): List<BooksellerVisitRow> =
        guideData.typedTable(BOOKSELLER_VISITS, BooksellerVisitRow::class.java).rows.sortedBy { seasonIndex(it.season) }

    /** By id. */
    suspend fun recurringEvents(): List<RecurringEventRow> =
        guideData.typedTable(RECURRING_EVENTS, RecurringEventRow::class.java).rows.sortedBy { it.id }

    /** By id: the calendar lists a day's closed shops in this order. */
    suspend fun shopClosures(): List<ShopClosureRow> =
        guideData.typedTable(SHOP_CLOSURES, ShopClosureRow::class.java).rows.sortedBy { it.id }

    companion object {
        const val QUEEN_OF_SAUCE = "QueenOfSauce"
        const val QUEEN_OF_SAUCE_RULES = "QueenOfSauceRules"
        const val BOOKSELLER_VISITS = "BooksellerVisits"
        const val RECURRING_EVENTS = "RecurringEvents"
        const val SHOP_CLOSURES = "ShopClosures"

        /** iOS `seasonIndex` (unknown seasons sort first; their rows are dropped by the engine anyway). */
        private fun seasonIndex(raw: String): Int =
            Season.entries.indexOfFirst { it.raw == raw }.coerceAtLeast(0)
    }
}
