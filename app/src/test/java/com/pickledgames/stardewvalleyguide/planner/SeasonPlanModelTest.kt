package com.pickledgames.stardewvalleyguide.planner

import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farmcalc.CropQuality
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcBundled
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ASV-614: iOS `SeasonPlanViewModelTests` (`PlannerScreenModelTests.swift` at `034ccf35`), the 12 cases, over the
 * bundled tables; then the Android model's own two (a write under way, a farm switch). The host is recorded: commits
 * and the paywall. Every flow is unconfined, so a call's state is there when it returns.
 */
class SeasonPlanModelTest {
    private val planner = CropPlanner(FarmCalcBundled.crops, FarmCalcBundled.catalog)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val farm = MutableStateFlow<StoredFarm?>(null)
    private val isPro = MutableStateFlow(true)
    private val calls = mutableListOf<String>()
    private val committed = mutableListOf<List<PlantingDraft>>()
    private val committedFarms = mutableListOf<Long>()

    /** When set, a commit waits for it: a write under way. */
    private var writeGate: CompletableDeferred<Unit>? = null

    @After
    fun stop() = scope.cancel()

    private fun storedFarm(id: Long = 1, day: Int = 1, season: Season = Season.SPRING, year: Int = 1) =
        StoredFarm(id, "Test Farm", FarmContext(day = day, season = season, year = year))

    private fun model(today: FarmDate = FarmDate(1, Season.SPRING, 1)): SeasonPlanModel {
        farm.value = storedFarm(day = today.day, season = today.season, year = today.year)
        return SeasonPlanModel(
            farm = farm,
            isPro = isPro,
            onShowPaywall = { calls += "paywall" },
            planner = planner,
            commitDrafts = { farmId, drafts ->
                writeGate?.await()
                calls += "commit:${drafts.size}"
                committed += drafts
                committedFarms += farmId
            },
            scope = scope,
        )
    }

    private val SeasonPlanModel.now: SeasonPlanState get() = state.value

    private fun SeasonPlanModel.add(crop: String, count: Int, day: Int, replant: Boolean = false) {
        updateDraft { it.copy(cropItemId = FarmCalcBundled.crop(crop).itemId, count = count, plantDay = day, replant = replant) }
        addDraft()
    }

    private fun SeasonPlanModel.commitNow() = runBlocking { commit() }

    private fun SeasonPlanModel.cropNames() = now.cropChoices.map { it.second }

    @Test
    fun theTotalIsTheSumOfTheLineProfitsShown() {
        val model = model()
        model.add("Parsnip", 10, 1)
        model.add("Potato", 5, 1)
        val rows = model.now.rows
        assertEquals(2, rows.size)
        assertEquals("10 Parsnip", rows[0].title)
        assertEquals(150, rows[0].profit)
        assertEquals("Planted Spring 1 · 1 harvest: Spring 5 · seed 200g · profit 150g", rows[0].subtitle)
        assertNotEquals(0, rows[1].profit)
        assertEquals(rows[0].profit + rows[1].profit, model.now.totalProfit)
        assertEquals("Season total: ${PlanText.gold(rows[0].profit + rows[1].profit)} profit", model.now.totalText)
        assertEquals(rows[0].seedCost + rows[1].seedCost, model.now.totalSeedCost)
        assertEquals(
            "Seed ${PlanText.gold(model.now.totalSeedCost)} · sales ${PlanText.gold(model.now.totalRevenue)}",
            model.now.totalDetail,
        )
    }

    @Test
    fun theCropMenuOnlyListsCropsOfTheSeason() {
        val model = model()
        assertTrue("Parsnip" in model.cropNames())
        assertFalse("Corn" in model.cropNames())
        assertEquals(FarmCalcBundled.crop("Parsnip").itemId, model.now.draft.cropItemId)
        model.setSeason(Season.SUMMER)
        val summer = model.cropNames()
        assertTrue("Corn" in summer)
        assertFalse("Parsnip" in summer)
        assertEquals("by name", summer.sorted(), summer)
        assertEquals("no Parsnip: the first", model.now.cropChoices.first().first, model.now.draft.cropItemId)
    }

