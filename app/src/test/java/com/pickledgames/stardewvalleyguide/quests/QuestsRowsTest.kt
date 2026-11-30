package com.pickledgames.stardewvalleyguide.quests

import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.search.providers.questSearchRows
import com.pickledgames.stardewvalleyguide.search.providers.specialOrderSearchRows
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ASV-248: the full quest and special-order rows over the committed `Quests.json` and `SpecialOrders.json`. */
class QuestsRowsTest {

    private val guideData = GuideDataTestFiles.guideData()
    private val quests = runBlocking { guideData.questRows() }
    private val orders = runBlocking { guideData.specialOrderRows() }

    @Test
    fun fiftyFourQuestsInTheSearchRowsOrder() = runBlocking {
        assertEquals(54, quests.size)
        assertEquals(guideData.questSearchRows().map { it.id }, quests.map { it.id })
        assertEquals(quests.sortedBy { it.inGameOrder }, quests)
    }

    /** iOS `QuestsProgressTests.testTheBundledTablesMakeEveryRowAndNameEveryRequirementItem` (row counts). */
    @Test
    fun twentyEightOrdersEighteenTownThenTenQiInTheSearchRowsOrder() = runBlocking {
        assertEquals(28, orders.size)
        assertEquals(List(18) { SpecialOrderBoard.TOWN } + List(10) { SpecialOrderBoard.QI }, orders.map { it.board })
        assertEquals(guideData.specialOrderSearchRows().map { it.id }, orders.map { it.id })
        assertEquals((1..18).toList() + (1..10).toList(), orders.map { it.inGameOrder })
    }

    /** iOS `testTheBundledTablesMakeEveryRowAndNameEveryRequirementItem`: every requirement item is in the graph. */
    @Test
    fun everyOrderRequirementItemIsAnItemsRow() = runBlocking {
        val graph = guideData.itemGraph()
        for (order in orders) for (requirement in order.requirements) {
            val id = requirement.itemId ?: continue
            assertNotNull("${order.id} names an unknown item $id", graph.item(id))
        }
        val curious = orders.single { it.id == "a-curious-substance" }
        assertEquals(listOf("(O)875"), curious.requirements.map { it.itemId })
        assertEquals("Ectoplasm", graph.item("(O)875")?.name)
    }

    @Test
    fun aCuriousSubstanceHasEveryField() {
        val o = orders.single { it.id == "a-curious-substance" }
        assertEquals("A Curious Substance", o.name)
        assertEquals(SpecialOrderAnchor.WEEK, o.anchor)
        assertEquals(7, o.durationDays)
        assertEquals(RequirementsMode.ALL, o.requirementsMode)
        assertEquals(false, o.repeatable)
        assertEquals("Wizard", o.requesterId)
        assertEquals("Wizard", o.requesterName)
        assertEquals(Season.FALL, o.unlock.season)
        assertEquals(2, o.unlock.day)
        assertEquals(1, o.unlock.year)
        assertEquals(emptyList<Season>(), o.unlock.seasons)
        assertEquals(false, o.unlock.gingerIsland)
        assertEquals(2500, o.rewards.gold)
        assertEquals(listOf("(BC)238"), o.rewards.recipeItemIds)
        assertNull(o.rewards.friendship)
    }

    @Test
    fun anchorsModesAndRepeatableMatchTheTable() {
        assertEquals(21, orders.count { it.anchor == SpecialOrderAnchor.WEEK })
        assertEquals(6, orders.count { it.anchor == SpecialOrderAnchor.SEASON })
        assertEquals(listOf("extended-family"), orders.filter { it.anchor == SpecialOrderAnchor.ACCEPTED }.map { it.id })
        assertEquals(3, orders.count { it.requirementsMode == RequirementsMode.ANY })
        assertTrue(orders.filter { it.board == SpecialOrderBoard.QI }.all { it.repeatable == null })
        assertEquals(true, orders.single { it.id == "gus-famous-omelet" }.repeatable)
        assertEquals(listOf(Season.SPRING), orders.single { it.id == "gifts-for-george" }.unlock.seasons)
    }

    @Test
    fun aDarkReagentHasEveryField() {
        val q = quests.single { it.id == "a-dark-reagent" }
        assertEquals("story", q.kind)
        assertEquals(23, q.inGameOrder)
        assertEquals("Wizard", q.giverId)
        assertNull(q.farmType)
        assertEquals(QuestRow.Trigger(Season.WINTER, 12, 1, null, "A letter arrives on Winter 12."), q.trigger)
        assertEquals(listOf(QuestRequirement("(O)769", 1, "Bring the Wizard a void essence")), q.requirements)
        assertEquals(QuestRewards.Friendship("Wizard", 250), q.rewards.friendship)
        assertEquals(1000, q.rewards.gold)
        assertEquals(listOf("meadowlands"), quests.mapNotNull { it.farmType })
    }

    @Test
    fun aRowIosRejectsIsDropped() {
        val quest = QuestJson(
            "x", "X", "story", 1, null, null, null, QuestJson.TriggerJson("spring", 1, 1, null, "t"), emptyList(),
            QuestRewardsJson(null, null, null, emptyList(), emptyList(), emptyList()), "s",
        )
        assertNotNull(quest.row())
        assertNull(quest.copy(kind = "side").row())
        assertNull(quest.copy(farmType = "moon").row())
        assertNull(quest.copy(trigger = quest.trigger.copy(season = "monsoon")).row())

        val order = SpecialOrderJson(
            "o", "O", "town", 1, null, "R", SpecialOrderJson.UnlockJson("t", null, null, null, emptyList(), false, null),
            7, "week", "all", emptyList(), QuestRewardsJson(null, null, null, emptyList(), emptyList(), emptyList()),
            null, "s",
        )
        assertNotNull(order.row())
        assertNull(order.copy(anchor = "month").row())
        assertNull(order.copy(requirementsMode = "most").row())
        assertNull(order.copy(board = "krobus").row())
        assertNull(order.copy(unlock = order.unlock.copy(seasons = listOf("spring", "monsoon"))).row())
        assertNull(order.copy(unlock = order.unlock.copy(season = "monsoon")).row())
    }
}
