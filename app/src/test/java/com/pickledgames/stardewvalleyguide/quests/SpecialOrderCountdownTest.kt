package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [SpecialOrderCountdown] and [QuestsStrings] (ASV-248), porting iOS `SpecialOrderCountdownTests` at `034ccf35`. The
 * pinned-card cases are ported as the arithmetic and words the card shows; the card itself is ASV-250's.
 */
class SpecialOrderCountdownTest {

    private val orders = runBlocking { GuideDataTestFiles.guideData().specialOrderRows() }.associateBy { it.id }

    private fun due(id: String, on: FarmDate) = SpecialOrderCountdown.dueDay(orders.getValue(id), on)

    private fun text(due: Int, on: FarmDate) = SpecialOrderCountdown.text(SpecialOrderCountdown.daysLeft(due, on))

    private fun date(day: Int, season: Season, year: Int = 1) = FarmDate(day = day, season = season, year = year)

    @Test
    fun due63OnFall2SixDaysLeftThenLastDayThenExpired() {
        val due = due(CURIOUS, date(2, Season.FALL))
        assertEquals(63, due)
        assertEquals("6 days left", text(due, date(2, Season.FALL)))
        assertEquals("Last day", text(due, date(7, Season.FALL)))
        assertEquals("Expired", text(due, date(8, Season.FALL)))
        assertEquals("Due Fall 8, year 1", SpecialOrderCountdown.dueText(63))
    }

    /** iOS `testAWeekAnchoredSevenDayOrderAcceptedOnSpring3`. */
    @Test
    fun aWeekAnchoredSevenDayOrderAcceptedOnSpring3() {
        val due = due(CURIOUS, date(3, Season.SPRING))
        assertEquals("the Monday is Spring 1 (absolute 0), + 7", 7, due)
        assertEquals("5 days left", text(due, date(3, Season.SPRING)))
        assertEquals("Last day", text(due, date(7, Season.SPRING)))
        assertEquals("Expired", text(due, date(8, Season.SPRING)))
        assertEquals("Expired", text(due, date(9, Season.SPRING)))
    }

    /** iOS `testASeasonAnchoredTwentyEightDayOrderAcceptedOnSpring15`. */
    @Test
    fun aSeasonAnchoredTwentyEightDayOrderAcceptedOnSpring15() {
        val due = due(PRODUCE, date(15, Season.SPRING))
        assertEquals(28, due)
        assertEquals("14 days left", text(due, date(15, Season.SPRING)))
    }

    /** iOS `testAWeekAnchoredFourteenDayOrderCountsAcrossTheSeasonBoundary`. */
    @Test
    fun aWeekAnchoredFourteenDayOrderCountsAcrossTheSeasonBoundary() {
        val due = due(OMELET, date(24, Season.SPRING))
        assertEquals("Monday Spring 22 is absolute 21; due 35 = Summer 8", 35, due)
        assertEquals(date(8, Season.SUMMER), FarmDate(absoluteDay = due))
        assertEquals("7 days left", text(due, date(1, Season.SUMMER)))
        assertEquals("6 days left", text(due, date(2, Season.SUMMER)))
    }

    /** iOS `testTheAcceptedAnchorCountsFromTheDayItself`. */
    @Test
    fun theAcceptedAnchorCountsFromTheDayItself() {
        val day = date(10, Season.FALL, year = 2)
        assertEquals(day.absoluteDay + 3, due(FAMILY, day))
        assertEquals("Due Summer 8, year 1", SpecialOrderCountdown.dueText(35))
    }

    /** iOS `testThePinnedCardShowsTheWeekAnchoredGoldens` (stored value, due text, status words as the date moves). */
    @Test
    fun theWeekAnchoredGoldensInYear2() {
        val due = due(CURIOUS, date(3, Season.SPRING, 2))
        assertEquals(date(8, Season.SPRING, 2).absoluteDay, due)
        assertEquals("Due Spring 8, year 2", SpecialOrderCountdown.dueText(due))
        assertEquals("Town board", QuestsStrings.board(orders.getValue(CURIOUS).board))
        assertEquals("5 days left", text(due, date(3, Season.SPRING, 2)))
        assertEquals("Last day", text(due, date(7, Season.SPRING, 2)))
        assertEquals("Expired", text(due, date(8, Season.SPRING, 2)))
    }

    /** iOS `testThePinnedCardShowsTheSeasonAnchoredGolden`. */
    @Test
    fun theSeasonAnchoredGoldenInYear2() {
        assertEquals("14 days left", text(due(PRODUCE, date(15, Season.SPRING, 2)), date(15, Season.SPRING, 2)))
    }

    /** iOS `testThePinnedCardCountsAcrossTheSeasonBoundaryAndNextDayTakesOne`. */
    @Test
    fun acrossTheSeasonBoundaryNextDayTakesOne() {
        val due = due(OMELET, date(24, Season.SPRING, 2))
        val summer1 = date(1, Season.SUMMER, 2)
        assertEquals("7 days left", text(due, summer1))
        assertEquals("6 days left", text(due, summer1.adding(1)))
    }

    @Test
    fun dueTextClampsBeforeSpring1() {
        assertEquals("Due Spring 1, year 1", SpecialOrderCountdown.dueText(-3))
    }

    @Test
    fun theQuestsWords() {
        assertEquals(listOf("Spring", "Summer", "Fall", "Winter"), Season.entries.map { QuestsStrings.season(it) })
        assertEquals("Winter 28, year 3", QuestsStrings.date(date(28, Season.WINTER, 3)))
        assertEquals("Qi's board", QuestsStrings.board(SpecialOrderBoard.QI))
        assertEquals("Town special orders", QuestsStrings.boardList(SpecialOrderBoard.TOWN))
        assertEquals("Qi special orders", QuestsStrings.boardList(SpecialOrderBoard.QI))
        assertEquals("1 day", QuestsStrings.duration(1))
        assertEquals("7 days", QuestsStrings.duration(7))
        assertEquals("1,000g", QuestsStrings.gold(1000))
        assertEquals("250g", QuestsStrings.gold(250))
        assertEquals("1,234,567g", QuestsStrings.gold(1234567))
        assertEquals("Wood × 300", QuestsStrings.quantity(300, "Wood"))
        assertEquals("Wood", QuestsStrings.quantity(1, "Wood"))
    }

    private companion object {
        const val CURIOUS = "a-curious-substance"
        const val OMELET = "gus-famous-omelet"
        const val PRODUCE = "pierres-prime-produce"
        const val FAMILY = "extended-family"
    }
}
