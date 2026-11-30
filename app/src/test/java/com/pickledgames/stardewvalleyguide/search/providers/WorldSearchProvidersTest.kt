package com.pickledgames.stardewvalleyguide.search.providers

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.CoreSearchEntities
import com.pickledgames.stardewvalleyguide.search.SearchEngine
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import kotlinx.coroutines.runBlocking
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The six world providers over the shipped tables (ASV-140): one entity per row, ids that parse back, and subtitles
 * that equal what the iOS helpers at `034ccf35` print.
 */
class WorldSearchProvidersTest {

    @Test
    fun eachProviderHasOneEntityPerTableRow() {
        assertEquals(rowCount("Monsters"), monsters.size)
        assertEquals(rowCount("Festivals"), festivals.size)
        assertEquals(rowCount("Machines"), machines.size)
        assertEquals(rowCount("Animals"), animals.size)
        assertEquals(rowCount("CraftingRecipes"), crafting.size)
        assertEquals(rowCount("Buildings") + rowCount("ToolUpgrades") + rowCount("Renovations"), upgrades.size)
        val all = monsters + festivals + machines + animals + crafting + upgrades
        assertEquals("ids are unique", all.size, all.map { it.id }.toSet().size)
    }

    @Test
    fun everyIdHasItsPrefixAndParsesBack() {
        checkIds(monsters, SearchKind.MONSTER, "Monster") { MonsterSearchProvider.monsterId(it) }
        checkIds(festivals, SearchKind.FESTIVAL, "Festival") { FestivalSearchProvider.festivalId(it) }
        checkIds(machines, SearchKind.MACHINE, "Machine") { MachineSearchProvider.machineId(it) }
        checkIds(animals, SearchKind.ANIMAL, "Animal") { AnimalSearchProvider.animalId(it) }
        checkIds(crafting, SearchKind.CRAFTING, "Crafting") { CraftingSearchProvider.recipeId(it) }
        checkIds(upgrades, SearchKind.UPGRADE, "Upgrade") { BuildingsSearchProvider.rowId(it) }

        assertEquals("brown-cow", AnimalSearchProvider.animalId("animal:brown-cow"))
        assertNull(AnimalSearchProvider.animalId("monster:bat"))
        assertEquals("(BC)12", MachineSearchProvider.machineId("machine:(BC)12"))
        assertEquals("building:barn", BuildingsSearchProvider.rowId("upgrade:building:barn"))
        // The prefix is dropped once (iOS `dropFirst(idPrefix.count)`).
        assertEquals("crafting:x", CraftingSearchProvider.recipeId("crafting:crafting:x"))
    }

    @Test
    fun subtitlesMatchTheIosHelpers() {
        // MonsterText.swift:43-46: each area once, in GDMonster.Area order ("mines, skullCavern, …, other").
        assertEquals("The Mines, Elsewhere", byId("monster:green-slime").subtitle)
        assertEquals("The Mines, Skull Cavern", byId("monster:carbon-ghost").subtitle)
        assertEquals("The Mines, Quarry Mine", byId("monster:haunted-skull").subtitle)
        // FestivalText.swift:44-49 with CalendarText.swift:9-16.
        assertEquals("Summer 11", byId("festival:luau").subtitle)
        assertEquals("Spring 15–17", byId("festival:desert-festival").subtitle)
        // MachineSearchProvider.swift:21-22: `machine.source.text`.
        assertEquals("Crafting recipe learned at Farming level 8", byId("machine:(BC)12").subtitle)
        // AnimalSearchProvider.swift:24-28: the building's name, else its id.
        assertEquals("Deluxe Barn", byId("animal:pig").subtitle)
        // CraftingSearchProvider.swift:21-22: `recipe.unlock.text`.
        assertEquals("Reach Farming level 8", byId("crafting:(BC)12").subtitle)
        // BuildingsSearchProvider.swift:28-35 with BuildingsText.swift:7-9.
        val barn = byId("upgrade:building:barn")
        assertEquals("Barn", barn.title)
        assertEquals("Building · 6,000g", barn.subtitle)
        assertEquals(listOf("Building", "Upgrade"), barn.keywords)
        assertEquals("House upgrade · 10,000g", byId("upgrade:building:kitchen").subtitle)
        assertEquals("Tool upgrade · 2,000g", byId("upgrade:toolUpgrade:axe.copper").subtitle)
        assertEquals("Renovation · 60,000g", byId("upgrade:renovation:addAttic").subtitle)
        assertEquals("Free", BuildingsSearchProvider.gold(0))
        assertEquals("1,000,000g", BuildingsSearchProvider.gold(1_000_000))
    }

    @Test
    fun anAnimalWhoseBuildingIsMissingShowsTheBuildingId() {
        val animal = AnimalRow("x", "X", "coop", "shed", emptyList(), 1)
        assertEquals("shed", AnimalSearchProvider.entities(listOf(animal), emptyList()).single().subtitle)
    }

    @Test
    fun kegFindsTheMachineBeforeTheItem() {
        val keg = engine.search("keg").entities.filter { it.title == "Keg" }
        val machine = keg.indexOfFirst { it.kind == SearchKind.MACHINE }
        val item = keg.indexOfFirst { it.kind == SearchKind.ITEM }
        assertTrue(keg.toString(), machine >= 0 && item >= 0 && machine < item)
    }

    @Test
    fun slimeFindsAMonster() {
        assertTrue(engine.search("slime").entities.any { it.kind == SearchKind.MONSTER && it.title == "Green Slime" })
    }

    private fun checkIds(
        entities: List<SearchEntity>,
        kind: SearchKind,
        keyword: String,
        parse: (String) -> String?,
    ) {
        assertTrue(entities.isNotEmpty())
        for (entity in entities) {
            assertEquals(entity.id, kind, entity.kind)
            assertTrue(entity.id, entity.id.startsWith("${kind.rawValue}:"))
            val rowId = parse(entity.id)
            assertNotNull(entity.id, rowId)
            assertEquals(entity.id, "${kind.rawValue}:$rowId", entity.id)
            assertNull(entity.id, entity.itemId)
            assertTrue(entity.id, keyword in entity.keywords)
        }
    }

    private fun byId(id: String): SearchEntity = everyWorldEntity.getValue(id)

    private companion object {
        val guideData = GuideDataTestFiles.guideData()
        val monsters = runBlocking { MonsterSearchProvider(guideData).searchEntities() }
        val festivals = runBlocking { FestivalSearchProvider(guideData).searchEntities() }
        val machines = runBlocking { MachineSearchProvider(guideData).searchEntities() }
        val animals = runBlocking { AnimalSearchProvider(guideData).searchEntities() }
        val crafting = runBlocking { CraftingSearchProvider(guideData).searchEntities() }
        val upgrades = runBlocking { BuildingsSearchProvider(guideData).searchEntities() }
        val everyWorldEntity = (monsters + festivals + machines + animals + crafting + upgrades).associateBy { it.id }

        val engine: SearchEngine = runBlocking {
            val core = CoreSearchEntities(guideData)
            SearchEngine(core.searchEntities() + everyWorldEntity.values, core.synonyms())
        }

        /** The table's row count, read from the asset itself. */
        fun rowCount(table: String): Int =
            File(GuideDataTestFiles.assetsDir, "$table.json").readText()
                .let { Moshi.Builder().build().adapter(Map::class.java).fromJson(it)!!["rows"] as List<*> }.size
    }
}
