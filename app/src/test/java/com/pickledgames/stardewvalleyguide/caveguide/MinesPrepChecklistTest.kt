package com.pickledgames.stardewvalleyguide.caveguide

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.DailyDomains
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.Callable
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-568: [MinesPrepChecklist] over a Room [FarmStore] and the shipped prep table. Ports iOS (at `034ccf35`)
 * `MinesPrepChecklistTests.swift` by name (all four); the two-thread case is Android's (the sprint's lock rule).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MinesPrepChecklistTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("mines-prep-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val prepTable = runBlocking { MinesTables.of(GuideDataTestFiles.guideData()).prep }

    private fun checklist(farmId: Long = farm, on: FarmStore = store) = MinesPrepChecklist(on, farmId, prepTable)

    private fun text(id: String) = runBlocking { store.slots(farm, CaveGuideDomains.MINES_PREP, id).textValue }

    /** iOS AC7: "day advance" is the app's `FarmStore.advanceDay`, after the daily domains are registered. */
    @Test
    fun dayAdvanceClearsChecksButKeepsCustomItems() = runBlocking {
        DailyDomainRegistrations.registerAll()
        assertTrue(CaveGuideDomains.MINES_PREP in DailyDomains.all)
        assertFalse("deepest floor and treasure must survive a day", CaveGuideDomains.MINES in DailyDomains.all)

        val prep = checklist()
        val bomb = prep.categories.first { it.id == MinePrepKind.BOMBS }.itemIds.first()
        prep.setChecked(bomb, true)
        assertTrue(prep.addCustomItem("Extra torches"))
        prep.setCustomChecked("Extra torches", true)
        val mines = MinesProgress(store, farm)
        mines.setDeepestFloor(50)
        mines.setTreasureCollected(50, true)

        store.advanceDay(farm)

        assertFalse(prep.isChecked(bomb))
        assertFalse(prep.isCustomChecked("Extra torches"))
        assertEquals(listOf("Extra torches"), prep.customItems())
        val state = mines.observe().first()
        assertEquals(50, state.deepestFloor)
        assertEquals(setOf(50), state.treasureCollected)
    }

    @Test
    fun categoriesComeFromTheDataInOrder() {
        val prep = checklist()
        val kinds = listOf(
            MinePrepKind.FOOD, MinePrepKind.HEALING, MinePrepKind.BOMBS, MinePrepKind.STAIRCASES, MinePrepKind.WEAPON,
            MinePrepKind.OTHER,
        )
        assertEquals(kinds.filter { kind -> prep.categories.any { it.id == kind } }, prep.categories.map { it.id })
        assertEquals(prep.categories.map { it.inGameOrder }.sorted(), prep.categories.map { it.inGameOrder })
        assertFalse(prep.categories.isEmpty())
    }

    @Test
    fun customItemsStorageShape() = runBlocking {
        val prep = checklist()
        assertEquals(emptyList<String>(), prep.customItems())
        prep.addCustomItem("Torches")
        assertFalse("duplicates are ignored", prep.addCustomItem("  Torches "))
        assertFalse("blank lines are ignored", prep.addCustomItem("   "))
        prep.addCustomItem("Ladder \"spare\"")
        assertEquals("""["Torches","Ladder \"spare\""]""", text(MinesPrepChecklist.CUSTOM_ID))
        assertEquals(listOf("Torches", "Ladder \"spare\""), prep.customItems())

        prep.setCustomChecked("Torches", true)
        prep.removeCustomItem("Torches")
        assertEquals(listOf("Ladder \"spare\""), prep.customItems())
        assertFalse(prep.isCustomChecked("Torches"))
        prep.removeCustomItem("Ladder \"spare\"")
        assertNull(text(MinesPrepChecklist.CUSTOM_ID))
        // Review of #355: removing an unchecked line clears nothing and writes no flag row.
        assertFalse(prep.isCustomChecked("Ladder \"spare\""))
        assertEquals(
            "removing an unchecked line wrote its flag", emptySet<String>(),
            store.progress(farm, CaveGuideDomains.MINES_PREP).first().keys,
        )

        store.setText(farm, CaveGuideDomains.MINES_PREP, MinesPrepChecklist.CUSTOM_ID, "not json")
        assertEquals("unreadable text reads as no lines", emptyList<String>(), prep.customItems())
        // Foundation's `JSONEncoder` escapes `/` (LANES rule 10).
        assertEquals("""["Rope\/ladder"]""", MinesPrepChecklist.encode(listOf("Rope/ladder")))
        assertEquals(listOf("Rope/ladder"), MinesPrepChecklist.decode("""["Rope\/ladder"]"""))
    }

    /** iOS switches one store between farm keys 1 and 2; here two farms of one store. */
    @Test
    fun resetChecksAndPerFarmIsolation() = runBlocking {
        val farm2 = farmDao.insertFarm(Farm("B", FarmType.Standard))
        val prep = checklist()
        val item = "(O)286"
        prep.toggle(item)
        assertTrue(prep.isChecked(item))
        assertFalse(checklist(farm2).isChecked(item))
        assertTrue(prep.isChecked(item))
        prep.addCustomItem("Torch")
        prep.toggleCustom("Torch")
        checklist(farm2).toggle(item)
        prep.resetChecks()
        assertFalse(prep.isChecked(item))
        assertFalse(prep.isCustomChecked("Torch"))
        assertEquals("Reset keeps the lines", listOf("Torch"), prep.customItems())
        assertTrue("Reset is per farm", checklist(farm2).isChecked(item))
    }

    /** [removeCustomItem] is an edit (ASV-603's carry, pinned by ASV-630): clearing a set check reports nothing. */
    @Test
    fun removingACheckedCustomLineReportsNoCheckOff() = runBlocking {
        val prep = checklist()
        val reports = reports()
        prep.addCustomItem("Torch")
        prep.setCustomChecked("Torch", true)
        assertEquals("the collector hears the box", 1, reports.size)
        reports.clear()

        prep.removeCustomItem("Torch")

        assertFalse(prep.isCustomChecked("Torch"))
        assertEquals(emptyList<FarmWrite>(), reports.toList())
    }

    /** [resetChecks] is an edit, as above: clearing every set check reports nothing. */
    @Test
    fun resetChecksReportsNoCheckOff() = runBlocking {
        val prep = checklist()
        val reports = reports()
        prep.toggle("(O)286")
        prep.addCustomItem("Torch")
        prep.toggleCustom("Torch")
        assertEquals("the collector hears the boxes", 2, reports.size)
        reports.clear()

        prep.resetChecks()

        assertFalse(prep.isChecked("(O)286"))
        assertFalse(prep.isCustomChecked("Torch"))
        assertEquals(emptyList<FarmWrite>(), reports.toList())
    }

    /** Every report of [store] from now on, kept on the writer's thread. */
    private fun reports(): MutableList<FarmWrite> {
        val reports = CopyOnWriteArrayList<FarmWrite>()
        room.scope().launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) { store.writes.collect { reports += it } }
        return reports
    }

    /**
     * The lock: two [MinesPrepChecklist]s on one farm add "Torch" and "Rope" at once on two real threads. A Room query
     * callback holds each read of the `custom` row until both have read (or [GATE_SECONDS] pass), as `MinesProgressTest`
     * (3 s, not its 1 s: under a loaded machine the second thread's first read once came after 1 s, and the unlocked
     * mutation passed). Under the per-farm lock the second add reads only after the first wrote, so both lines stay.
     * With the lock removed, or the read taken before the lock, both read the empty array and the second write drops
     * the first line.
     *
     * Its own database (two threads, a query callback) and `io = Dispatchers.IO`, never [RoomTestDb.io] (one thread,
     * which would queue the second writer behind the first).
     */
    @Test
    fun twoAddsOnTwoThreadsKeepBothLines() {
        val reads = CountDownLatch(2)
        val armed = AtomicBoolean(false)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback(
                { sql, args ->
                    if (armed.get() && sql.startsWith(ROW_READ) && MinesPrepChecklist.CUSTOM_ID in args &&
                        reads.count > 0
                    ) {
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
            armed.set(true)
            // One checklist per add, as two screens on two tabs: they share only the process-wide lock.
            val adds = listOf("Torch", "Rope").map { line ->
                val writer = checklist(racingFarm, racingStore())
                pool.submit(Callable { runBlocking(Dispatchers.IO) { writer.addCustomItem(line) } })
            }
            adds.forEach { assertTrue("an add refused its line", it.get(20, TimeUnit.SECONDS)) }
            val lines = runBlocking { checklist(racingFarm, racingStore()).customItems() }
            assertEquals("a line was lost: both read the empty array", setOf("Torch", "Rope"), lines.toSet())
            assertEquals(2, lines.size)
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    /** Review of #355: a second tap unticks, for a suggested item and for a custom line. */
    @Test
    fun aSecondToggleUnticks() = runBlocking {
        val prep = checklist()
        prep.addCustomItem("Torch")
        prep.toggle("(O)286")
        prep.toggleCustom("Torch")
        assertTrue(prep.isChecked("(O)286"))
        assertTrue(prep.isCustomChecked("Torch"))
        prep.toggle("(O)286")
        prep.toggleCustom("Torch")
        assertFalse("the item's second tap did not untick", prep.isChecked("(O)286"))
        assertFalse("the line's second tap did not untick", prep.isCustomChecked("Torch"))
    }

    /**
     * Review of #355 (R2): iOS decodes `[String]` or nothing; every other shape of the `custom` text reads as no lines
     * (as `TrackerDomainIndexTest.anIndexThatIsNotAJsonArrayOfStringsReadsAsEmpty`).
     */
    @Test
    fun customLinesThatAreNotAJsonArrayOfStringsReadAsNone() = runBlocking {
        val prep = checklist()
        for (bad in listOf("not json", "[1,2]", "[\"a\",null]", "{\"a\":1}", "[\"a\"] trailing")) {
            store.setText(farm, CaveGuideDomains.MINES_PREP, MinesPrepChecklist.CUSTOM_ID, bad)
            assertEquals(bad, emptyList<String>(), prep.customItems())
            assertEquals(bad, emptyList<String>(), MinesPrepChecklist.decode(bad))
        }
    }

    /**
     * A20 on a two-player farm (as `MinesProgressTest.aWriteAfterASwitchToAFarmhandLandsOnTheFarm`): the viewed player
     * is switched to the farmhand Sam, then a box and a line are written at once. `minesPrep` is shared, so the rows
     * land under the host (`playerId ""`) and the host reads them.
     */
    @Test
    fun aWriteAfterASwitchToAFarmhandLandsOnTheFarm() = runBlocking {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
        val sam = coop.addPlayer(farm, "Sam")
        val viewed = MinesPrepChecklist(store, farm, prepTable, ChecklistPlayer(coop))
        assertTrue(coop.setViewedPlayer(farm, sam.id))
        assertEquals("the farmhand is viewed", sam.id, coop.viewedPlayerId(farm))

        viewed.toggle("(O)286")
        viewed.addCustomItem("Torch")

        val rows = room.db.getTrackerProgressDao().allRows(farm).filter { it.domain == CaveGuideDomains.MINES_PREP }
        assertEquals(
            setOf("item.(O)286" to ProgressScope.HOST, MinesPrepChecklist.CUSTOM_ID to ProgressScope.HOST),
            rows.map { it.entityId to it.playerId }.toSet(),
        )
        val host = checklist().observe().first()
        assertTrue("the host reads the box", host.isChecked("(O)286"))
        assertEquals(listOf("Torch"), host.customItems)
    }

    private companion object {
        /** How long the first read waits for the second; the locked run always waits it out once. */
        const val GATE_SECONDS = 3L

        /** `TrackerProgressDao.find`, the fresh read inside [MinesPrepChecklist.addCustomItem]. */
        const val ROW_READ =
            "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND entityId = ? AND playerId = ?"
    }
}
