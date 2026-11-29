package com.pickledgames.stardewvalleyguide.villagers

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.Birthday
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph

/**
 * A list's order: iOS `ListDisplayOptions.Sort` (`Packages/CoreUI/Sources/CoreUI/Components/ListDisplayOptions.swift`
 * at `034ccf35`). [raw] is the value iOS persists (`"inGame"`, `"alphabetical"`): never change it. Reading and
 * saving it is ASV-165's `ListDisplayOptionsStore`; these list models only take it.
 */
enum class ListSort(val raw: String) {
    IN_GAME("inGame"),
    ALPHABETICAL("alphabetical"),
}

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

/** "Spring", "Fall": iOS `GDSeason.displayName` (`rawValue.capitalized`). */
val Season.displayName: String get() = raw.replaceFirstChar { it.uppercaseChar() }

/**
 * The in-game calendar, Spring 1 to Winter 28. Rows on one date keep the order they came in, and rows with no date
 * follow the rest, in the order they came in. iOS `Sequence.sortedByCalendar(date:)` (`Primitives.swift:104`).
 */
fun <T> Iterable<T>.sortedByCalendar(date: (T) -> StardewDate?): List<T> =
    // `sortedBy` is stable, which is what iOS's offset tie-break buys.
    sortedBy { date(it)?.calendarOrder ?: Int.MAX_VALUE }

/**
 * In-game order: ascending [ItemGraph.gameOrder], then the rows with none, A–Z among themselves. Rows sharing a
 * number stay A–Z too. A row with no id at all counts as no number. iOS `Sequence.sortedInGameOrder(id:name:)`
 * (`ItemGraph.swift:36`).
 */
fun <T> Iterable<T>.sortedInGameOrder(id: (T) -> String?, name: (T) -> String): List<T> =
    map { Triple(id(it)?.let(ItemGraph::gameOrder), name(it), it) }
        .sortedWith { one, two ->
            val a = one.first
            val b = two.first
            when {
                a != null && b != null && a != b -> a.compareTo(b)
                a != null && b == null -> -1
                a == null && b != null -> 1
                else -> one.second.compareTo(two.second)
            }
        }
        .map { it.third }
