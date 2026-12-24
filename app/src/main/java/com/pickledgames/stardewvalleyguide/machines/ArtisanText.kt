package com.pickledgames.stardewvalleyguide.machines

import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.trn
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

/**
 * The Machines screens' words for FarmCalc's figures: iOS `ArtisanText`
 * (`Packages/ArtisanFeature/Sources/ArtisanFeature/ArtisanText.swift` at `034ccf35`), with the English plural variants
 * of its string catalog (`%lld hours`, `%lld minutes`, `%lld recipes`). Wording only: every number is FarmCalc's or the
 * table's. English until S9 (D9).
 */
object ArtisanText {
    /** The machine list's search field (iOS `MachineListViewModel.placeholder`). */
    val PLACEHOLDER: String get() = tr("Search machines")

    /** The machine list's bar title and the Machines root's first row (iOS `MachineListViewModel.screenName`). */
    val LIST_SCREEN_NAME: String get() = tr("Machine list")

    /** The machine page's box (iOS `MachineDetailViewModel.ownedTitle`). */
    val OWNED_TITLE: String get() = trc("ArtisanFeature", "Owned")

    /** The machine page's recipes plank (iOS `MachineDetailViewModel.recipesTitle`). */
    val RECIPES_TITLE: String get() = trc("ArtisanFeature", "Recipes")

    /**
     * "1650", "12.5": rounded half away from zero to one decimal, none when whole (iOS `number`: Swift's `rounded()` is
     * `.toNearestOrAwayFromZero`). Kotlin's `roundToInt` and `Math.round` round a half up (`-2.5` → `-2`) and
     * `kotlin.math.round` rounds it to even, so the rounding is written out: `2.25` reads "2.3" and `-2.25` reads "-2.3".
     */
    fun number(value: Double): String {
        val tenths = roundHalfAwayFromZero(value * 10)
        return if (tenths % 10 == 0.0) {
            (tenths / 10).toLong().toString()
        } else {
            String.format(Locale.ROOT, "%.1f", tenths / 10)
        }
    }

    /** A table multiplier as the wiki prints it: "2.25", "7.5", "3" (no rounding; iOS `multiplier`). */
    fun multiplier(value: Double): String =
        if (value == floor(value)) value.toLong().toString() else value.toString()

    /** "1650g". */
    fun gold(value: Double): String = "${number(value)}g"

    /**
     * FarmCalc's days (minutes ÷ 1600): under a day in game hours and minutes ("50 minutes", "3 hours 20 minutes"),
     * else "6.3 days", "1 day" (iOS `days`).
     */
    fun days(days: Double): String {
        if (days < 1) {
            return duration(roundHalfAwayFromZero(days * ProcessingTime.MINUTES_PER_DAY).toInt())
        }
        val text = number(days)
        return if (text == "1") tr("1 day") else tr("%@ days", text)
    }

    /** As the wiki prints it: hours and minutes under a day, else days (iOS `time`). */
    fun time(time: ProcessingTime): String = when {
        time is ProcessingTime.Minutes && time.minutes < ProcessingTime.MINUTES_PER_DAY -> duration(time.minutes)
        else -> days(time.days)
    }

    /** "50 minutes", "1 hour", "3 hours 20 minutes" (iOS `duration(minutes:)`, its catalog's plurals). */
    fun duration(minutes: Int): String {
        val hours = minutes / 60
        val rest = minutes % 60
        val parts = buildList {
            if (hours > 0) add(trn(hours, "%lld hour", "%lld hours"))
            if (rest > 0 || hours == 0) add(trn(rest, "%lld minute", "%lld minutes"))
        }
        return parts.joinToString(" ")
    }

    /** "1 recipe", "6 recipes" (the catalog's `%lld recipes` plural). */
    fun recipes(count: Int): String = trn(count, "%lld recipe", "%lld recipes")

    /** "Any Fruit": a recipe that takes any item of a category. */
    fun anyOf(category: String): String = tr("Any %@", category)

    /** "Open Keg": the machine page's row to the machine's own item page. */
    fun open(machineName: String): String = tr("Open %@", machineName)

    /** "550g each". */
    fun each(price: Int): String = tr("%@g each", price)

    /** "3 × the input's price", "2 × the input's price + 50g". */
    fun formula(multiplier: Double, addend: Int): String =
        if (addend == 0) tr("%@ × the input's price", multiplier(multiplier))
        else tr("%@ × the input's price + %@g", multiplier(multiplier), addend)

    /** "uses 1 Coal". */
    fun uses(quantity: Int, fuelName: String): String = tr("uses %@ %@", quantity, fuelName)

    /** A quality's name (iOS `title(of:)`). */
    fun title(quality: CropQuality): String = when (quality) {
        CropQuality.NORMAL -> tr("Normal")
        CropQuality.SILVER -> tr("Silver")
        CropQuality.GOLD -> tr("Gold")
        CropQuality.IRIDIUM -> tr("Iridium")
    }

    /** Swift's `rounded()`: to the nearest whole number, a half away from zero. */
    internal fun roundHalfAwayFromZero(value: Double): Double = sign(value) * floor(abs(value) + 0.5)
}
