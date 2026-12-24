package com.pickledgames.stardewvalleyguide.ui.goals

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.CoopTestPlayers
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmRoute
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.farm.Season
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.goals.GoalKind
import com.pickledgames.stardewvalleyguide.goals.GoalPlannerState
import com.pickledgames.stardewvalleyguide.goals.GoalStore
import com.pickledgames.stardewvalleyguide.goals.GoalStrings
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTables
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.farm.FarmDependencies
import com.pickledgames.stardewvalleyguide.ui.farm.FarmHubRoute
import com.pickledgames.stardewvalleyguide.ui.farm.farmDestinations
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
import com.pickledgames.stardewvalleyguide.ui.villagers.NoMail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ASV-612: iOS `GoalPlannerScreenTests.swift` at `034ccf35`, over a real farm, plus the wiring through the planner route.
 * The screen is hosted through `farmDestinations` at the Farm hub's "Goal Planner" route, on a farm on Spring 1, Year 1.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35], qualifiers = "w410dp-h1000dp")
class GoalPlannerScreenTest {

    @get:Rule
    val compose = createComposeRule()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences = context.getSharedPreferences("goal-planner-screen-test", Context.MODE_PRIVATE)
    private val store = FarmStore(room.db.getFarmDao(), room.db.getTrackerProgressDao(), preferences, room.io)
    private val guideData = GuideDataTestFiles.guideData()
    private val farmId = room.db.getFarmDao().insertFarm(Farm("Hazel", FarmType.Standard))
    private val coop = CoopTestPlayers(store, preferences, room.scope())
    private val isPro = MutableStateFlow(true)
    private val opened = ArrayList<String>()
    private var paywalls = 0

    /** Resumed until a test pauses it, so "shown again" can be driven. */
    private val owner = object : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    @Test
    fun theScreenIsTitledGoalPlanner() {
        show()
        waitFor(hasContentDescription("Goal Planner", substring = true))
        assertTrue(exists(hasContentDescription("Hazel", substring = true)))
    }

