package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.FestivalRow
import com.pickledgames.stardewvalleyguide.shops.ShopStatus.Kind
import com.pickledgames.stardewvalleyguide.shops.ShopStatus.Reason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [ShopHours.status] over the bundled tables (Pierre's: 9:00–17:00, closed Wednesday) and small fixtures; the weekday
 * of a day; the clock's words; and [ShopRules] pinned to the bundled notes it restates. iOS `ShopHoursTests`
 * (`Packages/ShopsFeature/Tests/ShopsFeatureTests/ShopHoursTests.swift` at `034ccf35`), case for case.
 */
class ShopHoursTest {

    private val tables = ShopsFixtures.bundled
    private val f = ShopsFixtures

    private fun shop(id: String): Shop = checkNotNull(tables.shop(id)) { "no $id in Shops.json" }

    private fun status(id: String, day: Int, season: Season = Season.SPRING, time: Int, ccRestored: Boolean = false) =
        tables.hours.status(
            shop = shop(id), closures = tables.closures, weekday = FarmWeekday.ofDay(day), time = time,
            date = FarmDate(day = day, season = season), ccRestored = ccRestored,
        )

    private fun closure(id: String): ShopClosure? = tables.closures.firstOrNull { it.id == id }

    // Acceptance

    /**
     * Pierre's (bundled: 9:00–17:00, closed Wednesday) is Open on Monday 10:00, "Opens at 9:00" on Monday 8:00, Closed
     * on Wednesday 10:00, Closed on Monday 17:30. Spring 1 is a Monday, Spring 3 a Wednesday.
     */
    @Test
    fun pierresHoursOnMondayAndWednesday() {
        val pierre = shop("pierres-general-store")
        assertEquals("the fixture is the bundled row", listOf(900, 1700), listOf(pierre.open, pierre.close))
        assertEquals(listOf(FarmWeekday.WEDNESDAY), closure(pierre.id)?.closedWeekdays)

        val mondayTen = status(pierre.id, day = 1, time = 1000)
        assertEquals(Kind.Open(closesAt = 1700), mondayTen.kind)
        assertEquals("Open until 5:00 PM", mondayTen.text)
        val mondayEight = status(pierre.id, day = 1, time = 800)
        assertEquals(Kind.OpensAt(900), mondayEight.kind)
        assertEquals("Opens at 9:00 AM", mondayEight.text)
        val wednesday = status(pierre.id, day = 3, time = 1000)
        assertEquals(Kind.Closed(Reason.DayOff(FarmWeekday.WEDNESDAY)), wednesday.kind)
        assertEquals("Closed on Wednesdays", wednesday.text)
        val mondayLate = status(pierre.id, day = 1, time = 1730)
        assertEquals(Kind.Closed(Reason.AfterHours(closedAt = 1700)), mondayLate.kind)
        assertEquals("Closed at 5:00 PM", mondayLate.text)
        assertTrue("Thursday 10:00 is open", status(pierre.id, day = 4, time = 1000).isOpen)
    }

    /**
     * A fixture shop closed on a fixed festival date reports Closed that day even inside its hours; a festival that
     * does not shut shops leaves it open; its dated closure shuts it with the closure's note.
     */
    @Test
    fun aFestivalDateClosesTheShopInsideItsHours() {
        fun status(date: FarmDate, festivals: List<FestivalRow>): ShopStatus =
            ShopHours(festivals, emptyMap()).status(
                shop = f.shop, closures = listOf(f.closure), weekday = FarmWeekday.ofDay(date.day), time = 1000,
                date = date, ccRestored = false,
            )
        val fair = f.festival("fair", Season.SUMMER, day = 10, shopsClosed = true)
        val closed = status(FarmDate(day = 10, season = Season.SUMMER), listOf(fair))
        assertEquals(Kind.Closed(Reason.Festival("Fixture Fair")), closed.kind)
        assertEquals("Closed for the Fixture Fair", closed.text)
        assertTrue("the day after", status(FarmDate(day = 11, season = Season.SUMMER), listOf(fair)).isOpen)
        assertTrue("another season", status(FarmDate(day = 10, season = Season.FALL), listOf(fair)).isOpen)
        val open = f.festival("open", Season.SUMMER, day = 10, shopsClosed = false)
        assertTrue(
            "a festival that keeps shops open closed it",
            status(FarmDate(day = 10, season = Season.SUMMER), listOf(open)).isOpen,
        )
        val checkUp = status(FarmDate(day = 4, season = Season.FALL), emptyList())
        assertEquals(Kind.Closed(Reason.Dated("Owner's check-up")), checkUp.kind)
        assertEquals("Closed: Owner's check-up", checkUp.text)
        val both = status(FarmDate(day = 4, season = Season.FALL), listOf(f.festival("fall", Season.FALL, 4, true)))
        assertEquals("a dated closure comes before a festival", Kind.Closed(Reason.Dated("Owner's check-up")), both.kind)
        assertEquals("an empty note reads the badge", "Closed", ShopStatus(Kind.Closed(Reason.Dated(""))).text)
    }

    /** The bundled Egg Festival (Spring 13, shops closed) shuts Pierre's at 10:00 on a day he would be open; Krobus
     *  (no closure row) stays open. */
    @Test
    fun theBundledEggFestivalClosesPierres() {
        assertEquals(
            Kind.Closed(Reason.Festival("Egg Festival")),
            status("pierres-general-store", day = 13, time = 1000).kind,
        )
        assertTrue(status("krobus", day = 13, time = 1000).isOpen)
    }

    /** Day 5 of any season is a Friday and day 7 a Sunday (day 1 = Monday), as the farm's own date counts. */
    @Test
    fun dayFiveIsFridayAndDaySevenIsSunday() {
        for (season in Season.entries) {
            for (day in listOf(5, 12, 19, 26)) assertEquals("$season $day", FarmWeekday.FRIDAY, FarmWeekday.ofDay(day))
            for (day in listOf(7, 14, 21, 28)) assertEquals("$season $day", FarmWeekday.SUNDAY, FarmWeekday.ofDay(day))
        }
        for (day in 1..28) {
            val context = FarmContext.NEW_FARM_DEFAULT.copy(day = day)
            assertEquals("day $day", FarmDate.of(context).weekday, FarmWeekday.ofDay(day))
        }
    }

    // Community Center, season, date and weather rules

    @Test
    fun theCommunityCenterRulesCompute() {
        assertTrue(
            "Pierre's opens on Wednesdays once the Center is restored",
            status("pierres-general-store", day = 3, time = 1000, ccRestored = true).isOpen,
        )
        assertTrue(
            "the Blacksmith's Friday closure waits for the Center",
            status("blacksmith", day = 5, time = 1000, ccRestored = false).isOpen,
        )
        assertEquals(
            Kind.Closed(Reason.DayOff(FarmWeekday.FRIDAY)),
            status("blacksmith", day = 5, time = 1000, ccRestored = true).kind,
        )
        assertTrue(status("jojamart", day = 1, time = 1000, ccRestored = false).isOpen)
        val joja = status("jojamart", day = 1, time = 1000, ccRestored = true)
        assertEquals(
            Kind.Closed(Reason.ClosedForGood("Shuts for good once the Community Center bundles are finished.")),
            joja.kind,
        )
        assertEquals("Closed: Shuts for good once the Community Center bundles are finished.", joja.text)
    }

    /**
     * Gate G1: the Fish Shop's Saturday closure applies on dry days only, so a Saturday inside its hours reads the note
     * and never a computed Closed; the Ice Cream Stand opens in summer only (computed) and reads Open with its rain
     * note as a caveat.
     */
    @Test
    fun weatherRulesShowTheNoteAndNeverComputeClosed() {
        val saturday = status("fish-shop", day = 6, time = 1000)
        assertEquals(Kind.Weather(note = "The Saturday closure applies only on dry days."), saturday.kind)
        assertFalse(saturday.isClosed)
        assertEquals("Depends on the weather: The Saturday closure applies only on dry days.", saturday.text)
        assertTrue("hours still compute", status("fish-shop", day = 6, time = 800).kind == Kind.OpensAt(900))
        assertTrue(status("fish-shop", day = 1, time = 1000).isOpen)

        val spring = status("ice-cream-stand", day = 1, season = Season.SPRING, time = 1400)
        assertEquals(
            Kind.Closed(Reason.OutOfSeason("Opens in summer only, and also stays shut when it rains.")),
            spring.kind,
        )
        val summer = status("ice-cream-stand", day = 1, season = Season.SUMMER, time = 1400)
        assertTrue(summer.isOpen)
        assertEquals("Opens in summer only, and also stays shut when it rains.", summer.caveat)
        assertEquals("Open until 5:00 PM. Opens in summer only, and also stays shut when it rains.", summer.text)
        assertTrue(
            "the Luau (Summer 11) closes the town's shops, but the stand's closure row does not close for festivals",
            status("ice-cream-stand", day = 11, season = Season.SUMMER, time = 1400).isOpen,
        )
    }

    @Test
    fun theDateRulesCompute() {
        // Fall 15: the Oasis's extra closure "Closed after 1pm".
        assertTrue(status("oasis", day = 15, season = Season.FALL, time = 1000).isOpen)
        assertEquals(
            Kind.Closed(Reason.AfterHours(closedAt = 1300)),
            status("oasis", day = 15, season = Season.FALL, time = 1400).kind,
        )
        // The Carpenter's Shop closes at 4:00 PM on Fridays (day 5).
        assertEquals(
            Kind.Closed(Reason.AfterHours(closedAt = 1600)),
            status("carpenters-shop", day = 5, time = 1630).kind,
        )
        assertTrue(status("carpenters-shop", day = 4, time = 1630).isOpen)
        // A dated check-up: Clint, Winter 16.
        assertEquals(
            Kind.Closed(Reason.Dated("Clint's check-up")),
            status("blacksmith", day = 16, season = Season.WINTER, time = 1000).kind,
        )
    }

    /** The Traveling Cart's days are its recurring event's (Friday, Sunday), not a closure row. */
    @Test
    fun theTravelingCartOpensOnFridayAndSunday() {
        assertTrue(status("traveling-cart", day = 5, time = 1000).isOpen)
        assertTrue(status("traveling-cart", day = 7, time = 1000).isOpen)
        assertEquals(
            Kind.Closed(Reason.DayOff(FarmWeekday.SATURDAY)),
            status("traveling-cart", day = 6, time = 1000).kind,
        )
    }

    /** Each rule restates a sentence of a bundled note; a data change that rewords or drops it fails here. */
    @Test
    fun everyRuleIsPinnedToTheNoteItRestates() {
        fun note(id: String): String = closure(id)?.note ?: ""
        assertTrue(note("pierres-general-store").contains("Opens on Wednesdays too once the Community Center"))
        assertTrue(note("blacksmith").contains("The Friday closure starts only after the Community Center is restored"))
        assertTrue(note("jojamart").contains("Shuts for good once the Community Center"))
        assertTrue(note("fish-shop").contains("applies only on dry days"))
        assertTrue(note("ice-cream-stand").contains("Opens in summer only"))
        assertTrue(note("ice-cream-stand").contains("shut when it rains"))
        val oasis = checkNotNull(closure("oasis")) { "no oasis in ShopClosures.json" }
        assertTrue(oasis.extraClosures.any { it.season == Season.FALL && it.day == 15 && it.note == "Closed after 1pm" })
        assertTrue(shop("carpenters-shop").note?.startsWith("Closes at 4:00 PM on Fridays") == true)
        assertEquals(listOf(FarmWeekday.FRIDAY), closure("blacksmith")?.closedWeekdays)
        assertEquals(listOf(FarmWeekday.SATURDAY), closure("fish-shop")?.closedWeekdays)
        for (id in ShopRules.TABLE.keys) {
            assertNotNull("a rule for a shop the table lacks: $id", tables.shops.firstOrNull { it.id == id })
        }
    }

    /** Android-only boundary case (not in iOS): the closing minute itself is after hours and the opening minute is open,
     *  as iOS `time >= close` and `time < shop.open` read. */
    @Test
    fun theClosingMinuteIsAfterHoursAndTheOpeningMinuteIsOpen() {
        assertEquals(
            Kind.Closed(Reason.AfterHours(closedAt = 1700)),
            status("pierres-general-store", day = 1, time = 1700).kind,
        )
        assertEquals(Kind.Open(closesAt = 1700), status("pierres-general-store", day = 1, time = 900).kind)
        assertEquals(Kind.Open(closesAt = 1700), status("pierres-general-store", day = 1, time = 1630).kind)
    }

    // The clock

    @Test
    fun timesReadAsTheGameClockNeverAsDecimals() {
        assertEquals("6:00 AM", ShopTime.text(600))
        assertEquals("9:30 AM", ShopTime.text(930))
        assertEquals("12:00 PM", ShopTime.text(1200))
        assertEquals("5:30 PM", ShopTime.text(1730))
        assertEquals("12:00 AM", ShopTime.text(2400))
        assertEquals("2:00 AM", ShopTime.text(2600))
    }

    @Test
    fun thePickerRunsFromSixToTwoInHalfHours() {
        assertEquals(41, ShopTime.pickerValues.size)
        assertEquals(listOf(600, 630, 700), ShopTime.pickerValues.take(3))
        assertEquals(2600, ShopTime.pickerValues.last())
        assertEquals(900, ShopTime.DEFAULT_TIME)
        assertEquals(1000, ShopTime.stepped(900, 2))
        assertEquals("an off-picker time steps from 9:00 AM", 930, ShopTime.stepped(915, 1))
        assertEquals("clamped at 6:00 AM", 600, ShopTime.stepped(600, -1))
        assertEquals("clamped at 2:00 AM", 2600, ShopTime.stepped(2600, 1))
    }
}
