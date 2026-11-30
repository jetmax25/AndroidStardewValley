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
}
