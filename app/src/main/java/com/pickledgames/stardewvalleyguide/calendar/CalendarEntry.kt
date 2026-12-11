package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * The kinds of thing the season calendar shows, in display order: iOS `CalendarEntryKind` at `034ccf35`
 * (`Packages/CalendarFeature/Sources/CalendarFeature/CalendarEntry.swift`). [raw] is the iOS `rawValue`, the `<kind>`
 * of a filter's `filter.<kind>` extras key ([CalendarFilters]): persisted, so never change one.
 *
 * [TODO] comes last (iOS SVG-414, new key `filter.todo`). Its entries are the farm's to-dos due that day, which the
 * screen's model adds; the engine, which reads only the tables, never makes one ([ENGINE_KINDS]).
 */
enum class CalendarEntryKind(val raw: String) {
    BIRTHDAY("birthday"),
    FESTIVAL("festival"),
    SHOP_CLOSURE("shopClosure"),
    QUEEN_OF_SAUCE("queenOfSauce"),
    BOOKSELLER("bookseller"),
    TRAVELING_CART("travelingCart"),
    KROBUS_SPECIAL("krobusSpecial"),
    NIGHT_MARKET("nightMarket"),
    TODO("todo"),
    ;

    companion object {
        /** The kinds [CalendarEngine] makes from the tables: every kind but [TODO] (iOS `engineKinds`). */
        val ENGINE_KINDS: List<CalendarEntryKind> = entries.filter { it != TODO }
    }
}

/** One of the farm's to-dos due on a day (iOS `CalendarTodo`): its [id] in the to-do store and its [title]. */
data class CalendarTodo(val id: String, val title: String)

/** One thing on one calendar day (iOS `CalendarEntry`). */
sealed interface CalendarEntry {
    val kind: CalendarEntryKind

    /** [villagerId] is the villager's name, as iOS `GDVillager.id`. */
    data class Birthday(val villagerId: String) : CalendarEntry {
        override val kind get() = CalendarEntryKind.BIRTHDAY
    }

    /** [festivalId] is `FestivalRow.id`. */
    data class Festival(val festivalId: String) : CalendarEntry {
        override val kind get() = CalendarEntryKind.FESTIVAL
    }

    /** [shopName] is `ShopClosureRow.shopName`; at most one per shop per day, whatever the reasons. */
    data class ShopClosure(val shopName: String) : CalendarEntry {
        override val kind get() = CalendarEntryKind.SHOP_CLOSURE
    }

    /** A Sunday airing names its recipe's item id; a rerun ([isRerun]) names none. */
    data class QueenOfSauce(val recipeItemId: String?, val isRerun: Boolean) : CalendarEntry {
        override val kind get() = CalendarEntryKind.QUEEN_OF_SAUCE
    }

    /** A day the Bookseller may visit: the data lists each season's possible days, so no day is certain. */
    data object Bookseller : CalendarEntry {
        override val kind get() = CalendarEntryKind.BOOKSELLER
    }

    data object TravelingCart : CalendarEntry {
        override val kind get() = CalendarEntryKind.TRAVELING_CART
    }

    data object KrobusSpecial : CalendarEntry {
        override val kind get() = CalendarEntryKind.KROBUS_SPECIAL
    }

    data object NightMarket : CalendarEntry {
        override val kind get() = CalendarEntryKind.NIGHT_MARKET
    }

    /**
     * A to-do of the farm due that day (iOS `case todo(id:title:)`, SVG-414): [id] is its id in the to-do store. Only
     * the screen's model adds one ([CalendarModel], from `todosDue`); the engine never makes one.
     */
    data class Todo(val id: String, val title: String) : CalendarEntry {
        override val kind get() = CalendarEntryKind.TODO
    }
}

/** One day of a season, with its entries ordered by [CalendarEntryKind], then by table order (iOS `CalendarDay`). */
data class CalendarDay(
    val season: Season,
    val day: Int,
    val year: Int,
    val entries: List<CalendarEntry>,
) {
    /** The farm date this day is, so weekday and day-advance rules stay the farm's. */
    val farmContext: FarmContext
        get() = context(season, day, year)

    /** [FarmDate.weekday]: day 1 of every season is a Monday. */
    val weekday: FarmWeekday
        get() = FarmDate.of(farmContext).weekday

    fun entriesOf(kind: CalendarEntryKind): List<CalendarEntry> = entries.filter { it.kind == kind }

    companion object {
        /** A new-farm context on this date, clamped as `FarmContext` is (day 1-28, year at least 1). */
        internal fun context(season: Season, day: Int, year: Int): FarmContext =
            FarmContext.NEW_FARM_DEFAULT.copy(season = season, day = day, year = year).clamped()
    }
}
