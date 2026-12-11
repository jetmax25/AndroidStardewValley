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

/**
 * [CaveGuideTables.of], the one loader every Cave Guide model takes (ASV-561): iOS `CaveGuideWiringTests`'
 * `testTheTablesComeFromTheTypedLoader` and `testTheDefaultDependenciesCarryTheBundledTables`
 * (`Packages/AppShell/Tests/AppShellTests/CaveGuideWiringTests.swift:27, 67` at `034ccf35`). Android has no
 * coordinator: the dependencies iOS checks are this function's result.
 */
class CaveGuideTablesTest {

    private val bundled = GuideDataTestFiles.guideData()

    /**
     * Over a source that holds every table with zero rows (iOS's empty fixture folder: Android's list tables throw on
     * a missing file, so each is served as an empty envelope), every table is empty or null, while the bundled ones
     * are not: only the injected [GuideData] can produce this result.
     */
    @Test
    fun theTablesComeFromTheTypedLoader() = runBlocking {
        val contrast = CaveGuideTables.of(bundled)
        assertEquals("the bundled tables are the contrast", 120, contrast.mines.floors.size)
        assertFalse("the bundled guild shop is the contrast", contrast.mines.guildShop.isEmpty())
        assertNotNull("the bundled Mines rules are the contrast", contrast.mines.rules)
        assertFalse("the bundled prep table is the contrast", contrast.mines.prep.isEmpty())
        assertFalse("the bundled monsters are the contrast", contrast.monsters.isEmpty())
        assertFalse("the bundled item graph is the contrast", contrast.items.allItems.isEmpty())
        assertNotNull("the bundled rules are the contrast", contrast.caveAreas.skullCavernRules)
        assertNotNull("the bundled constants are the contrast", contrast.caveAreas.skullCavernPlannerConstants)
        assertFalse("the bundled Qi targets are the contrast", contrast.caveAreas.qiFloorTargets.isEmpty())
        assertFalse("the bundled Volcano floors are the contrast", contrast.caveAreas.volcanoFloors.isEmpty())
        assertFalse("the bundled dwarf shop is the contrast", contrast.caveAreas.volcanoDwarfShop.isEmpty())
        assertFalse("the bundled Forge table is the contrast", contrast.caveAreas.forgeEnchantments.isEmpty())
        assertFalse("the bundled secret areas are the contrast", contrast.caveAreas.caveSecretAreas.isEmpty())

        val tables = CaveGuideTables.of(emptySource())
        assertEquals("the floors did not come from the injected loader", 0, tables.mines.floors.size)
        assertEquals(0, tables.mines.guildShop.size)
        assertNull(tables.mines.rules)
        assertEquals("the prep categories did not come from the injected loader", 0, tables.mines.prep.size)
        assertTrue(tables.monsters.isEmpty())
        assertEquals("the finder's items did not come from the injected loader", 0, tables.items.allItems.size)
        assertNull("the Skull Cavern rules did not come from the injected loader", tables.caveAreas.skullCavernRules)
        assertNull(
            "the planner constants did not come from the injected loader",
            tables.caveAreas.skullCavernPlannerConstants,
        )
        assertEquals("the Qi targets did not come from the injected loader", 0, tables.caveAreas.qiFloorTargets.size)
        assertEquals("the Volcano floors did not come from the injected loader", 0, tables.caveAreas.volcanoFloors.size)
        assertEquals("the dwarf shop did not come from the injected loader", 0, tables.caveAreas.volcanoDwarfShop.size)
        assertEquals("the Forge table did not come from the injected loader", 0, tables.caveAreas.forgeEnchantments.size)
        assertEquals("the secret areas did not come from the injected loader", 0, tables.caveAreas.caveSecretAreas.size)
    }

    /** With the bundled content, every table the Cave Guide reads arrives whole and non-empty. */
    @Test
    fun theDefaultDependenciesCarryTheBundledTables() = runBlocking {
        val tables = CaveGuideTables.of(bundled)
        val mines = MinesTables.of(bundled)
        val caveAreas = CaveAreaTables.of(bundled)
        assertFalse("the finder's items are empty", tables.items.allItems.isEmpty())
        assertEquals(bundled.itemGraph().allItems.size, tables.items.allItems.size)
        assertFalse("the prep categories are empty", tables.mines.prep.isEmpty())
        assertEquals(mines.prep, tables.mines.prep)
        assertFalse("the floors are empty", tables.mines.floors.isEmpty())
        assertEquals(mines.floors, tables.mines.floors)
        assertFalse("the guild shop is empty", tables.mines.guildShop.isEmpty())
        assertEquals(mines.guildShop, tables.mines.guildShop)
        assertNotNull("the Mines rules are missing", tables.mines.rules)
        assertEquals(mines.rules, tables.mines.rules)
        assertFalse("the monsters are empty", tables.monsters.isEmpty())
        assertEquals(MonstersTables(bundled).monsters(), tables.monsters)

        assertNotNull("the Skull Cavern rules are missing", tables.caveAreas.skullCavernRules)
        assertEquals(caveAreas.skullCavernRules, tables.caveAreas.skullCavernRules)
        assertNotNull("the planner constants are missing", tables.caveAreas.skullCavernPlannerConstants)
        assertEquals(caveAreas.skullCavernPlannerConstants, tables.caveAreas.skullCavernPlannerConstants)
        assertFalse("the Qi targets are empty", tables.caveAreas.qiFloorTargets.isEmpty())
        assertEquals(caveAreas.qiFloorTargets, tables.caveAreas.qiFloorTargets)
        assertFalse("the Volcano floors are empty", tables.caveAreas.volcanoFloors.isEmpty())
        assertEquals(caveAreas.volcanoFloors, tables.caveAreas.volcanoFloors)
        assertFalse("the dwarf shop is empty", tables.caveAreas.volcanoDwarfShop.isEmpty())
        assertEquals(caveAreas.volcanoDwarfShop, tables.caveAreas.volcanoDwarfShop)
        assertFalse("the Forge table is empty", tables.caveAreas.forgeEnchantments.isEmpty())
        assertEquals(caveAreas.forgeEnchantments, tables.caveAreas.forgeEnchantments)
        assertFalse("the secret areas are empty", tables.caveAreas.caveSecretAreas.isEmpty())
        assertEquals(caveAreas.caveSecretAreas, tables.caveAreas.caveSecretAreas)
    }

    /** Every `<Table>.json` as a zero-row envelope (`animals/AnimalRowsTest.kt`'s `fixture` shape), no other file. */
    private fun emptySource(): GuideData = GuideData(GuideDataSource { path ->
        val name = path.removeSuffix(".json")
        """{"table": "$name", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
            "generatedBy": "fixture", "rows": []}""".byteInputStream()
    })
}
