package com.pickledgames.stardewvalleyguide.notes

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-425: a port of iOS `TodoRulesTests` (`Packages/FarmStorage/Tests/FarmStorageTests/TodoRulesTests.swift` at
 * `034ccf35`), every case by name. To-do reopening is derived from (repeat, due, completedOn, today) on
 * [FarmDate.absoluteDay] numbers; [abs] is iOS's helper ((year − 1)·112 + season·28 + day − 1).
 */
class TodoRulesTest {

    private fun abs(day: Int, season: Season, year: Int): Int = (year - 1) * 112 + season.ordinal * 28 + day - 1

    private fun state(repeat: TodoRepeat, due: Int?, doneOn: Int?, today: Int): TodoState =
            TodoRules.state(isDone = doneOn != null, repeat = repeat, dueDay = due, completedOn = doneOn, today = today)

    @Test
    fun testTheHelperMatchesFarmDate() {
        assertEquals(0, abs(1, Season.SPRING, year = 1))
        assertEquals(27, abs(28, Season.SPRING, year = 1))
        assertEquals(28, abs(1, Season.SUMMER, year = 1))
        assertEquals(121, abs(10, Season.SPRING, year = 2))
        // Android imports FarmDate, so the helper is checked against it too.
        for ((day, season, year) in listOf(Triple(1, Season.SPRING, 1), Triple(28, Season.WINTER, 1), Triple(10, Season.FALL, 3))) {
            assertEquals(FarmDate(day = day, season = season, year = year).absoluteDay, abs(day, season, year))
        }
    }

    // AC2 [Amended by Gate G1]: the same dates, proved by derivation at the new today

    @Test
    fun testADailyTaskDoneOnSpring28ReopensDueSummer1AfterOneAdvance() {
        val spring28 = abs(28, Season.SPRING, year = 1)
        val summer1 = abs(1, Season.SUMMER, year = 1)
        assertEquals(TodoState(isOpen = false, dueDay = spring28), state(TodoRepeat.DAILY, due = spring28, doneOn = spring28, today = spring28))
        assertEquals(TodoState(isOpen = true, dueDay = summer1), state(TodoRepeat.DAILY, due = spring28, doneOn = spring28, today = spring28 + 1))
        assertEquals("one advance", spring28 + 1, summer1)
    }

    @Test
    fun testAWeeklyTaskFromSpring25ReopensDueSummer4() {
        val spring25 = abs(25, Season.SPRING, year = 1)
        val summer4 = abs(4, Season.SUMMER, year = 1)
        assertEquals(summer4, TodoRules.nextDue(TodoRepeat.WEEKLY, dueDay = spring25, completedOn = spring25))
        assertEquals(false, state(TodoRepeat.WEEKLY, due = spring25, doneOn = spring25, today = spring25 + 1).isOpen)
        assertEquals(false, state(TodoRepeat.WEEKLY, due = spring25, doneOn = spring25, today = summer4 - 1).isOpen)
        assertEquals(TodoState(isOpen = true, dueDay = summer4), state(TodoRepeat.WEEKLY, due = spring25, doneOn = spring25, today = summer4))
    }

    @Test
    fun testASeasonalTaskFromWinter10Y1ReopensDueSpring10Y2() {
        val winter10 = abs(10, Season.WINTER, year = 1)
        val spring10y2 = abs(10, Season.SPRING, year = 2)
        assertEquals(spring10y2, TodoRules.nextDue(TodoRepeat.SEASONAL, dueDay = winter10, completedOn = winter10))
        assertEquals(false, state(TodoRepeat.SEASONAL, due = winter10, doneOn = winter10, today = spring10y2 - 1).isOpen)
        assertEquals(TodoState(isOpen = true, dueDay = spring10y2), state(TodoRepeat.SEASONAL, due = winter10, doneOn = winter10, today = spring10y2))
    }

    @Test
    fun testANonRepeatingDoneTaskStaysDone() {
        val spring28 = abs(28, Season.SPRING, year = 1)
        assertNull(TodoRules.nextDue(TodoRepeat.NONE, dueDay = spring28, completedOn = spring28))
        for (today in listOf(spring28 + 1, spring28 + 7, spring28 + 1000)) {
            assertEquals(TodoState(isOpen = false, dueDay = spring28), state(TodoRepeat.NONE, due = spring28, doneOn = spring28, today = today))
        }
    }

    // Next due: anchored on the due day, first occurrence after completion

