package com.pickledgames.stardewvalleyguide.extras

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideData
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataSource
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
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
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * [BooksListModel] and [BookDetailModel] (ASV-257) over the committed `Books.json` / `BooksellerVisits.json` and a Room
 * in-memory [FarmStore], with the iOS `ExtrasViewModelTests.swift` books cases ported (named per test).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class BooksModelsTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("books-models-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val optionsPreferences = context.getSharedPreferences("books-models-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmA = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val farmB = db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
    private val progressA = ExtrasProgress(store, farmA)
    private val currentProgress = MutableStateFlow<ExtrasProgress?>(progressA)
    private val farm = MutableStateFlow(FarmContext.NEW_FARM_DEFAULT)
    private val scope = room.scope()

    private val guideData = GuideDataTestFiles.guideData()
    private val tables = ExtrasTables(guideData)
    private val books = runBlocking { tables.books() }
    private val visits = runBlocking { tables.booksellerVisits() }
    private val items = runBlocking { guideData.itemGraph() }

    @After
    fun close() {
        optionsPreferences.edit().clear().commit()
    }

    private fun source() = BooksSource(books, visits, currentProgress, farm, scope, items)

    private fun list(source: BooksSource = source()) = BooksListModel(source, displayOptions, scope)

    private fun page(id: String, source: BooksSource = source()) = BookDetailModel.of(id, source, scope)!!

    private fun <S> StateFlow<S>.await(predicate: (S) -> Boolean): S =
        runBlocking { withTimeout(10_000) { first(predicate) } }

    private fun BooksListModel.awaitState(predicate: (BooksListState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun BookDetailModel.awaitState(predicate: (BookDetailState) -> Boolean = { true }) =
        state.await { it.isLoaded && predicate(it) }

    private fun readIds(farmId: Long = farmA) = runBlocking { ExtrasProgress(store, farmId).readIds().first() }

    // Ticket criteria

    @Test
    fun aFreshFarmPlankIsBooksZeroOfTwentySix() {
        val state = list().awaitState()
        assertEquals("Books", state.progress?.title)
        assertEquals(0 to 26, state.progress!!.numerator to state.progress!!.denominator)
        assertEquals(26, state.visibleRows.size)
    }

    @Test
    fun kindSkillLeavesSevenRowsAndPlankZeroOfSeven() {
        val model = list()
        model.awaitState()
        model.setKind(BookKind.SKILL)
        val state = model.awaitState { it.kind == BookKind.SKILL }
        assertEquals(7, state.visibleRows.size)
        assertEquals(7, state.kindRows.size)
        assertEquals(0 to 7, state.progress!!.numerator to state.progress!!.denominator)
        assertEquals(listOf(BooksCatalog.SKILL_SECTION), state.sections.map { it.title })
    }

    @Test
    fun aReadBookDropsOutUnderRelevantNow() = runBlocking {
        val model = list()
        model.awaitState()
        model.toggle("price-catalogue")
        val state = model.awaitState { it.row("price-catalogue")?.isCompleted == true }
        assertTrue(TrackerListState.relevantNow(state.options))
        assertFalse(state.visibleRows.any { it.id == "price-catalogue" })
        assertEquals(25, state.visibleRows.size)
        assertEquals(1 to 26, state.progress!!.numerator to state.progress!!.denominator)
    }

    @Test
    fun theSpringLineIsTheSentence() {
        val state = page("price-catalogue").awaitState()
        assertEquals(
            "Bookseller in Spring: possible days 11, 12, 21, 22 and 25. He comes on 2 of them; the days change each year.",
            state.booksellerLine,
        )
    }

    @Test
    fun aBookWithNoBooksellerSourceHasNoLine() {
        val page = page("book-of-mysteries")
        assertFalse(page.isSoldByBookseller)
        assertNull(page.awaitState().booksellerLine)
        assertNull(page("the-diamond-hunter").awaitState().booksellerLine)
    }

    // iOS ExtrasViewModelTests (books half)

    /** iOS `testListIDsPlaceholdersAndDomainsAreTheGatesNames` (books / raccoon half). */
    @Test
    fun listIdsPlaceholdersAndDomainsAreTheGatesNames() {
        assertEquals("extras.books", BooksListModel.LIST_ID)
        assertEquals("Search books", BooksListModel.PLACEHOLDER)
        assertEquals("extras.raccoon", RaccoonListModel.LIST_ID)
        assertEquals("Search requests", RaccoonListModel.PLACEHOLDER)
        assertEquals(listOf("bookRead", "raccoonRequest"), listOf(ExtrasDomains.BOOK_READ, ExtrasDomains.RACCOON_REQUEST))
    }

    /** iOS `testEveryBookIsARowInItsKindsSection`. */
    @Test
    fun everyBookIsARowInItsKindsSection() {
        val state = list().awaitState()
        assertEquals(26, state.rows.size)
        assertEquals(19, state.rows.count { it.sectionTitle == "Power books" })
        assertEquals(7, state.rows.count { it.sectionTitle == "Skill books" })
        assertEquals("Price Catalogue", state.row("price-catalogue")?.title)
        assertEquals("Shows the sell price of the items in your inventory.", state.row("price-catalogue")?.subtitle)
        assertEquals(listOf("Power books", "Skill books"), state.sections.map { it.title })
    }

    /** iOS `testRelevantNowIsUnread`. */
    @Test
    fun relevantNowIsUnread() = runBlocking {
        val model = list()
        assertEquals(setOf(true), model.awaitState().rows.map { it.relevantNow }.toSet())
        model.toggle("price-catalogue")
        val state = model.awaitState { it.row("price-catalogue")?.isCompleted == true }
        assertEquals(false, state.row("price-catalogue")?.relevantNow)
        assertEquals(25, state.visibleRows.size)
        assertEquals(setOf("price-catalogue"), readIds())
    }

    /** iOS `testTheKindFilterIsSessionStateOnly`. */
    @Test
    fun theKindFilterIsSessionStateOnly() {
        val model = list()
        model.awaitState()
        model.setKind(BookKind.SKILL)
        val skill = model.awaitState { it.kind == BookKind.SKILL }
        assertEquals(7, skill.kindRows.size)
        assertEquals(setOf("Skill books"), skill.visibleRows.map { it.sectionTitle }.toSet())
        model.setKind(BookKind.POWER)
        assertEquals(19, model.awaitState { it.kind == BookKind.POWER }.visibleRows.size)
        model.setKind(null)
        assertEquals(26, model.awaitState { it.kind == null }.visibleRows.size)
        assertTrue("the Kind filter saved an entry", optionsPreferences.all.isEmpty())
        assertEquals(emptySet<String>(), readIds())
        assertEquals("Kind", model.menu.sections.last().title)
        // The sheet's choice also sets it, and the pill key is the stable "Kind".
        val kind = model.menu.sections.single { it.key == BooksListModel.KIND_SECTION_KEY }
        assertEquals(listOf("All", "Power", "Skill"), kind.choices.map { it.title })
        kind.choices[2].select()
        assertEquals(7, model.awaitState { it.kind == BookKind.SKILL }.visibleRows.size)
        assertTrue(model.menu.sections.single { it.key == "Kind" }.choices[2].isOn)
        assertEquals(listOf("Kind"), model.menu.layout(BooksListModel.PILL_KEYS).pills.map { it.key })
        assertTrue(optionsPreferences.all.isEmpty())
    }

    /**
     * ASV-443 (BACKLOG 11.8.2): iOS `setKind` calls `menu.refresh()` (`ExtrasViewModels.swift:85-88`), so an open sheet
     * redraws its Kind section; the menu's revision moves by one per call.
     */
    @Test
    fun setKind_refreshesTheMenu() {
        val model = list()
        model.awaitState()
        val before = model.menu.revision.value
        model.setKind(BookKind.SKILL)
        assertEquals(before + 1, model.menu.revision.value)
        model.setKind(null)
        assertEquals(before + 2, model.menu.revision.value)
    }

    /** iOS `testABookRowOpensItsItem`. */
    @Test
    fun aBookRowOpensItsItem() {
        val model = list()
        val opened = mutableListOf<String>()
        model.openItem = { opened += it }
        model.open("price-catalogue")
        model.open("no-such-book")
        assertEquals(listOf("(UNSOURCED)PriceCatalogue"), opened)
        assertEquals(emptySet<String>(), readIds())
    }

    /** iOS `testABooksellerBooksPageListsTheFarmSeasonsDays`. */
    @Test
    fun aBooksellerBooksPageListsTheFarmSeasonsDays() {
        val page = page("price-catalogue")
        assertTrue(page.awaitState().booksellerLine!!.startsWith("Bookseller in Spring"))
        farm.value = farm.value.copy(season = Season.FALL)
        assertEquals(
            "Bookseller in Fall: possible days 4, 7, 8, 9, 12, 19, 22 and 25. He comes on 2 of them; the days change each year.",
            page.awaitState { it.booksellerLine?.contains("Fall") == true }.booksellerLine,
        )
        assertNull(page("book-of-mysteries").awaitState().booksellerLine)
        assertNotNull("a book with two sources lost its days", page("the-art-o-crabbing").awaitState().booksellerLine)
    }

    /** iOS `testABooksPageBoxIsTheReadFlag`. */
    @Test
    fun aBooksPageBoxIsTheReadFlag() = runBlocking {
        val source = source()
        val page = page("price-catalogue", source)
        assertFalse(page.awaitState().isRead)
        page.toggle()
        assertTrue(page.awaitState { it.isRead }.isRead)
        assertEquals(true, list(source).awaitState().row("price-catalogue")?.isCompleted)
        assertEquals(setOf("price-catalogue"), readIds())
        assertEquals("Power book", page.kindLine)
        assertEquals("Price Catalogue", page.title)
        assertEquals(listOf("Sold by the Bookseller."), page.sources)
        assertEquals("Skill book", page("bait-and-bobber").kindLine)
    }

    /** iOS `testStateOnFarmAIsAbsentOnFarmB` (books half). */
    @Test
    fun stateOnFarmAIsAbsentOnFarmB() = runBlocking {
        val model = list()
        model.toggle("price-catalogue")
        model.awaitState { it.row("price-catalogue")?.isCompleted == true }
        currentProgress.value = ExtrasProgress(store, farmB)
        model.awaitState { it.row("price-catalogue")?.isCompleted == false }
        currentProgress.value = progressA
        model.awaitState { it.row("price-catalogue")?.isCompleted == true }
        assertEquals(emptySet<String>(), readIds(farmB))
    }

    // Writes, guards, failures

    @Test
    fun aDoubleTapTogglesTwiceNeverActingOnAStaleRead() = runBlocking {
        val model = list()
        model.awaitState()
        // Off this runBlocking's event loop (ASV-535): with the Unconfined store, Room's blocking DAO call would run the
        // other tap inside the first tap's transaction on this thread. The app's store writes on Dispatchers.IO.
        listOf(
            async(Dispatchers.Default) { model.toggle("price-catalogue") },
            async(Dispatchers.Default) { model.toggle("price-catalogue") },
        ).awaitAll()
        model.awaitState { it.row("price-catalogue")?.isCompleted == false }
        assertEquals(emptySet<String>(), readIds())
    }

    @Test
    fun anUnknownIdWritesNothingAndHasNoPage() = runBlocking {
        list().toggle("no-such-book")
        assertEquals(emptySet<String>(), readIds())
        assertNull(BookDetailModel.of("no-such-book", source(), scope))
    }

    @Test
    fun withNoFarmNothingIsReadAndTheBoxWritesNothing() = runBlocking {
        currentProgress.value = null
        val model = list()
        assertEquals(0, model.awaitState().progress!!.numerator)
        model.toggle("price-catalogue")
        assertEquals(emptySet<String>(), readIds())
    }

    @Test
    fun theEmptyStateWayOutShowsCompletedOrClearsTheSearch() = runBlocking {
        val model = list()
        model.search.value = "zzz"
        assertEquals(ListEmptyState.NoMatches, model.awaitState { it.search == "zzz" }.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        model.resolve(ListEmptyState.AllDone)
        assertTrue(model.awaitState { it.options.showCompleted }.options.showCompleted)
        assertEquals(emptySet<String>(), readIds())
    }

    @Test
    fun forCurrentFarmReadsTheSelectedFarmsSeason() = runBlocking {
        store.updateContext(farmA, FarmContext.NEW_FARM_DEFAULT.copy(season = Season.SUMMER))
        val source = BooksSource.load(guideData, store, scope)
        val page = BookDetailModel.of("price-catalogue", source, scope)!!
        // With no farm chosen the first farm (A) is the current one.
        val line = page.awaitState { it.booksellerLine?.startsWith("Bookseller in Summer") == true }.booksellerLine!!
        assertEquals(
            "Bookseller in Summer: possible days 9, 12, 18, 25 and 27. He comes on 2 of them; the days change each year.",
            line,
        )
    }

    @Test
    fun aFailedTableLoadThrows() {
        val broken = GuideData(GuideDataSource { path ->
            if (path == "Books.json") throw IOException("no books") else File(GuideDataTestFiles.assetsDir, path).inputStream()
        })
        val failed = runCatching { runBlocking { BooksSource.load(broken, store, scope) } }
        assertTrue(failed.exceptionOrNull().toString(), failed.isFailure)
    }

    // ASV-535: the Books lock is gone; the toggle's transaction is the guard

    /**
     * Two sources of one farm (two tabs, DECISIONS A18), each toggling one book once on its own real thread over a
     * [FarmStore] with `Dispatchers.IO` on a database this test opens, with no lock in [BooksSource.write]. Each write
     * ([BooksListModel.toggleRead], the list's and the page's: the table check, then the toggle) is held after its fresh read until
     * the other source has read too, so both act on "unread". The toggle reads and writes the flag in one Room
     * transaction, so the second flips what the first wrote: the book ends unread, as two serial taps leave it.
     */
    @Test
    fun twoReadTogglesOnTwoSources_endWhereTheyBegan() {
        val racing = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
        val sources = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val racingStore = FarmStore(
                racing.getFarmDao(), racing.getTrackerProgressDao(),
                context.getSharedPreferences("books-models-racing", Context.MODE_PRIVATE), Dispatchers.IO,
            )
            val farm = racing.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
            val flags = ExtrasProgress(racingStore, farm)
            val book = books.first().id
            val bothRead = CountDownLatch(2)
            val readFirst = CopyOnWriteArrayList<Boolean>()
            val start = CountDownLatch(1)
            val taps = List(2) {
                val tab = BooksSource(books, visits, flowOf(flags), flowOf(FarmContext.NEW_FARM_DEFAULT), sources, items)
                pool.submit {
                    start.await()
                    runBlocking {
                        tab.write { progress, catalog ->
                            readFirst += catalog.isRead(book)
                            bothRead.countDown()
                            bothRead.await(1, TimeUnit.SECONDS)
                            BooksListModel.toggleRead(progress, catalog, book)
                        }
                    }
                }
            }
            start.countDown()
            taps.forEach { it.get(10, TimeUnit.SECONDS) }

            assertEquals("both taps read the book unread", listOf(false, false), readFirst.toList())
            assertEquals(emptySet<String>(), runBlocking { flags.readIds().first() })
            assertEquals("a cleared flag leaves no row", emptyList<Any>(), racing.getTrackerProgressDao().allRows(farm))
        } finally {
            sources.cancel()
            pool.shutdownNow()
            racing.close()
        }
    }
}
