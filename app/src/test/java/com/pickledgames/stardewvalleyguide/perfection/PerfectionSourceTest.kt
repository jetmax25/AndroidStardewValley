package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.checklists.cooking.CookingModel
import com.pickledgames.stardewvalleyguide.checklists.cooking.Dish
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-318: [PerfectionSource] follows the current farm, recomputes on a write, and writes the trackers there. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionSourceTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("perfection-source-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val source = runBlocking {
        switchFarm(farmA)
        PerfectionSource.load(guideData, store, room.scope())
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun switchFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private suspend fun summaryWhere(test: (PerfectionSummary) -> Boolean): PerfectionSummary =
        withTimeout(10_000) { source.summary.first { it != null && test(it) }!! }

    private fun PerfectionSummary.count(kind: PerfectionCategoryKind) = progress(kind)?.count

    /** iOS `testGreatFriendsReadsTheCurrentFarmsHearts`: a farm switch reads the other farm's hearts. */
    @Test
    fun greatFriendsReadsTheCurrentFarmsHearts() = runBlocking {
        store.setValue(farmA, TrackerDomains.FRIENDSHIP_HEARTS, "Abigail", 10)
        summaryWhere { it.count(PerfectionCategoryKind.GREAT_FRIENDS)?.completed == 1 }
        switchFarm(farmB)
        val onB = summaryWhere { it.count(PerfectionCategoryKind.GREAT_FRIENDS)?.completed == 0 }
        assertEquals(ProgressCount(0, 34), onB.count(PerfectionCategoryKind.GREAT_FRIENDS))
    }

    /** iOS `testScreenReloadsSummaryOnFarmUpdate`: the shared summary re-emits when a dish is cooked. */
    @Test
    fun screenReloadsSummaryOnFarmUpdate() = runBlocking {
        summaryWhere { it.count(PerfectionCategoryKind.COOKING_RECIPES)?.completed == 0 }
        val dish = Dish.of(CookingModel.dishRows(guideData).first(), isCompleted = false).entityId
        store.toggleCompleted(farmA, TrackerDomains.COOKED_DISHES, dish)
        summaryWhere { it.count(PerfectionCategoryKind.COOKING_RECIPES)?.completed == 1 }
        Unit
    }

    /** The trackers write the current farm, and the list flows and the summary read it back. */
    @Test
    fun theTogglesWriteTheCurrentFarm() = runBlocking {
        withTimeout(10_000) { source.farm.first { it?.id == farmA } }
        source.toggleStardrop("mines-floor-100")
        source.toggleShipped("parsnip")
        assertTrue(StardropProgress(store, farmA).handTickedIds().first().contains("mines-floor-100"))
        assertEquals(setOf("parsnip"), source.shippedIds().first())
        assertTrue(source.stardropStatuses().first().getValue("mines-floor-100").handTicked)
        val summary = summaryWhere { it.count(PerfectionCategoryKind.PRODUCE_SHIPPED)?.completed == 1 }
        assertEquals(ProgressCount(1, 7), summary.count(PerfectionCategoryKind.STARDROPS))

        switchFarm(farmB)
        withTimeout(10_000) { source.farm.first { it?.id == farmB } }
        source.toggleShipped("parsnip")
        assertEquals(setOf("parsnip"), ShippedProgress(store, farmB).shippedIds().first())
        assertEquals("farm A's tick stays", setOf("parsnip"), ShippedProgress(store, farmA).shippedIds().first())
        assertEquals(emptySet<String>(), StardropProgress(store, farmB).handTickedIds().first())
    }

    /**
     * BACKLOG 11.0.1 (ASV-448, "Match iOS"): the Community Center row counts the standard set whatever the Remixed
     * Bundles setting, so turning it on neither recounts the row nor rebuilds the summary: a remixed-only bundle
     * ticked whole still counts nothing, and the summary is the same instance.
     */
    @Test
    fun turningRemixedBundlesOn_keepsCountingTheStandardSet() = runBlocking {
        val farm = store.farms().first().single { it.id == farmA }
        val remixedFarm = farm.copy(context = farm.context.copy(remixedBundles = true))
        val cc = CommunityCenterRooms(store, guideData)
        val adventurers = cc.rooms(remixedFarm).first().flatMap { it.bundles }.single { it.bundleId == "remixed-adventurers-bundle" }
        adventurers.items.forEach { cc.toggle(remixedFarm, it) }
        val before = summaryWhere { it.goal(PerfectionText.COMMUNITY_CENTER_BUNDLES)?.count == ProgressCount(0, 31) }

        store.updateContext(farmA) { it.copy(remixedBundles = true) }
        withTimeout(10_000) { source.farm.first { it?.context?.remixedBundles == true } }
        settle()
        assertSame(before, source.summary.first())
        assertEquals(ProgressCount(0, 31), source.summary.first()?.goal(PerfectionText.COMMUNITY_CENTER_BUNDLES)?.count)
    }

    /**
     * ASV-448 (BACKLOG 11.9.4, sprint-6a LANES rule 3): a day change on the same farm does not rebuild the summary. The
     * source is keyed on the farm id, so advancing the day re-emits [PerfectionSource.farm] but the summary flow emits
     * nothing new and keeps the same instance. (Keyed on the whole farm, the day change re-subscribes the calculator
     * and a second, equal summary is emitted.)
     */
    @Test
    fun aDayChange_doesNotRebuildTheSummary() = runBlocking {
        val first = summaryWhere { true }
        val emitted = mutableListOf<PerfectionSummary?>()
        val watcher = room.scope().launch { source.summary.collect { emitted += it } }
        settle()
        val before = emitted.size

        store.advanceDay(farmA)
        withTimeout(10_000) { source.farm.first { it?.id == farmA && it.context.day == 2 } }
        settle()

        assertEquals("the summary emitted again on a day change", before, emitted.size)
        assertSame(first, source.summary.first())
        watcher.cancel()
    }

    /** Lets every query Room was handed run, and what they emit reach the collectors (Room's one thread, twice). */
    private suspend fun settle() {
        repeat(3) { withContext(room.io) {} }
    }
}
