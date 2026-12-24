package com.pickledgames.stardewvalleyguide.shops

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.calendar.assertEventually
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CcRoom
import com.pickledgames.stardewvalleyguide.checklists.communitycenter.CommunityCenterRooms
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWeekday
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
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
 * ASV-512: [ShopsListModel] and [CartItemsModel] over the bundled tables, a fixed farm and fake Center reads (iOS
 * `ShopsTestBed`: the farm, `ccRestored` and the rooms are flows the test sets), the list choices in Robolectric prefs.
 * Ports iOS `ShopsListViewModelTests` (`ShopsViewModelTests.swift:8-124`) and `CartItemsViewModelTests` (`:206-219`)
 * by name, and `ShopsWiringTests.testTheCartAlertReadsTheServicesRooms` (`:68-91`) and
 * `testNothingOnTheShopsScreensIsACheckOffOrAStoreWrite` (`:115-138`, at `034ccf35`) over a Room `FarmStore` and the
 * farm's real standard bundles.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ShopsListModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("shops-list-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val displayOptions = ListDisplayOptionsStore(preferences)
    private val farm = MutableStateFlow<StoredFarm?>(ShopsFixtures.farm(day = 1, season = Season.SPRING))
    private val ccRestored = MutableStateFlow(false)
    private val rooms = MutableStateFlow(ShopsFixtures.rooms)
    private val opened = mutableListOf<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    @After
    fun tearDown() = scope.cancel()

    private fun setFarm(day: Int, season: Season, remixed: Boolean = false) {
        farm.value = ShopsFixtures.farm(day, season, remixed)
    }

    /** The list, read once (iOS `ShopsListViewModel(dependencies: bed.dependencies())`). */
    private fun list(
        restored: (StoredFarm) -> Flow<Boolean> = { ccRestored },
        standardRooms: (StoredFarm) -> Flow<List<CcRoom>> = { rooms },
    ): ShopsListModel {
        val model = ShopsListModel(
            ShopsFixtures.bundled, ShopsFixtures.itemName, farm, restored, standardRooms, displayOptions, scope,
        )
        model.state.assertEventually(true, "the list loads") { it.isLoaded }
        return model
    }

    private fun ShopsListModel.badge(id: String): String? = state.value.rows.firstOrNull { it.id == id }?.badge

    private fun ListDisplayOptionsMenu.select(section: String, choice: String) =
        sections.single { it.title == section }.choices.single { it.title == choice }.select()

    @Test
    fun theListIdAndPlaceholderAreFixed() {
        assertEquals("shops", ShopsListModel.LIST_ID)
        assertEquals("Search shops", ShopsListModel.PLACEHOLDER)
        assertEquals("shops.stock", ShopStockModel.LIST_ID)
        assertEquals("Search stock", ShopStockModel.PLACEHOLDER)
        assertEquals("Time", ShopsListModel.TIME_LABEL)
        assertEquals("Bundle items the cart can sell", ShopsListModel.CART_ITEMS_ROW_TITLE)
        assertEquals(
            "No open bundle item out of season is flagged for the Traveling Cart.",
            CartItemsModel.EMPTY_TEXT,
        )
    }

    /**
     * Every shop is a row with no box, its owner and place under its name and its status as its badge, for the farm's
     * day: Spring 3 (Wednesday) Pierre's reads Closed; the next day, Open at the picked 10:00.
     */
    @Test
    fun eachShopShowsItsStatusForTheFarmsDayAndTheNextDay() {
        setFarm(3, Season.SPRING)
        val model = list()
        val state = model.state.value
        assertEquals(17, state.rows.size)
        assertEquals("Wednesday, Spring 3", model.dayLine)
        val pierre = state.rows.single { it.id == "pierres-general-store" }
        assertEquals("Pierre's General Store", pierre.title)
        assertEquals("Pierre · Pelican Town", pierre.subtitle)
        assertEquals("Closed on Wednesdays", pierre.badge)
        assertFalse("a shop row draws a box", pierre.isToggleable)
        assertTrue(state.rows.all { !it.isToggleable && !it.isCompleted })

        model.stepTime(2)
        assertEquals("Time: 10:00 AM", model.timeText)
        model.state.assertEventually("Time: 10:00 AM", "the state follows the picker") { it.timeText }
        setFarm(4, Season.SPRING)
        model.state.assertEventually("Thursday, Spring 4") { it.dayLine }
        assertEquals(ShopStatus.Kind.Open(closesAt = 1700), model.status("pierres-general-store")?.kind)
        assertEquals("Open until 5:00 PM", model.badge("pierres-general-store"))
    }

    /** A farm-context edit made anywhere (the current farm re-emits) redraws the list. */
    @Test
    fun aFarmContextEditReloads() {
        setFarm(1, Season.SPRING)
        val model = list()
        assertEquals("9:00 on a Monday", ShopStatus.Kind.Open(closesAt = 1700), model.status("pierres-general-store")?.kind)
        setFarm(3, Season.SPRING)
        model.state.assertEventually(
            ShopStatus.Kind.Closed(ShopStatus.Reason.DayOff(FarmWeekday.WEDNESDAY)),
        ) { state -> state.rows.single { it.id == "pierres-general-store" }.status.kind }
    }

    /**
     * Beyond iOS's cases: a farm switch re-reads the Center for the new farm, and no state ever pairs one farm's day
     * with the other farm's Center (its restored state or its rooms).
     */
    @Test
    fun aFarmSwitchNeverPairsOneFarmsDayWithAnotherFarmsCenter() {
        val otherRestored = MutableStateFlow(false)
        val otherRooms = MutableStateFlow(emptyList<CcRoom>())
        ccRestored.value = true
        setFarm(3, Season.SPRING)
        val model = list(
            restored = { if (it.id == ShopsFixtures.FARM_ID) ccRestored else otherRestored },
            standardRooms = { if (it.id == ShopsFixtures.FARM_ID) rooms else otherRooms },
        )
        model.stepTime(2)
        val pierre = "pierres-general-store"
        model.state.assertEventually(ShopsFixtures.FARM_ID to "Open until 5:00 PM") { it.farmId to model.badge(pierre) }

        val seen = CopyOnWriteArrayList<Triple<Long?, String?, Int?>>()
        val recorder = scope.launch {
            model.state.collect { seen += Triple(it.farmId, it.rows.single { r -> r.id == pierre }.badge, it.cartAlert?.count) }
        }
        farm.value = ShopsFixtures.farm(3, Season.SPRING, id = 2L)
        model.state.assertEventually(2L to "Closed on Wednesdays", "farm 2's Center is not restored") {
            it.farmId to model.badge(pierre)
        }
        farm.value = ShopsFixtures.farm(5, Season.SPRING, id = ShopsFixtures.FARM_ID)
        model.state.assertEventually(ShopsFixtures.FARM_ID to 2, "farm 1's rooms count two") {
            it.farmId to it.cartAlert?.count
        }
        farm.value = ShopsFixtures.farm(5, Season.SPRING, id = 2L)
        model.state.assertEventually(2L to 0, "farm 2 has no rooms") { it.farmId to it.cartAlert?.count }
        rooms.value = emptyList()
        model.stepTime(1)
        model.state.assertEventually(Triple(2L, 1030, 0), "farm 1's Center changing leaves farm 2's list live") {
            Triple(it.farmId, it.time, it.cartAlert?.count)
        }
        recorder.cancel()

        val farm2 = seen.filter { it.first == 2L }
        assertTrue(
            "farm 2's Wednesday was paired with farm 1's restored Center: $seen",
            farm2.filter { it.third == null }.none { it.second == "Open until 5:00 PM" },
        )
        assertTrue("farm 2's day was paired with farm 1's rooms: $seen", farm2.none { it.third == 2 })
        assertTrue("the recorder saw farm 2 on both days: $seen", farm2.any { it.third == null } && farm2.any { it.third == 0 })
    }

    /** Q6: the time picker saves nothing, and a new list starts at 9:00 AM again. */
    @Test
    fun theTimePickerSavesNothing() {
        val model = list()
        assertEquals("Time: 9:00 AM", model.timeText)
        val before = preferences.all.toMap()
        model.stepTime(3)
        model.stepTime(-1)
        assertEquals(1000, model.time.value)
        model.state.assertEventually(1000, "the state follows the picker") { it.time }
        assertEquals("the time reached the saved choices", before, preferences.all.toMap())
        assertNull(displayOptions.options(ShopsListModel.LIST_ID).extras.keys.firstOrNull { it.lowercase().contains("time") })
        assertEquals(900, list().time.value)
        repeat(60) { model.stepTime(-1) }
        assertFalse(model.canStepEarlier)
        assertTrue(model.canStepLater)
        assertEquals("Time: 6:00 AM", model.timeText)
        model.state.assertEventually("Time: 6:00 AM" to false) { it.timeText to it.canStepEarlier }
        model.state.assertEventually("Opens at 9:00 AM", "the statuses are read at the picked time") {
            model.badge("pierres-general-store")
        }
        repeat(60) { model.stepTime(1) }
        assertFalse(model.canStepLater)
        assertEquals("Time: 2:00 AM", model.timeText)
        assertEquals("the picker reached the saved choices", before, preferences.all.toMap())
    }

    /**
     * The screen's saved session time comes back as `initialTime`; before the farm is read the stepper's ends already
     * follow it (the screen draws the stepper while loading).
     */
    @Test
    fun theInitialTimeIsTheScreensSavedValue() {
        val restored = ShopsListModel(
            ShopsFixtures.bundled, ShopsFixtures.itemName, farm, { ccRestored }, { rooms }, displayOptions, scope,
            initialTime = 1000,
        )
        assertEquals(1000, restored.time.value)
        assertEquals("Time: 10:00 AM", restored.timeText)
        restored.state.assertEventually(true to "Time: 10:00 AM") { it.isLoaded to it.timeText }

        val unread = MutableSharedFlow<StoredFarm?>()
        fun loading(time: Int) = ShopsListModel(
            ShopsFixtures.bundled, ShopsFixtures.itemName, unread, { ccRestored }, { rooms }, displayOptions, scope,
            initialTime = time,
        ).state.value
        val earliest = loading(ShopTime.EARLIEST)
        assertEquals(listOf(false, false, true), listOf(earliest.isLoaded, earliest.canStepEarlier, earliest.canStepLater))
        assertEquals("Time: 6:00 AM", earliest.timeText)
        val latest = loading(ShopTime.LATEST)
        assertEquals(listOf(false, true, false), listOf(latest.isLoaded, latest.canStepEarlier, latest.canStepLater))
    }

    /** Gate-301 #1: neither list's sheet has a "Completed" section (a shop and a stock row are never done). */
    @Test
    fun neitherSheetHasACompletedSection() {
        val list = list()
        assertEquals(listOf("Sort"), list.menu.sections.map { it.title })
        setFarm(1, Season.SUMMER)
        val stock = checkNotNull(
            ShopStockModel.of(
                "pierres-general-store", ShopTime.DEFAULT_TIME, ShopsFixtures.bundled, ShopsFixtures.itemName, farm,
                { ccRestored }, displayOptions, scope,
            ),
        )
        stock.state.assertEventually(true, "the stock loads") { it.isLoaded }
        assertEquals(listOf("Sort", "Relevant now"), stock.menu.sections.map { it.title })
        assertNull(stock.menu.sections.firstOrNull { it.title == "Completed" })
    }

    /** G2: the header's alert on a Friday with the fake rooms (N = 2); none on a Saturday; the row lists the items. */
    @Test
    fun theCartAlertIsInTheHeaderOnCartDays() {
        setFarm(5, Season.SPRING)
        val model = list()
        assertEquals(2, model.cartAlert?.count)
        var opens = 0
        model.openCartItemsHandler = { opens += 1 }
        model.openCart()
        assertEquals(1, opens)
        setFarm(6, Season.SPRING)
        model.state.assertEventually("Saturday, Spring 6" to null) { it.dayLine to it.cartAlert }
        setFarm(7, Season.SPRING, remixed = true)
        model.state.assertEventually(true) { it.cartAlert?.isRemixed }
        assertEquals("a remixed farm still counts the standard rooms", 2, model.cartAlert?.count)
        setFarm(5, Season.SUMMER)
        model.state.assertEventually(
            1 to "Traveling Cart is here — 1 open bundle item can appear in its stock",
            "in Summer only the spring item is out of season",
        ) { it.cartAlert?.count to it.cartAlert?.text }
    }

    /** G1: the host's Center state reaches the status: Pierre's on a Wednesday once it is restored. */
    @Test
    fun theHostsCenterStateReachesTheStatus() {
        setFarm(3, Season.SPRING)
        val model = list()
        assertFalse(model.status("pierres-general-store")?.isOpen ?: true)
        ccRestored.value = true
        model.stepTime(2)
        model.state.assertEventually(true, "the restored Center opens Pierre's on a Wednesday") {
            state -> state.rows.single { it.id == "pierres-general-store" }.status.isOpen
        }
        assertTrue(model.status("pierres-general-store")?.isOpen ?: false)
    }

    @Test
    fun searchAndSortReadTheSavedChoice() {
        val model = list()
        model.search.value = "pierre"
        model.state.assertEventually(listOf("pierres-general-store")) { state -> state.visibleRows.map { it.id } }
        model.search.value = ""
        model.menu.select("Sort", "A–Z")
        model.state.assertEventually("Adventurer's Guild") { it.visibleRows.firstOrNull()?.title }
        assertEquals("Adventurer's Guild", model.visibleRows.first().title)
        assertEquals(ListSort.ALPHABETICAL, displayOptions.options(ShopsListModel.LIST_ID).sort)
    }

    @Test
    fun aRowOpensItsStock() {
        val model = list()
        val stocks = mutableListOf<String>()
        model.openStockHandler = { stocks += it }
        model.open("blacksmith")
        assertEquals(listOf("blacksmith"), stocks)
    }

    @Test
    fun theItemsAreListedAndOpenTheirDetail() {
        setFarm(5, Season.SPRING)
        val model = CartItemsModel({ ShopsFixtures.items.itemNamed(it)?.id }, farm, { rooms }, scope)
        model.openItemHandler = { opened += it }
        model.state.assertEventually(listOf("Melon", "Blueberry")) { state -> state.lines.map { it.name } }
        assertEquals(listOf("Summer Crops Bundle", "Summer Crops Bundle"), model.lines.map { it.bundleName })
        val melon = model.lines.first()
        assertEquals("(O)254", melon.itemId)
        model.open(melon)
        assertEquals(listOf("(O)254"), opened)
        model.open(melon.copy(itemId = null))
        assertEquals("a line the graph does not know opens nothing", listOf("(O)254"), opened)
        assertFalse(model.state.value.isRemixed)
        setFarm(5, Season.SPRING, remixed = true)
        model.state.assertEventually(true) { it.isRemixed }
        setFarm(5, Season.SUMMER)
        model.state.assertEventually(listOf("Parsnip"), "the farm's season picks the items") { state ->
            state.lines.map { it.name }
        }
    }

    // The store-backed cases: a Room FarmStore, the farm's real standard bundles through the production ShopsCenter.

    private val store by lazy {
        FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    }
    private val center by lazy { ShopsCenter(CommunityCenterRooms(store, GuideDataTestFiles.guideData())) }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun storedFarm(day: Int): StoredFarm = timed {
        val id = store.createFarm("A", FarmType.Standard)
        store.updateContext(id) { it.copy(season = Season.SPRING, day = day) }
        store.farms().first().single { it.id == id }
    }

    /**
     * Gate G2 over the Center's rooms: on a Friday in Spring the count is the open, flagged, out-of-season items of the
     * farm's open standard bundles; checking one of them off in the store drops the count by one on the next emission.
     */
    @Test
    fun theCartAlertReadsTheCentersRooms() {
        val farm = storedFarm(day = 5)
        val standard = timed { center.standardRooms(farm).first() }
        val counted = standard.flatMap { it.bundles }.filter { !it.isCompleted }.flatMap { bundle ->
            bundle.items.filter { !it.isCompleted && it.travelingMerchant && it.seasons.isNotEmpty() && "spring" !in it.seasons }
                .map { bundle to it }
        }
        assertEquals("the bundled standard rows flagged and out of Spring", 44, counted.size)

        val model = ShopsListModel.of(
            ShopsFixtures.bundled, ShopsFixtures.itemName, store, center, displayOptions, room.scope(),
        )
        model.state.assertEventually(farm.id to counted.size) { it.farmId to it.cartAlert?.count }
        val counts = CopyOnWriteArrayList<Int?>()
        val recorder = room.scope().launch { model.state.collect { counts += it.cartAlert?.count } }
        model.state.assertEventually(listOf(counted.size)) { counts.toList() }

        val (bundle, item) = counted.first { (bundle, _) -> bundle.needed - bundle.completedCount > 1 }
        timed { store.setCompleted(farm.id, item.key.domain, item.key.entityId, true) }
        model.state.assertEventually(counted.size - 1, "${item.name} of ${bundle.name} checked off") { it.cartAlert?.count }
        recorder.cancel()
        assertEquals("the next emission drops the count by one", listOf(counted.size, counted.size - 1), counts.distinct())
    }

    /**
     * Conformance row 10, R21: stepping the time, choosing A–Z, "Show all" on a stock, opening a stock item and a cart
     * item leave every tracker row of the farm unchanged (an ad hook would hear only a check-off report,
     * ASV-603, and none of these writes a row).
     */
    @Test
    fun nothingOnTheShopsScreensIsACompletionOrAStoreWrite() {
        val farm = storedFarm(day = 5)
        val first = timed { center.standardRooms(farm).first() }.flatMap { it.bundles }.first().items.first()
        timed { store.setCompleted(farm.id, first.key.domain, first.key.entityId, true) }
        val before = room.db.getTrackerProgressDao().allRows(farm.id)
        assertEquals("one seeded row", 1, before.size)

        val list = ShopsListModel.of(ShopsFixtures.bundled, ShopsFixtures.itemName, store, center, displayOptions, room.scope())
        list.state.assertEventually(farm.id to true) { it.farmId to it.isLoaded }
        list.stepTime(4)
        list.stepTime(-2)
        list.menu.select("Sort", "A–Z")
        list.state.assertEventually("Time: 10:00 AM" to ListSort.ALPHABETICAL) { it.timeText to it.options.sort }

        val stock = checkNotNull(
            ShopStockModel.of(
                "pierres-general-store", list.time.value, ShopsFixtures.bundled, ShopsFixtures.itemName, store, center,
                displayOptions, room.scope(),
            ),
        )
        stock.openItemHandler = { opened += it }
        stock.state.assertEventually(farm.id to true) { it.farmId to it.isLoaded }
        stock.menu.select("Relevant now", "Show all")
        stock.state.assertEventually(true, "Show all shows the out-of-season stock") { state ->
            state.visibleRows.any { it.relevantNow == false }
        }
        stock.openItem("(O)472")

        val cart = CartItemsModel.of({ ShopsFixtures.items.itemNamed(it)?.id }, store, center, room.scope())
        cart.openItemHandler = { opened += it }
        cart.state.assertEventually(farm.id to true) { it.farmId to it.isLoaded }
        val line = cart.lines.first { it.itemId != null }
        cart.open(line)
        assertEquals("both opens reached the host", listOf("(O)472", checkNotNull(line.itemId)), opened)

        assertEquals("a Shops control wrote the tracker", before, room.db.getTrackerProgressDao().allRows(farm.id))
    }

    companion object {
        const val TIMEOUT = 10_000L
    }
}
