package com.pickledgames.stardewvalleyguide.calendar

import android.icu.lang.UCharacter
import android.icu.lang.UProperty
import android.icu.text.BreakIterator
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import java.util.Locale

// ASV-503: iOS `PrizeShopViewModel` (`Packages/CalendarFeature/Sources/CalendarFeature/FestivalViewModels.swift:255-343`
// at `034ccf35`) without the view, English word for word. "I have N" is a what-if for this visit, not progress: iOS
// keeps it in memory only and saves no key (LANES gate G4), so here it is a plain value the screen keeps
// (`rememberSaveable`, A13) and passes in; this model holds no state and writes nothing.

/**
 * A festival-currency shop with "I have N <currency>". Buy mode (Calico Egg Merchant): a row is affordable when its
 * cost is at most N. Sequence mode (the Trout Derby booth): each tag pays out the next prize in stock order, so with N
 * tags the first N rows are "Reached".
 */
class PrizeShopModel(
    val shop: PrizeShopRow,
    /** The item graph's name for an item id; null for an id it does not hold (the raw id is shown, as iOS). */
    private val itemName: (String) -> String?,
) {
    /** A row's mark (iOS `PrizeShopViewModel.State`). */
    enum class State { AFFORDABLE, REACHED }

    data class Row(
        /** The row's index in the shop's stock. */
        val id: Int,
        val itemId: String,
        /** "Bait ×20"; the name alone for one. */
        val title: String,
        /** "20 Calico Eggs · up to 10 · one of these each day". */
        val subtitle: String,
        val state: State?,
    ) {
        /** "Affordable", "Reached", or null. */
        val stateText: String?
            get() = when (state) {
                State.AFFORDABLE -> AFFORDABLE_TEXT
                State.REACHED -> REACHED_TEXT
                null -> null
            }
    }

    /** Where the host opens an item's detail (iOS `dependencies.openItem`). */
    var openItem: ((String) -> Unit)? = null

    /** "Calico Eggs". */
    val currencyName: String = FestivalText.plural(itemName(shop.currencyItemId) ?: shop.currencyItemId)

    /** "Calico Egg shop" / "Golden Tag prizes". */
    val title: String
        get() {
            val singular = itemName(shop.currencyItemId) ?: shop.currencyItemId
            return if (shop.mode == PrizeShopMode.SEQUENCE) tr("%@ prizes", singular) else tr("%@ shop", singular)
        }

    /** How the shop pays out, in the app's words. */
    val explanation: String
        get() = when (shop.mode) {
            PrizeShopMode.BUY -> tr("Spend %@ on any row. Rows you can afford with what you have are marked.", currencyName)
            PrizeShopMode.SEQUENCE -> tr("Each %@ pays out the next prize, in this order.", oneCurrency())
        }

    /** "I have 100 Calico Eggs". */
    fun haveText(have: Int): String = tr("I have %@ %@", have, currencyName)

    /** iOS `setHave(_:)`: [count] clamped to 0…[MAXIMUM], the value the screen keeps. Saves nothing. */
    fun setHave(count: Int): Int = count.coerceIn(0, MAXIMUM)

    /**
     * iOS `setHave(text:)`, `Int(text.filter(\.isNumber).prefix(4)) ?? 0`: the characters whose first scalar has a
     * Unicode numeric type (ICU `NUMERIC_TYPE` not `NONE`, as Swift's `isNumber`), the first four, read as a number
     * only when every one is an ASCII digit (Swift `Int(_:)`); anything else (or empty) is 0, so `٣`, `１２`, `1½` and
     * `10²` are 0 as on iOS. Then clamped, the value the screen keeps. Saves nothing.
     */
    fun setHave(text: String): Int {
        val characters = BreakIterator.getCharacterInstance(Locale.ROOT).also { it.setText(text) }
        val kept = StringBuilder()
        var count = 0
        var start = characters.first()
        var end = characters.next()
        while (end != BreakIterator.DONE && count < 4) {
            val numericType = UCharacter.getIntPropertyValue(text.codePointAt(start), UProperty.NUMERIC_TYPE)
            if (numericType != UCharacter.NumericType.NONE) {
                kept.append(text, start, end)
                count++
            }
            start = end
            end = characters.next()
        }
        val digits = kept.toString()
        val asciiDigits = digits.isNotEmpty() && digits.all { it in '0'..'9' }
        return setHave(if (asciiDigits) digits.toInt() else 0)
    }

    /** The rows with [have] currency items, each marked as iOS `rows` marks it. */
    fun rows(have: Int): List<Row> = shop.stock.mapIndexed { index, stock ->
        val name = itemName(stock.itemId) ?: stock.itemId
        val title = if (stock.quantity > 1) "$name ×${stock.quantity}" else name
        val parts = mutableListOf("${stock.cost} ${if (stock.cost == 1) oneCurrency() else currencyName}")
        stock.limit?.let { parts += tr("up to %@", it) }
        if (stock.rotating) parts += ONE_EACH_DAY
        val state = when (shop.mode) {
            PrizeShopMode.BUY -> if (stock.cost <= have) State.AFFORDABLE else null
            PrizeShopMode.SEQUENCE -> if (index < have) State.REACHED else null
        }
        Row(index, stock.itemId, title, parts.joinToString(" · "), state)
    }

    fun open(row: Row) {
        openItem?.invoke(row.itemId)
    }

    /** iOS `itemName(currency) ?? currencyName`: one item's name, or the plural when the graph has no name. */
    private fun oneCurrency(): String = itemName(shop.currencyItemId) ?: currencyName

    companion object {
        val AFFORDABLE_TEXT: String get() = tr("Affordable")
        val REACHED_TEXT: String get() = trc("CalendarFeature", "Reached")

        /** The most "I have" holds (iOS `maximum`). */
        const val MAXIMUM: Int = 999

        val ONE_EACH_DAY: String get() = tr("one of these each day")
    }
}
