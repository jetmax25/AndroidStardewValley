package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-584: the Island Trader's arithmetic ([IslandTraderCalculator]). Ports the calculator half of iOS
 * `IslandTraderTests` (`Packages/IslandFeature/Tests/IslandFeatureTests/IslandTraderTests.swift` at `034ccf35`) by name;
 * the screen-model half is [IslandTraderModelTest].
 */
class IslandTraderCalculatorTest {

    private fun trade(id: String): IslandTrade = IslandFixtures.trades.first { it.id == id }

    private fun context(day: Int): FarmContext = FarmContext.NEW_FARM_DEFAULT.copy(day = day)

    // AC1 forward

    /** Give 5 → receive 1: n = 3 needs 15 given over 3 trades (iOS `:30`). */
    @Test
    fun forwardForAGiveFiveReceiveOneTrade() {
        val result = IslandTraderCalculator.forward(trade("photo"), want = 3)
        assertEquals(15, result.give)
        assertEquals(3, result.trades)
    }

    /** Give 1 → receive 5: n = 7 rounds up to 2 trades, 2 given (the only case the rounding shows) (iOS `:37`). */
    @Test
    fun forwardRoundsTradesUpForAGiveOneReceiveFiveTrade() {
        val mangoes = trade("mangoes")
        val seven = IslandTraderCalculator.forward(mangoes, want = 7)
        assertEquals(2, seven.give)
        assertEquals(2, seven.trades)
        assertEquals("an exact multiple needs no extra trade", 1, IslandTraderCalculator.forward(mangoes, want = 5).trades)
        assertEquals(0, IslandTraderCalculator.forward(mangoes, want = 0).give)
    }

    // AC2 reverse

    /** Only the trades taking the item, with ⌊k / give⌋ × receive: zero at give − 1, two lots at 2 × give (iOS `:49`). */
    @Test
    fun reverseListsOnlyTradesTakingTheItemWithTheMaxReceivable() {
        val taro = IslandFixtures.TARO
        val short = IslandTraderCalculator.reverse(IslandFixtures.trades, have = 29, itemId = taro)
        assertEquals("a trade not taking Taro Root was listed", listOf("pudding", "mask"), short.map { it.trade.id })
        assertEquals(listOf(0, 0), short.map { it.receivable })
        val double = IslandTraderCalculator.reverse(IslandFixtures.trades, have = 60, itemId = taro)
        assertEquals(listOf(2, 2), double.map { it.receivable })
        assertEquals(listOf(2, 2), double.map { it.trades })
        // Receive 5 a trade: 2 Bananas buy 10 Mangoes.
        val mangoes = IslandTraderCalculator.reverse(IslandFixtures.trades, have = 2, itemId = IslandFixtures.BANANA)
        assertEquals(listOf("mangoes"), mangoes.map { it.trade.id })
        assertEquals(listOf(10), mangoes.map { it.receivable })
        assertEquals(emptyList<IslandTraderCalculator.ReverseHit>(), IslandTraderCalculator.reverse(IslandFixtures.trades, 99, "(O)1"))
    }

    // AC3 today

    /**
     * A Wednesday trade on a stubbed farm date: "today" on Wednesday (day 3, and day 10), else the next Wednesday; a
     * Sunday trade from Monday wraps forward (iOS `:68`).
     */
    @Test
    fun aWeekdayTradeIsAvailableOnItsWeekdayAndOtherwiseNamesTheNext() {
        val mask = trade("mask")
        assertEquals(TraderAvailability.Today, IslandTraderCalculator.availability(mask, context(day = 3)))
        assertEquals(TraderAvailability.Today, IslandTraderCalculator.availability(mask, context(day = 10)))
        assertEquals(TraderAvailability.Next(FarmWeekday.WEDNESDAY), IslandTraderCalculator.availability(mask, context(day = 4)))
        assertEquals(TraderAvailability.Next(FarmWeekday.WEDNESDAY), IslandTraderCalculator.availability(mask, context(day = 1)))
        val photo = trade("photo")
        assertEquals(TraderAvailability.Today, IslandTraderCalculator.availability(photo, context(day = 7)))
        assertEquals(TraderAvailability.Next(FarmWeekday.SUNDAY), IslandTraderCalculator.availability(photo, context(day = 8)))
    }

