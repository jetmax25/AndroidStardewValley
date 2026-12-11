package com.pickledgames.stardewvalleyguide.perfection

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerRow
import com.pickledgames.stardewvalleyguide.villagers.FriendshipProgress
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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

/**
 * [StardropsListModel] and [ShippingListModel] (ASV-319) over a Room in-memory [FarmStore] and the bundled tables:
 * the model cases of iOS `PerfectionScreenTests` (`Packages/PerfectionFeature/Tests/PerfectionFeatureTests/` at
 * `034ccf35`), ported by name. The trackers adapt the merged `PerfectionSource` (ASV-318) the way ASV-321 will:
 * its toggles 1:1 (it has no lock; the models' [PerfectionListModels.toggleLock] guards the box) and
 * [PerfectionListSnapshot.forCurrentFarm] for reads. iOS's museum and fish fakes are the bundled tables' rows ticked in the store.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PerfectionListModelsTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val trackerDao = room.db.getTrackerProgressDao()
    private val farmDao = room.db.getFarmDao()
    private val preferences = context.getSharedPreferences("perfection-lists-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("perfection-lists-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val store = FarmStore(farmDao, trackerDao, preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val bundled = runBlocking { PerfectionListData.load(guideData) }
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val scope = room.scope()

    init {
        selectFarm(farmA)
    }

    @After
    fun close() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    /** Every write that reached the trackers (iOS `WriteCountingTracker`). */
    private val writes = mutableListOf<String>()

    /**
     * The group's trackers as ASV-321 adapts `PerfectionSource`: the toggles delegate 1:1 to the merged source (no lock of
     * its own); reads are [PerfectionListSnapshot.forCurrentFarm].
     */
    private val source = PerfectionSource.forCurrentFarm(runBlocking { PerfectionData.load(guideData) }, store, guideData, scope)
    private val trackers = object : PerfectionListTrackers {
        override fun snapshots(): Flow<PerfectionListSnapshot> = PerfectionListSnapshot.forCurrentFarm(store, guideData)

        override suspend fun snapshot(): PerfectionListSnapshot = snapshots().first()

        override suspend fun toggleStardrop(id: String) {
            writes += "stardrop/$id"
            source.toggleStardrop(id)
        }

        override suspend fun toggleShipped(id: String) {
            writes += "shipped/$id"
            source.toggleShipped(id)
        }
    }

    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun stardropsList(data: PerfectionListData = bundled) = StardropsListModel(data, trackers, displayOptions, scope)

    private fun shippingList(data: PerfectionListData = bundled) = ShippingListModel(data, trackers, displayOptions, scope)

    private fun <R : TrackerRow> StateFlow<PerfectionListState<R>>.await(
        predicate: (PerfectionListState<R>) -> Boolean = { true },
    ): PerfectionListState<R> =
        runBlocking { withTimeout(10_000) { first { it.isLoaded && predicate(it) } } }

    private fun StardropsListModel.row(id: String, predicate: (StardropTrackerRow) -> Boolean = { true }) =
        state.await { s -> s.row(id)?.let(predicate) == true }.row(id)!!

    private fun setContext(season: Season, day: Int, island: Boolean = false, farm: Long = farmA) = runBlocking {
        store.updateContext(farm, FarmContext(day = day, season = season, gingerIslandUnlocked = island))
    }

    private fun isTicked(domain: String, id: String, farm: Long = farmA): Boolean =
        trackerDao.allRows(farm).any { it.domain == domain && it.entityId == id && it.completed }

    /** iOS `bed.donate(n)`: the first [count] museum rows Perfection counts, donated. */
    private fun donate(count: Int) = runBlocking {
        guideData.museum().rows
            .filter { row -> MuseumCategory.fromRaw(row.kind).let { it != null && it != MuseumCategory.LOST_BOOK } }
            .take(count).forEach { store.setCompleted(farmA, TrackerDomains.MUSEUM, it.id, true) }
    }

    /** iOS `bed.progress.markFish(fishNames)`: every fish Perfection counts, caught. */
    private fun catchEveryFish() = runBlocking {
        guideData.fish().rows.filter { it.name !in PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION }
            .forEach { store.setCompleted(farmA, TrackerDomains.FISH, it.id, true) }
    }

    private fun shipping(
        id: String,
        order: Int,
        itemId: String = id,
        seasons: List<Season> = emptyList(),
        islandOnly: Boolean = false,
    ) = ShippingRow(id, itemId, id.replaceFirstChar(Char::uppercaseChar), false, 1, order, seasons, islandOnly)

    // MARK: per farm

    /** iOS `testStardropAndShippedFlagsArePerFarm`. */
    @Test
    fun testStardropAndShippedFlagsArePerFarm() = runBlocking {
        val stardrops = stardropsList()
        val shipping = shippingList()
        stardrops.state.await()
        shipping.state.await()
        stardrops.toggle("mines-floor-100")
        shipping.toggle("parsnip")
        assertTrue(isTicked(PerfectionTrackers.STARDROP, "mines-floor-100"))
        assertTrue(isTicked(PerfectionTrackers.SHIPPED, "parsnip"))

        selectFarm(farmB)
        assertFalse(stardrops.row("mines-floor-100") { !it.isCompleted }.isCompleted)
        assertFalse(shipping.state.await { it.row("parsnip")?.isCompleted == false }.row("parsnip")!!.isCompleted)

        selectFarm(farmA)
        assertTrue(stardrops.row("mines-floor-100") { it.isCompleted }.isCompleted)
        assertTrue(shipping.state.await { it.row("parsnip")?.isCompleted == true }.row("parsnip")!!.isCompleted)
    }

    // MARK: doable now, one test per row class

    /** iOS `testAlwaysDoableStardropsHaveABoxOnAFreshFarm`; and the fresh farm's plank, "Stardrops, 0 of 7". */
    @Test
    fun testAlwaysDoableStardropsHaveABoxOnAFreshFarm() {
        val list = stardropsList()
        for (id in listOf("mines-floor-100", "old-master-cannoli", "museum-collection")) {
            val row = list.row(id)
            assertTrue(id, row.relevantNow)
            assertTrue(id, row.isToggleable)
        }
        assertEquals("Stardrops, 0 of 7", list.state.await().progress!!.accessibilityLabel)
    }

    /** iOS `testTheFairStardropWaitsForFall16Year1`. */
    @Test
    fun testTheFairStardropWaitsForFall16Year1() = runBlocking {
        val list = stardropsList()
        setContext(Season.FALL, 15)
        var row = list.row("stardew-valley-fair") { !it.relevantNow }
        assertFalse(row.relevantNow)
        assertFalse(row.isToggleable)
        list.toggle("stardew-valley-fair")
        assertFalse("a box-less row wrote", isTicked(PerfectionTrackers.STARDROP, "stardew-valley-fair"))
        setContext(Season.FALL, 16)
        row = list.row("stardew-valley-fair") { it.relevantNow }
        assertTrue(row.relevantNow)
        assertTrue(row.isToggleable)
    }

    /** iOS `testTheSpouseStardropNeedsASpouseOrRoommate`. */
    @Test
    fun testTheSpouseStardropNeedsASpouseOrRoommate() = runBlocking {
        val list = stardropsList()
        var row = list.row("spouse-or-roommate")
        assertFalse(row.relevantNow)
        assertFalse(row.isToggleable)
        FriendshipProgress(store, farmA) { ProgressScope.HOST }.setSpouse("Krobus")
        row = list.row("spouse-or-roommate") { it.relevantNow }
        assertTrue(row.relevantNow)
        assertTrue(row.isToggleable)
    }

    /** iOS `testKrobusStardropNeedsSixtyDonations`. */
    @Test
    fun testKrobusStardropNeedsSixtyDonations() {
        val list = stardropsList()
        donate(59)
        assertEquals(59, runBlocking { PerfectionCounting(store, guideData).museumDonations(farmA).first()!!.completed })
        var row = list.row("krobus")
        assertFalse(row.relevantNow)
        assertFalse(row.isToggleable)
        donate(60)
        row = list.row("krobus") { it.relevantNow }
        assertTrue(row.relevantNow)
        assertTrue(row.isToggleable)
    }

    /** iOS `testMasterAnglerNeedsGingerIsland`. */
    @Test
    fun testMasterAnglerNeedsGingerIsland() {
        val list = stardropsList()
        var row = list.row("master-angler")
        assertFalse(row.relevantNow)
        assertFalse(row.isToggleable)
        setContext(Season.SPRING, 1, island = true)
        row = list.row("master-angler") { it.relevantNow }
        assertTrue(row.relevantNow)
        assertTrue(row.isToggleable)
    }

    /** iOS `testATickedRowKeepsItsBoxWhenNotDoable`. */
    @Test
    fun testATickedRowKeepsItsBoxWhenNotDoable() = runBlocking {
        store.setCompleted(farmA, PerfectionTrackers.STARDROP, "stardew-valley-fair", true)
        val list = stardropsList()
        val row = list.row("stardew-valley-fair") { it.isCompleted }
        assertTrue(row.isCompleted)
        assertTrue(row.isToggleable)
        assertTrue(row.relevantNow)
        list.toggle("stardew-valley-fair")
        assertFalse(isTicked(PerfectionTrackers.STARDROP, "stardew-valley-fair"))
        assertFalse(list.row("stardew-valley-fair") { !it.isCompleted }.isCompleted)
    }

    /** iOS `testComputedStardropsAreDoneWithNoBox`. */
    @Test
    fun testComputedStardropsAreDoneWithNoBox() = runBlocking {
        donate(95)
        catchEveryFish()
        setContext(Season.SPRING, 1, island = true)
        val list = stardropsList()
        for (id in listOf("museum-collection", "master-angler")) {
            val row = list.row(id) { it.isCompleted }
            assertTrue(id, row.isCompleted)
            assertFalse("$id has an active box", row.isToggleable)
            assertEquals(PerfectionListModels.COMPUTED_BADGE, row.badge)
            assertEquals("Computed", row.badge)
            assertEquals("Done", row.trailingText)
            list.toggle(id)
            assertFalse("a computed row wrote", isTicked(PerfectionTrackers.STARDROP, id))
            assertTrue(list.row(id).isCompleted)
        }
        assertNull(list.row("krobus").badge)
    }

    /** iOS `testIslandOnlyShippingNeedsGingerIsland`. */
    @Test
    fun testIslandOnlyShippingNeedsGingerIsland() = runBlocking {
        val list = shippingList(bundled.copy(shipping = listOf(shipping("mango", 1, islandOnly = true))))
        var row = list.state.await().rows.single()
        assertFalse(row.relevantNow)
        assertFalse(row.isToggleable)
        list.toggle("mango")
        assertFalse(isTicked(PerfectionTrackers.SHIPPED, "mango"))
        setContext(Season.SPRING, 1, island = true)
        row = list.state.await { it.rows.single().relevantNow }.rows.single()
        assertTrue(row.relevantNow)
        assertTrue(row.isToggleable)
        assertEquals("Ginger Island", row.subtitle)
    }

    /** iOS `testSeasonalShippingFollowsItsSeasons`. */
    @Test
    fun testSeasonalShippingFollowsItsSeasons() {
        val data = bundled.copy(
            shipping = listOf(shipping("melon", 1, seasons = listOf(Season.SUMMER)), shipping("egg", 2)),
        )
        val list = shippingList(data)
        var state = list.state.await()
        assertEquals(listOf(false, true), state.rows.map { it.relevantNow })
        assertEquals(listOf(true, true), state.rows.map { it.isToggleable })
        assertEquals("Relevant now (default on) shows an out-of-season row", listOf("egg"), state.visibleRows.map { it.id })
        setContext(Season.SUMMER, 3)
        state = list.state.await { s -> s.rows.all { it.relevantNow } }
        assertEquals(listOf(true, true), state.rows.map { it.relevantNow })
        assertEquals("Summer", state.rows.first().subtitle)
    }

    // MARK: the box's lock

    /**
     * A hand-ticked Fair stardrop on Spring 1 has a box only because it is ticked. Two taps at once (`launchEdit` runs
     * each on its own) untick it once: the second tap's guard, inside [PerfectionListModels.toggleLock], reads the
     * first one's write and finds no box. Without the lock both guards read "ticked" and the second re-ticks it.
     */
    @Test
    fun aDoubleTapOnATickedFairStardropBeforeTheFairUnticksItOnce() = runBlocking {
        store.setCompleted(farmA, PerfectionTrackers.STARDROP, "stardew-valley-fair", true)
        val list = stardropsList()
        list.row("stardew-valley-fair") { it.isCompleted && it.isToggleable }
        coroutineScope {
            launch { list.toggle("stardew-valley-fair") }
            launch { list.toggle("stardew-valley-fair") }
        }
        assertFalse("the second tap re-ticked a box-less row", isTicked(PerfectionTrackers.STARDROP, "stardew-valley-fair"))
        assertEquals(listOf("stardrop/stardew-valley-fair"), writes)
        val row = list.row("stardew-valley-fair") { !it.isCompleted }
        assertFalse(row.isToggleable)
    }

    /** The same for a shipped island-only row on a farm without Ginger Island (its box is `done ∨ …`). */
    @Test
    fun aDoubleTapOnAShippedIslandOnlyRowWithoutTheIslandUnshipsItOnce() = runBlocking {
        store.setCompleted(farmA, PerfectionTrackers.SHIPPED, "mango", true)
        val list = shippingList(bundled.copy(shipping = listOf(shipping("mango", 1, islandOnly = true))))
        val shipped = list.state.await { it.rows.single().isCompleted }.rows.single()
        assertTrue("a shipped row keeps its box", shipped.isToggleable)
        assertTrue("a shipped row is relevant", shipped.relevantNow)
        coroutineScope {
            launch { list.toggle("mango") }
            launch { list.toggle("mango") }
        }
        assertFalse("the second tap re-shipped a box-less row", isTicked(PerfectionTrackers.SHIPPED, "mango"))
        assertEquals(listOf("shipped/mango"), writes)
        assertFalse(list.state.await { !it.rows.single().isCompleted }.rows.single().isToggleable)
    }

    /** iOS `testReadingWritesNothing`, the lists' half: building and reading both lists writes nothing; a box is the one write. */
    @Test
    fun testReadingWritesNothing() = runBlocking {
        donate(95)
        val stardrops = stardropsList()
        val shipping = shippingList()
        stardrops.row("museum-collection") { it.isCompleted }
        shipping.state.await()
        stardrops.toggle("museum-collection")
        assertEquals(emptyList<String>(), writes)
        assertTrue(trackerDao.allRows(farmA).none { it.domain == PerfectionTrackers.STARDROP || it.domain == PerfectionTrackers.SHIPPED })
        stardrops.toggle("mines-floor-100")
        assertEquals("a box is the one write", listOf("stardrop/mines-floor-100"), writes)
    }

    // MARK: lists: ids, links

    /** iOS `testListIDsAndPlaceholders`. */
    @Test
    fun testListIDsAndPlaceholders() {
        assertEquals("perfection.stardrops", StardropsListModel.LIST_ID)
        assertEquals("Search stardrops", StardropsListModel.PLACEHOLDER)
        assertEquals("perfection.shipping", ShippingListModel.LIST_ID)
        assertEquals("Search shipped items", ShippingListModel.PLACEHOLDER)
        assertEquals("relevantNow", TrackerListState.RELEVANT_NOW_EXTRA)
        assertEquals("Stardrops", StardropsListModel.SCREEN_TITLE)
        assertEquals("Shipping Collection", ShippingListModel.SCREEN_TITLE)
        assertEquals("Shipped", ShippingListModel.PROGRESS_TITLE)
    }

    /** iOS `testShippingRowsLinkOnlyItemsTheGraphHolds`. */
    @Test
    fun testShippingRowsLinkOnlyItemsTheGraphHolds() {
        val parsnip = ShippingRow("parsnip", "(O)24", "Parsnip", false, 1, 1, listOf(Season.SPRING), false)
        val list = shippingList(bundled.copy(shipping = listOf(parsnip, shipping("no-such-item", 2))))
        val opened = mutableListOf<String>()
        list.openItem = { opened += it }
        assertEquals(listOf("(O)24", null), list.state.await().rows.map { it.linkedItemId })
        list.openLinkedItem("(O)24")
        assertEquals(listOf("(O)24"), opened)
    }

    /** The shipping subtitle joins seasons ", ", then "Ginger Island", then "Any flavour", with " · " (iOS `subtitle`). */
    @Test
    fun shippingSubtitleJoinsSeasonsIslandAndFlavour() {
        val row = ShippingRow("x", "x", "X", true, 1, 1, listOf(Season.SPRING, Season.SUMMER), true)
        assertEquals("Spring, Summer · Ginger Island · Any flavour", PerfectionListModels.shippingSubtitle(row))
        assertNull(PerfectionListModels.shippingSubtitle(shipping("y", 1)))
    }
}
