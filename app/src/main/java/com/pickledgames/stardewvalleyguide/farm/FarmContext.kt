package com.pickledgames.stardewvalleyguide.farm

import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.models.Farm

/** iOS `GDSeason`. [raw] is persisted in `Farm.season`: never change it. */
enum class Season(val raw: String) {
    SPRING("spring"), SUMMER("summer"), FALL("fall"), WINTER("winter");

    /** "Spring", "Fall": [raw] with its first letter upper case. iOS `GDSeason.displayName` (`rawValue.capitalized`). */
    val displayName: String get() = raw.replaceFirstChar { it.uppercaseChar() }

    companion object {
        fun fromRaw(raw: String): Season = entries.firstOrNull { it.raw == raw } ?: SPRING
    }
}

/** iOS `FarmRoute`. [raw] is persisted in `Farm.route`: never change it. */
enum class FarmRoute(val raw: String) {
    COMMUNITY_CENTER("communityCenter"), JOJA("joja");

    companion object {
        fun fromRaw(raw: String): FarmRoute = entries.firstOrNull { it.raw == raw } ?: COMMUNITY_CENTER
    }
}

/**
 * Where a farm is in the game, plus the settings that change what applies to it: iOS `FarmContext` at `034ccf35`
 * (`Packages/FarmStorage/Sources/FarmStorage/FarmContext.swift`). Out-of-range values are clamped as on iOS: day
 * 1…28, year ≥ 1, player count 1…8.
 */
data class FarmContext(
        val day: Int = 1,
        val season: Season = Season.SPRING,
        val year: Int = 1,
        val farmType: FarmType = FarmType.Standard,
        val route: FarmRoute = FarmRoute.COMMUNITY_CENTER,
        val remixedBundles: Boolean = false,
        val gingerIslandUnlocked: Boolean = false,
        val playerCount: Int = 1,
        val enabledPacks: List<String> = emptyList()
) {
    fun clamped(): FarmContext = copy(
            day = day.coerceIn(1, 28),
            year = year.coerceAtLeast(1),
            playerCount = playerCount.coerceIn(1, 8)
    )

    companion object {
        /** iOS `FarmContext.newFarmDefault`: spring 1 of year 1, Community Center route. */
        val NEW_FARM_DEFAULT = FarmContext()

        fun of(farm: Farm): FarmContext = FarmContext(
                day = farm.day,
                season = Season.fromRaw(farm.season),
                year = farm.year,
                farmType = farm.farmType,
                route = FarmRoute.fromRaw(farm.route),
                remixedBundles = farm.remixedBundles,
                gingerIslandUnlocked = farm.gingerIslandUnlocked,
                playerCount = farm.playerCount,
                enabledPacks = farm.enabledPacks
        ).clamped()
    }
}
