package com.pickledgames.stardewvalleyguide.search

/**
 * The words global search says (iOS: SearchFeature's `Localizable.xcstrings`, English source).
 * English only for now: the languages ticket (S9, decision D9) moves them to string resources with
 * the iOS translations. Kept in one place so that move is one file.
 *
 * iOS source (at `034ccf35`): `Packages/SearchFeature/Sources/SearchFeature/SearchResultsViewController.swift`
 * and `SearchFeature.swift` (`SearchFeatureFactory.placeholder`).
 */
object SearchStrings {
    /** The field's placeholder. iOS: `SearchFeatureFactory.placeholder`. */
    const val PLACEHOLDER: String = "Search items, villagers, bundles"

    /** Nothing typed. iOS: `SearchResultsViewController.promptText`. */
    const val PROMPT: String = "Search the guide"

    /** iOS: `SearchResultsViewController.promptDetail`. */
    const val PROMPT_DETAIL: String = "Find items, villagers, bundles, recipes and museum entries."

    /** iOS: `SearchResultsViewController.noMatchDetail`. */
    const val NO_MATCH_DETAIL: String = "Check the spelling, or try fewer letters."

    /** The field's clear button, once it has text. iOS: "Clear". */
    const val CLEAR: String = "Clear"

    /** What TalkBack calls the clear button. iOS: "Clear search". */
    const val CLEAR_SEARCH: String = "Clear search"

    /** The no-match title; [query] is already trimmed and shortened ([SearchViewModel.echo]). iOS: "No results for “%@”". */
    fun noResults(query: String): String = "No results for “$query”"

    /** A kind's plank: the plural. iOS: `SearchResultsViewController.title(of:)`. */
    fun title(kind: SearchKind): String = when (kind) {
        SearchKind.ITEM -> "Items"
        SearchKind.VILLAGER -> "Villagers"
        SearchKind.BUNDLE -> "Bundles"
        SearchKind.RECIPE -> "Recipes"
        SearchKind.MUSEUM -> "Museum"
        SearchKind.MONSTER -> "Monsters"
        SearchKind.FESTIVAL -> "Festivals"
        SearchKind.MACHINE -> "Machines"
        SearchKind.ANIMAL -> "Animals"
        SearchKind.CRAFTING -> "Crafting"
        SearchKind.UPGRADE -> "Buildings & upgrades"
        SearchKind.QUEST -> "Quests"
        SearchKind.SECRET_NOTE -> "Secret notes"
        SearchKind.SKILL -> "Skills"
        SearchKind.SHOP -> "Shops"
        SearchKind.ACHIEVEMENT -> "Achievements"
        SearchKind.HEART_EVENT -> "Heart events"
    }

    /**
     * A kind in the singular, which a row says last to TalkBack: the plank says the kind on screen, a row
     * read alone must say it too. iOS: `SearchResultsViewController.singular(of:)`.
     */
    fun singular(kind: SearchKind): String = when (kind) {
        SearchKind.ITEM -> "Item"
        SearchKind.VILLAGER -> "Villager"
        SearchKind.BUNDLE -> "Bundle"
        SearchKind.RECIPE -> "Recipe"
        SearchKind.MUSEUM -> "Museum"
        SearchKind.MONSTER -> "Monster"
        SearchKind.FESTIVAL -> "Festival"
        SearchKind.MACHINE -> "Machine"
        SearchKind.ANIMAL -> "Animal"
        SearchKind.CRAFTING -> "Crafting recipe"
        SearchKind.UPGRADE -> "Building or upgrade"
        SearchKind.QUEST -> "Quest"
        SearchKind.SECRET_NOTE -> "Secret note"
        SearchKind.SKILL -> "Skill"
        SearchKind.SHOP -> "Shop"
        SearchKind.ACHIEVEMENT -> "Achievement"
        SearchKind.HEART_EVENT -> "Heart event"
    }

    /** What TalkBack reads for a result row: title, subtitle, singular kind. iOS: `cellForRowAt`'s label. */
    fun rowLabel(entity: SearchEntity): String =
        listOfNotNull(entity.title, entity.subtitle, singular(entity.kind)).joinToString(", ")
}
