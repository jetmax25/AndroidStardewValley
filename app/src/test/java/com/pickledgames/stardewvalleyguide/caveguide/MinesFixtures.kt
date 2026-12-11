package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season

/**
 * Small, hand-built tables shaped like ASV-560's, so the planner's rules are pinned independently of the generated
 * content: iOS `Fixtures` (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/Fixtures.swift:1-57` at `034ccf35`).
 * Its `planner(deepest:dangerous:collected:)` helper (`:58-61`) lands with ASV-563, beside its own test.
 */
object MinesFixtures {
    const val COPPER = "(O)378"
    const val IRON = "(O)380"
    const val QUARTZ = "(O)80"

    fun band(floor: Int): MineBand = when {
        floor < 40 -> MineBand.EARTH
        floor < 80 -> MineBand.FROZEN
        floor < 120 -> MineBand.LAVA
        else -> MineBand.BOTTOM
    }

    /** Floors 1–120: elevator every 5, a chest on every multiple of 10 (no rocks, no monsters there). */
    val floors: List<MineFloor> = (1..120).map { floor ->
        val reward = floor % 10 == 0
        MineFloor(
            id = "floor-$floor", floor = floor, band = band(floor), subTheme = if (reward) null else "Theme ${floor / 10}",
            isElevatorStop = floor % 5 == 0,
            ores = if (reward) emptyList() else if (floor < 40) listOf(COPPER) else listOf(COPPER, IRON),
            gems = emptyList(), geodes = emptyList(), forage = if (reward) emptyList() else listOf(QUARTZ),
            monsterIds = if (reward) emptyList() else listOf("normal-${band(floor).raw}"),
            dangerousMonsterIds = if (reward) emptyList() else listOf("dangerous-${band(floor).raw}"),
            possibleSpecialFloors = emptyList(),
            treasure = if (reward) MineTreasure("(T)$floor", null) else null,
            note = null,
        )
    }

    fun unlock(id: String, category: GuildShopCategory, floor: Int, price: Int): GuildShopUnlock =
        GuildShopUnlock(id = id, itemId = "(G)$id", price = price, unlockFloor = floor, category = category)

    val guild: List<GuildShopUnlock> = listOf(
        unlock("starter-sword", GuildShopCategory.WEAPON, floor = 0, price = 250),
        unlock("cheap-sword", GuildShopCategory.WEAPON, floor = 0, price = 100),
        unlock("mid-sword", GuildShopCategory.WEAPON, floor = 20, price = 750),
        unlock("mid-sword-cheap", GuildShopCategory.WEAPON, floor = 20, price = 500),
        unlock("deep-sword", GuildShopCategory.WEAPON, floor = 45, price = 2000),
        unlock("sneakers", GuildShopCategory.BOOTS, floor = 0, price = 500),
        unlock("leather-boots", GuildShopCategory.BOOTS, floor = 10, price = 500),
        unlock("ring-a", GuildShopCategory.RING, floor = 0, price = 1000),
        unlock("ring-b", GuildShopCategory.RING, floor = 40, price = 2500),
        unlock("slingshot", GuildShopCategory.SLINGSHOT, floor = 0, price = 500),
        unlock("wall-deco", GuildShopCategory.OTHER, floor = 0, price = 2000),
    )

    val rules = MinesRules(
        openDate = MinesOpenDate(Season.SPRING, day = 5, year = 1), elevatorInterval = 5, floorCount = 120,
        dangerousModeSources = emptyList(),
    )
}
