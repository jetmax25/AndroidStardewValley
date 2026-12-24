package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.l10n.L10nReset
import com.pickledgames.stardewvalleyguide.l10n.L10nTestAssets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** iOS `TodayAnswerTests` at `034ccf35`. */
class TodayAnswerTest {

    @get:Rule
    val l10n = L10nReset()

    private val hazelnuts = AssistantTodayContext.Item("(O)607", "Roasted Hazelnuts")
    private val catfish = AssistantTodayContext.Item("(O)143", "Catfish")
    private val daffodil = AssistantTodayContext.Item("(O)18", "Daffodil")
    private val melon = AssistantTodayContext.Item("(O)254", "Melon")
    private val tuna = AssistantTodayContext.Item("(O)130", "Tuna")

    private fun context(
        season: Season = Season.SPRING,
        birthdays: List<AssistantTodayContext.Birthday> = emptyList(),
        notGifted: List<String> = emptyList(),
        todos: List<AssistantTodayContext.Todo> = emptyList(),
        bundleItems: List<AssistantTodayContext.BundleItem> = emptyList(),
    ) = AssistantTodayContext("Test Farm", 4, season, 2, birthdays, notGifted, todos, bundleItems)

    private fun todo(title: String, overdue: Boolean = false, today: Boolean = false, item: AssistantTodayContext.Item? = null) =
        AssistantTodayContext.Todo(title, overdue, today, item)

    private fun bundleItem(item: AssistantTodayContext.Item, name: String = "A Bundle", fish: Boolean = false) =
        AssistantTodayContext.BundleItem(item, name, fish)

    private fun springContext() = context(
        birthdays = listOf(AssistantTodayContext.Birthday("Kent", listOf(hazelnuts))),
        notGifted = listOf("Abigail", "Kent"),
        todos = listOf(todo("Ship parsnips", overdue = true)),
        bundleItems = listOf(
            bundleItem(catfish, "River Fish Bundle", fish = true), bundleItem(daffodil, "Spring Foraging Bundle"),
        ),
    )

    private fun summerContext() = context(
        season = Season.SUMMER,
        todos = listOf(todo("Ship parsnips", overdue = true)),
        bundleItems = listOf(bundleItem(melon, "Summer Crops Bundle"), bundleItem(tuna, "Ocean Fish Bundle", fish = true)),
    )

    private class Spy : AssistantEngine {
        val questions = mutableListOf<String>()
        override val displayName = "Spy"

        override suspend fun respond(question: String): AssistantReplyPayload {
            questions += question
            return AssistantReplyPayload("spy answer")
        }
    }

    private fun retrieval() = RetrievalEngine(KnowledgeBundle(KnowledgeTestFiles.source()), GuideDataTestFiles.guideData())

    private fun ask(context: AssistantTodayContext?, question: String = "What should I do today?", base: AssistantEngine = Spy()) =
        runBlocking { TodayAwareAssistantEngine(base) { context }.respond(question) }

    @Test
    fun testTheTodayAnswerNamesTheBirthdayGiftToDoAndBothBundleItems() {
        val reply = ask(springContext(), base = retrieval())
        assertEquals(
            "Test Farm: Spring 4, Year 2\n\n" +
                "Birthdays\n• Kent's birthday: loves Roasted Hazelnuts.\n\n" +
                "Gifts\n• Not gifted this week: Abigail, Kent.\n\n" +
                "To-dos\n• Ship parsnips (overdue)\n\n" +
                "Bundle items this season\n• Catfish (River Fish Bundle)\n• Daffodil (Spring Foraging Bundle)",
            reply.answer,
        )
        assertEquals(emptyList<AssistantCitation>(), reply.citations)
    }

    @Test
    fun testNoFarmContextAsksToCreateOrImportAFarm() {
        val reply = ask(null)
        assertEquals(TodayAnswer.noFarmAnswer, reply.answer)
        assertTrue("Create a farm" in reply.answer)
        assertTrue("import one" in reply.answer)
        assertTrue(reply.links.isEmpty())
    }

    @Test
    fun testSummerContextListsDifferentBundleItemsThanSpring() {
        val spring = ask(springContext()).answer
        val summer = ask(summerContext()).answer
        fun bundleLines(answer: String) = answer.split("\n\n").first { it.startsWith("Bundle items this season") }
        assertNotEquals(bundleLines(spring), bundleLines(summer))
        assertTrue("Melon" in summer && "Daffodil" !in summer)
        assertTrue("Daffodil" in spring && "Melon" !in spring)
    }

    @Test
    fun testLinksCarryStableItemIDs() {
        val links = ask(springContext()).links
        assertEquals(AssistantDestinations.villager("Kent"), links.first().destination)
        assertEquals("villager:Kent", links.first().id)
        assertTrue(links.any { it.destination == AssistantDestinations.item(hazelnuts.id) && it.label == "Roasted Hazelnuts" })
        assertEquals(listOf("(O)607", "(O)143", "(O)18"), links.mapNotNull { AssistantDestinations.itemId(it.destination) })
    }

