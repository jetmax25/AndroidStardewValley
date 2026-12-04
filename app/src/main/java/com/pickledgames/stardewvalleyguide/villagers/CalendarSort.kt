package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday

/**
 * A list's order: [com.pickledgames.stardewvalleyguide.ui.design.ListSort], iOS `ListDisplayOptions.Sort`. Moved to the
 * design layer by ASV-165 (the design layer imports no feature package); this alias keeps every villagers caller
 * unchanged. Reading and saving it is `ListDisplayOptionsStore`; these list models only take it.
 */
typealias ListSort = com.pickledgames.stardewvalleyguide.ui.design.ListSort

/** An in-game calendar date: iOS `GDStardewDate` (`Packages/GuideData/Sources/GuideData/Primitives.swift`). */
data class StardewDate(val season: Season, val day: Int) {
    /** Where the date falls in the game's year: Spring 1 lowest, Winter 28 highest. iOS `calendarOrder`. */
    val calendarOrder: Int get() = season.ordinal * 100 + day

    /** "Fall 13". iOS `"\(season.rawValue.capitalized) \(day)"`. */
    val display: String get() = "${season.displayName} $day"

    companion object {
        /**
         * A `Villagers.json` birthday as a date: null with no birthday, no season, or a season the app does not know.
         * iOS `VillagerRow.dto` (`PipelineRows.swift`).
         */
        fun of(birthday: Birthday?): StardewDate? {
            val raw = birthday?.season ?: return null
            val season = Season.entries.firstOrNull { it.raw == raw } ?: return null
            return StardewDate(season, birthday.day)
        }
    }
}

/**
 * The old home of the season name, kept so its importers compile until ASV-442 repoints them and deletes it (ASV-441).
 * The member [Season.displayName] wins over this extension wherever both are visible.
 */
@Deprecated("Season.displayName is a member now", ReplaceWith("displayName"))
val Season.displayName: String get() = this.displayName

/**
 * The in-game calendar, Spring 1 to Winter 28. Rows on one date keep the order they came in, and rows with no date
 * follow the rest, in the order they came in. iOS `Sequence.sortedByCalendar(date:)` (`Primitives.swift:104`).
 */
fun <T> Iterable<T>.sortedByCalendar(date: (T) -> StardewDate?): List<T> =
    // `sortedBy` is stable, which is what iOS's offset tie-break buys.
    sortedBy { date(it)?.calendarOrder ?: Int.MAX_VALUE }

