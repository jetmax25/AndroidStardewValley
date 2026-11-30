package com.pickledgames.stardewvalleyguide.farm

/**
 * A day on the farm calendar: [day] 1…28 of [season] in [year] (from 1). A port of iOS `FarmDate` at `034ccf35`
 * (`Packages/FarmCalc/Sources/FarmCalc/FarmDate.swift`), the cross-sprint date type (ASV-161): a year is four 28-day
 * seasons, spring first, and dates order by [absoluteDay].
 *
 * Fields are in iOS order (`day`, `season`, `year`); call it with named arguments. Out-of-range values throw, as the
 * iOS preconditions trap: [day] must be 1…28 and [year] at least 1.
 */
data class FarmDate(val day: Int, val season: Season, val year: Int = 1) : Comparable<FarmDate> {

    /**
     * The date [absoluteDay] days after spring 1 of year 1 (0 is spring 1, year 1): iOS `FarmDate(absoluteDay:)`.
     * Throws for a negative day.
     */
    constructor(absoluteDay: Int) : this(
            day = checkedAbsolute(absoluteDay) % DAYS_PER_YEAR % DAYS_PER_SEASON + 1,
            season = Season.entries[absoluteDay % DAYS_PER_YEAR / DAYS_PER_SEASON],
            year = absoluteDay / DAYS_PER_YEAR + 1
    )

    init {
        require(day in 1..DAYS_PER_SEASON) { "FarmDate day $day is outside 1…28" }
        require(year >= 1) { "FarmDate year $year is before year 1" }
    }

    /** Days since spring 1 of year 1 (spring 1, year 1 is 0). */
    val absoluteDay: Int
        get() = (year - 1) * DAYS_PER_YEAR + season.ordinal * DAYS_PER_SEASON + (day - 1)

    /**
     * The day of the week ([FarmWeekday], ASV-160): day 1 of every season is a Monday. [day] is never 0 here (the
     * constructor checks it), so [FarmWeekday.ofDay] cannot throw.
     */
    val weekday: FarmWeekday
        get() = FarmWeekday.ofDay(day)

    /** This date moved by [days] (negative moves back; never before spring 1, year 1, which throws). */
    fun adding(days: Int): FarmDate = FarmDate(absoluteDay + days)

    /** Days from this date to [other] (negative when [other] is earlier). */
    fun daysUntil(other: FarmDate): Int = other.absoluteDay - absoluteDay

    /** Day 1 of this date's season. */
    val startOfSeason: FarmDate
        get() = FarmDate(day = 1, season = season, year = year)

    override fun compareTo(other: FarmDate): Int = absoluteDay.compareTo(other.absoluteDay)

    /** iOS `description`: `"spring 1, year 1"`. */
    override fun toString(): String = "${season.raw} $day, year $year"

    companion object {
        const val DAYS_PER_SEASON = 28
        val DAYS_PER_YEAR = DAYS_PER_SEASON * Season.entries.size

        /** The farm's own date. The context is clamped first, as `FarmStore` stores it. */
        fun of(context: FarmContext): FarmDate {
            val c = context.clamped()
            return FarmDate(day = c.day, season = c.season, year = c.year)
        }

        private fun checkedAbsolute(absoluteDay: Int): Int {
            require(absoluteDay >= 0) { "FarmDate absolute day $absoluteDay is before spring 1, year 1" }
            return absoluteDay
        }
    }
}