    /**
     * A weekday name the app does not know is never "today"; even-day, odd-day, conditional and unrestricted trades
     * read as their kind (iOS `:81`).
     */
    @Test
    fun otherAvailabilitiesAndAnUnknownWeekday() {
        val odd = IslandTrade(
            "odd", "(O)1", 1, "(O)2", 1, TradeReceiveKind.ITEM, TradeAvailability.WEEKDAYS, listOf("someday"), null,
        )
        for (day in 1..7) {
            assertEquals(TraderAvailability.Note(null), IslandTraderCalculator.availability(odd, context(day)))
        }
        val mangoes = trade("mangoes")
        assertEquals(TraderAvailability.Today, IslandTraderCalculator.availability(mangoes, context(day = 2)))
        assertEquals(TraderAvailability.Tomorrow, IslandTraderCalculator.availability(mangoes, context(day = 3)))
        val oddDays = IslandTrade(
            "oddDays", "(O)1", 1, "(O)2", 1, TradeReceiveKind.ITEM, TradeAvailability.ODD_DAYS, emptyList(), null,
        )
        assertEquals(TraderAvailability.Today, IslandTraderCalculator.availability(oddDays, context(day = 3)))
        assertEquals(TraderAvailability.Tomorrow, IslandTraderCalculator.availability(oddDays, context(day = 2)))
        assertEquals(
            TraderAvailability.Note("Stocked once Clint has cracked a Golden Coconut for you."),
            IslandTraderCalculator.availability(trade("coconut"), context(day = 3)),
        )
        assertEquals(TraderAvailability.Always, IslandTraderCalculator.availability(trade("pudding"), context(day = 3)))
    }

    /** The bundled table: every weekday trade names weekdays the app knows (iOS `:166`); there are seven. */
    @Test
    fun everyBundledWeekdayTradeParses() {
        val trades = runBlocking { IslandTables.of(GuideDataTestFiles.guideData()) }.trades
        assertEquals(23, trades.size)
        val weekdayTrades = trades.filter { it.availability == TradeAvailability.WEEKDAYS }
        assertEquals(7, weekdayTrades.size)
        for (trade in weekdayTrades) {
            assertFalse(trade.id, trade.weekdays.isEmpty())
            assertTrue(trade.id, trade.weekdays.all { IslandText.weekday(named = it) != null })
        }
    }

    /** iOS `weekday(named:)` lower-cases first: a capitalised name still reads; an unknown one is null. */
    @Test
    fun aWeekdayNameIsReadIgnoringCase() {
        assertEquals(FarmWeekday.WEDNESDAY, IslandText.weekday(named = "Wednesday"))
        assertNotNull(IslandText.weekday(named = "SUNDAY"))
        assertEquals(null, IslandText.weekday(named = "someday"))
    }

    /** The trader texts of iOS `IslandText.swift:47-92`, byte for byte. */
    @Test
    fun theTraderTextsAreIosBytes() {
        assertEquals(
            listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
            FarmWeekday.entries.map { IslandText.weekday(it) },
        )
        assertEquals(null, IslandText.availability(TraderAvailability.Always))
        assertEquals("Available today", IslandText.availability(TraderAvailability.Today))
        assertEquals("Available tomorrow", IslandText.availability(TraderAvailability.Tomorrow))
        assertEquals("Next: Friday", IslandText.availability(TraderAvailability.Next(FarmWeekday.FRIDAY)))
        assertEquals("Not always stocked", IslandText.availability(TraderAvailability.Note(null)))
        assertEquals("A note.", IslandText.availability(TraderAvailability.Note("A note.")))
        assertEquals(listOf("0 trades", "1 trade", "3 trades"), listOf(0, 1, 3).map(IslandText::trades))
    }
}
