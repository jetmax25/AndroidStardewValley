package com.pickledgames.stardewvalleyguide.calendar

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalBringItem
import com.pickledgames.stardewvalleyguide.guidedata.FestivalStock
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-502: iOS `FestivalText` (`FestivalText.swift` at `034ccf35`) and [FestivalTables]. `theClock` is iOS
 * `FestivalViewModelTests.testTheClock` (`:164-171`); the rest pin what the list and ASV-503's page rely on.
 */
class FestivalTextTest {

    @Test
    fun theClock() {
        assertEquals("9am", FestivalText.clock("09:00"))
        assertEquals("11:50pm", FestivalText.clock("23:50"))
        assertEquals("6:10am", FestivalText.clock("06:10"))
        assertEquals("midnight", FestivalText.clock("00:00"))
        assertEquals("noon", FestivalText.clock("12:00"))
        assertEquals("2pm", FestivalText.clock("14:00"))
        // `%02d`: a minute under ten keeps its zero; a string that is not two numbers is shown as is.
        assertEquals("12:05am", FestivalText.clock("00:05"))
        assertEquals("12:30pm", FestivalText.clock("12:30"))
        assertEquals("late", FestivalText.clock("late"))
        // Three numbers are not two: shown as is (iOS's `parts.count == 2` guard).
        assertEquals("1:2:3", FestivalText.clock("1:2:3"))
    }

    @Test
    fun theHoursWrapPastMidnight() {
        val festival = FestivalFixtures.desert
        assertEquals("10am–2am (next day)", FestivalText.hours(festival.copy(startTime = "10:00", endTime = "02:00")))
        assertEquals("9am–midnight", FestivalText.hours(festival.copy(startTime = "09:00", endTime = "00:00")))
        assertEquals("9am–2pm", FestivalText.hours(FestivalFixtures.egg))
        assertEquals("6:10am–2am (next day)", FestivalText.hours(FestivalFixtures.derby))
    }

    @Test
    fun theDatesCountdownHeadingsAndPlural() {
        assertEquals("Summer 11", FestivalText.dates(FestivalFixtures.luau))
        assertEquals("Spring 15–17", FestivalText.dates(FestivalFixtures.desert))
        assertEquals("Summer 20–21", FestivalText.dates(FestivalFixtures.derby))
        assertEquals("Today", FestivalText.countdown(FestivalOccurrence(0, 1, false), todayYear = 1))
        assertEquals("Tomorrow", FestivalText.countdown(FestivalOccurrence(1, 1, false), todayYear = 1))
        assertEquals("in 1000 days", FestivalText.countdown(FestivalOccurrence(1000, 1, false), todayYear = 1))
        assertEquals("Next year, tomorrow", FestivalText.countdown(FestivalOccurrence(1, 2, true), todayYear = 1))
        assertEquals("Next year, in 98 days", FestivalText.countdown(FestivalOccurrence(98, 2, true), todayYear = 1))
        assertEquals(
            listOf("For the egg hunt", "For the potluck soup", "For the Grange display", "Before you go"),
            FestivalBringPurpose.entries.map(FestivalText::purposeHeading),
        )
        assertEquals("Calico Eggs", FestivalText.plural("Calico Egg"))
        assertEquals("Golden Tags", FestivalText.plural("Golden Tags"))
    }

    @Test
    fun theOccurrenceCountsAYearOf112Days() {
        val today = FarmContext(day = 16, season = Season.SPRING, year = 3)
        assertEquals(FestivalOccurrence(0, 3, false), FestivalOccurrence.of(FestivalFixtures.desert, today))
        assertEquals(FestivalOccurrence(111, 4, true), FestivalOccurrence.of(FestivalFixtures.egg, today.copy(day = 14)))
        assertEquals(FestivalOccurrence(0, 3, false), FestivalOccurrence.of(FestivalFixtures.desert, today.copy(day = 17)))
        assertEquals(FestivalOccurrence(109, 4, true), FestivalOccurrence.of(FestivalFixtures.desert, today.copy(day = 18)))
        assertEquals(112, FestivalOccurrence.DAYS_PER_YEAR)
    }

    @Test
    fun anUnknownSeasonStockKindOrBringPurposeDropsTheFestival() {
        val egg = FestivalFixtures.egg
        val rows = listOf(
            FestivalFixtures.winterStar,
            egg.copy(id = "season", season = "monsoon"),
            egg.copy(id = "kind", shopStock = egg.shopStock + FestivalStock("(O)1", "animal", 1, null, null)),
            egg.copy(id = "purpose", bringList = egg.bringList + FestivalBringItem("picnic", emptyList(), null, null)),
            egg,
        )
        val tables = FestivalTables.of(rows)
        assertEquals(listOf("egg-festival", "feast-of-the-winter-star"), tables.festivals.map { it.id })
        assertEquals(egg, tables.festival("egg-festival"))
        assertNull(tables.festival("season"))
    }

    @Test
    fun theRealTablesDecodeEveryFestival() {
        val guideData = GuideDataTestFiles.guideData()
        val (file, tables) = runBlocking {
            withTimeout(60_000) { guideData.festivals().rows to FestivalTables.load(guideData) }
        }
        assertEquals(11, file.size)
        assertEquals(file.sortedBy { it.inGameOrder }, tables.festivals)
        val orders = tables.festivals.map { it.inGameOrder }
        assertEquals("not in inGameOrder", orders.sorted().distinct(), orders)
        assertTrue(tables.festivals.all(FestivalTables::isDecodable))
        assertEquals("Egg Festival", tables.festivals.first().name)
        assertEquals("10pm–midnight", FestivalText.hours(checkNotNull(tables.festival("dance-of-the-moonlight-jellies"))))
        assertEquals("10am–2am (next day)", FestivalText.hours(checkNotNull(tables.festival("desert-festival"))))
        assertNull(tables.festival("nope"))
    }
}
