package com.pickledgames.stardewvalleyguide.secretnotes

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumModel
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.search.providers.SecretNotesSearchProvider
import com.pickledgames.stardewvalleyguide.secretnotes.SecretNotesTestBed.Companion.awaitState
import com.pickledgames.stardewvalleyguide.search.providers.secretNoteSearchRows
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListRules
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asContextElement
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * The notes' fixture table, as iOS `SecretNotesFixtures` uses it: four notes out of number order, note 30 the only one
 * that needs Ginger Island; real item and villager ids so the bundled graph and roster name them.
 */
internal object SecretNotesFixtures {
    const val PEARL = "(O)797"

    private fun note(n: Int, island: Boolean = false, rewards: List<String> = emptyList(), villagers: List<String> = emptyList()) =
        SecretNoteRow(
            id = "note-$n", number = n, hint = "Hint for note $n.", solution = "Solution $n: dig by the fence.",
            requiresGingerIsland = island, rewardItemIds = rewards, villagerIds = villagers,
        )

    val notes: List<SecretNoteRow> = listOf(
        note(16, rewards = listOf("(O)166", "(O)126")),
        note(3, villagers = listOf("Haley", "Emily")),
        note(30, island = true),
        note(15, rewards = listOf(PEARL)),
    )
}

/**
 * iOS `SecretNotesTestBed`: an in-memory Room farm store with two farms, the bundled graph, roster and Museum. The
 * database, and the models' [scope], belong to [room], the test's rule, which closes them after everything stopped.
 */
internal class SecretNotesTestBed(room: RoomTestDb) {
    val context: Context = ApplicationProvider.getApplicationContext()
    val db: StardewDatabase = room.db
    private val farmPreferences = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
    val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), farmPreferences, Dispatchers.Unconfined)
    val displayOptions =
        ListDisplayOptionsStore(context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE))
    val scope = room.scope()
    val guideData = GuideDataTestFiles.guideData()
    val items = runBlocking { guideData.itemGraph() }
    val villagerNames = runBlocking { guideData.villagers().rows.associate { it.id to it.name } }
    val bundledNotes = runBlocking { guideData.secretNoteRows() }
    val museum = MuseumModel(store, guideData)
    val farmA: Long = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    val farmB: Long = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))

    init {
        switchFarm(farmA)
    }

    fun switchFarm(id: Long) {
        farmPreferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, id).commit()
        idle()
    }

    fun storedFarm(id: Long): StoredFarm = runBlocking { store.farms().first().single { it.id == id } }

    fun setGingerIsland(open: Boolean, farm: Long = farmA) = runBlocking {
        store.updateContext(farm, FarmContext.NEW_FARM_DEFAULT.copy(gingerIslandUnlocked = open))
    }

    fun source(
        notes: List<SecretNoteRow> = SecretNotesFixtures.notes,
        lostBooks: Flow<LostBooks> = LostBooks.forCurrentFarm(store, guideData),
        player: ChecklistPlayer = ChecklistPlayer.HOST,
    ): SecretNotesSource =
        SecretNotesSource.forCurrentFarm(notes, store, lostBooks, scope, items, villagerNames, player)

    /** A co-op farm's players: writes ask the real [CoopPlayers] at write time (ASV-412). */
    val coop = CoopTestPlayers(store, farmPreferences, scope)

    fun list(source: SecretNotesSource = source()) = SecretNotesListModel(source, displayOptions, scope)

    fun detail(id: String, source: SecretNotesSource = source()): SecretNoteDetailModel =
        requireNotNull(SecretNoteDetailModel.of(id, source, displayOptions, scope)) { "no note $id" }

    /** `domain/entityId` of every tracker row on [farm], sorted. */
    fun storedRows(farm: Long = farmA): List<String> =
        db.getTrackerProgressDao().allRows(farm).map { "${it.domain}/${it.entityId}" }.sorted()

    fun isCompleted(domain: String, id: String, farm: Long = farmA): Boolean =
        runBlocking { store.slots(farm, domain, id).completed }

    fun setShowAll(on: Boolean) {
        val options = displayOptions.options(SecretNotesListModel.LIST_ID)
        displayOptions.save(
            options.withExtra(SecretNotesListModel.SHOW_ALL_EXTRA, if (on) SecretNotesListModel.SHOW_ALL_ON else null),
            SecretNotesListModel.LIST_ID,
        )
        idle()
    }

    companion object {
        fun idle() = shadowOf(Looper.getMainLooper()).idle()

        /** The first value of this state that is loaded and matches [predicate], waiting for Room and preferences. */
        fun <S> StateFlow<S>.await(loaded: (S) -> Boolean, predicate: (S) -> Boolean = { true }): S = runBlocking {
            withTimeout(10_000) {
                idle()
                var now = value
                while (!(loaded(now) && predicate(now))) {
                    delay(5)
                    idle()
                    now = value
                }
                now
            }
        }

        fun SecretNotesListModel.awaitState(predicate: (SecretNotesListState) -> Boolean = { true }) =
            state.await({ it.isLoaded }, predicate)

        fun SecretNoteDetailModel.awaitState(predicate: (SecretNoteDetailState) -> Boolean = { true }) =
            state.await({ it.isLoaded }, predicate)
    }
}

