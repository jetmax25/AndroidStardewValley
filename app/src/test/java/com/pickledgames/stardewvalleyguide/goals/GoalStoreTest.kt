package com.pickledgames.stardewvalleyguide.goals

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.RacingDb
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicReference

/**
 * ASV-610: a port of iOS's two `GoalStoreTests` at `034ccf35` (FarmStorage's and the app's), by name;
 * `testAGoalIsStoredAsJSONWithAnIndex` is [storesIosBytes].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GoalStoreTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("goal-store-test", Context.MODE_PRIVATE)
    private val trackerDao = room.db.getTrackerProgressDao()
    private val store = FarmStore(room.db.getFarmDao(), trackerDao, preferences, room.io)
    private val farm = room.db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val ids = ArrayDeque((1..20).map { "00000000-0000-0000-0000-%012d".format(it) })
    private val clock = Instant.ofEpochMilli(1_800_000_000_750)
    private val stamp = Instant.ofEpochSecond(1_800_000_000)

    private fun goals(farmId: Long = farm, on: FarmStore = store) =
            GoalStore(on, farmId, now = { clock }, newId = { ids.removeFirst() })

    private suspend fun text(id: String) = store.slots(farm, GoalStore.DOMAIN, id).textValue
    private suspend fun setText(id: String, text: String) = store.setText(farm, GoalStore.DOMAIN, id, text)

    @After
    fun clear() {
        preferences.edit().clear().commit()
        context.deleteDatabase(DISK)
    }

    @Test
    fun storesIosBytes() = runBlocking {
        assertEquals("goal", GoalStore.DOMAIN)
        assertEquals(ProgressScope.SHARED, ProgressScope.of(GoalStore.DOMAIN))
        val goals = goals()
        val goal = goals.add("communityCenter", Season.WINTER, 1)!!
        assertEquals(
                """{"created":"2027-01-15T08:00:00Z","kind":"communityCenter","targetSeason":"winter","targetYear":1}""",
                text(goal.id)
        )
        assertEquals("""["00000000-0000-0000-0000-000000000001"]""", text("index"))
        assertEquals(GoalRecord(goal.id, "communityCenter", Season.WINTER, 1, stamp), goal)

        val open = goals.add("perfection", null, null)!!
        assertEquals("""{"created":"2027-01-15T08:00:00Z","kind":"perfection"}""", text(open.id))
        assertEquals("oldest first", listOf("communityCenter", "perfection"), goals.all().map { it.kind })
    }

    @Test
    fun aHandWrittenPayloadDecodes() = runBlocking {
        setText("g1", """{"kind":"walnutRoom","targetSeason":"summer","targetYear":2,"created":"2027-01-15T08:00:00Z"}""")
        setText("index", """["g1"]""")
        assertEquals(listOf(GoalRecord("g1", "walnutRoom", Season.SUMMER, 2, stamp)), goals().all())
    }

    @Test
    fun goalsArePerFarm() = runBlocking {
        val other = room.db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        val goal = goals().add("communityCenter", Season.WINTER, 1)!!
        assertEquals("farm 1's goal leaked to farm 2", emptyList<GoalRecord>(), goals(other).all())
        val second = goals(other).add("communityCenter", Season.FALL, 2)!!
        assertNotEquals("farm 1's goal does not dedupe farm 2's", goal.id, second.id)
        assertEquals(listOf(goal), goals().all())
    }

    @Test
    fun oneGoalPerKindAndBlankKindsAddNothing() = runBlocking {
        val goals = goals()
        val first = goals.add("perfection", null, null)!!
        assertEquals("unchanged", first, goals.add("perfection", Season.SPRING, 3))
        assertNull(goals.add("  ", null, null))
        assertEquals(1, goals.all().size)
        assertEquals(first, goals.goalOfKind("perfection"))
    }

    @Test
    fun updateAndRemove() = runBlocking {
        val goals = goals()
        val goal = goals.add("communityCenter", Season.WINTER, 1)!!
        assertTrue(goals.update(goal.id, Season.FALL, 2))
        val moved = goals.goal(goal.id)!!
        assertEquals(Season.FALL, moved.targetSeason)
        assertEquals(2, moved.targetYear)
        assertEquals("created stays", goal.created, moved.created)
        assertTrue(goals.update(goal.id, Season.FALL, null))
        assertNull("half a deadline is none", goals.goal(goal.id)!!.targetSeason)
        assertTrue(goals.update(goal.id, Season.FALL, 0))
        assertNull("a year below 1 is none", goals.goal(goal.id)!!.targetSeason)

        goals.remove(goal.id)
        assertEquals(emptyList<GoalRecord>(), goals.all())
        assertNull(text(goal.id))
        assertNull("an empty index is cleared", text("index"))
        assertFalse(goals.update(goal.id, Season.SPRING, 1))
    }

    @Test
    fun goalWritesNeverWriteAFlag() = runBlocking {
        val goals = goals()
        val goal = goals.add("walnutRoom", null, null)!!
        goals.update(goal.id, Season.SUMMER, 1)
        goals.add("perfection", null, null)
        goals.remove(goal.id)
        val rows = trackerDao.allRows(farm).filter { it.domain == GoalStore.DOMAIN }
        assertTrue(rows.isNotEmpty())
        assertTrue(rows.none { it.completed || it.intValue != null })
    }

    @Test
    fun anUndecodablePayloadKeepsItsIndexEntry() = runBlocking {
        setText("future", """{"kind":7}""")
        setText("index", """["future"]""")
        val goals = goals()
        val goal = goals.add("perfection", null, null)!!
        goals.remove(goal.id)
        assertEquals("""["future"]""", text("index"))
        assertEquals(emptyList<GoalRecord>(), goals.all())
    }

    /** A kind this build does not know is never read, never added and never deleted. */
    @Test
    fun anUnknownKindIsSkippedAndKept() = runBlocking {
        val later = """{"created":"2027-01-15T08:00:00Z","kind":"later"}"""
        setText("x", later)
        setText("index", """["x"]""")
        val goals = goals()
        assertNull(goals.goal("x"))
        assertNull(goals.add("later", null, null))
        val goal = goals.add("perfection", null, null)!!
        assertEquals(listOf(goal), goals.all())
        goals.remove(goal.id)
        assertEquals(later, text("x"))
        assertEquals("""["x"]""", text("index"))
    }

    @Test
    fun goalsPersistPerFarmAcrossAReopenOnDisk() = runBlocking {
        var db = onDisk()
        val a = db.getFarmDao().insertFarm(Farm("Farm A", FarmType.Standard))
        val b = db.getFarmDao().insertFarm(Farm("Farm B", FarmType.Standard))
        var on = diskStore(db)
        val goalA = goals(a, on).add("communityCenter", Season.WINTER, 1)!!
        goals(a, on).add("walnutRoom", null, null)
        val goalB = goals(b, on).add("communityCenter", Season.FALL, 2)!!
        db.close()

        db = onDisk()
        on = diskStore(db)
        assertEquals(goalA, goals(a, on).all().first())
        assertEquals(listOf("communityCenter", "walnutRoom"), goals(a, on).all().map { it.kind })
        assertEquals(listOf(goalB), goals(b, on).all())
        db.close()
    }

    @Test
    fun deletingAFarmDeletesOnlyItsGoalRows() = runBlocking {
        val a = room.db.getFarmDao().insertFarm(Farm("Farm A", FarmType.Standard))
        val b = room.db.getFarmDao().insertFarm(Farm("Farm B", FarmType.Standard))
        goals(a).add("perfection", null, null)
        val kept = goals(b).add("walnutRoom", null, null)!!
        fun rows(farmId: Long) = trackerDao.allRows(farmId).count { it.domain == GoalStore.DOMAIN }
        assertEquals("the goal and its index", 2, rows(a))

        assertTrue(store.deleteFarm(a))

        assertEquals("farm A's goals outlived it", 0, rows(a))
        assertEquals(2, rows(b))
        assertEquals(listOf(kept), goals(b).all())
    }

    /** Two adds at once keep both ids in the stored index; without the lock each writes the index it read plus its own. */
    @Test
    fun twoThreadsAddingDifferentKinds_keepBothIds() = RacingDb(context).use { racing ->
        val first = GoalStore(racing.store, racing.farm)
        val second = GoalStore(racing.store, racing.farm)
        val added = racing.race({ first.add("perfection", null, null) }, { second.add("walnutRoom", null, null) })
        assertEquals(added.map { it!!.id }.toSet(), racing.storedIndex(GoalStore.DOMAIN)?.toSet())
    }

    /** Two adds of one kind at once make one goal; without the lock both read "none" and each adds its own. */
    @Test
    fun twoThreadsAddingTheSameKind_makeOneGoal() = RacingDb(context).use { racing ->
        val first = GoalStore(racing.store, racing.farm)
        val second = GoalStore(racing.store, racing.farm)
        val added = racing.race({ first.add("perfection", null, null) }, { second.add("perfection", null, null) })
        assertEquals(1, added.map { it!!.id }.toSet().size)
        assertEquals(1, racing.storedIndex(GoalStore.DOMAIN)?.size)
        runBlocking { assertEquals(1, first.all().size) }
    }

    /**
     * An update racing a remove never brings the goal back. The update's write is held before its transaction until the
     * remove has had a second to finish: without the lock the remove finishes first and the held write then restores the
     * goal's text; with it the remove waits for the update.
     */
    @Test
    fun anUpdateRacingARemove_doesNotBringTheGoalBack() {
        val hold = AtomicReference<CountDownLatch?>(null)
        val held = CountDownLatch(1)
        val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryCallback({ sql, _ ->
                    val release = hold.get()
                    if (release != null && sql.startsWith("BEGIN") && Thread.currentThread().name.startsWith(UPDATER)) {
                        hold.set(null)
                        held.countDown()
                        release.await(10, TimeUnit.SECONDS)
                    }
                }, Runnable::run)
                .build()
        val updater = Executors.newSingleThreadExecutor { Thread(it, UPDATER) }
        val pool = Executors.newFixedThreadPool(2)
        try {
            val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            fun on(io: CoroutineDispatcher) =
                    FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, io)
            val updating = GoalStore(on(updater.asCoroutineDispatcher()), farmId)
            val removing = GoalStore(on(Dispatchers.IO), farmId)
            val goal = runBlocking { removing.add("communityCenter", Season.WINTER, 1)!! }

            val release = CountDownLatch(1)
            hold.set(release)
            val update = pool.submit<Boolean> { runBlocking { updating.update(goal.id, Season.FALL, 2) } }
            assertTrue("the update never reached its write", held.await(10, TimeUnit.SECONDS))
            val remove = pool.submit { runBlocking { removing.remove(goal.id) } }
            try {
                remove.get(1, TimeUnit.SECONDS)
            } catch (_: TimeoutException) {
                // With the lock the remove waits for the held update.
            }
            release.countDown()
            update.get(10, TimeUnit.SECONDS)
            remove.get(10, TimeUnit.SECONDS)

            runBlocking {
                assertNull("the removed goal is back", on(Dispatchers.IO).slots(farmId, GoalStore.DOMAIN, goal.id).textValue)
                assertEquals(emptyList<GoalRecord>(), removing.all())
            }
        } finally {
            pool.shutdownNow()
            updater.shutdownNow()
            db.close()
        }
    }

    private fun onDisk(): StardewDatabase =
            Room.databaseBuilder(context, StardewDatabase::class.java, DISK).allowMainThreadQueries().build()

    private fun diskStore(db: StardewDatabase) =
            FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)

    private companion object {
        const val DISK = "goal-store-test.db"
        const val UPDATER = "goal-updater"
    }
}
