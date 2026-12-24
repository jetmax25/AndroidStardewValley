package com.pickledgames.stardewvalleyguide.itemdetail

import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/**
 * The item detail screen's English strings: iOS `ItemDetailFeature` `String(localized:)` keys at `034ccf35`
 * (`ItemDetailViewModel.swift`). Translations arrive with the language sprint (D9).
 */
object ItemDetailStrings {
    val ITEM: String get() = tr("Item")
    val CATEGORY_NOT_LISTED: String get() = tr("Category not listed")

    val REGULAR: String get() = tr("Regular")
    val SILVER: String get() = tr("Silver")
    val GOLD: String get() = tr("Gold")
    val IRIDIUM: String get() = tr("Iridium")
    val SELL_PRICE_NOT_LISTED: String get() = tr("Sell price not listed")

    fun price(gold: Int): String = "${gold}g"

    val NO_SOURCE_LISTED: String get() = tr("No source listed in the guide yet.")

    fun notInSeason(season: String, inSeason: String): String = tr("Not in season in %@. In season: %@.", season, inSeason)

    /** "A, B and C"; one name alone; empty for none. */
    fun list(names: List<String>): String =
        if (names.size > 1) {
            trc("ItemDetailFeature", "%@ and %@", names.dropLast(1).joinToString(", "), names.last())
        } else {
            names.firstOrNull().orEmpty()
        }

    val FISHING: String get() = tr("Fishing")
    val GROW: String get() = tr("Grow")
    val FORAGE: String get() = tr("Forage")
    val FOUND: String get() = trc("ItemDetailFeature", "Found")
    val ALL_SEASONS: String get() = tr("All seasons")
    const val CONDITION_SEPARATOR = " · "

    fun sourceTitle(kind: String, detail: String): String = "$kind: $detail"

    fun hours(start: String, end: String): String = trc("ItemDetailFeature", "%@ to %@", start, end)

    val BUNDLES: String get() = tr("Bundles")
    val RECIPES: String get() = trc("ItemDetailFeature", "Recipes")
    val QUESTS: String get() = tr("Quests")
    val SPECIAL_ORDERS: String get() = tr("Special orders")
    val MUSEUM: String get() = tr("Museum")
    val SHIPPING: String get() = tr("Shipping")

    fun quantity(owner: String, count: Int): String = "$owner × $count"

    fun reportContext(title: String): String = "Item: $title"

    // The screen's own words (ASV-131): `ItemDetailView.swift` at `034ccf35`.
    val NOT_IN_GUIDE: String get() = tr("This item isn't in the guide.")
    val HOW_TO_GET_IT_NOW: String get() = tr("How to get it now")
    val SHOW_ALL_SEASONS: String get() = tr("Show all seasons")
    val REPORT_INCORRECT_INFO: String get() = tr("Report incorrect info")

    /** The item page's Map button (iOS `ItemDetailViewModel.showOnMapTitle`, ASV-524). */
    val SHOW_ON_MAP: String get() = tr("Show on map")

    // "Loved by" and "Needed for" (ASV-132): `ItemDetailView.swift:99-131`, `ItemDetailViewModel.swift:204`.
    val LOVED_BY: String get() = tr("Loved by")
    val NEEDED_FOR: String get() = tr("Needed for")
    val NOTHING_NEEDED: String get() = tr("Nothing listed in the guide yet.")

    // "Your status" and the domain row (ASV-133): `ItemDetailView.swift:133-172`, `ItemDetailViewModel.swift:45`,
    // `:244-248`; the row titles and domain names are `AppShellCoordinator.swift`'s (`itemStatus`, `domainDetail(for:)`).
    val YOUR_STATUS: String get() = tr("Your status")
    val CAUGHT: String get() = tr("Caught")
    val COOKED: String get() = trc("AppShell", "Cooked")
    val DONATED: String get() = tr("Donated")
    val SHIPPED: String get() = trc("ItemDetailFeature", "Shipped")
    val NOT_TRACKED_YET: String get() = tr("Not tracked yet")

    /** A Community Center record whose name differs from the item's ("Construction Bundle: More Wood"). */
    fun bundleRecord(bundle: String, record: String): String = "$bundle: $record"

    val DOMAIN_FISHING: String = L("Fishing")
    val DOMAIN_CROPS: String = L("Crops")
    val DOMAIN_COOKING: String = L("Cooking")
    val DOMAIN_MUSEUM: String = L("Museum")
    val DOMAIN_EQUIPMENT: String = L("Equipment")
    val DOMAIN_BOOKS: String = L("Books")

    /** The domain button's identity, "Fishing details": what [ChecklistsRoutes.domainRoute] matches. Never drawn. */
    fun domainDetails(domain: String): String = "$domain details"

    /** The domain button's drawn words for [title] ([domainDetails]'s): "Fishing details", translated. */
    fun domainLabel(title: String): String {
        val domain = title.removeSuffix(domainDetails(""))
        return tr("%@ details", tr(domain))
    }
}
