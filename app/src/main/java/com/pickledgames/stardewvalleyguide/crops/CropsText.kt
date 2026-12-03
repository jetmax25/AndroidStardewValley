package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.Season
import java.util.Locale

/**
 * The Crops list's words: iOS `CropsListViewController` (`Packages/CropsFeature/Sources/CropsFeature/
 * CropsListViewController.swift` at `034ccf35`) and `Crop.goldPerDayText` (`Crop.swift`). English until the languages
 * ticket (S9, D9). The section keys a pill row matches are [CropsListModel]'s constants, never these words.
 */
object CropsText {
    const val SCREEN_TITLE = "Crops"
    const val PLACEHOLDER = "Search crops"

    // The sheet's sections and their choices (iOS `filterSections`, `toggleSection`).
    const val SEASON_TITLE = "Season"
    const val ALL_SEASONS_TITLE = "All seasons"
    const val ALL_PILL_TITLE = "All"
    const val PRICE_TITLE = "Price"
    const val TIME_TITLE = "Time"
    const val GOLD_PER_DAY_TITLE = "Gold/Day"
    const val TOO_LATE_TITLE = "Too late to plant"
    const val TOO_LATE_HIDE_TITLE = "Hide"
    const val TOO_LATE_SHOW_TITLE = "Show"
    const val GIANT_TITLE = "Giant crops"
    const val GIANT_ONLY_TITLE = "Giant only"
    const val REGROWING_TITLE = "Regrowing"
    const val REGROWING_ONLY_TITLE = "Regrowing only"
    const val ALL_CROPS_TITLE = "All crops"

    /** Section 1's header (iOS `fruitTreesTitle`). */
    const val FRUIT_TREES_TITLE = "Fruit trees"

    /** The last row's title (iOS `PlantingsViewModel.screenName`). */
    const val MY_PLANTINGS_TITLE = "My plantings"

    /** The "My plantings" row's subtitle: every planting not marked Harvested. */
    fun growing(count: Int): String = "$count growing"

    /** "Spring": iOS `rawValue.capitalized`. */
    fun seasonTitle(season: Season): String = season.raw.replaceFirstChar { it.uppercaseChar() }

    /** "Spring, Summer". */
    fun seasons(seasons: List<Season>): String = seasons.joinToString(", ", transform = ::seasonTitle)

    // A crop row's figures: what is drawn, then what a screen reader says.

    fun seedsLabel(price: Int): String = "Seeds $price gold"

    fun sellsForLabel(price: Int): String = "sells for $price gold"

    /** "10 (3)" for a crop that regrows every 3 days, else "10". */
    fun days(growthDays: Int, regrowthDays: Int?): String =
        if (regrowthDays != null) "$growthDays ($regrowthDays)" else "$growthDays"

    /** "10 days, regrows every 3 days", else "10 days" (iOS says "1 days" too). */
    fun daysLabel(growthDays: Int, regrowthDays: Int?): String =
        if (regrowthDays != null) "$growthDays days, regrows every $regrowthDays days" else "$growthDays days"

    fun perDay(goldPerDay: String): String = "$goldPerDay/day"

    fun perDayLabel(goldPerDay: String): String = "$goldPerDay gold a day"

    fun lastSafeDay(day: Int): String = "Last safe day: $day"

    fun lastSafeDayLabel(day: Int): String = "last safe day $day"

    // A fruit tree row's figures.

    fun fruitsInLabel(seasons: String): String = "fruits in $seasons"

    fun daysToMatureLabel(days: Int): String = "$days days to mature"

    fun saplingLabel(price: Int): String = "sapling $price gold"

    /**
     * Gold per day with at most two decimals and no trailing zeros, so `-15.0` reads `-15` and `3.75` stays: iOS
     * `Crop.goldPerDayText` (`%.2f` in `en_US_POSIX`, then the trailing `0`s and `.` dropped). Never the device's locale.
     */
    fun goldPerDay(value: Double): String {
        val text = String.format(Locale.ROOT, "%.2f", value)
        if (!text.contains('.')) return text
        return text.trimEnd('0').removeSuffix(".")
    }
}
