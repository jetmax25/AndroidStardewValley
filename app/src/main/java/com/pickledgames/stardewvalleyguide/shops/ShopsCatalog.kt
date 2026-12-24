package com.pickledgames.stardewvalleyguide.shops

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import java.text.NumberFormat
import java.util.Locale

// ASV-511: the shops table read as rows. iOS `ShopsRows.swift` (`Packages/ShopsFeature/Sources/ShopsFeature/` at
// `034ccf35`): `ShopRow` :5-21, `ShopStockRow` :23-44, `ShopsText` :46-81, `ShopsCatalog` :83-149. English word for word
// (the iOS catalog's English values equal its keys).

/**
 * One shop on the shops list: its name, who runs it and where, and its status at the picked time. No box: a shop is
 * looked up, not done (iOS `ShopRow`).
 */
data class ShopRow(
    /** [Shop.id]. */
    override val id: String,
    override val title: String,
    /** "Pierre · Pelican Town". */
    override val subtitle: String,
    /** The status's [ShopStatus.text]: "Open until 5:00 PM", "Closed on Wednesdays", "Opens at 9:00 AM". */
    override val badge: String,
    /** The table's order. */
    override val inGameOrder: Int,
    val status: ShopStatus,
) : TrackerRow {
    override val isCompleted: Boolean get() = false
    override val isToggleable: Boolean get() = false
}

/**
 * One thing a shop sells: its name, its price at the trailing end, its seasons and condition under it, under its
 * kind's plank when the shop sells more than one kind. No box (iOS `ShopStockRow`).
 */
data class ShopStockRow(
    /** The stock's position in the table (two rows may share a name: Pierre's two Grass Starters). */
    override val id: String,
    override val title: String,
    /** "Spring · From year 2"; null with no seasons and no condition. */
    override val subtitle: String?,
    /** "Items", "Recipes", "Animals", "Buildings"; null when the shop sells one kind. */
    override val sectionTitle: String?,
    /** "250g", "500 Qi Coins", "3 × Omni Geode". */
    override val trailingText: String,
    /** Null when sold all year; else whether the farm's season is one of its seasons. */
    override val relevantNow: Boolean?,
    /** The item it opens (an item, or a recipe whose id is an item the graph knows); null draws text only. */
    override val linkedItemId: String?,
    override val inGameOrder: Int,
) : TrackerRow {
    override val isCompleted: Boolean get() = false
    override val isToggleable: Boolean get() = false
}

/** The app's words for the shops data: never a raw value on screen (iOS `ShopsText`). */
object ShopsText {
    val ITEMS: String get() = tr("Items")
    val RECIPES: String get() = trc("ShopsFeature", "Recipes")
    val ANIMALS: String get() = tr("Animals")
    val BUILDINGS: String get() = tr("Buildings")
    val EVERY_DAY: String get() = tr("every day")

    /** What an item-paid price names when the item graph does not know the currency item. */
    val ITEMS_FALLBACK: String get() = tr("items")

    /** "Spring". */
    fun season(season: Season): String = season.raw.replaceFirstChar { it.uppercaseChar() }

    fun kindTitle(kind: StockKind): String = when (kind) {
        StockKind.ITEM -> ITEMS
        StockKind.RECIPE -> RECIPES
        StockKind.ANIMAL -> ANIMALS
        StockKind.BUILDING -> BUILDINGS
    }

    /** "6,000": grouped as iOS `NumberFormatter` `.decimal` in `en_US`. */
    fun number(value: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(value.toLong())

    /** "Monday, Tuesday and Thursday" in weekday order; "every day" for all seven. */
    fun days(weekdays: List<FarmWeekday>): String {
        if (weekdays.toSet() == FarmWeekday.entries.toSet()) return EVERY_DAY
        return list(FarmWeekday.entries.filter { it in weekdays }.map(ShopsCalendar::name))
    }

    /** "", "A", "A and B", "A, B and C". */
    fun list(names: List<String>): String = when (names.size) {
        0 -> ""
        1 -> names[0]
        else -> trc("ShopsFeature", "%@ and %@", names.dropLast(1).joinToString(", "), names.last())
    }
}

/**
 * The shops table read as rows for one farm day: iOS `ShopsCatalog`. [context] is the farm's (its day, season and
 * year); [ccRestored] is whether its Community Center is restored ([ShopsCenter.isRestored]); [itemName] is the item
 * graph's name for an id, null when the graph does not know it.
 */
class ShopsCatalog(
    val tables: ShopsTables,
    private val itemName: (String) -> String?,
    val context: FarmContext,
    val ccRestored: Boolean,
) {
    /** The farm's day (clamped, as the store keeps it). */
    val today: FarmDate = FarmDate.of(context)

    fun shop(id: String): Shop? = tables.shop(id)

    /** The status of [shop] at [time] (HHMM) on the farm's day. */
    fun status(shop: Shop, time: Int): ShopStatus =
        tables.hours.status(shop, tables.closures, today.weekday, time, today, ccRestored)

    /** One row per shop in the table's order, each with its status at [time]. */
    fun rows(time: Int): List<ShopRow> = tables.shops.mapIndexed { index, shop ->
        val status = status(shop, time)
        ShopRow(shop.id, shop.name, "${shop.ownerName} · ${shop.location}", status.text, index, status)
    }

    /**
     * The shop's stock: "Relevant now" is in season for the farm's season; a row with no seasons is sold all year and
     * never hidden. Sections only when the shop sells more than one kind.
     */
    fun stockRows(shop: Shop): List<ShopStockRow> {
        val kinds = shop.stock.map { it.kind }.toSet()
        return shop.stock.mapIndexed { index, stock ->
            val parts = listOfNotNull(
                if (stock.seasons.isEmpty()) null else ShopsText.list(stock.seasons.map(ShopsText::season)),
                stock.condition,
            )
            ShopStockRow(
                id = index.toString(),
                title = stock.name,
                subtitle = if (parts.isEmpty()) null else parts.joinToString(" · "),
                sectionTitle = if (kinds.size > 1) ShopsText.kindTitle(stock.kind) else null,
                trailingText = price(stock),
                relevantNow = if (stock.seasons.isEmpty()) null else context.season in stock.seasons,
                linkedItemId = linkedItem(stock),
                inGameOrder = index,
            )
        }
    }

    /** "250g", "500 Qi Coins", "3 × Omni Geode" (the item graph's name, else "items"). */
    fun price(stock: ShopStock): String {
        val amount = ShopsText.number(stock.price)
        return when (stock.currency) {
            StockCurrency.GOLD -> "${amount}g"
            StockCurrency.QI_COINS -> tr("%@ Qi Coins", amount)
            StockCurrency.ITEM -> "$amount × ${stock.currencyItemId?.let(itemName) ?: ShopsText.ITEMS_FALLBACK}"
        }
    }

    /**
     * An item row's item; a recipe's ref id when it is an item the graph knows. Animals and buildings, and items the
     * table could not name to one id, open nothing.
     */
    fun linkedItem(stock: ShopStock): String? = when (stock.kind) {
        StockKind.ITEM -> stock.itemId
        StockKind.RECIPE -> stock.refId?.takeIf { itemName(it) != null }
        StockKind.ANIMAL, StockKind.BUILDING -> null
    }
}
