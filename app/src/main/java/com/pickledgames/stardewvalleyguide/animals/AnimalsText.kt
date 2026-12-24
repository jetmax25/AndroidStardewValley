package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trn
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
    val ROSTER_PLACEHOLDER: String get() = tr("Search animals")

    /** The roster's bar title and the chores' first row. */
    val ROSTER_SCREEN_NAME: String get() = tr("My animals")

    /** The roster's "Add animal" row and the add form's title. */
    val ADD_ANIMAL: String get() = tr("Add animal")

    /** The roster's message row when the farm has no animal or pet. */
    val ROSTER_NONE_YET: String get() = tr("No animals yet. Add your animals and pets with Add animal.")

    /** The roster row's remove action and the page's remove button. */
    val REMOVE_ANIMAL: String get() = tr("Remove animal")

    /** A pet's place in a roster subtitle. */
    val PET: String get() = tr("Pet")

    // The editor (iOS `AnimalEditorModel`).

    val EDIT_ANIMAL: String get() = tr("Edit animal")
    val SAVE_ADD: String get() = tr("Add")
    val SAVE_EDIT: String get() = tr("Save")
    val TYPE: String get() = tr("Type")
    val NAME_OPTIONAL: String get() = tr("Name (optional)")

    // The animal page (iOS `AnimalDetailViewModel`).

    val ARTISAN: String get() = tr("Artisan")
    val EDIT: String get() = tr("Edit")
    val PRODUCTS: String get() = tr("Products")
    val RANCHER_NOTE: String get() = tr("Raw prices are before the Rancher profession.")
    val BORN_GROWN: String get() = tr("Born grown")
    val NO_RAW_PRICE: String get() = tr("no raw price")

    /** "How many: 3": the editor's stepper (iOS `AnimalsViews.swift`, `How many: %@`). */
    fun howMany(count: Int): String = tr("How many: %@", count)

    /** "Lives in: Coop". */
    fun livesIn(building: String): String = tr("Lives in: %@", building)

    /** "Grown in 4 days" (iOS `Grown in %@ days`: a formatted figure, no plural variant). */
    fun grownIn(days: Int): String = tr("Grown in %@ days", days)

    /** "Marnie sells it for 8000g". */
    fun marnieSells(price: Int): String = tr("Marnie sells it for %@g", price)

    /** "raw 50g". */
    fun raw(price: Int): String = tr("raw %@g", price)

    /** "Open Egg": a product row's action. */
    fun open(name: String): String = tr("Open %@", name)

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
    fun every(days: Int): String = trn(days, "Every day", "Every %lld days")

    /** What a product is collected with, in the game's words; null when it is picked up. */
    fun tool(tool: AnimalTool): String? = when (tool) {
        AnimalTool.PAIL -> "Milk Pail"
        AnimalTool.SHEARS -> "Shears"
        AnimalTool.NONE -> null
    }

    /** "1 animal", "3 animals" (the catalog's `%lld animals` plural; the chores' count is the same words). */
    fun animalCount(count: Int): String = AnimalChoresText.animalCount(count)
}
