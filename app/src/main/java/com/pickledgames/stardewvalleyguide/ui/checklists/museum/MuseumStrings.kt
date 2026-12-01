package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel

/** The words the Museum screens say. English only until the languages ticket (S9, decision D9). */
object MuseumStrings {
    /** The bar title and the placeholder's feature name. iOS `MuseumListViewController.title`. */
    const val TITLE: String = "Museum"

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.museum`). */
    const val SEARCH_PLACEHOLDER: String = MuseumModel.SEARCH_PLACEHOLDER

    /** The detail's places plank (iOS `MuseumDetailViewController.Section.locations`). */
    const val LOCATIONS: String = "Locations"

    /** The detail's text plank (iOS `Section.description`). */
    const val DESCRIPTION: String = "Description"

    /** The detail's button while the row is not donated (iOS `retitleToggle`). */
    const val MARK_DONATED: String = "Mark Donated"

    /** The detail's button once the row is donated (iOS `retitleToggle`). */
    const val MARK_NOT_DONATED: String = "Mark Not Donated"

    /** What TalkBack reads as the button's state once donated (iOS `exposeToggleState("Donated", isOn:)`). */
    const val DONATED: String = "Donated"

    /** The button's spoken state while the row is not donated. */
    const val NOT_DONATED: String = "Not donated"

    /** The button's spoken state for [isDonated]. */
    fun donatedState(isDonated: Boolean): String = if (isDonated) DONATED else NOT_DONATED
}
