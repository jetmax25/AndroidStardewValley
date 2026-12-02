package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.sortedInGameOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** ASV-164: iOS GuideData's `sortedByCalendar` (`Primitives.swift:104`) and `sortedInGameOrder` (`ItemGraph.swift:36`). */
class CalendarSortTest {

    @Test
    fun calendarOrderRunsSpringOneToWinterTwentyEight() {
        assertEquals(1, StardewDate(Season.SPRING, 1).calendarOrder)
        assertEquals(328, StardewDate(Season.WINTER, 28).calendarOrder)
        assertEquals("Fall 13", StardewDate(Season.FALL, 13).display)
    }

    @Test
    fun aBirthdayWithNoOrAnUnknownSeasonHasNoDate() {
        assertEquals(StardewDate(Season.SUMMER, 2), StardewDate.of(Birthday("summer", 2)))
        assertNull(StardewDate.of(null))
        assertNull(StardewDate.of(Birthday(null, 2)))
        assertNull(StardewDate.of(Birthday("monsoon", 2)))
    }

    @Test
    fun sortedByCalendarKeepsTiesInOrderAndPutsNoDateLastInOrder() {
        val rows = listOf(
            "none1" to null,
            "fall13" to StardewDate(Season.FALL, 13),
            "sam" to StardewDate(Season.SUMMER, 13),
            "alex" to StardewDate(Season.SUMMER, 13),
            "none2" to null,
            "spring4" to StardewDate(Season.SPRING, 4),
        )
        assertEquals(
            listOf("spring4", "sam", "alex", "fall13", "none1", "none2"),
            rows.sortedByCalendar { it.second }.map { it.first },
        )
    }

    @Test
    fun sortedInGameOrderNumbersFirstThenUnnumberedAToZ() {
        val rows = listOf(
            "Stardrop Tea" to "(UNSOURCED)StardropTea",
            "Pumpkin" to "(O)276",
            "Parsnip High Quality" to "(O)24",
            "Amethyst" to "(O)66",
            "Lost Book" to null,
            "All Tackle" to "(SVG)AllTackle",
            "Parsnip" to "(O)24",
        )
        assertEquals(
            listOf("Parsnip", "Parsnip High Quality", "Amethyst", "Pumpkin", "All Tackle", "Lost Book", "Stardrop Tea"),
            rows.sortedInGameOrder(id = { it.second }, name = { it.first }).map { it.first },
        )
    }
}
