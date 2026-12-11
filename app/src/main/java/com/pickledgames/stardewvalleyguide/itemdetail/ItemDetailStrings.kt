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

    /** The item page's Map button (iOS `ItemDetailViewModel.showOnMapTitle`, ASV-524). */
    const val SHOW_ON_MAP = "Show on map"

    // "Loved by" and "Needed for" (ASV-132): `ItemDetailView.swift:99-131`, `ItemDetailViewModel.swift:204`.
    const val LOVED_BY = "Loved by"
    const val NEEDED_FOR = "Needed for"
    const val NOTHING_NEEDED = "Nothing listed in the guide yet."

    // "Your status" and the domain row (ASV-133): `ItemDetailView.swift:133-172`, `ItemDetailViewModel.swift:45`,
    // `:244-248`; the row titles and domain names are `AppShellCoordinator.swift`'s (`itemStatus`, `domainDetail(for:)`).
    const val YOUR_STATUS = "Your status"
    const val CAUGHT = "Caught"
    const val COOKED = "Cooked"
    const val DONATED = "Donated"
    const val SHIPPED = "Shipped"
    const val NOT_TRACKED_YET = "Not tracked yet"

    /** A Community Center record whose name differs from the item's ("Construction Bundle: More Wood"). */
    fun bundleRecord(bundle: String, record: String): String = "$bundle: $record"

    const val DOMAIN_FISHING = "Fishing"
    const val DOMAIN_CROPS = "Crops"
    const val DOMAIN_COOKING = "Cooking"
    const val DOMAIN_MUSEUM = "Museum"
    const val DOMAIN_EQUIPMENT = "Equipment"
    const val DOMAIN_BOOKS = "Books"

    /** The domain button: "Fishing details". */
    fun domainDetails(domain: String): String = "$domain details"
}
