package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterJoja
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel

/** The words the Community Center screens say. English only until the languages ticket (S9, decision D9). */
object CommunityCenterStrings {
    /** The bar title and the placeholders' feature name. iOS `CommunityCenterListViewController.title`. */
    const val TITLE: String = "Community Center"

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.communityCenter`). */
    const val SEARCH_PLACEHOLDER: String = CommunityCenterListModel.SEARCH_PLACEHOLDER

    /** The leading line while the farm shows the Remixed set. iOS `CommunityCenterListViewController.remixedLine`. */
    const val REMIXED_LINE: String = "Remixed bundles — change in Farm Settings"

    /** The row over the controls that opens the shopping list: that screen's name. iOS `shoppingRowTitle`. */
    const val SHOPPING_ROW: String = "What can I fill this season"

    /** The shopping list's bar title (ASV-214). iOS `CommunityCenterShoppingViewModel.title`. */
    const val SHOPPING_TITLE: String = BundleShoppingList.TITLE

    /** The shopping list's search field. iOS `CommunityCenterShoppingViewModel.placeholder`. */
    const val SHOPPING_SEARCH_PLACEHOLDER: String = BundleShoppingList.PLACEHOLDER

    /** A Remixed slot's button under its plank. iOS `CommunityCenterSlotHeader.changeTitle`. */
    const val CHANGE: String = "Change"

    /**
     * The footer under a bundle that lists more items than the game draws, built from its `itemPickCount` (iOS
     * `CommunityCenterBundle.pickNote`, catalog key "The game uses %lld of these").
     */
    fun pickNote(itemPickCount: Int): String = "The game uses $itemPickCount of these"

    /** A bundle row's button and its TalkBack custom action (iOS `ItemInfoDetailViewController.detailsButton`). */
    const val DETAILS: String = "Details"

    /** The "Details" button's TalkBack name (iOS catalog key "Details for %@"). */
    fun detailsFor(name: String): String = "Details for $name"

    /** The Traveling Cart tag's TalkBack name (iOS `ItemInfoDetailViewController.tags(for:)`). */
    const val TRAVELING_MERCHANT: String = "Traveling Merchant"

    /** The Joja state's search field (ASV-213). iOS `CommunityCenterJojaViewModel.placeholder`. */
    const val JOJA_SEARCH_PLACEHOLDER: String = CommunityCenterJoja.SEARCH_PLACEHOLDER
}
