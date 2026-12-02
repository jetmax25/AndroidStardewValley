package com.pickledgames.stardewvalleyguide.monsters

import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * The words the Monsters screens show: iOS `MonsterText`
 * (`Packages/MonstersFeature/Sources/MonstersFeature/MonsterText.swift:4-53` at `034ccf35`). No raw value reaches the
 * screen. Global search does not read these: `search.providers.MonsterSearchProvider` keeps its own area names
 * (`MonsterSearchProvider.AREAS`). English constants for now: S9 moves them to string resources (decision D9).
 */
object MonsterText {

    const val NOT_REACHED = "Not reached yet"

    /** An area's name; the three caves match the Cave Guide's screen names. `other` reads "Elsewhere" (iOS SVG-217). */
    fun areaName(area: MonsterArea): String = when (area) {
        MonsterArea.MINES -> "The Mines"
        MonsterArea.SKULL_CAVERN -> "Skull Cavern"
        MonsterArea.VOLCANO -> "Volcano Dungeon"
        MonsterArea.QUARRY_MINE -> "Quarry Mine"
        MonsterArea.BUG_LAIR -> "Mutant Bug Lair"
        MonsterArea.OTHER -> "Elsewhere"
    }

    /** "Floors 31–39", "Floor 5"; null where the location has no floors. */
    fun floors(location: MonsterLocation): String? {
        val low = location.floorMin ?: return null
        val high = location.floorMax ?: low
        return if (high == low) "Floor $low" else "Floors $low–$high"
    }

    /** What a location adds to its area: its floors, then "Dangerous" for a Dangerous-only location. */
    fun detail(location: MonsterLocation): String? =
        listOfNotNull(floors(location), if (location.dangerousOnly) "Dangerous" else null)
            .takeIf { it.isNotEmpty() }?.joinToString(SEPARATOR)

    /** A spawn row: "The Mines · Floors 31–39 · Dangerous", "Volcano Dungeon". */
    fun spawn(location: MonsterLocation): String =
        listOfNotNull(areaName(location.area), detail(location)).joinToString(SEPARATOR)

    /** The monster's areas, each once, in [MonsterArea] order: "The Mines, Elsewhere". */
    fun areas(monster: MonsterRow): String =
        MonsterArea.entries.filter { area -> monster.locations.any { it.area == area } }
            .joinToString(", ", transform = ::areaName)

    /** "9.5%", "76%"; null when the wiki gives no chance. At most two decimals, a point as the separator. */
    fun chance(percent: Double?): String? {
        if (percent == null) return null
        if (percent == Math.rint(percent)) return "${percent.toLong()}%"
        val format = DecimalFormat("0.##", DecimalFormatSymbols(Locale.US)).apply { roundingMode = RoundingMode.HALF_EVEN }
        return "${format.format(percent)}%"
    }

    private const val SEPARATOR = " · "
}
