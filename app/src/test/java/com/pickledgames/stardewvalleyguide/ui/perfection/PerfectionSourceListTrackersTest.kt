package com.pickledgames.stardewvalleyguide.ui.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListData
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListState
import com.pickledgames.stardewvalleyguide.perfection.PerfectionSource
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.perfection.ShippingListModel
import com.pickledgames.stardewvalleyguide.perfection.StardropsListModel
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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

/**
 * ASV-321's adapter ([PerfectionSourceListTrackers], built by [PerfectionSourceListTrackers.create] exactly as the
 * group's holder builds it) under ASV-319's list models, over a real [PerfectionSource] and an in-memory Room
 * ([RoomTestDb], A15): the double taps of PR #174 run through the real adapter, not a stand-in (amendment (b)).
 *
 * Each double tap must leave the row unticked once. It fails without [com.pickledgames.stardewvalleyguide.perfection
 * .PerfectionListModels]' lock (both guards read "ticked", so the second tap re-ticks), and it fails when the adapter's
 * `snapshot()` reads the shared `snapshots()` replay instead of a fresh read (the second guard still sees the first
 * tap's row as ticked): the ASV-321 close-out records both throwaway runs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionSourceListTrackersTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val farmDao = room.db.getFarmDao()
    private val preferences = context.getSharedPreferences("perfection-adapter-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("perfection-adapter-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val data = runBlocking { PerfectionListData.load(guideData) }
    private val farmId = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val scope = room.scope()

    init {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, farmId).commit()
        runBlocking { store.updateContext(farmId, FarmContext(day = 1, season = Season.SPRING, gingerIslandUnlocked = false)) }
    }

    private val source = PerfectionSource.forCurrentFarm(
        runBlocking { PerfectionData.load(guideData) }, store, guideData, scope, ProgressScope.HOST,
    )
    private val trackers = PerfectionSourceListTrackers.create(source, store, guideData, scope, ProgressScope.HOST)

    @After
    fun close() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    private fun <R : TrackerRow> StateFlow<PerfectionListState<R>>.await(
        predicate: (PerfectionListState<R>) -> Boolean,
    ): PerfectionListState<R> = runBlocking { withTimeout(TIMEOUT) { first { it.isLoaded && predicate(it) } } }

    private fun isTicked(domain: String, id: String): Boolean =
        trackerDao.allRows(farmId).any { it.domain == domain && it.entityId == id && it.completed }

    /**
     * A hand-ticked Fair stardrop on Spring 1 has a box only because it is ticked. Two taps at once untick it once: the
     * second tap's guard reads the first one's write afresh and finds no box.
     */
    @Test
    fun aDoubleTapOnATickedFairStardropBeforeTheFair_unticksItOnce() = runBlocking {
        store.setCompleted(farmId, PerfectionTrackers.STARDROP, FAIR, true)
        val list = StardropsListModel(data, trackers, displayOptions, scope)
        val ticked = list.state.await { s -> s.row(FAIR)?.isCompleted == true }.row(FAIR)!!
        assertTrue("a ticked row keeps its box", ticked.isToggleable)

        coroutineScope {
            launch { list.toggle(FAIR) }
            launch { list.toggle(FAIR) }
        }

        assertFalse("the second tap re-ticked a box-less row", isTicked(PerfectionTrackers.STARDROP, FAIR))
        val row = list.state.await { s -> s.row(FAIR)?.isCompleted == false }.row(FAIR)!!
        assertFalse("before the Fair, unticked, it has no box", row.isToggleable)
    }

    /** The same for a shipped island-only row on a farm without Ginger Island (its box is `shipped ∨ …`). */
    @Test
    fun aDoubleTapOnAShippedIslandOnlyRowWithoutTheIsland_unshipsItOnce() = runBlocking {
        store.setCompleted(farmId, PerfectionTrackers.SHIPPED, GINGER, true)
        val list = ShippingListModel(data, trackers, displayOptions, scope)
        val shipped = list.state.await { s -> s.row(GINGER)?.isCompleted == true }.row(GINGER)!!
        assertTrue("a shipped row keeps its box", shipped.isToggleable)

        coroutineScope {
            launch { list.toggle(GINGER) }
            launch { list.toggle(GINGER) }
        }

        assertFalse("the second tap re-shipped a box-less row", isTicked(PerfectionTrackers.SHIPPED, GINGER))
        val row = list.state.await { s -> s.row(GINGER)?.isCompleted == false }.row(GINGER)!!
        assertFalse("without the island, unshipped, it has no box", row.isToggleable)
    }

    /** One tick through the adapter lands on the source's farm and shows in the source's own count. */
    @Test
    fun aTickThroughTheAdapter_isTheSourcesWrite() = runBlocking {
        val list = StardropsListModel(data, trackers, displayOptions, scope)
        list.state.await { s -> s.row(CANNOLI)?.isToggleable == true }
        list.toggle(CANNOLI)
        assertTrue(isTicked(PerfectionTrackers.STARDROP, CANNOLI))
        val statuses = withTimeout(TIMEOUT) { source.stardropStatuses().first { it[CANNOLI]?.done == true } }
        assertEquals(true, statuses[CANNOLI]?.handTicked)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val FAIR = "stardew-valley-fair"
        const val GINGER = "ginger"
        const val CANNOLI = "old-master-cannoli"
    }
}
