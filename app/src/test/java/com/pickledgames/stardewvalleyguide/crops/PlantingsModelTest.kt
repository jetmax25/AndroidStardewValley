package com.pickledgames.stardewvalleyguide.crops

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmDate
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farmcalc.FarmCalcCatalog
import com.pickledgames.stardewvalleyguide.farmcalc.FarmLocation
import com.pickledgames.stardewvalleyguide.guidedata.CropRow
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-424: [PlantingsModel] over a Room [FarmStore] and the bundled tables (`Crops.json`, FarmCalc's catalog). It ports
 * iOS `CropsPlanningTests.testReadyTodayArrivesWithTheFarmsDate`, `testARegrowingPlantingShowsItsNextRegrowAndAnOutdoor
 * OneEndsWithItsSeason` and `testAHarvestedOneShotIsHiddenByHideCompleted` (`Packages/CropsFeature/Tests/
 * CropsFeatureTests/` at `034ccf35`) with the real Cauliflower (`(O)190`, 12 days; 10 with Speed-Gro `(O)465`) and Green
 * Bean (`(O)188`, 10 days, regrows every 3), then every status string once, the sorts, the search, and the Harvested
 * toggle's lock.
 *
 * Every write is awaited to its stored end state before the test ends, every `runBlocking` is under [withTimeout], and
 * [waitForTheLock] holds the test until the plantings lock of its farm is free (store writes hold process-wide locks).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PlantingsModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val crops: List<CropRow> = timed { guideData.crops().rows }
    private val catalog: FarmCalcCatalog = timed { FarmCalcCatalog.load(guideData) }
    private val preferences = context.getSharedPreferences("plantings-model-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listOptions = context.getSharedPreferences("plantings-model-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val plantings = PlantingsStore(store)
    private val farms = mutableListOf<Long>()

    @After
    fun waitForTheLock() {
        timed { farms.forEach { PlantingsStore.lockFor(it).withLock { } } }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    /** A farm on [season] [day], year 1: the current farm. */
    private fun farm(day: Int = 1, season: Season = Season.SPRING): Long = timed {
        val id = store.createFarm("Pelican", FarmType.Standard)
        store.updateContext(id) { it.copy(day = day, season = season, year = 1) }
        id
    }.also { farms += it }

    private fun model() = PlantingsModel(store, crops, catalog, ListDisplayOptionsStore(listOptions), room.scope(Dispatchers.Default))

    /** iOS `addPlanting()`: a planting on [plantedOn], stored and awaited. */
    private fun add(
        farmId: Long,
        cropItemId: String = CAULIFLOWER,
        fertilizerId: String? = null,
        quantity: Int? = 1,
        plantedOn: FarmDate = FarmDate(1, Season.SPRING, 1),
        location: FarmLocation = FarmLocation.OUTDOOR,
    ): Planting {
        val planting = Planting(
            id = Planting.newId(),
            cropItemId = cropItemId,
            plantedOn = Planting.PlantedOn(plantedOn),
            modifiers = Planting.Modifiers(fertilizerId, agriculturist = false, paddyNearWater = false),
            location = location.raw,
            quantity = quantity,
        )
        timed { plantings.add(farmId, planting) }
        return planting
    }

    /** The model's state once [check] holds (or the last one, failing, after [TIMEOUT]). */
    private fun PlantingsModel.until(check: (PlantingsState) -> Boolean): PlantingsState =
        timed { state.first { it.isLoaded && check(it) } }

    private fun PlantingsModel.statuses(expected: List<String>): List<String> =
        until { s -> s.rows.map { it.status } == expected }.rows.map { it.status }

    private fun advanceDays(farmId: Long, days: Int) = timed { repeat(days) { store.advanceDay(farmId) } }

    // iOS CropsPlanningTests

    /** Cauliflower with Speed-Gro on Spring 1: ready on Spring 11. Next day moves the list. */
    @Test
    fun testReadyTodayArrivesWithTheFarmsDate() {
        val farmId = farm()
        add(farmId, fertilizerId = SPEED_GRO)
        val list = model()
        assertEquals(listOf("Ready in 10 days"), list.statuses(listOf("Ready in 10 days")))
        advanceDays(farmId, 9)
        assertEquals(listOf("Ready in 1 day"), list.statuses(listOf("Ready in 1 day")))
        advanceDays(farmId, 1)
        assertEquals(11, timed { store.currentFarm().first()!!.context.day })
        assertEquals("the farm's date repainted it", listOf("Ready today"), list.statuses(listOf("Ready today")))
    }

    @Test
    fun testARegrowingPlantingShowsItsNextRegrowAndAnOutdoorOneEndsWithItsSeason() {
        val farmId = farm()
        add(farmId, cropItemId = GREEN_BEAN)
        val list = model()
        advanceDays(farmId, 11)
        val row = list.until { s -> s.rows.firstOrNull()?.status?.startsWith("Next regrow") == true }.rows.first()
        assertEquals("Next regrow: Spring 14, year 1 (in 2 days)", row.status)
        assertFalse("a regrowing planting has no box", row.canMarkHarvested)
        timed { store.updateContext(farmId) { it.copy(day = 1, season = Season.SUMMER) } }
        assertEquals(listOf("Season over"), list.statuses(listOf("Season over")))
    }

    @Test
    fun testAHarvestedOneShotIsHiddenByHideCompleted() {
        val farmId = farm()
        add(farmId)
        val list = model()
        val id = list.until { it.rows.isNotEmpty() }.rows.first().id
        assertFalse("hide-completed is the default", list.menu.options.value.showCompleted)
        assertEquals(true, timed { list.toggleHarvested(id) })
        assertTrue(timed { plantings.isHarvested(farmId, id).first() })
        val hidden = list.until { it.rows.isEmpty() }
        assertEquals(ListEmptyState.AllDone, hidden.emptyState)
        assertFalse(hidden.hasNone)
        list.menu.update { it.copy(showCompleted = true) }
        assertEquals(listOf("Harvested"), list.statuses(listOf("Harvested")))
        timed { list.remove(id) }
        val none = list.until { it.hasNone }
        assertEquals(emptyList<PlantingRow>(), none.rows)
        assertNull("none yet is the message row, not an empty state", none.emptyState)
    }

    // The rest of iOS's statuses, each once

    @Test
    fun eachStatusStringReadsOnce() {
        val today = FarmDate(14, Season.SPRING, 1)
        val cauliflower = crop(CAULIFLOWER)
        val bean = crop(GREEN_BEAN)
        fun status(crop: CropRow, plantedOn: FarmDate, harvested: Boolean = false, on: FarmDate = today) =
            PlantingsModel.row(crop, planting(crop.itemId, plantedOn), harvested, on, catalog).status
        assertEquals("Ready in 12 days", status(cauliflower, FarmDate(1, Season.SPRING, 1), on = FarmDate(1, Season.SPRING, 1)))
        assertEquals("Ready in 1 day", status(cauliflower, FarmDate(3, Season.SPRING, 1)))
        assertEquals("Ready today", status(cauliflower, FarmDate(2, Season.SPRING, 1)))
        assertEquals("Ready to harvest", status(cauliflower, FarmDate(1, Season.SPRING, 1)))
        assertEquals("Harvested", status(cauliflower, FarmDate(1, Season.SPRING, 1), harvested = true))
        assertEquals("Season over", status(cauliflower, FarmDate(1, Season.SPRING, 1), on = FarmDate(1, Season.SUMMER, 1)))
        assertEquals("Next regrow: Spring 14, year 1 (in 2 days)", status(bean, FarmDate(1, Season.SPRING, 1), on = FarmDate(12, Season.SPRING, 1)))
        assertEquals("a regrowing crop's own first harvest", "Ready in 3 days",
            status(bean, FarmDate(1, Season.SPRING, 1), on = FarmDate(8, Season.SPRING, 1)))
        assertEquals("a regrowing crop is never Harvested", "Ready today",
            status(bean, FarmDate(1, Season.SPRING, 1), harvested = true, on = FarmDate(11, Season.SPRING, 1)))
        assertEquals("Cauliflower ×1, Ready in 12 days",
            PlantingsModel.row(cauliflower, planting(CAULIFLOWER, FarmDate(1, Season.SPRING, 1)), false, FarmDate(1, Season.SPRING, 1), catalog)
                .accessibilityLabel)
    }

    @Test
    fun theListIdAndWordsAreIos() {
        assertEquals("crops.plantings", PlantingsModel.LIST_ID)
        assertEquals("Search plantings", PlantingsText.PLACEHOLDER)
        assertEquals("My plantings", PlantingsText.SCREEN_TITLE)
        assertEquals("Next harvest", PlantingsText.NEXT_HARVEST_SORT_TITLE)
        assertEquals("Remove planting", PlantingsText.REMOVE_ACTION)
        assertEquals("No plantings yet. Add one from a crop's harvest calculator.", PlantingsText.NONE_YET)
        assertEquals(ListSort.IN_GAME, PlantingsModel.FALLBACK.sort)
        assertFalse(PlantingsModel.FALLBACK.showCompleted)
        assertEquals("Cauliflower", PlantingsText.title("Cauliflower", null))
    }

    /** Next harvest (soonest first, then the crop's name) or A–Z (the crop's name, then the id); the search is the name. */
    @Test
    fun theSortsAndTheSearch() {
        val farmId = farm(day = 5)
        add(farmId, cropItemId = CAULIFLOWER) // Spring 13: in 8 days
        add(farmId, cropItemId = GREEN_BEAN) // Spring 11: in 6 days
        add(farmId, cropItemId = CAULIFLOWER, plantedOn = FarmDate(2, Season.SPRING, 1)) // Spring 14: in 9 days
        val list = model()
        assertEquals(
            listOf("Ready in 6 days", "Ready in 8 days", "Ready in 9 days"),
            list.statuses(listOf("Ready in 6 days", "Ready in 8 days", "Ready in 9 days")),
        )
        list.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        val az = list.until { it.options.sort == ListSort.ALPHABETICAL }.rows
        assertEquals(listOf("Cauliflower", "Cauliflower", "Green Bean"), az.map { it.cropName })
        assertEquals(az.take(2).map { it.id }.sorted(), az.take(2).map { it.id })
        list.search.value = "bean"
        assertEquals(listOf("Green Bean ×1"), list.until { it.search == "bean" }.shownTitles)
        list.search.value = "melon"
        assertEquals(ListEmptyState.NoMatches, list.until { it.search == "melon" }.emptyState)
        list.resolve(ListEmptyState.NoMatches)
        assertEquals(3, list.until { it.search == "" }.rows.size)
    }

    /** A planting whose crop is not in `Crops.json` is not drawn, and its record stays; with no farm, none yet. */
    @Test
    fun anUnknownCropIsNotDrawnAndNoFarmReadsNoneYet() {
        val list = model()
        assertTrue(list.until { true }.hasNone)
        val farmId = farm()
        add(farmId, cropItemId = "(O)99999")
        add(farmId)
        assertEquals(listOf("Cauliflower ×1"), list.until { it.rows.isNotEmpty() }.shownTitles)
        assertEquals(2, timed { plantings.plantings(farmId).first() }.size)
    }

    /** The box acts only on a one-shot crop's live planting: a regrowing one, or a removed one, writes nothing. */
    @Test
    fun toggleHarvestedOnlyTicksALiveOneShotPlanting() {
        val farmId = farm()
        val bean = add(farmId, cropItemId = GREEN_BEAN)
        val cauliflower = add(farmId)
        val list = model()
        assertNull(timed { list.toggleHarvested(bean.id) })
        assertEquals(emptySet<String>(), timed { plantings.harvestedIds(farmId).first() })
        assertEquals(true, timed { list.toggleHarvested(cauliflower.id) })
        assertEquals(false, timed { list.toggleHarvested(cauliflower.id) })
        timed { list.remove(cauliflower.id) }
        assertNull(timed { list.toggleHarvested(cauliflower.id) })
        assertEquals(emptySet<String>(), timed { plantings.harvestedIds(farmId).first() })
        assertEquals("removing drops the index entry", listOf(bean.id), timed { plantings.plantings(farmId).first() }.map { it.id })
    }

    /**
     * The lock (LANES rule 2): two writers tick one planting's box at once on two real threads. A Room query callback
     * holds each fresh domain read inside [PlantingsStore.toggleHarvested] until both writers have read
     * (`HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`). Under the per-farm lock the second toggle
     * reads only after the first wrote, so two toggles end where they began (not harvested). Without the lock both read
     * "not harvested" and both write "harvested".
     *
     * Its own database (two threads, a query callback) and `io` = [Dispatchers.IO], never [RoomTestDb.io] (one thread,
     * which would queue the second writer behind the first). The gate is armed only once the planting is stored.
     */
    @Test
    fun twoTogglesOnTwoThreadsEndWhereTheyBegan() {
        val armed = AtomicBoolean(false)
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (armed.get() && sql.startsWith(DOMAIN_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        fun racingStore() = PlantingsStore(FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO))
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            farms += racingFarm
            val planting = planting(CAULIFLOWER, FarmDate(1, Season.SPRING, 1))
            timed { racingStore().add(racingFarm, planting) }
            armed.set(true)
            // One store per writer, as two screens on two tabs: they share only the process-wide lock.
            val calls = List(2) {
                val writer = racingStore()
                pool.submit { runBlocking(Dispatchers.IO) { withTimeout(TIMEOUT) { writer.toggleHarvested(racingFarm, planting.id) } } }
            }
            calls.forEach { it.get(20, TimeUnit.SECONDS) }
            assertFalse(
                "two toggles end where they began",
                timed { racingStore().isHarvested(racingFarm, planting.id).first() },
            )
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    private fun crop(itemId: String): CropRow = crops.first { it.itemId == itemId }

    private fun planting(cropItemId: String, plantedOn: FarmDate) = Planting(
        id = Planting.newId(),
        cropItemId = cropItemId,
        plantedOn = Planting.PlantedOn(plantedOn),
        modifiers = Planting.Modifiers(null, agriculturist = false, paddyNearWater = false),
        location = FarmLocation.OUTDOOR.raw,
        quantity = 1,
    )

    private companion object {
        const val TIMEOUT = 10_000L
        const val CAULIFLOWER = "(O)190"
        const val GREEN_BEAN = "(O)188"
        const val SPEED_GRO = "(O)465"

        /** `TrackerProgressDao.observeDomain`, the fresh read inside [PlantingsStore.toggleHarvested]. */
        const val DOMAIN_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"
    }
}
