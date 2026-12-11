package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

/**
 * [CaveAreaTables] over the bundled `guidedata/` (ASV-561): iOS `CaveAreaTablesTests`
 * (`Packages/GuideData/Tests/GuideDataTests/PipelineGuideDataLoaderTests.swift:638` at `034ccf35`), over the real
 * tables as iOS reads the real generated JSON.
 */
class CaveAreaTablesTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = runBlocking { CaveAreaTables.of(guideData) }

    private fun jsonRowCount(table: String): Int = runBlocking { guideData.untypedTable("$table.json").rows.size }

    /** iOS `testEveryAccessorReturnsEveryJSONRow`: an unknown enum value drops a row, and it shows here. */
    @Test
    fun everyAccessorReturnsEveryJsonRow() {
        assertEquals(1, jsonRowCount(CaveAreaTables.SKULL_CAVERN_RULES))
        assertNotNull(tables.skullCavernRules)
        assertEquals(1, jsonRowCount(CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS))
        assertNotNull(tables.skullCavernPlannerConstants)
        assertEquals(jsonRowCount(CaveAreaTables.QI_FLOOR_TARGETS), tables.qiFloorTargets.size)
        assertEquals(jsonRowCount(CaveAreaTables.VOLCANO_FLOORS), tables.volcanoFloors.size)
        assertEquals(jsonRowCount(CaveAreaTables.VOLCANO_DWARF_SHOP), tables.volcanoDwarfShop.size)
        assertEquals(jsonRowCount(CaveAreaTables.FORGE_ENCHANTMENTS), tables.forgeEnchantments.size)
        assertEquals(jsonRowCount(CaveAreaTables.CAVE_SECRET_AREAS), tables.caveSecretAreas.size)
        assertEquals(4, tables.qiFloorTargets.size)
        assertEquals((1..10).toList(), tables.volcanoFloors.map { it.floor })
        assertEquals(10, tables.volcanoDwarfShop.size)
        assertEquals(26, tables.forgeEnchantments.size)
        assertEquals(7, tables.caveSecretAreas.size)
    }

    /** iOS `testDecodedValues`. */
    @Test
    fun decodedValues() {
        val rules = tables.skullCavernRules!!
        assertEquals("(UNSOURCED)SkullKey", rules.unlockItemId)
        assertEquals(SkullCavernRules.OpenHours(opens = "10:00", closes = "17:00", via = "bus"), rules.openHours)
        assertEquals(LuckTier.entries.toList(), rules.luckTiers.map { it.tier })
        assertFalse(rules.facts.isEmpty())

        // The planner's heuristic: an app estimate with every tier and explosive present (ASV-572 reads these).
        val constants = tables.skullCavernPlannerConstants!!
        assertTrue(constants.isAppEstimate)
        assertEquals(
            mapOf(
                SkullCavernPlannerConstants.Explosive.CHERRY_BOMB to 1,
                SkullCavernPlannerConstants.Explosive.BOMB to 2,
                SkullCavernPlannerConstants.Explosive.MEGA_BOMB to 4,
            ),
            constants.explosiveWeights,
        )
        assertEquals(
            mapOf(
                LuckTier.VERY_GOOD to 2, LuckTier.GOOD to 2, LuckTier.NEUTRAL to 3, LuckTier.BAD to 4,
                LuckTier.VERY_BAD to 4,
            ),
            constants.cherryEquivalentsPerFloor,
        )

        val targets = tables.qiFloorTargets
        assertEquals(
            listOf("danger-in-the-deep", "qis-challenge", "qis-hungry-challenge", "skull-cavern-invasion"),
            targets.map { it.id },
        )
        val challenge = targets.single { it.id == "qis-challenge" }
        assertEquals(listOf(25), listOf(challenge.targetFloor))
        assertEquals(QiFloorTarget.Source.QUEST, challenge.source)
        assertNull(challenge.timeLimitDays)
        val invasion = targets.single { it.id == "skull-cavern-invasion" }
        assertEquals(QiFloorTarget.Cave.SKULL_CAVERN, invasion.cave)
        assertTrue(invasion.dangerous)
        assertEquals(7, invasion.timeLimitDays)
        assertEquals(QiFloorTarget.Cave.MINES, targets.firstOrNull { it.id == "danger-in-the-deep" }?.cave)
        assertEquals(120, targets.firstOrNull { it.id == "danger-in-the-deep" }?.targetFloor)

        val floors = tables.volcanoFloors
        assertEquals(listOf(VolcanoFeature.DWARF_SHOP, VolcanoFeature.PARROT_EXIT), floors[4].features)
        assertEquals(emptyList<String>(), floors[4].monsterIds)
        assertEquals(listOf(VolcanoFeature.CHEST), floors[8].features)
        assertEquals(listOf(VolcanoFeature.FORGE, VolcanoFeature.CALDERA), floors[9].features)
        assertEquals(8, floors[0].monsterIds.size)
        assertTrue(floors[0].resources.contains("(O)848"))

        val shop = tables.volcanoDwarfShop
        val shoes = shop.single { it.id == "cinderclown-shoes" }
        assertEquals(100, shoes.price)
        assertEquals("(O)848", shoes.currencyItemId)
        val totem = shop.single { it.id == "warp-totem-island-recipe" }
        assertEquals(VolcanoShopItem.Kind.RECIPE, totem.kind)
        assertEquals(VolcanoShopItem.Availability.UNTIL_PURCHASED, totem.availability)
        assertEquals(1, totem.limit)
        assertNull(totem.currencyItemId)
        assertEquals(50, shop.firstOrNull { it.id == "super-meal" }?.chancePercent)

        val forge = tables.forgeEnchantments
        val rings = forge.single { it.id == "combined-rings" }
        assertEquals(listOf(ForgeTarget.RING_COMBINE), rings.appliesTo)
        assertEquals(listOf(ForgeEnchantment.Cost(itemId = "(O)848", quantity = 20)), rings.cost)
        assertEquals(
            listOf(ForgeTarget.AXE, ForgeTarget.FISHING_ROD, ForgeTarget.HOE, ForgeTarget.PICKAXE, ForgeTarget.WATERING_CAN),
            forge.firstOrNull { it.id == "efficient" }?.appliesTo,
        )
        assertEquals(2, forge.firstOrNull { it.id == "slime-slayer" }?.innateSet)
        assertEquals(5, forge.count { it.appliesTo == listOf(ForgeTarget.WEAPON) })

        val areas = tables.caveSecretAreas
        assertEquals(
            listOf(
                "quarry-mine", "sewers", "skull-cavern", "mutant-bug-lair", "volcano-dungeon", "dangerous-mines",
                "dangerous-skull-cavern",
            ),
            areas.map { it.id },
        )
        assertEquals("Mutant Bug Lair", areas.firstOrNull { it.id == "mutant-bug-lair" }?.name)
        assertEquals(listOf("(UNSOURCED)RustyKey"), areas.firstOrNull { it.id == "sewers" }?.unlockItemIds)
    }

    /** iOS `testReferencesResolve`: every item opens an Items row and every monster a Monsters row. */
    @Test
    fun referencesResolve() = runBlocking {
        val items = guideData.itemGraph()
        val monsters = MonstersTables(guideData).monsters().map { it.id }.toSet()
        val missing = mutableListOf<String>()
        for (floor in tables.volcanoFloors) {
            for (id in floor.resources) {
                if (items.item(id) == null) missing += "${floor.id}: $id"
            }
            for (id in floor.monsterIds) {
                if (id !in monsters) missing += "${floor.id}: monster $id"
            }
        }
        for (item in tables.volcanoDwarfShop) {
            if (items.item(item.itemId) == null) missing += item.id
            item.currencyItemId?.let { if (items.item(it) == null) missing += "${item.id}: currency $it" }
        }
        for (enchantment in tables.forgeEnchantments) {
            for (cost in enchantment.cost) {
                if (items.item(cost.itemId) == null) missing += "${enchantment.id}: ${cost.itemId}"
            }
        }
        for (area in tables.caveSecretAreas) {
            for (id in area.unlockItemIds) {
                if (items.item(id) == null) missing += "${area.id}: $id"
            }
        }
        assertTrue(
            "nothing was checked",
            tables.volcanoFloors.isNotEmpty() && tables.volcanoDwarfShop.isNotEmpty() &&
                tables.forgeEnchantments.isNotEmpty() && tables.caveSecretAreas.isNotEmpty(),
        )
        assertEquals("references naming no row", emptyList<String>(), missing)
        assertNotNull(items.item(tables.skullCavernRules!!.unlockItemId))
    }

    /** iOS `table(...)?.rows.first?.dto`: a one-row file that fails to load is null, not an error. */
    @Test
    fun aMissingOneRowFileIsNull() = runBlocking {
        val missing = GuideData(GuideDataSource { path ->
            if (path == "${CaveAreaTables.SKULL_CAVERN_RULES}.json" ||
                path == "${CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS}.json"
            ) {
                throw FileNotFoundException(path)
            }
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val tables = CaveAreaTables.of(missing)
        assertNull(tables.skullCavernRules)
        assertNull(tables.skullCavernPlannerConstants)
        assertEquals(10, tables.volcanoFloors.size)
    }

    /**
     * iOS `SkullCavernRulesRow.id` and `SkullCavernPlannerConstantsRow.id` are required: a row without it fails the
     * table's decode, so both one-row tables are null, and the other tables still load.
     */
    @Test
    fun aOneRowTableWithoutItsIdIsNull() = runBlocking {
        val tables = CaveAreaTables.of(fixture(mapOf(
            CaveAreaTables.SKULL_CAVERN_RULES to rules(
                """{"id": "veryGood", "label": "v", "inGameOrder": 1}""",
            ).replace(""""id": "skull-cavern", """, ""),
            CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS to
                constants(""""cherryBomb": 1, "bomb": 2, "megaBomb": 4""").replace(""""id": "p", """, ""),
        )))
        assertNull(tables.skullCavernRules)
        assertNull(tables.skullCavernPlannerConstants)
        assertEquals((1..10).toList(), tables.volcanoFloors.map { it.floor })
    }

    /** iOS `SkullCavernPlannerConstantsRow.dto`: a missing luck tier, or one that is not a tier, drops the constants. */
    @Test
    fun aMissingOrUnknownLuckTierDropsTheConstants() = runBlocking {
        val weights = """"cherryBomb": 1, "bomb": 2, "megaBomb": 4"""
        val missing = CaveAreaTables.of(fixture(mapOf(
            CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS to
                constants(weights, perFloor = """"veryGood": 2, "good": 2, "neutral": 3, "bad": 4"""),
        )))
        assertNull(missing.skullCavernPlannerConstants)
        val extra = CaveAreaTables.of(fixture(mapOf(
            CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS to constants(
                weights, perFloor = """"veryGood": 2, "good": 2, "neutral": 3, "bad": 4, "veryBad": 4, "great": 1""",
            ),
        )))
        assertNull(extra.skullCavernPlannerConstants)
    }

    /**
     * iOS `dto` nil: an unknown luck tier drops the rules, a missing explosive drops the constants, and an unknown
     * source, cave, feature, kind, availability or target drops only its row.
     */
    @Test
    fun anUnknownValueDropsItsRow() = runBlocking {
        val tables = CaveAreaTables.of(fixture(mapOf(
            CaveAreaTables.SKULL_CAVERN_RULES to rules(
                """{"id": "good", "label": "g", "inGameOrder": 2}, {"id": "great", "label": "x", "inGameOrder": 1}""",
            ),
            CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS to constants(""""cherryBomb": 1, "bomb": 2"""),
            CaveAreaTables.QI_FLOOR_TARGETS to "[" + listOf(
                qi("b", "skullCavern", 50), qi("a", "skullCavern", 50), qi("c", "skullCavern", 25), qi("d", "mines", 120),
                qi("e", "volcano", 5), qi("f", "mines", 10, source = "rumour"),
            ).joinToString() + "]",
            CaveAreaTables.VOLCANO_FLOORS to """[
                {"id": "volcano-2", "floor": 2, "features": ["chest"], "monsters": [], "resources": []},
                {"id": "volcano-1", "floor": 1, "features": [], "monsters": [], "resources": []},
                {"id": "volcano-3", "floor": 3, "features": ["chest", "lavaLake"], "monsters": [], "resources": []}]""",
            CaveAreaTables.VOLCANO_DWARF_SHOP to "[" + listOf(
                shopItem("z", "item", "always"), shopItem("a", "recipe", "dailyChance"), shopItem("m", "hat", "always"),
                shopItem("n", "item", "weekly"),
            ).joinToString() + "]",
            CaveAreaTables.FORGE_ENCHANTMENTS to """[
                {"id": "swift", "name": "Swift", "appliesTo": ["axe", "pan"], "innateSet": null, "effect": "e",
                 "cost": []},
                {"id": "artful", "name": "Artful", "appliesTo": ["weapon", "shield"], "innateSet": null, "effect": "e",
                 "cost": []},
                {"id": "combined-rings", "name": "Rings", "appliesTo": ["ring-combine"], "innateSet": null,
                 "effect": "e", "cost": [{"itemId": "(O)848", "quantity": 20}]}]""",
            CaveAreaTables.CAVE_SECRET_AREAS to """[
                {"id": "sewers", "name": "Sewers", "unlockText": "t", "unlockItemIds": [], "inGameOrder": 2},
                {"id": "quarry-mine", "name": "Quarry", "unlockText": "t", "unlockItemIds": [], "inGameOrder": 1}]""",
        )))
        assertNull(tables.skullCavernRules)
        assertNull(tables.skullCavernPlannerConstants)
        // By (cave raw, target floor, id): "mines" sorts before "skullCavern"; a floor tie is ordered by id.
        assertEquals(listOf("d", "c", "a", "b"), tables.qiFloorTargets.map { it.id })
        assertEquals(listOf(1, 2), tables.volcanoFloors.map { it.floor })
        assertEquals(listOf("a", "z"), tables.volcanoDwarfShop.map { it.id })
        assertEquals(listOf("combined-rings", "swift"), tables.forgeEnchantments.map { it.id })
        assertEquals(listOf(ForgeTarget.RING_COMBINE), tables.forgeEnchantments[0].appliesTo)
        assertEquals(listOf(ForgeTarget.AXE, ForgeTarget.PAN), tables.forgeEnchantments[1].appliesTo)
        assertEquals(listOf("quarry-mine", "sewers"), tables.caveSecretAreas.map { it.id })
    }

    /** iOS sorts the rules' luck tiers by `inGameOrder`, whatever the file's order; an extra key drops the constants. */
    @Test
    fun theLuckTiersAreSortedAndAnExtraKeyDropsTheConstants() = runBlocking {
        val tables = CaveAreaTables.of(fixture(mapOf(
            CaveAreaTables.SKULL_CAVERN_RULES to rules(
                """{"id": "bad", "label": "b", "inGameOrder": 4}, {"id": "veryGood", "label": "v", "inGameOrder": 1}""",
            ),
            CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS to
                constants(""""cherryBomb": 1, "bomb": 2, "megaBomb": 4, "dynamite": 8"""),
        )))
        assertEquals(listOf(LuckTier.VERY_GOOD, LuckTier.BAD), tables.skullCavernRules?.luckTiers?.map { it.tier })
        assertNull(tables.skullCavernPlannerConstants)
        val whole = CaveAreaTables.of(fixture(mapOf(
            CaveAreaTables.SKULL_CAVERN_PLANNER_CONSTANTS to constants(""""cherryBomb": 1, "bomb": 2, "megaBomb": 4"""),
        )))
        assertEquals(CaveAreaFixtures.constants, whole.skullCavernPlannerConstants)
    }

    /** The bundled assets with each of [tables] (name to rows JSON) replaced (`animals/AnimalRowsTest.kt`'s pattern). */
    private fun fixture(tables: Map<String, String>): GuideData = GuideData(GuideDataSource { path ->
        val name = path.removeSuffix(".json")
        tables[name]?.let { rows ->
            """{"table": "$name", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
                "generatedBy": "fixture", "rows": $rows}""".byteInputStream()
        } ?: File(GuideDataTestFiles.assetsDir, path).inputStream()
    })

    private fun rules(tiers: String): String =
        """[{"id": "skull-cavern", "unlockItemId": "(O)1", "openHours": {"opens": "10:00", "closes": "17:00",
            "via": "bus"}, "luckTiers": [$tiers], "facts": ["f"]}]"""

    private fun constants(
        weights: String,
        perFloor: String = """"veryGood": 2, "good": 2, "neutral": 3, "bad": 4, "veryBad": 4""",
    ): String =
        """[{"id": "p", "isAppEstimate": true, "explosiveWeights": {$weights},
            "cherryEquivalentsPerFloor": {$perFloor}}]"""

    private fun qi(id: String, cave: String, floor: Int, source: String = "quest"): String =
        """{"id": "$id", "source": "$source", "sourceId": "$id", "cave": "$cave", "targetFloor": $floor,
            "dangerous": false, "timeLimitDays": null, "reward": "r"}"""

    private fun shopItem(id: String, kind: String, availability: String): String =
        """{"id": "$id", "itemId": "(O)1", "kind": "$kind", "price": 1, "currencyItemId": null,
            "availability": "$availability", "chancePercent": null, "limit": null}"""
}
