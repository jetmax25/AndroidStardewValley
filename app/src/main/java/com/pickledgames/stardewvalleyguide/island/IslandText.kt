package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday

/**
 * ASV-580: the words the island screens show for the tables' enums, iOS `IslandText`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandText.swift:9-45` at `034ccf35`). Every case is spelled out, so no
 * raw value reaches the screen. ASV-584 appended the Island Trader's texts (`IslandText.swift:47-92`).
 */
object IslandText {
    fun area(area: IslandArea): String = when (area) {
        IslandArea.ANYWHERE -> "Anywhere"
        IslandArea.ISLAND_EAST -> "Island East"
        IslandArea.ISLAND_WEST -> "Island West"
        IslandArea.ISLAND_NORTH -> "Island North"
        IslandArea.ISLAND_SOUTH -> "Island South"
        IslandArea.ISLAND_SOUTH_EAST -> "Island Southeast"
        IslandArea.PIRATE_COVE -> "Pirate Cove"
        IslandArea.VOLCANO -> "Volcano Dungeon"
        IslandArea.FIELD_OFFICE -> "Field Office"
    }

    fun method(method: WalnutMethod): String = when (method) {
        WalnutMethod.DIG -> "Digging"
        WalnutMethod.BUSH -> "Bushes"
        WalnutMethod.PUZZLE -> "Puzzles"
        WalnutMethod.FISHING -> "Fishing"
        WalnutMethod.FARMING -> "Farming"
        WalnutMethod.COLLECTION -> "Collections"
        WalnutMethod.COMBAT -> "Combat"
        WalnutMethod.MINIGAME -> "Minigames"
        WalnutMethod.OTHER -> "Other"
    }

    /** "1 walnut", "3 walnuts". */
    fun walnuts(count: Int): String = if (count == 1) "1 walnut" else "$count walnuts"

    /** The locked banner, in the app's own words: browsing still works (iOS: one catalog key). */
    const val LOCKED_BANNER: String =
        "Ginger Island is locked on this farm. Fix Willy's boat after the Community Center (or Joja) to sail there, " +
            "then turn Ginger Island on in Farm Settings. You can still browse every walnut."

    // ASV-584: the Island Trader's texts (iOS SVG-203, `IslandText.swift:47-92`).

    /**
     * A weekday as the table spells it (lower-case English), else null. iOS `weekday(named:)` lower-cases the name
     * first, so "Wednesday" reads as Wednesday too.
     */
    fun weekday(named: String): FarmWeekday? = FarmWeekday.fromRaw(named.lowercase())

    /** "Monday" … "Sunday". */
    fun weekday(day: FarmWeekday): String = when (day) {
        FarmWeekday.MONDAY -> "Monday"
        FarmWeekday.TUESDAY -> "Tuesday"
        FarmWeekday.WEDNESDAY -> "Wednesday"
        FarmWeekday.THURSDAY -> "Thursday"
        FarmWeekday.FRIDAY -> "Friday"
        FarmWeekday.SATURDAY -> "Saturday"
        FarmWeekday.SUNDAY -> "Sunday"
    }

    const val AVAILABLE_TODAY: String = "Available today"
    const val AVAILABLE_TOMORROW: String = "Available tomorrow"
    const val NOT_ALWAYS_STOCKED: String = "Not always stocked"

    /** The badge a trade row draws; null for a trade with no restriction. */
    fun availability(availability: TraderAvailability): String? = when (availability) {
        TraderAvailability.Always -> null
        TraderAvailability.Today -> AVAILABLE_TODAY
        TraderAvailability.Tomorrow -> AVAILABLE_TOMORROW
        is TraderAvailability.Next -> "Next: ${weekday(availability.day)}"
        is TraderAvailability.Note -> availability.note ?: NOT_ALWAYS_STOCKED
    }

    /** "1 trade", "3 trades". */
    fun trades(count: Int): String = if (count == 1) "1 trade" else "$count trades"
}
