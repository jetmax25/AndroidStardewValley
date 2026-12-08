package com.pickledgames.stardewvalleyguide.buildings

import android.app.Application
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-470: the planner's shopping list and Clint's reminder, read off [UpgradePlannerModel] with targets chosen through
 * each row's page ("In upgrade plan"). Ports iOS `UpgradePlannerTests` (`BuildingsFeatureTests/UpgradePlannerTests.swift`
 * at `034ccf35`) by name. Every `runBlocking` is under `withTimeout` ([BuildingsTestBed.timed]); `@After` waits for the
 * plan lock the flips took.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class UpgradePlannerTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val bed = BuildingsTestBed(room, "upgrade-planner-test")

    @After
    fun waitForTheLock() {
        var polls = 0
        val lock = BuildingsProgress.lockFor(bed.farm, ProgressScope.HOST)
        while (lock.isLocked && polls++ < 500) Thread.sleep(10)
        assertFalse("the plan lock never freed", lock.isLocked)
    }

    private fun UpgradePlannerModel.until(check: (UpgradePlannerState) -> Boolean): UpgradePlannerState =
        state.awaitState { it.isLoaded && it.farmId != null && check(it) }

    private fun UpgradePlannerState.titles() = targets.map { it.title }

    /**
     * AC: the shopping list for {Coop, Big Coop} equals the per-material sum of both rows and the summed gold; removing
     * Big Coop removes exactly its contribution.
     */
    @Test
    fun coopAndBigCoopSumTheirMaterialsAndGoldAndRemovingBigCoopTakesOnlyItsShare() {
        bed.plan(BuildingsFixtures.COOP, BuildingsFixtures.BIG_COOP)
        val planner = bed.planner()
        val both = planner.until { it.targets.size == 2 }
        assertEquals(listOf("Coop", "Big Coop"), both.titles())
        assertEquals(4000 + 10000, both.shoppingList.gold)
        assertEquals("Gold: 14,000g", both.goldText)
        assertEquals(listOf(BuildingsFixtures.WOOD, BuildingsFixtures.STONE), both.shoppingList.materials.map { it.itemId })
        assertEquals(listOf(300 + 400, 100 + 150), both.shoppingList.materials.map { it.quantity })
        assertEquals(listOf("Wood × 700", "Stone × 250"), both.materials.map { it.title })

        bed.plan(BuildingsFixtures.BIG_COOP) // toggles it out
        val coop = planner.until { it.targets.size == 1 }
        assertEquals(listOf("Coop"), coop.titles())
        assertEquals("removing Big Coop took other than its gold", 10000, both.shoppingList.gold - coop.shoppingList.gold)
        assertEquals(listOf(700 - 400, 250 - 150), coop.shoppingList.materials.map { it.quantity })
        assertEquals(listOf("Wood × 300", "Stone × 100"), coop.materials.map { it.title })
    }

    /** The pure sum: a material shared by two targets is one line; a tool's bars and a renovation's gold join in. */
    @Test
    fun theShoppingListSumsEveryKindOfTarget() {
        val list = ShoppingList.of(listOf(
            UpgradeCost(BuildingsFixtures.COOP, "Coop", 4000,
                listOf(BuildingsFixtures.material(BuildingsFixtures.WOOD, 300), BuildingsFixtures.material(BuildingsFixtures.STONE, 100))),
            UpgradeCost(BuildingsFixtures.COPPER_PICKAXE, "Copper Pickaxe", 2000,
                listOf(BuildingsFixtures.material(BuildingsFixtures.COPPER_BAR, 5)), daysAtBlacksmith = 2),
            UpgradeCost(BuildingsFixtures.ADD_ATTIC, "Add Attic", 100000, emptyList()),
            UpgradeCost(BuildingsFixtures.BIG_COOP, "Big Coop", 10000, listOf(BuildingsFixtures.material(BuildingsFixtures.STONE, 150))),
        ))
        assertEquals(116000, list.gold)
        assertEquals(
            listOf(ShoppingList.Line(BuildingsFixtures.WOOD, 300), ShoppingList.Line(BuildingsFixtures.STONE, 250),
                ShoppingList.Line(BuildingsFixtures.COPPER_BAR, 5)),
            list.materials,
        )
        assertTrue(ShoppingList.of(emptyList()).isEmpty)
    }

    /** AC: Clint's reminder for a target tool upgrade with `daysAtBlacksmith = 2` on Spring 27 reads ready on Summer 1. */
    @Test
    fun clintOnSpring27WithTwoDaysReadsReadyOnSummer1() {
        bed.setContext { it.copy(day = 27, season = Season.SPRING) }
        bed.plan(BuildingsFixtures.COPPER_PICKAXE)
        val planner = bed.planner()
        assertEquals(listOf("Copper Pickaxe: Clint keeps the tool for 2 days — ready on Summer 1"),
            planner.until { it.clintLines.isNotEmpty() }.clintLines)
        assertEquals(FarmDate(day = 1, season = Season.SUMMER),
            ClintReminder.readyDate(2, FarmDate(day = 27, season = Season.SPRING)))
        assertEquals("Clint keeps the tool for 1 day — ready on Spring 2",
            ClintReminder.text(1, FarmDate(day = 1, season = Season.SPRING)))
    }

    /** Winter 27 rolls into the next year, which the text then names; a farm-date change re-reads. */
    @Test
    fun clintRollsOverTheYearAndFollowsTheFarmDate() {
        bed.plan(BuildingsFixtures.COPPER_PICKAXE)
        val planner = bed.planner()
        assertEquals(listOf("Copper Pickaxe: Clint keeps the tool for 2 days — ready on Spring 3"),
            planner.until { it.clintLines.isNotEmpty() }.clintLines)
        bed.setContext { it.copy(day = 27, season = Season.WINTER, year = 2) }
        assertEquals(listOf("Copper Pickaxe: Clint keeps the tool for 2 days — ready on Spring 1, year 3"),
            planner.until { it.clintLines.firstOrNull()?.endsWith("year 3") == true }.clintLines)
    }

    /** No tool target, no reminder; no target at all, the empty text and the list's summary say so. */
    @Test
    fun noToolTargetShowsNoReminderAndNoTargetsSaysSo() {
        val planner = bed.planner()
        val list = bed.list()
        assertEquals(emptyList<UpgradeTargetRow>(), planner.until { true }.targets)
        assertEquals("No targets yet", list.state.awaitState { it.isLoaded && it.farmId != null }.plannerSummary)
        assertEquals("No targets yet. Open a building, tool upgrade or renovation and tick \"In upgrade plan\".",
            UpgradePlannerModel.EMPTY_TEXT)
        bed.plan(BuildingsFixtures.COOP)
        assertEquals(emptyList<String>(), planner.until { it.targets.size == 1 }.clintLines)
        assertEquals("1 target · 4,000g", list.state.awaitState { it.plannerSummary != "No targets yet" }.plannerSummary)
        bed.plan(BuildingsFixtures.ADD_ATTIC)
        assertEquals("2 targets · 104,000g", list.state.awaitState { it.plannerSummary.startsWith("2") }.plannerSummary)
        assertEquals("1 target · Free",
            UpgradePlannerModel.summary(listOf(UpgradeCost(UpgradeRef(UpgradeKind.RENOVATION, "removeCrib"), "Remove Crib", 0, emptyList()))))
    }

    /** A target already done still counts (no inventory) and reads "Done". */
    @Test
    fun aDoneTargetStillCountsAndSaysDone() {
        bed.plan(BuildingsFixtures.COOP)
        bed.timed { bed.list().toggle(BuildingsFixtures.COOP.rowId) }
        val planner = bed.planner()
        val done = planner.until { it.targets.firstOrNull()?.subtitle?.endsWith("Done") == true }
        assertEquals(4000, done.shoppingList.gold)
        assertEquals("4,000g · Wood × 300, Stone × 100 · Done", done.targets.first().subtitle)
    }

    /** A material opens its item page through the injected opener, with its id; a target opens its page. */
    @Test
    fun aMaterialOpensItsItemAndATargetItsDetail() {
        bed.plan(BuildingsFixtures.COOP)
        val planner = bed.planner()
        val rows = mutableListOf<String>()
        planner.openRow = { rows += it }
        planner.open(planner.until { it.materials.isNotEmpty() }.materials.first())
        assertEquals(listOf(BuildingsFixtures.WOOD), bed.opened)
        planner.open("building:coop")
        assertEquals(listOf("building:coop"), rows)
    }
}
