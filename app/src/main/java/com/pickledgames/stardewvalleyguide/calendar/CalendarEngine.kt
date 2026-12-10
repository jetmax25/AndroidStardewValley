package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.advancedOneDay
import com.pickledgames.stardewvalleyguide.guidedata.BooksellerVisitRow
import com.pickledgames.stardewvalleyguide.guidedata.CalendarTables
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.QueenOfSauceRow
import com.pickledgames.stardewvalleyguide.guidedata.QueenOfSauceRulesRow
import com.pickledgames.stardewvalleyguide.guidedata.RecurringEventRow
import com.pickledgames.stardewvalleyguide.guidedata.ShopClosureRow
import com.pickledgames.stardewvalleyguide.guidedata.VillagerRow

/**
 * The season calendar: a port of iOS `CalendarEngine` at `034ccf35`
 * (`Packages/CalendarFeature/Sources/CalendarFeature/CalendarEngine.swift`). Pure and deterministic: tables in, days
 * out. Which weekdays the Traveling Cart and Krobus come, the Night Market's dates, shop days off and the Queen of
 * Sauce's rerun weekday are all rows.
 *
 * Rules the tables leave to the engine (as iOS):
 * - **Queen of Sauce year.** Farm year `y` airs the rows of schedule year `(y - 1) % scheduleYears + 1`; with no
 *   rules row, rows are matched on the farm year itself.
 * - **Reruns** fall on `rerunWeekday` once an earlier Sunday airing exists in the farm's history: never before the
 *   first airing of year 1, always from year 2. A rerun names no recipe.
 * - **Bookseller** days are the season's possible days; they do not depend on the year.
 * - **Shop closures** combine weekly days off, festivals with `shopsClosed` for shops with `closedOnFestivals`, and
 *   dated extra closures, once per shop per day, in the order of [shopClosures]. Conditions in a shop's `note` are not
 *   evaluated.
 * - Recurring events of kind `other` are never shown.
 *
 * A row with an unknown season, weekday or kind is dropped, as the iOS row decoders' `dto` is nil for it. The weekday
 * is always [FarmDate.weekday]; days advance with [advancedOneDay].
 */
