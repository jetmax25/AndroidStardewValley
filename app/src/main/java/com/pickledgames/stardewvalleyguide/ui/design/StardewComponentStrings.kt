package com.pickledgames.stardewvalleyguide.ui.design

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/**
 * The words the components say themselves (iOS: CoreUI's `Localizable.xcstrings`, English source),
 * translated on each read (ASV-660).
 */
object StardewComponentStrings {
    /** A box's or checked row's state. iOS: "Done". */
    val DONE: String get() = trc("CoreUI", "Done")

    /** iOS: "Not done". */
    val NOT_DONE: String get() = tr("Not done")

    /** The row's toggle action, for TalkBack. iOS: "Mark done". */
    val MARK_DONE: String get() = tr("Mark done")

    /** iOS: "Mark not done". */
    val MARK_NOT_DONE: String get() = tr("Mark not done")

    /** What a `.leavesApp` row says before it acts. iOS: `StardewRowContent.Accessory.leavesAppHint`. */
    val OPENS_OUTSIDE_APP: String get() = tr("Opens outside the app")

    /** iOS: `ListDisplayOptionsMenu.title`. */
    val SORT_AND_FILTER: String get() = tr("Sort & filter")

    /** The empty state, rows hidden because complete. iOS: `ListEmptyState.allDone.message`. */
    val ALL_DONE: String get() = tr("All done — show completed?")

    /** The empty state, filters matched nothing. iOS: `ListEmptyState.noMatches.message`. */
    val NO_MATCHES: String get() = tr("Nothing matches these filters — clear filters?")

    /** The Pro gate's button. iOS: `ProGateView.unlockTitle`. */
    val UNLOCK_PRO: String get() = tr("Unlock Pro")

    /** The Pro gate button's hint. iOS: "Opens the Pro page". */
    val OPENS_PRO_PAGE: String get() = tr("Opens the Pro page")

    /** The hubs' global search placeholder. iOS GUIDELINES "Search placeholders". */
    val HUB_SEARCH_PLACEHOLDER: String get() = tr("Search items, villagers, bundles")

    /** "Sort & filter", then " · n" while [changedCount] sections are off their default. iOS: `StardewListHeaderView.buttonTitle(changedCount:)`. */
    fun sortAndFilter(changedCount: Int): String =
        if (changedCount > 0) tr("%@ · %lld", SORT_AND_FILTER, changedCount) else SORT_AND_FILTER

    /** A progress plank's spoken words. iOS: `StardewPlankForm.accessibilityLabel` (`.progress`). */
    fun progress(title: String, numerator: Int, denominator: Int): String = tr("%@, %@ of %@", title, numerator, denominator)

    /** The search's no-results row. iOS: `StardewListSearch.noResultsMessage`. */
    fun noResults(text: String): String = tr("No results for “%@”", text)
}
