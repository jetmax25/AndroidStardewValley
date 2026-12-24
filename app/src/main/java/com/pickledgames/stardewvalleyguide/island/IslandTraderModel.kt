package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

// ASV-584: iOS `IslandTraderViewModel` (`Packages/IslandFeature/Sources/IslandFeature/IslandTraderViewModel.swift` at
// `034ccf35`, SVG-203) without the view, English word for word. Not a list (no search, no display options) and nothing
// saved: iOS keeps the picked trade, the wanted count, the picked item and the count held in memory only (SVG-203
// level 2; `IslandFeature.swift:98-103` gives the trader no store). Here they are [IslandTraderModel.Picks], a plain value
// the screen keeps (`rememberSaveable`, A13) and passes in with the farm's context; this model holds no state and writes
// nothing.

/**
 * The Island Trader screen's model: forward ("I want n of a trade's item"), reverse ("I have k of item X") and every
 * trade with its availability on the farm's current day.
 */
class IslandTraderModel(
    /** The trader's barters, in table order ([IslandTables.trades]). */
    val trades: List<IslandTrade>,
    /** An item's display name; the raw id when the item graph has none ([IslandSource.itemName]). */
    private val itemName: (String) -> String,
) {
    /** An item the trader screen draws as a chip; tapping it opens the item (iOS `TraderChip`). */
    data class Chip(val itemId: String, val name: String) {
        /** The chip's custom-action name: "Open Taro Root". */
        val actionName: String get() = tr("Open %@", name)
    }

    /** One barter as the "All trades" list draws it (iOS `TraderTradeRow`). */
    data class TradeRow(
        val id: String,
        /** "Banana Pudding recipe", "Bluebird Mask". */
        val title: String,
        /** "Give 30 Taro Root · Get 1". */
        val detail: String,
        /** "Available today", "Next: Wednesday", "Available tomorrow", the table's note; null when always stocked. */
        val availability: String?,
        /** The item given, then the item received. */
        val chips: List<Chip>,
    ) {
        val accessibilityLabel: String get() = listOfNotNull(title, detail, availability).joinToString(", ")
    }

    /** One trade that takes the reverse calculator's item, with what the count held buys there (iOS `TraderReverseRow`). */
    data class ReverseRow(
        val id: String,
        /** "Up to 2 Bluebird Mask · 2 trades", or "<name>: not enough for one trade, needs 30". */
        val text: String,
        /** The item received. */
        val chip: Chip,
    )

    /** The four picks iOS keeps in memory: the screen's `rememberSaveable` state. */
    data class Picks(
        /** The picked trade's id; null with no trades. */
        val tradeId: String?,
        /** The wanted count, 1…[MAX_WANT] ([setWant]). */
        val want: Int,
        /** The picked taken item's id; null with no trades. */
        val itemId: String?,
        /** The count held, 0…[MAX_HAVE] ([setHave]). */
        val have: Int,
    )

    /** What the screen draws for one [Picks] on one farm day. */
    data class State(
        val picks: Picks,
        val tradeRows: List<TradeRow>,
        /** The picked trade's title, for the picker's value; "" when none is picked. */
        val selectedTradeTitle: String,
        /** "Give 15 Banana · 3 trades"; "" when no trade is picked. */
        val forwardText: String,
        /** The picked trade's items: the one given, then the one received. */
        val forwardChips: List<Chip>,
        /** The items some trade takes, A–Z by (name, id). */
        val giveItems: List<Chip>,
        /** The picked item's name, for the picker's value; "" when none is picked. */
        val haveItemName: String,
        val reverseRows: List<ReverseRow>,
    )

    /** Where the host opens an item's detail (iOS `dependencies.openItem`). */
    var openItem: ((String) -> Unit)? = null

    /** The items some trade takes, each once, A–Z by (name, id). Independent of the picks and the day. */
    val giveItems: List<Chip> = trades.map { it.giveItemId }.distinct()
        .map { Chip(it, itemName(it)) }
        .sortedWith(compareBy<Chip> { it.name }.thenBy { it.itemId })

    /** iOS `init`: the first trade and the first taken item (A–Z) are picked, want 1, have 0. */
    val initialPicks: Picks = Picks(trades.firstOrNull()?.id, 1, giveItems.firstOrNull()?.itemId, 0)

    /** iOS `setWant(_:)`: [n] clamped to 1…[MAX_WANT], the value the screen keeps. */
    fun setWant(n: Int): Int = n.coerceIn(1, MAX_WANT)

    /** iOS `setHave(_:)`: [k] clamped to 0…[MAX_HAVE], the value the screen keeps. */
    fun setHave(k: Int): Int = k.coerceIn(0, MAX_HAVE)

    /** iOS `reload()` for [picks] on [context]'s day (`IslandSnapshot.context`). */
    fun state(picks: Picks, context: FarmContext): State {
        val tradeRows = trades.map { trade ->
            TradeRow(
                id = trade.id,
                title = title(trade),
                detail = tr(
                    "Give %@ %@ · Get %@", trade.giveQuantity, itemName(trade.giveItemId), trade.receiveQuantity,
                ),
                availability = IslandText.availability(IslandTraderCalculator.availability(trade, context)),
                chips = chips(trade),
            )
        }
        val picked = trades.firstOrNull { it.id == picks.tradeId }
        val forwardText: String
        val forwardChips: List<Chip>
        if (picked != null) {
            val result = IslandTraderCalculator.forward(picked, picks.want)
            forwardText = tr(
                "Give %@ %@ · %@", result.give, itemName(picked.giveItemId), IslandText.trades(result.trades),
            )
            forwardChips = chips(picked)
        } else {
            forwardText = ""
            forwardChips = emptyList()
        }
        val reverseRows = picks.itemId?.let { item ->
            IslandTraderCalculator.reverse(trades, picks.have, item).map { hit ->
                val name = title(hit.trade)
                val text = if (hit.trades > 0) {
                    tr("Up to %@ %@ · %@", hit.receivable, name, IslandText.trades(hit.trades))
                } else {
                    tr("%@: not enough for one trade, needs %@", name, hit.trade.giveQuantity)
                }
                ReverseRow(hit.trade.id, text, Chip(hit.trade.receiveItemId, itemName(hit.trade.receiveItemId)))
            }
        }.orEmpty()
        return State(
            picks = picks,
            tradeRows = tradeRows,
            selectedTradeTitle = tradeRows.firstOrNull { it.id == picks.tradeId }?.title.orEmpty(),
            forwardText = forwardText,
            forwardChips = forwardChips,
            giveItems = giveItems,
            haveItemName = giveItems.firstOrNull { it.itemId == picks.itemId }?.name.orEmpty(),
            reverseRows = reverseRows,
        )
    }

    /** An item chip's tap: the one item detail page. Writes nothing (iOS: the trader's controls are not check-offs). */
    fun open(itemId: String) {
        openItem?.invoke(itemId)
    }

    /** "Banana Pudding recipe" for a recipe trade, else the item's name. */
    private fun title(trade: IslandTrade): String {
        val name = itemName(trade.receiveItemId)
        return if (trade.receiveKind == TradeReceiveKind.RECIPE) tr("%@ recipe", name) else name
    }

    /** The item given, then the item received. */
    private fun chips(trade: IslandTrade): List<Chip> =
        listOf(Chip(trade.giveItemId, itemName(trade.giveItemId)), Chip(trade.receiveItemId, itemName(trade.receiveItemId)))

    companion object {
        val SCREEN_NAME: String get() = tr("Island Trader")
        val FORWARD_TITLE: String get() = tr("What do I need?")
        val REVERSE_TITLE: String get() = tr("What can I get?")
        val TRADES_TITLE: String get() = tr("All trades")
        val TRADE_TITLE: String get() = tr("Trade")
        val WANT_TITLE: String get() = tr("Want")
        val ITEM_TITLE: String get() = tr("Item")
        val HAVE_TITLE: String get() = trc("IslandFeature", "I have")

        /** The most "Want" holds (iOS `setWant`). */
        const val MAX_WANT: Int = 999

        /** The most "I have" holds (iOS `setHave`). */
        const val MAX_HAVE: Int = 9999

        /** Over the island group's one source: its trades and its item names. */
        fun of(source: IslandSource): IslandTraderModel = IslandTraderModel(source.tables.trades, source::itemName)
    }
}
