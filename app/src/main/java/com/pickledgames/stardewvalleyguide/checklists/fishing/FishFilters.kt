package com.pickledgames.stardewvalleyguide.checklists.fishing

import com.pickledgames.stardewvalleyguide.guidedata.TimeRange
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc
import java.util.Locale

/*
 * Fishing's three stored filters: iOS `FishFilters.swift` (`Packages/FishingFeature/Sources/FishingFeature/` at
 * `034ccf35`). Each [raw] is the value saved in the `fishing` list's `extras` (ASV-206): never change one. A stored
 * value this build does not know reads as the filter's default (`fromRaw`).
 */

/** Fishing's "Time of day" section: five presets on the game's 6–26 hour scale (24–26 are midnight to 2 am). */
enum class FishTimeOfDay(
    val raw: String,
    private val titleKey: String,
    /**
     * The pill's word. "Midday", not "Afternoon": iOS SVG-176 (the five words must fit one pill row); the stored value
     * stays `afternoon` and the menu keeps "Afternoon (12pm–5pm)".
     */
    private val pillKey: String,
    private val start: Int?,
    private val end: Int?,
) {
    ANY("any", L("Any time"), L("Any"), null, null),
    MORNING("morning", L("Morning (6am–12pm)"), L("Morning"), 6, 12),
    AFTERNOON("afternoon", L("Afternoon (12pm–5pm)"), L("Midday"), 12, 17),
    EVENING("evening", L("Evening (5pm–9pm)"), L("Evening"), 17, 21),
    NIGHT("night", L("Night (9pm–2am)"), L("Night"), 21, 26),
    ;

    /** The menu's words, with the hours. */
    val title: String get() = tr(titleKey)

    val pillTitle: String get() = tr(pillKey)

    /**
     * True when any of [windows] overlaps these hours (always for [ANY]). Legacy's `overlaps(start:end:)`: a window
     * that only touches the range at an hour, like 6–12 against [AFTERNOON], does not count.
     */
    fun matches(windows: List<TimeRange>): Boolean {
        val from = start ?: return true
        val to = end ?: return true
        return windows.any { it.end > from && it.start < to }
    }

    companion object {
        /** The preset stored as [raw]; [ANY] for null or a value this build does not know. */
        fun fromRaw(raw: String?): FishTimeOfDay = entries.firstOrNull { it.raw == raw } ?: ANY
    }
}

/** Fishing's "Location" section: legacy's water-type filter (iOS #91), by keywords in the location's words. */
enum class FishLocationFilter(val raw: String, private val titleKey: String) {
    ALL("all", L("All locations")),
    OCEAN("ocean", L("Ocean")),
    RIVER("river", L("River")),
    LAKE("lake", L("Lake")),
    OTHER("other", L("Other")),
    ;

    /** The pill's word: "All" beside the water types. */
    val title: String get() = tr(titleKey)

    val pillTitle: String get() = if (this == ALL) trc("FishingFeature", "All") else title

    /**
     * True when one of [locations] is under this water type. [OTHER] keeps a fish with a location no water type's
     * keyword names; [ALL] keeps every fish.
     */
    fun matches(locations: List<String>): Boolean = when (this) {
        ALL -> true
        OTHER -> locations.any { !mentions(it, EVERY_KEYWORD) }
        else -> locations.any { mentions(it, KEYWORDS.getValue(this)) }
    }

    companion object {
        /**
         * iOS `keywords`, verbatim. Some fish name a landmark instead of the water ("East Pier on The Beach", "North
         * of JojaMart on the wooden plank bridge", "Freshwater"), so matching only "ocean"/"river"/"lake" left them
         * under Other.
         */
        private val KEYWORDS: Map<FishLocationFilter, List<String>> = mapOf(
            OCEAN to listOf("ocean", "beach", "pier", "saltwater"),
            RIVER to listOf("river", "freshwater", "jojamart", "arrowhead island", "waterfall"),
            LAKE to listOf("lake", "freshwater"),
        )
        private val EVERY_KEYWORD: List<String> = KEYWORDS.values.flatten()

        private fun mentions(location: String, keywords: List<String>): Boolean {
            val text = location.lowercase(Locale.ROOT)
            return keywords.any { text.contains(it) }
        }

        /** The filter stored as [raw]; [ALL] for null or a value this build does not know. */
        fun fromRaw(raw: String?): FishLocationFilter = entries.firstOrNull { it.raw == raw } ?: ALL
    }
}

/**
 * Fishing's "Weather" section: legacy's `includeSunny` / `includeRainy` toggles as one choice (with both off legacy
 * listed nothing). A fish with no weather of its own, or `any`, bites in either.
 */
enum class FishWeatherFilter(
    val raw: String,
    private val titleKey: String,
    /** The art a pill draws before the word (iOS asset name, legacy's Sunny and Rainy); null for [ANY]. */
    val icon: String?,
) {
    ANY("any", L("Any"), null),
    SUNNY("sunny", L("Sunny"), "Sunny"),
    RAINY("rainy", L("Rainy"), "Rainy"),
    ;

    val title: String get() = tr(titleKey)

    /** [weather] is the `Fish.json` value (`any`, `sunny`, `rainy`), or null for none. */
    fun matches(weather: String?): Boolean = when (this) {
        ANY -> true
        SUNNY -> weather != RAINY.raw
        RAINY -> weather != SUNNY.raw
    }

    companion object {
        /** The filter stored as [raw]; [ANY] for null or a value this build does not know. */
        fun fromRaw(raw: String?): FishWeatherFilter = entries.firstOrNull { it.raw == raw } ?: ANY
    }
}
