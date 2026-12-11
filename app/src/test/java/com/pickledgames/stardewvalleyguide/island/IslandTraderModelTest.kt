package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * ASV-584: what the Island Trader screen shows ([IslandTraderModel]), asserting the drawn text. Ports the screen-model
 * half of iOS `IslandTraderTests` (`Packages/IslandFeature/Tests/IslandFeatureTests/IslandTraderTests.swift` at
 * `034ccf35`) by name. iOS's view model holds the four picks and re-reads on each change; here the test holds them as
 * the screen does (`rememberSaveable`) and asks for the state after each change.
 */
class IslandTraderModelTest {

    private val opened = mutableListOf<String>()

    /** iOS `IslandTestBed.dependencies()`: the fixture trades, their names, `openItem` recorded. */
    private val model = IslandTraderModel(IslandFixtures.trades) { IslandFixtures.names[it] ?: it }
        .also { it.openItem = { id -> opened += id } }

    /** iOS `IslandTestBed.farm`: a new farm (day 1, a Monday); `setDay` edits its day. */
    private var context = FarmContext.NEW_FARM_DEFAULT
    private var picks = model.initialPicks

    private fun state(): IslandTraderModel.State = model.state(picks, context)

    private fun selectTrade(id: String) {
        picks = picks.copy(tradeId = id)
    }

    private fun setWant(n: Int) {
        picks = picks.copy(want = model.setWant(n))
    }

    private fun selectHaveItem(id: String) {
        picks = picks.copy(itemId = id)
    }

    private fun setHave(k: Int) {
        picks = picks.copy(have = model.setHave(k))
    }

    /** Forward, as drawn: the picked trade, the wanted count and "Give … · N trades" (iOS `:102`). */
    @Test
    fun theForwardCardTextFollowsThePickedTradeAndTheWantedCount() {
        assertEquals("the first trade is not picked", "Banana Pudding recipe", state().selectedTradeTitle)
        assertEquals("Give 30 Taro Root · 1 trade", state().forwardText)
        selectTrade("photo")
        setWant(3)
        assertEquals("Give 15 Mango · 3 trades", state().forwardText)
        assertEquals(listOf("Mango", "Volcano Photo"), state().forwardChips.map { it.name })
        selectTrade("mangoes")
        setWant(7)
        assertEquals("Give 2 Banana · 2 trades", state().forwardText)
        setWant(0)
        assertEquals("the wanted count went below 1", 1, state().picks.want)
        setWant(5000)
        assertEquals(999, state().picks.want)
    }

    /** Reverse, as drawn: the item list is every taken item A–Z; the answers name only its trades (iOS `:120`). */
    @Test
    fun theReverseAnswersFollowTheItemAndTheCountHeld() {
        assertEquals(listOf("Banana", "Coconut", "Mango", "Taro Root"), state().giveItems.map { it.name })
        assertEquals("Banana", state().haveItemName)
        selectHaveItem(IslandFixtures.TARO)
        setHave(29)
        assertEquals(
            listOf(
                "Banana Pudding recipe: not enough for one trade, needs 30",
                "Bluebird Mask: not enough for one trade, needs 30",
            ),
            state().reverseRows.map { it.text },
        )
        setHave(60)
        assertEquals(
            listOf("Up to 2 Banana Pudding recipe · 2 trades", "Up to 2 Bluebird Mask · 2 trades"),
            state().reverseRows.map { it.text },
        )
        assertEquals(listOf(IslandFixtures.PUDDING, IslandFixtures.MASK), state().reverseRows.map { it.chip.itemId })
        setHave(-4)
        assertEquals(0, state().picks.have)
        setHave(20000)
        assertEquals("the count held went above 9999", 9999, state().picks.have)
    }

    /** Each trade row's badge reads the farm's day and follows a day change; always-stocked trades draw none (iOS `:138`). */
    @Test
    fun tradeRowBadgesFollowTheFarmsDay() {
        fun badge(id: String): String? = state().tradeRows.first { it.id == id }.availability
        // Day 1, Monday.
        assertEquals("Next: Wednesday", badge("mask"))
        assertEquals("Available tomorrow", badge("mangoes"))
        assertNull("an always-stocked trade drew a badge", badge("pudding"))
        assertEquals("Stocked once Clint has cracked a Golden Coconut for you.", badge("coconut"))
        context = context.copy(day = 3)
        assertEquals("Available today", badge("mask"))
        assertEquals("Next: Sunday", badge("photo"))
        // iOS `bed.farm.advanceDay()`: Next day, day 3 → 4.
        context = context.copy(day = 4)
        assertEquals("Next: Wednesday", badge("mask"))
        assertEquals("Available today", badge("mangoes"))
        assertEquals("Give 30 Taro Root · Get 1", state().tradeRows.first().detail)
    }

    /**
     * Every chip opens its own item: the given one and the received one, on rows and on the card (iOS `:156`). iOS also
     * asserts no walnut or Field Office row was written: this model has no store to write to.
     */
    @Test
    fun everyTraderChipOpensItsItem() {
        val row = state().tradeRows.first { it.id == "mask" }
        assertEquals(listOf("Open Taro Root", "Open Bluebird Mask"), row.chips.map { it.actionName })
        row.chips.forEach { model.open(it.itemId) }
        assertEquals(listOf(IslandFixtures.TARO, IslandFixtures.MASK), opened)
    }

    /** The row's spoken label joins title, detail and badge; a trade with no badge has two parts. */
    @Test
    fun aTradeRowsLabelJoinsItsTexts() {
        val rows = state().tradeRows
        assertEquals("Bluebird Mask, Give 30 Taro Root · Get 1, Next: Wednesday", rows.first { it.id == "mask" }.accessibilityLabel)
        assertEquals("Banana Pudding recipe, Give 30 Taro Root · Get 1", rows.first { it.id == "pudding" }.accessibilityLabel)
    }

    /** With no trades nothing is picked and every text is empty (iOS's nil branches). */
    @Test
    fun noTradesPicksNothing() {
        val empty = IslandTraderModel(emptyList()) { it }
        val state = empty.state(empty.initialPicks, context)
        assertEquals(IslandTraderModel.Picks(null, 1, null, 0), state.picks)
        assertEquals("", state.selectedTradeTitle)
        assertEquals("", state.forwardText)
        assertEquals(emptyList<IslandTraderModel.Chip>(), state.forwardChips)
        assertEquals("", state.haveItemName)
        assertEquals(emptyList<IslandTraderModel.ReverseRow>(), state.reverseRows)
    }
}
