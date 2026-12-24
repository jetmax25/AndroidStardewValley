package com.pickledgames.stardewvalleyguide.ui.checklists.cooking

import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/** The words the Cooking screens say. English only until the languages ticket (S9, decision D9). */
object CookingStrings {
    /** The bar title and the placeholder's feature name. iOS `CookingListViewController.title`. */
    val TITLE: String get() = tr("Cooking")

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.cooking`). */
    val SEARCH_PLACEHOLDER: String get() = CookingModel.PLACEHOLDER

    /** What TalkBack reads for a row's gold tag: "35 gold". iOS `"\(price) gold"`. */
    fun gold(price: Int): String = tr("%@ gold", price)

    /** What TalkBack reads for a row's health tag: "22 health". iOS `"\(health) health"`. */
    fun health(health: Int): String = tr("%@ health", health)

    /** What TalkBack reads for a row's energy tag: "50 energy". iOS `"\(energy) energy"`. */
    fun energy(energy: Int): String = tr("%@ energy", energy)

    /** The dish detail's ingredients plank. iOS `CookingDetailViewController.Section.recipe`. */
    val RECIPE: String get() = tr("Recipe")

    /** The dish detail's sources plank. iOS `Section.howToGet`. */
    val HOW_TO_GET: String get() = tr("How To Get")

    /** The dish detail's toggle while the dish is not cooked. iOS "Mark Complete". */
    val MARK_COMPLETE: String get() = tr("Mark Complete")

    /** The dish detail's toggle once the dish is cooked. iOS "Mark Incomplete". */
    val MARK_INCOMPLETE: String get() = tr("Mark Incomplete")

    /** The toggle's title for [isCompleted]. iOS `retitleToggle`. */
    fun toggleTitle(isCompleted: Boolean): String = if (isCompleted) MARK_INCOMPLETE else MARK_COMPLETE

    /**
     * What TalkBack reads as the toggle's state: "Cooked, checked" / "Cooked, not checked". iOS
     * `exposeToggleState("Cooked", isOn:)` (`StardewFontBindings.swift:279-282`).
     */
    fun cookedState(isCompleted: Boolean): String = "${trc("CookingFeature", "Cooked")}, ${if (isCompleted) "checked" else "not checked"}"
}
