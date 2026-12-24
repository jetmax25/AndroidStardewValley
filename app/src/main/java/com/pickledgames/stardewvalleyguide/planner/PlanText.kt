package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.trn
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import java.text.NumberFormat
import java.util.Locale

/**
 * The season plan's words (iOS `PlanText` and `SeasonPlanViewModel`'s strings at `034ccf35`; plurals from its
 * `Localizable.xcstrings`), translated on each read. Gold keeps the US grouping.
 */
object PlanText {
    val FEATURE_NAME: String get() = tr("Season plan")
    val SEASON_TITLE: String get() = tr("Season")
    val QUALITY_TITLE: String get() = tr("Sell quality")
    val CROP_TITLE: String get() = tr("Crop")
    val COUNT_TITLE: String get() = tr("How many")
    val DAY_TITLE: String get() = tr("Plant day")
    val FERTILIZER_TITLE: String get() = tr("Fertilizer")
    val NO_FERTILIZER: String get() = tr("None")
    val REPLANT_TITLE: String get() = tr("Re-plant")
    val REPLANT_NO: String get() = tr("No")
    val REPLANT_AFTER_HARVEST: String get() = tr("After each harvest")
    val ADD_PLANTING_TITLE: String get() = tr("Add planting")
    val CANCEL_TITLE: String get() = tr("Cancel")
    val REPLANT_NOTE: String get() = tr("Re-planting buys seed again for each planting.")
    val ADD_TITLE: String get() = tr("Add to plan")
    val COMMIT_TITLE: String get() = tr("Commit to farm")
    val REMOVE_TITLE: String get() = tr("Remove")
    val EMPTY_TEXT: String get() = tr("No plantings yet: tap Add planting.")
    val NO_CROPS_TEXT: String get() = tr("No crops to plant in this season.")

    fun season(season: Season): String = when (season) {
        Season.SPRING -> tr("Spring")
        Season.SUMMER -> tr("Summer")
        Season.FALL -> tr("Fall")
        Season.WINTER -> tr("Winter")
    }

    fun quality(quality: CropQuality): String = when (quality) {
        CropQuality.NORMAL -> tr("Base")
        CropQuality.SILVER -> tr("Silver")
        CropQuality.GOLD -> tr("Gold")
        CropQuality.IRIDIUM -> tr("Iridium")
    }

    fun replant(replant: Boolean): String = if (replant) REPLANT_AFTER_HARVEST else REPLANT_NO

    /** "Spring 5"; the year only when it is given and differs from [inYear]. */
    fun date(date: FarmDate, inYear: Int? = null): String {
        val base = "${season(date.season)} ${date.day}"
        return if (inYear == null || date.year == inYear) base else trc("FarmPlannerFeature", "%@, Year %@", base, date.year)
    }

    /** Whole gold, grouped: "1,200g", "-50g". */
    fun gold(amount: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(amount.toLong()) + "g"

    fun totalText(profit: Int): String = tr("Season total: %@ profit", gold(profit))

    fun totalDetail(seed: Int, sales: Int): String = tr("Seed %@ · sales %@", gold(seed), gold(sales))

    fun cropUntil(crop: String, until: String): String = tr("%@ until %@", crop, until)

    fun laterSeasonNote(season: Season, items: List<String>): String =
        tr("Includes harvests after %@: %@.", season(season), items.joinToString(", "))

    fun committed(count: Int): String =
        trn(count, "Added %lld planting to My plantings.", "Added %lld plantings to My plantings.")

    fun rowTitle(count: Int, crop: String): String = "$count $crop"

    fun planted(date: String): String = tr("Planted %@", date)

    fun tooLateBy(season: Season, day: Int): String = tr("too late to harvest: plant by %@ %@", season(season), day)

    val TOO_LATE: String get() = tr("too late to harvest this season")

    fun doesNotGrow(season: Season): String = tr("does not grow in %@", season(season))

    val CANNOT_BE_PLANNED: String get() = tr("cannot be planned")
    val NO_HARVEST: String get() = tr("no harvest")
    val NO_SELL_PRICE: String get() = tr("no sell price")

    fun replanted(times: Int): String = trn(times, "re-planted %lld time", "re-planted %lld times")

    fun oneHarvest(date: String): String = tr("1 harvest: %@", date)

    fun harvests(count: Int, from: String, to: String): String = tr("%@ harvests: %@ to %@", count, from, to)

    fun seed(cost: Int): String = tr("seed %@", gold(cost))

    fun profit(profit: Int): String = tr("profit %@", gold(profit))
}
