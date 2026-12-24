package com.pickledgames.stardewvalleyguide.assistant

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeSearchTest {

    private val service = runBlocking { KnowledgeBundle(KnowledgeTestFiles.source()).search() }

    private fun chunk(id: String, body: String, dataType: String = "d", headingPath: List<String> = emptyList()) =
        KnowledgeChunk(id, "c", dataType, "t", headingPath, body, "p", "u", emptyList())

    // The five tests of iOS `KnowledgeSearchServiceTests.swift`.

    @Test
    fun testSearchAbigailGifts() {
        val top = service.search("What does Abigail love?", limit = 5).first().chunk
        assertTrue("abigail" in top.entitySlugs || top.body.contains("Abigail", ignoreCase = true))
    }

    @Test
    fun testSearchLegendaryFish() {
        val results = service.search("How do I catch Legend?", limit = 5)
        assertTrue(results.joinToString(" ") { it.chunk.body }.contains("Legend", ignoreCase = true))
    }

    @Test
    fun testSearchGoldOreMineFloors() {
        val top = service.search("what is the best cave level to find gold at", limit = 5).first().chunk
        assertTrue(
            "Expected mines floor table, got: ${top.id}",
            top.body.contains("Gold Ore", ignoreCase = true) && ("81-89" in top.body || "101-109" in top.body),
        )
    }

    @Test
    fun testMiningStructuredFact() {
        val answer = GuideKnowledgeFacts.miningOreAnswer("what is the best cave level to find gold at")
        assertNotNull(answer)
        assertTrue("101-109" in answer!!)
        assertTrue("81-89" in answer)
    }

    @Test
    fun testResolvesVillagerRoute() {
        val route = service.route("abigail")!!
        assertEquals("Abigail", route.displayName)
        assertEquals("villager", route.destination.outerTab)
        assertEquals("Abigail", route.destination.navArgs["Villager"])
    }

    /** The ids come from the iOS Swift itself, run on the same bundled JSON (ASV-680 close-out). */
    @Test
    fun theTopSixIdsAreIosIds() {
        for ((query, ids) in GOLDEN) assertEquals(query, ids, service.search(query, limit = 6).map { it.chunk.id })
    }

    /** The same run's scores, so a change of weights that happens to keep an order is still seen. */
    @Test
    fun scoresAreIosScores() {
        for ((query, scores) in SCORES) {
            val found = service.search(query, limit = 3).map { it.score }
            for (i in scores.indices) assertEquals(query, scores[i], found[i], 5e-5)
        }
    }

    @Test
    fun theDefaultLimitIsEightAndStopWordsAloneFindNothing() {
        assertEquals(8, service.search("legendary fish").size)
        assertEquals(3, service.search("legendary fish", limit = 3).size)
        for (query in listOf("", "?!", "x", "the a an of", "what is it")) {
            assertEquals(query, emptyList<KnowledgeSearchResult>(), service.search(query))
        }
    }

    @Test
    fun tiesGoByIdAndEqualIdsKeepTheFilesOrder() {
        val search = KnowledgeSearch(
            listOf(chunk("b", "zebra first"), chunk("a", "zebra"), chunk("b", "zebra second"), chunk("c", "zebra zebra")),
            emptyList(),
        )
        assertEquals(listOf("zebra zebra", "zebra", "zebra first", "zebra second"), search.search("zebra").map { it.chunk.body })
    }

    @Test
    fun aQuestionAboutGiftsPutsVillagersAndLovedGiftsFirst() {
        val search = KnowledgeSearch(
            listOf(
                chunk("a", "zebra"), chunk("b", "zebra", dataType = "villager"), chunk("c", "zebra loved gift"),
            ),
            emptyList(),
        )
        for (word in listOf("love", "gift", "favorite")) {
            val scores = search.search("$word zebra").associate { it.chunk.id to it.score }
            val plain = scores.getValue("a")
            assertEquals(word, 4.0, scores.getValue("b") - plain, 1e-9)
            // `c` also holds the word itself for "love" and "gift", which adds to its term score.
            assertTrue(word, scores.getValue("c") - plain >= 4.0 - 1e-9)
        }
        assertEquals(listOf("a", "b", "c"), search.search("zebra").map { it.chunk.id })
    }

    /** iOS's list (`KnowledgeSearchService.swift`): none of these is ever a search term. */
    @Test
    fun noStopWordIsSearchedFor() {
        val words = (
            "what which where when who how why is are was were be been being the a an to at in on of for from with " +
                "best good find get can do does did should i me my you your it this that there"
            ).split(" ")
        val search = KnowledgeSearch(listOf(chunk("a", words.joinToString(" ") + " zebra")), emptyList())
        assertEquals(1, search.search("zebra").size)
        for (word in words) assertEquals(word, emptyList<KnowledgeSearchResult>(), search.search(word))
    }

    @Test
    fun matchesAreCountedUpToFour() {
        val search = KnowledgeSearch(listOf(chunk("a", "yak ".repeat(4)), chunk("b", "yak ".repeat(9))), emptyList())
        val results = search.search("yak")
        assertEquals(listOf("a", "b"), results.map { it.chunk.id })
        assertEquals(results[0].score, results[1].score, 0.0)
        // n is the largest document frequency (2), df 2: 4 × (1 + 0.3) × (ln(3 / 3) + 1).
        assertEquals(5.2, results[0].score, 1e-12)
    }

    /** The expected rows are what the Swift code prints for these chunks: letters outside ASCII, numbers and marks. */
    @Test
    fun wordsAreSplitAndLowerCasedAsSwiftDoes() {
        val search = KnowledgeSearch(
            listOf(
                chunk("g", "ΟΔΟΣ οδοσ"), chunk("i", "i\u0307ron"), chunk("e", "caf\u00e9"), chunk("n", "a ²ab ½5 x"),
                chunk("z", "b\u0301c zz"), chunk("j", "おか"),
            ),
            emptyList(),
        )
        fun found(query: String) = search.search(query).map { it.chunk.id to Math.round(it.score * 10) / 10.0 }
        val nothing = emptyList<Pair<String, Double>>()

        assertEquals("no final sigma", listOf("g" to 2.8), found("ΟΔΟΣ"))
        assertEquals("İ lower-cases to two code points, one character", listOf("i" to 1.4), found("İRON"))
        assertEquals("canonically equal", listOf("e" to 1.4), found("CAFE\u0301"))
        assertEquals(nothing, found("cafe"))
        assertEquals("superscripts are numbers", listOf("n" to 1.3), found("²ab"))
        assertEquals("fractions are numbers", listOf("n" to 1.2), found("½5"))
        assertEquals("one character", nothing, found("x"))
        assertEquals("a letter and its mark are one character", nothing, found("b\u0301"))
        assertEquals(listOf("z" to 1.2), found("b\u0301c"))
        assertEquals("kana", listOf("j" to 1.2), found("おか"))
        assertEquals(nothing, found("お"))
    }

    @Test
    fun theFourMiningAnswersInIosOrder() {
        fun answer(question: String) = GuideKnowledgeFacts.structuredAnswer(question)
        val gold = "Gold ore in the Mines first appears on floors 81-89 (you reach the lava section after floor 80). " +
            "The best floors to farm gold ore are 101-109, where it spawns in abundance. " +
            "Use the elevator every 5 floors to reach depth quickly. " +
            "For iridium, Skull Cavern (unlocked with the Skull Key from floor 120) is the main endgame source, " +
            "though gold ore can still appear there."
        val copper = "Copper ore is most common in the Mines on floors 1-39. Floors 31-39 have copper ore and geodes in abundance."
        val iron = "Iron ore appears in the Mines from floor 41 onward. Good iron farming floors include 41-49 and 71-79."
        val iridium = "Iridium ore is primarily found in the Skull Cavern in the Desert (unlock with the Skull Key from " +
            "Mines floor 120). Iridium node chance increases steadily as you descend, especially from floor 10 to 100."

        assertEquals(gold, answer("Gold, copper, iron and iridium in the MINE?"))
        assertEquals(copper, answer("copper iron iridium cave"))
        assertEquals(iron, answer("iron and iridium level"))
        assertEquals(iridium, answer("IRIDIUM CAVERN"))
        assertNull("no mining word", answer("gold"))
        assertNull("no ore word", answer("mine"))
        assertNull("no metal", answer("ore mine"))
        // Swift's `contains` matches whole characters only.
        assertNull(answer("gold in the cave\u0301"))
        assertNull(answer("gold cave\u0332"))
        assertNull(answer("iron mine\u200d"))
    }

    // The rows below are what the iOS Swift prints for these chunks and this question (ASV-681).

    @Test
    fun aMineQuestionWithNoOreWordIsNotAboutOre() {
        val search = KnowledgeSearch(
            listOf(chunk("m", "the mine is deep"), chunk("g", "gold ore 101-109", dataType = "walkthrough")),
            emptyList(),
        )
        assertEquals(listOf("m" to 2.8), search.search("how deep is the mine").map { it.chunk.id to it.score })
        val found = service.search("how deep is the mine", limit = 6)
        assertEquals(
            listOf(
                "stardewvalleywiki_com/guides/the_mines#the_mines_overview",
                "stardewvalleywiki_com/guides/skull_cavern#skull_cavern_overview",
                "stardewvalleywiki_com/minerals#minerals_foraged_minerals",
                "stardewvalleywiki_com/fish#fish_fish_types_fishing_pole_fish",
                "stardewvalleywiki_com/lost_books#lost_books",
                "stardewvalleywiki_com/guides/mining_ore_floors#mining_ore_floors_the_mines",
            ),
            found.map { it.chunk.id },
        )
        assertEquals(92.2081, found.first().score, 5e-5)
    }

    @Test
    fun theLengthBoostStopsAtTenCharacters() {
        for (term in listOf("abcdefghij", "abcdefghijklmnop")) {
            val search = KnowledgeSearch(listOf(chunk("a", term)), emptyList())
            assertEquals(term, 2.0, search.search(term).single().score, 1e-12)
        }
    }

    @Test
    fun theDataTypeIsSearched() {
        val search = KnowledgeSearch(
            listOf(chunk("a", "nothing", dataType = "quokka"), chunk("b", "nothing")), emptyList(),
        )
        val found = search.search("quokka").single()
        assertEquals("a", found.chunk.id)
        assertEquals(2.2487441729730633, found.score, 1e-12)
    }

    private companion object {
        val GOLDEN = listOf(
            "What does Abigail love?" to listOf(
                "stardewvalleywiki_com/fish#fish_fish_types_fishing_pole_fish",
                "stardewvalleywiki_com/minerals#minerals_foraged_minerals",
                "stardewvalleywiki_com/artifacts#artifacts_acquisition",
                "stardewvalleywiki_com/villagers/abigail#abigail_heart_events",
                "stardewvalleywiki_com/villagers/abigail#abigail_overview",
                "stardewvalleywiki_com/villagers/abigail#abigail_schedule_summary",
            ),
            "How do I catch Legend?" to listOf(
                "stardewvalleywiki_com/fish#fish_fish_types_legendary_fish",
                "stardewvalleywiki_com/fish#fish_fish_types_legendary_fish_ii",
                "stardewvalleywiki_com/fish#fish_fishing_mini_game",
                "stardewvalleywiki_com/lost_books#lost_books",
                "stardewvalleywiki_com/fish#fish_fishing_mini_game_tutorial_catch",
                "stardewvalleywiki_com/guides/fishing#fishing_overview_controls",
            ),
            "what is the best cave level to find gold at" to listOf(
                "stardewvalleywiki_com/guides/mining_ore_floors#mining_ore_floors_the_mines",
                "stardewvalleywiki_com/guides/the_mines#the_mines_overview",
                "stardewvalleywiki_com/guides/skull_cavern#skull_cavern_overview",
                "stardewvalleywiki_com/lost_books#lost_books",
                "stardewvalleywiki_com/minerals#minerals_foraged_minerals",
                "stardewvalleywiki_com/artifacts#artifacts_acquisition",
            ),
            "Where is copper ore in the mine?" to listOf(
                "stardewvalleywiki_com/guides/mining_ore_floors#mining_ore_floors_the_mines",
                "stardewvalleywiki_com/guides/the_mines#the_mines_overview",
                "stardewvalleywiki_com/guides/skull_cavern#skull_cavern_overview",
                "stardewvalleywiki_com/fish#fish_fish_types_fishing_pole_fish",
                "stardewvalleywiki_com/minerals#minerals_foraged_minerals",
                "stardewvalleywiki_com/artifacts#artifacts_acquisition",
            ),
            "When is the Flower Dance festival?" to listOf(
                "stardewvalleywiki_com/community_center_bundles#bundles_traveling_cart_availability",
                "stardewvalleywiki_com/crops#crops",
                "stardewvalleywiki_com/guides/ginger_island#ginger_island_island_south",
                "stardewvalleywiki_com/villagers/sam#sam_heart_events",
                "stardewvalleywiki_com/guides/jojamart#jojamart_community_development_projects",
                "stardewvalleywiki_com/guides/fishing#fishing_overview_controls",
            ),
        )
        val SCORES = listOf(
            "What does Abigail love?" to listOf(41.2214, 41.2214, 33.7474),
            "How do I catch Legend?" to listOf(93.1579, 93.1579, 81.3763),
            "what is the best cave level to find gold at" to listOf(174.7173, 145.9542, 127.0067),
            "Where is copper ore in the mine?" to listOf(179.2049, 102.9711, 92.9584),
            "When is the Flower Dance festival?" to listOf(29.8045, 27.5775, 25.5348),
            "how to unlock ginger island" to listOf(50.9182, 41.5592, 40.4889),
        )
    }
}
