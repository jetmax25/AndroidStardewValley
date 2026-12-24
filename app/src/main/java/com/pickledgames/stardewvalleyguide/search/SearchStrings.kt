package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * The words global search says (iOS: SearchFeature's `Localizable.xcstrings`, English source).
 * Each is translated when it is read (ASV-661, decision D9). The index stays English.
 *
 * iOS source (at `034ccf35`): `Packages/SearchFeature/Sources/SearchFeature/SearchResultsViewController.swift`
 * and `SearchFeature.swift` (`SearchFeatureFactory.placeholder`).
 */
object SearchStrings {
    /** The field's placeholder. iOS: `SearchFeatureFactory.placeholder`. */
    val PLACEHOLDER: String get() = tr("Search items, villagers, bundles")

    /** Nothing typed. iOS: `SearchResultsViewController.promptText`. */
    val PROMPT: String get() = tr("Search the guide")

    /** iOS: `SearchResultsViewController.promptDetail`. */
    val PROMPT_DETAIL: String get() = tr("Find items, villagers, bundles, recipes and museum entries.")

    /** iOS: `SearchResultsViewController.noMatchDetail`. */
    val NO_MATCH_DETAIL: String get() = tr("Check the spelling, or try fewer letters.")

    /** The field's clear button, once it has text. iOS: "Clear". */
    val CLEAR: String get() = tr("Clear")

    /** What TalkBack calls the clear button. iOS: "Clear search". */
    val CLEAR_SEARCH: String get() = tr("Clear search")

    /** The no-match title; [query] is already trimmed and shortened ([SearchViewModel.echo]). iOS: "No results for “%@”". */
    fun noResults(query: String): String = tr("No results for “%@”", query)

    /** A kind's plank: the plural. iOS: `SearchResultsViewController.title(of:)`. */
    fun title(kind: SearchKind): String = when (kind) {
        SearchKind.ITEM -> tr("Items")
        SearchKind.VILLAGER -> tr("Villagers")
        SearchKind.BUNDLE -> tr("Bundles")
        SearchKind.RECIPE -> trc("SearchFeature", "Recipes")
        SearchKind.MUSEUM -> tr("Museum")
        SearchKind.MONSTER -> tr("Monsters")
        SearchKind.FESTIVAL -> tr("Festivals")
        SearchKind.MACHINE -> tr("Machines")
        SearchKind.ANIMAL -> tr("Animals")
        SearchKind.CRAFTING -> tr("Crafting")
        SearchKind.UPGRADE -> tr("Buildings & upgrades")
        SearchKind.QUEST -> tr("Quests")
        SearchKind.SECRET_NOTE -> tr("Secret notes")
        SearchKind.SKILL -> tr("Skills")
        SearchKind.SHOP -> tr("Shops")
        SearchKind.ACHIEVEMENT -> tr("Achievements")
        SearchKind.HEART_EVENT -> tr("Heart events")
    }

    /**
     * A kind in the singular, which a row says last to TalkBack: the plank says the kind on screen, a row
     * read alone must say it too. iOS: `SearchResultsViewController.singular(of:)`.
     */
    fun singular(kind: SearchKind): String = when (kind) {
        SearchKind.ITEM -> tr("Item")
        SearchKind.VILLAGER -> tr("Villager")
        SearchKind.BUNDLE -> tr("Bundle")
        SearchKind.RECIPE -> tr("Recipe")
        SearchKind.MUSEUM -> tr("Museum")
        SearchKind.MONSTER -> tr("Monster")
        SearchKind.FESTIVAL -> tr("Festival")
        SearchKind.MACHINE -> tr("Machine")
        SearchKind.ANIMAL -> tr("Animal")
        SearchKind.CRAFTING -> tr("Crafting recipe")
        SearchKind.UPGRADE -> tr("Building or upgrade")
        SearchKind.QUEST -> tr("Quest")
        SearchKind.SECRET_NOTE -> tr("Secret note")
        SearchKind.SKILL -> tr("Skill")
        SearchKind.SHOP -> trc("SearchFeature", "Shop")
        SearchKind.ACHIEVEMENT -> tr("Achievement")
        SearchKind.HEART_EVENT -> tr("Heart event")
    }

    /** What TalkBack reads for a result row: title, subtitle, singular kind. iOS: `cellForRowAt`'s label. */
    fun rowLabel(entity: SearchEntity): String =
        listOfNotNull(entity.shownTitle, entity.shownSubtitle, singular(entity.kind)).joinToString(", ")
}
