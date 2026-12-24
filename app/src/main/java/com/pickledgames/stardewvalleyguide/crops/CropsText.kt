package com.pickledgames.stardewvalleyguide.crops

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.farmcalc.ProcessingTime
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import com.pickledgames.stardewvalleyguide.l10n.trn
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

/**
 * The Crops list's words: iOS `CropsListViewController` (`Packages/CropsFeature/Sources/CropsFeature/
 * CropsListViewController.swift` at `034ccf35`) and `Crop.goldPerDayText` (`Crop.swift`). The section keys a pill row matches are [CropsListModel]'s constants, never these words.
 */
object CropsText {
    val SCREEN_TITLE: String get() = tr("Crops")
    val PLACEHOLDER: String get() = tr("Search crops")

    // The sheet's sections and their choices (iOS `filterSections`, `toggleSection`).
    val SEASON_TITLE: String get() = tr("Season")
    val ALL_SEASONS_TITLE: String get() = tr("All seasons")
    val ALL_PILL_TITLE: String get() = trc("CropsFeature", "All")
    val PRICE_TITLE: String get() = tr("Price")
    val TIME_TITLE: String get() = trc("CropsFeature", "Time")
    val GOLD_PER_DAY_TITLE: String get() = tr("Gold/Day")
    val TOO_LATE_TITLE: String get() = tr("Too late to plant")
    val TOO_LATE_HIDE_TITLE: String get() = tr("Hide")
    val TOO_LATE_SHOW_TITLE: String get() = tr("Show")
    val GIANT_TITLE: String get() = tr("Giant crops")
    val GIANT_ONLY_TITLE: String get() = tr("Giant only")
    val REGROWING_TITLE: String get() = tr("Regrowing")
    val REGROWING_ONLY_TITLE: String get() = tr("Regrowing only")
    val ALL_CROPS_TITLE: String get() = tr("All crops")

    /** Section 1's header (iOS `fruitTreesTitle`). */
    val FRUIT_TREES_TITLE: String get() = tr("Fruit trees")

    /** The last row's title (iOS `PlantingsViewModel.screenName`). */
    val MY_PLANTINGS_TITLE: String get() = tr("My plantings")

    /** The "My plantings" row's subtitle: every planting not marked Harvested. */
    fun growing(count: Int): String = tr("%@ growing", count)

    /** "Spring": iOS `rawValue.capitalized`, which is [Season.displayName] (ASV-441). */
    /** English in every language, as iOS's crop screens (`season.rawValue.capitalized`, ASV-660 rule 6). */
    fun seasonTitle(season: Season): String = season.displayName

    /** "Spring, Summer". */
    fun seasons(seasons: List<Season>): String = seasons.joinToString(", ", transform = ::seasonTitle)

    // A crop row's figures: what is drawn, then what a screen reader says.

    fun seedsLabel(price: Int): String = tr("Seeds %@ gold", price)

    fun sellsForLabel(price: Int): String = tr("sells for %@ gold", price)

    /** "10 (3)" for a crop that regrows every 3 days, else "10". */
    fun days(growthDays: Int, regrowthDays: Int?): String =
        if (regrowthDays != null) "$growthDays ($regrowthDays)" else "$growthDays"

    /** "10 days, regrows every 3 days", else "10 days" (iOS says "1 days" too). */
    fun daysLabel(growthDays: Int, regrowthDays: Int?): String =
        if (regrowthDays != null) tr("%@ days, regrows every %@ days", growthDays, regrowthDays) else tr("%@ days", growthDays)

    fun perDay(goldPerDay: String): String = tr("%@/day", goldPerDay)

    fun perDayLabel(goldPerDay: String): String = tr("%@ gold a day", goldPerDay)

    fun lastSafeDay(day: Int): String = tr("Last safe day: %@", day)

    fun lastSafeDayLabel(day: Int): String = tr("last safe day %@", day)

    // A fruit tree row's figures.

    fun fruitsInLabel(seasons: String): String = tr("fruits in %@", seasons)

    fun daysToMatureLabel(days: Int): String = tr("%@ days to mature", days)

    fun saplingLabel(price: Int): String = tr("sapling %@ gold", price)

    /**
     * Gold per day with at most two decimals and no trailing zeros, so `-15.0` reads `-15` and `3.75` stays: iOS
     * `Crop.goldPerDayText` (`%.2f` in `en_US_POSIX`, then the trailing `0`s and `.` dropped). Never the device's locale.
     */
    fun goldPerDay(value: Double): String {
        val text = printf(value, scale = 2)
        if (!text.contains('.')) return text
        return text.trimEnd('0').removeSuffix(".")
    }

