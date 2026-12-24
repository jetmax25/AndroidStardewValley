package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/**
 * The words the Calendar screen shows: iOS `CalendarText` at `034ccf35`
 * (`Packages/CalendarFeature/Sources/CalendarFeature/CalendarText.swift:8-89`), word for word in English (the iOS
 * catalog's English values equal its keys). No enum's raw value reaches the screen: every season, weekday and kind has
 * its words here. The separator `·` is U+00B7, as iOS.
 */
object CalendarText {
    fun season(season: Season): String = when (season) {
        Season.SPRING -> tr("Spring")
        Season.SUMMER -> tr("Summer")
        Season.FALL -> tr("Fall")
        Season.WINTER -> tr("Winter")
    }

    fun weekday(weekday: FarmWeekday): String = when (weekday) {
        FarmWeekday.MONDAY -> tr("Monday")
        FarmWeekday.TUESDAY -> tr("Tuesday")
        FarmWeekday.WEDNESDAY -> tr("Wednesday")
        FarmWeekday.THURSDAY -> tr("Thursday")
        FarmWeekday.FRIDAY -> tr("Friday")
        FarmWeekday.SATURDAY -> tr("Saturday")
        FarmWeekday.SUNDAY -> tr("Sunday")
    }

    /** The grid's column heads, Monday first (day 1 of every season is a Monday): the weekday's first three letters. */
    fun shortWeekday(weekday: FarmWeekday): String = weekday(weekday).take(3)

    /** "Spring 4 · Thursday". */
    fun date(day: CalendarDay): String = "${season(day.season)} ${day.day} · ${weekday(day.weekday)}"

    /** "Spring · Year 1" (the year with no grouping, as iOS `String(year)`). */
    fun month(season: Season, year: Int): String = tr("%@ · Year %@", season(season), year)

    /** The kind's stable English name: its filter section's key, never localized (iOS `kindKey`). */
    fun kindKey(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> L("Birthdays")
        CalendarEntryKind.FESTIVAL -> L("Festivals")
        CalendarEntryKind.SHOP_CLOSURE -> L("Shop closures")
        CalendarEntryKind.QUEEN_OF_SAUCE -> L("Queen of Sauce")
        CalendarEntryKind.BOOKSELLER -> L("Bookseller")
        CalendarEntryKind.TRAVELING_CART -> L("Traveling Cart")
        CalendarEntryKind.KROBUS_SPECIAL -> "Krobus"
        CalendarEntryKind.NIGHT_MARKET -> L("Night Market")
        CalendarEntryKind.TODO -> L("To-dos")
    }

    /** The filter sheet's section title for a kind: the kind's plural name. */
    fun kindTitle(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> tr("Birthdays")
        CalendarEntryKind.FESTIVAL -> tr("Festivals")
        CalendarEntryKind.SHOP_CLOSURE -> tr("Shop closures")
        CalendarEntryKind.QUEEN_OF_SAUCE -> tr("Queen of Sauce")
        CalendarEntryKind.BOOKSELLER -> tr("Bookseller")
        CalendarEntryKind.TRAVELING_CART -> tr("Traveling Cart")
        CalendarEntryKind.KROBUS_SPECIAL -> "Krobus"
        CalendarEntryKind.NIGHT_MARKET -> tr("Night Market")
        CalendarEntryKind.TODO -> tr("To-dos")
    }

    /**
     * The kind as a filter choice names it, "Show birthdays" / "Hide birthdays": one name per choice, so a UI test can
     * tell the nine sections' choices apart.
     */
    fun kindNoun(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.BIRTHDAY -> tr("birthdays")
        CalendarEntryKind.FESTIVAL -> tr("festivals")
        CalendarEntryKind.SHOP_CLOSURE -> tr("shop closures")
        CalendarEntryKind.TODO -> tr("to-dos")
        CalendarEntryKind.QUEEN_OF_SAUCE, CalendarEntryKind.BOOKSELLER, CalendarEntryKind.TRAVELING_CART,
        CalendarEntryKind.KROBUS_SPECIAL, CalendarEntryKind.NIGHT_MARKET,
        -> kindTitle(kind)
    }

    fun showChoice(kind: CalendarEntryKind): String = trc("CalendarFeature", "Show %@", kindNoun(kind))

    fun hideChoice(kind: CalendarEntryKind): String = tr("Hide %@", kindNoun(kind))
}
