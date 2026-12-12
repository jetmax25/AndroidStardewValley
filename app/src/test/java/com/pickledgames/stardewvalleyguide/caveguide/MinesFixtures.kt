package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph
import com.pickledgames.stardewvalleyguide.guidedata.ItemRow
import com.pickledgames.stardewvalleyguide.guidedata.QualityPrices
import com.pickledgames.stardewvalleyguide.monsters.MonsterRow
import kotlinx.coroutines.runBlocking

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

    /** The shipped tables (ASV-564, ASV-565, ASV-569: the figures that are the real content's). */
    val REAL: CaveGuideTables by lazy { runBlocking { CaveGuideTables.of(GuideDataTestFiles.guideData()) } }

    /** iOS `MinesScreenTests.names`. */
    val NAMES: List<Pair<String, String>> = listOf(COPPER to "Copper Ore", IRON to "Iron Ore", QUARTZ to "Quartz")

    /** iOS `MinesScreenTests.monsters`: a normal and a dangerous monster per band. */
    val MONSTERS: List<MonsterRow> = listOf("earth", "frozen", "lava").flatMap { band ->
        val name = band.replaceFirstChar { it.uppercaseChar() }
        listOf("normal-$band" to "Normal $name", "dangerous-$band" to "Dangerous $name").map { (id, monster) ->
            MonsterRow(
                id = id, name = monster, inGameOrder = 0, hp = 1, damage = 1, xp = 1, description = "",
                eradicationGroupId = null, locations = emptyList(), drops = emptyList(),
            )
        }
    }

    /**
     * The floors, guild shop and rules above with [MONSTERS] and the item graph of [items] (iOS `MinesScreenTests`'
     * `dependencies()`); [items] empty is iOS `names: { $0.rawValue }` (every name is the raw id). Shared by the
     * Mines home's, the floor browser's and the treasure list's tests.
     */
    fun tables(items: List<Pair<String, String>> = NAMES): CaveGuideTables = CaveGuideTables(
        mines = MinesTables(floors, guild, prep = emptyList(), rules = rules),
        caveAreas = CaveAreaTables(
            skullCavernRules = null, qiFloorTargets = emptyList(), skullCavernPlannerConstants = null,
            volcanoFloors = emptyList(), volcanoDwarfShop = emptyList(), forgeEnchantments = emptyList(),
            caveSecretAreas = emptyList(),
        ),
        monsters = MONSTERS,
        items = ItemGraph(
            items.map { (id, name) ->
                ItemRow(id, name, null, null, QualityPrices(null, null, null, null), emptyList(), emptyList())
            },
            giftTastes = emptyList(), bundles = emptyList(), recipes = emptyList(), museum = emptyList(),
        ),
    )
}
