package com.pickledgames.stardewvalleyguide.caveguide

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.monsters.MonstersTables
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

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
        assertEquals("guild not by (unlockFloor, id)", guild.sortedWith(compareBy({ it.unlockFloor }, { it.id })), guild)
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

    /** iOS `cachedMinesRules`: a rules file that fails to load is nil rules, not an error. */
    @Test
    fun aMissingRulesFileIsNullRules() = runBlocking {
        val missing = GuideData(GuideDataSource { path ->
            if (path == "${MinesTables.MINES_RULES}.json") throw FileNotFoundException(path)
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val tables = MinesTables.of(missing)
        assertNull(tables.rules)
        assertEquals(120, tables.floors.size)
    }

    /** iOS `MinesRulesRow.dto`: `GDSeason(rawValue:)` is nil for "monsoon", so the rules are nil (never spring). */
    @Test
    fun anUnknownSeasonIsNullRules() = runBlocking {
        assertNull(MinesTables.of(fixture(mapOf(MinesTables.MINES_RULES to rules(season = "monsoon")))).rules)
        assertEquals(
            MinesOpenDate(Season.SUMMER, day = 5, year = 1),
            MinesTables.of(fixture(mapOf(MinesTables.MINES_RULES to rules(season = "summer")))).rules?.openDate,
        )
        assertNull(MinesTables.of(fixture(mapOf(MinesTables.MINES_RULES to "[]"))).rules)
    }

    /** iOS `MinesRulesRow.id` is required: a row without it fails the table's decode, so the rules are nil. */
    @Test
    fun aRulesRowWithoutItsIdIsNullRules() = runBlocking {
        assertNull(MinesTables.of(fixture(mapOf(MinesTables.MINES_RULES to rules(season = "spring", id = null)))).rules)
    }

    /** iOS `dto` nil: an unknown band, special floor, guild category or prep kind drops only that row. */
    @Test
    fun anUnknownEnumValueDropsItsRow() = runBlocking {
        val tables = MinesTables.of(fixture(mapOf(
            MinesTables.MINE_FLOORS to "[" + listOf(
                floor(2, band = "earth"),
                floor(1, band = "earth", special = "\"infested\""),
                floor(3, band = "sky"),
                floor(4, band = "earth", special = "\"infested\", \"volcanic\""),
            ).joinToString() + "]",
            MinesTables.GUILD_SHOP_UNLOCKS to """[
                {"id": "b-sword", "itemId": "(W)1", "price": 1, "unlockFloor": 10, "category": "weapon"},
                {"id": "a-ring", "itemId": "(O)1", "price": 1, "unlockFloor": 10, "category": "ring"},
                {"id": "a-hat", "itemId": "(H)1", "price": 1, "unlockFloor": 0, "category": "hat"},
                {"id": "z-boots", "itemId": "(B)1", "price": 1, "unlockFloor": 0, "category": "boots"}]""",
            MinesTables.MINE_PREP_ITEMS to """[
                {"id": "bombs", "name": "Bombs", "inGameOrder": 2, "itemIds": [], "purpose": "p"},
                {"id": "snacks", "name": "Snacks", "inGameOrder": 1, "itemIds": [], "purpose": "p"},
                {"id": "food", "name": "Food", "inGameOrder": 0, "itemIds": [], "purpose": "p"}]""",
        )))
        assertEquals(listOf(1, 2), tables.floors.map { it.floor })
        assertEquals(listOf(MineSpecialFloor.INFESTED), tables.floors[0].possibleSpecialFloors)
        // A tie on the unlock floor is ordered by id (iOS `(unlockFloor, id) <`).
        assertEquals(listOf("z-boots", "a-ring", "b-sword"), tables.guildShop.map { it.id })
        assertEquals(listOf(MinePrepKind.FOOD, MinePrepKind.BOMBS), tables.prep.map { it.id })
    }

    /** The bundled assets with each of [tables] (name to rows JSON) replaced (`animals/AnimalRowsTest.kt`'s pattern). */
    private fun fixture(tables: Map<String, String>): GuideData = GuideData(GuideDataSource { path ->
        val name = path.removeSuffix(".json")
        tables[name]?.let { rows ->
            """{"table": "$name", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
                "generatedBy": "fixture", "rows": $rows}""".byteInputStream()
        } ?: File(GuideDataTestFiles.assetsDir, path).inputStream()
    })

    private fun rules(season: String, id: String? = "mines"): String {
        val idField = if (id == null) "" else "\"id\": \"$id\", "
        return """[{$idField"openDate": {"season": "$season", "day": 5, "year": 1},
            "elevatorInterval": 5, "floorCount": 120, "dangerousModeSources": []}]"""
    }

    private fun floor(n: Int, band: String, special: String = ""): String =
        """{"id": "floor-$n", "floor": $n, "band": "$band", "subTheme": null, "isElevatorStop": false, "ores": [],
            "gems": [], "geodes": [], "forage": [], "monsters": [], "dangerousMonsters": [],
            "possibleSpecialFloors": [$special], "treasure": null, "note": null}"""
}
