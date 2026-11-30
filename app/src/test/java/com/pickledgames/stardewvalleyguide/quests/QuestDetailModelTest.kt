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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** [QuestDetailModel] (ASV-250) over the committed tables and a Room in-memory [FarmStore]. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class QuestDetailModelTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(), db.getTrackerProgressDao(),
        context.getSharedPreferences("quest-detail-test", Context.MODE_PRIVATE), Dispatchers.Unconfined,
    )
    private val farmId = db.getFarmDao().insertFarm(Farm("A", FarmType.Standard))
    private val progress = QuestsProgress(store, farmId)
    private val farm = MutableStateFlow(FarmContext.NEW_FARM_DEFAULT)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private val guideData = GuideDataTestFiles.guideData()
    private val bundledQuests = runBlocking { guideData.questRows() }
    private val bundledOrders = runBlocking { guideData.specialOrderRows() }
    private val graph = runBlocking { guideData.itemGraph() }
    private val source = QuestsSource(bundledQuests, bundledOrders, flowOf(progress), farm, scope, graph)

    @After
    fun close() {
        scope.cancel()
        db.close()
    }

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
}