    @Test
    fun testNextDueCountsFromTheDueDayWhenDoneEarlyOrLate() {
        assertEquals("done early: next week's", 31, TodoRules.nextDue(TodoRepeat.WEEKLY, dueDay = 24, completedOn = 20))
        assertEquals("done late in the week", 31, TodoRules.nextDue(TodoRepeat.WEEKLY, dueDay = 24, completedOn = 30))
        assertEquals("done on the next occurrence", 38, TodoRules.nextDue(TodoRepeat.WEEKLY, dueDay = 24, completedOn = 31))
        assertEquals("no due day: from completion", 6, TodoRules.nextDue(TodoRepeat.DAILY, dueDay = null, completedOn = 5))
        assertEquals(33, TodoRules.nextDue(TodoRepeat.SEASONAL, dueDay = null, completedOn = 5))
        assertNull("no completion day: no reopening", TodoRules.nextDue(TodoRepeat.DAILY, dueDay = 5, completedOn = null))
    }

    /** Ratified 2026-11-14: missed periods do not roll forward. */
    @Test
    fun testMissedPeriodsDoNotRollForward() {
        val reopened = state(TodoRepeat.DAILY, due = 10, doneOn = 10, today = 15)
        assertEquals(TodoState(isOpen = true, dueDay = 11), reopened)
        assertTrue(TodoRules.isOverdue(reopened, today = 15))
    }

    /** Gate FIX 1: a flag with no completion day (an edited reopened task) reads open. */
    @Test
    fun testAFlagWithoutACompletionDayReadsOpen() {
        assertEquals(TodoState(isOpen = true, dueDay = 11),
                TodoRules.state(isDone = true, repeat = TodoRepeat.DAILY, dueDay = 11, completedOn = null, today = 11))
        assertEquals(TodoState(isOpen = true, dueDay = 10),
                TodoRules.state(isDone = true, repeat = TodoRepeat.NONE, dueDay = 10, completedOn = null, today = 11))
        assertEquals(10, TodoRules.upcomingDue(isDone = true, repeat = TodoRepeat.NONE, dueDay = 10, completedOn = null))
    }

    @Test
    fun testAnOpenTaskReadsWithItsStoredDue() {
        assertEquals(TodoState(isOpen = true, dueDay = 3), state(TodoRepeat.WEEKLY, due = 3, doneOn = null, today = 40))
        assertEquals(TodoState(isOpen = true, dueDay = null), state(TodoRepeat.NONE, due = null, doneOn = null, today = 40))
    }

    // AC3: isOverdue

    @Test
    fun testIsOverdueOnlyForAnOpenTaskDueBeforeToday() {
        val today = 50
        assertTrue("due yesterday", TodoRules.isOverdue(state(TodoRepeat.NONE, due = today - 1, doneOn = null, today = today), today))
        assertFalse("due today", TodoRules.isOverdue(state(TodoRepeat.NONE, due = today, doneOn = null, today = today), today))
        assertFalse("done", TodoRules.isOverdue(state(TodoRepeat.NONE, due = today - 1, doneOn = today - 1, today = today), today))
        assertFalse("no due day", TodoRules.isOverdue(state(TodoRepeat.NONE, due = null, doneOn = null, today = today), today))
        assertFalse("due tomorrow", TodoRules.isOverdue(state(TodoRepeat.NONE, due = today + 1, doneOn = null, today = today), today))
    }

    // Upcoming due (dueOn)

    @Test
    fun testUpcomingDueIsTheStoredDueTheNextOccurrenceOrNone() {
        assertEquals(24, TodoRules.upcomingDue(isDone = false, repeat = TodoRepeat.WEEKLY, dueDay = 24, completedOn = null))
        assertEquals(31, TodoRules.upcomingDue(isDone = true, repeat = TodoRepeat.WEEKLY, dueDay = 24, completedOn = 24))
        assertNull(TodoRules.upcomingDue(isDone = true, repeat = TodoRepeat.NONE, dueDay = 24, completedOn = 24))
        assertNull(TodoRules.upcomingDue(isDone = false, repeat = TodoRepeat.NONE, dueDay = null, completedOn = null))
    }

    @Test
    fun testPeriods() {
        assertEquals(listOf(null, 1, 7, 28), TodoRepeat.entries.map(TodoRules::period))
        assertEquals("persisted raw values", listOf("none", "daily", "weekly", "seasonal"), TodoRepeat.entries.map { it.raw })
        // Android only: the raw values read back, and an unknown one reads as none of them.
        TodoRepeat.entries.forEach { assertEquals(it, TodoRepeat.fromRaw(it.raw)) }
        assertNull(TodoRepeat.fromRaw("monthly"))
    }
}
