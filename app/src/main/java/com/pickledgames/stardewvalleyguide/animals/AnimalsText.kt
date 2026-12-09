package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.machines.ArtisanText

/**
 * The My animals, animal editor and animal page words (ASV-466): iOS `AnimalsText` (`AnimalsText.swift:7-66` at
 * `034ccf35`) and the strings of `AnimalRosterViewModel.swift` and `AnimalDetailViewModels.swift`, with the English
 * plural variants of the feature's string catalog (`Every %lld days`, `%lld hours`, `%lld minutes`, `%lld animals`).
 * Wording only: every number is FarmCalc's or the table's. English until S9 (D9).
 *
 * The number, gold, days and duration rules are [ArtisanText]'s: iOS copies them into `AnimalsText` because a Swift
 * feature cannot import another; Android calls the one copy (half away from zero, one decimal, none when whole).
 */
object AnimalsText {
    // My animals (iOS `AnimalRosterViewModel`).

    /** The roster's search field. */
    const val ROSTER_PLACEHOLDER = "Search animals"

    /** The roster's bar title and the chores' first row. */
    const val ROSTER_SCREEN_NAME = "My animals"

    /** The roster's "Add animal" row and the add form's title. */
    const val ADD_ANIMAL = "Add animal"

    /** The roster's message row when the farm has no animal or pet. */
    const val ROSTER_NONE_YET = "No animals yet. Add your animals and pets with Add animal."

    /** The roster row's remove action and the page's remove button. */
    const val REMOVE_ANIMAL = "Remove animal"

    /** A pet's place in a roster subtitle. */
    const val PET = "Pet"

    // The editor (iOS `AnimalEditorModel`).

    const val EDIT_ANIMAL = "Edit animal"
    const val SAVE_ADD = "Add"
    const val SAVE_EDIT = "Save"
    const val TYPE = "Type"
    const val NAME_OPTIONAL = "Name (optional)"

    // The animal page (iOS `AnimalDetailViewModel`).

    const val ARTISAN = "Artisan"
    const val EDIT = "Edit"
    const val PRODUCTS = "Products"
    const val RANCHER_NOTE = "Raw prices are before the Rancher profession."
    const val BORN_GROWN = "Born grown"
    const val NO_RAW_PRICE = "no raw price"

    /** "How many: 3": the editor's stepper (iOS `AnimalsViews.swift`, `How many: %@`). */
    fun howMany(count: Int): String = "How many: $count"

    /** "Lives in: Coop". */
    fun livesIn(building: String): String = "Lives in: $building"

    /** "Grown in 4 days" (iOS `Grown in %@ days`: a formatted figure, no plural variant). */
    fun grownIn(days: Int): String = "Grown in $days days"

    /** "Marnie sells it for 8000g". */
    fun marnieSells(price: Int): String = "Marnie sells it for ${price}g"

    /** "raw 50g". */
    fun raw(price: Int): String = "raw ${price}g"

    /** "Open Egg": a product row's action. */
    fun open(name: String): String = "Open $name"

    /** "White Chicken · Coop": a named entry's roster subtitle. */
    fun subtitle(typeName: String, place: String): String = "$typeName · $place"

    // AnimalsText.swift.

    /** "190", "12.5" ([ArtisanText.number]). */
    fun number(value: Double): String = ArtisanText.number(value)

    /** "190g". */
    fun gold(value: Double): String = ArtisanText.gold(value)

    /** FarmCalc's days: "3 hours", "3 hours 20 minutes" under a day, else "4 days", "1 day" ([ArtisanText.days]). */
    fun days(days: Double): String = ArtisanText.days(days)

    /** "50 minutes", "1 hour", "3 hours 20 minutes". */
    fun duration(minutes: Int): String = ArtisanText.duration(minutes)

    /** A quality's name. */
    fun title(quality: CropQuality): String = ArtisanText.title(quality)

    /** "Every day", "Every 3 days" (the catalog's `Every %lld days` plural: one is "Every day"). */
    fun every(days: Int): String = if (days == 1) "Every day" else "Every $days days"

    /** What a product is collected with, in the game's words; null when it is picked up. */
    fun tool(tool: AnimalTool): String? = when (tool) {
        AnimalTool.PAIL -> "Milk Pail"
        AnimalTool.SHEARS -> "Shears"
        AnimalTool.NONE -> null
    }

    /** "1 animal", "3 animals" (the catalog's `%lld animals` plural; the chores' count is the same words). */
    fun animalCount(count: Int): String = AnimalChoresText.animalCount(count)
}