    /**
     * C printf's `%.<scale>f` in `en_US_POSIX` (what iOS `String(format:)` calls): the exact binary value rounded at
     * [scale] decimals, a true tie to even ([RoundingMode.HALF_EVEN] on `BigDecimal(value)`, never Java's
     * `String.format`, which rounds HALF_UP: 0.125 is "0.12" here and on iOS, "0.13" in Java), the sign of a negative
     * value that rounds to zero kept ("-0.00"), and "nan" / "inf" / "-inf".
     */
    private fun printf(value: Double, scale: Int): String = when {
        value.isNaN() -> "nan"
        value.isInfinite() -> if (value > 0) "inf" else "-inf"
        else -> {
            val rounded = BigDecimal(value).setScale(scale, RoundingMode.HALF_EVEN)
            val negativeZero = rounded.signum() == 0 && (value < 0 || 1.0 / value < 0)
            (if (negativeZero) "-" else "") + rounded.toPlainString()
        }
    }

    // The harvest calculator (iOS `HarvestCalculatorModel`, `HarvestCalculatorModel.swift` at `034ccf35`).

    val ADD_PLANTING_TITLE: String get() = tr("Add planting")
    val NO_FERTILIZER_TITLE: String get() = tr("No fertilizer")
    val BEST_USE_TITLE: String get() = tr("Best use")
    val SEE_ALL_TITLE: String get() = tr("See all")
    val SELL_RAW_TITLE: String get() = tr("Sell raw")

    // The calculator screen's words (iOS `HarvestCalculatorView.swift` at `034ccf35`, ASV-423).

    /** The bar's title and the inputs' plank (iOS `CalculatorEntryRow.title`). */
    val HARVEST_CALCULATOR_TITLE: String get() = tr("Harvest calculator")
    val FERTILIZER_TITLE: String get() = tr("Fertilizer")
    val WHERE_TITLE: String get() = tr("Where")
    val QUALITY_TITLE: String get() = tr("Quality")
    val AGRICULTURIST_TITLE: String get() = tr("Agriculturist")
    val PADDY_NEAR_WATER_TITLE: String get() = tr("Paddy near water")
    val PROFIT_PER_DAY_TITLE: String get() = tr("Profit per day")
    val ARTISAN_TITLE: String get() = tr("Artisan")
    val TILLER_TITLE: String get() = tr("Tiller")

    /** The steppers' names as TalkBack reads them, their value after ("Planted", "Spring 1"). */
    val PLANTED_TITLE: String get() = tr("Planted")
    val YEAR_TITLE: String get() = tr("Year")
    val HOW_MANY_TITLE: String get() = tr("How many")

    /** The planting day's stepper: "Planted: Spring 1". */
    fun planted(season: Season, day: Int): String = tr("Planted: %@ %@", seasonTitle(season), day)

    /** The year's stepper: "Year 1". */
    fun year(year: Int): String = tr("Year %@", year)

    /** The quantity's stepper: "How many: 12". */
    fun howMany(quantity: Int): String = tr("How many: %@", quantity)

    /** A harvest's line: "Harvest 1: Spring 13, year 1" ([index] from 0). */
    fun harvestLine(index: Int, date: String): String = tr("Harvest %@: %@", index + 1, date)

    /** A menu's button words: "Season: Spring" (as Farm Settings' menus). */
    fun menuTitle(title: String, value: String): String = "$title: $value"

    /** A Best use entry's heading: "1. Keg" ([index] from 0). */
    fun bestUseHeading(index: Int, title: String): String = tr("%lld. %@", index + 1, title)

    /**
     * A profit row as TalkBack reads it (iOS `HarvestCalculatorView.spoken`): "Gold quality: raw 12.5 gold a day, keg 30
     * gold a day, jar none".
     */
    fun profitSpoken(row: HarvestProfitRow): String {
        val parts = PROCESSING_TITLES.zip(row.perDay).map { (title, value) ->
            val name = title.lowercase()
            if (value == null) tr("%@ none", name) else tr("%@ %@ gold a day", name, figure(value))
        }
        return tr("%@ quality: %@", row.title, parts.joinToString(", "))
    }

    /** "—": a profit cell with no figure. */
    const val NO_FIGURE = "—"

    /** The profit table's columns, in [com.pickledgames.stardewvalleyguide.crops.HarvestCalculatorModel.PROCESSINGS] order. */
    val PROCESSING_TITLES: List<String> get() = listOf(tr("Raw"), tr("Keg"), tr("Jar"))

    fun qualityTitle(quality: CropQuality): String = when (quality) {
        CropQuality.NORMAL -> tr("Normal")
        CropQuality.SILVER -> tr("Silver")
        CropQuality.GOLD -> tr("Gold")
        CropQuality.IRIDIUM -> tr("Iridium")
    }

