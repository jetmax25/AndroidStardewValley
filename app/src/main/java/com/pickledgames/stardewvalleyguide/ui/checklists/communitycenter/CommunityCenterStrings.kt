package com.pickledgames.stardewvalleyguide.ui.checklists.communitycenter

import com.pickledgames.stardewvalleyguide.checklists.communitycenter.BundleShoppingList
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterJoja
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterListModel
import com.pickledgames.stardewvalleyguide.l10n.tr

/** The words the Community Center screens say. English only until the languages ticket (S9, decision D9). */
object CommunityCenterStrings {
    /** The bar title and the placeholders' feature name. iOS `CommunityCenterListViewController.title`. */
    val TITLE: String get() = tr("Community Center")

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.communityCenter`). */
    val SEARCH_PLACEHOLDER: String get() = CommunityCenterListModel.SEARCH_PLACEHOLDER

    /** The leading line while the farm shows the Remixed set. iOS `CommunityCenterListViewController.remixedLine`. */
    val REMIXED_LINE: String get() = tr("Remixed bundles — change in Farm Settings")

    /** The shopping list's bar title (ASV-214). iOS `CommunityCenterShoppingViewModel.title`. */
    val SHOPPING_TITLE: String get() = BundleShoppingList.TITLE

    /** The row over the controls that opens the shopping list: that screen's name. iOS `shoppingRowTitle`. */
    val SHOPPING_ROW: String get() = SHOPPING_TITLE

    /** The shopping list's search field. iOS `CommunityCenterShoppingViewModel.placeholder`. */
    val SHOPPING_SEARCH_PLACEHOLDER: String get() = BundleShoppingList.PLACEHOLDER

    /** A Remixed slot's button under its plank. iOS `CommunityCenterSlotHeader.changeTitle`. */
    val CHANGE: String get() = tr("Change")

    /**
     * The footer under a bundle that lists more items than the game draws, built from its `itemPickCount` (iOS
     * `CommunityCenterBundle.pickNote`, catalog key "The game uses %lld of these").
     */
    fun pickNote(itemPickCount: Int): String = tr("The game uses %@ of these", itemPickCount)

    /** A bundle row's button and its TalkBack custom action (iOS `ItemInfoDetailViewController.detailsButton`). */
    val DETAILS: String get() = tr("Details")

    /** The Traveling Cart tag's TalkBack name (iOS `ItemInfoDetailViewController.tags(for:)`). */
    val TRAVELING_MERCHANT: String get() = tr("Traveling Merchant")

    /** The Joja state's search field (ASV-213). iOS `CommunityCenterJojaViewModel.placeholder`. */
    val JOJA_SEARCH_PLACEHOLDER: String get() = CommunityCenterJoja.SEARCH_PLACEHOLDER
}
