package com.pickledgames.stardewvalleyguide.guidedata

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.InputStream

/**
 * ASV-408: the merged view (vanilla + the active packs), over the committed `test` fixture pack
 * (`assets/guidedata/Packs/test/`) and synthetic packs written to a temporary folder. Ports iOS
 * `GuideDataTests/ContentPackMergeTests.swift` at `034ccf35` by name, except its two timing tests (ticket Decisions).
 *
 * The fixture pack's own expectations (its villager, its override) are read from its files, so a change to the
 * fixture moves them; the one vanilla fact asserted is Abigail loves Amethyst (wiki "Abigail", Gifts → Love;
 * `GiftTastes.json` row `Abigail|(O)66`).
 */
class ContentPackMergeTest {

    @get:Rule
    val temporary = TemporaryFolder()

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java),
    )

    // Fixture pack files

    private fun json(relative: String): Map<String, Any?> =
        mapAdapter.fromJson(File(GuideDataTestFiles.assetsDir, relative).readText())!!

    @Suppress("UNCHECKED_CAST")
    private fun rows(relative: String): List<Map<String, Any?>> = json(relative)["rows"] as List<Map<String, Any?>>

    private fun fixtureVillagerNames(): List<String> = rows("Packs/test/Villagers.json").map { it["name"] as String }

    private fun vanillaLoader() = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir))
    private fun fixtureLoader() = GuideData(FileGuideDataSource(GuideDataTestFiles.assetsDir), includeFixturePacks = true)

    // Pack off / on

    @Test
    fun testWithThePackOffItsVillagerIsAbsentAndTheVanillaTasteHolds() = runBlocking {
        val loader = fixtureLoader()
        val names = loader.villagers().rows.map { it.name }.toSet()
        for (name in fixtureVillagerNames()) assertFalse(name, name in names)
        assertEquals("love", taste(loader, "Abigail", "Amethyst"))
    }

    @Test
    fun testWithThePackOnItsVillagerShowsByNameAndItsOverrideApplies() = runBlocking {
        val loader = fixtureLoader()
        val vanillaCount = loader.villagers().rows.size
        assertTrue(loader.setActivePacks(listOf("test")))
        assertEquals(listOf("test"), loader.activePacks)
        val names = fixtureVillagerNames()
        assertTrue(names.isNotEmpty())
        val villagers = loader.villagers().rows
        assertEquals(vanillaCount + names.size, villagers.size)
        for (name in names) assertTrue(name, villagers.any { it.name == name && it.id == name })
        // Display is by name: no `<pack>:` id reaches a villager or a gift row (gate G1, N4).
        assertFalse(villagers.toString(), villagers.any { it.id.contains(":") || it.name.contains(":") })
        val gifts = loader.giftTastes().rows
        assertFalse(gifts.any { it.villagerId.contains(":") })
        // The pack villager's id joins its own gift rows, as the readers that key on `VillagerRow.id` need.
        for (name in names) {
            val id = villagers.first { it.name == name }.id
            assertTrue(name, gifts.any { it.villagerId == id })
            assertTrue(name, loader.itemGraph().lovedGiftItems(id).isNotEmpty())
        }
        // The pack's gift rows read under the villager's name.
        val packGifts = rows("Packs/test/GiftTastes.json")
        for (name in names) {
            assertEquals(
                packGifts.count { (it["villagerId"] as String).endsWith(":$name") },
                gifts.count { it.villagerId == name },
            )
        }
        // Every override in Overrides.json is applied (fixture: Abigail|(O)66 → hate).
        val graph = loader.itemGraph()
        for (row in rows("Packs/test/Overrides.json")) {
            val target = row["targetId"] as String
            @Suppress("UNCHECKED_CAST")
            val wanted = (row["set"] as Map<String, Any?>)["taste"] as String
            val (villager, itemId) = target.split("|")
            assertEquals(wanted, taste(loader, villager, graph.item(itemId)!!.name))
        }
        assertNotEquals("love", taste(loader, "Abigail", "Amethyst"))
        // The pack villager's loved items are in the graph under its name.
        assertTrue(graph.lovedBy("(O)66").any { it.villagerId in names })
        assertTrue(loader.packLoadErrors().toString(), loader.packLoadErrors().isEmpty())
    }

    @Test
    fun testTurningThePackOffRestoresVanillaAndDeletesNothing() = runBlocking {
        val loader = fixtureLoader()
        val vanilla = loader.villagers().rows
        loader.setActivePacks(listOf("test"))
        assertTrue("a pack never deletes", loader.villagers().rows.map { it.name }.containsAll(vanilla.map { it.name }))
        val generation = loader.packGeneration.value
        assertTrue(loader.setActivePacks(emptyList()))
        assertEquals(vanilla, loader.villagers().rows)
        assertEquals(generation + 1, loader.packGeneration.value)
        assertFalse("an unchanged set is no change", loader.setActivePacks(emptyList()))
        assertEquals(generation + 1, loader.packGeneration.value)
    }

    /** With no active pack the loader answers exactly as a loader that never heard of packs. */
    @Test
    fun testWithNoPackTheOutputIsByteIdenticalToVanilla() = runBlocking {
        val reference = vanillaLoader()
        val neverActive = fixtureLoader()
        val toggled = fixtureLoader()
        toggled.setActivePacks(listOf("test"))
        toggled.villagers()
        toggled.itemGraph()
        toggled.setActivePacks(emptyList())
        val expected = snapshot(reference)
        assertEquals(expected, snapshot(neverActive))
        assertEquals(expected, snapshot(toggled))
        // With no pack the vanilla tables themselves are returned, not a copy.
        assertSame(toggled.vanillaVillagers(), toggled.villagers())
        assertSame(toggled.vanillaGiftTastes(), toggled.giftTastes())
        assertSame(toggled.vanillaItemGraph(), toggled.itemGraph())
    }

    // Fixture visibility (BACKLOG 5.6, README decision 13)

    @Test
    fun testAFixturePackIsHiddenAndInertUnlessFixturesAreIncluded() = runBlocking {
        val loader = vanillaLoader()
        assertFalse(loader.installedPacks().any { it.id == "test" })
        assertFalse(loader.setActivePacks(listOf("test")))
        assertEquals(0, loader.packGeneration.value)
        assertEquals(snapshot(vanillaLoader()), snapshot(loader))

        val included = fixtureLoader()
        val pack = included.installedPacks().first { it.id == "test" }
        assertTrue(pack.isFixture)
        assertTrue(pack.attribution.isNotBlank())
        assertTrue(included.setActivePacks(listOf("test")))
    }

    @Test
    fun testAPackWithoutTheFixtureFlagIsListedWithFixturesOff() = runBlocking {
        writePack("extra", fixture = null, villagers = listOf(villager("extra:Rowan", "Rowan")))
        writePack("fix", fixture = true, villagers = listOf(villager("fix:Sable", "Sable")))
        val loader = packLoader()
        assertEquals("the fixture `fix` is hidden, `extra` is listed", listOf("extra"), loader.installedPacks().map { it.id })
        assertFalse(loader.setActivePacks(listOf("fix")))
        assertTrue(loader.setActivePacks(listOf("extra", "unknown")))
        assertEquals("an unknown id is ignored", listOf("extra"), loader.activePacks)
        assertTrue(loader.villagers().rows.any { it.name == "Rowan" })
    }

    // Gates N2, N3

    @Test
    fun testAPackVillagerNamedLikeAVanillaOneIsDroppedWithItsRows() = runBlocking {
        writePack(
            "dupe",
            villagers = listOf(villager("dupe:Abigail", "Abigail")),
            giftTastes = listOf(gift("dupe:Abigail", "(O)72", "Diamond", "hate")),
        )
        val loader = packLoader()
        val vanillaGifts = loader.giftTastes().rows.filter { it.villagerId == "Abigail" }
        assertTrue(loader.setActivePacks(listOf("dupe")))
        assertEquals(1, loader.villagers().rows.count { it.name == "Abigail" })
        assertEquals(packLoader().villagers().rows.size, loader.villagers().rows.size)
        assertEquals(vanillaGifts, loader.giftTastes().rows.filter { it.villagerId == "Abigail" })
        assertTrue(
            loader.packLoadErrors().toString(),
            loader.packLoadErrors().any { "Packs/dupe/Villagers.json:dupe:Abigail" in it && "already a villager" in it },
        )
    }

    /**
     * Every pack table decodes: the committed fixture's three tables read with no error; a synthetic pack with all
     * four (Villagers, GiftTastes, Items, Overrides) merges each one; a villager row with no `name` is dropped and
     * logged, one with no `birthday` is kept.
     */
    @Test
    fun testEveryPackTableDecodes() = runBlocking {
        val bundled = fixtureLoader()
        bundled.setActivePacks(listOf("test"))
        val bundledNames = bundled.villagers().rows.map { it.name }
        assertTrue(bundled.packLoadErrors().toString(), bundled.packLoadErrors().isEmpty())
        assertTrue(bundledNames.containsAll(fixtureVillagerNames()))
        val vanillaGiftCount = bundled.vanillaGiftTastes().rows.size
        assertEquals(vanillaGiftCount + rows("Packs/test/GiftTastes.json").size, bundled.giftTastes().rows.size)

        val nameless = villager("all:Nobody", "x") - "name"
        val unborn = villager("all:Wren", "Wren") - "birthday"
        val item = rows("Items.json").first().toMutableMap()
        item["id"] = "all:Starfruit Jam"
        item["name"] = "Starfruit Jam (pack)"
        writePack(
            "all",
            villagers = listOf(villager("all:Rowan", "Rowan"), nameless, unborn),
            giftTastes = listOf(gift("all:Rowan", "all:Starfruit Jam", "Starfruit Jam (pack)", "love")),
            items = listOf(item),
            overrides = listOf(override("Abigail|(O)66", "like")),
        )
        val loader = packLoader()
        loader.setActivePacks(listOf("all"))
        val villagers = loader.villagers().rows
        assertTrue(villagers.any { it.name == "Rowan" })
        assertTrue(villagers.any { it.name == "Wren" })
        assertNull(villagers.first { it.name == "Wren" }.birthday)
        val graph = loader.itemGraph()
        assertNotNull(graph.item("all:Starfruit Jam"))
        assertEquals(listOf("Rowan"), graph.lovedBy("all:Starfruit Jam").map { it.villagerId })
        assertEquals("like", taste(loader, "Abigail", "Amethyst"))
        assertTrue(
            loader.packLoadErrors().toString(),
            loader.packLoadErrors().any { "Packs/all/Villagers.json" in it && "1 row(s)" in it },
        )
    }

    // Overrides that cannot apply

    @Test
    fun testAnOverrideWithNoTargetOrAFieldNotAllowedIsSkipped() = runBlocking {
        writePack(
            "bad",
            overrides = listOf(
                override("Abigail|(O)999999", "hate"),
                mapOf(
                    "id" to "GiftTastes|Abigail|(O)66", "table" to "GiftTastes", "targetId" to "Abigail|(O)66",
                    "set" to mapOf("itemName" to "Rock"),
                ),
                override("Abigail|(O)66", "adore"),
                mapOf("id" to "Villagers|Abigail", "table" to "Villagers", "targetId" to "Abigail", "set" to mapOf("name" to "Abby")),
            ),
        )
        val loader = packLoader()
        loader.setActivePacks(listOf("bad"))
        assertEquals("love", taste(loader, "Abigail", "Amethyst"))
        assertTrue(loader.villagers().rows.any { it.name == "Abigail" })
        for (fragment in listOf(
            "no GiftTastes row Abigail|(O)999999", "itemName cannot be overridden",
            "taste adore is not a taste", "table Villagers cannot be overridden",
        )) {
            assertTrue(fragment, loader.packLoadErrors().any { fragment in it })
        }
    }

    // Bounds

    @Test
    fun testOnlyMaxPacksFoldersAreRead() = runBlocking {
        for (index in 0..ContentPacks.MAX_PACKS) writePack("p%02d".format(index))
        val loader = packLoader()
        assertEquals(ContentPacks.MAX_PACKS, loader.installedPacks().size)
        assertTrue(loader.packLoadErrors().any { "only the first ${ContentPacks.MAX_PACKS}" in it })
    }

    @Test
    fun testATableOverTheRowBoundIsNotMerged() = runBlocking {
        val many = (0..ContentPacks.MAX_ROWS_PER_PACK_TABLE).map { gift("Abigail", "(O)${it + 100_000}", "X$it", "like") }
        writePack("huge", villagers = listOf(villager("huge:Rowan", "Rowan")), giftTastes = many)
        val loader = packLoader()
        loader.setActivePacks(listOf("huge"))
        assertFalse(loader.villagers().rows.any { it.name == "Rowan" })
        assertTrue(loader.packLoadErrors().any { "Packs/huge" in it && "not merged" in it })
    }

    // Vanilla views

    @Test
    fun testTheVanillaViewsIgnoreTheActivePacks() = runBlocking {
        val loader = fixtureLoader()
        val ids = loader.vanillaVillagers().rows.map { it.id }.toSet()
        val loved = loader.vanillaItemGraph().lovedGiftItems("Abigail")
        assertTrue("wiki Abigail: Love includes Amethyst", loved.any { it.name == "Amethyst" })
        val tastes = loader.vanillaGiftTastes().rows
        loader.setActivePacks(listOf("test"))
        assertEquals(ids, loader.vanillaVillagers().rows.map { it.id }.toSet())
        assertEquals(loved, loader.vanillaItemGraph().lovedGiftItems("Abigail"))
        assertEquals(tastes, loader.vanillaGiftTastes().rows)
        assertEquals(vanillaLoader().villagers().rows.size, ids.size)
        // While the pack is active, the active views do differ (its override took Amethyst off Abigail's loves).
        assertFalse(loader.itemGraph().lovedGiftItems("Abigail").any { it.name == "Amethyst" })
    }

    // BACKLOG 8.3.8

    /** A remixed bundle never appears in "Needed for", with a pack active as without. */
    @Test
    fun theMergedItemGraphHasOnlyStandardBundles() = runBlocking {
        val loader = fixtureLoader()
        val bundles = loader.bundles().rows
        val remixedIds = bundles.filter { it.variant != GuideData.STANDARD_BUNDLE_VARIANT }.map { it.id }.toSet()
        assertTrue(remixedIds.isNotEmpty())
        val remixedItems = bundles.filter { it.id in remixedIds }.flatMap { it.items }.mapNotNull { it.itemId }.toSet()
        assertTrue(remixedItems.isNotEmpty())
        loader.setActivePacks(listOf("test"))
        val graph = loader.itemGraph()
        assertNotSame(loader.vanillaItemGraph(), graph)
        val bundleOwners = remixedItems.flatMap { graph.neededFor(it) }.filter { it.kind == ItemUse.Kind.BUNDLE }
        assertTrue(bundleOwners.toString(), bundleOwners.none { it.ownerId in remixedIds })
        assertEquals(
            remixedItems.associateWith { loader.vanillaItemGraph().neededFor(it) },
            remixedItems.associateWith { graph.neededFor(it) },
        )
    }

    @Test
    fun setActivePacksBumpsTheGenerationOnlyOnAChange() = runBlocking {
        val loader = fixtureLoader()
        assertEquals(0, loader.packGeneration.value)
        assertTrue(loader.setActivePacks(listOf("test", "test")))
        assertEquals(1, loader.packGeneration.value)
        assertFalse(loader.setActivePacks(listOf("test")))
        assertEquals(1, loader.packGeneration.value)
        assertTrue(loader.setActivePacks(emptyList()))
        assertEquals(2, loader.packGeneration.value)
    }

    /** iOS `envelope(_:as:in:label:)` logs a listed table with no file as `<label>: missing`; a table without `contentVersion` does not decode. */
    @Test
    fun aMissingOrIncompletePackTableIsLoggedAndNotMerged() = runBlocking {
        writePack("gone", villagers = listOf(villager("gone:Rowan", "Rowan")))
        File(temporary.root, "Packs/gone/Villagers.json").delete()
        writePack("noversion", villagers = listOf(villager("noversion:Wren", "Wren")))
        val table = File(temporary.root, "Packs/noversion/Villagers.json")
        table.writeText(table.readText().replace("\"contentVersion\":1,", ""))
        val loader = packLoader()
        assertTrue(loader.setActivePacks(listOf("gone", "noversion")))
        val names = loader.villagers().rows.map { it.name }
        assertFalse(names.contains("Rowan"))
        assertFalse(names.contains("Wren"))
        val errors = loader.packLoadErrors()
        assertTrue(errors.toString(), "Packs/gone/Villagers.json: missing" in errors)
        assertTrue(errors.toString(), errors.any { it.startsWith("Packs/noversion/Villagers.json: unreadable") })
    }

    /** Readers that ask together after a change share one build: the merge's messages are logged once. */
    @Test
    fun concurrentReadersShareOneMergePerGeneration() = runBlocking {
        writePack("dupe", villagers = listOf(villager("dupe:Abigail", "Abigail")))
        val loader = packLoader()
        loader.setActivePacks(listOf("dupe"))
        val views = (1..8).map {
            async(Dispatchers.IO) { loader.villagers() }
        }.awaitAll()
        assertTrue(views.all { it === views.first() })
        assertEquals(1, loader.packLoadErrors().count { "already a villager" in it })
    }

    // Helpers

    private suspend fun taste(loader: GuideData, villager: String, item: String): String? =
        loader.giftTastes().rows.firstOrNull { it.villagerId == villager && it.itemName == item }?.taste

    private suspend fun snapshot(loader: GuideData): String {
        val graph = loader.itemGraph()
        return buildString {
            appendLine(loader.villagers())
            appendLine(loader.giftTastes())
            for (item in graph.allItems) {
                appendLine(item)
                appendLine(graph.lovedBy(item.id))
                appendLine(graph.neededFor(item.id))
            }
        }
    }

    /** Vanilla tables from the committed assets; `Packs/` from the temporary folder, without the committed packs. */
    private fun packLoader() = GuideData(TempPacksSource(GuideDataTestFiles.assetsDir, temporary.root))

    private class TempPacksSource(private val vanilla: File, private val packsRoot: File) : GuideDataSource {
        private fun file(path: String) =
            if (path == ContentPacks.FOLDER || path.startsWith("${ContentPacks.FOLDER}/")) File(packsRoot, path) else File(vanilla, path)

        override fun open(path: String): InputStream = file(path).inputStream()
        override fun list(path: String): List<String> = file(path).list()?.toList().orEmpty()
    }

    private fun writePack(
        id: String,
        fixture: Boolean? = null,
        villagers: List<Map<String, Any?>> = emptyList(),
        giftTastes: List<Map<String, Any?>> = emptyList(),
        items: List<Map<String, Any?>> = emptyList(),
        overrides: List<Map<String, Any?>> = emptyList(),
    ) {
        val folder = File(temporary.root, "${ContentPacks.FOLDER}/$id").apply { mkdirs() }
        val tables = ArrayList<String>()
        for ((name, rows) in listOf("Villagers" to villagers, "GiftTastes" to giftTastes, "Items" to items, "Overrides" to overrides)) {
            if (rows.isEmpty()) continue
            tables += "$name.json"
            val envelope = mapOf("table" to name, "schemaVersion" to 1, "contentVersion" to 1, "gameVersion" to "1.6.15", "rows" to rows)
            File(folder, "$name.json").writeText(mapAdapter.toJson(envelope))
        }
        val manifest = mutableMapOf<String, Any?>(
            "id" to id, "name" to "Pack $id", "version" to "1.0.0", "attribution" to "Synthetic",
            "gameVersion" to "1.6.15", "schemaVersion" to 1, "tables" to tables.sorted(),
        )
        if (fixture != null) manifest["fixture"] = fixture
        File(folder, "manifest.json").writeText(mapAdapter.toJson(manifest))
    }

    private fun villager(id: String, name: String): Map<String, Any?> = mapOf(
        "id" to id, "name" to name, "birthday" to mapOf("season" to "fall", "day" to 3),
        "marriageable" to false, "giftable" to true, "events" to emptyList<Any>(),
    )

    private fun gift(villager: String, itemId: String, itemName: String, taste: String): Map<String, Any?> = mapOf(
        "id" to "$villager|$itemId", "villagerId" to villager, "itemId" to itemId, "itemName" to itemName, "taste" to taste,
    )

    private fun override(target: String, taste: String): Map<String, Any?> = mapOf(
        "id" to "GiftTastes|$target", "table" to "GiftTastes", "targetId" to target, "set" to mapOf("taste" to taste),
    )
}
