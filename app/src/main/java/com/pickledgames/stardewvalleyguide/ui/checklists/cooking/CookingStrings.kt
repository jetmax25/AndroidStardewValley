package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel

/** The words the Cooking screens say. English only until the languages ticket (S9, decision D9). */
object CookingStrings {
    /** The bar title and the placeholder's feature name. iOS `CookingListViewController.title`. */
    const val TITLE: String = "Cooking"

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.cooking`). */
    const val SEARCH_PLACEHOLDER: String = CookingModel.PLACEHOLDER

    /** What TalkBack reads for a row's gold tag: "35 gold". iOS `"\(price) gold"`. */
    fun gold(price: Int): String = "$price gold"

    /** What TalkBack reads for a row's health tag: "22 health". iOS `"\(health) health"`. */
    fun health(health: Int): String = "$health health"

    /** What TalkBack reads for a row's energy tag: "50 energy". iOS `"\(energy) energy"`. */
    fun energy(energy: Int): String = "$energy energy"

    /** The dish detail's ingredients plank. iOS `CookingDetailViewController.Section.recipe`. */
    const val RECIPE: String = "Recipe"

    /** The dish detail's sources plank. iOS `Section.howToGet`. */
    const val HOW_TO_GET: String = "How To Get"

    /** The dish detail's toggle while the dish is not cooked. iOS "Mark Complete". */
    const val MARK_COMPLETE: String = "Mark Complete"

    /** The dish detail's toggle once the dish is cooked. iOS "Mark Incomplete". */
    const val MARK_INCOMPLETE: String = "Mark Incomplete"

    /** The toggle's title for [isCompleted]. iOS `retitleToggle`. */
    fun toggleTitle(isCompleted: Boolean): String = if (isCompleted) MARK_INCOMPLETE else MARK_COMPLETE

    /**
     * What TalkBack reads as the toggle's state: "Cooked, checked" / "Cooked, not checked". iOS
     * `exposeToggleState("Cooked", isOn:)` (`StardewFontBindings.swift:279-282`).
     */
    fun cookedState(isCompleted: Boolean): String = "Cooked, ${if (isCompleted) "checked" else "not checked"}"
}
