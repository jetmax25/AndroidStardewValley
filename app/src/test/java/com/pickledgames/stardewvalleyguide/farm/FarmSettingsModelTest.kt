package com.pickledgames.stardewvalleyguide.farm

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.guidedata.ContentPack
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * ASV-403: [FarmSettingsModel], ported by name from iOS `FarmSettingsViewModelTests` and `FarmSettingsContentPackTests`
 * (`Packages/FarmCreationFeature/Tests/FarmCreationFeatureTests/FarmCreationFeatureTests.swift` at `034ccf35`), plus two
 * races (LANES rules 2 and 13).
 *
 * iOS's stub service counts `update` calls; here a write is an `UPDATE Farm` statement, counted by a query callback on
 * a database the test opens itself ([writesDb]). Its tests never collect the model's state (it starts lazily), so no
 * collector is live when it closes (A15's exception), and its store's `io` is a two-thread pool, never
 * [RoomTestDb.io]. The tests that read the model's state ([room]) collect it on [RoomTestDb.scope], over the rule's
 * database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FarmSettingsModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("farm-settings-model-test", Context.MODE_PRIVATE)

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    // The writes database: every farm-row write counted, the farm-row reads gated in the race tests.

    private val writes = AtomicInteger(0)
    private var gate: CountDownLatch? = null
    private val writesDb = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
        .allowMainThreadQueries()
        .setQueryCallback({ sql, _ ->
            if (sql.startsWith(FARM_WRITE)) writes.incrementAndGet()
            val reads = gate
            if (reads != null && sql.startsWith(FARM_READ) && reads.count > 0) {
                reads.countDown()
                reads.await(1, TimeUnit.SECONDS)
            }
        }, Runnable::run)
        .build()
    private val pool = Executors.newFixedThreadPool(2)
    private val io = Executors.newFixedThreadPool(2)
    private val store = FarmStore(writesDb.getFarmDao(), writesDb.getTrackerProgressDao(), preferences, io.asCoroutineDispatcher())
    private val farm = writesDb.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val model = FarmSettingsModel(store, { listOf(PACK, OTHER) }, scope)

    @After
    fun close() {
        scope.cancel()
        pool.shutdownNow()
        io.shutdownNow()
        writesDb.close()
        preferences.edit().clear().commit()
    }

    private fun stored(): FarmContext = FarmContext.of(writesDb.getFarmDao().farmById(farm)!!)

    private fun set(change: FarmSettingsChange) = runBlocking { model.set(change).join() }

    private fun setPack(id: String, on: Boolean) = runBlocking { model.setPack(id, on).join() }

    @Test
    fun testSeasonAndDaySaveThroughTheService() {
        set(FarmSettingsChange.SeasonChange(Season.WINTER))
        set(FarmSettingsChange.Day(28))

        assertEquals(2, writes.get())
        assertEquals(Season.WINTER, stored().season)
        assertEquals(28, stored().day)
    }

    @Test
    fun testStepperRangesMatchTheRules() {
        assertEquals(1..28, FarmSettingsModel.DAY_RANGE)
        assertEquals(1, FarmSettingsModel.YEAR_RANGE.first)
        assertEquals(99_999, FarmSettingsModel.YEAR_RANGE.last)
        assertEquals(1..8, FarmSettingsModel.PLAYER_COUNT_RANGE)
    }

    @Test
    fun testOutOfRangeValuesCannotBeSaved() {
        set(FarmSettingsChange.Day(0))
        set(FarmSettingsChange.Day(29))
        set(FarmSettingsChange.Year(0))
        set(FarmSettingsChange.PlayerCount(0))
        set(FarmSettingsChange.PlayerCount(9))

        assertEquals(28, stored().day)
        assertEquals(1, stored().year)
        assertEquals(8, stored().playerCount)
        // A step past either end is clamped the same way: the year stepper stops at 99,999.
        set(FarmSettingsChange.Year(99_999))
        set(FarmSettingsChange.YearStep(up = true))
        set(FarmSettingsChange.DayStep(up = true))
        assertEquals(99_999, stored().year)
        assertEquals(28, stored().day)
    }

    @Test
    fun testNoChangeSavesNothing() {
        set(FarmSettingsChange.Day(1))
        set(FarmSettingsChange.DayStep(up = false))
        set(FarmSettingsChange.SeasonChange(Season.SPRING))
        set(FarmSettingsChange.RouteChange(FarmRoute.COMMUNITY_CENTER))

        assertEquals(0, writes.get())
    }

    /** iOS `reload()` on appear: here the state follows the current farm, so a switch shows the other farm's date. */
    @Test
    fun testReloadPicksUpAnotherFarm() {
        val (roomStore, home) = roomFarm()
        val other = room.db.getFarmDao().insertFarm(Farm("Other", FarmType.Beach, season = Season.FALL.raw))
        val shown = FarmSettingsModel(roomStore, { emptyList() }, room.scope())
        assertEquals(Season.SPRING, firstState(shown) { it.farmId == home }.context.season)

        runBlocking { roomStore.selectFarm(other) }

        assertEquals(Season.FALL, firstState(shown) { it.farmId == other }.context.season)
    }

    @Test
    fun testAPackSwitchWritesTheFarmsSortedListAndClearsIt() {
        assertFalse(stored().enabledPacks.contains("test"))

        setPack("test", on = true)
        setPack("sve", on = true)
        setPack("test", on = true)
        assertEquals(listOf("sve", "test"), stored().enabledPacks)
        assertEquals("turning on a pack already on saves nothing", 2, writes.get())

        setPack("test", on = false)
        setPack("sve", on = false)
        assertEquals(emptyList<String>(), stored().enabledPacks)
    }

    /** Another farm's packs show after a switch: the screen reads the current farm's list. */
    @Test
    fun testReloadShowsAnotherFarmsPacks() {
        val (roomStore, home) = roomFarm()
        val other = room.db.getFarmDao().insertFarm(Farm("Other", FarmType.Standard, enabledPacks = listOf("test")))
        val shown = FarmSettingsModel(roomStore, { listOf(PACK) }, room.scope())
        assertFalse(firstState(shown) { it.farmId == home }.isPackOn("test"))

        runBlocking { roomStore.selectFarm(other) }
        val switched = firstState(shown) { it.farmId == other }
        assertTrue(switched.isPackOn("test"))
        assertEquals(listOf(PACK), switched.packs)

        runBlocking { roomStore.selectFarm(home) }
        assertFalse(firstState(shown) { it.farmId == home }.isPackOn("test"))
    }

    /** iOS `farmRows`: the Players stepper only while the roster has at most one player. */
    @Test
    fun theFarmRowsHideThePlayersStepperWithMoreThanOnePlayer() {
        val all = listOf(
            FarmSettingsRow.FARM_TYPE, FarmSettingsRow.ROUTE, FarmSettingsRow.REMIXED_BUNDLES,
            FarmSettingsRow.GINGER_ISLAND_UNLOCKED, FarmSettingsRow.PLAYER_COUNT,
        )
        assertEquals(all, FarmSettingsModel.farmRows(players = 1))
        assertEquals(all, FarmSettingsModel.farmRows(players = 0))
        assertEquals(all.dropLast(1), FarmSettingsModel.farmRows(players = 2))
    }

    // Races (LANES rule 2): two writers on two real threads, each farm-row read held until both have read.

    /**
     * Two Day steps at once land two days later: each step is `ctx.day + 1` on the context the write's transaction
     * read. Fails (day 2) when the model writes the context it read before the write, `updateContext(id,
     * change.applyTo(read))`: both writers read day 1 (the gate holds each read until both have read) and both store 2.
     */
    @Test
    fun twoDayStepsOnTwoThreads_landTwoDaysLater() {
        race({ model.set(FarmSettingsChange.DayStep(up = true)) }, { model.set(FarmSettingsChange.DayStep(up = true)) })

        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 3), stored())
    }

    /**
     * A pack switch racing a Day step keeps both: each write changes its one field of the context its transaction read.
     * Fails (one of the two lost) when the model writes the context it read before the write, as above.
     */
    @Test
    fun aPackSwitchRacingADayStep_keepsBoth() {
        race({ model.setPack("test", on = true) }, { model.set(FarmSettingsChange.DayStep(up = true)) })

        assertEquals(FarmContext.NEW_FARM_DEFAULT.copy(day = 2, enabledPacks = listOf("test")), stored())
    }

    /** Starts [a] and [b] together on the two pool threads and waits for both writes to be stored. */
    private fun race(a: () -> kotlinx.coroutines.Job, b: () -> kotlinx.coroutines.Job) {
        gate = CountDownLatch(2)
        val start = CountDownLatch(1)
        val calls = listOf(a, b).map { write -> pool.submit { start.await(); runBlocking { write().join() } } }
        start.countDown()
        calls.forEach { it.get(10, TimeUnit.SECONDS) }
    }

    // The state tests' farm, over the rule's database.

    private fun roomFarm(): Pair<FarmStore, Long> {
        val roomPreferences = context.getSharedPreferences("farm-settings-model-room-test", Context.MODE_PRIVATE)
        roomPreferences.edit().clear().commit()
        val roomStore = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), roomPreferences, room.io)
        val home = room.db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        roomPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
        return roomStore to home
    }

    /**
     * Collects [model]'s state, as the open screen does, and runs the main looper (the selection's listener posts there)
     * until a state passes [accept], for at most ten seconds.
     */
    private fun firstState(model: FarmSettingsModel, accept: (FarmSettingsState) -> Boolean): FarmSettingsState {
        room.scope().launch { model.state.collect {} }
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            model.state.value?.takeIf(accept)?.let { return it }
            check(System.currentTimeMillis() < deadline) { "timed out; last state ${model.state.value}" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    private companion object {
        /** `FarmDao.updateContext`, the farm-row write inside `updateContextAtomically`. */
        const val FARM_WRITE = "UPDATE Farm SET day = "

        /** Every farm-row read: the write's fresh read of the current farm and the transaction's `farmById`. */
        const val FARM_READ = "SELECT * FROM Farm"

        val PACK = ContentPack("test", "Test Fixture Pack", "1.0.0", "Fixture", "1.6.15", isFixture = true)
        val OTHER = ContentPack("sve", "Expanded", "1.0.0", "Someone", "1.6.15", isFixture = false)
    }
}
