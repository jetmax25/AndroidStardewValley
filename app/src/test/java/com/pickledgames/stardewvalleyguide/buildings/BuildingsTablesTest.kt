package com.pickledgames.stardewvalleyguide.buildings

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [BuildingsTables] over the bundled `guidedata/` (ASV-469): iOS `BuildingsWiringTests.testTheTablesComeFromTheTypedLoader`
 * (`Packages/AppShell/Tests/AppShellTests/BuildingsWiringTests.swift` at `034ccf35`) and the data half of
 * `BuildingsListViewModelTests.testTheBundledTablesMakeEveryRowAndNameEveryMaterial`.
 */
class BuildingsTablesTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = runBlocking { BuildingsTables.of(guideData) }

    @Test
    fun theTablesComeFromTheTypedLoader() {
        assertEquals(listOf(26, 23, 9), listOf(tables.buildings.size, tables.toolUpgrades.size, tables.renovations.size))
        for (orders in listOf(
            tables.buildings.map { it.inGameOrder },
            tables.toolUpgrades.map { it.inGameOrder },
            tables.renovations.map { it.inGameOrder },
        )) {
            assertEquals("not in inGameOrder", orders.sorted(), orders)
        }
        val coop = tables.buildings.single { it.id == "coop" }
        assertEquals(BuildingRow(
            "coop", "Coop", BuildingBuilder.ROBIN, BuildingCategory.FARM, 4000,
            listOf(BuildingMaterial("(O)388", 300), BuildingMaterial("(O)390", 100)),
            coop.buildDays, null, coop.footprint, coop.summary, coop.inGameOrder,
        ), coop)
        assertEquals("bigCoop", tables.buildings.single { it.id == "deluxeCoop" }.upgradesFromId)
        assertEquals(BuildingCategory.HOUSE, tables.buildings.single { it.id == "kitchen" }.category)
        assertEquals(BuildingBuilder.WIZARD, tables.buildings.single { it.id == "goldClock" }.builder)
        val gold = tables.toolUpgrades.single { it.id == "pickaxe.gold" }
        assertEquals("pickaxe", gold.tool)
        assertEquals(ToolLevel.GOLD, gold.level)
        assertEquals(3, gold.level.tier)
        assertEquals(listOf(1, 2, 3, 4), ToolLevel.entries.map { it.tier })
        assertEquals("kidsRoom", tables.renovations.single { it.id == "addAttic" }.requiresId)
        assertEquals(0, tables.renovations.single { it.id == "removeCrib" }.goldCost)
        assertEquals("row ids collide", 26 + 23 + 9, (
            tables.buildings.map { UpgradeRef(UpgradeKind.BUILDING, it.id) } +
                tables.toolUpgrades.map { UpgradeRef(UpgradeKind.TOOL_UPGRADE, it.id) } +
                tables.renovations.map { UpgradeRef(UpgradeKind.RENOVATION, it.id) }
            ).map { it.rowId }.toSet().size)
    }

    @Test
    fun everyMaterialAndBarNamesAnItem() = runBlocking {
        val items = guideData.items().rows.map { it.id }.toSet()
        val named = tables.buildings.flatMap { b -> b.materials.map { b.id to it.itemId } } +
            tables.toolUpgrades.map { it.id to it.barItemId }
        assertTrue(named.isNotEmpty())
        val missing = named.filter { (_, item) -> item !in items }
        assertEquals("materials naming no item", emptyList<Pair<String, String>>(), missing)
        assertTrue("a material's quantity is not positive", tables.buildings.all { b -> b.materials.all { it.quantity > 0 } })
    }
}
