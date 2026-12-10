package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * ASV-501: pins the words of iOS `CalendarText` at `034ccf35` (`CalendarText.swift:8-89`). iOS has no test of its own
 * for them (its model tests assert them); pinning them here lets the Calendar models rely on them.
 */
class CalendarTextTest {

    @Test
    fun theWordsAreIos() {
        // iOS `date`: "\(season) \(day) · \(weekday)"; Spring 4 is a Thursday (day 1 is a Monday). `·` is U+00B7.
        val spring4 = CalendarDay(Season.SPRING, 4, 1, emptyList())
        assertEquals(FarmWeekday.THURSDAY, spring4.weekday)
        assertEquals("Spring 4 · Thursday", CalendarText.date(spring4))
        assertEquals("Spring · Year 1", CalendarText.month(Season.SPRING, 1))
        assertEquals("Winter · Year 1234", CalendarText.month(Season.WINTER, 1234))

        assertEquals(listOf("Spring", "Summer", "Fall", "Winter"), Season.entries.map(CalendarText::season))
        assertEquals(
            listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
            FarmWeekday.entries.map(CalendarText::weekday),
        )
        assertEquals("Mon", CalendarText.shortWeekday(FarmWeekday.MONDAY))
        assertEquals(
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
            FarmWeekday.entries.map(CalendarText::shortWeekday),
        )

        assertEquals("To-dos", CalendarText.kindTitle(CalendarEntryKind.TODO))
        // `CalendarText.swift:47-89`, in `CalendarEntryKind` order.
        val titles = listOf(
            "Birthdays", "Festivals", "Shop closures", "Queen of Sauce", "Bookseller", "Traveling Cart", "Krobus",
            "Night Market", "To-dos",
        )
        val nouns = listOf(
            "birthdays", "festivals", "shop closures", "Queen of Sauce", "Bookseller", "Traveling Cart", "Krobus",
            "Night Market", "to-dos",
        )
        assertEquals(titles, CalendarEntryKind.entries.map(CalendarText::kindTitle))
        assertEquals(titles, CalendarEntryKind.entries.map(CalendarText::kindKey))
        assertEquals(nouns, CalendarEntryKind.entries.map(CalendarText::kindNoun))
        assertEquals(nouns.map { "Show $it" }, CalendarEntryKind.entries.map(CalendarText::showChoice))
        assertEquals(nouns.map { "Hide $it" }, CalendarEntryKind.entries.map(CalendarText::hideChoice))
        assertEquals("Show birthdays", CalendarText.showChoice(CalendarEntryKind.BIRTHDAY))
        assertEquals("Hide to-dos", CalendarText.hideChoice(CalendarEntryKind.TODO))
    }
}
