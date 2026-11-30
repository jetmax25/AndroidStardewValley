package com.pickledgames.stardewvalleyguide.quests

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListEmptyState
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [QuestsListModel] and [SpecialOrdersListModel] (ASV-250) over the committed `Quests.json` / `SpecialOrders.json` and
 * a Room in-memory [FarmStore], plus iOS `QuestsRelevanceTests.swift:31,35` ("Relevant now shows it") at list level.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class QuestsListModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("quests-list-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val optionsPreferences = context.getSharedPreferences("quests-list-options", Context.MODE_PRIVATE)
    private val displayOptions = ListDisplayOptionsStore(optionsPreferences)
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val progress = QuestsProgress(store, farmId)
    private val farm = MutableStateFlow(FarmContext.NEW_FARM_DEFAULT)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private val guideData = GuideDataTestFiles.guideData()
    private val bundledQuests = runBlocking { guideData.questRows() }
    private val bundledOrders = runBlocking { guideData.specialOrderRows() }

    @After
    fun close() {
        scope.cancel()
        db.close()
        optionsPreferences.edit().clear().commit()
    }

    private fun source(quests: List<QuestRow> = bundledQuests, orders: List<SpecialOrderRow> = bundledOrders) =
        QuestsSource(quests, orders, flowOf(progress), farm, scope)

    private fun setDate(day: Int, season: Season, year: Int = 1) {
        farm.value = farm.value.copy(day = day, season = season, year = year)
    }

    private fun <S> StateFlow<S>.await(loaded: (S) -> Boolean, predicate: (S) -> Boolean = { true }): S =
        runBlocking { withTimeout(10_000) { first { loaded(it) && predicate(it) } } }

    private fun QuestsListModel.awaitState(predicate: (QuestsListState) -> Boolean = { true }) =
        state.await({ it.isLoaded }, predicate)

    private fun SpecialOrdersListModel.awaitState(predicate: (SpecialOrdersListState) -> Boolean = { true }) =
        state.await({ it.isLoaded }, predicate)

    @Test
    fun aFreshFarmHasNothingDoneOnEitherBoard() {
        val model = QuestsListModel(source(), displayOptions, scope)
        val state = model.awaitState()
        assertEquals(listOf("Town special orders", "Qi special orders"), state.boards.map { it.title })
        assertEquals(listOf("0 of 18 done", "0 of 10 done"), state.boards.map { it.subtitle })
        assertEquals(listOf("town", "qi"), state.boards.map { it.id })
        assertEquals("Story quests", state.progress?.title)
        assertEquals(0, state.progress?.numerator)
        assertEquals(bundledQuests.size, state.progress?.denominator)
        assertTrue(state.activeCards.isEmpty())
        assertEquals("quests", QuestsListModel.LIST_ID)
        assertEquals("Search quests", QuestsListModel.PLACEHOLDER)
    }

    @Test
    fun tickingARelevantQuestWritesQuest() = runBlocking {
        val model = QuestsListModel(source(), displayOptions, scope)
        assertEquals(true, model.awaitState().rows.single { it.id == "getting-started" }.relevantNow)
        model.toggle("getting-started")
        assertTrue(progress.isQuestDone("getting-started"))
        assertTrue("an order was ticked", progress.doneOrderIds().first().isEmpty())
        val after = model.awaitState { s -> s.rows.single { it.id == "getting-started" }.isCompleted }
        assertEquals(1, after.progress?.numerator)
        model.toggle("a-dark-reagent")
        assertFalse("a quest whose letter has not come was ticked", progress.isQuestDone("a-dark-reagent"))
    }

    @Test
    fun completeUnpinsTheCardAndCountsOnItsBoard() = runBlocking {
        setDate(2, Season.FALL)
        val source = source()
        val model = QuestsListModel(source, displayOptions, scope)
        val town = SpecialOrdersListModel(SpecialOrderBoard.TOWN, source, displayOptions, scope)
        source.write { p, c -> c.start(p, "a-curious-substance") }
        val pinned = model.awaitState { it.activeCards.isNotEmpty() }
        assertEquals(listOf("a-curious-substance"), pinned.activeCards.map { it.id })
        assertEquals(listOf("a-curious-substance"), town.awaitState { it.activeCards.isNotEmpty() }.activeCards.map { it.id })
        model.complete("a-curious-substance")
        val done = model.awaitState { it.activeCards.isEmpty() }
        assertEquals(listOf("1 of 18 done", "0 of 10 done"), done.boards.map { it.subtitle })
        assertTrue(progress.isOrderDone("a-curious-substance"))
        assertEquals(null, progress.dueDay("a-curious-substance"))
        val row = town.awaitState { s -> s.rows.single { it.id == "a-curious-substance" }.isCompleted }
        assertEquals(1, row.progress?.numerator)
        assertEquals(18, row.progress?.denominator)
    }

    @Test
    fun removeUnpinsWithoutTicking() = runBlocking {
        setDate(2, Season.FALL)
        val source = source()
        val town = SpecialOrdersListModel(SpecialOrderBoard.TOWN, source, displayOptions, scope)
        source.write { p, c -> c.start(p, "a-curious-substance") }
        town.awaitState { it.activeCards.isNotEmpty() }
        town.remove("a-curious-substance")
        town.awaitState { it.activeCards.isEmpty() }
        assertFalse(progress.isOrderDone("a-curious-substance"))
        assertEquals(null, progress.dueDay("a-curious-substance"))
    }

    @Test
    fun aSecondCompleteOnAGoneCardWritesNothing() = runBlocking {
        setDate(2, Season.FALL)
        val source = source()
        val model = QuestsListModel(source, displayOptions, scope)
        source.write { p, c -> c.start(p, "a-curious-substance") }
        model.complete("a-curious-substance")
        progress.toggleOrder("a-curious-substance")
        assertFalse(progress.isOrderDone("a-curious-substance"))
        model.complete("a-curious-substance")
        assertFalse("a stale Complete re-ticked a cleared tick", progress.isOrderDone("a-curious-substance"))
    }

    @Test
    fun aFastDoubleTapNeverActsOnAStaleRead() = runBlocking {
        // A stray tick on a quest whose letter has not come keeps its box; two taps at once must clear it once only.
        progress.toggleQuest("a-dark-reagent")
        val model = QuestsListModel(source(), displayOptions, scope)
        assertTrue(model.awaitState().rows.single { it.id == "a-dark-reagent" }.isToggleable)
        val taps = listOf(scope.launch { model.toggle("a-dark-reagent") }, scope.launch { model.toggle("a-dark-reagent") })
        taps.forEach { it.join() }
        assertFalse("the second tap re-ticked the cleared tick", progress.isQuestDone("a-dark-reagent"))
    }

    @Test
    fun theBoardListsCarryTheirOwnIdsPlaceholdersAndRows() {
        val source = source()
        val town = SpecialOrdersListModel(SpecialOrderBoard.TOWN, source, displayOptions, scope)
        val qi = SpecialOrdersListModel(SpecialOrderBoard.QI, source, displayOptions, scope)
        assertEquals("Search special orders", town.placeholder)
        assertEquals("Search Qi orders", qi.placeholder)
        assertEquals("Town special orders", town.screenName)
        assertEquals("Qi special orders", qi.screenName)
        assertEquals((1..18).toList(), town.awaitState().rows.map { it.inGameOrder })
        assertEquals(10, qi.awaitState().rows.size)
        assertEquals("Qi special orders", qi.awaitState().progress?.title)
    }

    @Test
    fun savedChoicesLiveOnlyUnderTheThreeListIds() {
        val source = source()
        val list = QuestsListModel(source, displayOptions, scope)
        val town = SpecialOrdersListModel(SpecialOrderBoard.TOWN, source, displayOptions, scope)
        val qi = SpecialOrdersListModel(SpecialOrderBoard.QI, source, displayOptions, scope)
        list.awaitState()
        list.menu.update { it.copy(sort = ListSort.ALPHABETICAL) }
        town.menu.update { it.copy(showCompleted = false) }
        qi.menu.update { it.withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF) }
        assertEquals(setOf("quests", "quests.townOrders", "quests.qiOrders"), optionsPreferences.all.keys)
        assertEquals(ListSort.ALPHABETICAL, displayOptions.options("quests").sort)
        assertFalse(displayOptions.options("quests.townOrders").showCompleted)
        assertEquals(
            TrackerListState.RELEVANT_NOW_OFF,
            displayOptions.options("quests.qiOrders").extras[TrackerListState.RELEVANT_NOW_EXTRA],
        )
        assertEquals(ListSort.ALPHABETICAL, list.awaitState { it.options.sort == ListSort.ALPHABETICAL }.options.sort)
    }

    @Test
    fun theMenuOffersRelevantNowAndTheWayOutClearsTheSearch() {
        val model = QuestsListModel(source(), displayOptions, scope)
        model.awaitState()
        assertTrue(model.menu.sections.any { it.key == TrackerListState.RELEVANT_NOW_SECTION_KEY })
        model.search.value = "zzz no such quest"
        val empty = model.awaitState { it.search == "zzz no such quest" }
        assertEquals(ListEmptyState.NoMatches, empty.emptyState)
        model.resolve(ListEmptyState.NoMatches)
        assertEquals("", model.search.value)
        assertTrue(model.awaitState { it.search == "" }.visibleRows.isNotEmpty())
    }

    // iOS QuestsRelevanceTests.swift:31,35 at list level

    private val summerLetter = QuestRow(
        "summer-letter", "Summer Letter", "story", 1, "Robin", "Robin", null,
        QuestRow.Trigger(Season.SUMMER, 1, 1, null, "Summer Letter trigger."), emptyList(),
        QuestRewards(null, null, null, emptyList(), emptyList(), emptyList()), "Summer Letter summary.",
    )

    /** iOS `testAQuestTriggeredInSummerYear1IsNotRelevantOnSpring5AndIsOnSummer1`, lines 31 and 35. */
    @Test
    fun relevantNowHidesALetterNotYetSentAndShowsItOnceSent() {
        setDate(5, Season.SPRING)
        val model = QuestsListModel(source(quests = listOf(summerLetter)), displayOptions, scope)
        val spring = model.awaitState()
        assertEquals(false, spring.rows.single().relevantNow)
        assertFalse("Relevant now shows it", spring.visibleRows.any { it.id == "summer-letter" })
        setDate(1, Season.SUMMER)
        val summer = model.awaitState { s -> s.rows.single().relevantNow == true }
        assertTrue(summer.visibleRows.any { it.id == "summer-letter" })
    }
}
