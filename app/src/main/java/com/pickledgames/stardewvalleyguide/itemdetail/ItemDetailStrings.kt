package com.pickledgames.stardewvalleyguide.itemdetail

/**
 * The item detail screen's English strings: iOS `ItemDetailFeature` `String(localized:)` keys at `034ccf35`
 * (`ItemDetailViewModel.swift`). Translations arrive with the language sprint (D9).
 */
object ItemDetailStrings {
    const val ITEM = "Item"
    const val CATEGORY_NOT_LISTED = "Category not listed"

    const val REGULAR = "Regular"
    const val SILVER = "Silver"
    const val GOLD = "Gold"
    const val IRIDIUM = "Iridium"
    const val SELL_PRICE_NOT_LISTED = "Sell price not listed"

    fun price(gold: Int): String = "${gold}g"

    const val NO_SOURCE_LISTED = "No source listed in the guide yet."

    fun notInSeason(season: String, inSeason: String): String = "Not in season in $season. In season: $inSeason."

    /** "A, B and C"; one name alone; empty for none. */
    fun list(names: List<String>): String =
        if (names.size > 1) "${names.dropLast(1).joinToString(", ")} and ${names.last()}" else names.firstOrNull().orEmpty()

    const val FISHING = "Fishing"
    const val GROW = "Grow"
    const val FORAGE = "Forage"
    const val FOUND = "Found"
    const val ALL_SEASONS = "All seasons"
    const val CONDITION_SEPARATOR = " · "

    fun sourceTitle(kind: String, detail: String): String = "$kind: $detail"

    fun hours(start: String, end: String): String = "$start to $end"

    const val BUNDLES = "Bundles"
    const val RECIPES = "Recipes"
    const val QUESTS = "Quests"
    const val SPECIAL_ORDERS = "Special orders"
    const val MUSEUM = "Museum"
    const val SHIPPING = "Shipping"

    fun quantity(owner: String, count: Int): String = "$owner × $count"

    fun reportContext(title: String): String = "Item: $title"

    // The screen's own words (ASV-131): `ItemDetailView.swift` at `034ccf35`.
    const val NOT_IN_GUIDE = "This item isn't in the guide."
    const val HOW_TO_GET_IT_NOW = "How to get it now"
    const val SHOW_ALL_SEASONS = "Show all seasons"
    const val REPORT_INCORRECT_INFO = "Report incorrect info"
}
