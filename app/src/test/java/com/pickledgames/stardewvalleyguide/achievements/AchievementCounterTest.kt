package com.pickledgames.stardewvalleyguide.achievements

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.crafting.CraftingProgress
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCounting
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * [AchievementCounter] (ASV-310) over the bundled tables and a Room in-memory [FarmStore]: iOS
 * `AppShellAchievementProgress` (`AchievementProgressProvider.swift:27-43` at `034ccf35`), plus the two ASV-309 review
 * amendments (an empty table reads 0; crafted counts every ticked recipe). Writes go through the checklists' own
 * domains and ids.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AchievementCounterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("achievement-counter-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, Dispatchers.Unconfined)
    private val guideData = GuideDataTestFiles.guideData()
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val counter = AchievementCounter(store, guideData)

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private suspend fun count(kind: AchievementMetricKind, counter: AchievementCounter = this.counter) =
        counter.count(farmId, kind).first()

    @Test
    fun aFreshFarmCountsZeroForTheFiveCountedKindsAndNothingForTheRest() = runBlocking {
        val counted = setOf(
            AchievementMetricKind.FISH_SPECIES, AchievementMetricKind.DISHES_COOKED,
            AchievementMetricKind.MUSEUM_DONATIONS, AchievementMetricKind.CRAFTED_ITEMS,
            AchievementMetricKind.SKILLS_MAXED,
        )
        for (kind in AchievementMetricKind.entries) {
            if (kind in counted) assertEquals(kind.raw, 0, count(kind)) else assertNull(kind.raw, count(kind))
        }
    }

    @Test
    fun fishDishesAndMuseumAreThePerfectionCounts() = runBlocking {
        store.toggleCompleted(farmId, TrackerDomains.FISH, PUFFERFISH)
        // A fish Perfection leaves out does not count here either.
        store.toggleCompleted(farmId, TrackerDomains.FISH, SON_OF_CRIMSONFISH)
        val dish = Dish.of(CookingModel.dishRows(guideData).first(), isCompleted = false).entityId
        store.toggleCompleted(farmId, TrackerDomains.COOKED_DISHES, dish)
        val museum = guideData.museum().rows
        store.toggleCompleted(farmId, TrackerDomains.MUSEUM, museum.first { it.kind == "mineral" }.id)
        store.toggleCompleted(farmId, TrackerDomains.MUSEUM, museum.first { it.kind == "lostBook" }.id)

        val perfection = PerfectionCounting(store, guideData)
        assertEquals(1, count(AchievementMetricKind.FISH_SPECIES))
        assertEquals(perfection.fishCaught(farmId).first()?.completed, count(AchievementMetricKind.FISH_SPECIES))
        assertEquals(1, count(AchievementMetricKind.DISHES_COOKED))
        assertEquals(1, count(AchievementMetricKind.MUSEUM_DONATIONS))
    }

    /** Amendment (ASV-309 review): iOS reads `completedIds(.crafting).count`, every ticked recipe. */
    @Test
    fun craftedCountsEveryTickedRecipeIncludingOnesPerfectionLeavesOut() = runBlocking {
        val recipes = guideData.craftingRecipes().rows
        val progress = CraftingProgress(store, farmId)
        progress.setCrafted(recipes.first { it.countsForPerfection }.id, true)
        progress.setCrafted(recipes.first { !it.countsForPerfection }.id, true)
        // Learned is not crafted.
        progress.setLearned(recipes.last { it.countsForPerfection }.id, true)

        assertEquals(2, count(AchievementMetricKind.CRAFTED_ITEMS))
        assertEquals(1, PerfectionCounting(store, guideData).craftedRecipes(farmId).first()?.completed)
    }

    /** Amendment (ASV-309 review): an empty table is 0 for Achievements, where Perfection has no count. */
    @Test
    fun anEmptyTableCountsZeroNotNothing() = runBlocking {
        val empty = AchievementCounter(store, emptyTables("Fish", "Museum"))
        assertEquals(0, count(AchievementMetricKind.FISH_SPECIES, empty))
        assertEquals(0, count(AchievementMetricKind.MUSEUM_DONATIONS, empty))
        assertNull(PerfectionCounting(store, emptyTables("Fish")).fishCaught(farmId).first())
    }

    @Test
    fun skillsMaxedCountsTheTablesSkillsStoredAt10() = runBlocking {
        store.setValue(farmId, AchievementCounter.SKILL_LEVEL_DOMAIN, "farming", 10)
        store.setValue(farmId, AchievementCounter.SKILL_LEVEL_DOMAIN, "mining", 9)
        // Not a skill in the table.
        store.setValue(farmId, AchievementCounter.SKILL_LEVEL_DOMAIN, "luck", 10)
        assertEquals(1, count(AchievementMetricKind.SKILLS_MAXED))
        store.setValue(farmId, AchievementCounter.SKILL_LEVEL_DOMAIN, "combat", 10)
        assertEquals(2, count(AchievementMetricKind.SKILLS_MAXED))
    }

    @Test
    fun anotherPlayersCountsAreNotTheHosts() = runBlocking {
        store.toggleCompleted(farmId, TrackerDomains.FISH, PUFFERFISH, playerId = FARMHAND)
        CraftingProgress(store, farmId, FARMHAND).setCrafted(guideData.craftingRecipes().rows.first().id, true)
        assertEquals(0, count(AchievementMetricKind.FISH_SPECIES))
        assertEquals(0, count(AchievementMetricKind.CRAFTED_ITEMS))
        val farmhand = AchievementCounter(store, guideData, FARMHAND)
        assertEquals(1, count(AchievementMetricKind.FISH_SPECIES, farmhand))
        assertEquals(1, count(AchievementMetricKind.CRAFTED_ITEMS, farmhand))
    }

    @Test
    fun theAchievementDomainIsPerPlayer() {
        assertEquals("achievement", AchievementsDomains.ACHIEVEMENT)
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(AchievementsDomains.ACHIEVEMENT))
    }

    /** The bundled tables with [names] replaced by tables of no rows. */
    private fun emptyTables(vararg names: String): GuideData = GuideData(GuideDataSource { path ->
        val name = path.removeSuffix(".json")
        if (name in names) {
            """{"table": "$name", "schemaVersion": 1, "contentVersion": 8, "gameVersion": "1.6.15",
                "generatedBy": "fixture", "rows": []}""".byteInputStream()
        } else {
            File(GuideDataTestFiles.assetsDir, path).inputStream()
        }
    })

    private companion object {
        const val PUFFERFISH = "(O)128"
        const val SON_OF_CRIMSONFISH = "(O)898"
        const val FARMHAND = "farmhand"
    }
}
