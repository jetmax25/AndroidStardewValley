package com.pickledgames.stardewvalleyguide.island

import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.l10n.L
import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * ASV-580: the words the island screens show for the tables' enums, iOS `IslandText`
 * (`Packages/IslandFeature/Sources/IslandFeature/IslandText.swift:9-45` at `034ccf35`). Every case is spelled out, so no
 * raw value reaches the screen. ASV-584 appended the Island Trader's texts (`IslandText.swift:47-92`).
 */
object IslandText {
    /**
     * The area as drawn. iOS translates only "Anywhere" and "Field Office"; the other areas are English there
     * (`IslandText.swift:12-18`).
     */
    fun area(area: IslandArea): String = when (area) {
        IslandArea.ANYWHERE, IslandArea.FIELD_OFFICE -> tr(areaKey(area))
        else -> areaKey(area)
    }

    /** The area's English name: what a section is grouped and keyed by. */
    fun areaKey(area: IslandArea): String = when (area) {
        IslandArea.ANYWHERE -> L("Anywhere")
        IslandArea.ISLAND_EAST -> "Island East"
        IslandArea.ISLAND_WEST -> "Island West"
        IslandArea.ISLAND_NORTH -> "Island North"
        IslandArea.ISLAND_SOUTH -> "Island South"
        IslandArea.ISLAND_SOUTH_EAST -> "Island Southeast"
        IslandArea.PIRATE_COVE -> "Pirate Cove"
        IslandArea.VOLCANO -> L("Volcano Dungeon")
        IslandArea.FIELD_OFFICE -> L("Field Office")
    }

    /** The method as drawn. */
    fun method(method: WalnutMethod): String = tr(methodKey(method))

    /** The method's English name: what a section is grouped and keyed by. */
    fun methodKey(method: WalnutMethod): String = when (method) {
        WalnutMethod.DIG -> L("Digging")
        WalnutMethod.BUSH -> L("Bushes")
        WalnutMethod.PUZZLE -> L("Puzzles")
        WalnutMethod.FISHING -> L("Fishing")
        WalnutMethod.FARMING -> L("Farming")
        WalnutMethod.COLLECTION -> L("Collections")
        WalnutMethod.COMBAT -> L("Combat")
        WalnutMethod.MINIGAME -> L("Minigames")
        WalnutMethod.OTHER -> L("Other")
    }

    /** "1 walnut", "3 walnuts". */
    fun walnuts(count: Int): String = if (count == 1) tr("1 walnut") else tr("%@ walnuts", count)

    /** The locked banner, in the app's own words: browsing still works (iOS: one catalog key). */
    val LOCKED_BANNER: String
        get() = tr(
            "Ginger Island is locked on this farm. Fix Willy's boat after the Community Center (or Joja) to sail there, then turn Ginger Island on in Farm Settings. You can still browse every walnut.",
        )

    // ASV-584: the Island Trader's texts (iOS SVG-203, `IslandText.swift:47-92`).

    /**
     * A weekday as the table spells it (lower-case English), else null. iOS `weekday(named:)` lower-cases the name
     * first, so "Wednesday" reads as Wednesday too.
     */
    fun weekday(named: String): FarmWeekday? = FarmWeekday.fromRaw(named.lowercase())

    /** "Monday" … "Sunday". */
    fun weekday(day: FarmWeekday): String = when (day) {
        FarmWeekday.MONDAY -> tr("Monday")
        FarmWeekday.TUESDAY -> tr("Tuesday")
        FarmWeekday.WEDNESDAY -> tr("Wednesday")
        FarmWeekday.THURSDAY -> tr("Thursday")
        FarmWeekday.FRIDAY -> tr("Friday")
        FarmWeekday.SATURDAY -> tr("Saturday")
        FarmWeekday.SUNDAY -> tr("Sunday")
    }

    val AVAILABLE_TODAY: String get() = tr("Available today")
    val AVAILABLE_TOMORROW: String get() = tr("Available tomorrow")
    val NOT_ALWAYS_STOCKED: String get() = tr("Not always stocked")

    /** The badge a trade row draws; null for a trade with no restriction. */
    fun availability(availability: TraderAvailability): String? = when (availability) {
        TraderAvailability.Always -> null
        TraderAvailability.Today -> AVAILABLE_TODAY
        TraderAvailability.Tomorrow -> AVAILABLE_TOMORROW
        is TraderAvailability.Next -> tr("Next: %@", weekday(availability.day))
        is TraderAvailability.Note -> availability.note ?: NOT_ALWAYS_STOCKED
    }

    /** "1 trade", "3 trades". */
    fun trades(count: Int): String = if (count == 1) tr("1 trade") else tr("%@ trades", count)
}
