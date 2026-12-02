package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [PerfectionCounting] and [ProgressCount] (ASV-309) over the bundled `Fish.json`, `Recipes.json`, `Museum.json` and
 * `CraftingRecipes.json` and a Room in-memory [FarmStore]. Ports iOS `PerfectionCalculatorTests` (fish exclusion) and
 * `PerfectionProgressTests` ("legendaries excluded", `counted`, the whole-percent epsilon) at `034ccf35`. Writes go
 * through the checklists' own write paths, so a count that read a key differently from its checklist would fail here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionCountingTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("perfection-counting-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val counting = PerfectionCounting(store, guideData)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private suspend fun fish() = counting.fishCaught(farmId).first()
    private suspend fun dishes() = counting.dishesCooked(farmId).first()
    private suspend fun museum() = counting.museumDonations(farmId).first()
    private suspend fun crafted() = counting.craftedRecipes(farmId).first()

    // Ticket criteria

    @Test
    fun aFreshFarmReadsFish0Of72Dishes0Of81Museum0Of95Crafted0Of149() = runBlocking {
        assertEquals(ProgressCount(0, 72), fish())
        assertEquals(ProgressCount(0, 81), dishes())
        assertEquals(ProgressCount(0, 95), museum())
        assertEquals(ProgressCount(0, 149), crafted())
    }

    @Test
    fun catchingSonOfCrimsonfishChangesNothingAndPufferfishCounts() = runBlocking {
        assertEquals("Son of Crimsonfish", guideData.fish().rows.single { it.id == SON_OF_CRIMSONFISH }.name)
        assertEquals("Pufferfish", guideData.fish().rows.single { it.id == PUFFERFISH }.name)

        store.toggleCompleted(farmId, TrackerDomains.FISH, SON_OF_CRIMSONFISH)
        assertEquals(ProgressCount(0, 72), fish())

        store.toggleCompleted(farmId, TrackerDomains.FISH, PUFFERFISH)
        assertEquals(ProgressCount(1, 72), fish())
    }

    @Test
    fun theFiveExtendedFamilyFishAreLeftOutByName() = runBlocking {
        val rows = guideData.fish().rows
        assertEquals(77, rows.size)
        val excluded = PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION
        assertEquals(excluded, rows.map { it.name }.filter { it in excluded }.toSet())
        for (row in rows.filter { it.name in PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION }) {
            store.setCompleted(farmId, TrackerDomains.FISH, row.id, true)
        }
        assertEquals(ProgressCount(0, 72), fish())
    }

    @Test
    fun aLostBookDonationDoesNotCountAndAMineralDoes() = runBlocking {
        val farm = store.farms().first().single { it.id == farmId }
        val model = MuseumModel(store, guideData)
        val rows = guideData.museum().rows
        val lostBook = rows.first { it.kind == "lostBook" }.id
        val mineral = rows.first { it.kind == "mineral" }.id

        model.toggle(farm, lostBook)
        assertEquals(ProgressCount(0, 95), museum())

        model.toggle(farm, mineral)
        assertEquals(ProgressCount(1, 95), museum())
    }

    @Test
    fun cookingADishThroughTheCookingModelCountsIt() = runBlocking {
        val farm = store.farms().first().single { it.id == farmId }
        val model = CookingModel(store, guideData, ListDisplayOptionsStore(preferences))
        val dish = model.state(farm).first().all.first()

        model.toggle(farm, dish)
        assertEquals(ProgressCount(1, 81), dishes())
    }

    @Test
    fun craftingACountingRecipeCountsAndLearningOneDoesNot() = runBlocking {
        val progress = CraftingProgress(store, farmId)
        val recipe = guideData.craftingRecipes().rows.first { it.countsForPerfection }.id

        progress.setLearned(recipe, true)
        assertEquals(ProgressCount(0, 149), crafted())

        progress.setCrafted(recipe, true)
        assertEquals(ProgressCount(1, 149), crafted())
    }

    @Test
    fun anotherPlayersCraftingIsNotTheHostsCount() = runBlocking {
        val recipe = guideData.craftingRecipes().rows.first { it.countsForPerfection }.id
        CraftingProgress(store, farmId, playerId = "farmhand").setCrafted(recipe, true)

        assertEquals(ProgressCount(0, 149), crafted())
        assertEquals(ProgressCount(1, 149), PerfectionCounting(store, guideData, "farmhand").craftedRecipes(farmId).first())
    }

    @Test
    fun countedOfZeroIsNull() {
        assertNull(ProgressCount.counted(0, 0))
        assertEquals(ProgressCount(0, 3), ProgressCount.counted(0, 3))
    }

    @Test
    fun wholePercentFloorsWithTheEpsilon() {
        assertEquals(30, ProgressCount.wholePercent(0.29999999999))
        assertEquals(29, ProgressCount.wholePercent(0.29))
        assertEquals(98, ProgressCount(71, 72).wholePercent)
        assertEquals(100, ProgressCount(72, 72).wholePercent)
    }

    @Test
    fun isCompleteOnlyWhenEverythingIsDone() {
        assertFalse(ProgressCount(71, 72).isComplete)
        assertTrue(ProgressCount(72, 72).isComplete)
        assertFalse(ProgressCount(0, 0).isComplete)
        assertEquals(0.0, ProgressCount(0, 0).fraction, 0.0)
    }

    private companion object {
        const val SON_OF_CRIMSONFISH = "(O)898"
        const val PUFFERFISH = "(O)128"
    }
}
