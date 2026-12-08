package com.pickledgames.stardewvalleyguide.animals

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * ASV-465: [AnimalRosterStore] over a Room [FarmStore]: iOS `AnimalRosterTests` at `034ccf35`
 * (`testAddEditRemovePersistAndSurviveANewViewModel`, `testTheRosterIsPerFarm`,
 * `testRemovingAnAnimalWithTickedChoresIsAnEditNotACheckOff`, `testAnEntryWhoseTypeIsGoneIsNotDrawnAndItsRecordStays`)
 * at the store level (the roster model is ASV-466), the stored bytes and the per-farm lock.
 *
 * Every `runBlocking` is under [withTimeout]; [waitForTheLock] holds the test until each farm's animals lock is free.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AnimalRosterStoreTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("animal-roster-store-test", Context.MODE_PRIVATE)
    private val farmDao = room.db.getFarmDao()
    private val store = FarmStore(farmDao, room.db.getTrackerProgressDao(), preferences, room.io)
    private val roster = AnimalRosterStore(store)
    private val farms = mutableListOf<Long>()
    private val farm = farmDao.insertFarm(Farm("A", FarmType.Standard)).also { farms += it }

    @After
    fun waitForTheLock() {
        timed { farms.forEach { AnimalRosterStore.lockFor(it).withLock { } } }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun entry(typeId: String, name: String? = null, count: Int = 1, kind: RosterEntry.Kind = RosterEntry.Kind.ANIMAL) =
        RosterEntry(RosterEntry.newId(), kind, typeId, name, count)

    private fun text(domain: String, id: String, farmId: Long = farm): String? =
        timed { store.slots(farmId, domain, id).textValue }

    private fun all(farmId: Long = farm): List<RosterEntry> = timed { roster.entries(farmId).first() }

    @Test
    fun theDomainsKeysAndChoreIdsAreIosStringsAndShared() {
        assertEquals("animalRoster", AnimalsDomains.ANIMAL_ROSTER)
        assertEquals("animalChores", AnimalsDomains.ANIMAL_CHORES)
        assertEquals("animals", AnimalsDomains.ANIMALS)
        for (domain in listOf(AnimalsDomains.ANIMAL_ROSTER, AnimalsDomains.ANIMAL_CHORES, AnimalsDomains.ANIMALS)) {
            assertEquals(domain, ProgressScope.SHARED, ProgressScope.of(domain))
        }
        assertEquals("index", AnimalRosterStore.INDEX_ID)
        assertEquals("keptInside", AnimalsKeys.KEPT_INSIDE)
        assertEquals("on", AnimalsKeys.ON)
        assertEquals("lastCollected.E.(O)176", AnimalsKeys.lastCollected("E", "(O)176"))
        assertEquals("E.pet", AnimalChore.Pet.id("E"))
        assertEquals("E.feed", AnimalChore.Feed.id("E"))
        assertEquals("E.collect.(O)176", AnimalChore.Collect("(O)176").id("E"))
        assertFalse(AnimalsKeys.isPersistable("(O)UNSOURCED_x"))
        assertTrue(AnimalsKeys.isPersistable("(O)176"))
    }

    @Test
    fun anEntryIsNormalisedAsIosInit() {
        val named = RosterEntry("A", RosterEntry.Kind.ANIMAL, "white-cow", "  Daisy ", 5)
        assertEquals("Daisy", named.name)
        assertEquals("a named entry is one animal", 1, named.count)
        val blank = RosterEntry("A", RosterEntry.Kind.ANIMAL, "white-cow", "   ", 0)
        assertNull(blank.name)
        assertEquals(1, blank.count)
        assertEquals(3, blank.renamed(null, 3).count)
        assertEquals(1, blank.renamed("Moo", 3).count)
        val id = RosterEntry.newId()
        UUID.fromString(id)
        assertEquals("a new id is upper case, as `UUID().uuidString`", id.uppercase(), id)
    }

    @Test
    fun addEditRemovePersistAndSurviveANewStore() {
        val hens = entry("white-chicken", count = 2)
        val cow = entry("white-cow", name = "Daisy", count = 5)
        timed { roster.add(farm, hens) }
        timed { roster.add(farm, cow) }
        assertEquals(1, cow.count)
        assertEquals(listOf(hens, cow), all())
        assertEquals("[\"${hens.id}\",\"${cow.id}\"]", text(AnimalsDomains.ANIMAL_ROSTER, "index"))

        assertTrue(timed { roster.update(farm, hens.renamed(null, 3)) })
        assertEquals(
            "an edit did not survive a new store",
            listOf(3, 1), timed { AnimalRosterStore(store).entries(farm).first() }.map { it.count },
        )

        timed { roster.remove(farm, cow.id) }
        assertEquals("a removal did not survive a new store", listOf(hens.id), timed { AnimalRosterStore(store).entries(farm).first() }.map { it.id })
        assertNull(text(AnimalsDomains.ANIMAL_ROSTER, cow.id))
        assertFalse("update writes only an existing entry", timed { roster.update(farm, cow) })
        assertNull(text(AnimalsDomains.ANIMAL_ROSTER, cow.id))
        assertEquals(emptySet<String>(), timed { store.completedIds(farm, AnimalsDomains.ANIMAL_ROSTER).first() })

        timed { roster.remove(farm, hens.id) }
        assertNull("an empty index clears the text", text(AnimalsDomains.ANIMAL_ROSTER, "index"))
    }

    @Test
    fun theRosterIsPerFarm() {
        val other = farmDao.insertFarm(Farm("B", FarmType.Standard)).also { farms += it }
        val clucky = entry("white-chicken", name = "Clucky")
        timed { roster.add(farm, clucky) }
        assertEquals("farm B sees farm A's roster", emptyList<RosterEntry>(), all(other))
        val cat = entry("cat", kind = RosterEntry.Kind.PET)
        timed { roster.add(other, cat) }
        assertEquals(listOf(cat), all(other))
        assertEquals("farm A's roster changed", listOf(clucky), all())
    }

    /** Removing writes texts only: no chore flag changes, its last-collected days go, the other entries' stay. */
    @Test
    fun removingAnAnimalWithTickedChoresIsAnEditNotACheckOff() {
        val hen = entry("white-chicken", name = "Clucky")
        val goat = entry("goat")
        timed { roster.add(farm, hen) }
        timed { roster.add(farm, goat) }
        timed {
            store.setCompleted(farm, AnimalsDomains.ANIMAL_CHORES, AnimalChore.Pet.id(hen.id), true)
            store.setCompleted(farm, AnimalsDomains.ANIMAL_CHORES, AnimalChore.Collect("(O)176").id(hen.id), true)
            store.setText(farm, AnimalsDomains.ANIMALS, AnimalsKeys.lastCollected(hen.id, "(O)176"), "3")
            store.setCompleted(farm, AnimalsDomains.ANIMAL_CHORES, AnimalChore.Collect("(O)436").id(goat.id), true)
            store.setText(farm, AnimalsDomains.ANIMALS, AnimalsKeys.lastCollected(goat.id, "(O)436"), "3")
        }
        val flags = timed { store.completedIds(farm, AnimalsDomains.ANIMAL_CHORES).first() }
        assertEquals(3, flags.size)

        timed { roster.remove(farm, hen.id) }

        assertEquals("removing an animal changed a chore flag", flags, timed { store.completedIds(farm, AnimalsDomains.ANIMAL_CHORES).first() })
        assertNull("its last-collected day stayed", text(AnimalsDomains.ANIMALS, AnimalsKeys.lastCollected(hen.id, "(O)176")))
        assertEquals("another entry's day went", "3", text(AnimalsDomains.ANIMALS, AnimalsKeys.lastCollected(goat.id, "(O)436")))
        assertNull(text(AnimalsDomains.ANIMAL_ROSTER, hen.id))
        assertEquals(listOf(goat), all())
    }

    @Test
    fun anEntryWhoseTypeIsGoneIsNotDrawnAndItsRecordStays() {
        val book = timed { AnimalsBook.load(GuideDataTestFiles.guideData()) }
        val ghost = entry("no-such-animal")
        val goat = entry("goat")
        timed { roster.add(farm, ghost) }
        timed { roster.add(farm, goat) }
        assertEquals(listOf("Goat"), book.resolved(all(), alphabetical = false).map { it.displayName })
        assertNotNull(timed { roster.entry(farm, ghost.id) })
        assertEquals(listOf(ghost, goat), all())
    }

    /** LANES rule 10: iOS `JSONEncoder` with `.sortedKeys`, a nil name left out, `/` written `\/`. */
    @Test
    fun theStoredTextIsIosBytes() {
        val hen = RosterEntry("8E4A3C1B-0000-4000-8000-000000000001", RosterEntry.Kind.ANIMAL, "white-chicken", "Hen", 1)
        val group = RosterEntry("8E4A3C1B-0000-4000-8000-000000000002", RosterEntry.Kind.PET, "cat", null, 2)
        timed { roster.add(farm, hen) }
        timed { roster.add(farm, group) }
        assertEquals(
            "{\"count\":1,\"id\":\"8E4A3C1B-0000-4000-8000-000000000001\",\"kind\":\"animal\",\"name\":\"Hen\",\"typeId\":\"white-chicken\"}",
            text(AnimalsDomains.ANIMAL_ROSTER, hen.id),
        )
        assertEquals(
            "{\"count\":2,\"id\":\"8E4A3C1B-0000-4000-8000-000000000002\",\"kind\":\"pet\",\"typeId\":\"cat\"}",
            text(AnimalsDomains.ANIMAL_ROSTER, group.id),
        )
        assertEquals(
            "[\"8E4A3C1B-0000-4000-8000-000000000001\",\"8E4A3C1B-0000-4000-8000-000000000002\"]",
            text(AnimalsDomains.ANIMAL_ROSTER, "index"),
        )
        assertEquals(
            "{\"count\":1,\"id\":\"A\",\"kind\":\"animal\",\"name\":\"a\\/b \\\"c\\\"\",\"typeId\":\"goat\"}",
            RosterEntry("A", RosterEntry.Kind.ANIMAL, "goat", "a/b \"c\"", 1).encode(),
        )
    }

    /** iOS `Codable`: a wrong type, an unknown kind or a missing required key is unreadable; unknown keys and a null name read. */
    @Test
    fun decodeReadsAsSwiftsDecoderDoes() {
        val good = "{\"count\":0,\"extra\":[1],\"id\":\"A\",\"kind\":\"pet\",\"name\":null,\"typeId\":\"cat\"}"
        val read = RosterEntry.decode(good)!!
        assertEquals("A", read.id)
        assertEquals(RosterEntry.Kind.PET, read.kind)
        assertNull(read.name)
        assertEquals("stored values are kept as decoded", 0, read.count)
        for (bad in listOf(
            good.replace("\"count\":0", "\"count\":\"0\""),
            good.replace("\"pet\"", "\"bird\""),
            good.replace("\"id\":\"A\",", ""),
            good.replace("\"typeId\":\"cat\"", "\"typeId\":7"),
            "$good x",
            "[]",
        )) {
            assertNull(bad, RosterEntry.decode(bad))
        }
    }

    @Test
    fun anUnreadableIdIsSkippedAndPrunedOnTheNextWrite() {
        val a = entry("goat")
        timed { roster.add(farm, a) }
        timed {
            store.setText(farm, AnimalsDomains.ANIMAL_ROSTER, "bad", "{\"id\":\"bad\"}")
            store.setText(farm, AnimalsDomains.ANIMAL_ROSTER, "index", "[\"${a.id}\",\"bad\",\"missing\",\"index\"]")
        }
        assertEquals(listOf(a), all())
        val b = entry("pig")
        timed { roster.add(farm, b) }
        assertEquals("[\"${a.id}\",\"${b.id}\"]", text(AnimalsDomains.ANIMAL_ROSTER, "index"))
    }

    /**
     * The lock (LANES rule 2): two stores on one farm add at once on two real threads. A Room query callback holds each
     * fresh roster read inside `add` until both writers have read (`PlantingsStoreTest.twoAddsOnTwoThreadsKeepBothInTheIndex`).
     * Under the per-farm lock the second `add` reads only after the first wrote its index, so both ids end in it.
     * Without the lock both read an index holding only their own id and the second index write drops the first.
     *
     * Its own database and `io` = [Dispatchers.IO] on a two-thread pool, never [RoomTestDb.io] (one thread, which would
     * queue the second writer behind the first).
     */
    @Test
    fun twoConcurrentAddsKeepBothInTheIndex() {
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (sql.startsWith(DOMAIN_READ) && AnimalsDomains.ANIMAL_ROSTER in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        fun racingStore() = AnimalRosterStore(FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO))
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard)).also { farms += it }
            val entries = listOf(entry("goat"), entry("pig"))
            // One store per writer, as two screens on two tabs: they share only the process-wide lock.
            val calls = entries.map { e ->
                val writer = racingStore()
                pool.submit { runBlocking(Dispatchers.IO) { withTimeout(TIMEOUT) { writer.add(racingFarm, e) } } }
            }
            calls.forEach { it.get(20, TimeUnit.SECONDS) }
            val stored = timed { racingStore().entries(racingFarm).first() }.map { it.id }
            assertEquals(entries.map { it.id }.toSet(), stored.toSet())
            assertEquals(2, stored.size)
        } finally {
            pool.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** `TrackerProgressDao.observeDomain`, the fresh read inside [AnimalRosterStore.add]. */
        const val DOMAIN_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"
    }
}
