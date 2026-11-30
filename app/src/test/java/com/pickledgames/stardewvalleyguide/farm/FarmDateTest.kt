package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.villagers.FriendshipRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [FarmDate] (ASV-161): a port of iOS `FarmDateTests` at `034ccf35`
 * (`Packages/FarmCalc/Tests/FarmCalcTests/FarmDateTests.swift`: `testAddingDaysCrossesSeasonsAndYears`,
 * `testAbsoluteDayRoundTripsAndOrders`), plus the ticket's absolute days, the weekday, the range checks, and the gift
 * week changing exactly on a Sunday.
 */
class FarmDateTest {

    @Test
    fun addingDaysCrossesSeasonsAndYears() {
        // iOS testAddingDaysCrossesSeasonsAndYears
        val spring27 = FarmDate(day = 27, season = Season.SPRING)
        assertEquals(FarmDate(day = 28, season = Season.SPRING), spring27.adding(1))
        assertEquals(FarmDate(day = 1, season = Season.SUMMER), spring27.adding(2))
        assertEquals(FarmDate(day = 1, season = Season.SPRING, year = 2), FarmDate(day = 28, season = Season.WINTER).adding(1))
        assertEquals(FarmDate(day = 28, season = Season.SPRING, year = 2), FarmDate(day = 1, season = Season.SUMMER, year = 2).adding(-1))
        assertEquals(FarmDate(day = 5, season = Season.FALL, year = 2), FarmDate(day = 5, season = Season.FALL).adding(112))
    }

    @Test
    fun absoluteDayRoundTripsAndOrders() {
        // iOS testAbsoluteDayRoundTripsAndOrders
        for (absolute in listOf(0, 27, 28, 111, 112, 300)) {
            assertEquals(absolute, FarmDate(absolute).absoluteDay)
        }
        assertEquals(0, FarmDate(day = 1, season = Season.SPRING).absoluteDay)
        assertEquals(112 + 56, FarmDate(day = 1, season = Season.FALL, year = 2).absoluteDay)
        assertTrue(FarmDate(day = 28, season = Season.SPRING) < FarmDate(day = 1, season = Season.SUMMER))
        assertTrue(FarmDate(day = 28, season = Season.WINTER) < FarmDate(day = 1, season = Season.SPRING, year = 2))
        assertEquals(11, FarmDate(day = 20, season = Season.SUMMER).daysUntil(FarmDate(day = 3, season = Season.FALL)))
        assertEquals(FarmDate(day = 1, season = Season.SUMMER), FarmDate(day = 20, season = Season.SUMMER).startOfSeason)
    }

    @Test
    fun ticketAbsoluteDays() {
        assertEquals(0, FarmDate(day = 1, season = Season.SPRING, year = 1).absoluteDay)
        assertEquals(111, FarmDate(day = 28, season = Season.WINTER, year = 1).absoluteDay)
        assertEquals(112, FarmDate(day = 1, season = Season.SPRING, year = 2).absoluteDay)
        assertEquals(FarmDate(day = 28, season = Season.WINTER, year = 1), FarmDate(absoluteDay = 111))
        assertEquals(FarmDate(day = 1, season = Season.SPRING, year = 2), FarmDate(absoluteDay = 112))
    }

    @Test
    fun giftWeekChangesExactlyOnASunday() {
        // Two years, every day: the gift week moves on day d exactly when FarmDate(d) is a Sunday (days 7/14/21/28).
        for (d in 1 until 2 * 112) {
            val sunday = FarmDate(d).weekday == FarmWeekday.SUNDAY
            val changed = FriendshipRules.giftWeek(d) != FriendshipRules.giftWeek(d - 1)
            assertEquals("absolute day $d (${FarmDate(d)})", sunday, changed)
            assertEquals(sunday, FriendshipRules.isSunday(d))
        }
    }

    @Test
    fun weekdayOfContextAndDescription() {
        assertEquals(FarmWeekday.MONDAY, FarmDate(day = 1, season = Season.SUMMER).weekday)
        assertEquals(FarmWeekday.SUNDAY, FarmDate(day = 28, season = Season.WINTER, year = 3).weekday)
        val context = FarmContext(day = 13, season = Season.FALL, year = 2)
        assertEquals(FarmDate(day = 13, season = Season.FALL, year = 2), FarmDate.of(context))
        assertEquals(FarmWeekday.SATURDAY, FarmDate.of(context).weekday)
        // A context out of range is clamped first (as FarmStore stores it), so day 0 never reaches FarmWeekday.ofDay.
        assertEquals(FarmDate(day = 1, season = Season.SPRING), FarmDate.of(FarmContext(day = 0, year = 0)))
        assertEquals("fall 13, year 2", FarmDate.of(context).toString())
    }

    @Test
    fun outOfRangeDatesThrowAsTheIosPreconditionsTrap() {
        assertThrows(IllegalArgumentException::class.java) { FarmDate(day = 0, season = Season.SPRING) }
        assertThrows(IllegalArgumentException::class.java) { FarmDate(day = 29, season = Season.SPRING) }
        assertThrows(IllegalArgumentException::class.java) { FarmDate(day = 1, season = Season.SPRING, year = 0) }
        assertThrows(IllegalArgumentException::class.java) { FarmDate(absoluteDay = -1) }
        assertThrows(IllegalArgumentException::class.java) { FarmDate(day = 1, season = Season.SPRING).adding(-1) }
    }
}
