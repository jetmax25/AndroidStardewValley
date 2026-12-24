package com.pickledgames.stardewvalleyguide.goals

import com.pickledgames.stardewvalleyguide.farm.FarmDate
import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmContext
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.StoredFarm
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
import kotlin.coroutines.CoroutineContext

/** ASV-611: iOS `GoalPlannerViewModelTests.swift` at `034ccf35`, over a fake data source and the real goal store. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class GoalPlannerModelTest {

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("goal-model-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard))
    private val goals = GoalStore(store, farmId)

    private val farm = MutableStateFlow<StoredFarm?>(stored(Season.SPRING))
    private val player = MutableStateFlow("")
    private val isPro = MutableStateFlow(true)

    private val requirements = HashMap<GoalKind, List<GoalRequirement>>()
    private val milestones = HashMap<GoalKind, List<GoalMilestone>>()
    private val calls = ArrayList<String>()
    // Both are read on the planner's threads and written on the test's (and the reverse).
    @Volatile
    private var loads = 0

    @Volatile
    private var hold: CompletableDeferred<Unit>? = null
    @Volatile
    private var broken = false

    @Volatile
    private var milestoneReads = 0
    private val built = ArrayList<Boolean>()

    // Wiki "Parsnip": Spring. Wiki "Pufferfish": Summer.
    private val parsnip = item("Spring Crops Bundle|Parsnip", "Parsnip", "(O)24", "Spring Crops Bundle", setOf(Season.SPRING))
    private val pufferfish =
        item("Specialty Fish Bundle|Pufferfish", "Pufferfish", "(O)128", "Specialty Fish Bundle", setOf(Season.SUMMER))
    private val vault = item("2,500 Bundle|2,500g", "2,500g", null, "2,500 Bundle", emptySet())
    private val walnut = item(
        "w1", "Dig at the site", null, "Golden Walnuts", Season.entries.toSet(), locked = "Needs: Dig Site",
    )

    init {
        requirements[GoalKind.COMMUNITY_CENTER] = listOf(parsnip, pufferfish, vault)
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun item(
        id: String, title: String, itemId: String?, group: String, seasons: Set<Season>, locked: String? = null,
    ) = GoalRequirement(id, title, itemId, group, seasons, isComplete = false, lockedReason = locked)

    private fun stored(season: Season, year: Int = 1) =
        StoredFarm(farmId, "Hazel", FarmContext.NEW_FARM_DEFAULT.copy(season = season, year = year))

    private val source = object : GoalDataSource {
        override suspend fun requirements(kind: GoalKind): List<GoalRequirement> {
            // The gate is read before the count: a test that sees the count may then clear [hold].
            val gate = hold
            loads++
            gate?.await()
            check(!broken) { "no tables" }
            return this@GoalPlannerModelTest.requirements[kind].orEmpty()
        }

        override suspend fun milestones(kind: GoalKind): List<GoalMilestone> {
            milestoneReads++
            return this@GoalPlannerModelTest.milestones[kind].orEmpty()
        }
    }

    /** Counts the loads handed to it, so a test sees one start the moment the model asks. */
    private val planner = object : CoroutineDispatcher() {
        var started = 0

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            started++
            Dispatchers.Default.dispatch(context, block)
        }
    }

    private fun model() = GoalPlannerModel(
        GoalPlannerDependencies(
            farm = farm,
            player = player,
            isPro = isPro,
            onShowPaywall = { calls += "paywall" },
            openItem = { calls += "open:$it" },
            data = { source },
            goals = { GoalStore(store, it) },
            checkOff = { _, kind, id ->
                calls += "checkOff:${kind.raw}:$id"
                requirements[kind] = requirements[kind].orEmpty().map { if (it.id == id) it.copy(isComplete = true) else it }
            },
            planDispatcher = planner,
            probe = { synchronized(built) { built += it } },
        ),
        room.scope(Dispatchers.Main),
    )

    /** Runs the main looper until the state passes [check]. */
    private fun GoalPlannerModel.await(check: (GoalPlannerState) -> Boolean): GoalPlannerState {
        val deadline = System.nanoTime() + 20_000_000_000
        while (true) {
            shadowOf(Looper.getMainLooper()).idle()
            val now = state.value
            if (check(now)) return now
            check(System.nanoTime() < deadline) { "timed out in $now" }
            Thread.sleep(2)
        }
    }

    private fun GoalPlannerModel.loaded() = await { !it.isLoading && it.isPro }

    private fun GoalPlannerModel.run(block: suspend GoalPlannerModel.() -> Unit) {
        val job = room.scope(Dispatchers.Main).launch { block() }
        val deadline = System.nanoTime() + 20_000_000_000
        while (!job.isCompleted) {
            shadowOf(Looper.getMainLooper()).idle()
            check(System.nanoTime() < deadline) { "the edit did not finish" }
            Thread.sleep(2)
        }
    }

    private fun GoalPlannerState.rows() = sections.flatMap { it.rows }

    private fun plan(kind: GoalKind) = runBlocking { goals.add(kind.raw, kind.defaultDeadline?.season, kind.defaultDeadline?.year) }

    @Test
    fun atRiskComesBeforeTheSeasonsWhenItHasRows() {
        val clay = item("Construction Bundle|Clay", "Clay", "(O)330", "Construction Bundle", Season.entries.toSet())
        requirements[GoalKind.COMMUNITY_CENTER] = listOf(parsnip, pufferfish, vault, clay)
        farm.value = stored(Season.FALL)
        plan(GoalKind.COMMUNITY_CENTER)
        val state = model().await { it.sections.isNotEmpty() }
        val atRisk = state.sections.first()
        assertEquals("At risk", atRisk.title)
        assertEquals(listOf("Parsnip", "Pufferfish"), atRisk.rows.map { it.title })
        assertEquals("Only in Spring; deadline is Winter 28, Year 1.", atRisk.rows.first().subtitle)
        assertFalse(atRisk.rows.any { it.isCheckable })
        assertEquals("Fall, Year 1", state.sections[1].title)
    }

    @Test
    fun atRiskIsAbsentWhenEmpty() {
        plan(GoalKind.COMMUNITY_CENTER)
        val state = model().await { it.sections.isNotEmpty() }
        assertEquals(listOf("Spring, Year 1", "Summer, Year 1", "No known source"), state.sections.map { it.key })
    }

    @Test
    fun onlyTheCurrentSeasonsRowsHaveABoxAndTheOthersSayWhy() {
        requirements[GoalKind.WALNUT_ROOM] = listOf(walnut)
        plan(GoalKind.COMMUNITY_CENTER)
        val model = model()
        val rows = model.await { it.sections.isNotEmpty() }.rows().associateBy { it.id }
        assertTrue(rows.getValue(parsnip.id).isCheckable)
        assertEquals("Spring Crops Bundle", rows.getValue(parsnip.id).subtitle)
        assertFalse(rows.getValue(pufferfish.id).isCheckable)
        assertEquals("Specialty Fish Bundle · not in season yet", rows.getValue(pufferfish.id).subtitle)
        assertFalse(rows.getValue(vault.id).isCheckable)
        assertEquals("2,500 Bundle · no known source in the guide", rows.getValue(vault.id).subtitle)

        model.selectKind(GoalKind.WALNUT_ROOM)
        model.run { startGoal() }
        val state = model.await { s -> s.sections.map { it.title } == listOf("Locked") }
        val locked = state.rows().single()
        assertFalse(locked.isCheckable)
        assertEquals("Golden Walnuts · Needs: Dig Site", locked.subtitle)
        model.run { checkOff(locked) }
        assertTrue(calls.none { it.startsWith("checkOff") })
    }

    /** ASV-693 18.1.7: Today draws no milestones, so its loop reads none; the Goal Planner screen's load does. */
    @Test
    fun todaysPlansReadNoMilestonesAndTheScreensDo() {
        plan(GoalKind.COMMUNITY_CENTER)
        val today = runBlocking { todayGoalPlans(goals, source, FarmDate(absoluteDay = 0)) }
        assertEquals(1, today.size)
        assertEquals(0, milestoneReads)

        model().await { it.sections.isNotEmpty() }
        assertTrue(milestoneReads > 0)
    }

    @Test
    fun milestonesAreRowsWithoutABox() {
        milestones[GoalKind.PERFECTION] = listOf(GoalMilestone("obelisks", "Obelisks", 1, 4))
        plan(GoalKind.PERFECTION)
        val state = model().await { it.sections.isNotEmpty() }
        assertEquals("the first load shows the farm's goal", GoalKind.PERFECTION, state.selectedKind)
        assertEquals(listOf("Milestones"), state.sections.map { it.title })
        assertEquals(listOf(GoalPlanRow("obelisks", "Obelisks", "1 of 4", null, false)), state.rows())
    }

    @Test
    fun theBoxIsTheHostsCheckOffAndTheRowLeavesThePlan() {
        plan(GoalKind.COMMUNITY_CENTER)
        val model = model()
        val row = model.await { it.sections.isNotEmpty() }.rows().first()
        model.run { checkOff(row) }
        val state = model.await { s -> !s.isLoading && s.rows().none { it.id == parsnip.id } }
        assertEquals(listOf("checkOff:communityCenter:Spring Crops Bundle|Parsnip"), calls)

        model.open(state.rows().single { it.id == pufferfish.id })
        model.open(state.rows().single { it.id == vault.id })
        assertEquals("a row with no item opens nothing", listOf("open:(O)128"), calls.drop(1))
    }

    @Test
    fun pickChangeAndRemoveAreEditsAndNeverCheckOff() {
        val model = model()
        var state = model.loaded()
        assertNull(state.plan)
        assertEquals(emptyList<GoalPlanSection>(), state.sections)
        assertTrue(state.takesDeadline)
        assertEquals(Season.WINTER, state.draftSeason)
        assertEquals(1, state.draftYear)

        model.run { startGoal() }
        state = model.await { it.plan != null }
        assertEquals(GoalDeadline(Season.WINTER, 1), state.plan!!.goal.deadline)
        assertEquals("By Winter 28, Year 1", state.deadlineText)

        model.run { setDeadline(Season.FALL, 200) }
        state = model.await { it.plan?.goal?.deadline == GoalDeadline(Season.FALL, 99) }

        model.selectKind(GoalKind.PERFECTION)
        assertFalse(model.await { it.selectedKind == GoalKind.PERFECTION }.takesDeadline)
        model.run { startGoal() }
        state = model.await { it.plan != null }
        assertNull(state.plan!!.goal.deadline)
        assertEquals("No deadline: planned over the next four seasons.", state.deadlineText)
        model.run { removeGoal() }
        model.await { !it.isLoading && it.plan == null }

        assertEquals(listOf("communityCenter"), runBlocking { goals.all() }.map { it.kind })
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun theScreenShowsLoadingUntilThePlansLand() {
        plan(GoalKind.COMMUNITY_CENTER)
        val gate = CompletableDeferred<Unit>()
        hold = gate
        val model = model()
        val loading = model.await { loads == 1 }
        assertTrue(loading.isLoading)
        assertNull(loading.plan)
        assertEquals(emptyList<GoalPlanSection>(), loading.sections)
        gate.complete(Unit)
        assertTrue(model.await { !it.isLoading }.plan != null)
    }

    @Test
    fun lockedLoadsNothingAndAPurchaseUnlocksWithoutANewModel() {
        isPro.value = false
        plan(GoalKind.COMMUNITY_CENTER)
        val model = model()
        model.reload()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(model.state.value.isPro)
        assertFalse(model.state.value.isLoading)
        assertEquals("a locked screen started a load", 0, planner.started)
        assertEquals("a locked screen read the plans", 0, loads)

        isPro.value = true
        assertTrue(model.await { it.plan != null }.isPro)
        model.showPaywall()
        assertEquals(listOf("paywall"), calls)
    }

    @Test
    fun anOwnerNeverSeesTheLockBeforeTheFirstLoad() {
        val state = model().state.value
        assertTrue(state.isPro)
        assertTrue(state.isLoading)
    }

    @Test
    fun plansAreBuiltOffTheMainThread() {
        plan(GoalKind.COMMUNITY_CENTER)
        model().await { it.plan != null }
        assertEquals(listOf(false), synchronized(built) { built.toList() })
    }

    @Test
    fun aDraftYearAlreadyPastBecomesTodaysYearAndAFarmSwitchStartsOver() {
        farm.value = stored(Season.SPRING, year = 3)
        val model = model()
        assertEquals(3, model.await { !it.isLoading }.draftYear)

        model.selectKind(GoalKind.PERFECTION)
        val other = room.db.getFarmDao().insertFarm(Farm("B", FarmType.Standard))
        farm.value = StoredFarm(other, "B", FarmContext.NEW_FARM_DEFAULT)
        val state = model.await { !it.isLoading && it.draftYear == 1 }
        assertEquals(GoalKind.COMMUNITY_CENTER, state.selectedKind)
    }

    @Test
    fun anUnknownStoredKindIsSkipped() {
        runBlocking {
            store.setText(farmId, GoalStore.DOMAIN, "x", """{"created":"2027-01-15T08:00:00Z","kind":"later"}""")
            store.setText(farmId, GoalStore.DOMAIN, "index", """["x"]""")
        }
        val state = model().await { !it.isLoading }
        assertNull(state.plan)
        assertEquals(0, loads)
    }

    @Test
    fun aFailedFirstLoadStopsLoading() {
        plan(GoalKind.COMMUNITY_CENTER)
        broken = true
        val model = model()
        val failed = model.await { loads == 1 && !it.isLoading }
        assertFalse(failed.hasLoaded)
        assertNull(failed.plan)

        // The next load starts over and lands.
        broken = false
        model.reload()
        assertTrue(model.await { it.plan != null }.hasLoaded)
    }

    @Test
    fun hasLoadedTurnsTrueWithTheFirstPlansAndStaysThroughAReload() {
        plan(GoalKind.COMMUNITY_CENTER)
        val gate = CompletableDeferred<Unit>()
        hold = gate
        val model = model()
        assertFalse(model.await { loads == 1 }.hasLoaded)
        gate.complete(Unit)
        assertTrue(model.await { !it.isLoading }.hasLoaded)

        val again = CompletableDeferred<Unit>()
        hold = again
        model.reload()
        val reloading = model.await { loads == 2 }
        assertTrue(reloading.isLoading)
        assertTrue(reloading.hasLoaded)
        again.complete(Unit)
        model.await { !it.isLoading }
    }

    @Test
    fun aChangeOfPlayerLoadsThePlansAgain() {
        plan(GoalKind.COMMUNITY_CENTER)
        val model = model()
        model.await { it.plan != null }
        requirements[GoalKind.COMMUNITY_CENTER] = listOf(pufferfish)

        player.value = "farmhand"

        val state = model.await { s -> s.rows().map { it.id } == listOf(pufferfish.id) }
        assertEquals(2, loads)
        assertFalse(state.isLoading)
    }

    /** The first load never answers: the second must cancel it, not queue behind it. */
    @Test
    fun aSupersededLoadIsDropped() {
        plan(GoalKind.COMMUNITY_CENTER)
        hold = CompletableDeferred()
        val model = model()
        model.await { loads == 1 }
        hold = null
        requirements[GoalKind.COMMUNITY_CENTER] = listOf(pufferfish)

        player.value = "farmhand"

        val state = model.await { s -> !s.isLoading && s.plan != null }
        assertEquals(listOf(pufferfish.id), state.rows().map { it.id })
    }
}