    @Test
    fun testAFishBundleItemAlwaysKeepsALink() {
        val context = context(
            birthdays = listOf(
                AssistantTodayContext.Birthday("Kent", listOf(hazelnuts)),
                AssistantTodayContext.Birthday("Haley", listOf(melon)),
            ),
            todos = (1..3).map { todo("Todo $it", today = true, item = AssistantTodayContext.Item("(O)90$it", "Thing $it")) },
            bundleItems = listOf(
                bundleItem(daffodil), bundleItem(AssistantTodayContext.Item("(O)16", "Wild Horseradish")),
                bundleItem(AssistantTodayContext.Item("(O)22", "Dandelion")), bundleItem(catfish, fish = true),
            ),
        )
        val links = TodayAnswer.reply(context).links
        assertEquals(TodayAnswer.MAX_LINKS, links.size)
        assertTrue(links.any { it.destination == AssistantDestinations.item(catfish.id) })
        assertEquals(links.size, links.map { it.id }.toSet().size)
        assertEquals(listOf("Kent", "Haley"), links.take(2).map { it.label })
    }

    @Test
    fun theLinksAreBirthdaysFirstGiftsBundleItemsThenToDosWithoutRepeats() {
        val context = context(
            birthdays = listOf(AssistantTodayContext.Birthday("Kent", listOf(hazelnuts, melon))),
            todos = listOf(todo("a", item = daffodil), todo("b"), todo("c", item = tuna), todo("d", item = catfish)),
            bundleItems = listOf(bundleItem(daffodil)),
        )
        assertEquals(listOf("Kent", "Roasted Hazelnuts", "Daffodil", "Tuna", "Catfish"), TodayAnswer.links(context).map { it.label })
    }

    @Test
    fun testTheTodayIntentIsAnsweredBeforeTheEngine() {
        val spy = Spy()
        val wrapped = TodayAwareAssistantEngine(spy) { springContext() }
        val viaRetrieval = ask(springContext(), base = retrieval())
        val phrasings = listOf(
            "What should I do today?", "what should i do", "What should I do?", "Plan my day", "Anything to do TODAY?",
            "What should I do this morning?",
        )
        for (phrasing in phrasings) {
            assertTrue(phrasing, TodayIntent.matches(phrasing))
            val reply = runBlocking { wrapped.respond(phrasing) }
            assertEquals(viaRetrieval.answer, reply.answer)
            assertEquals(viaRetrieval.links, reply.links)
        }
        assertEquals(emptyList<String>(), spy.questions)

        val notToday = listOf(
            "What does Abigail love?",
            "What should I donate to the museum?",
            "What should I do with a Prismatic Shard?",
            "What should I do about the crows?",
            "What should I do for the Luau?",
            "What should I do if I miss a birthday?",
            "What should I do to get Krobus as a roommate?",
            "What should I give Abigail today?",
            "Is the cart here today?",
            "What does Abigail love today?",
        )
        for (question in notToday) {
            assertFalse(question, TodayIntent.matches(question))
            assertEquals("spy answer", runBlocking { wrapped.respond(question) }.answer)
        }
        assertEquals(notToday, spy.questions)
        assertEquals("Spy", wrapped.displayName)
    }

    @Test
    fun testEmptySectionsSaySo() {
        val reply = TodayAnswer.reply(context(season = Season.WINTER))
        assertEquals(
            "Test Farm: Winter 4, Year 2\n\nBirthdays\n• No birthdays today.\n\nTo-dos\n• No open to-dos.\n\n" +
                "Bundle items this season\n• Nothing in season is still needed.",
            reply.answer,
        )
        assertTrue(reply.links.isEmpty())
    }

    @Test
    fun longSectionsAreCutAtIosLimits() {
        val names = (1..8).map { "V$it" }
        val gifts = (1..5).map { AssistantTodayContext.Item("(O)$it", "Gift$it") }
        val text = TodayAnswer.reply(
            context(
                birthdays = listOf(
                    AssistantTodayContext.Birthday("Kent", gifts), AssistantTodayContext.Birthday("Leo", emptyList()),
                ),
                notGifted = names,
                todos = (1..7).map { todo("T$it", today = it == 1) },
                bundleItems = (1..11).map { bundleItem(AssistantTodayContext.Item("(O)$it", "I$it"), "B") },
            ),
        ).answer
        assertTrue(text, "• Kent's birthday: loves Gift1, Gift2, Gift3.\n• Leo's birthday." in text)
        assertTrue(text, "Not gifted this week: V1, V2, V3, V4, V5, V6 and 2 more." in text)
        assertTrue(text, "• T1 (due today)\n• T2\n• T3\n• T4\n• T5\n• and 2 more" in text)
        assertTrue(text, "• I8 (B)\n• and 3 more" in text)
        assertFalse(text, "I9" in text)
    }

    @Test
    fun theAnswerFollowsTheLanguageOnTheNextAsk() {
        val english = TodayAnswer.reply(springContext()).answer
        val noFarm = TodayAnswer.noFarmAnswer
        L10nTestAssets.use("de")
        val german = TodayAnswer.reply(springContext()).answer
        assertTrue(german, "Geburtstage\n• Geburtstag von Kent: liebt Roasted Hazelnuts." in german)
        assertTrue(german, "Ship parsnips (überfällig)" in german)
        assertNotEquals(english, german)
        assertNotEquals(noFarm, TodayAnswer.noFarmAnswer)
        assertTrue(TodayIntent.matches("plan my day"))
    }
}
