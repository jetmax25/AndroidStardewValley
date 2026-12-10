package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * The words the Calendar screen shows: iOS `CalendarText` at `034ccf35`
 * (`Packages/CalendarFeature/Sources/CalendarFeature/CalendarText.swift:8-89`), word for word in English (the iOS
 * catalog's English values equal its keys). No enum's raw value reaches the screen: every season, weekday and kind has
 * its words here. The separator `·` is U+00B7, as iOS.
 */
object CalendarText {
    fun season(season: Season): String = when (season) {
        Season.SPRING -> "Spring"
        Season.SUMMER -> "Summer"
        Season.FALL -> "Fall"
        Season.WINTER -> "Winter"
    }

    fun weekday(weekday: FarmWeekday): String = when (weekday) {
        FarmWeekday.MONDAY -> "Monday"
        FarmWeekday.TUESDAY -> "Tuesday"
        FarmWeekday.WEDNESDAY -> "Wednesday"
        FarmWeekday.THURSDAY -> "Thursday"
        FarmWeekday.FRIDAY -> "Friday"
        FarmWeekday.SATURDAY -> "Saturday"
        FarmWeekday.SUNDAY -> "Sunday"
    }

    /** The grid's column heads, Monday first (day 1 of every season is a Monday): the weekday's first three letters. */
    fun shortWeekday(weekday: FarmWeekday): String = weekday(weekday).take(3)

    /** "Spring 4 · Thursday". */
    fun date(day: CalendarDay): String = "${season(day.season)} ${day.day} · ${weekday(day.weekday)}"

    /** "Spring · Year 1" (the year with no grouping, as iOS `String(year)`). */
    fun month(season: Season, year: Int): String = "${season(season)} · Year $year"

    /** The kind's stable English name: its filter section's key, never localized (iOS `kindKey`). */
    fun kindKey(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> "Birthdays"
        CalendarEntryKind.FESTIVAL -> "Festivals"
        CalendarEntryKind.SHOP_CLOSURE -> "Shop closures"
        CalendarEntryKind.QUEEN_OF_SAUCE -> "Queen of Sauce"
        CalendarEntryKind.BOOKSELLER -> "Bookseller"
        CalendarEntryKind.TRAVELING_CART -> "Traveling Cart"
        CalendarEntryKind.KROBUS_SPECIAL -> "Krobus"
        CalendarEntryKind.NIGHT_MARKET -> "Night Market"
        CalendarEntryKind.TODO -> "To-dos"
    }

    /** The filter sheet's section title for a kind: the kind's plural name. */
    fun kindTitle(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> "Birthdays"
        CalendarEntryKind.FESTIVAL -> "Festivals"
        CalendarEntryKind.SHOP_CLOSURE -> "Shop closures"
        CalendarEntryKind.QUEEN_OF_SAUCE -> "Queen of Sauce"
        CalendarEntryKind.BOOKSELLER -> "Bookseller"
        CalendarEntryKind.TRAVELING_CART -> "Traveling Cart"
        CalendarEntryKind.KROBUS_SPECIAL -> "Krobus"
        CalendarEntryKind.NIGHT_MARKET -> "Night Market"
        CalendarEntryKind.TODO -> "To-dos"
    }

    /**
     * The kind as a filter choice names it, "Show birthdays" / "Hide birthdays": one name per choice, so a UI test can
     * tell the nine sections' choices apart.
     */
    fun kindNoun(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> "birthdays"
        CalendarEntryKind.FESTIVAL -> "festivals"
        CalendarEntryKind.SHOP_CLOSURE -> "shop closures"
        CalendarEntryKind.TODO -> "to-dos"
        CalendarEntryKind.QUEEN_OF_SAUCE, CalendarEntryKind.BOOKSELLER, CalendarEntryKind.TRAVELING_CART,
        CalendarEntryKind.KROBUS_SPECIAL, CalendarEntryKind.NIGHT_MARKET,
        -> kindTitle(kind)
    }

    fun showChoice(kind: CalendarEntryKind): String = "Show ${kindNoun(kind)}"

    fun hideChoice(kind: CalendarEntryKind): String = "Hide ${kindNoun(kind)}"
}
