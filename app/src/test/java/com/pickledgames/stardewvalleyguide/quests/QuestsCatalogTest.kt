package com.pickledgames.stardewvalleyguide.quests

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [QuestsCatalog] (ASV-249) over the committed `Quests.json` / `SpecialOrders.json` and a Room in-memory [FarmStore],
 * plus iOS `QuestsRelevanceTests` (at `034ccf35`) ported over its own small fixture tables (`QuestsTestBed.swift`'s
 * `QuestsFixtures`), at the catalog layer (the list view models are ASV-250's). Each ported test names its iOS case.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class QuestsCatalogTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("quests-catalog-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val progress = QuestsProgress(store, farmId)
    private val farm = MutableStateFlow(FarmContext.NEW_FARM_DEFAULT)

    private val guideData = GuideDataTestFiles.guideData()
    private val bundledQuests = runBlocking { guideData.questRows() }
    private val bundledOrders = runBlocking { guideData.specialOrderRows() }
    private val graph = runBlocking { guideData.itemGraph() }

    @After
    fun close() = db.close()

    private fun setDate(day: Int, season: Season, year: Int = 1) {
        farm.value = farm.value.copy(day = day, season = season, year = year)
    }

    /** One fresh read of the store and the farm, as a screen would make after each change. */
    private fun catalog(
        quests: List<QuestRow> = bundledQuests,
        orders: List<SpecialOrderRow> = bundledOrders,
    ): QuestsCatalog = runBlocking { QuestsCatalog.observe(progress, quests, orders, farm, graph).first() }

    private fun QuestsCatalog.questRow(id: String) = questRows.single { it.id == id }

    private fun QuestsCatalog.orderRow(id: String): QuestsRow {
        val board = order(id)!!.board
        return orderRows(board).single { it.id == id }
    }

    // Bundled tables

    @Test
    fun aDarkReagentArrivesWithItsWinter12Letter() {
        val reagent = catalog().questRow("a-dark-reagent")
        assertEquals(false, reagent.relevantNow)
        assertFalse("a letter not yet sent has a box", reagent.isToggleable)
        setDate(11, Season.WINTER)
        assertEquals(false, catalog().questRow("a-dark-reagent").relevantNow)
        setDate(12, Season.WINTER)
        assertEquals(true, catalog().questRow("a-dark-reagent").relevantNow)
        assertTrue(catalog().questRow("a-dark-reagent").isToggleable)
        setDate(1, Season.SPRING, year = 2)
        assertEquals("a later year still counts", true, catalog().questRow("a-dark-reagent").relevantNow)
    }

    @Test
    fun aQuestWithAPrerequisiteWaitsForItsTick() = runBlocking {
        assertEquals(false, catalog().questRow("raising-animals").relevantNow)
        catalog().toggleQuest(progress, "raising-animals")
        assertFalse("a quest not yet given was ticked", progress.isQuestDone("raising-animals"))
        catalog().toggleQuest(progress, "getting-started")
        assertTrue(progress.isQuestDone("getting-started"))
        val after = catalog().questRow("raising-animals")
        assertEquals(true, after.relevantNow)
        assertTrue(after.isToggleable)
        catalog().toggleQuest(progress, "raising-animals")
        assertTrue(progress.isQuestDone("raising-animals"))
    }

    @Test
    fun theOneFarmTypeQuestIsRelevantOnlyOnItsFarmType() = runBlocking {
        assertEquals(listOf("feeding-animals"), bundledQuests.filter { it.farmType != null }.map { it.id })
        catalog().toggleQuest(progress, "getting-started")
        assertEquals("a Meadowlands-only quest on a Standard farm", false, catalog().questRow("feeding-animals").relevantNow)
        for (type in FarmType.entries) {
            farm.value = farm.value.copy(farmType = type)
            assertEquals(type.name, type == FarmType.Meadowlands, catalog().questRow("feeding-animals").relevantNow)
        }
    }

    @Test
    fun aStrayTickKeepsItsBoxSoItCanBeUndone() = runBlocking {
        progress.toggleQuest("a-dark-reagent")
        val row = catalog().questRow("a-dark-reagent")
        assertEquals(false, row.relevantNow)
        assertTrue(row.isCompleted)
        assertTrue(row.isToggleable)
        catalog().toggleQuest(progress, "a-dark-reagent")
        assertFalse(progress.isQuestDone("a-dark-reagent"))
    }

    @Test
    fun aCuriousSubstanceStartsFromFall2Year1AndOnceOnly() = runBlocking {
        val id = "a-curious-substance"
        setDate(1, Season.FALL)
        val fall1 = catalog()
        assertFalse(fall1.canStart(fall1.order(id)!!))
        assertEquals(false, fall1.orderRow(id).relevantNow)
        assertFalse(fall1.orderRow(id).isToggleable)
        fall1.start(progress, id)
        assertNull("Start ran with the board closed", progress.dueDay(id))

        setDate(2, Season.FALL)
        val fall2 = catalog()
        assertTrue(fall2.canStart(fall2.order(id)!!))
        assertEquals(true, fall2.orderRow(id).relevantNow)
        assertTrue(fall2.orderRow(id).isToggleable)
        fall2.start(progress, id)
        // Fall 2 is a Tuesday: the week anchor is Fall 1, so due Fall 8.
        assertEquals(FarmDate(day = 8, season = Season.FALL).absoluteDay, progress.dueDay(id))

        val active = catalog()
        assertFalse("an order under way can start again", active.canStart(active.order(id)!!))
        assertEquals(QuestsCatalog.ACTIVE_BADGE, active.orderRow(id).badge)
        assertEquals("6 days left", active.orderRow(id).trailingText)

        progress.complete(id)
        val done = catalog()
        assertFalse("a finished one-off order is posted again", done.canStart(done.order(id)!!))
        assertTrue(done.orderRow(id).isCompleted)
        assertNull(done.orderRow(id).badge)
        assertNull(done.orderRow(id).trailingText)
    }

    @Test
    fun aFinishedRepeatableOrderCanStartAgain() = runBlocking {
        setDate(2, Season.FALL)
        progress.complete("gus-famous-omelet")
        val c = catalog()
        assertTrue(c.canStart(c.order("gus-famous-omelet")!!))
    }

    @Test
    fun qiOrdersAreClosedWhileGingerIslandIsLocked() {
        setDate(1, Season.SPRING, year = 3)
        val locked = catalog()
        val qi = locked.orders(SpecialOrderBoard.QI)
        assertEquals(10, qi.size)
        for (order in qi) {
            assertFalse(order.id, locked.isBoardOpen(order))
            assertFalse(order.id, locked.canStart(order))
            assertEquals(order.id, false, locked.orderRow(order.id).relevantNow)
            assertFalse(order.id, locked.orderRow(order.id).isToggleable)
        }
        farm.value = farm.value.copy(gingerIslandUnlocked = true)
        val open = catalog()
        assertTrue(open.orders(SpecialOrderBoard.QI).all { open.isBoardOpen(it) && open.canStart(it) })
    }

    @Test
    fun rewardLinesForADarkReagent() {
        val c = catalog()
        assertEquals(listOf("1,000g", "+250 friendship with Wizard"), c.rewardLines(c.quest("a-dark-reagent")!!.rewards))
        assertEquals(
            listOf("+100 friendship with everyone you have met", "Friendship with everyone you met"),
            c.rewardLines(c.quest("introductions")!!.rewards),
        )
        assertEquals(listOf("50 Qi Gems"), c.rewardLines(QuestRewards(null, 50, null, emptyList(), emptyList(), emptyList())))
    }

    @Test
    fun requirementAndRewardRowsNameTheirItems() {
        val c = catalog()
        val gettingStarted = c.quest("getting-started")!!
        assertEquals(
            listOf(
                QuestItemRow("requirement.0", "(O)24", "Parsnip", "Grow and harvest a parsnip"),
                QuestItemRow(
                    "requirement.1", null, "Meadowlands Farm: collect an egg from your chickens instead",
                    "Meadowlands Farm: collect an egg from your chickens instead",
                ),
            ),
            c.requirementRows(gettingStarted.requirements),
        )
        val pirate = c.quest("the-pirates-wife")!!
        val rows = c.rewardRows(pirate.rewards)
        assertEquals(listOf("reward.0", "recipe.0"), rows.map { it.id })
        assertEquals(listOf("(O)73", "(O)872"), rows.map { it.itemId })
        assertEquals(graph.item("(O)73")!!.name, rows[0].title)
        assertEquals("Recipe: ${graph.item("(O)872")!!.name}", rows[1].title)
        assertEquals("an unknown item is named by its id", "(O)999999", c.itemName("(O)999999"))
    }

    @Test
    fun rowSubtitlesFollowTheGiverOrTheTriggerAndTheRequester() {
        val c = catalog()
        assertEquals("From Wizard", c.questRow("a-dark-reagent").subtitle)
        assertEquals("Waiting in the farmhouse on day one.", c.questRow("getting-started").subtitle)
        assertEquals(bundledQuests.sortedBy { it.inGameOrder }.map { it.id }, c.questRows.map { it.id })
        assertEquals("Wizard · 7 days", c.orderRow("a-curious-substance").subtitle)
        assertEquals((1..18).toList(), c.orderRows(SpecialOrderBoard.TOWN).map { it.inGameOrder })
    }

    @Test
    fun activeOrdersSortByDaysLeftThenTownBeforeQi() {
        setDate(1, Season.SPRING, year = 3)
        val today = FarmDate.of(farm.value).absoluteDay
        val c = QuestsCatalog(
            bundledQuests, bundledOrders, farm.value,
            dueDays = mapOf(
                "qis-kindness" to today + 6,
                "a-curious-substance" to today + 6,
                "gus-famous-omelet" to today + 3,
                "extended-family" to today + 3,
                "cave-patrol" to today + 1,
            ),
            items = graph,
        )
        val cards = c.activeCards()
        assertEquals(
            listOf("cave-patrol", "gus-famous-omelet", "extended-family", "a-curious-substance", "qis-kindness"),
            cards.map { it.id },
        )
        assertEquals(listOf(1, 3, 3, 6, 6), cards.map { it.daysLeft })
        assertEquals("Town board · Last day", cards[0].status)
        assertEquals("Town board · 3 days left", cards[1].status)
        assertEquals("Qi's board · 3 days left", cards[2].status)
        val curious = cards[3]
        assertEquals("Due Spring 7, year 3", curious.dueText)
        assertEquals("A Curious Substance, Town board · 6 days left, Due Spring 7, year 3", curious.accessibilityLabel)
        assertEquals(listOf("Ectoplasm"), curious.requirements.map { it.name })
        assertEquals(listOf("extended-family", "qis-kindness"), c.activeCards(SpecialOrderBoard.QI).map { it.id })
    }

    @Test
    fun equalDaysOnOneBoardFallBackToInGameOrder() {
        val today = FarmDate.of(farm.value).absoluteDay
        // The orders are fed reversed (a-curious-substance first) so only the third sort key can put cave-patrol first.
        val c = QuestsCatalog(
            bundledQuests, bundledOrders.reversed(), farm.value,
            dueDays = mapOf("a-curious-substance" to today, "cave-patrol" to today + 0),
        )
        assertTrue(
            c.specialOrders.indexOfFirst { it.id == "a-curious-substance" } <
                c.specialOrders.indexOfFirst { it.id == "cave-patrol" },
        )
        // cave-patrol is town #2, a-curious-substance town #17; both Expired.
        assertEquals(listOf("cave-patrol", "a-curious-substance"), c.activeCards().map { it.id })
        assertEquals("Town board · Expired", c.activeCards()[0].status)
    }

    @Test
    fun everyFarmTypeMapsToItsIosRawValue() {
        assertEquals(
            mapOf(
                FarmType.Standard to "standard",
                FarmType.Riverland to "riverland",
                FarmType.Forest to "forrest",
                FarmType.Hilltop to "hilltop",
                FarmType.Wilderness to "wilderness",
                FarmType.FourCorners to "four corners",
                FarmType.Beach to "beach",
                FarmType.Meadowlands to "meadowlands",
            ),
            FarmType.entries.associateWith { QuestsCatalog.iosFarmType(it) },
        )
    }

    @Test
    fun anUnknownIdDoesNothing() = runBlocking {
        catalog().toggleQuest(progress, "no-such-quest")
        catalog().toggleOrder(progress, "no-such-order")
        catalog().start(progress, "no-such-order")
        assertTrue(progress.doneQuestIds().first().isEmpty())
        assertTrue(progress.doneOrderIds().first().isEmpty())
        assertTrue(progress.dueDays().first().isEmpty())
    }

    @Test
    fun anOrderBoxShowsOnceTheBoardIsOpen() = runBlocking {
        catalog().toggleOrder(progress, "a-curious-substance")
        assertFalse("an order ticked before its board opened", progress.isOrderDone("a-curious-substance"))
        setDate(2, Season.FALL)
        catalog().toggleOrder(progress, "gifts-for-george")
        assertTrue("an open board's out-of-season order has a box", progress.isOrderDone("gifts-for-george"))
    }

    // iOS QuestsRelevanceTests over QuestsFixtures

    private object Fixtures {
        val noRewards = QuestRewards(null, null, null, emptyList(), emptyList(), emptyList())

        fun quest(
            id: String, name: String, season: Season? = null, day: Int? = null, after: String? = null,
            farmType: String? = null, order: Int,
        ) = QuestRow(
            id, name, "story", order, "Robin", "Robin", farmType,
            QuestRow.Trigger(season, day, 1, after, "$name trigger."), emptyList(), noRewards, "$name summary.",
        )

        val quests = listOf(
            quest("summer-letter", "Summer Letter", season = Season.SUMMER, day = 1, order = 3),
            quest("getting-started", "Getting Started", order = 1),
            quest("raising-animals", "Raising Animals", after = "getting-started", order = 2),
            quest("feeding-animals", "Feeding Animals", after = "getting-started", farmType = "meadowlands", order = 4),
        )

        val townUnlock = SpecialOrderRow.Unlock("Town board, from Fall 2 of year 1.", Season.FALL, 2, 1, emptyList(), false, null)
        val springUnlock =
            SpecialOrderRow.Unlock("Town board, spring only.", Season.FALL, 2, 1, listOf(Season.SPRING), false, null)
        val qiUnlock = SpecialOrderRow.Unlock("Mr. Qi's board.", null, null, null, emptyList(), true, 100)

        fun order(
            id: String, name: String, board: SpecialOrderBoard = SpecialOrderBoard.TOWN, days: Int,
            anchor: SpecialOrderAnchor, unlock: SpecialOrderRow.Unlock = townUnlock, order: Int,
            repeatable: Boolean? = false,
        ) = SpecialOrderRow(
            id, name, board, order, if (board == SpecialOrderBoard.TOWN) "Wizard" else null,
            if (board == SpecialOrderBoard.TOWN) "Wizard" else "Mr. Qi", unlock, days, anchor, RequirementsMode.ALL,
            listOf(QuestRequirement(null, null, "Do the thing")), noRewards, repeatable, "$name summary.",
        )

        val orders = listOf(
            order("a-curious-substance", "A Curious Substance", days = 7, anchor = SpecialOrderAnchor.WEEK, order = 1),
            order(
                "extended-family", "Extended Family", SpecialOrderBoard.QI, 3, SpecialOrderAnchor.ACCEPTED, qiUnlock, 2,
                null,
            ),
            order("gifts-for-george", "Gifts for George", days = 28, anchor = SpecialOrderAnchor.SEASON, unlock = springUnlock, order = 4),
            order("gus-famous-omelet", "Gus' Famous Omelet", days = 14, anchor = SpecialOrderAnchor.WEEK, order = 2, repeatable = true),
            order("pierres-prime-produce", "Pierre's Prime Produce", days = 28, anchor = SpecialOrderAnchor.SEASON, order = 3),
            order("qis-kindness", "Qi's Kindness", SpecialOrderBoard.QI, 7, SpecialOrderAnchor.WEEK, qiUnlock, 1, null),
        )
    }

    private fun fixtures() = catalog(Fixtures.quests, Fixtures.orders)

    /** iOS `testAQuestTriggeredInSummerYear1IsNotRelevantOnSpring5AndIsOnSummer1`. */
    @Test
    fun aQuestTriggeredInSummerYear1IsNotRelevantOnSpring5AndIsOnSummer1() {
        setDate(5, Season.SPRING)
        assertEquals(false, fixtures().questRow("summer-letter").relevantNow)
        assertFalse("a letter not yet sent has a box", fixtures().questRow("summer-letter").isToggleable)
        setDate(1, Season.SUMMER)
        assertEquals(true, fixtures().questRow("summer-letter").relevantNow)
        assertTrue(fixtures().questRow("summer-letter").isToggleable)
    }

    /** iOS `testAQuestWaitsForItsPrerequisiteAndItsFarmType`. */
    @Test
    fun aQuestWaitsForItsPrerequisiteAndItsFarmType() = runBlocking {
        assertEquals(false, fixtures().questRow("raising-animals").relevantNow)
        fixtures().toggleQuest(progress, "raising-animals")
        assertFalse("a quest not yet given was ticked", progress.isQuestDone("raising-animals"))
        fixtures().toggleQuest(progress, "getting-started")
        assertEquals(true, fixtures().questRow("raising-animals").relevantNow)
        assertEquals("a Meadowlands-only quest on a Standard farm", false, fixtures().questRow("feeding-animals").relevantNow)
        farm.value = farm.value.copy(farmType = FarmType.Meadowlands)
        assertEquals(true, fixtures().questRow("feeding-animals").relevantNow)
    }

    /** iOS `testTownOrdersWaitForFall2Year1AndTheirSeason`. */
    @Test
    fun townOrdersWaitForFall2Year1AndTheirSeason() {
        setDate(1, Season.FALL)
        var c = fixtures()
        assertEquals("the board is not up on Fall 1", false, c.orderRow("a-curious-substance").relevantNow)
        assertFalse(c.orderRow("a-curious-substance").isToggleable)
        assertFalse(c.canStart(c.order("a-curious-substance")!!))
        setDate(2, Season.FALL)
        c = fixtures()
        assertEquals(true, c.orderRow("a-curious-substance").relevantNow)
        assertTrue(c.orderRow("a-curious-substance").isToggleable)
        assertTrue(c.canStart(c.order("a-curious-substance")!!))
        assertEquals("a spring-only order in fall", false, c.orderRow("gifts-for-george").relevantNow)
        assertFalse(c.canStart(c.order("gifts-for-george")!!))
        setDate(1, Season.SPRING, year = 2)
        c = fixtures()
        assertEquals(true, c.orderRow("gifts-for-george").relevantNow)
        assertTrue(c.canStart(c.order("gifts-for-george")!!))
    }

    /** iOS `testQiOrdersWaitForGingerIslandAndAnActiveOrderStaysRelevant`. */
    @Test
    fun qiOrdersWaitForGingerIslandAndAnActiveOrderStaysRelevant() = runBlocking {
        setDate(1, Season.SPRING, year = 3)
        var c = fixtures()
        assertEquals(false, c.orderRow("qis-kindness").relevantNow)
        assertFalse(c.orderRow("qis-kindness").isToggleable)
        assertFalse("Start is offered with the board closed", c.canStart(c.order("qis-kindness")!!))
        farm.value = farm.value.copy(gingerIslandUnlocked = true)
        c = fixtures()
        assertEquals(true, c.orderRow("qis-kindness").relevantNow)
        c.start(progress, "qis-kindness")
        farm.value = farm.value.copy(gingerIslandUnlocked = false)
        assertEquals("an order under way left the list", true, fixtures().orderRow("qis-kindness").relevantNow)
    }
}
