package com.pickledgames.stardewvalleyguide.extras

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.quests.QuestsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import java.io.File
import java.io.IOException
import androidx.room.Room
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flowOf
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * [RaccoonListModel] and [RaccoonRequestDetailModel] (ASV-257) over the committed `RaccoonRequests.json`, the `quest`
 * flag (ASV-248) and a Room in-memory [FarmStore], with the iOS `ExtrasViewModelTests.swift` raccoon cases ported
 * (named per test).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class RaccoonModelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("raccoon-models-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val optionsPreferences = context.getSharedPreferences("raccoon-models-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val farmOfA = RaccoonFarm(ExtrasProgress(store, farmA), QuestsProgress(store, farmA))
    private val currentFarm = MutableStateFlow<RaccoonFarm?>(farmOfA)
    private val scope = room.scope()

    private val guideData = GuideDataTestFiles.guideData()
    private val requests = runBlocking { ExtrasTables(guideData).raccoonRequests() }
    private val items = runBlocking { guideData.itemGraph() }

    @After
    fun close() {
        optionsPreferences.edit().clear().commit()
    }

    private fun source() = RaccoonSource(requests, currentFarm, scope, items)

    private fun list(source: RaccoonSource = source()) = RaccoonListModel(source, displayOptions, scope)

    private fun page(id: String, source: RaccoonSource = source()) = RaccoonRequestDetailModel.of(id, source, scope)!!

    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
        runBlocking { withTimeout(10_000) { first(predicate) } }

    private fun RaccoonListModel.awaitState(predicate: (RaccoonListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun RaccoonRequestDetailModel.awaitState(predicate: (RaccoonRequestDetailState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun doneIds(farmId: Long = farmA) =
        runBlocking { ExtrasProgress(store, farmId).doneRequestIds().first() }

    private fun finishStump(farmId: Long = farmA) = runBlocking {
        QuestsProgress(store, farmId).toggleQuest("the-giant-stump")
    }

    // Ticket criteria

    @Test
    fun beforeTheStumpNoRequestHasABoxAndEachCarriesTheBadge() = runBlocking {
        val model = list()
        val state = model.awaitState()
        assertEquals(listOf("1", "2", "3", "4", "5"), state.rows.map { it.id })
        assertTrue(state.rows.none { it.isToggleable })
        assertTrue(state.rows.all { it.badge == "After The Giant Stump" })
        assertTrue(state.showsStumpNote)
        model.toggle("1")
        assertEquals("a request without a box was ticked", emptySet<String>(), doneIds())
    }

    @Test
    fun afterTheStumpOnlyRequestOneHasABox() {
        finishStump()
        val state = list().awaitState { !it.showsStumpNote }
        assertEquals(listOf("1"), state.rows.filter { it.isToggleable }.map { it.id })
        assertTrue(state.rows.all { it.badge == null })
        assertEquals(listOf("1"), state.relevantIds)
    }

    @Test
    fun tickingOneThenTwoThenUntickingTwoMakesTwoTheNextAgain() = runBlocking {
        finishStump()
        val model = list()
        model.awaitState { !it.showsStumpNote }
        model.toggle("1")
        model.toggle("2")
        assertEquals(listOf("3"), model.awaitState { it.relevantIds == listOf("3") }.relevantIds)
        model.toggle("2")
        val state = model.awaitState { it.relevantIds == listOf("2") }
        assertEquals(listOf("1", "2"), state.rows.filter { it.isToggleable }.map { it.id })
        assertEquals(setOf("1"), doneIds())
    }

    @Test
    fun theRepeatLineStartsAfterRequestFive() {
        val state = list().awaitState()
        assertTrue(state.repeatLine, state.repeatLine!!.startsWith("After request 5"))
        assertFalse(state.rows.any { it.id == "repeat" })
        assertEquals("Raccoon Requests", state.progress?.title)
        assertEquals(0 to 5, state.progress!!.numerator to state.progress!!.denominator)
    }

    // iOS ExtrasViewModelTests (raccoon half)

    /** iOS `testAFreshFarmShowsNoRaccoonBox`. */
    @Test
    fun aFreshFarmShowsNoRaccoonBox() = runBlocking {
        val model = list()
        val state = model.awaitState()
        assertEquals(listOf("1", "2", "3", "4", "5"), state.rows.map { it.id })
        assertTrue(state.repeatLine!!.startsWith("After request 5: "))
        assertEquals(emptyList<RaccoonTrackerRow>(), state.rows.filter { it.isToggleable })
        assertEquals(emptyList<String>(), state.relevantIds)
        assertTrue(state.showsStumpNote)
        assertEquals("After The Giant Stump", state.row("1")?.badge)
        model.toggle("1")
        assertEquals(emptySet<String>(), doneIds())
    }

    /** iOS `testOnlyTheNextRequestIsRelevantAfterTheStump`. */
    @Test
    fun onlyTheNextRequestIsRelevantAfterTheStump() = runBlocking {
        finishStump()
        val model = list()
        assertFalse(model.awaitState { !it.showsStumpNote }.showsStumpNote)
        assertEquals(listOf("1"), model.awaitState().relevantIds)
        model.toggle("1")
        model.toggle("2")
        val after12 = model.awaitState { it.relevantIds == listOf("3") }
        assertEquals(listOf("1", "2", "3"), after12.rows.filter { it.isToggleable }.map { it.id })
        model.toggle("2")
        model.awaitState { it.relevantIds == listOf("2") }
        model.toggle("4")
        assertFalse("a later request was ticked out of order", "4" in doneIds())
        // The next is the lowest undone, not the one after the highest done: with 1 and 3 done, 2 is next.
        model.toggle("2")
        model.toggle("3")
        model.toggle("2")
        assertEquals(listOf("2"), model.awaitState { it.relevantIds == listOf("2") }.relevantIds)
        assertEquals(setOf("1", "3"), doneIds())
    }

    /** iOS `testARequestsPageListsItsSlotsAndOpensTheirItems`. */
    @Test
    fun aRequestsPageListsItsSlotsAndOpensTheirItems() {
        val page = page("1")
        assertEquals(listOf("Crab pot catch: one of", "Smoked fish: one of"), page.slots.map { it.title })
        val clam = page.slots[0].lines.first()
        assertEquals("Clam ×5", clam.title)
        val sardine = page.slots[1].lines.first()
        assertEquals("Spring", sardine.subtitle)
        val opened = mutableListOf<String>()
        page.openItem = { opened += it }
        page.open(sardine)
        assertEquals(listOfNotNull(sardine.itemId), opened)
        assertEquals("Reward: one of", page.rewards?.title)
        val state = page.awaitState()
        assertNotNull("no reason for the missing box", state.waitNote)
        assertEquals(RaccoonListModel.STUMP_NOTE, state.waitNote)
        assertFalse(state.isToggleable)
        assertEquals("Two of these, picked at random", page("5").slots.first().title)
        val repeat = page("repeat")
        assertNotNull(repeat.note)
        assertFalse(repeat.awaitState().isToggleable)
        assertNull(repeat.awaitState().waitNote)
        assertEquals("After request 5", repeat.title)
        assertEquals("Request 1", page.title)
    }

    /** iOS `testStateOnFarmAIsAbsentOnFarmB` (raccoon half). */
    @Test
    fun stateOnFarmAIsAbsentOnFarmB() = runBlocking {
        finishStump()
        val model = list()
        model.awaitState { !it.showsStumpNote }
        model.toggle("1")
        model.awaitState { it.row("1")?.isCompleted == true }
        currentFarm.value = RaccoonFarm(ExtrasProgress(store, farmB), QuestsProgress(store, farmB))
        val onB = model.awaitState { it.row("1")?.isCompleted == false }
        assertTrue("the stump is per farm", onB.showsStumpNote)
        currentFarm.value = farmOfA
        model.awaitState { it.row("1")?.isCompleted == true }
        assertEquals(emptySet<String>(), doneIds(farmB))
    }

    // The request page's box and wait notes

    @Test
    fun thePageBoxFollowsTheNextRequest() = runBlocking {
        val source = source()
        val one = page("1", source)
        val two = page("2", source)
        finishStump()
        assertTrue(one.awaitState { it.isToggleable }.isToggleable)
        assertEquals(RaccoonRequestDetailModel.EARLIER_FIRST, two.awaitState { it.waitNote != RaccoonListModel.STUMP_NOTE }.waitNote)
        two.toggle()
        assertEquals("a page without a box was ticked", emptySet<String>(), doneIds())
        one.toggle()
        assertTrue(one.awaitState { it.isDone }.isToggleable)
        val nowTwo = two.awaitState { it.isToggleable }
        assertNull(nowTwo.waitNote)
        assertEquals(setOf("1"), doneIds())
    }

    @Test
    fun aRewardLineWithNoItemIsTextOnly() {
        val repeat = page("repeat")
        assertTrue(repeat.slots.isEmpty())
        val lines = repeat.rewards?.lines.orEmpty()
        val text = lines.single { it.itemId == null }
        assertEquals("The next item you have not shipped (or 5 Mystery Boxes)", text.title)
        assertEquals("reward.2", text.id)
        assertTrue(lines.any { it.title == "Seeds for the season: Carrot Seeds ×25" })
    }

    // Writes, guards, failures

    @Test
    fun aDoubleTapNeverTicksPastTheNext() = runBlocking {
        finishStump()
        val model = list()
        model.awaitState { !it.showsStumpNote }
        listOf(async { model.toggle("1") }, async { model.toggle("1") }).awaitAll()
        model.awaitState { it.row("1")?.isCompleted == false }
        assertEquals(emptySet<String>(), doneIds())
    }

    /**
     * The write lock: with 1 done, "untick 1" and "tick 2" race. Under the lock "tick 2" reads after the untick, finds 2
     * is no longer the next and writes nothing: `{}`. Without it both read `{1}` and 2 is ticked: `{2}`.
     */
    @Test
    fun racingUntickOneAndTickTwoNeverTicksPastTheNext() = runBlocking {
        finishStump()
        val model = list()
        model.awaitState { !it.showsStumpNote }
        model.toggle("1")
        assertEquals(setOf("1"), doneIds())
        listOf(async { model.toggle("1") }, async { model.toggle("2") }).awaitAll()
        assertEquals(emptySet<String>(), doneIds())
        assertEquals(listOf("1"), model.awaitState { it.relevantIds == listOf("1") }.relevantIds)
    }

    @Test
    fun withNoFarmTheGateIsShutAndNothingIsWritten() = runBlocking {
        currentFarm.value = null
        val model = list()
        assertTrue(model.awaitState().showsStumpNote)
        model.toggle("1")
        assertEquals(emptySet<String>(), doneIds())
    }

    @Test
    fun openReportsOnlyKnownRequests() {
        val model = list()
        val opened = mutableListOf<String>()
        model.openDetail = { opened += it }
        model.open("3")
        model.open("9")
        assertEquals(listOf("3"), opened)
        assertNull(RaccoonRequestDetailModel.of("9", source(), scope))
    }

    @Test
    fun forCurrentFarmReadsTheSelectedFarmsQuestFlag() = runBlocking {
        finishStump(farmA)
        val model = RaccoonListModel(RaccoonSource.load(guideData, store, scope), displayOptions, scope)
        assertEquals(listOf("1"), model.awaitState { !it.showsStumpNote }.relevantIds)
    }

    // ASV-412: the Giant Stump gate reads every player (iOS `CoopChromeTests.swift:180`, `:198`)

    private val coopPreferences = context.getSharedPreferences("raccoon-models-coop", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val coop = CoopTestPlayers(store, coopPreferences, scope)

    /** The list over the current farm (farm A) as the shell builds it: the stump gate asks [coop]'s roster. */
    private fun coopList() = runBlocking {
        RaccoonListModel(RaccoonSource.load(guideData, store, scope, coop.player(farmA)), displayOptions, scope)
    }

    /** iOS `testTheGiantStumpGateIsDoneWhenAnyPlayerHasDoneIt`: Sam's done stump opens the requests for the host too. */
    @Test
    fun testTheGiantStumpGateIsDoneWhenAnyPlayerHasDoneIt() = runBlocking {
        coop.add(farmA, SAM)
        runBlocking { QuestsProgress(store, farmA, SAM).toggleQuest("the-giant-stump") }
        assertFalse("the host's own quest is not done", QuestsProgress(store, farmA).isQuestDone("the-giant-stump"))

        // The host is viewed: the gate is still open, since one player's stump opens the requests for all.
        val model = coopList()
        val state = model.awaitState { !it.showsStumpNote }
        assertEquals(listOf("1"), state.relevantIds)
        assertTrue(state.rows.all { it.badge == null })

        // The write's guard reads every player too: request 1 ticks (the shared row, stored under the host).
        model.toggle("1")
        assertEquals(setOf("1"), doneIds())
        assertEquals(listOf(""), db.getTrackerProgressDao().allRows(farmA).filter { it.domain == ExtrasDomains.RACCOON_REQUEST }.map { it.playerId })

        // The control: read as one player (the host alone, as before sprint 6), the same rows keep the gate shut.
        val hostOnly = RaccoonListModel(RaccoonSource.load(guideData, store, scope), displayOptions, scope)
        assertTrue(hostOnly.awaitState().showsStumpNote)
    }

    /** The reverse (iOS `anyPlayerHasCompleted`): the host's done stump opens the requests while Sam is viewed. */
    @Test
    fun theHostsDoneStumpOpensTheGateWhileAFarmhandIsViewed() {
        coop.add(farmA, SAM)
        coop.view(farmA, SAM)
        finishStump()
        assertFalse(runBlocking { QuestsProgress(store, farmA, SAM).isQuestDone("the-giant-stump") })

        val state = coopList().awaitState { !it.showsStumpNote }
        assertEquals(listOf("1"), state.relevantIds)
    }

    /** iOS `testTheGiantStumpGateOnASinglePlayerFarmReadsAsBefore`: the viewed (host) player's quest alone. */
    @Test
    fun testTheGiantStumpGateOnASinglePlayerFarmReadsAsBefore() {
        val shut = coopList()
        assertTrue(shut.awaitState().showsStumpNote)
        assertTrue(shut.awaitState().rows.none { it.isToggleable })

        finishStump()
        assertEquals(listOf("1"), shut.awaitState { !it.showsStumpNote }.relevantIds)
        assertEquals(listOf("1"), coopList().awaitState { !it.showsStumpNote }.relevantIds)
    }

    @Test
    fun aFailedTableLoadThrows() {
        val broken = GuideData(GuideDataSource { path ->
            if (path == "RaccoonRequests.json") {
                throw IOException("no requests")
            } else {
                File(GuideDataTestFiles.assetsDir, path).inputStream()
            }
        })
        val failed = runCatching { runBlocking { RaccoonSource.load(broken, store, scope) } }
        assertTrue(failed.exceptionOrNull().toString(), failed.isFailure)
    }

    private companion object {
        /** A farmhand's record id and progress `playerId`. */
        const val SAM = "player-SAM"
    }

    // ASV-535: the write lock is the farm's, not the source's

    /**
     * Two sources of one farm (two tabs, DECISIONS A18), each writing on its own real thread over a [FarmStore] with
     * `Dispatchers.IO` on a database this test opens. From request 1 ticked (the stump done), one source unticks 1 while
     * the other ticks 2. The untick's write starts first and is held, inside its lock, until the tick has made its guard
     * read (at most 1 s); the tick is then held until the untick has landed. With a lock per source (or a guard read
     * made before the lock) the tick acts on a read the untick made stale and leaves 2 ticked with 1 unticked, past the
     * next request. Under the farm's lock the tick reads only after the untick has landed: 1 is the next again, 2 has no
     * box, and nothing is ticked. (Had the tick come first, 2 alone would be ticked: an untick of 1 is allowed on any
     * ticked request, as on iOS.)
     */
    @Test
    fun twoSourcesOnTwoThreads_neverTickPastTheNextRequest() {
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
        val sources = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingStore = FarmStore(
                racing.getFarmDao(), racing.getTrackerProgressDao(),
                context.getSharedPreferences("raccoon-models-racing", Context.MODE_PRIVATE), Dispatchers.IO,
            )
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val flags = ExtrasProgress(racingStore, farm)
            val quests = QuestsProgress(racingStore, farm)
            runBlocking {
                quests.toggleQuest(RaccoonCatalog(requests).stumpQuestId!!)
                flags.toggleRequest("1")
            }
            fun tab() = RaccoonSource(requests, flowOf(RaccoonFarm(flags, quests)), sources, items)
            val unticker = tab()
            val ticker = tab()
            val untickInside = CountDownLatch(1)
            val tickerRead = CountDownLatch(1)
            val untickLanded = CountDownLatch(1)
            val landed = CopyOnWriteArrayList<String>()
            val untick = pool.submit {
                runBlocking {
                    unticker.write { progress, catalog ->
                        untickInside.countDown()
                        tickerRead.await(1, TimeUnit.SECONDS)
                        RaccoonListModel.toggleRequest(progress, catalog, "1")
                        landed += "untick"
                        untickLanded.countDown()
                    }
                }
            }
            assertTrue("the untick took its lock", untickInside.await(10, TimeUnit.SECONDS))
            val tick = pool.submit {
                runBlocking {
                    ticker.write { progress, catalog ->
                        tickerRead.countDown()
                        untickLanded.await(1, TimeUnit.SECONDS)
                        RaccoonListModel.toggleRequest(progress, catalog, "2")
                        landed += "tick"
                    }
                }
            }
            untick.get(10, TimeUnit.SECONDS)
            tick.get(10, TimeUnit.SECONDS)

            assertEquals(listOf("untick", "tick"), landed.toList())
            assertEquals("2 ticked past the next", emptySet<String>(), runBlocking { flags.doneRequestIds().first() })
        } finally {
            sources.cancel()
            pool.shutdownNow()
            racing.close()
        }
    }
}
