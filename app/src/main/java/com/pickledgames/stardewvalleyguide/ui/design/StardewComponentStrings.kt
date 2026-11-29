package com.pickledgames.stardewvalleyguide.ui.design

/**
 * The words the components say themselves (iOS: CoreUI's `Localizable.xcstrings`, English source).
 * English only for now: the languages ticket (S9, decision D9) moves them to string resources with
 * the iOS translations. Kept in one place so that move is one file.
 */
object StardewComponentStrings {
    /** A box's or checked row's state. iOS: "Done". */
    const val DONE: String = "Done"

    /** iOS: "Not done". */
    const val NOT_DONE: String = "Not done"

    /** The row's toggle action, for TalkBack. iOS: "Mark done". */
    const val MARK_DONE: String = "Mark done"

    /** iOS: "Mark not done". */
    const val MARK_NOT_DONE: String = "Mark not done"

    /** What a `.leavesApp` row says before it acts. iOS: `StardewRowContent.Accessory.leavesAppHint`. */
    const val OPENS_OUTSIDE_APP: String = "Opens outside the app"

    /** iOS: `ListDisplayOptionsMenu.title`. */
    const val SORT_AND_FILTER: String = "Sort & filter"

    /** The empty state, rows hidden because complete. iOS: `ListEmptyState.allDone.message`. */
    const val ALL_DONE: String = "All done — show completed?"

    /** The empty state, filters matched nothing. iOS: `ListEmptyState.noMatches.message`. */
    const val NO_MATCHES: String = "Nothing matches these filters — clear filters?"

    /** The Pro gate's button. iOS: `ProGateView.unlockTitle`. */
    const val UNLOCK_PRO: String = "Unlock Pro"

    /** The Pro gate button's hint. iOS: "Opens the Pro page". */
    const val OPENS_PRO_PAGE: String = "Opens the Pro page"

    /** The hubs' global search placeholder. iOS GUIDELINES "Search placeholders". */
    const val HUB_SEARCH_PLACEHOLDER: String = "Search items, villagers, bundles"

    /** "Sort & filter", then " · n" while [changedCount] sections are off their default. iOS: `StardewListHeaderView.buttonTitle(changedCount:)`. */
    fun sortAndFilter(changedCount: Int): String =
        if (changedCount > 0) "$SORT_AND_FILTER · $changedCount" else SORT_AND_FILTER

    /** A progress plank's spoken words. iOS: `StardewPlankForm.accessibilityLabel` (`.progress`). */
    fun progress(title: String, numerator: Int, denominator: Int): String = "$title, $numerator of $denominator"

    /** The search's no-results row. iOS: `StardewListSearch.noResultsMessage`. */
    fun noResults(text: String): String = "No results for “$text”"
}
