package com.pickledgames.stardewvalleyguide.extras

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import androidx.room.Room
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The fish pond models (ASV-258) over the committed `FishPonds.json` and item graph and a Room in-memory [FarmStore],
 * plus iOS `ExtrasFixtures.gatedPond` (`ExtrasTestBed.swift` at `034ccf35`). Ports every pond case of iOS
 * `ExtrasViewModelTests.swift`: `testListIDsPlaceholdersAndDomainsAreTheGatesNames` (pond half),
 * `testCapacitiesAreOneEachGateAndTheMax`, `testCapacityThreeShowsGateThreesOptionsAndTenShowsNone`,
 * `testPondEditsNeverCheckOff`, `testTheFishLookupIsNeverFiltered`, `testStateOnFarmAIsAbsentOnFarmB` (pond half).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class FishPondModelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val farmDao = db.getFarmDao()
    private val trackerDao = db.getTrackerProgressDao()
    private val preferences = context.getSharedPreferences("fish-pond-models-test", Context.MODE_PRIVATE)
    private val optionsPreferences = context.getSharedPreferences("fish-pond-models-options", Context.MODE_PRIVATE)
    private val store = FarmStore(farmDao, trackerDao, preferences, Dispatchers.Unconfined)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = farmDao.insertFarm(Farm("A", FarmType.Standard))
    private val farmB = farmDao.insertFarm(Farm("B", FarmType.Standard))
    private val scope = room.scope()

    private val guideData = GuideDataTestFiles.guideData()
    private val bundled = runBlocking { ExtrasTables(guideData).fishPonds() }
    private val graph = runBlocking { guideData.itemGraph() }

    /** What a page asked the host to open. */
    private val opened = mutableListOf<String>()

    /** iOS `ExtrasFixtures.gatedPond`: quests at 3, 5 and 7 over real item ids. */
    private val gatedPond = FishPondRow(
        id = "fixture-fish", fishItemId = "(O)145", name = "Fixture Fish", legendary = false,
        initialCapacity = 3, maxCapacity = 10,
        gates = listOf(
            FishPondGate(3, listOf(FishPondGateOption("(O)309", 1, 1), FishPondGateOption("(O)684", 3, 5))),
            FishPondGate(5, listOf(FishPondGateOption("(O)384", 2, 2))),
            FishPondGate(7, listOf(FishPondGateOption("(O)716", 1, 1))),
        ),
        produce = listOf(FishPondProduce("(O)812", 1, 1, 1, false)),
        inGameOrder = 1,
    )

    init {
        selectFarm(farmA)
    }

    @After
    fun close() {
        preferences.edit().clear().commit()
        optionsPreferences.edit().clear().commit()
    }

    private fun selectFarm(id: Long) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
    }

    private fun source(ponds: List<FishPondRow> = bundled) = FishPondSource.forCurrentFarm(ponds, store, scope, graph)

    private fun page(id: String, source: FishPondSource = source()): FishPondDetailModel {
        val page = FishPondDetailModel.of(id, source, scope)
        assertNotNull(id, page)
        return page!!.also { it.openItem = { item -> opened += item } }
    }

    private fun list(kind: PondDestination, source: FishPondSource = source()) =
        PondListModel(kind, source, displayOptions, scope)

    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
        runBlocking { withTimeout(10_000) { first(predicate) } }

    private fun FishPondDetailModel.awaitState(predicate: (FishPondDetailState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun PondListModel.awaitState(predicate: (PondListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun FishPondsRootModel.awaitRows(predicate: (List<FishPondsRootRow>) -> Boolean = { true }) =
        rows.await { it.isNotEmpty() && predicate(it) }

    private fun pondRows() = trackerDao.allRows(farmA).filter { it.domain == ExtrasDomains.FISH_POND }

    private fun capacityOf(pond: String) = runBlocking { ExtrasProgress(store, farmA).capacity(pond).first() }

    // MARK: ticket criteria

    @Test
    fun gobyAddsAtThreeStepsThroughItsCapacitiesAndStopsAtTen() = runBlocking {
        val goby = bundled.single { it.id == "goby" }
        assertEquals(listOf(1, 3, 5, 7, 10), FishPondCatalog.capacities(goby))
        val page = page("goby")
        assertEquals(listOf(1, 3, 5, 7, 10), page.capacities)
        assertNull(page.awaitState().capacity)
        page.addPond()
        val added = page.awaitState { it.capacity == 3 }
        assertEquals(3, capacityOf("goby"))
        assertEquals("gate.3", added.openQuest?.id)
        assertEquals(goby.gates.single { it.population == 3 }.options.map { it.itemId }, added.openQuest?.lines?.map { it.itemId })
        page.step(up = true)
        assertEquals(5, page.awaitState { it.capacity == 5 }.capacity)
        repeat(3) { page.step(up = true) }
        val full = page.awaitState { it.capacity == 10 }
        assertNull(full.openQuest)
        page.step(up = true)
        assertEquals(10, capacityOf("goby"))
        assertTrue(pondRows().none { it.completed })
    }

    @Test
    fun aLegendaryFishHasOnlyCapacityOne() {
        val legendary = bundled.filter { it.legendary }
        assertEquals(10, legendary.size)
        assertTrue(legendary.all { FishPondCatalog.capacities(it) == listOf(1) })
        assertTrue(legendary.all { FishPondCatalog.startingCapacity(it) == 1 })
    }

    @Test
    fun gobysFishRowNamesItsQuests() {
        val fish = list(PondDestination.FISH).awaitState()
        assertEquals("Quests at 3, 5 and 7", fish.fishRows.single { it.id == "goby" }.subtitle)
        assertEquals("Goby", fish.fishRows.single { it.id == "goby" }.title)
        val oneGate = gatedPond.copy(gates = gatedPond.gates.take(1))
        assertEquals("Quest at 3", FishPondCatalog.gatesLine(oneGate))
        assertEquals("No quests", FishPondCatalog.gatesLine(bundled.first { it.legendary }))
    }

    @Test
    fun theRootCountsTheFarmsPonds() = runBlocking {
        val source = source()
        val root = FishPondsRootModel(source, scope)
        val before = root.awaitRows()
        assertEquals(listOf("My ponds", "Fish"), before.map { it.key })
        assertEquals(listOf("My ponds", "Fish"), before.map { it.title })
        assertEquals(listOf("No ponds yet", "73 fish"), before.map { it.subtitle })
        page("goby", source).addPond()
        assertEquals("1 pond", root.awaitRows { it[0].subtitle != "No ponds yet" }[0].subtitle)
        page("midnight-squid", source).addPond()
        assertEquals("2 ponds", root.awaitRows { it[0].subtitle == "2 ponds" }[0].subtitle)
        val destinations = mutableListOf<PondDestination>()
        root.openDestination = { destinations += it }
        before.forEach(root::open)
        assertEquals(listOf(PondDestination.MY_PONDS, PondDestination.FISH), destinations)
    }

    @Test
    fun noFishPondRowIsEverCompleted() = runBlocking {
        val source = source()
        for (id in listOf("goby", "angler", "midnight-squid")) {
            val page = page(id, source)
            page.addPond()
            page.step(up = true)
            page.step(up = false)
            page.step(up = false)
            assertTrue(pondRows().none { it.completed })
        }
        page("goby", source).removePond()
        assertEquals(2, pondRows().size)
        assertTrue(pondRows().none { it.completed })
    }

    // MARK: iOS ExtrasViewModelTests (ponds)

    /** iOS `testListIDsPlaceholdersAndDomainsAreTheGatesNames`, the pond half. */
    @Test
    fun listIdsPlaceholdersAndDomainAreTheGatesNames() {
        val fish = list(PondDestination.FISH)
        val mine = list(PondDestination.MY_PONDS)
        assertEquals("extras.fishPonds", fish.listId)
        assertEquals("Search fish", fish.placeholder)
        assertEquals("Fish", fish.title)
        assertEquals("extras.myPonds", mine.listId)
        assertEquals("Search ponds", mine.placeholder)
        assertEquals("My ponds", mine.title)
        assertEquals("fishPond", ExtrasDomains.FISH_POND)
    }

    /** iOS `testCapacitiesAreOneEachGateAndTheMax`. */
    @Test
    fun capacitiesAreOneEachGateAndTheMax() {
        fun capacities(id: String) = FishPondCatalog.capacities(bundled.single { it.id == id })
        assertEquals(listOf(1, 3, 5, 7, 10), capacities("goby"))
        assertEquals(listOf(1, 3, 5, 8, 10), capacities("midnight-squid"))
        assertEquals(listOf(1), FishPondCatalog.capacities(bundled.first { it.legendary }))
        assertEquals("(UNSOURCED)Goby", bundled.single { it.id == "goby" }.fishItemId)
    }

    /** iOS `testCapacityThreeShowsGateThreesOptionsAndTenShowsNone` (G2), over the fixture pond. */
    @Test
    fun capacityThreeShowsGateThreesOptionsAndTenShowsNone() = runBlocking {
        val source = source(listOf(gatedPond))
        val page = page("fixture-fish", source)
        assertNull(page.awaitState().openQuest)
        page.addPond()
        val three = page.awaitState { it.capacity == 3 }
        val quest = checkNotNull(three.openQuest) { "no quest at capacity 3" }
        assertEquals(listOf("(O)309", "(O)684"), quest.lines.map { it.itemId })
        assertEquals("Quest at this capacity: one of", quest.title)
        val mine = list(PondDestination.MY_PONDS, source)
        val row = mine.awaitState { it.pondRows.isNotEmpty() }.pondRows.first()
        assertEquals("Capacity 3 · Quest, one of: Acorn, Bug Meat ×3–5", row.subtitle)
        assertEquals(true, row.relevantNow)
        page.step(up = true)
        assertEquals(listOf("(O)384"), page.awaitState { it.capacity == 5 }.openQuest?.lines?.map { it.itemId })
        page.step(up = true)
        page.step(up = true)
        val ten = page.awaitState { it.capacity == 10 }
        assertNull("capacity 10 shows a quest", ten.openQuest)
        page.step(up = true)
        assertEquals("stepped past the max", 10, page.awaitState().capacity)
        val full = mine.awaitState { it.pondRows.first().subtitle.startsWith("Capacity 10") }
        assertEquals("Capacity 10 · No quest open", full.pondRows.first().subtitle)
        assertEquals("R28 capacity gate: a full pond is relevant", false, full.pondRows.first().relevantNow)
        assertTrue("Relevant now shows a full pond", full.visibleRows.isEmpty())
    }

    /**
     * iOS `testPondEditsNeverCheckOff` (R21): add, step up, step down and remove are four `setValue` edits on
     * `fishPond/goby`, never a completion; the pond is gone at the end.
     */
    @Test
    fun pondEditsNeverCheckOff() = runBlocking {
        val page = page("goby")
        val values = mutableListOf<Int?>()
        page.addPond()
        values += pondRows().single().intValue
        page.step(up = true)
        values += pondRows().single().intValue
        page.step(up = false)
        values += pondRows().single().intValue
        assertTrue(pondRows().none { it.completed })
        page.removePond()
        assertEquals(listOf(3, 5, 3), values)
        assertTrue("a pond edit left a completion", trackerDao.allRows(farmA).none { it.completed })
        assertTrue("removing left the pond's row", pondRows().isEmpty())
        assertNull(page.awaitState { it.capacity == null }.capacity)
    }

    /** iOS `testTheFishLookupIsNeverFiltered`: no fish row has a Relevant now value. */
    @Test
    fun theFishLookupIsNeverFiltered() = runBlocking {
        val source = source()
        val fish = list(PondDestination.FISH, source)
        val state = fish.awaitState()
        assertEquals(73, state.fishRows.size)
        assertEquals(emptyList<Boolean>(), state.fishRows.mapNotNull { it.relevantNow })
        assertEquals(73, state.visibleRows.size)
        assertEquals("Quests at 3, 5 and 7", state.fishRows.single { it.id == "goby" }.subtitle)
        page("goby", source).addPond()
        val owned = fish.awaitState { s -> s.fishRows.single { it.id == "goby" }.badge != null }
        assertEquals("In my ponds", owned.fishRows.single { it.id == "goby" }.badge)
        assertEquals(listOf("goby"), list(PondDestination.MY_PONDS, source).awaitState { it.pondRows.isNotEmpty() }.pondRows.map { it.id })
        assertFalse(fish.menu.sections.any { it.key == ListDisplayOptionsMenu.COMPLETED_SECTION_KEY })
        assertFalse(fish.menu.sections.any { it.key == TrackerListState.RELEVANT_NOW_SECTION_KEY })
    }

    /** iOS `testStateOnFarmAIsAbsentOnFarmB`, the pond half. */
    @Test
    fun stateOnFarmAIsAbsentOnFarmB() = runBlocking {
        val source = source()
        val mine = list(PondDestination.MY_PONDS, source)
        val page = page("goby", source)
        page.addPond()
        assertEquals(listOf("goby"), mine.awaitState { it.pondRows.isNotEmpty() }.pondRows.map { it.id })
        selectFarm(farmB)
        assertEquals(emptyList<MyPondRow>(), mine.awaitState { it.pondRows.isEmpty() }.pondRows)
        assertNull(page.awaitState { it.capacity == null }.capacity)
        assertNull(page("goby", source).awaitState().capacity)
        selectFarm(farmA)
        assertEquals(listOf("goby"), mine.awaitState { it.pondRows.isNotEmpty() }.pondRows.map { it.id })
        assertEquals(3, page.awaitState { it.capacity != null }.capacity)
    }

    // MARK: the rest of the scope

    @Test
    fun anOwnedLegendaryRowCarriesBothBadges() = runBlocking {
        val source = source()
        page("angler", source).addPond()
        val fish = list(PondDestination.FISH, source)
        val angler = fish.awaitState { s -> s.fishRows.single { it.id == "angler" }.badge != "Legendary" }
            .fishRows.single { it.id == "angler" }
        assertEquals("Legendary · In my ponds", angler.badge)
        assertFalse(angler.isToggleable)
        assertFalse(angler.isCompleted)
        assertEquals(1, capacityOf("angler"))
    }

    @Test
    fun thePondPageListsQuestsAndProduce() = runBlocking {
        val goby = page("goby")
        assertEquals("Goby", goby.title)
        assertEquals(listOf("At 3 fish: one of", "At 5 fish: one of", "At 7 fish: one of"), goby.gates.map { it.title })
        assertEquals("Acorn ×3", goby.gates[0].lines[0].title)
        assertEquals("gate.3.(O)309", goby.gates[0].lines[0].id)
        assertEquals("Produce", goby.produce?.title)
        assertEquals(listOf("From 1 fish"), goby.produce?.lines?.map { it.subtitle })
        val angler = page("angler")
        assertEquals(listOf("From 1 fish", "From 1 fish, when the first roll fails"), angler.produce?.lines?.map { it.subtitle })
        assertTrue(angler.gates.isEmpty())
        // With no pond there is no capacity text and no note; with a full pond, the note.
        val empty = goby.awaitState()
        assertEquals("", empty.capacityText)
        assertFalse(empty.showsNoQuestNote)
        angler.addPond()
        val full = angler.awaitState { it.capacity == 1 }
        assertEquals("Capacity 1", full.capacityText)
        assertTrue(full.showsNoQuestNote)
        assertEquals("No quest is open at this capacity.", FishPondDetailModel.NO_QUEST_NOTE)
        goby.open(goby.gates[0].lines[0])
        goby.open(goby.produce!!.lines[0])
        assertEquals(listOf("(O)309", "(O)812"), opened)
    }

    @Test
    fun aLineNamesItsItemWithItsQuantity() {
        val names = FishPondCatalog(bundled, emptyMap(), graph)
        assertEquals("Acorn", names.optionText(FishPondGateOption("(O)309", 1, 1)))
        assertEquals("Bug Meat ×3–5", names.optionText(FishPondGateOption("(O)684", 3, 5)))
        assertEquals("One of: Acorn, Bug Meat ×3–5", names.oneOfLine(gatedPond.gates[0]))
        assertEquals("(X)nothing", names.itemName("(X)nothing"))
    }

    @Test
    fun stepDownStopsAtOneAndAStepWithNoPondWritesNothing() = runBlocking {
        val page = page("goby")
        page.step(up = true)
        page.step(up = false)
        assertTrue(pondRows().isEmpty())
        page.removePond()
        assertTrue(pondRows().isEmpty())
        page.addPond()
        repeat(3) { page.step(up = false) }
        assertEquals(1, page.awaitState { it.capacity == 1 }.capacity)
        assertEquals(1, capacityOf("goby"))
    }

    @Test
    fun anOffGridCapacitySnapsDownBeforeAStep() = runBlocking {
        ExtrasProgress(store, farmA).setCapacity("goby", 6)
        val page = page("goby")
        page.step(up = true)
        assertEquals(7, capacityOf("goby"))
        assertEquals(3, FishPondCatalog.snap(4, listOf(1, 3, 5)))
        assertEquals(1, FishPondCatalog.snap(0, listOf(1, 3)))
        assertEquals(1, FishPondCatalog.snap(5, emptyList()))
        assertEquals(3, FishPondCatalog.startingCapacity(gatedPond.copy(initialCapacity = 4)))
    }

    @Test
    fun aDoubleTapActsOnAFreshRead() = runBlocking {
        val source = source()
        val page = page("goby", source)
        val other = page("goby", source)
        listOf(async { page.addPond() }, async { other.addPond() }).awaitAll()
        assertEquals(3, capacityOf("goby"))
        page.step(up = true)
        // The second page's state may still say 3: its add would not reset the pond.
        other.addPond()
        assertEquals(5, capacityOf("goby"))
        listOf(async { page.removePond() }, async { other.removePond() }).awaitAll()
        assertNull(capacityOf("goby"))
        assertTrue("the second remove wrote back a row", pondRows().isEmpty())
    }

    /**
     * ASV-261 (from the ASV-258 review): two steps up racing on one source both land, 3 → 5 → 7. Each step reads the
     * pond from Room (a suspension), so without [FishPondSource.write]'s lock both would read 3 and both write 5.
     */
    @Test
    fun twoConcurrentStepsUpOnOneSourceMoveThreeToSeven() = runBlocking {
        val source = source()
        val page = page("goby", source)
        val other = page("goby", source)
        page.addPond()
        assertEquals(3, capacityOf("goby"))
        listOf(async { page.step(up = true) }, async { other.step(up = true) }).awaitAll()
        assertEquals(7, capacityOf("goby"))
        assertEquals(7, page.awaitState { it.capacity == 7 }.capacity)
    }

    /**
     * ASV-261 (from the ASV-258 review): after the selected farm changes, a page made on farm A writes to farm B, the
     * farm now current, and leaves A's pond as it was.
     */
    @Test
    fun aWriteAfterAFarmSwitchLandsOnTheNewFarm() = runBlocking {
        val source = source()
        val page = page("goby", source)
        page.addPond()
        assertEquals(3, capacityOf("goby"))
        selectFarm(farmB)
        assertNull(page.awaitState { it.capacity == null }.capacity)
        page.addPond()
        page.step(up = true)
        assertEquals(5, ExtrasProgress(store, farmB).capacity("goby").first())
        assertEquals(3, capacityOf("goby"))
        page.removePond()
        assertNull(ExtrasProgress(store, farmB).capacity("goby").first())
        assertEquals(3, capacityOf("goby"))
    }

    @Test
    fun myPondsShowsTheNoteWhenEmptyAndShowAllBringsAFullPondBack() = runBlocking {
        val source = source(listOf(gatedPond))
        val mine = list(PondDestination.MY_PONDS, source)
        val empty = mine.awaitState()
        assertTrue(empty.showsNoPondsNote)
        assertNull(empty.emptyState)
        assertFalse(list(PondDestination.FISH, source).awaitState().showsNoPondsNote)
        assertEquals("No ponds yet. Open a fish under Fish and tap \"Add to my ponds\".", PondListModel.NO_PONDS_NOTE)
        val page = page("fixture-fish", source)
        page.addPond()
        repeat(3) { page.step(up = true) }
        val full = mine.awaitState { s -> s.pondRows.singleOrNull()?.relevantNow == false }
        assertFalse(full.showsNoPondsNote)
        assertTrue(mine.menu.sections.any { it.key == TrackerListState.RELEVANT_NOW_SECTION_KEY })
        assertFalse(mine.menu.sections.any { it.key == ListDisplayOptionsMenu.COMPLETED_SECTION_KEY })
        assertEquals(ListEmptyState.NoMatches, full.emptyState)
        mine.resolve(full.emptyState!!)
        assertEquals(listOf("fixture-fish"), mine.awaitState { it.visibleRows.isNotEmpty() }.visibleRows.map { it.id })
        assertTrue(pondRows().none { it.completed })
    }

    @Test
    fun searchFiltersFishAndARowOpensOnlyAKnownPond() {
        val fish = list(PondDestination.FISH)
        fish.search.value = "gob"
        assertEquals(listOf("goby"), fish.awaitState { it.search == "gob" }.visibleRows.map { it.id })
        val pushed = mutableListOf<String>()
        fish.openDetail = { pushed += it }
        fish.open("goby")
        fish.open("not-a-fish")
        assertEquals(listOf("goby"), pushed)
        assertNull(FishPondDetailModel.of("not-a-fish", source(), scope))
    }

    @Test
    fun withNoFarmNothingIsWritten() = runBlocking {
        val source = FishPondSource(bundled, flowOf(null), scope, graph)
        val page = page("goby", source)
        page.addPond()
        assertNull(page.awaitState().capacity)
        assertTrue(trackerDao.allRows(farmA).isEmpty())
        assertEquals("No ponds yet", FishPondsRootModel(source, scope).awaitRows()[0].subtitle)
    }

    @Test
    fun aFarmSwitchMidListReReadsItsPonds() = runBlocking {
        val progress = MutableStateFlow<ExtrasProgress?>(ExtrasProgress(store, farmA))
        val source = FishPondSource(bundled, progress, scope, graph)
        page("goby", source).addPond()
        val mine = list(PondDestination.MY_PONDS, source)
        assertEquals(1, mine.awaitState { it.pondRows.isNotEmpty() }.pondRows.size)
        progress.value = ExtrasProgress(store, farmB)
        assertTrue(mine.awaitState { it.pondRows.isEmpty() }.pondRows.isEmpty())
    }

    /** Android throws on a table that fails to load (project convention) where iOS reads an empty table. */
    @Test
    fun aFailedPondTableThrows() {
        val broken = GuideData(GuideDataSource { path ->
            if (path == "FishPonds.json") throw IOException("no ponds") else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        assertThrows(IOException::class.java) { runBlocking { FishPondSource.load(broken, store, scope) } }
    }

    @Test
    fun loadReadsTheBundledTableAndGraph() = runBlocking {
        val source = FishPondSource.load(guideData, store, scope)
        assertEquals(73, source.ponds.size)
        assertEquals("Goby", page("goby", source).title)
    }

    // ASV-535: the write lock is the farm's, not the source's

    /**
     * Two pond pages over two sources of one farm (two tabs, DECISIONS A18), each stepping [gatedPond]'s capacity up
     * once on its own real thread over a [FarmStore] with `Dispatchers.IO` on a database this test opens. A Room query
     * callback holds each step's guard read (its fresh read of the farm's ponds) until both steps have started theirs,
     * so with a lock per source both read capacity 1 and both write 3, losing a step. Under the farm's lock the second
     * step reads what the first wrote: 1, 3, then 5 (the allowed capacities are 1, 3, 5, 7 and 10, so two steps from 1
     * end at 5, well under the cap).
     */
    @Test
    fun twoSourcesOnTwoThreads_neverLoseAPondStep() {
        val writer = ThreadLocal<String?>()
        val bothRead = CountDownLatch(2)
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, args ->
                // A step's guard read, on its writer's coroutine (the pages' own collectors carry no writer).
                if (writer.get() != null && sql.startsWith(POND_READ) && ExtrasDomains.FISH_POND in args && bothRead.count > 0) {
                    bothRead.countDown()
                    bothRead.await(1, TimeUnit.SECONDS)
                }
            }, Runnable::run)
            .build()
        val sources = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingStore = FarmStore(racing.getFarmDao(), racing.getTrackerProgressDao(), preferences, Dispatchers.IO)
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val ponds = ExtrasProgress(racingStore, farm)
            runBlocking { ponds.setCapacity(gatedPond.id, 1) }
            val start = CountDownLatch(1)
            val steps = listOf("tab A", "tab B").map { tab ->
                val source = FishPondSource(listOf(gatedPond), flowOf(ponds), sources, graph)
                val page = FishPondDetailModel.of(gatedPond.id, source, sources)!!
                pool.submit {
                    start.await()
                    runBlocking(writer.asContextElement(tab)) { page.step(up = true) }
                }
            }
            start.countDown()
            steps.forEach { it.get(10, TimeUnit.SECONDS) }

            assertEquals("both guard reads were held", 0L, bothRead.count)
            assertEquals(5, runBlocking { ponds.capacity(gatedPond.id).first() })
        } finally {
            runBlocking { sources.coroutineContext.job.cancelAndJoin() }
            pool.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        /** `TrackerProgressDao.observeDomain`: a source's fresh read of the farm's ponds. */
        const val POND_READ = "SELECT * FROM tracker_progress WHERE farmId = ? AND domain = ? AND playerId = ?"
    }
}
