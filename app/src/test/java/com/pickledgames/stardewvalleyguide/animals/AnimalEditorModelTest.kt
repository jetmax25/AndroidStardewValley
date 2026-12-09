package com.pickledgames.stardewvalleyguide.animals

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
 * ASV-466: [AnimalEditorModel] over a Room [FarmStore]: iOS `AnimalRosterTests.testTheFormAddsAGroupOrANamedAnimalAndEditsInPlace`
 * (`AnimalRosterTests.swift:115` at `034ccf35`) by name with iOS's assertions, plus the ticket's two cases (a blank
 * name keeps its count; editing keeps the type). iOS's check-off hook is the completion flags: a save leaves every one
 * unset. The model has no live collector; every `runBlocking` is under a timeout and [waitForTheLock] holds the test
 * until the farm's animals lock is free.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AnimalEditorModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val book: AnimalsBook = timed { AnimalsBook.load(GuideDataTestFiles.guideData()) }
    private val preferences = context.getSharedPreferences("animal-editor-model-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val roster = AnimalRosterStore(store)
    private val farms = mutableListOf<Long>()
    private val farm: Long = newFarm().also { switchFarm(it) }

    @After
    fun waitForTheLock() {
        timed { farms.forEach { AnimalRosterStore.lockFor(it).withLock { } } }
    }

    private fun newFarm(): Long = timed { store.createFarm("Pelican", FarmType.Standard) }.also { farms += it }

    /** The farm switch the app makes; the preference listener [FarmStore.currentFarm] follows runs on the main looper. */
    private fun switchFarm(id: Long) {
        timed { store.selectFarm(id) }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun editor(entryId: String?): AnimalEditorModel = timed { AnimalEditorModel.load(store, book, entryId) }
    private fun all(farmId: Long = farm): List<RosterEntry> = timed { roster.entries(farmId).first() }
    private fun checkOffs(): Set<String> = timed {
        listOf(AnimalsDomains.ANIMAL_ROSTER, AnimalsDomains.ANIMALS, AnimalsDomains.ANIMAL_CHORES)
            .flatMap { domain -> store.completedIds(farm, domain).first().map { "$domain/$it" } }.toSet()
    }

    @Test
    fun theFormAddsAGroupOrANamedAnimalAndEditsInPlace() {
        val add = editor(null)
        assertEquals("Add animal", add.title)
        assertEquals(book.animals.minByOrNull { it.inGameOrder }?.name, add.choices.first().name)
        assertEquals("pets after the farm animals", listOf("Cat", "Dog", "Turtle"), add.choices.takeLast(3).map { it.name })
        var done = 0
        add.onDone = { done += 1 }
        add.selection.value = add.choices.first { it.id == "white-chicken" }
        add.setCount(2)
        assertTrue(add.asksCount)
        timed { add.save() }
        assertEquals("saving did not leave the form", 1, done)
        val entry = all().first()
        assertEquals(2, entry.count)
        assertNull(entry.name)

        val edit = editor(entry.id)
        assertEquals("Edit animal", edit.title)
        assertEquals("white-chicken", edit.selection.value.id)
        assertEquals(2, edit.count.value)
        edit.name.value = "  Clucky "
        assertFalse("a named animal is one: no count", edit.asksCount)
        timed { edit.save() }
        val edited = checkNotNull(timed { roster.entry(farm, entry.id) })
        assertEquals("Clucky", edited.name)
        assertEquals(1, edited.count)
        assertEquals("an edit added an entry", 1, all().size)
        assertEquals(emptySet<String>(), checkOffs())
    }

    /** RosterEntry's rule through the form: a blank name keeps the count; a name forces 1 (ticket AC). */
    @Test
    fun aBlankNameWithCountThreeStoresCountThree() {
        val add = editor(null)
        add.selection.value = add.choices.first { it.id == "goat" }
        add.name.value = "   "
        add.setCount(3)
        assertTrue(add.asksCount)
        timed { add.save() }
        val entry = all().single()
        assertEquals(3, entry.count)
        assertNull("a blank name is no name", entry.name)
        assertEquals("Goat ×3", book.resolve(entry)?.displayName)
    }

    /** The type is fixed once added: an edit keeps the stored type, its id and its place, whatever the selection. */
    @Test
    fun editingKeepsTheType() {
        val first = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.ANIMAL, "white-chicken", null, 2)
        val second = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.PET, "cat", "Tom", 1)
        timed { roster.add(farm, first) }
        timed { roster.add(farm, second) }
        val edit = editor(first.id)
        assertEquals("Save", edit.saveTitle)
        edit.selection.value = edit.choices.first { it.id == "dog" }
        edit.setCount(4)
        timed { edit.save() }
        assertEquals(
            "an edit changed the type or the order",
            listOf(RosterEntry(first.id, RosterEntry.Kind.ANIMAL, "white-chicken", null, 4), second),
            all(),
        )
    }

    /**
     * iOS `save`'s `else` branch: editing an entry the current farm no longer holds adds a new entry of the form's type,
     * name and count, on the farm current **when the save runs**; the farm the form was opened on is left as it was.
     */
    @Test
    fun editingAnEntryTheCurrentFarmNoLongerHoldsAddsANewEntry() {
        val hen = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.ANIMAL, "white-chicken", "Clucky", 1)
        timed { roster.add(farm, hen) }
        val edit = editor(hen.id)
        edit.name.value = "Henrietta"
        val other = newFarm()
        switchFarm(other)
        var done = 0
        edit.onDone = { done += 1 }
        timed { edit.save() }
        assertEquals(1, done)
        val added = all(other).singleOrNull() ?: error("editing a missing entry added nothing: ${all(other)}")
        assertTrue("the new entry reused the old id", added.id != hen.id)
        assertEquals(RosterEntry(added.id, RosterEntry.Kind.ANIMAL, "white-chicken", "Henrietta", 1), added)
        assertEquals("the save wrote the farm the form was opened on", listOf(hen), all(farm))
    }

    /**
     * Two saves of one add form running at once (a double tap; two real threads, released together) store one entry
     * and leave the form once.
     */
    @Test
    fun twoConcurrentSavesOfAnAddFormStoreOneEntry() {
        val add = editor(null)
        add.selection.value = add.choices.first { it.id == "goat" }
        val done = AtomicInteger(0)
        add.onDone = { done.incrementAndGet() }
        val pool = Executors.newFixedThreadPool(2)
        try {
            val start = CountDownLatch(1)
            val runs = List(2) {
                pool.submit {
                    start.await()
                    runBlocking { withTimeout(TIMEOUT) { add.save() } }
                }
            }
            start.countDown()
            runs.forEach { it.get(TIMEOUT, TimeUnit.MILLISECONDS) }
        } finally {
            pool.shutdownNow()
        }
        assertEquals("two saves stored two entries", 1, all().size)
        assertEquals("the form was left twice", 1, done.get())
    }

    /** A second save after a finished one (the form already left) writes nothing and does not leave it again. */
    @Test
    fun aSecondSaveAfterAFinishedSaveStoresNothing() {
        val add = editor(null)
        add.selection.value = add.choices.first { it.id == "goat" }
        var done = 0
        add.onDone = { done += 1 }
        timed { add.save() }
        timed { add.save() }
        assertEquals("a second save stored a second entry", 1, all().size)
        assertEquals("the form was left twice", 1, done)
    }

    /**
     * A save cancelled while it waits on the farm's roster lock writes nothing and leaves the form open; a retry then
     * stores one entry and leaves the form once.
     */
    @Test
    fun aSaveCancelledWhileWaitingThenRetriedStoresOneEntry() {
        val add = editor(null)
        add.selection.value = add.choices.first { it.id == "goat" }
        var done = 0
        add.onDone = { done += 1 }
        val lock = AnimalRosterStore.lockFor(farm)
        timed { lock.lock() }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            // Undispatched: the save claims the form on this thread before its first suspension.
            val job = scope.launch(start = CoroutineStart.UNDISPATCHED) { add.save() }
            timed { withTimeoutOrNull(WAIT_AT_THE_LOCK) { job.join() } }
            assertTrue("the save finished while the lock was held", job.isActive)
            timed { job.cancelAndJoin() }
        } finally {
            lock.unlock()
            scope.cancel()
        }
        assertEquals("a cancelled save wrote", emptyList<RosterEntry>(), all())
        assertEquals("a cancelled save left the form", 0, done)
        timed { add.save() }
        assertEquals("the retry did not save", 1, all().size)
        assertEquals(1, done)
    }

    /** iOS opens the form with the stored count as it is (`init` does not clamp); only the stepper clamps. */
    @Test
    fun aStoredCountPastTheRangeOpensAsStoredAndTheStepperClamps() {
        val herd = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.ANIMAL, "goat", null, 150)
        timed { roster.add(farm, herd) }
        val edit = editor(herd.id)
        assertEquals(150, edit.count.value)
        edit.setCount(edit.count.value)
        assertEquals(99, edit.count.value)
    }

    /** The stepper stays in 1…99 (iOS `Stepper(in: 1...99)`), and the form's words are iOS's. */
    @Test
    fun theCountStaysInOneToNinetyNineAndTheWordsAreIos() {
        val add = editor(null)
        add.setCount(0)
        assertEquals(1, add.count.value)
        add.setCount(120)
        assertEquals(99, add.count.value)
        assertEquals("Add", add.saveTitle)
        assertEquals("Type", AnimalsText.TYPE)
        assertEquals("Name (optional)", AnimalsText.NAME_OPTIONAL)
        assertEquals("How many: 99", AnimalsText.howMany(add.count.value))
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** How long the cancelled save is given to reach the held lock (it cannot pass it). */
        const val WAIT_AT_THE_LOCK = 500L
    }
}
