package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import java.text.NumberFormat
import java.util.Locale

/**
 * The season plan's words (iOS `PlanText` and `SeasonPlanViewModel`'s strings at `034ccf35`; plurals from its
 * `Localizable.xcstrings`). English until the languages sprint (D9), so gold uses the US grouping.
 */
object PlanText {
    const val FEATURE_NAME = "Season plan"
    const val SEASON_TITLE = "Season"
    const val QUALITY_TITLE = "Sell quality"
    const val CROP_TITLE = "Crop"
    const val COUNT_TITLE = "How many"
    const val DAY_TITLE = "Plant day"
    const val FERTILIZER_TITLE = "Fertilizer"
    const val NO_FERTILIZER = "None"
    const val REPLANT_TITLE = "Re-plant"
    const val REPLANT_NO = "No"
    const val REPLANT_AFTER_HARVEST = "After each harvest"
    const val ADD_PLANTING_TITLE = "Add planting"
    const val CANCEL_TITLE = "Cancel"
    const val REPLANT_NOTE = "Re-planting buys seed again for each planting."
    const val ADD_TITLE = "Add to plan"
    const val COMMIT_TITLE = "Commit to farm"
    const val REMOVE_TITLE = "Remove"
    const val EMPTY_TEXT = "No plantings yet: tap Add planting."
    const val NO_CROPS_TEXT = "No crops to plant in this season."

    fun season(season: Season): String = season.displayName

    fun quality(quality: CropQuality): String = when (quality) {
        CropQuality.NORMAL -> "Base"
        CropQuality.SILVER -> "Silver"
        CropQuality.GOLD -> "Gold"
        CropQuality.IRIDIUM -> "Iridium"
    }

    fun replant(replant: Boolean): String = if (replant) REPLANT_AFTER_HARVEST else REPLANT_NO

    /** "Spring 5"; the year only when it is given and differs from [inYear]. */
    fun date(date: FarmDate, inYear: Int? = null): String {
        val base = "${season(date.season)} ${date.day}"
        return if (inYear == null || date.year == inYear) base else "$base, Year ${date.year}"
    }

    /** Whole gold, grouped: "1,200g", "-50g". */
    fun gold(amount: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(amount.toLong()) + "g"

    fun totalText(profit: Int): String = "Season total: ${gold(profit)} profit"

    fun totalDetail(seed: Int, sales: Int): String = "Seed ${gold(seed)} · sales ${gold(sales)}"

    fun cropUntil(crop: String, until: String): String = "$crop until $until"

    fun laterSeasonNote(season: Season, items: List<String>): String =
        "Includes harvests after ${season(season)}: ${items.joinToString(", ")}."

    fun committed(count: Int): String =
        "Added $count ${if (count == 1) "planting" else "plantings"} to My plantings."

    fun rowTitle(count: Int, crop: String): String = "$count $crop"

    fun planted(date: String): String = "Planted $date"

    fun tooLateBy(season: Season, day: Int): String = "too late to harvest: plant by ${season(season)} $day"

    const val TOO_LATE = "too late to harvest this season"

    fun doesNotGrow(season: Season): String = "does not grow in ${season(season)}"

    const val CANNOT_BE_PLANNED = "cannot be planned"
    const val NO_HARVEST = "no harvest"
    const val NO_SELL_PRICE = "no sell price"

    fun replanted(times: Int): String = "re-planted $times ${if (times == 1) "time" else "times"}"

    fun oneHarvest(date: String): String = "1 harvest: $date"

    fun harvests(count: Int, from: String, to: String): String = "$count harvests: $from to $to"

    fun seed(cost: Int): String = "seed ${gold(cost)}"

    fun profit(profit: Int): String = "profit ${gold(profit)}"
}
