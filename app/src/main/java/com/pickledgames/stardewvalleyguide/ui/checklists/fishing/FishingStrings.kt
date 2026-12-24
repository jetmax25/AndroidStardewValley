package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel
import com.pickledgames.stardewvalleyguide.l10n.tr

/** The words the Fishing screens say. English only until the languages ticket (S9, decision D9). */
object FishingStrings {
    /** The bar title and the placeholders' feature name. iOS `FishingListViewController.title`. */
    val TITLE: String get() = tr("Fishing")

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.fishing`). */
    val SEARCH_PLACEHOLDER: String get() = FishingModel.PLACEHOLDER

    /** The detail's toggle while the fish is not caught. iOS `FishDetailViewController.retitleToggle`. */
    val MARK_CAUGHT: String get() = tr("Mark Caught")

    /** The detail's toggle once the fish is caught. */
    val MARK_NOT_CAUGHT: String get() = tr("Mark Not Caught")

    /** The toggle's state, as iOS `exposeToggleState("Caught", isOn:)` says it: "Caught, checked". */
    fun caughtState(isCaught: Boolean): String = "${tr("Caught")}, ${if (isCaught) "checked" else "not checked"}"

    /** What TalkBack reads for the weather icons, which are art: "Weather: Sunny, Rainy". */
    fun weather(words: List<String>): String = tr("Weather: %@", words.joinToString(", "))
}
