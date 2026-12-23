package com.pickledgames.stardewvalleyguide.planner

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.crops.CropsDomains
import com.pickledgames.stardewvalleyguide.crops.Planting
import com.pickledgames.stardewvalleyguide.crops.PlantingsStore
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.today.FarmTodayDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * ASV-614: iOS `CropPlanCommitTests.swift` at `034ccf35`: a committed plan's plantings come back through
 * [PlantingsStore], reach Today's crops ready, and are never a check-off; then the model's commit into the store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CropPlanCommitTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val preferences = context.getSharedPreferences("crop-plan-commit-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val plantings = PlantingsStore(store)
    private val planner: CropPlanner = timed { CropPlanner.load(guideData) }
    private val farms = mutableListOf<Long>()

    @After
    fun waitForTheLock() {
        timed { farms.forEach { PlantingsStore.lockFor(it).withLock { } } }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun farm(): StoredFarm = timed {
        val id = store.createFarm("Pelican", FarmType.Standard)
        farms += id
        store.currentFarm().first { it?.id == id }!!
    }

    private fun commit(farmId: Long, vararg lines: PlantingLine) = timed {
        CropPlanner.commitDrafts(plantings, farmId, planner.drafts(SeasonPlan(Season.SPRING, lines = lines.toList())))
    }

    private fun stored(farmId: Long): List<Planting> = timed { plantings.plantings(farmId).first() }

    private fun spring(day: Int) = FarmDate(day, Season.SPRING, 1)

    @Test
    fun thePlannersTablesComeFromTheTypedLoaderAndTheCatalog() {
        assertFalse(planner.crops.isEmpty())
        assertEquals(timed { guideData.crops().rows }, planner.crops)
        assertFalse(planner.catalog.fertilizers.isEmpty())
    }

    @Test
    fun committingAPlanWritesPlantingsThatPlantingsStoreReturns() {
        val farm = farm()
        commit(farm.id, PlantingLine(PARSNIP, 10, 1))

        val planting = stored(farm.id).single()
        assertEquals(PARSNIP, planting.cropItemId)
        assertEquals(spring(1), planting.plantedOn.date)
        assertEquals(10, planting.quantity)
        assertEquals(FarmLocation.OUTDOOR.raw, planting.location)
        assertEquals(Planting.Modifiers(null, agriculturist = false, paddyNearWater = false), planting.modifiers)
        UUID.fromString(planting.id)
        assertFalse(timed { plantings.isHarvested(farm.id, planting.id).first() })
    }

    @Test
    fun aReplantingLineCommitsOnePlantingPerPlantingDay() {
        val farm = farm()
        commit(farm.id, PlantingLine(PARSNIP, 10, 1, replant = true), PlantingLine(PARSNIP, 5, 26))
        val all = stored(farm.id)
        assertEquals(listOf(1, 5, 9, 13, 17, 21).map(::spring), all.map { it.plantedOn.date })
        assertEquals(6, all.map { it.id }.toSet().size)
    }

    @Test
    fun committingAPlanIsNotACheckOff() {
        val farm = farm()
        commit(farm.id, PlantingLine(PARSNIP, 10, 1, replant = true))
        assertEquals(6, stored(farm.id).size)
        assertTrue(timed { store.completedIds(farm.id, CropsDomains.PLANTINGS).first() }.isEmpty())
    }

    @Test
    fun committedPlantingsReachTodaysCropsReady() {
        val farm = farm()
        commit(farm.id, PlantingLine(PARSNIP, 10, 1))
        val today = FarmTodayDataSource(store, guideData, farm)
        assertTrue(timed { today.day(spring(4)).snapshot(900).cropsReady }.isEmpty())
        val ready = timed { today.day(spring(5)).snapshot(900).cropsReady }
        assertEquals(listOf("Parsnip"), ready.map { it.crop.name })
        assertEquals(10, ready.single().quantity)
    }

    @Test
    fun theModelsCommitLandsOnItsFarm() {
        val farm = farm()
        val model = SeasonPlanModel(
            farm = store.currentFarm(),
            isPro = MutableStateFlow(true),
            onShowPaywall = {},
            planner = planner,
            commitDrafts = { id, drafts -> CropPlanner.commitDrafts(plantings, id, drafts) },
            scope = room.scope(Dispatchers.Default),
        )
        timed { model.state.first { it.farmId == farm.id } }
        model.updateDraft { it.copy(cropItemId = PARSNIP, count = 4, plantDay = 2) }
        model.addDraft()
        timed { model.commit() }
        assertEquals(listOf(4 to spring(2)), stored(farm.id).map { it.quantity to it.plantedOn.date })
        assertEquals(
            "Added 1 planting to My plantings.",
            timed { model.state.first { it.committedText != null } }.committedText,
        )
    }

    private companion object {
        /** Items.json `(O)24`. */
        const val PARSNIP = "(O)24"
        const val TIMEOUT = 10_000L
    }
}