    @Test
    fun withoutProTheScreenIsLockedAndUnlockProOpensThePaywall() {
        isPro.value = false
        addGoal()
        show()
        waitFor(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true))
        compose.onNodeWithContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true).performClick()
        assertEquals(1, paywalls)
        compose.onNodeWithTag(GoalPlannerTags.PICKER).assertDoesNotExist()
        assertTrue(!exists(hasContentDescription("Parsnip", substring = true)))
    }

    @Test
    fun aNewGoalOffersItsDeadlineAndPlanIt() {
        show()
        waitFor(hasTestTag(GoalPlannerTags.START))
        compose.onNodeWithTag(GoalPlannerTags.PICKER).assertExists()
        compose.onNodeWithTag(GoalPlannerTags.SEASON).assertExists()
        compose.onNodeWithTag(GoalPlannerTags.YEAR).assertExists()
        assertTrue(exists(hasContentDescription(GoalStrings.NOT_PLANNED_YET)))
        compose.onNodeWithTag(GoalPlannerTags.REMOVE).assertDoesNotExist()

        // Plan it stores the drafted deadline; Remove goal takes it away again.
        custom(hasTestTag(GoalPlannerTags.YEAR), "Increase")
        compose.onNodeWithTag(GoalPlannerTags.START).performClick()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        val stored = runBlocking { GoalStore(store, farmId).all().single() }
        assertEquals(Season.WINTER to 2, stored.targetSeason to stored.targetYear)
        compose.onNodeWithTag(GoalPlannerTags.REMOVE).performClick()
        waitFor(hasTestTag(GoalPlannerTags.START))
        assertEquals(0, runBlocking { GoalStore(store, farmId).all().size })
    }

    /** A menu's title says its value, so it has no state for TalkBack to say again. */
    @Test
    fun eachMenuSaysItsValueOnce() {
        show()
        waitFor(hasTestTag(GoalPlannerTags.START))
        for (tag in listOf(GoalPlannerTags.PICKER, GoalPlannerTags.SEASON)) {
            compose.onNode(hasParent(hasTestTag(tag)))
                .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
                .assert(hasContentDescription(": ", substring = true))
        }
    }

    @Test
    fun thePlanComposesEveryPartAndItsControlsAct() {
        // A Spring deadline, so a Summer item is At risk.
        addGoal(season = Season.SPRING)
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        compose.onNodeWithTag(GoalPlannerTags.PICKER).assertExists()
        compose.onNodeWithTag(GoalPlannerTags.SEASON).assertExists()

        for (section in listOf(GoalStrings.AT_RISK, "Spring, Year 1", GoalStrings.NO_KNOWN_SOURCE, GoalStrings.LOCKED)) {
            scrollTo(hasTestTag(GoalPlannerTags.section(section)))
        }
        // A doable row has the box's action; it is one stop of at least 44 dp.
        assertEquals(listOf(StardewComponentStrings.MARK_DONE), actionsOf(PARSNIP))
        // A future row and a row with no source have no box.
        assertEquals(emptyList<String>(), actionsOf(PUFFERFISH))
        assertEquals(emptyList<String>(), actionsOf(VAULT))
        for (id in listOf(PARSNIP, PUFFERFISH, VAULT)) {
            scrollTo(row(id))
            val height = compose.onNode(row(id)).getUnclippedBoundsInRoot().height
            assertTrue("$id is $height tall", height >= 44.dp)
        }

        scrollTo(row(PUFFERFISH))
        compose.onNode(row(PUFFERFISH)).performClick()
        assertEquals(listOf("(O)128"), opened)
        scrollTo(row(PARSNIP))
        compose.onNode(row(PARSNIP)).performClick()
        assertEquals(listOf("(O)128", "(O)24"), opened)
    }

    @Test
    fun plannedParsnipBoxLeavesTheScreen() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        markDone(PARSNIP)
        compose.waitUntil(TIMEOUT) { !exists(row(PARSNIP)) }
        assertTrue("spring-crops-bundle.(O)24" in done(TrackerDomains.CC_STANDARD, ProgressScope.HOST))
    }

    /** The Perfection rows are per player: a farmhand's box is read and written for them, not the host (A20). */
    @Test
    fun aViewedFarmhandsPlanReadsAndWritesTheirRows() {
        coop.farmhandViewed(farmId, "farmhand")
        val sam = runBlocking { coop.player(farmId).forWrite(farmId) }
        val shipping = runBlocking { PerfectionTables(guideData).shippingCollection() }
        val parsnip = shipping.first { it.itemId == "(O)24" }
        val potato = shipping.first { it.itemId == "(O)192" }
        // The host shipped the parsnip and the farmhand the potato.
        runBlocking {
            store.setCompleted(farmId, PerfectionTrackers.SHIPPED, parsnip.id, true)
            store.setCompleted(farmId, PerfectionTrackers.SHIPPED, potato.id, true, sam)
        }
        addGoal(GoalKind.PERFECTION)
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        val id = "produceShipped|${parsnip.id}"
        scrollTo(row(id, GoalKind.PERFECTION))
        // Absent from the whole list, not only off screen: scrolling to it finds nothing.
        assertThrows(AssertionError::class.java) { scrollTo(row("produceShipped|${potato.id}", GoalKind.PERFECTION)) }
        markDone(id, GoalKind.PERFECTION)
        compose.waitUntil(TIMEOUT) { !exists(row(id, GoalKind.PERFECTION)) }
        assertTrue(parsnip.id in done(PerfectionTrackers.SHIPPED, sam))
    }

    @Test
    fun aPurchaseUnlocksTheOpenScreen() {
        isPro.value = false
        addGoal()
        show()
        waitFor(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true))
        isPro.value = true
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        assertTrue(!exists(hasContentDescription(StardewComponentStrings.UNLOCK_PRO, substring = true)))
    }

    @Test
    fun theFirstLoadShowsLoadingAndALaterReloadKeepsThePlan() {
        addGoal()
        val release = CountDownLatch(1)
        val again = CountDownLatch(1)
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            show()
            waitFor(hasTestTag(GoalPlannerTags.LOADING))
            compose.onNodeWithTag(GoalPlannerTags.START).assertDoesNotExist()
            release.countDown()
            waitFor(hasTestTag(GoalPlannerTags.REMOVE))

            // Shown again while Room is busy: the plan stays, with no loading row.
            room.db.queryExecutor.execute { again.await(20, TimeUnit.SECONDS) }
            pauseAndResume()
            compose.waitForIdle()
            compose.onNodeWithTag(GoalPlannerTags.LOADING).assertDoesNotExist()
            compose.onNodeWithTag(GoalPlannerTags.REMOVE).assertExists()
        } finally {
            release.countDown()
            again.countDown()
        }
    }

    @Test
    fun aBoxTickedElsewhereLeavesWhileTheScreenStaysShown() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        scrollTo(row(PARSNIP))
        // ASV-671: as a detail page beside the plan writes it, with no resume.
        runBlocking { store.setCompleted(farmId, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true) }
        compose.waitUntil(TIMEOUT) { !exists(row(PARSNIP)) }
    }

    /** Stopped, the screen follows no write; shown again, it reads what was written meanwhile. */
    @Test
    fun aBoxTickedWhileTheScreenIsStoppedLeavesWhenItIsShownAgain() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        scrollTo(row(PARSNIP))
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.CREATED }
        compose.waitForIdle()
        runBlocking { store.setCompleted(farmId, TrackerDomains.CC_STANDARD, "spring-crops-bundle.(O)24", true) }
        repeat(20) {
            compose.waitForIdle()
            Thread.sleep(10)
        }
        assertTrue("a stopped screen reads nothing", exists(row(PARSNIP)))
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.waitUntil(TIMEOUT) { !exists(row(PARSNIP)) }
    }

    @Test
    fun aPlannedGoalsDeadlineFollowsTheSeasonMenuAndTheYearStepper() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        custom(hasTestTag(GoalPlannerTags.YEAR), "Increase")
        waitForDeadline(Season.WINTER to 2)
        // The card too: a reload landing after the store's write must not be what the season menu reads.
        waitFor(hasTestTag(GoalPlannerTags.YEAR) and hasStateDescription("2"))
        compose.onNodeWithTag(GoalPlannerTags.SEASON).performClick()
        compose.onNodeWithText("Fall").performClick()
        waitForDeadline(Season.FALL to 2)
        scrollTo(hasTestTag(GoalPlannerTags.section("Spring, Year 1")))
    }

    @Test
    fun theGoalMenuShowsTheChosenGoal() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        chooseGoal(GoalKind.PERFECTION)
        // Not planned: Plan it, and no deadline card for a goal that takes none.
        waitFor(hasTestTag(GoalPlannerTags.START))
        compose.onNodeWithTag(GoalPlannerTags.SEASON).assertDoesNotExist()
        compose.onNodeWithTag(GoalPlannerTags.REMOVE).assertDoesNotExist()
        chooseGoal(GoalKind.COMMUNITY_CENTER)
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        compose.onNodeWithTag(GoalPlannerTags.SEASON).assertExists()
    }

    @Test
    fun aGoalWithNoDeadlineSaysSo() {
        addGoal(GoalKind.PERFECTION)
        show()
        waitFor(hasContentDescription(GoalStrings.NO_DEADLINE))
        compose.onNodeWithTag(GoalPlannerTags.SEASON).assertDoesNotExist()
        compose.onNodeWithTag(GoalPlannerTags.YEAR).assertDoesNotExist()
    }

    @Test
    fun aGoalWithNothingLeftSaysSo() {
        // The Joja route has no bundles to fill.
        runBlocking { store.updateContext(farmId) { it.copy(route = FarmRoute.JOJA) } }
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.DONE))
        compose.onNodeWithContentDescription(GoalStrings.EVERYTHING_DONE).assertExists()
    }

    /** A first load that failed: no plan has landed and none is being read. */
    @Test
    fun aFailedFirstLoadDrawsOnlyTheGoalMenu() {
        val state = GoalPlannerState(
            isPro = true,
            isLoading = false,
            hasLoaded = false,
            selectedKind = GoalKind.COMMUNITY_CENTER,
            draftSeason = Season.WINTER,
            draftYear = 1,
            plan = null,
            sections = emptyList(),
        )
        compose.setContent {
            StardewTheme(language = "en") {
                GoalPlannerContent(
                    state = state,
                    isFirstLoad = false,
                    farmName = null,
                    sprite = { _, name -> name },
                    actions = GoalPlannerActions({}, {}, { _, _ -> }, {}, { _, _ -> }, {}, {}, {}),
                )
            }
        }
        compose.onNodeWithTag(GoalPlannerTags.PICKER).assertExists()
        compose.onNodeWithTag(GoalPlannerTags.START).assertDoesNotExist()
        compose.onNodeWithTag(GoalPlannerTags.SEASON).assertDoesNotExist()
        compose.onNodeWithTag(GoalPlannerTags.LOADING).assertDoesNotExist()
        compose.onNodeWithContentDescription(GoalStrings.NOT_PLANNED_YET).assertDoesNotExist()
    }

    /** A farm switch under the open screen: the other farm's plans are a first load again. */
    @Test
    fun aFarmSwitchShowsLoadingNotTheNotPlannedScreen() {
        val other = runBlocking { store.createFarm("Second", FarmType.Standard) }
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        val release = CountDownLatch(1)
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            // The pref alone: `selectFarm` would query the held thread.
            preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, other).commit()
            waitFor(hasTestTag(GoalPlannerTags.LOADING))
            compose.onNodeWithTag(GoalPlannerTags.START).assertDoesNotExist()
        } finally {
            release.countDown()
        }
        waitFor(hasTestTag(GoalPlannerTags.START))
    }

    /** Recomposed from saved state, as after a rotation: the model is the same one, and the openers are set again. */
    @Test
    fun aRestoredScreenKeepsItsPlanAndItsOpeners() {
        addGoal()
        val restore = StateRestorationTester(compose)
        show(restore::setContent)
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        val release = CountDownLatch(1)
        try {
            room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
            restore.emulateSavedInstanceStateRestore()
            // At once, with no wait: a new model would be loading.
            compose.onNodeWithTag(GoalPlannerTags.REMOVE).assertExists()
            compose.onNodeWithTag(GoalPlannerTags.LOADING).assertDoesNotExist()
        } finally {
            release.countDown()
        }
        scrollTo(row(PARSNIP))
        compose.onNode(row(PARSNIP)).performClick()
        assertEquals(listOf("(O)24"), opened)
    }

    // A13: an edit survives the screen leaving at once. With Room's thread held so the write is still under way, the
    // control is used and the screen removed; a plain `launch` is cancelled with the screen and stores nothing.

    @Test
    fun leavingAtOnceCannotCancelPlanIt() {
        show()
        waitFor(hasTestTag(GoalPlannerTags.START))
        val click = compose.onNodeWithTag(GoalPlannerTags.START).fetchSemanticsNode().config[SemanticsActions.OnClick]
        leaveAtOnce { click.action?.invoke() }
        compose.waitUntil(TIMEOUT) { storedGoals().size == 1 }
        settle()
    }

    @Test
    fun leavingAtOnceCannotCancelADeadlineChange() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        val increase = action(hasTestTag(GoalPlannerTags.YEAR), "Increase")
        leaveAtOnce { increase.action() }
        compose.waitUntil(TIMEOUT) { storedGoals().single().targetYear == 2 }
        settle()
    }

    @Test
    fun leavingAtOnceCannotCancelRemoveGoal() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        val click = compose.onNodeWithTag(GoalPlannerTags.REMOVE).fetchSemanticsNode().config[SemanticsActions.OnClick]
        leaveAtOnce { click.action?.invoke() }
        compose.waitUntil(TIMEOUT) { storedGoals().isEmpty() }
        settle()
    }

    @Test
    fun leavingAtOnceCannotCancelACheckOff() {
        addGoal()
        show()
        waitFor(hasTestTag(GoalPlannerTags.REMOVE))
        scrollTo(row(PARSNIP))
        val markDone = action(row(PARSNIP), StardewComponentStrings.MARK_DONE)
        leaveAtOnce { markDone.action() }
        compose.waitUntil(TIMEOUT) {
            "spring-crops-bundle.(O)24" in done(TrackerDomains.CC_STANDARD, ProgressScope.HOST)
        }
        settle()
    }

    private fun leaveAtOnce(use: () -> Unit) {
        compose.waitForIdle()
        val release = CountDownLatch(1)
        room.db.queryExecutor.execute { release.await(20, TimeUnit.SECONDS) }
        try {
            compose.runOnUiThread { use() }
            compose.runOnUiThread { visible.value = false }
            compose.waitForIdle()
            compose.onNodeWithTag(GoalPlannerTags.PICKER).assertDoesNotExist()
        } finally {
            release.countDown()
        }
    }

    /**
     * Lets the edit that outlived the screen finish: its write shows before it has let go of its lock, and it resumes on
     * the composition's dispatcher, which stops with the test (RoomTestDb's lock check).
     */
    private fun settle() = repeat(SETTLE_PASSES) {
        val drained = CountDownLatch(1)
        room.db.queryExecutor.execute { drained.countDown() }
        assertTrue(drained.await(20, TimeUnit.SECONDS))
        compose.waitForIdle()
    }

    private fun storedGoals() = runBlocking { withTimeout(TIMEOUT) { GoalStore(store, farmId).all() } }

    private fun waitForDeadline(expected: Pair<Season, Int>) = compose.waitUntil(TIMEOUT) {
        storedGoals().single().let { it.targetSeason to it.targetYear } == expected
    }

    private fun chooseGoal(kind: GoalKind) {
        compose.onNodeWithTag(GoalPlannerTags.PICKER).performClick()
        compose.onNodeWithText(kind.title).performClick()
    }

    private fun addGoal(kind: GoalKind = GoalKind.COMMUNITY_CENTER, season: Season = Season.WINTER) = runBlocking {
        GoalStore(store, farmId).add(kind.raw, season.takeIf { kind.takesDeadline }, 1.takeIf { kind.takesDeadline })
    }

    private val visible = mutableStateOf(true)

    private fun show(setContent: (@Composable () -> Unit) -> Unit = compose::setContent) {
        val environment = liveShellEnvironment(guideData, store, FeedbackComposer(NoMail), room.scope(), coop.coop)
        val deps = FarmDependencies(
            guideData = guideData,
            farmStore = store,
            push = {},
            openItem = { opened += it },
            listDisplayOptions = ListDisplayOptionsStore(preferences),
            sprite = { SpriteResolver.resolve(context, it) },
            isPro = isPro,
            onShowPaywall = { paywalls++ },
        )
        setContent {
            StardewTheme(language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides environment,
                    LocalLifecycleOwner provides owner,
                ) {
                    if (!visible.value) return@CompositionLocalProvider
                    val nav = rememberNavController()
                    NavHost(nav, startDestination = FarmHubRoute.GoalPlanner.route(ShellTab.Farm)) {
                        farmDestinations(ShellTab.Farm) { deps }
                    }
                }
            }
        }
    }

    private fun pauseAndResume() {
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        compose.waitForIdle()
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.RESUMED }
    }

    private fun row(id: String, kind: GoalKind = GoalKind.COMMUNITY_CENTER) =
        hasTestTag(GoalPlannerTags.row(kind, id))

    private fun exists(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(TIMEOUT) { exists(matcher) }

    private fun scrollTo(matcher: SemanticsMatcher) {
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(matcher)
    }

    private fun actionsOf(id: String): List<String> {
        scrollTo(row(id))
        val config = compose.onNode(row(id)).fetchSemanticsNode().config
        return config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.map { it.label }
    }

    private fun markDone(id: String, kind: GoalKind = GoalKind.COMMUNITY_CENTER) {
        scrollTo(row(id, kind))
        custom(row(id, kind), StardewComponentStrings.MARK_DONE)
    }

    private fun custom(matcher: SemanticsMatcher, label: String) {
        val action = action(matcher, label)
        compose.runOnUiThread { action.action() }
    }

    private fun action(matcher: SemanticsMatcher, label: String) =
        compose.onNode(matcher).fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }

    private fun done(domain: String, playerId: String): Set<String> =
        runBlocking { withTimeout(TIMEOUT) { store.completedIds(farmId, domain, playerId).first() } }

    private companion object {
        const val TIMEOUT = 20_000L
        const val SETTLE_PASSES = 10
        const val PARSNIP = "Spring Crops Bundle|Parsnip"
        const val PUFFERFISH = "Specialty Fish Bundle|Pufferfish"
        const val VAULT = "2,500 Bundle|2,500g"
    }
}
