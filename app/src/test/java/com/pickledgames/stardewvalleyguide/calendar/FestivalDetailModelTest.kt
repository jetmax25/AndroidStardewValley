package com.pickledgames.stardewvalleyguide.calendar

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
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

/**
 * ASV-503: [FestivalDetailModel] over a Room `FarmStore` and [FestivalFixtures]. Ports iOS `FestivalViewModelTests`
 * (`CalendarFeatureTests/FestivalViewModelTests.swift:102-163, 175-185, 255-266` at `034ccf35`) and
 * `AppShellTests/FestivalsWiringTests.swift:75-87` by name; the co-op and two-thread cases are Android's (A20, the
 * sprint's race rule). iOS's ad-hook count is asserted as the completion flag written
 * (what `FarmStore.writes` reports is `FarmWriteTest`'s).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FestivalDetailModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private fun bed(season: Season = Season.SPRING, day: Int = 4, year: Int = 1) =
        FestivalTestBed(room, "festival-detail-test", season to day, year)

    /** Waits for the first bring row once loaded, then asserts it (the wait's predicate is the assertion). */
    private fun FestivalDetailModel.assertFirstRow(id: String, checked: Boolean, message: String = "") =
        state.assertEventually(id to checked, message) { s ->
            s.bringRows.firstOrNull()?.takeIf { s.isLoaded }?.let { it.id to it.isChecked }
        }

    @Test
    fun bringChecksArePerFarmAndPerYear() {
        val bed = bed(Season.SUMMER, 1)
        val luau = bed.detail("luau")
        luau.assertFirstRow("luau.1.luauSoup", checked = false)
        val row = luau.state.value.bringRows.first()
        assertEquals("For the potluck soup", row.title)
        assertEquals(listOf("One good uncooked item"), row.lines)
        bed.timed { luau.toggle(row.id) }
        assertTrue(
            "the check was not saved",
            "luau.1.luauSoup" in bed.timed { bed.store.completedIds(bed.farm, FestivalDetailModel.FESTIVAL_BRING).first() },
        )
        luau.assertFirstRow("luau.1.luauSoup", checked = true)

        // Farm B: clean. Back to A: intact.
        val farmB = bed.timed { bed.store.createFarm("B", FarmType.Standard) }
        bed.timed { bed.store.selectFarm(farmB) }
        luau.state.assertEventually(farmB to false, "farm B") { s ->
            s.farmId to s.bringRows.firstOrNull()?.isChecked
        }
        bed.timed { bed.store.selectFarm(bed.farm) }
        luau.state.assertEventually(bed.farm to true, "farm A") { s ->
            s.farmId to s.bringRows.firstOrNull()?.isChecked
        }

        // Year 2: next year's festival starts unchecked; year 1's check stays where it was.
        bed.setDate(Season.SUMMER, 1, year = 2)
        luau.assertFirstRow("luau.2.luauSoup", checked = false, "year 1's check shows in year 2")
        assertEquals(2, luau.year)
        assertTrue("luau.1.luauSoup" in bed.timed { bed.store.completedIds(bed.farm, FestivalDetailModel.FESTIVAL_BRING).first() })
    }

    @Test
    fun onceThisYearsFestivalHasPassedTheListIsNextYears() {
        val bed = bed(Season.SUMMER, 11)
        val luau = bed.detail("luau")
        luau.assertFirstRow("luau.1.luauSoup", checked = false, "on the day it is still this year's")
        bed.setDate(Season.SUMMER, 12)
        luau.assertFirstRow("luau.2.luauSoup", checked = false)
        assertEquals(2, luau.year)
    }

    @Test
    fun aBringRowNamesItsItemsAndEachIsAnOpenAction() {
        val bed = bed(Season.SPRING, 1)
        val egg = bed.detail("egg-festival")
        egg.assertFirstRow("egg-festival.1.other", checked = false)
        val row = egg.state.value.bringRows.first()
        assertEquals("Before you go", row.title)
        assertEquals(listOf("Gold for seeds", "Plant by the 16th."), row.lines)
        assertEquals(listOf("Open Strawberry Seeds"), row.chips.map { it.actionName })
        assertEquals("Before you go, Gold for seeds, Plant by the 16th., Items: Strawberry Seeds", row.accessibilityLabel)
        egg.open(row.chips[0].itemId)
        assertEquals(listOf(FestivalFixtures.STRAWBERRY_SEEDS), bed.itemsOpened)
    }

    @Test
    fun theFactsShopAndTips() {
        val bed = bed(Season.SPRING, 1)
        val egg = bed.detail("egg-festival")
        egg.state.assertEventually(
            listOf(
                "Spring 13 · in 12 days", "9am–2pm", "Pelican Town square", "Town shops are closed that day",
                "Eggs in the square.",
            ),
        ) { it.facts }
        assertEquals(listOf("Strawberry Seeds", "Pie recipe", "Lantern"), egg.stockRows.map { it.title })
        assertEquals(listOf("100g", "2000g · up to 1", "5 Calico Eggs"), egg.stockRows.map { it.subtitle })
        assertEquals(listOf("Find nine eggs.", "Start on the left."), egg.tips)
        val desert = bed.detail("desert-festival")
        desert.state.assertEventually(listOf("Spring 15–17 · in 14 days", "10am–2am (next day)", "The Calico Desert")) {
            it.facts
        }
        assertNull(
            FestivalDetailModel.of(
                "nope", FestivalFixtures.tables, bed.store, ChecklistPlayer.HOST, FestivalFixtures.itemNames::get,
                room.scope(),
            ),
        )
    }

    @Test
    fun stockAndPrizeRowsOpenTheirItems() {
        val bed = bed()
        val egg = bed.detail("egg-festival")
        for (row in egg.stockRows) egg.open(row.itemId)
        assertEquals(
            listOf(FestivalFixtures.STRAWBERRY_SEEDS, FestivalFixtures.PIE_RECIPE, FestivalFixtures.LANTERN),
            bed.itemsOpened,
        )
        val shop = checkNotNull(bed.detail("desert-festival").prizeShop)
        for (row in shop.rows(have = 0)) shop.open(row)
        assertEquals(
            listOf(FestivalFixtures.CHEAP, FestivalFixtures.MIDDLE, FestivalFixtures.DEAR),
            bed.itemsOpened.takeLast(3),
        )
        // iOS `:209`, `:237`: each festival's own prize shop, or none.
        assertEquals("goldenTag", bed.detail("trout-derby").prizeShop?.shop?.id)
        assertEquals("calicoEgg", bed.detail("desert-festival").prizeShop?.shop?.id)
        assertNull("a festival with no prize shop shows none", bed.detail("luau").prizeShop)
    }

    @Test
    fun savedKeysAreTheShippedLiterals() {
        assertEquals("calendar.festivals", FestivalsListModel.LIST_ID)
        assertEquals("Search festivals", FestivalsListModel.PLACEHOLDER)
        assertEquals("hidePast", FestivalsListModel.HIDE_PAST_EXTRA)
        assertEquals("on", FestivalsListModel.HIDE_PAST_ON)
        assertEquals("festivalBring", FestivalDetailModel.FESTIVAL_BRING)
        assertEquals(
            "luau.3.grangeDisplay",
            FestivalDetailModel.bringId("luau", 3, FestivalBringPurpose.GRANGE_DISPLAY),
        )
        assertEquals(
            listOf("eggHunt", "luauSoup", "grangeDisplay", "other"),
            FestivalBringPurpose.entries.map { it.raw },
        )
    }

    /**
     * iOS `FestivalsWiringTests.testABringCheckReachesTheAdHookAndAnIHaveEditDoesNot`, over the bundled tables: "I
     * have N" edits write no tracker row; the Luau's bring box writes the completion flag of `luau.1.luauSoup`.
     */
    @Test
    fun aBringCheckIsACompletionAndAnIHaveEditWritesNothing() {
        val bed = bed()
        val guideData = GuideDataTestFiles.guideData()
        val (tables, graph) = bed.timed { FestivalTables.load(guideData) to guideData.itemGraph() }
        val names: (String) -> String? = { graph.item(it)?.name }
        val desert = bed.detail("desert-festival", tables, itemName = names)
        val shop = checkNotNull(desert.prizeShop)
        val before = room.db.getTrackerProgressDao().allRows(bed.farm)
        assertEquals(100, shop.setHave(100))
        assertEquals(7, shop.setHave("7"))
        assertEquals("an I have edit wrote a tracker row", before, room.db.getTrackerProgressDao().allRows(bed.farm))

        val luau = bed.detail("luau", tables, itemName = names)
        luau.assertFirstRow("luau.1.luauSoup", checked = false)
        bed.timed { luau.toggle(luau.state.value.bringRows.first().id) }
        val written = room.db.getTrackerProgressDao().allRows(bed.farm)
        assertEquals(
            "not saved in the farm's store",
            listOf(Triple(FestivalDetailModel.FESTIVAL_BRING, "luau.1.luauSoup", true)),
            written.map { Triple(it.domain, it.entityId, it.completed) },
        )
    }

    /**
     * A20 on a two-player farm: the viewed player is switched to the farmhand Sam, then the box is ticked at once (no
     * collection in between). `festivalBring` is shared, so the row lands under the host and reads checked while
     * viewing either player.
     */
    @Test
    fun aBringCheckAfterASwitchLandsOnTheSharedHostRow() {
        val bed = bed(Season.SUMMER, 1)
        val coop = CoopPlayers(bed.store, ActivePlayerPreference(bed.preferences), room.scope())
        val sam = bed.timed { coop.addPlayer(bed.farm, "Sam") }
        val luau = bed.detail("luau", player = ChecklistPlayer(coop))
        luau.assertFirstRow("luau.1.luauSoup", checked = false)

        bed.timed {
            assertTrue(coop.setViewedPlayer(bed.farm, sam.id))
            luau.toggle("luau.1.luauSoup")
        }
        val rows = room.db.getTrackerProgressDao().allRows(bed.farm)
            .filter { it.domain == FestivalDetailModel.FESTIVAL_BRING }
        assertEquals(
            listOf(Triple("luau.1.luauSoup", ProgressScope.HOST, true)),
            rows.map { Triple(it.entityId, it.playerId, it.completed) },
        )
        luau.assertFirstRow("luau.1.luauSoup", checked = true, "viewing Sam")
        bed.timed { assertTrue(coop.setViewedPlayer(bed.farm, PlayerRecord.hostId(bed.farm))) }
        luau.assertFirstRow("luau.1.luauSoup", checked = true, "viewing the host")
    }

    /**
     * The bring box's lock: [FarmStore.toggleCompleted] reads the row inside its write's transaction. Two toggles of
     * one row on two real threads, a query callback holding each row read until both have read (as
     * `HeartEventsModelRoomTest.twoTogglesOnTwoThreadsEndWhereTheyBegan`): in one transaction the second read waits
     * for the first write, so the row is flipped twice and ends unchecked. A read taken before the write's
     * transaction lets both read "unchecked" and both write "checked".
     *
     * Its own database (two threads, a query callback), not [RoomTestDb]; its store's writes run on
     * `Dispatchers.IO`. The model's scope is cancelled and joined before the database is closed (A15).
     */
    @Test
    fun twoTogglesOnTwoThreadsEndWhereTheyBegan() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val preferences = context.getSharedPreferences("festival-detail-race", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                if (sql.startsWith(ROW_READ) && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val store = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val luau = checkNotNull(
                FestivalDetailModel.of(
                    "luau", FestivalFixtures.tables, store, ChecklistPlayer.HOST, FestivalFixtures.itemNames::get, scope,
                ),
            )
            val start = CountDownLatch(1)
            val calls = List(2) {
                pool.submit {
                    start.await()
                    runBlocking { luau.toggle("luau.1.luauSoup") }
                }
            }
            start.countDown()
            calls.forEach { it.get(10, TimeUnit.SECONDS) }

            assertEquals("both toggles read the row", 0L, reads.count)
            assertEquals(emptyList<Any>(), racing.getTrackerProgressDao().allRows(farm))
        } finally {
            runBlocking { withTimeout(10_000) { scope.coroutineContext.job.cancelAndJoin() } }
            pool.shutdownNow()
            racing.close()
            preferences.edit().clear().commit()
        }
    }

    /**
     * A farm switch reaches the page's date before the new farm's checks: the page keeps the old farm until the new
     * farm's checks are read, never farm B with farm A's checks. Farm B's check read is held at a gate (a query
     * callback on its own database) while the farm flow already names B; the page must still show farm A. Then the
     * gate opens and the page shows farm B, unchecked. The model's scope is cancelled and joined before the database
     * is closed (A15).
     */
    @Test
    fun aFarmSwitchNeverShowsTheOldFarmsChecks() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val preferences = context.getSharedPreferences("festival-detail-join", Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }
        val gate = CountDownLatch(1)
        var farmB = -1L
        val gated = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (sql.startsWith(PROGRESS_READ) && args.firstOrNull()?.toString() == farmB.toString()) {
                    gate.await(10, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val farmA = gated.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            farmB = gated.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
            val store = FarmStore(gated.getFarmDao(), gated.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val summer = FarmContext.NEW_FARM_DEFAULT.copy(season = Season.SUMMER)
            val farm = MutableStateFlow<StoredFarm?>(
                StoredFarm(farmA, "A", summer),
            )
            runBlocking { store.setCompleted(farmA, FestivalDetailModel.FESTIVAL_BRING, "luau.1.luauSoup", true) }
            val luau = checkNotNull(
                FestivalDetailModel.of(
                    "luau", FestivalFixtures.tables, store, ChecklistPlayer.HOST, FestivalFixtures.itemNames::get, scope,
                    farm = farm,
                ),
            )
            luau.state.assertEventually(farmA to true, "farm A") { s -> s.farmId to s.bringRows.firstOrNull()?.isChecked }

            farm.value = StoredFarm(farmB, "B", summer)
            // Farm B's read is held: for a second, the page must never name farm B (it would carry A's checks).
            val end = System.currentTimeMillis() + 1_000
            while (System.currentTimeMillis() < end) {
                assertEquals("farm B drawn before its checks were read", farmA, luau.state.value.farmId)
                Thread.sleep(10)
            }
            gate.countDown()
            luau.state.assertEventually(farmB to false, "farm B") { s -> s.farmId to s.bringRows.firstOrNull()?.isChecked }
        } finally {
            gate.countDown()
            runBlocking { withTimeout(10_000) { scope.coroutineContext.job.cancelAndJoin() } }
            gated.close()
            preferences.edit().clear().commit()
        }
    }

    private companion object {
        /** `TrackerProgressDao.observeDomain`, a farm's progress read (its first argument is the farm id). */
        const val PROGRESS_READ = "SELECT * FROM tracker_progress WHERE farmId = ?"

        /** `TrackerProgressDao.find`, the row read inside `writeSlots`. */
        const val ROW_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ?"
    }
}
