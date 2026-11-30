package com.pickledgames.stardewvalleyguide.search

import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shipped content, as the app gives it to the engine. Port of iOS `RealContentSearchTests`
 * (`Packages/SearchFeature/Tests/SearchFeatureTests/SearchEngineTests.swift:13-95` at `034ccf35`), test by test.
 */
class RealContentSearchTest {

    private fun first(query: String): SearchEntity? = engine.search(query).entities.firstOrNull()

    @Test
    fun aOneLetterTypoFindsPufferfishFirst() {
        assertEquals("Pufferfish", first("pufferfsh")?.title)
    }

    @Test
    fun anApostropheNeedNotBeTyped() {
        assertEquals("Farmer's Lunch", first("farmers lunch")?.title)
    }

    @Test
    fun ccFindsTheCommunityCenterBundlesThroughTheSynonym() {
        val results = engine.search("cc")
        assertEquals(listOf(SearchKind.BUNDLE), results.groups.map { it.kind })
        assertEquals(31, results.entities.size)
    }

    @Test
    fun aPrefixFindsAbigailFirst() {
        assertEquals("Abigail", first("abig")?.title)
        assertEquals(SearchKind.VILLAGER, first("abig")?.kind)
    }

    /** Typed as two words, a joined name is still found: the table holds the split twin. */
    @Test
    fun aJoinedNameTypedAsTwoWordsIsFound() {
        for ((query, title) in listOf(
            "puffer fish" to "Pufferfish", "star fruit" to "Starfruit", "cat fish" to "Catfish",
            "sea weed" to "Seaweed", "blue berry" to "Blueberry", "straw berry" to "Strawberry",
        )) {
            assertEquals(query, title, first(query)?.title)
        }
    }

    @Test
    fun nothingMatchedIsAnEmptyResult() {
        assertTrue(engine.search("zzzzqqqq").isEmpty)
        assertNull(first("zzzzqqqq"))
    }

    @Test
    fun pufferFindsPufferfishBeforeOtherPufferNames() {
        assertEquals("Pufferfish", first("puffer")?.title)
    }

    @Test
    fun ancientFindsAncientFruitFirst() {
        assertEquals("Ancient Fruit", first("ancient")?.title)
    }

    @Test
    fun jojamartFindsJojaNames() {
        val titles = engine.search("jojamart").entities.map { it.title }
        assertTrue(titles.toString(), "Joja Cola" in titles)
    }

    @Test
    fun aRecipeIsOneRowNotTwo() {
        val rows = engine.search("fried egg").entities.filter { it.title == "Fried Egg" }
        assertEquals(listOf(SearchKind.RECIPE), rows.map { it.kind })
    }

    @Test
    fun aMuseumItemIsOneRowNotTwo() {
        val rows = engine.search("amphibian fossil").entities.filter { it.title == "Amphibian Fossil" }
        assertEquals(listOf(SearchKind.MUSEUM), rows.map { it.kind })
    }

    @Test
    fun aLostBookIsFoundThoughItHasNoItem() {
        assertEquals("The Secret of the Stardrop", first("secret of the stardrop")?.title)
    }

    @Test
    fun aBundleIsFoundByItsRoom() {
        assertTrue(engine.search("vault").entities.any { it.title == "10,000 Bundle" })
    }

    /** A synonym nothing answers would be a dead row in the table. */
    @Test
    fun everySynonymFindsSomething() {
        assertTrue(synonyms.isNotEmpty())
        for (synonym in synonyms) {
            for (expansion in synonym.expansions) {
                assertFalse("${synonym.term} -> $expansion", engine.search(expansion).isEmpty)
            }
            assertFalse(synonym.term, engine.search(synonym.term).isEmpty)
        }
    }

    // Android-only checks of the entity shapes iOS's GDSearch.swift:61-105 builds.

    @Test
    fun entitiesHaveTheIosIdsSubtitlesAndKeywords() {
        val byId = entities.associateBy { it.id }
        assertEquals(entities.size, byId.size)

        val abigail = byId.getValue("villager:Abigail")
        assertEquals("Birthday Fall 13", abigail.subtitle)
        assertEquals(emptyList<String>(), abigail.keywords)
        assertNull(abigail.itemId)

        val bundles = entities.filter { it.kind == SearchKind.BUNDLE }
        assertEquals(31, bundles.size)
        val vault = bundles.first { it.title == "10,000 Bundle" }
        assertEquals("Vault", vault.subtitle)
        assertEquals(listOf("Vault", "Community Center"), vault.keywords)

        val friedEgg = entities.first { it.kind == SearchKind.RECIPE && it.title == "Fried Egg" }
        assertEquals("Recipe", friedEgg.subtitle)
        assertEquals("recipe:${friedEgg.itemId}", friedEgg.id)

        val museumKinds = entities.filter { it.kind == SearchKind.MUSEUM }.map { it.subtitle }.toSet()
        assertEquals(setOf("Mineral", "Artifact", "Lost Book"), museumKinds)
        val book = entities.first { it.title == "The Secret of the Stardrop" }
        assertEquals(listOf("Lost Book", "Museum"), book.keywords)
    }

    private companion object {
        val content = CoreSearchEntities(GuideDataTestFiles.guideData())
        val entities: List<SearchEntity> = runBlocking { content.searchEntities() }
        val synonyms: List<Synonym> = runBlocking { content.synonyms() }
        val engine = SearchEngine(entities, synonyms)
    }
}
