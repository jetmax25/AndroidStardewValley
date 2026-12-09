package com.pickledgames.stardewvalleyguide.animals

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.notes.TrackerDomainIndex
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.UUID

/**
 * ASV-466: [AnimalRosterModel] over a Room [FarmStore] and the bundled tables: iOS `AnimalRosterTests`
 * (`Packages/AnimalsFeature/Tests/AnimalsFeatureTests/AnimalRosterTests.swift` at `034ccf35`) by name, with iOS's
 * assertions, for the cases the model owns (ASV-465's `AnimalRosterStoreTest` ports the store's; the form's case is
 * `AnimalEditorModelTest`). iOS's check-off hook is the completion flags: a roster write leaves every one unset.
 *
 * The model's state follows the store asynchronously, so each check waits for the state it expects ([until]). Every
 * `runBlocking` is under a timeout; [waitForTheLock] holds the test until each farm's animals lock is free. The model's
 * collectors run in [RoomTestDb]'s scopes, which the rule cancels before it closes the database (A15).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AnimalRosterModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val book: AnimalsBook = timed { AnimalsBook.load(GuideDataTestFiles.guideData()) }
    private val preferences = context.getSharedPreferences("animal-roster-model-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val listOptions = context.getSharedPreferences("animal-roster-model-test-lists", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val roster = AnimalRosterStore(store)
    private val farms = mutableListOf<Long>()
    private val farm: Long = newFarm().also { switchFarm(it) }

    @After
    fun waitForTheLock() {
        timed { farms.forEach { AnimalRosterStore.lockFor(it).withLock { } } }
    }

    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun newFarm(): Long = timed { store.createFarm("Pelican", FarmType.Standard) }.also { farms += it }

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

    private fun model() =
        AnimalRosterModel(store, book, ListDisplayOptionsStore(listOptions), room.scope(Dispatchers.Default))

    /** The model's state once [check] holds; fails with [message] and the last state after [TIMEOUT]. */
    private fun AnimalRosterModel.until(message: String = "", check: (AnimalRosterState) -> Boolean): AnimalRosterState =
        runBlocking { withTimeoutOrNull(TIMEOUT) { state.first { it.isLoaded && check(it) } } }
            ?: run { fail("$message; last state: ${state.value}"); throw AssertionError() }

    private fun text(domain: String, id: String): String? = timed { store.slots(farm, domain, id).textValue }

    /** Every completion flag of the animals domains: iOS's check-off hook. */
    private fun checkOffs(farmId: Long = farm): Set<String> = timed {
        listOf(AnimalsDomains.ANIMAL_ROSTER, AnimalsDomains.ANIMALS, AnimalsDomains.ANIMAL_CHORES)
            .flatMap { domain -> store.completedIds(farmId, domain).first().map { "$domain/$it" } }.toSet()
    }

    @Test
    fun theListIdAndPlaceholderAreTheFrozenOnes() {
        assertEquals("animals.roster", AnimalRosterModel.LIST_ID)
        assertEquals("Search animals", AnimalsText.ROSTER_PLACEHOLDER)
        assertEquals("animals.chores", AnimalChoresModel.LIST_ID)
        assertEquals("Search chores", AnimalChoresText.PLACEHOLDER)
        assertEquals("animalRoster", AnimalsDomains.ANIMAL_ROSTER)
        assertEquals("animalChores", AnimalsDomains.ANIMAL_CHORES)
        assertEquals("animals", AnimalsDomains.ANIMALS)
        // The screen's other words (AnimalRosterViewModel.swift:14, 32-37).
        assertEquals("My animals", AnimalsText.ROSTER_SCREEN_NAME)
        assertEquals("Add animal", AnimalsText.ADD_ANIMAL)
        assertEquals("No animals yet. Add your animals and pets with Add animal.", AnimalsText.ROSTER_NONE_YET)
        assertEquals("Remove animal", AnimalsText.REMOVE_ANIMAL)
    }

    @Test
    fun addEditRemovePersistAndSurviveANewViewModel() {
        val model = model()
        model.until("an empty farm has none") { it.hasNone }
        val hens = checkNotNull(timed { model.add(RosterEntry.Kind.ANIMAL, "white-chicken", null, 2) })
        val cow = checkNotNull(timed { model.add(RosterEntry.Kind.ANIMAL, "white-cow", "Daisy", 5) })
        assertEquals("a named entry is one animal", 1, cow.count)
        val shown = model.until { it.shownTitles == listOf("White Chicken ×2", "Daisy") }
        assertEquals(listOf("Coop", "White Cow · Barn"), shown.rows.map { it.subtitle })

        // The stored format: the index, then one JSON per UUID.
        assertEquals(listOf(hens.id, cow.id), TrackerDomainIndex.decode(text(AnimalsDomains.ANIMAL_ROSTER, "index")))
        assertEquals(hens, RosterEntry.decode(checkNotNull(text(AnimalsDomains.ANIMAL_ROSTER, hens.id))))
        assertEquals("the id is a UUID string", hens.id.lowercase(), UUID.fromString(hens.id).toString())

        timed { model.update(hens.id, null, 3) }
        model().until("an edit did not survive a new view model") {
            it.shownTitles == listOf("White Chicken ×3", "Daisy")
        }

        timed { model.remove(cow.id) }
        model().until("a removal did not survive a new view model") { it.shownTitles == listOf("White Chicken ×3") }
        assertNull(text(AnimalsDomains.ANIMAL_ROSTER, cow.id))
        assertEquals("a roster write reached the check-off hook", emptySet<String>(), checkOffs())
    }

    @Test
    fun theRosterIsPerFarm() {
        val model = model()
        timed { model.add(RosterEntry.Kind.ANIMAL, "white-chicken", "Clucky", 1) }
        model.until { it.shownTitles == listOf("Clucky") }
        val other = newFarm()
        switchFarm(other)
        val farmB = model.until("farm B sees farm A's roster") { it.farmId == other && it.shownTitles.isEmpty() }
        assertTrue(farmB.hasNone)
        timed { model.add(RosterEntry.Kind.PET, "cat", null, 1) }
        model.until { it.shownTitles == listOf("Cat") }
        switchFarm(farm)
        model.until("farm A's roster changed") { it.farmId == farm && it.shownTitles == listOf("Clucky") }
        model().until { it.shownTitles == listOf("Clucky") }
    }

    @Test
    fun rowsGroupByBuildingWithPetsLastAndSortInGameOrAZ() {
        add("pig")
        add("cat", kind = RosterEntry.Kind.PET)
        add("white-cow", name = "Zelda")
        add("white-cow", name = "Annie")
        add("duck")
        add("white-chicken", name = "Moe")
        val model = model()
        val state = model.until { it.rows.size == 6 }
        val order = book.buildings.map { it.name }
        val titles = state.sections.map { it.title }
        assertEquals("Pets", titles.last())
        assertEquals(order.filter { it in listOf("Coop", "Big Coop", "Barn", "Deluxe Barn") }, titles.dropLast(1))
        assertEquals("in-game: order added", listOf("Zelda", "Annie"), state.sections.first { it.title == "Barn" }.rows.map { it.title })

        model.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        model.until { s -> s.sections.firstOrNull { it.title == "Barn" }?.rows?.map { it.title } == listOf("Annie", "Zelda") }
        model.search.value = "duck"
        assertEquals(listOf("Duck"), model.until { it.search == "duck" }.shownTitles)
        model.search.value = "zzz"
        assertEquals(ListEmptyState.NoMatches, model.until { it.search == "zzz" }.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
    }

    /** Search matches the type's name as well as the display name: `cow` finds the cow named Zelda. */
    @Test
    fun aTypeNameSearchFindsANamedEntry() {
        add("white-cow", name = "Zelda")
        add("white-chicken", name = "Moe")
        val model = model()
        model.until { it.rows.size == 2 }
        model.search.value = "cow"
        assertEquals(listOf("Zelda"), model.until { it.search == "cow" }.shownTitles)
    }

    /**
     * A row opens its entry and "Add animal" opens the form, through the host's callbacks (iOS `open`, `openAdd`); the
     * sheet has no "Show completed" (`AnimalRosterViewModel.swift:46`).
     */
    @Test
    fun aRowOpensItsEntryAndAddOpensTheForm() {
        val hen = add("white-chicken", name = "Clucky")
        val model = model()
        val opened = mutableListOf<String>()
        var adds = 0
        model.openEntry = { opened += it }
        model.openEditor = { adds += 1 }
        model.open(model.until { it.rows.isNotEmpty() }.rows.single().id)
        model.openAdd()
        assertEquals(listOf(hen.id), opened)
        assertEquals(1, adds)
        // Nothing here is completed: the sheet has the sort alone (iOS `showsCompletedSection: false`).
        assertEquals(listOf(ListDisplayOptionsMenu.SORT_SECTION_KEY), model.menu.sections.map { it.key })
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
