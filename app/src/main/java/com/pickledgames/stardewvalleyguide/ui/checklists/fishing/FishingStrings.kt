package com.pickledgames.stardewvalleyguide.ui.checklists.fishing

import com.pickledgames.stardewvalleyguide.checklists.fishing.FishingModel

/** The words the Fishing screens say. English only until the languages ticket (S9, decision D9). */
object FishingStrings {
    /** The bar title and the placeholders' feature name. iOS `FishingListViewController.title`. */
    const val TITLE: String = "Fishing"

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.fishing`). */
    const val SEARCH_PLACEHOLDER: String = FishingModel.PLACEHOLDER

    /** The detail's toggle while the fish is not caught. iOS `FishDetailViewController.retitleToggle`. */
    const val MARK_CAUGHT: String = "Mark Caught"

    /** The detail's toggle once the fish is caught. */
    const val MARK_NOT_CAUGHT: String = "Mark Not Caught"

    /** The toggle's state, as iOS `exposeToggleState("Caught", isOn:)` says it: "Caught, checked". */
    fun caughtState(isCaught: Boolean): String = "Caught, ${if (isCaught) "checked" else "not checked"}"

    /** What TalkBack reads for the weather icons, which are art: "Weather: Sunny, Rainy". */
    fun weather(words: List<String>): String = "Weather: ${words.joinToString(", ")}"
}
