package com.pickledgames.stardewvalleyguide.ui.checklists.museum

import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.l10n.tr

/** The words the Museum screens say. English only until the languages ticket (S9, decision D9). */
object MuseumStrings {
    /** The bar title and the placeholder's feature name. iOS `MuseumListViewController.title`. */
    val TITLE: String get() = tr("Museum")

    /** The list's search field (iOS `StardewListHeaderView.Placeholder.museum`). */
    val SEARCH_PLACEHOLDER: String get() = MuseumModel.SEARCH_PLACEHOLDER

    /** The detail's places plank (iOS `MuseumDetailViewController.Section.locations`). */
    val LOCATIONS: String get() = tr("Locations")

    /** The detail's text plank (iOS `Section.description`). */
    val DESCRIPTION: String get() = tr("Description")

    /** The detail's button while the row is not donated (iOS `retitleToggle`). */
    val MARK_DONATED: String get() = tr("Mark Donated")

    /** The detail's button once the row is donated (iOS `retitleToggle`). */
    val MARK_NOT_DONATED: String get() = tr("Mark Not Donated")

    /** What TalkBack reads as the button's state once donated (iOS `exposeToggleState("Donated", isOn:)`). */
    val DONATED: String get() = tr("Donated")

    /** The button's spoken state while the row is not donated. */
    val NOT_DONATED: String get() = tr("Not donated")

    /** The button's spoken state for [isDonated]. */
    fun donatedState(isDonated: Boolean): String = if (isDonated) DONATED else NOT_DONATED
}
