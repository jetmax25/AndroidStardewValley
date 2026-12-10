package com.pickledgames.stardewvalleyguide.quests

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.notes.TodoLink
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
import java.util.Collections

/** [QuestDetailModel] (ASV-250) over the committed tables and a Room in-memory [FarmStore]. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class QuestDetailModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("quest-detail-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val progress = QuestsProgress(store, farmId)
    private val farm = MutableStateFlow(FarmContext.NEW_FARM_DEFAULT)
    private val scope = room.scope()

    private val guideData = GuideDataTestFiles.guideData()
    private val bundledQuests = runBlocking { guideData.questRows() }
    private val bundledOrders = runBlocking { guideData.specialOrderRows() }
    private val graph = runBlocking { guideData.itemGraph() }
    private val source = QuestsSource(bundledQuests, bundledOrders, flowOf(progress), farm, scope, graph)

    private fun setDate(day: Int, season: Season, year: Int = 1) {
        farm.value = farm.value.copy(day = day, season = season, year = year)
    }

    private fun detail(id: String) = QuestDetailModel.of(id, source, scope)!!

    private fun QuestDetailModel.awaitState(predicate: (QuestDetailState) -> Boolean = { true }): QuestDetailState =
        runBlocking { withTimeout(10_000) { state.first { it.isLoaded && predicate(it) } } }

    @Test
    fun aCuriousSubstanceIsNotPostedOnSummer1AndStartsOnFall2() = runBlocking {
        setDate(1, Season.SUMMER)
        val model = detail("a-curious-substance")
        assertEquals(QuestDetailModel.Kind.ORDER, model.kind)
        assertEquals("A Curious Substance", model.title)
        val summer = model.awaitState()
        assertTrue(summer.facts.contains("Not posted yet on this farm."))
        assertFalse(summer.canStart)
        assertFalse("a box before the board opens", summer.canToggleDone)
        model.start()
        assertNull("Start wrote with the board closed", progress.dueDay("a-curious-substance"))

        setDate(2, Season.FALL)
        val fall = model.awaitState { it.canStart }
        assertFalse(fall.facts.contains("Not posted yet on this farm."))
        assertTrue(fall.showsRequirements)
        model.start()
        assertEquals(63, progress.dueDay("a-curious-substance"))
        val started = model.awaitState { it.activeCard != null }
        assertEquals("Town board · 6 days left", started.activeCard?.status)
        assertFalse("Start still offered", started.canStart)
        assertFalse("requirements shown beside the card", started.showsRequirements)
    }

    @Test
    fun anOrdersFactsReadAsIos() {
        setDate(2, Season.FALL)
        val order = bundledOrders.single { it.id == "a-curious-substance" }
        val facts = detail("a-curious-substance").awaitState().facts
        assertEquals(
            listOf(
                order.summary, "From: Wizard", "Town board", "Time: 7 days", "Offered: ${order.unlock.text}",
            ),
            facts,
        )
    }

    @Test
    fun anOutOfSeasonOrderIsNotPostedThisSeason() {
        setDate(2, Season.FALL)
        val george = detail("gifts-for-george").awaitState()
        assertEquals("Not posted this season.", george.facts.last())
        assertFalse(george.canStart)
    }

    @Test
    fun theThreeAnyModeOrdersSayAnyOneRequirementIsEnough() {
        val any = bundledOrders.filter { it.requirementsMode == RequirementsMode.ANY }.map { it.id }
        assertEquals(setOf("cave-patrol", "robins-resource-rush", "island-ingredients"), any.toSet())
        for (id in any) {
            assertTrue(id, detail(id).awaitState().facts.contains("Any one requirement is enough."))
        }
        val all = bundledOrders.first { it.requirementsMode == RequirementsMode.ALL }.id
        assertFalse(detail(all).awaitState().facts.contains("Any one requirement is enough."))
    }

    @Test
    fun aQuestShowsItsFactsAndBoxButNeverStart() = runBlocking {
        val model = detail("getting-started")
        assertEquals(QuestDetailModel.Kind.QUEST, model.kind)
        val quest = bundledQuests.single { it.id == "getting-started" }
        val state = model.awaitState()
        val expected = listOfNotNull(quest.summary, quest.giverName?.let { "From: $it" }, "Starts: ${quest.trigger.text}")
        assertEquals(expected, state.facts)
        assertTrue(state.canToggleDone)
        assertFalse(state.canStart)
        assertNull(state.activeCard)
        assertTrue(model.rewardLines.isNotEmpty())
        model.start()
        model.complete()
        model.remove()
        assertTrue(progress.dueDays().first().isEmpty())
        assertTrue(progress.doneOrderIds().first().isEmpty())
        model.toggleDone()
        assertTrue(progress.isQuestDone("getting-started"))
        assertTrue(model.awaitState { it.isDone }.isDone)
    }

    @Test
    fun completeAndRemoveOnTheOrderPage() = runBlocking {
        setDate(2, Season.FALL)
        val model = detail("a-curious-substance")
        model.start()
        model.awaitState { it.activeCard != null }
        model.remove()
        val removed = model.awaitState { it.activeCard == null }
        assertFalse(removed.isDone)
        model.start()
        model.complete()
        val done = model.awaitState { it.isDone && it.activeCard == null }
        assertTrue(done.isDone)
        assertNull(progress.dueDay("a-curious-substance"))
        model.toggleDone()
        assertFalse(progress.isOrderDone("a-curious-substance"))
    }

    @Test
    fun requirementAndRewardRowsNameTheirItems() {
        val model = detail("a-curious-substance")
        assertNotNull(model.requirements.single().itemId)
        assertEquals("Ectoplasm", model.requirements.single().name)
        var opened: String? = null
        model.openItem = { opened = it }
        model.open(model.requirements.single())
        assertEquals(model.requirements.single().itemId, opened)
    }

    @Test
    fun anUnknownIdIsNull() {
        assertNull(QuestDetailModel.of("no-such-quest", source, scope))
    }

    // ASV-431: "Add to to-do", ports of iOS `QuestsTodoTests` (`034ccf35`) over a link that records, as iOS's fake.

    /** What the fake link added, as iOS's "<id>|<title>|<due or nil>". */
    private val added: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val open: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private fun link(entity: String) = TodoLink(
        isAdded = { entity in open },
        addDue = { id, title, due ->
            added += "$id|$title|${due ?: "nil"}"
            open += id
        },
    )

    /** The page of [id] with the fake host link (iOS `dependencies.addToTodo`). */
    private fun todoDetail(id: String) =
        QuestDetailModel.of(id, source, scope, flowOf(link(QuestDetailModel.todoEntityId(id))))!!

    /** Monday Fall 8, year 1: the town board is up (unlock Fall 2, year 1), as iOS's set-up. */
    private fun fall8() = setDate(8, Season.FALL)

    /**
     * "A Curious Substance" is a 7-day order: started on Fall 8 it is due Fall 15 (absolute day 70, the countdown's 0);
     * its last day, "Last day", is Fall 14 (69).
     */
    @Test
    fun testAnActiveOrdersTodoIsDueOnItsLastDay() = runBlocking {
        fall8()
        val model = todoDetail(CURIOUS)
        model.awaitState { it.canStart }
        model.start()
        val started = model.awaitState { it.activeCard != null }
        assertEquals(70, started.activeCard?.dueDay)
        assertEquals(69, started.todoDueDay)
        assertEquals(TodoLink.ADD_TITLE, started.addToTodoTitle)

        model.addToTodo()

        assertEquals(listOf("quest:$CURIOUS|A Curious Substance|69"), added.toList())
        assertEquals(TodoLink.ADDED_TITLE, model.awaitState { it.addToTodoTitle == TodoLink.ADDED_TITLE }.addToTodoTitle)
        assertFalse("adding a to-do ticked the order", progress.isOrderDone(CURIOUS))
        // On the last day the countdown reads "Last day": the to-do's day is that day.
        setDate(14, Season.FALL)
        val lastDay = model.awaitState { it.activeCard?.daysLeft == 1 }
        assertEquals(69, lastDay.todoDueDay)
    }

    @Test
    fun testAnOrderTheBoardCouldPostAddsATodoWithNoDate() = runBlocking {
        fall8()
        val model = todoDetail(CURIOUS)
        assertTrue(model.awaitState { it.canStart }.canStart)
        model.addToTodo()
        assertEquals(listOf("quest:$CURIOUS|A Curious Substance|nil"), added.toList())
    }

    @Test
    fun testAStoryQuestAddsATodoWithNoDate() = runBlocking {
        fall8()
        val model = todoDetail(GETTING_STARTED)
        assertEquals(TodoLink.ADD_TITLE, model.awaitState { it.addToTodoTitle != null }.addToTodoTitle)
        model.addToTodo()
        assertEquals(listOf("quest:$GETTING_STARTED|Getting Started|nil"), added.toList())
        assertEquals(TodoLink.ADDED_TITLE, model.awaitState { it.addToTodoTitle == TodoLink.ADDED_TITLE }.addToTodoTitle)
        assertFalse("adding a to-do ticked the quest", progress.isQuestDone(GETTING_STARTED))
    }

    /** Before Fall 2 of year 1 the town board posts nothing. */
    @Test
    fun testAnOrderNotPostedYetHasNoButton() = runBlocking {
        setDate(1, Season.SPRING)
        val model = todoDetail(CURIOUS)
        assertNull(model.awaitState().addToTodoTitle)
        model.addToTodo()
        assertEquals(emptyList<String>(), added.toList())
    }

    @Test
    fun testAnExpiredOrderHasNoButton() = runBlocking {
        fall8()
        val model = todoDetail(CURIOUS)
        model.awaitState { it.canStart }
        model.start()
        model.awaitState { it.activeCard != null && it.addToTodoTitle != null }
        setDate(15, Season.FALL)
        val expired = model.awaitState { it.activeCard?.daysLeft == 0 }
        assertNull(expired.addToTodoTitle)
        model.addToTodo()
        assertEquals(emptyList<String>(), added.toList())
    }

    @Test
    fun testADoneQuestOrOrderHasNoButton() = runBlocking {
        fall8()
        val quest = todoDetail(GETTING_STARTED)
        quest.awaitState { it.addToTodoTitle != null }
        quest.toggleDone()
        assertNull(quest.awaitState { it.isDone }.addToTodoTitle)
        val order = todoDetail(CURIOUS)
        order.awaitState { it.canToggleDone && it.addToTodoTitle != null }
        order.toggleDone()
        assertNull(order.awaitState { it.isDone }.addToTodoTitle)
        quest.addToTodo()
        order.addToTodo()
        assertEquals(emptyList<String>(), added.toList())
    }

    /** "A Dark Reagent"'s letter comes on Winter 12: on Spring 1 of year 1 it has not come, so no box and no button. */
    @Test
    fun testAQuestWhoseLetterHasNotComeHasNoButton() {
        setDate(1, Season.SPRING)
        val state = todoDetail("a-dark-reagent").awaitState()
        assertFalse(state.canToggleDone)
        assertNull(state.addToTodoTitle)
    }

    @Test
    fun testNoHostLinkHasNoButton() {
        fall8()
        assertNull(detail(GETTING_STARTED).awaitState().addToTodoTitle)
    }

    // ASV-538: the add's fresh read (the farm's progress and date) that fails or is cancelled.

    /** How [failingDetail]'s context read behaves: [READ] passes through, [FAIL] throws, [GATE] suspends. */
    private enum class ContextRead { READ, FAIL, GATE }

    private val contextRead = MutableStateFlow(ContextRead.READ)

    /** Completed when a [ContextRead.GATE]d read is suspended. */
    private val gated = CompletableDeferred<Unit>()

    /** How many times the fake link was read: the page's "Added" re-reads. */
    private val linkReads = MutableStateFlow(0)

    /**
     * The page of [id] over a source whose context flow behaves per [contextRead] on each new collection: the page's
     * drawn state collects it once at the start (as [ContextRead.READ]), the add's fresh read ([QuestsSource.read])
     * collects it again.
     */
    private fun failingDetail(id: String): QuestDetailModel {
        val context = flow {
            when (contextRead.value) {
                ContextRead.READ -> emitAll(farm)
                ContextRead.FAIL -> throw IllegalStateException("the fresh read failed")
                ContextRead.GATE -> {
                    gated.complete(Unit)
                    awaitCancellation()
                }
            }
        }
        val failing = QuestsSource(bundledQuests, bundledOrders, flowOf(progress), context, scope, graph)
        val entity = QuestDetailModel.todoEntityId(id)
        val counted = TodoLink(
            isAdded = {
                linkReads.value += 1
                entity in open
            },
            addDue = { addedId, title, due ->
                added += "$addedId|$title|${due ?: "nil"}"
                open += addedId
            },
        )
        return QuestDetailModel.of(id, failing, scope, flowOf(counted))!!
    }

    @Test
    fun addToTodo_aFreshReadThatThrows_changesNothingAndDoesNotThrow() = runBlocking {
        fall8()
        val model = failingDetail(GETTING_STARTED)
        assertEquals(TodoLink.ADD_TITLE, model.awaitState { it.addToTodoTitle == TodoLink.ADD_TITLE }.addToTodoTitle)
        val before = linkReads.value
        contextRead.value = ContextRead.FAIL

        model.addToTodo() // returns normally: the old order threw here

        assertEquals("a failed read added a to-do", emptyList<String>(), added.toList())
        val reads = withTimeout(10_000) { linkReads.first { it >= before + 1 } }
        assertEquals("the to-do title is re-read once", before + 1, reads)
        assertEquals(TodoLink.ADD_TITLE, model.state.value.addToTodoTitle)
    }

    @Test
    fun addToTodo_cancelledDuringTheFreshRead_rethrows() = runBlocking {
        fall8()
        val model = failingDetail(GETTING_STARTED)
        model.awaitState { it.addToTodoTitle == TodoLink.ADD_TITLE }
        contextRead.value = ContextRead.GATE
        var outcome = "running"
        val add = launch {
            try {
                model.addToTodo()
                outcome = "returned"
            } catch (e: CancellationException) {
                outcome = "cancelled"
                throw e
            }
        }
        withTimeout(10_000) { gated.await() }
        assertTrue("the fresh read is suspended", gated.isCompleted)
        add.cancel()
        add.join()
        assertEquals("the cancellation was swallowed", "cancelled", outcome)
        assertEquals(emptyList<String>(), added.toList())
    }

    private companion object {
        const val CURIOUS = "a-curious-substance"
        const val GETTING_STARTED = "getting-started"
    }
}
