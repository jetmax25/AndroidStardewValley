package com.pickledgames.stardewvalleyguide.crafting

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/**
 * The app's words for crafting: iOS `CraftingText` (`CraftingText.swift:5-29` at `034ccf35`) and the list's words
 * (`CraftingViewModels.swift:36-48`). Never a raw enum value on screen. English until the languages ticket (S9, D9).
 */
object CraftingStrings {
    /** The bar title of the list, equal to the hub row's title. */
    val TITLE: String get() = tr("Crafting")

    /** The list's search placeholder. Frozen once shipped (iOS R12). */
    val PLACEHOLDER: String get() = tr("Search recipes")

    val LEARNED: String get() = tr("Learned")
    val NONE_CHOSEN: String get() = tr("None chosen")
    val ANY: String get() = trc("CraftingFeature", "All")
    val MATERIALS: String get() = tr("Materials")
    val HAVE_MATERIALS: String get() = tr("I have the materials")
    val ALL_RECIPES: String get() = tr("All recipes")
    val LEARNED_ONLY: String get() = tr("Learned only")
    val CATEGORY: String get() = tr("Category")
    val UNLOCK: String get() = tr("Unlock")

    /** The row that opens the materials picker. iOS `MaterialsPickerViewModel.screenName`. */
    val INGREDIENTS_I_HAVE: String get() = tr("Ingredients I have")

    /** "3 chosen": under "Ingredients I have". */
    fun chosen(count: Int): String = tr("%@ chosen", count)

    /** "Crafted 3 / 149". */
    fun crafted(crafted: Int, total: Int): String = tr("Crafted %@ / %@", crafted, total)

    /** "Wood × 50", "Any Fish", "Torch": an ingredient or output and how many. */
    fun quantity(count: Int, name: String): String = if (count > 1) "$name × $count" else name

    /** The unlock filter's choice for [kind]. */
    fun title(kind: CraftingUnlockKind): String = when (kind) {
        CraftingUnlockKind.DEFAULT -> tr("Known from the start")
        CraftingUnlockKind.SKILL_LEVEL -> tr("Skill level")
        CraftingUnlockKind.FRIENDSHIP -> tr("Friendship")
        CraftingUnlockKind.PURCHASE -> trc("CraftingFeature", "Bought")
        CraftingUnlockKind.QUEST -> tr("Quest")
        CraftingUnlockKind.SPECIAL_ORDER -> tr("Special order")
        CraftingUnlockKind.MASTERY -> tr("Mastery")
        CraftingUnlockKind.OTHER -> tr("Other")
    }
}
