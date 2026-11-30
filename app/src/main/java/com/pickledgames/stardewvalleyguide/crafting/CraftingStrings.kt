package com.pickledgames.stardewvalleyguide.crafting

/**
 * The app's words for crafting: iOS `CraftingText` (`CraftingText.swift:5-29` at `034ccf35`) and the list's words
 * (`CraftingViewModels.swift:36-48`). Never a raw enum value on screen. English until the languages ticket (S9, D9).
 */
object CraftingStrings {
    /** The bar title of the list, equal to the hub row's title. */
    const val TITLE: String = "Crafting"

    /** The list's search placeholder. Frozen once shipped (iOS R12). */
    const val PLACEHOLDER: String = "Search recipes"

    const val LEARNED: String = "Learned"
    const val NONE_CHOSEN: String = "None chosen"
    const val ANY: String = "All"
    const val MATERIALS: String = "Materials"
    const val HAVE_MATERIALS: String = "I have the materials"
    const val ALL_RECIPES: String = "All recipes"
    const val LEARNED_ONLY: String = "Learned only"
    const val CATEGORY: String = "Category"
    const val UNLOCK: String = "Unlock"

    /** The row that opens the materials picker. iOS `MaterialsPickerViewModel.screenName`. */
    const val INGREDIENTS_I_HAVE: String = "Ingredients I have"

    /** "3 chosen": under "Ingredients I have". */
    fun chosen(count: Int): String = "$count chosen"

    /** "Crafted 3 / 149". */
    fun crafted(crafted: Int, total: Int): String = "Crafted $crafted / $total"

    /** "Wood × 50", "Any Fish", "Torch": an ingredient or output and how many. */
    fun quantity(count: Int, name: String): String = if (count > 1) "$name × $count" else name

    /** The unlock filter's choice for [kind]. */
    fun title(kind: CraftingUnlockKind): String = when (kind) {
        CraftingUnlockKind.DEFAULT -> "Known from the start"
        CraftingUnlockKind.SKILL_LEVEL -> "Skill level"
        CraftingUnlockKind.FRIENDSHIP -> "Friendship"
        CraftingUnlockKind.PURCHASE -> "Bought"
        CraftingUnlockKind.QUEST -> "Quest"
        CraftingUnlockKind.SPECIAL_ORDER -> "Special order"
        CraftingUnlockKind.MASTERY -> "Mastery"
        CraftingUnlockKind.OTHER -> "Other"
    }
}
