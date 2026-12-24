package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-572: [SkullCavernProgress] over a Room [FarmStore]. Ports iOS `SkullCavernProgressTests`
 * (`Packages/CaveGuideFeature/Tests/CaveGuideFeatureTests/SkullCavernProgressTests.swift` at `034ccf35`)
 * `testLastKitPerFarmAndLuckResetsOnDayAdvance`, `testBestTierWinsWhenSeveralLuckFlagsAreSet` and `testStorageShapes`
 * (its other two cases are ASV-562's, in `MinesProgressTest`); the two-thread and co-op cases are Android's (the
 * sprint's lock rule, DECISIONS A20). iOS's one store switching farms is two [SkullCavernProgress] on two farm ids here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SkullCavernProgressTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("skull-cavern-progress-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val progress = SkullCavernProgress(store, farm)

    private fun kit(on: SkullCavernProgress = progress) = runBlocking { on.observe().first() }

    private fun completed(domain: String) = runBlocking { store.completedIds(farm, domain).first() }

    /** iOS AC4 (reworded by gate patch 1): per farm, and the day advance takes non-neutral luck back to neutral. */
    @Test
    fun lastKitPerFarmAndLuckResetsOnDayAdvance() = runBlocking {
        DailyDomainRegistrations.registerAll()
        val kitA = RunKit(
            luck = LuckTier.VERY_GOOD, staircases = 10, cherryBombs = 1, bombs = 6, megaBombs = 2, foodServings = 5,
        )
        progress.setLastKit(kitA)
        assertEquals(kitA, kit())
        assertEquals(LuckTier.VERY_GOOD, kit().luck)

        val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val onFarmB = SkullCavernProgress(store, farmB)
        assertEquals("farm B starts empty", RunKit.EMPTY, kit(onFarmB))
        val kitB = RunKit(luck = LuckTier.BAD, staircases = 3)
        onFarmB.setLastKit(kitB)
        assertEquals("farm A is untouched by farm B", kitA, kit())

        store.advanceDay(farm)
        assertEquals("luck back to neutral, the other fields remain", kitA.copy(luck = LuckTier.NEUTRAL), kit())

        assertEquals("only farm A's day advanced", LuckTier.BAD, kit(onFarmB).luck)
        assertEquals(3L, kit(onFarmB).staircases)
    }

    /**
     * A kit-only [SkullCavernProgress.update] writes no luck row: a "Next day" landing between the update's read
     * (yesterday's good luck) and its write (run here from inside the transform, which runs between the two) clears the
     * luck, and the update does not bring it back.
     */
    @Test
    fun aKitOnlyUpdateNeverRestoresLuckTheDayAdvanceCleared() = runBlocking {
        DailyDomainRegistrations.registerAll()
        progress.setLastKit(RunKit(luck = LuckTier.GOOD, staircases = 10))

        val written = progress.update { read ->
            assertEquals("the update read yesterday's luck", LuckTier.GOOD, read.luck)
            runBlocking { store.advanceDay(farm) }
            read.copy(staircases = read.staircases + 1)
        }

        assertEquals(11L, written.staircases)
        assertEquals("the day advance's clear was undone", RunKit(staircases = 11), kit())
        assertEquals("no luck row written", emptyMap<String, Any>(), store.progress(farm, CaveGuideDomains.SKULL_LUCK).first())
    }

    /** iOS review fix V2: several luck flags in the store (never written by the setter) read as the best tier. */
    @Test
    fun bestTierWinsWhenSeveralLuckFlagsAreSet() = runBlocking {
        store.setCompleted(farm, CaveGuideDomains.SKULL_LUCK, "luck.bad", true)
        store.setCompleted(farm, CaveGuideDomains.SKULL_LUCK, "luck.good", true)
        assertEquals(LuckTier.GOOD, kit().luck)
        store.setCompleted(farm, CaveGuideDomains.SKULL_LUCK, "luck.veryBad", true)
        store.setCompleted(farm, CaveGuideDomains.SKULL_LUCK, "luck.veryGood", true)
        assertEquals(LuckTier.VERY_GOOD, kit().luck)
        // The write path's fresh read agrees, and a kit-only update writes no luck row: the four flags stay.
        assertEquals(LuckTier.VERY_GOOD, progress.update { it }.luck)
        assertEquals(
            setOf("luck.bad", "luck.good", "luck.veryBad", "luck.veryGood"), completed(CaveGuideDomains.SKULL_LUCK),
        )
        // An update that changes the luck writes it: one flag left.
        assertEquals(LuckTier.BAD, progress.update { it.copy(luck = LuckTier.BAD) }.luck)
        assertEquals(setOf("luck.bad"), completed(CaveGuideDomains.SKULL_LUCK))
        // A luck write leaves one flag.
        progress.setLuck(LuckTier.VERY_GOOD)
        assertEquals(setOf("luck.veryGood"), completed(CaveGuideDomains.SKULL_LUCK))
    }

    @Test
    fun storageShapes() = runBlocking {
        progress.setLastKit(RunKit(luck = LuckTier.GOOD, staircases = 10, bombs = 6))
        assertEquals(
            """{"bombs":6,"cherryBombs":0,"foodServings":0,"megaBombs":0,"staircases":10}""",
            store.slots(farm, CaveGuideDomains.SKULL_CAVERN, "skull.lastKit").textValue,
        )
        assertEquals(setOf("luck.good"), completed(CaveGuideDomains.SKULL_LUCK))
        assertEquals("luck is not in the kit's domain", emptySet<String>(), completed(CaveGuideDomains.SKULL_CAVERN))

        progress.setLuck(LuckTier.VERY_BAD)
        assertEquals("at most one flag", setOf("luck.veryBad"), completed(CaveGuideDomains.SKULL_LUCK))
        progress.setLuck(LuckTier.NEUTRAL)
        assertEquals("neutral is no flag", emptySet<String>(), completed(CaveGuideDomains.SKULL_LUCK))
        assertEquals("neutral leaves no row", emptyMap<String, Any>(), store.progress(farm, CaveGuideDomains.SKULL_LUCK).first())

        store.setText(farm, CaveGuideDomains.SKULL_CAVERN, "skull.lastKit", """{"staircases":4}""")
        assertEquals("missing keys read as 0", RunKit(staircases = 4), kit())
        store.setText(farm, CaveGuideDomains.SKULL_CAVERN, "skull.lastKit", "not json")
        assertEquals(RunKit.EMPTY, kit())
        store.setText(farm, CaveGuideDomains.SKULL_CAVERN, "skull.lastKit", """{"bombs":6,"staircases":"4"}""")
        assertEquals("a quoted number is the wrong type: the whole kit is unreadable", RunKit.EMPTY, kit())
        store.setText(farm, CaveGuideDomains.SKULL_CAVERN, "skull.lastKit", """{"staircases":4} x""")
        assertEquals("trailing text makes the whole kit unreadable", RunKit.EMPTY, kit())

        progress.setLastKit(RunKit(luck = LuckTier.GOOD, staircases = 1))
        progress.clear()
        assertNull(store.slots(farm, CaveGuideDomains.SKULL_CAVERN, "skull.lastKit").textValue)
        assertEquals(RunKit.EMPTY, kit())
    }

    /**
     * ASV-630: the kit text and the luck flags are one transaction. A store whose clock throws on the last row write of
     * a tier change (every row write reads the clock once) leaves the old kit and luck: after `setLuck` (four clears,
     * then the set), after `setLastKit` and `update` (the text, then those five) and after `clear` (the text, then
     * five clears).
     */
    @Test
    fun aFailedLuckWriteLeavesTheOldTierAndKit() = runBlocking {
        val old = RunKit(luck = LuckTier.GOOD, staircases = 10, bombs = 6)
        progress.setLastKit(old)
        var writesLeft = Int.MAX_VALUE
        val failing = SkullCavernProgress(
            FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io) {
                check(--writesLeft > 0) { LAST_WRITE_FAILS }
                1L
            },
            farm,
        )

        writesLeft = 5
        assertEquals(LAST_WRITE_FAILS, runCatching { failing.setLuck(LuckTier.BAD) }.exceptionOrNull()?.message)
        assertEquals("setLuck threw on its fifth write", 0, writesLeft)
        assertEquals("a half luck write was kept", old, kit())

        writesLeft = 6
        val next = RunKit(luck = LuckTier.BAD, staircases = 3)
        assertEquals(LAST_WRITE_FAILS, runCatching { failing.setLastKit(next) }.exceptionOrNull()?.message)
        assertEquals("setLastKit threw on its sixth write", 0, writesLeft)
        assertEquals("a half kit write was kept", old, kit())

        writesLeft = 6
        assertEquals(LAST_WRITE_FAILS, runCatching { failing.update { next } }.exceptionOrNull()?.message)
        assertEquals("update threw on its sixth write", 0, writesLeft)
        assertEquals("a half update was kept", old, kit())

        writesLeft = 6
        assertEquals(LAST_WRITE_FAILS, runCatching { failing.clear() }.exceptionOrNull()?.message)
        assertEquals("clear threw on its sixth write", 0, writesLeft)
        assertEquals("a half clear was kept", old, kit())
        assertEquals(setOf("luck.good"), completed(CaveGuideDomains.SKULL_LUCK))
    }

    /** Kit and luck writes are edits (iOS sends them past the check-off wrapper): none reports on [FarmStore.writes]. */
    @Test
    fun noKitOrLuckWriteReportsACheckOff() = runBlocking {
        val reports = CopyOnWriteArrayList<FarmWrite>()
        room.scope().launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) { store.writes.collect { reports += it } }

        progress.setLastKit(RunKit(luck = LuckTier.GOOD, staircases = 1))
        progress.setLuck(LuckTier.BAD)
        progress.update { it.copy(luck = LuckTier.VERY_GOOD) }
        progress.clear()

        assertEquals(emptyList<FarmWrite>(), reports.toList())
        // The collector does hear this store.
        store.setCompleted(farm, CaveGuideDomains.SKULL_LUCK, "luck.good", true)
        assertEquals(1, reports.size)
    }

    /**
     * The lock: two [SkullCavernProgress] on one farm each `update { staircases + 1 }` from 10 at once, on two real
     * threads. A Room query callback holds each read of the luck rows, which [SkullCavernProgress.update] makes after
     * the kit's text, until both have read (or [GATE_SECONDS] pass), so both have the kit they will change. Under the per-farm lock the second update reads only after the
     * first wrote 11, so the kit ends at 12. With the lock removed, or the read taken before the lock, both read 10 and
     * both write 11.
     *
     * Its own database (two threads, a query callback) and `io = Dispatchers.IO`, never [RoomTestDb.io] (one thread,
     * which would queue the second writer behind the first). One [SkullCavernProgress] per writer, as two screens on two
     * tabs: they share only the process-wide lock.
     */
    @Test
    fun twoKitChangesOnTwoThreadsBothLand() {
        val reads = CountDownLatch(2)
        val armed = AtomicBoolean(false)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback(
                { sql, args ->
                    if (armed.get() && sql.startsWith(ROWS_READ) && CaveGuideDomains.SKULL_LUCK in args && reads.count > 0) {
                        reads.countDown()
                        reads.await(GATE_SECONDS, TimeUnit.SECONDS)
                    }
                },
                Runnable::run,
            )
            .build()
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard))
            fun racingStore() = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            runBlocking { SkullCavernProgress(racingStore(), racingFarm).setLastKit(RunKit(staircases = 10, bombs = 6)) }
            armed.set(true) // the setup's write is not gated
            val writers = List(2) {
                val writer = SkullCavernProgress(racingStore(), racingFarm)
                pool.submit { runBlocking(Dispatchers.IO) { writer.update { it.copy(staircases = it.staircases + 1) } } }
            }
            writers.forEach { it.get(20, TimeUnit.SECONDS) }
            assertEquals("no read reached the gate: has the luck query changed?", 0L, reads.count)
            val stored = runBlocking { SkullCavernProgress(racingStore(), racingFarm).observe().first() }
            assertEquals("a change was lost: both read 10", RunKit(staircases = 12, bombs = 6), stored)
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    /**
     * A20 on a two-player farm: the viewed player is switched to the farmhand Sam, then the kit is written at once. Both
     * domains are shared, so the rows land under the host (`playerId ""`) and the host reads them.
     */
    @Test
    fun aWriteAfterASwitchToAFarmhandLandsOnTheFarm() = runBlocking {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = coop.addPlayer(farm, "Sam")
        val viewed = SkullCavernProgress(store, farm, ChecklistPlayer(coop))
        assertTrue(coop.setViewedPlayer(farm, sam.id))
        assertEquals("the farmhand is viewed", sam.id, coop.viewedPlayerId(farm))

        viewed.setLastKit(RunKit(luck = LuckTier.GOOD, staircases = 7))

        val rows = room.db.getTrackerProgressDao().allRows(farm)
            .filter { it.domain == CaveGuideDomains.SKULL_CAVERN || it.domain == CaveGuideDomains.SKULL_LUCK }
        assertEquals(
            setOf(
                Triple(CaveGuideDomains.SKULL_CAVERN, SkullCavernProgress.LAST_KIT_ID, ProgressScope.HOST),
                Triple(CaveGuideDomains.SKULL_LUCK, "luck.good", ProgressScope.HOST),
            ),
            rows.mapTo(HashSet()) { Triple(it.domain, it.entityId, it.playerId) },
        )
        assertEquals("the host reads it", RunKit(luck = LuckTier.GOOD, staircases = 7), kit())
    }

    private companion object {
        /** `TrackerProgressDao.rowsOfDomainNow`: the luck read inside [SkullCavernProgress.update]. */
        const val ROWS_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? ORDER BY entityId, playerId"

        const val LAST_WRITE_FAILS = "the last row write fails"

        /** How long the race gate holds a read: 3 s, as ASV-568 (a 1 s gate let an unlocked mutant pass under load). */
        const val GATE_SECONDS = 3L
    }
}
