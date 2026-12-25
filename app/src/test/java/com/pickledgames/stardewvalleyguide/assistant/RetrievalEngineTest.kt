package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.guidedata.ItemUse
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import com.pickledgames.stardewvalleyguide.l10n.tr
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import kotlin.coroutines.CoroutineContext

/** iOS `RetrievalEngineTests` and `AssistantKnowledgeTests` at `034ccf35`, and the lost topics. */
class RetrievalEngineTest {

    @get:Rule
    val l10n = L10nReset()

    private val guideData = GuideDataTestFiles.guideData()
    private val bundle = KnowledgeBundle(KnowledgeTestFiles.source())
    private val engine = RetrievalEngine(bundle, guideData)
    private val search = runBlocking { bundle.search() }

    private fun ask(question: String, on: AssistantEngine = engine) = runBlocking { on.respond(question) }

    /** An engine over passages of this test's own: each is `(id, body, entity slugs)`; every route is a villager's. */
    private fun engineOver(vararg chunks: Triple<String, String, List<String>>, routed: List<String> = emptyList()): RetrievalEngine {
        fun text(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
        val chunkJson = chunks.joinToString(",") { (id, body, slugs) ->
            """{"id":${text(id)},"corpus":"c","data_type":"d","title":"T $id","heading_path":[],"body":${text(body)},
            "source_path":"p/$id","source_url":"u","entity_slugs":[${slugs.joinToString(",", transform = ::text)}]}"""
        }
        val routeJson = routed.joinToString(",") {
            """{"slug":"$it","display_name":"N $it","kind":"k","destination":{"outer_tab":"villager","inner_tab":0,"nav_args":{}}}"""
        }
        val source = KnowledgeSource { name ->
            val json = if (name == KnowledgeBundle.CHUNKS) {
                """{"schema_version":1,"chunks":[$chunkJson]}"""
            } else {
                """{"schema_version":1,"entities":[$routeJson]}"""
            }
            json.byteInputStream()
        }
        return RetrievalEngine(KnowledgeBundle(source), guideData)
    }

    @Test
    fun testRetrievalAnswersGoldOreFloors() {
        val reply = ask("what is the best cave level to find gold at")
        assertTrue(reply.answer, reply.answer.startsWith(GuideKnowledgeFacts.structuredAnswer("gold mine")!! + "\n\n• "))
        assertTrue("101-109" in reply.answer)
        assertTrue("81-89" in reply.answer)
    }

    @Test
    fun testRetrievalAnswersAbigailGifts() {
        val reply = ask("What does Abigail love?")
        val loved = runBlocking { guideData.itemGraph() }.lovedGiftItems("Abigail").joinToString(", ") { it.name }
        assertTrue(reply.answer, reply.answer.startsWith("Abigail loves: $loved.\n\n"))
        assertTrue("Pumpkin" in loved)
        assertFalse(reply.citations.isEmpty())
    }

    @Test
    fun theNoResultTextIsIosSentence() {
        val reply = ask("zzzqqq xyzzy")
        assertEquals(NO_RESULT, reply.answer)
        assertEquals(emptyList<AssistantCitation>(), reply.citations)
        assertEquals(emptyList<AssistantLink>(), reply.links)
    }

    @Test
    fun aFactWithNoPassageStandsAlone() {
        val reply = ask("copper in the mine", engineOver())
        assertEquals(GuideKnowledgeFacts.structuredAnswer("copper in the mine"), reply.answer)
    }

    @Test
    fun aCitationsHeadingIsShownCleaned() {
        // The fixture's title is "T <id>".
        val reply = ask("zebra", engineOver(Triple("[[File:Egg.png]] ''Gifts''", "zebra", emptyList())))
        assertEquals(listOf("T Gifts"), reply.citations.map { it.title })
        assertEquals("• T Gifts: zebra", reply.answer)
    }

    @Test
    fun theBodyIsTheFirstThreeHitsCutAt420Characters() {
        // "e" + a combining accent is one Swift character: a cut by UTF-16 units would fall inside one.
        val long = "zebra\nline " + "e\u0301".repeat(500)
        val reply = ask("zebra", engineOver(Triple("a", long, emptyList()), Triple("b", "zebra", emptyList()),
            Triple("c", "zebra", emptyList()), Triple("d", "zebra", emptyList())))
        // 420 characters, the last of them the ellipsis (ASV-705).
        val snippet = "zebra line " + "e\u0301".repeat(419 - "zebra line ".length) + "…"
        assertEquals("• T a: $snippet\n\n• T b: zebra\n\n• T c: zebra", reply.answer)
    }

    @Test
    fun sixHitsAreCitedAndTheFirstFiveRoutedEntitiesLinked() {
        val reply = ask("zebra", engineOver(
            Triple("a", "zebra", listOf("one", "none", "two")),
            Triple("b", "zebra", listOf("two", "three")),
            Triple("c", "zebra", listOf("four", "five", "six")),
            Triple("d", "zebra", emptyList()), Triple("e", "zebra", emptyList()),
            Triple("f", "zebra", emptyList()), Triple("g", "zebra", emptyList()),
            routed = listOf("one", "two", "three", "four", "five", "six"),
        ))
        assertEquals(listOf("a", "b", "c", "d", "e", "f"), reply.citations.map { it.id })
        assertEquals(AssistantCitation("a", "T a", "p/a"), reply.citations.first())
        assertEquals(listOf("one", "two", "three", "four", "five"), reply.links.map { it.id })
        assertEquals("N one", reply.links.first().label)
        assertEquals("villager", reply.links.first().destination.outerTab)
    }

    @Test
    fun theGiftAnswerNeedsAGiftWordAndTakesTheFirstNameInOrder() {
        val loves = "loves: "
        assertFalse(loves in ask("Where is Abigail?").answer)
        for (word in listOf("love", "gift", "favorite")) assertTrue(word, "Abigail $loves" in ask("abigail $word").answer)
        assertTrue(ask("Do Sebastian and Abigail love the same?").answer.startsWith("Abigail $loves"))
        // The mining fact comes before the gift answer.
        assertTrue(ask("Does Abigail love gold from the mine?").answer.startsWith("Gold ore in the Mines"))
    }

    @Test
    fun theSearchAndTheAnswerRunOnTheDispatcher() {
        var dispatched = 0
        val recording = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                dispatched++
                Dispatchers.Default.dispatch(context, block)
            }
        }
        ask("zebra", RetrievalEngine(bundle, guideData, recording))
        assertTrue(dispatched > 0)
    }

    @Test
    fun theFixedTextFollowsTheLanguageAndTheMatchingStaysEnglish() {
        assertEquals("Guide Search", engine.displayName)
        L10nTestAssets.use("de")
        assertEquals(tr("Guide Search"), engine.displayName)
        assertNotEquals(NO_RESULT, ask("zzzqqq").answer)
        assertTrue(ask("zzzqqq").answer.startsWith("Dazu habe ich"))
        assertTrue(ask("What does Abigail love?").answer.startsWith("Abigail liebt: "))
    }

    // Lost topics: each entry refused, and a near miss that is not.

    private fun assertRefused(vararg questions: String) {
        for (question in questions) {
            val reply = ask(question)
            assertEquals(question, NO_RESULT, reply.answer)
            assertEquals(question, emptyList<AssistantCitation>(), reply.citations)
            assertEquals(question, emptyList<AssistantLink>(), reply.links)
        }
    }

    /** [questions] are answered from the search's own hits, as without the rule. */
    private fun assertUnaffected(vararg questions: String) {
        for (question in questions) {
            val reply = ask(question)
            val hits = search.search(question, limit = 6)
            assertFalse(question, hits.isEmpty())
            assertEquals(question, hits.map { it.chunk.id }, reply.citations.map { it.id })
            val first = hits.first().chunk
            val snippet = PassageText.clean(first.body).take(40)
            assertTrue(question, "• ${first.displayHeading}:" in reply.answer && snippet in reply.answer)
        }
    }

    @Test
    fun moneyMakingIsRefused() {
        assertRefused("How do I make money early?", "Ways to earn money", "EARLY money tips")
        assertUnaffected("Which bundle pays money?", "How do I make cheese?", "What can I earn early?")
    }

    @Test
    fun theHouseUpgradeCostIsRefused() {
        assertRefused(
            "How much does a house upgrade cost?", "House upgrade cost", "price of the house upgrade",
            "upgrade the house: how much wood",
        )
        assertUnaffected(
            "How do I upgrade a pickaxe?", "How much does a pickaxe upgrade cost?", "What does the house cost to paint?",
            "Which house upgrade has a nursery?",
        )
    }

    @Test
    fun theFlowerDanceDateIsRefused() {
        assertRefused("When is the Flower Dance?", "Flower Dance date", "What day is the flower dance")
        assertUnaffected(
            "What does the shop sell at the Flower Dance?", "When is the dance?", "What day do flower crops grow?",
        )
    }

    @Test
    fun theCollectibleStardropsAreRefused() {
        assertRefused(
            "Where are all the stardrops?", "stardrops", "Where is a stardrop?", "Show me all stardrop locations",
            "How do I get a stardrop?",
        )
        assertUnaffected(
            "When does the Stardrop Saloon open?", "Where is the Stardrop Saloon?", "Does the saloon sell stardrops?",
            "What is a stardrop?", "Where do I get Stardrop Tea?", "How can I get a stardrop tea?",
        )
    }

    @Test
    fun theFectorChallengeIsRefused() {
        assertRefused("How do I get the Fector's Challenge achievement?", "Who is Fector", "fector\u2019s challenge")
        assertUnaffected("How do I get the Master Angler achievement?")
    }

    // Where the search does answer, and plain wordings of the lost topics.

    @Test
    fun aBookAnItemsMoneyAndSomethingAfterAHouseUpgradeAreNotRefused() {
        assertUnaffected(
            "How much does the Double Bed cost after the first house upgrade?",
            "What is the price of the Plasma TV after a house upgrade?",
            "How much money can I make from Ancient Fruit?",
            "Where do I get the book The Secret of the Stardrop?",
        )
    }

    @Test
    fun theLostQuestionsStayRefused() {
        assertRefused(
            "How do I make money early?", "How much does a house upgrade cost?", "When is the Flower Dance?",
            "Where are all the stardrops?", "How do I get the Fector's Challenge achievement?",
        )
    }

    @Test
    fun plainWordingsOfTheLostTopicsAreRefused() {
        assertRefused(
            "farmhouse upgrade cost", "how much are house upgrades", "what makes the most money", "money making tips",
            "fectors challenge",
        )
    }

    @Test
    fun moneyThatSomethingEarns_isRefused() = assertRefused("what earns the most money")

    @Test
    fun earningMoney_isRefused() = assertRefused("money earning tips")

    @Test
    fun aStructuredAnswerIsNotRefused() {
        assertTrue(ask("When is the flower dance, and what gift does Abigail love?").answer.startsWith("Abigail loves: "))
    }

    /** No entry for it: the Today intent answers it before the engine. */
    @Test
    fun theFirstDayOfSpringIsAnsweredByTheTodayIntent() {
        val aware = TodayAwareAssistantEngine(engine) { null }
        val question = "What should I do on the first day of spring?"
        assertEquals(TodayAnswer.noFarmAnswer, ask(question, aware).answer)
    }

    @Test
    fun otherSubjectsAreAsWithoutTheRule() {
        val questions = arrayOf(
            "How do I get the Master Angler achievement?", "How do I beat Journey of the Prairie King?",
            "What does Abigail love?", "How do I catch Legend?", "When do melon crops grow?",
            "Where is copper ore in the mine?", "What goes in the River Fish bundle?",
        )
        for (question in questions) {
            val reply = ask(question)
            assertEquals(question, search.search(question, limit = 6).map { it.chunk.id }, reply.citations.map { it.id })
            assertFalse(question, NO_RESULT == reply.answer)
        }
    }

    // iOS `AssistantKnowledgeTests` (`testGroundingTextCarriesTheContext` is not ported: there is no model).

    private val graph = runBlocking { guideData.itemGraph() }

    @Test
    fun testTheItemDestinationIsSVG410sShape() {
        val destination = AssistantDestinations.item("(O)143")
        assertEquals(AppDestination("item", 0, mapOf("Item" to "(O)143")), destination)
        assertEquals("(O)143", AssistantDestinations.itemId(destination))
        assertNull(AssistantDestinations.itemId(AppDestination("item", 0, emptyMap())))
        assertNull(AssistantDestinations.itemId(AppDestination("item", 0, mapOf("Item" to ""))))
        assertNull(AssistantDestinations.itemId(AppDestination("checklist", 0, mapOf("Item" to "(O)143"))))
        assertNull(AssistantDestinations.itemId(AppDestination("item", 1, mapOf("Item" to "(O)143"))))
        assertNull(AssistantDestinations.itemId(AssistantDestinations.villager("Kent")))
        assertEquals(AppDestination("villager", 0, mapOf("Villager" to "Kent")), AssistantDestinations.villager("Kent"))
    }

    @Test
    fun testLovedGiftsComeFromTheItemGraphWithStableIDs() {
        val kent = AssistantFacts.lovedGiftItems(graph, "Kent")
        assertFalse(kent.isEmpty())
        for (item in kent) {
            assertEquals(item.name, graph.item(item.id)?.name)
            assertTrue(graph.lovedBy(item.id).any { it.villagerId == "Kent" })
        }
        assertEquals(kent.map { it.name }.sorted(), kent.map { it.name })
        assertEquals(kent, AssistantFacts.lovedGiftItems(graph, "kent"))
    }

    @Test
    fun testObtainableInFollowsTheSeason() {
        assertEquals("Eel", graph.item(EEL)?.name)
        assertTrue(AssistantFacts.isObtainable(graph, EEL, Season.SPRING))
        assertFalse(AssistantFacts.isObtainable(graph, EEL, Season.SUMMER))
        val spring = AssistantFacts.obtainableIn(graph, Season.SPRING).map { it.id }
        val summer = AssistantFacts.obtainableIn(graph, Season.SUMMER).map { it.id }
        assertTrue(EEL in spring)
        assertFalse(EEL in summer)
    }

    @Test
    fun testNeededForKeepsBundlesAndRecipes() {
        val uses = AssistantFacts.neededFor(graph, "(O)143")
        assertTrue(uses.any { it.kind == ItemUse.Kind.BUNDLE && it.ownerName == "River Fish Bundle" })
        assertTrue(uses.all { it.kind == ItemUse.Kind.BUNDLE || it.kind == ItemUse.Kind.RECIPE })
        val museum = graph.allItems.first { item -> graph.neededFor(item.id).any { it.kind == ItemUse.Kind.MUSEUM } }
        assertTrue(AssistantFacts.neededFor(graph, museum.id).none { it.kind == ItemUse.Kind.MUSEUM })
    }

    private companion object {
        const val EEL = "(O)148"
        const val NO_RESULT = "I couldn't find anything in the bundled guides for that. Try asking about villagers, " +
            "crops, fish, bundles, or a game system like the mines or community center."
    }
}
