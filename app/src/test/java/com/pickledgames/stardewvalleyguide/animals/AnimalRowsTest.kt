package com.pickledgames.stardewvalleyguide.animals

import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * [AnimalTables] (ASV-460): iOS `AnimalRow`, `PetRow`, `AnimalBuildingRow` `dto` and the `PipelineGuideDataLoader`
 * orders (`034ccf35`) over the bundled tables and fixtures with rows iOS drops.
 */
class AnimalRowsTest {

    /**
     * Ports `AnimalsWiringTests.testTheTablesComeFromTheTypedLoader`: the bundled tables are the contrast (14 animals),
     * and a GuideData whose tables hold no rows reads none, so the lists come from the typed loader.
     */
    @Test
    fun theTablesComeFromTheTypedLoader() = runBlocking {
        val tables = AnimalTables(GuideDataTestFiles.guideData())
        val animals = tables.animals()
        assertEquals(14, animals.size)
        assertEquals("white-chicken", animals.first().id)
        assertEquals("ostrich", animals.last().id)
        assertEquals((1..14).toList(), animals.map { it.inGameOrder })
        val pets = tables.pets()
        assertEquals(listOf("cat", "dog", "turtle"), pets.map { it.id })
        assertEquals(PetBreed("Cat 1", 40000), pets.first().breeds.first())
        val buildings = tables.animalBuildings()
        assertEquals(6, buildings.size)
        assertEquals("coop", buildings.first().id)
        assertEquals("deluxeBarn", buildings.last().id)

        val empty = AnimalTables(
            fixture(mapOf("Animals" to "[]", "Pets" to "[]", "AnimalBuildings" to "[]")),
        )
        assertEquals(0, empty.animals().size)
        assertEquals(0, empty.pets().size)
        assertEquals(0, empty.animalBuildings().size)
    }

    @Test
    fun animalBuildingsReadByFamilyThenCapacityNotFileOrder() = runBlocking {
        val buildings = AnimalTables(GuideDataTestFiles.guideData()).animalBuildings()
        assertEquals(
            listOf("Coop", "Big Coop", "Deluxe Coop", "Barn", "Big Barn", "Deluxe Barn"),
            buildings.map { it.name },
        )
        assertEquals(listOf(4, 8, 12, 4, 8, 12), buildings.map { it.capacity })
        assertNull(buildings.first().upgradesFromId)
        assertEquals("coop", buildings[1].upgradesFromId)
        // The file starts with Barn, so the order is the loader's, not the file's.
        val raw = GuideDataTestFiles.guideData().untypedTable("AnimalBuildings.json").rows.map { it["name"] }
        assertTrue(raw.toString(), raw != buildings.map { it.name })
    }

    @Test
    fun aBucketToolOrAnUnknownHousingDropsTheRow() = runBlocking {
        val tables = AnimalTables(fixture(mapOf("Animals" to ANIMALS, "AnimalBuildings" to BUILDINGS)))
        val animals = tables.animals()
        assertEquals(listOf("duck", "goat"), animals.map { it.id })
        assertEquals(AnimalHousing.COOP, animals[0].housing)
        assertNull(animals[0].purchasePrice)
        assertEquals(listOf(AnimalTool.NONE, AnimalTool.SHEARS), animals[0].products.map { it.tool })
        assertEquals(AnimalTool.PAIL, animals[1].products.single().tool)
        assertEquals(listOf("bigCoop", "barn"), tables.animalBuildings().map { it.id })
    }

    @Test
    fun pigsFirstProductIsTruffle() = runBlocking {
        val pig = AnimalTables(GuideDataTestFiles.guideData()).animals().single { it.name == "Pig" }
        assertEquals("(O)430", pig.products.first().itemId)
        assertEquals(AnimalHousing.BARN, pig.housing)
    }

    @Test
    fun theInstanceKeepsEachListAfterTheFirstRead() = runBlocking {
        val tables = AnimalTables(GuideDataTestFiles.guideData())
        assertSame(tables.animals(), tables.animals())
        assertSame(tables.pets(), tables.pets())
        assertSame(tables.animalBuildings(), tables.animalBuildings())
    }

    @Test
    fun aFirstReadThatThrowsIsNotKeptAndTheNextCallRetries() = runBlocking {
        var petsOpens = 0
        val tables = AnimalTables(GuideData(GuideDataSource { path ->
            if (path == "Pets.json" && petsOpens++ == 0) throw java.io.IOException("first read fails")
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        }))
        val first = runCatching { tables.pets() }
        assertTrue(first.toString(), first.exceptionOrNull() is java.io.IOException)
        assertEquals(listOf("cat", "dog", "turtle"), tables.pets().map { it.id })
        assertEquals(2, petsOpens)
    }

    /** The bundled assets with each of [tables] (name → rows JSON) replaced. */
    private fun fixture(tables: Map<String, String>): GuideData = GuideData(GuideDataSource { path ->
        val name = path.removeSuffix(".json")
        tables[name]?.let { rows ->
            """{"table": "$name", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
                "generatedBy": "fixture", "rows": $rows}""".byteInputStream()
        } ?: File(GuideDataTestFiles.assetsDir, path).inputStream()
    })

    private companion object {
        /** Out of order; one product with tool `bucket`, one `pen` housing: both dropped. */
        const val ANIMALS = """
        [{"id": "goat", "name": "Goat", "housing": "barn", "buildingId": "bigBarn", "purchasePrice": 4000,
          "obtainText": "Marnie.", "daysToMature": 5, "variants": [], "inGameOrder": 9,
          "products": [{"itemId": "(O)436", "everyNDays": 2, "condition": "Milk.", "tool": "pail"}]},
         {"id": "bucket-cow", "name": "Bucket Cow", "housing": "barn", "buildingId": "barn", "purchasePrice": 1500,
          "obtainText": "Nowhere.", "daysToMature": 5, "variants": [], "inGameOrder": 7,
          "products": [{"itemId": "(O)184", "everyNDays": 1, "condition": "Milk.", "tool": "bucket"}]},
         {"id": "pen-pig", "name": "Pen Pig", "housing": "pen", "buildingId": "barn", "purchasePrice": 16000,
          "obtainText": "Nowhere.", "daysToMature": 10, "variants": [], "inGameOrder": 8, "products": []},
         {"id": "duck", "name": "Duck", "housing": "coop", "buildingId": "bigCoop", "purchasePrice": null,
          "obtainText": "Marnie.", "daysToMature": 5, "variants": [], "inGameOrder": 4,
          "products": [{"itemId": "(O)442", "everyNDays": 2, "condition": "Egg.", "tool": "none"},
                       {"itemId": "(O)444", "everyNDays": 2, "condition": "Feather.", "tool": "shears"}]}]
        """

        /** Barn first in the file; one `pen` housing, dropped. */
        const val BUILDINGS = """
        [{"id": "barn", "name": "Barn", "housing": "barn", "capacity": 4, "upgradesFromId": null},
         {"id": "pen", "name": "Pen", "housing": "pen", "capacity": 2, "upgradesFromId": null},
         {"id": "bigCoop", "name": "Big Coop", "housing": "coop", "capacity": 8, "upgradesFromId": "coop"}]
        """
    }
}