class CalendarEngine(
    villagers: List<VillagerRow>,
    festivals: List<FestivalRow>,
    airings: List<QueenOfSauceRow>,
    rules: QueenOfSauceRulesRow?,
    bookseller: List<BooksellerVisitRow>,
    recurring: List<RecurringEventRow>,
    closures: List<ShopClosureRow>,
) {
    private val birthdays: List<Birthday> = villagers.mapNotNull { villager ->
        val birthday = villager.birthday ?: return@mapNotNull null
        val season = seasonOf(birthday.season) ?: return@mapNotNull null
        Birthday(villager.name, season, birthday.day)
    }

    private val festivals: List<Festival> = festivals.filter(::isDecodable)
        .sortedBy { it.inGameOrder }
        .map { Festival(it.id, seasonOf(it.season)!!, it.days, it.shopsClosed) }

    private val airings: List<Airing> = airings.mapNotNull { row ->
        seasonOf(row.season)?.let { Airing(row.year, it, row.day, row.recipeItemId) }
    }

    private val rules: Rules? = rules?.let { row ->
        FarmWeekday.fromRaw(row.rerunWeekday)?.let { Rules(it, row.scheduleYears) }
    }

    private val bookseller: List<Visit> = bookseller.mapNotNull { row ->
        seasonOf(row.season)?.let { Visit(it, row.days) }
    }

    private val recurring: List<Recurring> = recurring.mapNotNull { row ->
        val kind = RecurringKind.fromRaw(row.kind) ?: return@mapNotNull null
        val weekdays = weekdaysOf(row.weekdays) ?: return@mapNotNull null
        val season = row.season?.let { seasonOf(it) ?: return@mapNotNull null }
        Recurring(kind, weekdays, season, row.days)
    }

    private val closures: List<Closure> = closures.mapNotNull { row ->
        val weekdays = weekdaysOf(row.closedWeekdays) ?: return@mapNotNull null
        val extra = row.extraClosures.map { closure ->
            val season = seasonOf(closure.season) ?: return@mapNotNull null
            season to closure.day
        }
        Closure(row.shopName, weekdays, row.closedOnFestivals, extra)
    }

    // Days: each takes [CalendarFilters] (all on by default), applied last as iOS `:54-75`; [next] takes none

    /** The 28 days of [season] in farm year [year], day 1 first. */
    fun month(season: Season, year: Int, filters: CalendarFilters = CalendarFilters()): List<CalendarDay> =
        (1..DAYS_PER_SEASON).map { day(season, it, year, filters) }

    /** One day; [day] is clamped to 1-28 and [year] to at least 1, as `FarmContext` does. */
    fun day(season: Season, day: Int, year: Int, filters: CalendarFilters = CalendarFilters()): CalendarDay =
        day(CalendarDay.context(season, day, year), filters)

    /** The date [context] is on. */
    fun day(context: FarmContext, filters: CalendarFilters = CalendarFilters()): CalendarDay {
        val c = context.clamped()
        return filters.apply(CalendarDay(c.season, c.day, c.year, entries(c)))
    }

    /**
     * The [count] days after [after]'s day (tomorrow first), crossing seasons and years; [after] is not included.
     * [after] is clamped first, as [day] does.
     */
    fun days(after: FarmContext, count: Int, filters: CalendarFilters = CalendarFilters()): List<CalendarDay> {
        val result = ArrayList<CalendarDay>()
        var current = after.clamped()
        repeat(count.coerceAtLeast(0)) {
            current = current.advancedOneDay()
            result.add(day(current, filters))
        }
        return result
    }

    /**
     * The first day after [after]'s day with an entry of [kind], looking ahead a full Queen of Sauce cycle plus a
     * year (every kind recurs within that); null when the tables never produce [kind]. [after] is clamped first, as
     * [day] does. Takes no filters: it names its kind, and the day it returns keeps all its entries (iOS).
     */
    fun next(kind: CalendarEntryKind, after: FarmContext): CalendarDay? {
        val cycleYears = maxOf(rules?.scheduleYears ?: 1, 1) + 1
        var current = after.clamped()
        repeat(cycleYears * Season.entries.size * DAYS_PER_SEASON) {
            current = current.advancedOneDay()
            val candidate = day(current)
            if (candidate.entriesOf(kind).isNotEmpty()) return candidate
        }
        return null
    }

    // Entries

    private fun entries(context: FarmContext): List<CalendarEntry> {
        val season = context.season
        val dayNumber = context.day
        val year = context.year
        val weekday = FarmDate.of(context).weekday
        val result = ArrayList<CalendarEntry>()

        birthdays.filter { it.season == season && it.day == dayNumber }
            .mapTo(result) { CalendarEntry.Birthday(it.villagerId) }

        val festivalsToday = festivals.filter { it.season == season && dayNumber in it.days }
        festivalsToday.mapTo(result) { CalendarEntry.Festival(it.id) }

        val shopsShutForFestival = festivalsToday.any { it.shopsClosed }
        closures.filter { shop ->
            weekday in shop.closedWeekdays ||
                (shopsShutForFestival && shop.closedOnFestivals) ||
                shop.extraClosures.any { (s, d) -> s == season && d == dayNumber }
        }.mapTo(result) { CalendarEntry.ShopClosure(it.shopName) }

        result += queenOfSauceEntries(season, dayNumber, year, weekday)

        if (bookseller.any { it.season == season && dayNumber in it.days }) result += CalendarEntry.Bookseller

        for (kind in RecurringKind.SHOWN) {
            if (recurring.any { it.kind == kind && it.occurs(season, dayNumber, weekday) }) result += kind.entry!!
        }
        return result
    }

    private fun scheduleYear(year: Int): Int {
        val years = rules?.scheduleYears
        if (years == null || years <= 0) return year
        return (year - 1) % years + 1
    }

    private fun queenOfSauceEntries(season: Season, day: Int, year: Int, weekday: FarmWeekday): List<CalendarEntry> {
        val scheduled = scheduleYear(year)
        val result: MutableList<CalendarEntry> = airings
            .filter { it.year == scheduled && it.season == season && it.day == day }
            .mapTo(ArrayList()) { CalendarEntry.QueenOfSauce(it.recipeItemId, isRerun = false) }
        if (rules != null && rules.rerunWeekday == weekday && hasEarlierAiring(season, day, year)) {
            result += CalendarEntry.QueenOfSauce(recipeItemId = null, isRerun = true)
        }
        return result
    }

    /** Whether some airing came before this date in a farm's history. */
    private fun hasEarlierAiring(season: Season, day: Int, year: Int): Boolean {
        if (year > 1) return airings.isNotEmpty()
        return airings.any {
            it.year == 1 && (it.season.ordinal < season.ordinal || (it.season == season && it.day < day))
        }
    }

    // Decoded rows

    private data class Birthday(val villagerId: String, val season: Season, val day: Int)
    private data class Festival(val id: String, val season: Season, val days: List<Int>, val shopsClosed: Boolean)
    private data class Airing(val year: Int, val season: Season, val day: Int, val recipeItemId: String)
    private data class Rules(val rerunWeekday: FarmWeekday, val scheduleYears: Int)
    private data class Visit(val season: Season, val days: List<Int>)
    private data class Closure(
        val shopName: String,
        val closedWeekdays: List<FarmWeekday>,
        val closedOnFestivals: Boolean,
        val extraClosures: List<Pair<Season, Int>>,
    )

    private data class Recurring(
        val kind: RecurringKind,
        val weekdays: List<FarmWeekday>,
        val season: Season?,
        val days: List<Int>,
    ) {
        /**
         * A weekday event (no season) recurs on its weekdays all year; a dated event on its days of its season. A row
         * with both a season and weekdays recurs on those weekdays of that season only.
         */
        fun occurs(season: Season, day: Int, weekday: FarmWeekday): Boolean {
            if (this.season != null && this.season != season) return false
            return weekday in weekdays || (this.season != null && day in days)
        }
    }

    /** iOS `GDRecurringEvent.Kind`; [entry] is null for `other`, which is never shown. */
    private enum class RecurringKind(val raw: String, val entry: CalendarEntry?) {
        TRAVELING_CART("travelingCart", CalendarEntry.TravelingCart),
        KROBUS_SPECIAL("krobusSpecial", CalendarEntry.KrobusSpecial),
        NIGHT_MARKET("nightMarket", CalendarEntry.NightMarket),
        OTHER("other", null);

        companion object {
            val SHOWN = listOf(TRAVELING_CART, KROBUS_SPECIAL, NIGHT_MARKET)
            fun fromRaw(raw: String): RecurringKind? = entries.firstOrNull { it.raw == raw }
        }
    }

    companion object {
        const val DAYS_PER_SEASON = FarmDate.DAYS_PER_SEASON

        /** The engine over the generated content tables. */
        suspend fun from(guideData: GuideData): CalendarEngine {
            val tables = CalendarTables(guideData)
            return CalendarEngine(
                villagers = guideData.villagers().rows,
                festivals = guideData.festivals().rows,
                airings = tables.queenOfSauce(),
                rules = tables.queenOfSauceRules(),
                bookseller = tables.booksellerVisits(),
                recurring = tables.recurringEvents(),
                closures = tables.shopClosures(),
            )
        }

        private fun seasonOf(raw: String?): Season? = Season.entries.firstOrNull { it.raw == raw }

        /** As iOS `decodeWeekdays`: null when any spelling is unknown, which drops the row. */
        private fun weekdaysOf(raw: List<String>): List<FarmWeekday>? {
            val days = raw.mapNotNull(FarmWeekday::fromRaw)
            return if (days.size == raw.size) days else null
        }

        /** iOS `FestivalRow.dto`: an unknown season, shop-stock kind or bring-list purpose drops the festival. */
        private fun isDecodable(row: FestivalRow): Boolean =
            seasonOf(row.season) != null &&
                row.shopStock.all { it.kind in FESTIVAL_STOCK_KINDS } &&
                row.bringList.all { it.purpose in FESTIVAL_BRING_PURPOSES }

        private val FESTIVAL_STOCK_KINDS = setOf("item", "recipe")
        private val FESTIVAL_BRING_PURPOSES = setOf("eggHunt", "luauSoup", "grangeDisplay", "other")
    }
}