    @Test
    fun thePlantDayDefaultsToTodayInTheCurrentSeasonAndToOneInAnother() {
        val model = model(FarmDate(9, Season.SUMMER, 2))
        assertEquals(Season.SUMMER, model.now.season)
        assertEquals(2, model.now.year)
        assertEquals(9, model.now.draft.plantDay)
        assertEquals(1, model.now.draft.count)
        assertNull(model.now.draft.fertilizerId)
        assertFalse(model.now.draft.replant)
        model.setSeason(Season.FALL)
        assertEquals(1, model.now.draft.plantDay)
        assertEquals(2, model.now.year)
    }

    @Test
    fun anEarlierSeasonIsPlannedForNextYearAndChangingSeasonStartsANewPlan() {
        val model = model(FarmDate(3, Season.FALL, 1))
        model.add("Corn", 1, 3)
        assertEquals(1, model.now.lines.size)
        model.setSeason(Season.SPRING)
        assertEquals(2, model.now.year)
        assertEquals("a new season starts a new plan", emptyList<PlantingLine>(), model.now.lines)
    }

    @Test
    fun theLaterSeasonNoteShowsOnlyWhenAHarvestLeavesTheSeason() {
        val model = model()
        model.add("Parsnip", 10, 1)
        assertNull(model.now.laterSeasonNote)
        model.setSeason(Season.SUMMER)
        model.add("Corn", 4, 1)
        assertEquals("Includes harvests after Summer: Corn until Fall 27.", model.now.laterSeasonNote)
        assertTrue(model.now.rows[0].subtitle, "11 harvests: Summer 15 to Fall 27" in model.now.rows[0].subtitle)
    }

    @Test
    fun replantSaysItBuysSeedForEachPlanting() {
        assertEquals("Re-planting buys seed again for each planting.", PlanText.REPLANT_NOTE)
        val model = model()
        model.add("Parsnip", 10, 1, replant = true)
        val subtitle = model.now.rows[0].subtitle
        assertTrue(subtitle, "re-planted 5 times" in subtitle)
        assertTrue(subtitle, "seed 1,200g" in subtitle)
    }

    @Test
    fun aLateLineSaysWhyItHasNoHarvest() {
        val model = model()
        model.add("Parsnip", 1, 26)
        assertEquals("Planted Spring 26 · too late to harvest: plant by Spring 24", model.now.rows[0].subtitle)
        assertEquals(0, model.now.rows[0].profit)
        assertFalse(model.now.canCommit)
    }

    @Test
    fun commitHandsTheDraftsOnceAndEditsNeverCallTheHost() {
        val model = model()
        assertFalse("an empty plan has nothing to commit", model.now.canCommit)
        model.add("Parsnip", 10, 1)
        model.add("Potato", 5, 1)
        model.setQuality(CropQuality.SILVER)
        model.remove(1)
        assertEquals("plan edits reached the host", emptyList<String>(), calls)
        model.commitNow()
        model.commitNow()
        assertEquals(listOf("commit:1"), calls)
        assertEquals("(O)24", committed.first().first().cropItemId)
        assertEquals(10, committed.first().first().quantity)
        assertEquals("Added 1 planting to My plantings.", model.now.committedText)
        assertFalse(model.now.canCommit)
        model.add("Potato", 3, 2)
        assertTrue("the new line can be committed", model.now.canCommit)
        assertNull(model.now.committedText)
        model.commitNow()
        assertEquals(listOf("commit:1", "commit:1"), calls)
        assertEquals(listOf("(O)192"), committed.last().map { it.cropItemId })
        assertEquals(3, committed.last().first().quantity)
        assertFalse(model.now.canCommit)
    }

    @Test
    fun changingQualityAfterACommitSendsNothing() {
        val model = model()
        model.add("Parsnip", 10, 1)
        model.commitNow()
        val profit = model.now.totalProfit
        model.setQuality(CropQuality.GOLD)
        assertNotEquals("the quality still moves the figures", profit, model.now.totalProfit)
        assertFalse("a quality change re-enabled Commit to farm", model.now.canCommit)
        model.commitNow()
        assertEquals(listOf("commit:1"), calls)
        assertEquals("Added 1 planting to My plantings.", model.now.committedText)
    }

