package com.pickledgames.stardewvalleyguide.guidedata

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideDataLoaderTest {

    private val data = GuideDataTestFiles.guideData()
    private val manifest = runBlocking { data.manifest() }
    private val expected = GuideDataTestFiles.expectedRowCounts

    @Test
    fun everyManifestFileParses() = runBlocking {
        for (path in manifest.files.keys) {
            if (path in expected) {
                val table = data.untypedTable(path)
                assertEquals(path, expected.getValue(path), table.rows.size)
                assertEquals(path, manifest.gameVersion, table.gameVersion)
                if ('/' !in path) {
                    // Top-level tables: file name is the table name, one content version for all.
                    assertEquals(path, path.removeSuffix(".json"), table.table)
                    assertEquals(path, manifest.contentVersion, table.contentVersion)
                }
            } else {
                // Not an envelope (a content pack's manifest.json).
                assertTrue(path, data.rawJson(path).isNotEmpty())
            }
        }
        // Every top-level file in the manifest is a table with a row count.
        assertEquals(manifest.files.keys.filter { '/' !in it }.toSet(), expected.keys.filter { '/' !in it }.toSet())
    }

    @Test
    fun typedTablesParseWithTheIosRowCounts() = runBlocking {
        val typed: Map<String, GuideTable<*>> = mapOf(
            "Items" to data.items(),
            "Villagers" to data.villagers(),
            "GiftTastes" to data.giftTastes(),
            "Bundles" to data.bundles(),
            "BundleSlots" to data.bundleSlots(),
            "Fish" to data.fish(),
            "Crops" to data.crops(),
            "Museum" to data.museum(),
            "Recipes" to data.recipes(),
            "CraftingRecipes" to data.craftingRecipes(),
            "Festivals" to data.festivals(),
            "Schedules" to data.schedules(),
        )
        for ((name, table) in typed) {
            assertEquals(name, name, table.table)
            assertEquals(name, expected.getValue("$name.json"), table.rows.size)
            assertEquals(name, 1, table.schemaVersion)
        }
        // Pinned counts at iOS 034ccf35, so a resync that changes them is a visible diff here too.
        assertEquals(1054, typed.getValue("Items").rows.size)
        assertEquals(34, typed.getValue("Villagers").rows.size)
        assertEquals(16048, typed.getValue("GiftTastes").rows.size)
    }

    @Test
    fun everyGiftTasteReferencesAnExistingVillagerAndItem() = runBlocking {
        val villagerIds = data.villagers().rows.map { it.id }.toSet()
        val itemIds = data.items().rows.map { it.id }.toSet()
        val tastes = data.giftTastes().rows
        val badVillagers = tastes.filter { it.villagerId !in villagerIds }.map { it.id }
        val badItems = tastes.filter { it.itemId !in itemIds }.map { it.id }
        assertTrue("unknown villagerId in $badVillagers", badVillagers.isEmpty())
        assertTrue("unknown itemId in $badItems", badItems.isEmpty())
        assertEquals(setOf("love", "like", "neutral", "dislike", "hate"), tastes.map { it.taste }.toSet())
    }

    @Test
    fun typedFieldsCarryTheJsonValues() = runBlocking {
        val abigail = data.villagers().rows.single { it.name == "Abigail" }
        assertTrue(abigail.marriageable)
        assertTrue(abigail.events.isNotEmpty())
        val crafting = data.craftingRecipes().rows
        assertTrue(crafting.all { ing -> ing.ingredients.all { (it.itemId == null) != (it.category == null) } })
        assertTrue(data.fish().rows.any { it.legendary })
        assertTrue(data.schedules().rows.all { it.variants.isNotEmpty() })
    }

    @Test
    fun tablesAreParsedOnceAndCached() = runBlocking {
        assertSame(data.items(), data.items())
    }
}
