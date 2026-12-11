package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [MinesTables] over the bundled `guidedata/` (ASV-560): iOS `MineTablesTests`
 * (`Packages/GuideData/Tests/GuideDataTests/PipelineGuideDataLoaderTests.swift:558` at `034ccf35`), over the real
 * tables as iOS reads the real generated JSON.
 */
class MinesTablesTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = runBlocking { MinesTables.of(guideData) }

    private fun jsonRowCount(table: String): Int = runBlocking { guideData.untypedTable("$table.json").rows.size }

    /** iOS `testEveryAccessorReturnsEveryJSONRow`: an unknown enum value drops a row, and it shows here. */
    @Test
    fun everyAccessorReturnsEveryJsonRow() {
        assertEquals(jsonRowCount(MinesTables.MINE_FLOORS), tables.floors.size)
        assertEquals(jsonRowCount(MinesTables.GUILD_SHOP_UNLOCKS), tables.guildShop.size)
        assertEquals(jsonRowCount(MinesTables.MINE_PREP_ITEMS), tables.prep.size)
        assertEquals(1, jsonRowCount(MinesTables.MINES_RULES))
        assertNotNull(tables.rules)
        assertEquals((1..120).toList(), tables.floors.map { it.floor })
        assertEquals(35, tables.guildShop.size)
        assertEquals(6, tables.prep.size)
    }

    /** iOS `testDecodedValues`. */
    @Test
    fun decodedValues() {
        val floors = tables.floors
        assertEquals((5..120 step 5).toList(), floors.filter { it.isElevatorStop }.map { it.floor })
        // Gold Ore, the resource the finder starts from.
        assertEquals(81, floors.firstOrNull { "(O)384" in it.ores }?.floor)
        val floor41 = floors[40]
        assertEquals(MineBand.FROZEN, floor41.band)
        assertEquals("Frozen Earth", floor41.subTheme)
        assertEquals(listOf("frost-jelly", "frost-bat", "dust-sprite"), floor41.monsterIds)
        assertEquals("frost-jelly", floor41.dangerousMonsterIds.firstOrNull())
        assertEquals(
            listOf(MineSpecialFloor.INFESTED, MineSpecialFloor.SLIME_INFESTED, MineSpecialFloor.QUARRY),
            floors[11].possibleSpecialFloors,
        )
        assertEquals(listOf(MineSpecialFloor.MUSHROOM), floors[80].possibleSpecialFloors)
        assertNull(floors[0].treasure)
        assertEquals("(W)32", floors[39].treasure?.itemId)
        assertNotNull(floors[9].treasure?.note)
        assertEquals(MineBand.BOTTOM, floors[119].band)
        assertEquals("(UNSOURCED)SkullKey", floors[119].treasure?.itemId)
        assertEquals(11, floors.mapNotNull { it.treasure }.size)

        val guild = tables.guildShop
        assertEquals(0, guild.firstOrNull()?.unlockFloor)
        val katana = guild.single { it.id == "lava-katana" }
        assertEquals(listOf(25000, 120), listOf(katana.price, katana.unlockFloor))
        assertEquals(GuildShopCategory.WEAPON, katana.category)
        assertEquals(GuildShopCategory.SLINGSHOT, guild.firstOrNull { it.id == "master-slingshot" }?.category)
        assertEquals(GuildShopCategory.BOOTS, guild.firstOrNull { it.id == "space-boots" }?.category)

        assertEquals(
            listOf(
                MinePrepKind.FOOD, MinePrepKind.HEALING, MinePrepKind.BOMBS, MinePrepKind.STAIRCASES,
                MinePrepKind.WEAPON, MinePrepKind.OTHER,
            ),
            tables.prep.map { it.id },
        )
        val rules = tables.rules!!
        assertEquals(MinesOpenDate(Season.SPRING, day = 5, year = 1), rules.openDate)
        assertEquals(listOf(5, 120), listOf(rules.elevatorInterval, rules.floorCount))
        assertEquals(2, rules.dangerousModeSources.size)
    }

    /** iOS `testReferencesResolve`: every item opens an Items row and every monster a Monsters row. */
    @Test
    fun referencesResolve() = runBlocking {
        val items = guideData.itemGraph()
        val monsters = MonstersTables(guideData).monsters().map { it.id }.toSet()
        val missing = mutableListOf<String>()
        for (floor in tables.floors) {
            for (id in floor.ores + floor.gems + floor.geodes + floor.forage + listOfNotNull(floor.treasure?.itemId)) {
                if (items.item(id) == null) missing += "${floor.id}: $id"
            }
            for (id in floor.monsterIds + floor.dangerousMonsterIds) {
                if (id !in monsters) missing += "${floor.id}: monster $id"
            }
        }
        for (unlock in tables.guildShop) {
            if (items.item(unlock.itemId) == null) missing += unlock.id
        }
        for (category in tables.prep) {
            for (id in category.itemIds) {
                if (items.item(id) == null) missing += "${category.id.raw}: $id"
            }
        }
        assertTrue("nothing was checked", tables.floors.isNotEmpty() && tables.guildShop.isNotEmpty() && tables.prep.isNotEmpty())
        assertEquals("references naming no row", emptyList<String>(), missing)
    }
}
