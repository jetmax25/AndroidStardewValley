package com.pickledgames.stardewvalleyguide.animals

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checkoff.CheckSound
import com.pickledgames.stardewvalleyguide.checkoff.CheckSoundPlayer
import com.pickledgames.stardewvalleyguide.checkoff.CheckSounds
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.DailyDomainRegistrations
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.FarmWrite
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * ASV-465: [AnimalChoresModel] over a Room [FarmStore] and the bundled tables: every case of iOS `AnimalChoresTests`
 * (`Packages/AnimalsFeature/Tests/AnimalsFeatureTests/AnimalChoresTests.swift` at `034ccf35`) by name, the day advance
 * through [FarmStore.advanceDay] with [DailyDomainRegistrations.registerAll], and the toggle's lock.
 *
 * The model's state follows the store asynchronously, so each check waits for the state it expects ([until]) and fails
 * with its message after [TIMEOUT]. Every `runBlocking` is under a timeout; [waitForTheLock] holds the test until each
 * farm's animals lock is free.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AnimalChoresModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val book: AnimalsBook = timed { AnimalsBook.load(GuideDataTestFiles.guideData()) }
    private val preferences = context.getSharedPreferences("animal-chores-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listOptions = context.getSharedPreferences("animal-chores-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val roster = AnimalRosterStore(store)
    private val farms = mutableListOf<Long>()
    private val farm: Long = newFarm().also { timed { store.selectFarm(it) } }

    init {
        // StardewApp registers the daily domains at launch; the test stands in for it (iOS `AnimalsTestBed.init`).
        DailyDomainRegistrations.registerAll()
    }

    @After
    fun waitForTheLock() {
        timed { farms.forEach { AnimalRosterStore.lockFor(it).withLock { } } }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun newFarm(): Long = timed { store.createFarm("Pelican", FarmType.Standard) }.also { farms += it }

    private fun setDate(day: Int, season: Season, farmId: Long = farm) =
        timed { store.updateContext(farmId) { it.copy(day = day, season = season, year = 1) } }

    /** The farm switch the app makes; the preference listener [FarmStore.currentFarm] follows runs on the main looper. */
    private fun switchFarm(id: Long) {
        timed { store.selectFarm(id) }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** Adds an entry straight to the store, as the form does (iOS `AnimalsTestBed.add`). */
    private fun add(
        typeId: String, kind: RosterEntry.Kind = RosterEntry.Kind.ANIMAL, name: String? = null, count: Int = 1,
    ): RosterEntry {
        val entry = RosterEntry(RosterEntry.newId(), kind, typeId, name, count)
        timed { roster.add(farm, entry) }
        return entry
    }

    private fun model() = AnimalChoresModel(store, book, ListDisplayOptionsStore(listOptions), room.scope(Dispatchers.Default))

    /** The model's state once [check] holds; fails with [message] and the last state after [TIMEOUT]. */
    private fun AnimalChoresModel.until(message: String = "", check: (AnimalChoresState) -> Boolean): AnimalChoresState =
        runBlocking { withTimeoutOrNull(TIMEOUT) { state.first { it.isLoaded && check(it) } } }
            ?: run { fail("$message; last state: ${state.value}"); throw AssertionError() }

    private fun AnimalChoresState.titles(entry: RosterEntry): List<String> =
        rows.filter { it.entryId == entry.id }.map { it.title }

    private fun AnimalChoresState.row(id: String): AnimalChoreRow? = rows.firstOrNull { it.id == id }

    private fun text(domain: String, id: String): String? = timed { store.slots(farm, domain, id).textValue }
    private fun isCompleted(id: String): Boolean = timed { store.slots(farm, AnimalsDomains.ANIMAL_CHORES, id).completed }
    private fun completedChores(): Set<String> = timed { store.completedIds(farm, AnimalsDomains.ANIMAL_CHORES).first() }

    /** "Mark all petted" ticks one chore per pet, and the check sound plays once (iOS, ASV-632). */
    @Test
    fun markAllPettedSoundsOnce() {
        listOf("white-chicken", "white-cow", "brown-chicken").forEach { add(it) }
        val played = mutableListOf<CheckSound>()
        val sounds = object : CheckSounds {
            override fun play(sound: CheckSound) {
                played += sound
            }

            override fun release() = Unit
        }
        val player = CheckSoundPlayer(flowOf(false), { true }, sounds, { 0L })
        val reports = mutableListOf<FarmWrite>()
        room.scope().launch(Dispatchers.Unconfined, CoroutineStart.UNDISPATCHED) { store.writes.collect { reports += it } }

        assertEquals(3, timed { model().markAllPetted() })
        timed { reports.forEach { player.onWrite(it) } }

        assertEquals("one report per pet", 3, reports.size)
        assertEquals(listOf(CheckSound.Check), played)
    }

    // AC3 Feed

    @Test
    fun feedAppearsInWinterAndNotInSummerUnlessKeptInside() {
        val cow = add("white-cow", name = "Daisy")
        val cat = add("cat", kind = RosterEntry.Kind.PET)
        setDate(5, Season.SUMMER)
        val model = model()
        model.until("Feed in Summer") { it.titles(cow) == listOf("Pet Daisy", "Collect Milk from Daisy") }

        setDate(5, Season.WINTER)
        val winter = model.until("no Feed in Winter") { "Feed Daisy" in it.titles(cow) }
        assertEquals("a pet is petted, never fed", listOf("Pet Cat"), winter.titles(cat))

        setDate(5, Season.SUMMER)
        timed { model.setKeptInside(true) }
        model.until("no Feed in Summer with the animals kept inside") { "Feed Daisy" in it.titles(cow) && it.keptInside }
        assertEquals("on", text(AnimalsDomains.ANIMALS, "keptInside"))
        assertEquals("Kept inside is a check-off", emptySet<String>(), completedChores())

        val other = newFarm()
        switchFarm(other)
        model.until("Kept inside is per farm") { it.farmId == other && !it.keptInside }
        switchFarm(farm)
        model.until { it.farmId == farm && it.keptInside }
        timed { model.setKeptInside(false) }
        assertNull(text(AnimalsDomains.ANIMALS, "keptInside"))
        model.until { !it.keptInside && "Feed Daisy" !in it.titles(cow) }
    }

    // AC3 Collect

    /** Sheep give Wool every 3 days: collected on day D, it is due on D+3 and not on D+1 or D+2. */
    @Test
    fun collectForAThreeDayProductAppearsOnlyOnDayThreeAfterTheLastCollection() {
        val sheep = add("sheep", name = "Woolly")
        val collect = AnimalChore.Collect("(O)440").id(sheep.id)
        setDate(4, Season.SPRING)
        val model = model()
        model.until("never collected is due") { "Collect Wool from Woolly" in it.titles(sheep) }

        assertEquals(true, timed { model.toggle(collect) })
        assertEquals("spring 4 is day 3", "3", text(AnimalsDomains.ANIMALS, "lastCollected.${sheep.id}.(O)440"))
        model.until("a ticked Collect left the list") { it.row(collect)?.isChecked == true }

        timed { store.advanceDay(farm) } // D+1
        model.until("due on D+1") { "Collect Wool from Woolly" !in it.titles(sheep) }
        timed { store.advanceDay(farm) } // D+2
        model.until("due on D+2") { "Collect Wool from Woolly" !in it.titles(sheep) }
        timed { store.advanceDay(farm) } // D+3
        val due = model.until("not due on D+3") { "Collect Wool from Woolly" in it.titles(sheep) }
        assertEquals(false, due.row(collect)?.isChecked)
        // The boundary itself: the list checks above cannot tell D+2 from D+1.
        assertFalse("due on D+2", AnimalChoresModel.isDue(last = 3, everyNDays = 3, today = 5))
        assertTrue("not due on D+3", AnimalChoresModel.isDue(last = 3, everyNDays = 3, today = 6))
    }

    @Test
    fun untickingCollectTheSameDayClearsTheDayAgain() {
        val hen = add("white-chicken")
        val collect = AnimalChore.Collect("(O)176").id(hen.id)
        val model = model()
        model.until { it.row(collect) != null }
        assertEquals(true, timed { model.toggle(collect) })
        assertNotNull(text(AnimalsDomains.ANIMALS, "lastCollected.${hen.id}.(O)176"))
        assertEquals(false, timed { model.toggle(collect) })
        assertNull(text(AnimalsDomains.ANIMALS, "lastCollected.${hen.id}.(O)176"))
        model.until("the unticked Collect left the list") { it.row(collect)?.isChecked == false }
    }

    @Test
    fun collectIsTheUsualProductAndADateMovedBackMakesItDue() {
        val duck = add("duck")
        setDate(10, Season.SPRING)
        val model = model()
        model.until("one Collect, the usual product") { it.titles(duck) == listOf("Pet Duck", "Collect Duck Egg from Duck") }
        val collect = AnimalChore.Collect("(O)442").id(duck.id)
        timed { model.toggle(collect) }
        setDate(5, Season.SPRING)
        model.until("a date before the last collection") { "Collect Duck Egg from Duck" in it.titles(duck) }
        // The rule itself, as the ticked row stays drawn either way: Spring 5 (day 4) is before Spring 10 (day 9).
        assertTrue(AnimalChoresModel.isDue(last = 9, everyNDays = 2, today = 4))
        assertFalse(AnimalChoresModel.isDue(last = 9, everyNDays = 2, today = 10))
    }

    /** A pig digs Truffles only outdoors, so on a day Feed shows there is no Collect to do. */
    @Test
    fun aPigHasNoTruffleChoreInWinter() {
        val pig = add("pig")
        setDate(3, Season.WINTER)
        val model = model()
        val state = model.until("a Truffle chore in Winter") { it.titles(pig) == listOf("Pet Pig", "Feed Pig") }
        assertEquals("2 chores left today", state.leftText)
        assertEquals(1, timed { model.markAllPetted() })
        timed { model.toggle(AnimalChore.Feed.id(pig.id)) }
        model.until { it.leftText == "All chores done today" }
    }

    @Test
    fun aPigKeptInsideHasNoTruffleChoreAndOutsideItHasOne() {
        val pig = add("pig")
        setDate(3, Season.SUMMER)
        val model = model()
        model.until { it.titles(pig) == listOf("Pet Pig", "Collect Truffle from Pig") }
        timed { model.setKeptInside(true) }
        val state = model.until("a Truffle chore with the pig kept inside") { it.titles(pig) == listOf("Pet Pig", "Feed Pig") }
        assertEquals(2, state.choresLeft)
        assertEquals("2 chores left today", state.leftText)
    }

    // AC4 Day advance

    @Test
    fun aDayAdvanceClearsTodaysChoresButKeepsTheRosterAndLastCollectedDays() {
        val hen = add("white-chicken", name = "Clucky")
        val goat = add("goat")
        val model = model()
        val rows = model.until { it.rows.size == 4 }.rows
        rows.forEach { timed { model.toggle(it.id) } }
        model.until { it.choresLeft == 0 }
        val lastHen = text(AnimalsDomains.ANIMALS, "lastCollected.${hen.id}.(O)176")
        val lastGoat = text(AnimalsDomains.ANIMALS, "lastCollected.${goat.id}.(O)436")
        assertNotNull(lastHen)

        timed { store.advanceDay(farm) }

        assertEquals("Next day kept a chore", emptySet<String>(), completedChores())
        val next = model.until("a daily egg is due the next day") {
            it.rows.none { row -> row.isChecked } && "Collect Egg from Clucky" in it.titles(hen)
        }
        assertEquals("Next day changed the roster", listOf(hen.id, goat.id), timed { roster.entries(farm).first() }.map { it.id })
        assertEquals("Next day lost a collection", lastHen, text(AnimalsDomains.ANIMALS, "lastCollected.${hen.id}.(O)176"))
        assertEquals(lastGoat, text(AnimalsDomains.ANIMALS, "lastCollected.${goat.id}.(O)436"))
        assertFalse("a 2-day product is not", "Collect Goat Milk from Goat" in next.titles(goat))
    }

    // AC5 Count and Mark all petted

    @Test
    fun theCountDecrementsAsChoresAreCheckedAndMarkAllPettedChecksEveryPet() {
        val hen = add("white-chicken", name = "Clucky")
        val cow = add("white-cow")
        val dog = add("dog", kind = RosterEntry.Kind.PET)
        val model = model()
        // Spring: Pet + Collect for each animal, Pet for the dog.
        model.until { it.choresLeft == 5 && it.leftText == "5 chores left today" }
        timed { model.toggle(AnimalChore.Collect("(O)176").id(hen.id)) }
        model.until { it.leftText == "4 chores left today" }
        timed { model.toggle(AnimalChore.Pet.id(cow.id)) }
        model.until { it.leftText == "3 chores left today" }

        timed { model.markAllPetted() }
        for (entry in listOf(hen, cow, dog)) {
            assertTrue("not petted", isCompleted(AnimalChore.Pet.id(entry.id)))
        }
        assertFalse("Mark all petted ticked a Collect", isCompleted(AnimalChore.Collect("(O)184").id(cow.id)))
        model.until { it.leftText == "1 chore left today" }
        timed { model.toggle(AnimalChore.Collect("(O)184").id(cow.id)) }
        model.until { it.leftText == "All chores done today" }
        assertEquals("1 chore left today", AnimalChoresText.left(1))
    }

    // List behaviour

    @Test
    fun hideCompletedHidesDoneChoresAndSearchNarrowsButTheCountDoesNot() {
        val hen = add("white-chicken", name = "Clucky")
        add("pig")
        val model = model()
        model.until { it.rows.size == 4 }
        timed { model.toggle(AnimalChore.Pet.id(hen.id)) }
        model.menu.update { it.copy(showCompleted = false) }
        model.until("a done chore is drawn with hide-completed") { "Pet Clucky" !in it.shownTitles && it.choresLeft == 3 }
        model.search.value = "pig"
        val pig = model.until { it.shownTitles == listOf("Pet Pig", "Collect Truffle from Pig") }
        assertEquals("the count ignores the search", 3, pig.choresLeft)
        assertEquals(listOf("Deluxe Barn"), pig.sections.map { it.title })
        model.search.value = "zzz"
        model.until { it.emptyState == ListEmptyState.NoMatches }
    }

    @Test
    fun theChoresAreThoseOfTheCurrentFarm() {
        val hen = add("white-chicken")
        val model = model()
        model.until { it.rows.isNotEmpty() }
        timed { model.toggle(AnimalChore.Pet.id(hen.id)) }
        val other = newFarm()
        switchFarm(other)
        model.until { it.farmId == other && it.rows.isEmpty() && it.hasNone }
        switchFarm(farm)
        model.until { it.farmId == farm && it.rows.firstOrNull()?.isChecked == true }
    }

    @Test
    fun myAnimalsOpensTheRosterAndCountsTheAnimals() {
        add("white-chicken", count = 3)
        add("cat", kind = RosterEntry.Kind.PET)
        val model = model()
        model.until { it.rosterSubtitle == "4 animals" }
        var opened = 0
        model.openRoster = { opened += 1 }
        model.openMyAnimals()
        assertEquals(1, opened)
        assertEquals("animals.chores", AnimalChoresModel.LIST_ID)
        assertEquals("Search chores", AnimalChoresText.PLACEHOLDER)
    }

    @Test
    fun aChoreThatIsNotTodaysIsNotWritten() {
        val hen = add("white-chicken")
        val model = model()
        model.until { it.rows.isNotEmpty() }
        assertNull("Feed is not a Spring chore", timed { model.toggle(AnimalChore.Feed.id(hen.id)) })
        assertNull(timed { model.toggle("nobody.pet") })
        assertEquals(emptySet<String>(), completedChores())
    }

    /** iOS R12: a product id the pipeline marks `(UNSOURCED)` gets no Collect chore (it would be stored). */
    @Test
    fun anUnsourcedProductHasNoCollectChore() {
        val cow = book.animal("white-cow")!!
        val unsourced = cow.copy(
            id = "test-unsourced", name = "Test Beast",
            products = listOf(cow.products.first().copy(itemId = "(O)UNSOURCED_test")),
        )
        val withIt = AnimalsBook(book.animals + unsourced, book.pets, book.buildings, book::itemName)
        val resolved = withIt.resolve(RosterEntry("E", RosterEntry.Kind.ANIMAL, "test-unsourced", null, 1))!!
        val rows = AnimalChoresModel.chores(resolved, today = 0, needsFeeding = false, book = withIt, isChecked = { false }) { _, _ -> null }
        assertEquals(listOf("Pet Test Beast"), rows.map { it.title })
        val usual = withIt.resolve(RosterEntry("F", RosterEntry.Kind.ANIMAL, "white-cow", null, 1))!!
        assertEquals(
            listOf("Pet White Cow", "Collect Milk from White Cow"),
            AnimalChoresModel.chores(usual, today = 0, needsFeeding = false, book = withIt, isChecked = { false }) { _, _ -> null }.map { it.title },
        )
    }

    /**
     * The lock (LANES rule 2): two quick taps on one Collect, from two models on two real threads. A Room query
     * callback holds each fresh `animalChores` read inside [AnimalChoresModel.toggle] until both writers have read it.
     * Under the farm's animals lock the second toggle reads only after the first wrote, so it unticks, and clears the
     * day the first recorded: flag and last-collected day are both clear. Without the lock (or deciding from a drawn
     * row) both read "not ticked" and both tick, leaving the flag set and the day recorded.
     *
     * Its own database and `io` = [Dispatchers.IO], never [RoomTestDb.io] (one thread, which would queue the second
     * writer behind the first). The gate is armed once the entry is stored.
     */
    @Test
    fun twoQuickTogglesOfOneCollectEndUntickedWithNoLastCollected() {
        val armed = AtomicBoolean(false)
        val reads = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                if (armed.get() && sql.startsWith(DOMAIN_READ) && AnimalsDomains.ANIMAL_CHORES in args && reads.count > 0) {
                    reads.countDown()
                    reads.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val pool = Executors.newFixedThreadPool(2)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        fun racingStore() = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
        try {
            val racingFarm = racing.getFarmDao().insertFarm(Farm("Race", FarmType.Standard)).also { farms += it }
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, racingFarm).commit()
            val hen = RosterEntry(RosterEntry.newId(), RosterEntry.Kind.ANIMAL, "white-chicken", null, 1)
            timed { AnimalRosterStore(racingStore()).add(racingFarm, hen) }
            val collect = AnimalChore.Collect("(O)176").id(hen.id)
            // One model per writer, as two screens on two tabs: they share only the process-wide lock.
            val writers = List(2) { AnimalChoresModel(racingStore(), book, ListDisplayOptionsStore(listOptions), scope) }
            armed.set(true)
            val calls = writers.map { writer ->
                pool.submit { runBlocking(Dispatchers.IO) { withTimeout(TIMEOUT) { writer.toggle(collect) } } }
            }
            calls.forEach { it.get(20, TimeUnit.SECONDS) }

            val reader = racingStore()
            val flag = timed { reader.slots(racingFarm, AnimalsDomains.ANIMAL_CHORES, collect).completed }
            val day = timed { reader.slots(racingFarm, AnimalsDomains.ANIMALS, AnimalsKeys.lastCollected(hen.id, "(O)176")).textValue }
            assertFalse("two quick toggles end unticked", flag)
            assertNull("and with no last-collected day", day)
        } finally {
            // A15: the models' collectors stop before their database closes.
            runBlocking { withTimeout(TIMEOUT) { scope.coroutineContext.job.cancelAndJoin() } }
            pool.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L

        /** `TrackerProgressDao.observeDomain`, the fresh `animalChores` read inside [AnimalChoresModel.toggle]. */
        const val DOMAIN_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"
    }
}
