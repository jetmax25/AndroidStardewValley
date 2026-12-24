package com.pickledgames.stardewvalleyguide.extras

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.l10n.tr
import com.pickledgames.stardewvalleyguide.l10n.trc

/**
 * The words the extras screens share: iOS `ExtrasText` (`Packages/ExtrasFeature/Sources/ExtrasFeature/ExtrasRows.swift:9-30`
 * at `034ccf35`). English constants for now: S9 moves them to string resources (decision D9).
 */
object ExtrasStrings {

    /** "Spring". Never a raw value on screen. */
    fun season(season: Season): String = when (season) {
        Season.SPRING -> tr("Spring")
        Season.SUMMER -> tr("Summer")
        Season.FALL -> tr("Fall")
        Season.WINTER -> tr("Winter")
    }

    /** "2, 3 and 5" (iOS `and(_:_:)` over `dropLast().joined(", ")`); one item alone; empty for none. */
    fun and(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> trc("ExtrasFeature", "%@ and %@", items.dropLast(1).joinToString(", "), items.last())
    }

    /** "Coral ×3", "Sea Urchin ×1–2"; no "×" for exactly one. */
    fun quantity(name: String, min: Int, max: Int = min): String = when {
        min != max -> "$name ×$min–$max"
        min == 1 -> name
        else -> "$name ×$min"
    }
}
