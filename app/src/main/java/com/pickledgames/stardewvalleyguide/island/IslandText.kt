package com.pickledgames.stardewvalleyguide.island

/**
 * ASV-580: the words the island screens show for the tables' enums, iOS `IslandText`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandText.swift:9-45` at `034ccf35`). Every case is spelled out, so no
 * raw value reaches the screen. ASV-584 appends the trader texts here.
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
}