/**
 * ASV-254 list criteria over the committed `SecretNotes.json` and `Museum.json` and an in-memory Room, and every case of
 * iOS `SecretNotesListViewModelTests.swift` (`034ccf35`), named after its iOS test. iOS counts check-offs through a
 * hook; Android has none here, so "no check-off / no store write" is read off the stored tracker rows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SecretNotesModelsTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val bed = SecretNotesTestBed(room)

    private fun SecretNotesListState.row(id: String): SecretNoteListRow =
        rows.firstOrNull { it.id == id } ?: error("no row $id")

    // Ticket criteria

    @Test
    fun theBundledTableMakes27RowsByNumberAndAFoundPlank() {
        val state = bed.list(bed.source(bed.bundledNotes)).awaitState()
        assertEquals((1..27).toList(), state.rows.map { it.inGameOrder })
        assertEquals((1..27).map { "Secret Note #$it" }, state.rows.map { it.title })
        assertEquals((1..27).map { "note-$it" }, state.rows.map { it.id })
        assertEquals("Found, 0 of 27", state.progress?.accessibilityLabel)
    }

    @Test
    fun theBundledNotesOfferNoRelevantNowSection() {
        val model = bed.list(bed.source(bed.bundledNotes))
        val state = model.awaitState()
        assertTrue("a bundled note needs Ginger Island", bed.bundledNotes.none { it.requiresGingerIsland })
        assertTrue(state.rows.all { it.relevantNow == null })
        assertFalse(TrackerListRules.offersRelevantNow(state.rows))
        val keys = model.menu.sections.map { it.key }
        assertFalse("the sheet offers Relevant now", TrackerListState.RELEVANT_NOW_SECTION_KEY in keys)
        assertTrue(SecretNotesListModel.SOLUTIONS_KEY in keys)
    }

    @Test
    fun lostBooksCountTheMuseumsLostBooksAndWriteNoTrackerRow() = runBlocking {
        val model = bed.list(bed.source(bed.bundledNotes))
        assertEquals("Lost Books, 0 of 21", model.awaitState { it.lostBooks.total == 21 }.lostBooksPlank.accessibilityLabel)
        // As the Museum ticks it.
        bed.museum.toggle(bed.storedFarm(bed.farmA), "lostbook:1")
        val after = model.awaitState { it.lostBooks.found == 1 }
        assertEquals(LostBooks(1, 21), after.lostBooks)
        assertEquals("Lost Books, 1 of 21", after.lostBooksPlank.accessibilityLabel)
        assertEquals("only the Museum's own row is stored", listOf("${TrackerDomains.MUSEUM}/lostbook:1"), bed.storedRows())
        // A mineral donation is not a Lost Book.
        bed.museum.toggle(bed.storedFarm(bed.farmA), bed.guideData.museum().rows.first { it.kind == "mineral" }.id)
        bed.store.completedIds(bed.farmA, TrackerDomains.MUSEUM).first { it.size == 2 }
        assertEquals(LostBooks(1, 21), model.awaitState().lostBooks)
    }

    @Test
    fun showSolutionsSavesTheExtraUnderSecretNotesAndWritesNoTrackerRow() {
        val model = bed.list(bed.source(bed.bundledNotes))
        model.awaitState()
        model.showAllSection().choices.single { it.title == "Show solutions" }.select()
        assertTrue(model.awaitState { it.showsAllSolutions }.showsAllSolutions)
        assertEquals(mapOf("spoilers.showAll" to "on"), bed.displayOptions.options("secretNotes").extras)
        assertEquals(emptyList<String>(), bed.storedRows())
    }

    // iOS SecretNotesListViewModelTests

    @Test
    fun testTheListIDPlaceholderAndExtraAreFixed() {
        assertEquals("secretNotes", SecretNotesListModel.LIST_ID)
        assertEquals("Search notes", SecretNotesListModel.PLACEHOLDER)
        assertEquals("spoilers.showAll", SecretNotesListModel.SHOW_ALL_EXTRA)
        assertEquals("on", SecretNotesListModel.SHOW_ALL_ON)
        assertEquals(listOf("secretNote", "secretNoteSolved"), listOf(SecretNotesDomains.SECRET_NOTE, SecretNotesDomains.SECRET_NOTE_SOLVED))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(SecretNotesDomains.SECRET_NOTE))
        assertEquals(ProgressScope.PER_PLAYER, ProgressScope.of(SecretNotesDomains.SECRET_NOTE_SOLVED))
        assertEquals(ProgressScope.SHARED, ProgressScope.of(TrackerDomains.MUSEUM))
    }

    @Test
    fun testRowsAreInNoteOrderWithTheirHintAndNeverTheirSolution() {
        val model = bed.list()
        val state = model.awaitState()
        assertEquals(listOf("Secret Note #3", "Secret Note #15", "Secret Note #16", "Secret Note #30"), state.rows.map { it.title })
        assertEquals(listOf(3, 15, 16, 30), state.rows.map { it.inGameOrder })
        assertEquals("Hint for note 3.", state.row("note-3").subtitle)
        for (row in state.rows) {
            assertFalse("${row.id} shows its solution", listOf(row.title, row.subtitle ?: "", row.badge ?: "").joinToString("").contains("Solution"))
        }
        model.search.value = "dig by the fence"
        assertEquals("the list's search matched a hidden solution", emptyList<String>(), model.awaitState { it.search == "dig by the fence" }.visibleRows.map { it.id })
        model.search.value = "note 15"
        assertEquals(listOf("note-15"), model.awaitState { it.search == "note 15" }.visibleRows.map { it.id })
    }

    @Test
    fun testTheBoxIsTheFoundFlagAndSolvedReadsAsABadge() = runBlocking {
        val source = bed.source()
        val model = bed.list(source)
        model.awaitState()
        model.toggle("note-3")
        assertTrue(model.awaitState { it.row("note-3").isCompleted }.row("note-3").isCompleted)
        assertTrue(bed.isCompleted("secretNote", "note-3"))
        assertNull(model.awaitState().row("note-3").badge)
        bed.detail("note-3", source).toggleSolved()
        assertEquals("Solved", model.awaitState { it.row("note-3").badge != null }.row("note-3").badge)
        model.toggle("note-nope")
        assertEquals(listOf("secretNote/note-3", "secretNoteSolved/note-3"), bed.storedRows())
        model.toggle("note-3")
        val after = model.awaitState { !it.row("note-3").isCompleted }
        assertNull("an unfound note reads solved", after.row("note-3").badge)
    }

    @Test
    fun testOnlyAGingerIslandNoteWaitsForTheIsland() {
        val model = bed.list()
        val state = model.awaitState()
        for (id in listOf("note-3", "note-15", "note-16")) assertNull(id, state.row(id).relevantNow)
        assertEquals(false, state.row("note-30").relevantNow)
        assertFalse("Relevant now shows a locked Island note", state.visibleRows.map { it.id }.contains("note-30"))
        assertTrue(TrackerListState.RELEVANT_NOW_SECTION_KEY in model.menu.sections.map { it.key })
        bed.setGingerIsland(true)
        val open = model.awaitState { it.row("note-30").relevantNow == true }
        assertTrue(open.visibleRows.map { it.id }.contains("note-30"))
        val valley = bed.list(bed.source(bed.bundledNotes)).awaitState()
        assertTrue("a valley note has a context", valley.rows.all { it.relevantNow == null })
        assertFalse("the bundled notes offer Relevant now", TrackerListRules.offersRelevantNow(valley.rows))
    }

    @Test
    fun testFarmAIsNotShownOnFarmB() = runBlocking {
        val source = bed.source()
        val model = bed.list(source)
        model.awaitState()
        model.toggle("note-3")
        bed.detail("note-3", source).toggleSolved()
        model.awaitState { it.row("note-3").badge == "Solved" }
        bed.switchFarm(bed.farmB)
        val onB = model.awaitState { !it.row("note-3").isCompleted }
        assertNull("farm A's solved shows on farm B", onB.row("note-3").badge)
        assertFalse(bed.detail("note-3", source).awaitState().isSolved)
        bed.switchFarm(bed.farmA)
        val onA = model.awaitState { it.row("note-3").isCompleted }
        assertEquals("Solved", onA.row("note-3").badge)
    }

    /** Per-player (iOS `ProgressScope`): a farmhand's flags are its own; the host's are stored under "". */
    @Test
    fun aFarmhandsFlagsAreItsOwn() = runBlocking {
        val host = bed.list(bed.source())
        val farmhandSource = bed.source(player = bed.coop.farmhandViewed(bed.farmA, "player-2"))
        val farmhand = bed.list(farmhandSource)
        farmhand.awaitState()
        farmhand.toggle("note-3")
        assertTrue(farmhand.awaitState { it.row("note-3").isCompleted }.row("note-3").isCompleted)
        assertFalse("a farmhand's found shows for the host", host.awaitState().row("note-3").isCompleted)
        assertEquals(
            listOf("player-2"),
            bed.db.getTrackerProgressDao().allRows(bed.farmA).filter { it.domain.startsWith("secretNote") }.map { it.playerId },
        )
    }

    @Test
    fun testShowSolutionsIsADeviceWideExtraAndNeverAStoreWrite() {
        val model = bed.list()
        assertFalse(model.awaitState().showsAllSolutions)
        assertEquals("Solutions", model.showAllSection().title)
        assertEquals(listOf("Hide solutions", "Show solutions"), model.showAllSection().choices.map { it.title })
        assertTrue(model.showAllSection().choices[0].isDefault)
        model.showAllSection().choices[1].select()
        assertTrue(model.awaitState { it.showsAllSolutions }.showsAllSolutions)
        assertEquals(mapOf("spoilers.showAll" to "on"), bed.displayOptions.options("secretNotes").extras)
        bed.switchFarm(bed.farmB)
        assertTrue("the switch is per farm", bed.list().awaitState().showsAllSolutions)
        model.showAllSection().choices[0].select()
        assertEquals("off leaves a key behind", emptyMap<String, String>(), bed.displayOptions.options("secretNotes").extras)
        assertFalse(model.awaitState { !it.showsAllSolutions }.showsAllSolutions)
        assertEquals("the switch wrote the tracker store", emptyList<String>(), bed.storedRows(bed.farmA) + bed.storedRows(bed.farmB))
        assertTrue("the sheet has no Solutions section", model.menu.sections.map { it.title }.contains("Solutions"))
    }

    @Test
    fun testTheLostBooksPlankIsTheInjectedCountAndTheMuseumRowOpensTheMuseum() {
        val books = MutableStateFlow(LostBooks(4, 21))
        val model = bed.list(bed.source(lostBooks = books))
        val plank = model.awaitState { it.lostBooks.total == 21 }.lostBooksPlank
        assertEquals(listOf("Lost Books", "4", "21"), listOf(plank.title, "${plank.numerator}", "${plank.denominator}"))
        assertNull(plank.icon)
        assertEquals("Lost Books, 4 of 21", plank.accessibilityLabel)
        books.value = LostBooks(5, 21)
        assertEquals("Lost Books, 5 of 21", model.awaitState { it.lostBooks.found == 5 }.lostBooksPlank.accessibilityLabel)
        var opens = 0
        model.onOpenMuseum = { opens += 1 }
        model.openMuseum()
        assertEquals(1, opens)
        assertEquals("Museum", SecretNotesListModel.MUSEUM_ROW_TITLE)
        assertEquals("Lost Books are ticked in the Museum", SecretNotesListModel.MUSEUM_ROW_SUBTITLE)
    }

    /** iOS `testTheFactoryPushesANotesPage`, at model level: the row's tap reports the note; the page titles itself. */
    @Test
    fun testTheFactoryPushesANotesPage() {
        val source = bed.source()
        val model = bed.list(source)
        val opened = mutableListOf<String>()
        model.openDetail = { opened += it }
        model.open("note-3")
        assertEquals(listOf("note-3"), opened)
        assertEquals("Secret Note #3", bed.detail("note-3", source).title)
        assertNull(SecretNoteDetailModel.of("nope", source, bed.displayOptions, bed.scope))
    }

    /** iOS `testTheSearchProviderListsEveryNoteAndNeverItsSolution`, against the full rows this ticket adds. */
    @Test
    fun testTheSearchProviderListsEveryNoteAndNeverItsSolution() = runBlocking {
        val notes = bed.bundledNotes
        val search = bed.guideData.secretNoteSearchRows()
        assertEquals(search.map { it.id }, notes.map { it.id })
        assertEquals(search.map { it.title }, notes.map { it.title })
        assertEquals(search.map { it.hint }, notes.map { it.hint })
        val entities = SecretNotesSearchProvider.entities(search)
        assertEquals(27, entities.size)
        for ((note, entity) in notes.zip(entities)) {
            val fields = listOf(entity.title, entity.subtitle ?: "") + entity.keywords
            assertFalse("${entity.title} carries its solution", fields.any { it.contains(note.solution) })
            assertNotEquals(note.hint, note.solution)
        }
    }

    @Test
    fun testTheBundledTableMakesEveryRowAndNamesEveryReward() {
        val source = bed.source(bed.bundledNotes)
        assertEquals((1..27).toList(), bed.list(source).awaitState().rows.map { it.inGameOrder })
        for (note in bed.bundledNotes) {
            val detail = bed.detail(note.id, source)
            detail.reveal()
            val state = detail.awaitState { it.visibleSolution != null }
            assertEquals(note.id, note.rewardItemIds.size, state.rewards.size)
            for (reward in state.rewards) {
                assertNotEquals("${note.id}: ${reward.itemId} has no name", reward.itemId, reward.name)
            }
            if (note.villagerIds.isNotEmpty()) assertNotNull(note.id, state.villagersText)
        }
    }

    // Double-tap safety

    @Test
    fun aDoubleTapOnSolvedForAnUnfoundNoteWritesNothing() = runBlocking {
        val source = bed.source()
        val detail = bed.detail("note-15", source)
        listOf(async { detail.toggleSolved() }, async { detail.toggleSolved() }).awaitAll()
        assertEquals(emptyList<String>(), bed.storedRows())
        // Two quick taps on the box: found, then unfound; never a lost write.
        val list = bed.list(source)
        listOf(async { list.toggle("note-15") }, async { list.toggle("note-15") }).awaitAll()
        assertFalse(bed.isCompleted("secretNote", "note-15"))
        assertEquals("a cleared flag leaves no row", emptyList<String>(), bed.storedRows())
    }

    // ASV-535: the write lock is the farm and player's, not the source's

    /**
     * Two sources of one farm (two tabs, DECISIONS A18), each writing on its own real thread over a [FarmStore] with
     * `Dispatchers.IO` on a database this test opens. Note 3 is found; one source un-finds it while the other toggles its
     * Solved box, whose write reads "found" first ([SecretNotesProgress.toggleSolved]). A Room query callback holds the
     * Solved write after its guard read until the un-find has landed, and the un-find until the Solved box has read,
     * so with a lock per source the Solved box acts on a "found" the un-find made stale and flips the flag of a note no
     * longer found. Under the farm and player's lock the guard reads inside the lock: whenever the un-find came first
     * the solved flag is unchanged (it flips only when the Solved box came first, on a found note).
     */
    @Test
    fun anUnfindAndASolveOnTwoSources_neverLeaveASolvedFlagFlipped() {
        val writer = ThreadLocal<String?>()
        val solverRead = CountDownLatch(1)
        val unfindLanded = CountDownLatch(1)
        val heldBegins = AtomicInteger()
        val racing = Room.inMemoryDatabaseBuilder(bed.context, StardewDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback({ sql, _ ->
                // A write's transaction, on its writer's coroutine: the Solved box's comes after its guard read.
                if (sql.startsWith("BEGIN")) when (writer.get()) {
                    SOLVER -> if (solverRead.count > 0) {
                        heldBegins.incrementAndGet()
                        solverRead.countDown()
                        unfindLanded.await(1, TimeUnit.SECONDS)
                    }
                    UNFINDER -> {
                        heldBegins.incrementAndGet()
                        solverRead.await(1, TimeUnit.SECONDS)
                    }
                }
            }, Runnable::run)
            .build()
        val sources = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingStore = FarmStore(
                racing.getFarmDao(), racing.getTrackerProgressDao(),
                bed.context.getSharedPreferences("secret-notes-racing", Context.MODE_PRIVATE), Dispatchers.IO,
            )
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val notes = SecretNotesProgress(racingStore, farm)
            runBlocking { notes.toggleFound("note-3") }
            fun tab() = SecretNotesSource(
                SecretNotesFixtures.notes, flowOf(notes), flowOf(FarmContext.NEW_FARM_DEFAULT), flowOf(LostBooks(0, 21)),
                sources,
            )
            val unfinder = tab()
            val solver = tab()
            val landed = CopyOnWriteArrayList<String>()
            val start = CountDownLatch(1)
            val unfind = pool.submit {
                start.await()
                runBlocking(writer.asContextElement(UNFINDER)) {
                    unfinder.write { progress ->
                        progress.toggleFound("note-3")
                        landed += UNFINDER
                        unfindLanded.countDown()
                    }
                }
            }
            val solve = pool.submit {
                start.await()
                runBlocking(writer.asContextElement(SOLVER)) {
                    solver.write { progress ->
                        progress.toggleSolved("note-3")
                        landed += SOLVER
                    }
                }
            }
            start.countDown()
            unfind.get(10, TimeUnit.SECONDS)
            solve.get(10, TimeUnit.SECONDS)

            assertTrue("the callback saw the writes' transactions", heldBegins.get() > 0)
            assertFalse("un-found", runBlocking { notes.isFound("note-3") })
            val solved = racing.getTrackerProgressDao()
                .find(farm, SecretNotesDomains.SECRET_NOTE_SOLVED, "note-3", ProgressScope.HOST)?.completed == true
            assertEquals("the taps landed $landed", landed.first() == SOLVER, solved)
        } finally {
            sources.cancel()
            pool.shutdownNow()
            racing.close()
        }
    }

    private companion object {
        const val UNFINDER = "un-find"
        const val SOLVER = "solve"
    }
}
