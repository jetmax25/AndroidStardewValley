package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday

// ASV-584: the Island Trader's barter arithmetic, iOS `IslandTraderCalculator`
// (`Packages/IslandFeature/Sources/IslandFeature/IslandTraderCalculator.swift` at `034ccf35`, SVG-203), pure Kotlin over
// [IslandTrade]. Every bundled trade receives 1, so only a test fixture (give 1 → receive 5) exercises the rounding up.

/** When a trade is on offer, read against the farm's current day (iOS `TraderAvailability`). */
sealed interface TraderAvailability {
    /** No restriction. */
    data object Always : TraderAvailability

    /** On offer today. */
    data object Today : TraderAvailability

    /** A weekday trade not offered today: the next weekday it is. */
    data class Next(val day: FarmWeekday) : TraderAvailability

    /** An even- or odd-day trade not offered today: it is tomorrow. */
    data object Tomorrow : TraderAvailability

    /** Restricted by something the app does not track: the table's note (null when it has none). */
    data class Note(val note: String?) : TraderAvailability
}

object IslandTraderCalculator {
    /** What [forward] answers: how much to give, over how many trades. */
    data class Forward(val give: Int, val trades: Int)

    /**
     * Forward: to receive at least [want], how many trades and how much to give.
     * trades = ⌈want / receiveQuantity⌉, give = trades × giveQuantity; want ≤ 0 needs nothing.
     */
    fun forward(trade: IslandTrade, want: Int): Forward {
        if (want <= 0 || trade.receiveQuantity <= 0) return Forward(0, 0)
        val trades = (want + trade.receiveQuantity - 1) / trade.receiveQuantity
        return Forward(trades * trade.giveQuantity, trades)
    }

    /** One trade that takes the item, and what the count held buys there (iOS `ReverseHit`). */
    data class ReverseHit(
        val trade: IslandTrade,
        /** ⌊have / giveQuantity⌋ × receiveQuantity. */
        val receivable: Int,
        /** ⌊have / giveQuantity⌋. */
        val trades: Int,
    )

    /**
     * Reverse: every trade that takes [itemId] (and only those, in table order), with the most [have] of it receives
     * there.
     */
    fun reverse(trades: List<IslandTrade>, have: Int, itemId: String): List<ReverseHit> =
        trades.filter { it.giveItemId == itemId }.map { trade ->
            val count = if (trade.giveQuantity > 0) maxOf(have, 0) / trade.giveQuantity else 0
            ReverseHit(trade, count * trade.receiveQuantity, count)
        }

    /**
     * The trade's availability on [context]'s day. Weekday trades read the farm's weekday (a weekday name the app does
     * not know is never "today": with none known the table's note is shown); even/odd-day trades read the day of the
     * month (iOS decision, SVG-203 level 2), [TradeAvailability.ODD_DAYS] as iOS though no bundled row uses it.
     */
    fun availability(trade: IslandTrade, context: FarmContext): TraderAvailability = when (trade.availability) {
        TradeAvailability.ALWAYS -> TraderAvailability.Always
        TradeAvailability.WEEKDAYS -> weekdayAvailability(trade, FarmWeekday.ofDay(context.day))
        TradeAvailability.EVEN_DAYS ->
            if (context.day % 2 == 0) TraderAvailability.Today else TraderAvailability.Tomorrow
        TradeAvailability.ODD_DAYS ->
            if (context.day % 2 == 1) TraderAvailability.Today else TraderAvailability.Tomorrow
        TradeAvailability.CONDITIONAL -> TraderAvailability.Note(trade.availabilityNote)
    }

    private fun weekdayAvailability(trade: IslandTrade, today: FarmWeekday): TraderAvailability {
        val days = trade.weekdays.mapNotNull { IslandText.weekday(named = it) }.toSet()
        if (today in days) return TraderAvailability.Today
        for (offset in 1..7) {
            val day = FarmWeekday.entries[(today.ordinal + offset) % 7]
            if (day in days) return TraderAvailability.Next(day)
        }
        return TraderAvailability.Note(trade.availabilityNote)
    }
}