    /** "Ginger Island" is a game place name and stays English (iOS SVG-462 Q8). */
    fun locationTitle(location: FarmLocation): String = when (location) {
        FarmLocation.OUTDOOR -> tr("Outdoors")
        FarmLocation.GREENHOUSE -> tr("Greenhouse")
        FarmLocation.ISLAND -> "Ginger Island"
    }

    /** "Summer 3, year 1" (iOS `text(of: FarmDate)`). */
    fun date(date: FarmDate): String = tr("%@ %@, year %@", seasonTitle(date.season), date.day, date.year)

    /** "Last safe planting day: Spring 15", or "…: none in Spring" when no day of the season is early enough. */
    fun lastSafePlantingDay(season: Season, day: Int?): String =
        if (day == null) tr("Last safe planting day: none in %@", seasonTitle(season))
        else tr("Last safe planting day: %@ %@", seasonTitle(season), day)

    /** "12 days to grow · 1 harvest" / "· N harvests" (iOS's plural variation is on the harvests alone). */
    fun harvestSummary(growthDays: Int, harvests: Int): String =
        if (harvests <= 0) tr("No harvest before the crop dies")
        else trn(harvests, "%lld days to grow · %lld harvest", "%lld days to grow · %lld harvests", growthDays, harvests)

    /** "Added 12 Cauliflower, planted Spring 1, year 1". */
    fun added(quantity: Int, cropName: String, plantedOn: FarmDate): String =
        tr("Added %@ %@, planted %@", quantity, cropName, date(plantedOn))

    /** A chip's action words: "Open Cauliflower". */
    fun open(name: String): String = tr("Open %@", name)

    /** A seed chip's name when the crop row names no seed: "Cauliflower Seeds". */
    fun seeds(cropName: String): String = "$cropName Seeds"

    /**
     * A profit, gold or best-use figure as iOS `text(of:)` writes it (`HarvestCalculatorModel.swift:147-151`):
     * `String(format: "%.1f")` in `en_US_POSIX`, a trailing ".0" dropped, [NO_FIGURE] for none.
     *
     * `%.1f` is C printf on the exact binary value: a true tie rounds to even (2.25 → "2.2", -2.25 → "-2.2"), and 2.35,
     * stored just above the tie, → "2.4". So this is `BigDecimal(value)` (exact) at scale 1, [RoundingMode.HALF_EVEN];
     * never `String.format("%.1f")` (Java rounds HALF_UP) and never `kotlin.math.round`. printf keeps the sign of a
     * negative value that rounds to zero (-0.03 → "-0.0", and -0.0 itself), which `BigDecimal` has no way to hold, so
     * the sign is put back by hand: a loss under 0.05g reads "-0", as on iOS.
     */
    fun figure(value: Double?): String {
        if (value == null) return NO_FIGURE
        val text = printf(value, scale = 1)
        return if (text.endsWith(".0")) text.dropLast(2) else text
    }

    /** "550g" (iOS `gold(_:)`). */
    fun gold(value: Double): String = "${figure(value)}g"

    /** "550g each": a raw Best use row. */
    fun each(value: Double): String = tr("%@ each", gold(value))

    /** "Wine 1650g each · 6.3 days": a Best use machine line ([name] is "Cask: Wine" for a chain's last step). */
    fun bestUseLine(name: String, value: Double, days: Double): String = tr("%@ %@ each · %@", name, gold(value), duration(days))

    /** "→ Cask: Wine 3300g each · 62.3 days": a chain's line. */
    fun chainLine(line: String): String = "→ $line"

    /**
     * A machine run (FarmCalc's days, minutes ÷ 1600) as iOS `duration(days:)` (`HarvestCalculatorModel.swift:299-310`):
     * a day or more as "6.3 days" ("1 day" alone), the figure pre-rounded to tenths **half away from zero** (Swift
     * `.rounded()`), so 6.25 → "6.3"; under a day in game hours and minutes ("3 hours 20 minutes", "50 minutes"), the
     * minutes rounded half away from zero too.
     */
    fun duration(days: Double): String {
        if (days >= 1) {
            val shown = figure(roundedHalfAway(days * 10) / 10)
            return if (shown == "1") tr("1 day") else tr("%@ days", shown)
        }
        val minutes = roundedHalfAway(days * ProcessingTime.MINUTES_PER_DAY).toInt()
        val hours = minutes / 60
        val rest = minutes % 60
        val parts = ArrayList<String>()
        if (hours > 0) parts += trn(hours, "%lld hour", "%lld hours")
        if (rest > 0 || hours == 0) parts += trn(rest, "%lld minute", "%lld minutes")
        return parts.joinToString(" ")
    }

    /** Swift `.rounded()` (`toNearestOrAwayFromZero`): `sign(x) * floor(abs(x) + 0.5)`. */
    fun roundedHalfAway(value: Double): Double = sign(value) * floor(abs(value) + 0.5)
}