    @Test
    fun removingACommittedLineDoesNotResendTheOthers() {
        val model = model()
        model.add("Parsnip", 10, 1)
        model.add("Potato", 5, 1)
        model.commitNow()
        assertEquals("Added 2 plantings to My plantings.", model.now.committedText)
        model.remove(0)
        assertFalse(model.now.canCommit)
        model.add("Kale", 2, 1)
        model.commitNow()
        assertEquals(listOf(listOf("(O)24", "(O)192"), listOf("(O)250")), committed.map { d -> d.map { it.cropItemId } })
    }

    @Test
    fun indoorAndBushCropsAreNeverOfferedAndNeverPlanned() {
        val model = model()
        val names = Season.entries.associateWith {
            model.setSeason(it)
            model.cropNames()
        }
        for ((season, list) in names) {
            assertFalse("$season", "Cactus Fruit" in list)
            assertFalse("$season", "Tea Leaves" in list)
        }
        assertTrue("Parsnip" in names.getValue(Season.SPRING))
        assertTrue("Corn" in names.getValue(Season.SUMMER))
        assertTrue("Powdermelon" in names.getValue(Season.WINTER))
        assertEquals("No crops to plant in this season.", PlanText.NO_CROPS_TEXT)
        for (name in listOf("Cactus Fruit", "Tea Leaves")) {
            val line = planner.evaluate(PlantingLine(FarmCalcBundled.crop(name).itemId, 1, 21), Season.SUMMER, 1)
            assertEquals(PlantingLineFlag.OUT_OF_SEASON, line.flag)
            assertEquals(emptyList<FarmDate>(), line.harvests)
        }
    }

    @Test
    fun unlockWithoutRelaunch() {
        isPro.value = false
        val model = model()
        assertFalse(model.now.isPro)
        isPro.value = true
        assertTrue(model.now.isPro)
        model.showPaywall()
        assertEquals(listOf("paywall"), calls)
    }

    @Test
    fun aSecondCommitWhileTheFirstIsWritingWritesNothing() {
        val model = model()
        model.add("Parsnip", 10, 1)
        val gate = CompletableDeferred<Unit>()
        writeGate = gate
        scope.launch { model.commit() }
        scope.launch { model.commit() }
        assertFalse(model.now.canCommit)
        assertNull("not said before the write ends", model.now.committedText)
        gate.complete(Unit)
        assertEquals(listOf("commit:1"), calls)
        assertEquals("Added 1 planting to My plantings.", model.now.committedText)
    }

    @Test
    fun anotherFarmStartsOverAndTheSameFarmKeepsThePlan() {
        val model = model()
        model.add("Parsnip", 10, 1)
        farm.value = storedFarm(day = 5, season = Season.SUMMER)
        assertEquals("a new day keeps the plan", 1, model.now.lines.size)
        assertEquals("and the plan's season", Season.SPRING, model.now.season)
        // The new date serves the next season change: Spring is now next year's, Summer starts today.
        model.setSeason(Season.SUMMER)
        assertEquals(1 to 5, model.now.year to model.now.draft.plantDay)
        model.setSeason(Season.SPRING)
        assertEquals(2, model.now.year)
        farm.value = storedFarm(id = 2, day = 7, season = Season.FALL)
        assertEquals(emptyList<PlantingLine>(), model.now.lines)
        assertEquals(Season.FALL, model.now.season)
        assertEquals(7, model.now.draft.plantDay)
        assertEquals(2L, model.now.farmId)
        model.add("Pumpkin", 1, 7)
        model.commitNow()
        assertEquals(listOf(2L), committedFarms)
    }

    /** iOS `Int(x.rounded())` on each line's money: eight Iridium Cranberry plants from Fall 1. */
    @Test
    fun aLinesGoldIsRoundedToTheNearestWholeGold() {
        val model = model(FarmDate(1, Season.FALL, 1))
        model.setQuality(CropQuality.IRIDIUM)
        model.add("Cranberries", 8, 1)
        assertEquals(12_667, model.now.totalRevenue)
        assertEquals(10_747, model.now.totalProfit)
    }
}
