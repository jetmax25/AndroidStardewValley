package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
import com.pickledgames.stardewvalleyguide.farm.CoopRoster
import com.pickledgames.stardewvalleyguide.farm.DailyDomains
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.PlayerRecord
import com.pickledgames.stardewvalleyguide.farm.ProgressScope
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewBarTitle
import com.pickledgames.stardewvalleyguide.ui.design.StardewPlayerSwitcherMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewSharedBadgeMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmRoutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-407: the co-op bar items as the shell builds them ([rememberCoopChrome]) and what a player switch does and never
 * does: iOS `CoopChromeTests` (`Packages/AppShell/Tests/AppShellTests/CoopChromeTests.swift` at `034ccf35`), ported by
 * name. Farm "Home" (current); Ben is added by a test when it needs a co-op farm. Routes are asserted with
 * [ShellNavigator.currentRoute]; the store's writes run on [RoomTestDb.io] (no race is tested here).
 *
 * ASV-453: a chip switch runs on the main thread and holds [CoopPlayers.lockFor] until its publish resumes there, so
 * [choose] returns only once the lock is free, and every blocking call from the test thread is [timed]: a wait for a
 * lock the main thread must release fails after [TIMEOUT] instead of hanging the build.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2400dp")
class CoopChromeTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("coop-chrome-test", Context.MODE_PRIVATE)
        .also { it.edit().clear().commit() }
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val coop = CoopPlayers(store, ActivePlayerPreference(preferences), room.scope())
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
        .also { preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, it).commit() }
    private val environment =
        ShellEnvironment(GuideDataTestFiles.guideData(), store, composer, coop = coop, viewedPlayer = coop.viewedPlayer())
    private lateinit var nav: NavHostController

    /**
     * Ends the test only once every co-op write has let go of the process-wide [CoopPlayers.lockFor] lock: a switch
     * stranded mid-way on the main thread would keep it, and the next test writing farm [home]'s roster would hang
     * (ASV-453, as `TodayTodosTest`). Runs inside the Compose rule, so the main thread still runs here.
     */
    @After
    fun clear() {
        compose.waitUntil(TIMEOUT) { !CoopPlayers.lockFor(home).isLocked }
        preferences.edit().clear().commit()
    }

    /** [block] on the test (main) thread, failing after [TIMEOUT] rather than blocking forever on a held lock. */
    private fun <T> timed(block: suspend () -> T): T = runBlocking { withTimeout(TIMEOUT) { block() } }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment, content = content)
            }
        }
        compose.waitForIdle()
    }

    /** [screen]'s bar, as a screen mounts it, tagged so its co-op item can be found. */
    @Composable
    private fun Bar(screen: CoopScreen) {
        Box(Modifier.testTag(barTag(screen))) {
            StardewBarTitle(screen.name, coop = rememberCoopChrome(screen))
        }
    }

    private fun barTag(screen: CoopScreen) = "bar.$screen"

    private fun items(tag: String, screen: CoopScreen? = null): Int {
        val matcher = if (screen == null) hasTestTag(tag) else hasTestTag(tag) and hasAnyAncestor(hasTestTag(barTag(screen)))
        return compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().size
    }

    private fun waitForItems(tag: String, count: Int) = compose.waitUntil(TIMEOUT) { items(tag) == count }

    private fun addBen(): PlayerRecord = timed { coop.addPlayer(home, "Ben") }

    private fun viewedId(): String = timed { coop.viewedPlayerId(home) }

    /** The chip's state (the viewed player's name) is [name]. */
    private fun chipReads(name: String): Boolean = compose.onAllNodes(
        hasTestTag(StardewPlayerSwitcherMetric.TEST_TAG) and
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, name),
    ).fetchSemanticsNodes().isNotEmpty()

    /**
     * Opens the visible chip's menu and chooses [id], returning only once the switch is done: the farm views [viewing]
     * (the progress id [id] resolves to) and the switch has let go of the co-op lock. Neither alone is enough (ASV-453):
     * the viewed player reads [viewing] as soon as the preference is set, while the switch still holds the lock until its
     * publish resumes on the main thread, which a blocking call from here would never let run; and the lock can still be
     * free after the click, before the switch has taken it. [viewing] defaults to [PlayerRecord.progressPlayerId] (the
     * host's is [ProgressScope.HOST], not its roster id), and the menu must offer [id]'s row before it is tapped (ASV-531).
     */
    private fun choose(id: String, viewing: String = PlayerRecord.progressPlayerId(id, home)) {
        compose.waitUntil(TIMEOUT) { items(StardewPlayerSwitcherMetric.TEST_TAG) == 1 }
        compose.onNodeWithTag(StardewPlayerSwitcherMetric.TEST_TAG).performClick()
        compose.waitForIdle()
        assertEquals("the menu offers $id", 1, items(StardewPlayerSwitcherMetric.rowTag(id)))
        compose.onNodeWithTag(StardewPlayerSwitcherMetric.rowTag(id)).performClick()
        compose.waitForIdle()
        compose.waitUntil(TIMEOUT) { !CoopPlayers.lockFor(home).isLocked && viewedId() == viewing }
    }

    // AC4 and the mount table

    /** The Community Center (shared) shows "Shared" only once the farm has a second player, and never the switcher. */
    @Test
    fun testTheSharedBadgeShowsOnlyWithMoreThanOnePlayer() {
        show { Bar(CoopScreen.COMMUNITY_CENTER) }
        assertEquals("a single-player farm's bar is as before", 0, items(StardewSharedBadgeMetric.TEST_TAG))

        val ben = addBen()
        waitForItems(StardewSharedBadgeMetric.TEST_TAG, 1)
        assertEquals(0, items(StardewPlayerSwitcherMetric.TEST_TAG))

        timed { coop.removePlayer(home, ben.id) }
        waitForItems(StardewSharedBadgeMetric.TEST_TAG, 0)
        assertEquals(0, items(StardewPlayerSwitcherMetric.TEST_TAG))
    }

    /** Every co-op screen: nothing on a host-only farm; with two players, the switcher or the badge, as its chrome says. */
    @Test
    fun testEachScreenShowsItsChromeOnlyOnACoopFarm() {
        show { Column { CoopScreen.entries.forEach { Bar(it) } } }
        compose.waitUntil(TIMEOUT) { timed { store.currentFarm().first()?.id } == home }
        compose.waitForIdle()
        assertEquals("host only: no chip", 0, items(StardewPlayerSwitcherMetric.TEST_TAG))
        assertEquals("host only: no badge", 0, items(StardewSharedBadgeMetric.TEST_TAG))

        addBen()
        val switchers = CoopScreen.entries.count { it.chrome == CoopChromeKind.SWITCHER }
        waitForItems(StardewPlayerSwitcherMetric.TEST_TAG, switchers)
        for (screen in CoopScreen.entries) {
            val (shown, other) = if (screen.chrome == CoopChromeKind.SWITCHER) {
                StardewPlayerSwitcherMetric.TEST_TAG to StardewSharedBadgeMetric.TEST_TAG
            } else {
                StardewSharedBadgeMetric.TEST_TAG to StardewPlayerSwitcherMetric.TEST_TAG
            }
            assertEquals("$screen", 1, items(shown, screen))
            assertEquals("$screen", 0, items(other, screen))
        }
    }

    // AC3 (shell half): the switch

    /**
     * Choosing Ben in Today's chip views Ben; the other tabs (Villagers on Abigail's schedule, Farm on the Farms list) are
     * at their roots when next selected, and Today's own stack stays and reads Ben (iOS rebuilds Today and the top
     * screen; Android's re-read through flows, README decision 9).
     */
    @Test
    fun testChoosingAPlayerViewsThemAndRebuildsTheScreens() {
        val ben = addBen()
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(
                        farmName = null,
                        navController = nav,
                        todayRoot = { Column { Bar(CoopScreen.TODAY) } },
                    )
                }
            }
        }
        compose.waitForIdle()
        select(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        push(ShellRoutes.villagerSchedule(ShellTab.Villagers, "Abigail"))
        select(ShellTab.Farm)
        push(FarmRoutes.farms(ShellTab.Farm))
        assertEquals("tab/Farm/farms", route())
        select(ShellTab.Today)
        compose.waitUntil(TIMEOUT) { chipReads(PlayerRecord.UNNAMED_HOST_NAME) }

        choose(ben.id)
        compose.waitUntil(TIMEOUT) { viewedId() == ben.id }
        compose.waitUntil(TIMEOUT) { chipReads("Ben") }
        assertEquals("the stack the switch was made on stays", ShellTab.Today.rootRoute, route())

        select(ShellTab.Villagers)
        assertEquals(ShellTab.Villagers.rootRoute, route())
        select(ShellTab.Farm)
        assertEquals(ShellTab.Farm.rootRoute, route())
    }

    // Binding rules: no check-off, no milestone, no day hook

    /**
     * Adding, renaming, switching (through the chip, twice) and removing write no progress: the farm's only rows after
     * them are the roster's, and the only completion flag is the removed player's tombstone. (The check-off
     * sound and the review milestone hang on `FarmStore.writes`, which a completion write feeds.)
     */
    @Test
    fun testRosterEditsAndSwitchesNeverFireACheckOffOrAMilestone() {
        show { Bar(CoopScreen.FRIENDSHIP) }
        val ben = addBen()
        val ana = timed { coop.addPlayer(home, "Ana") }
        timed { coop.renamePlayer(home, ben.id, "Benny") }
        choose(ben.id)
        compose.waitUntil(TIMEOUT) { viewedId() == ben.id }
        choose(PlayerRecord.hostId(home))
        compose.waitUntil(TIMEOUT) { viewedId() == ProgressScope.HOST }

        // Before the removal too (ASV-531): afterwards a stray completion under Ben's id would hide behind his tombstone.
        val before = db.getTrackerProgressDao().allRows(home)
        assertEquals("only the roster's rows before the removal", setOf(CoopRoster.DOMAIN), before.map { it.domain }.toSet())
        assertEquals("no completion before the removal", emptyList<String>(), before.filter { it.completed }.map { it.entityId })
        assertTrue("Ben and Ana are on the roster", before.map { it.entityId }.containsAll(listOf(ben.id, ana.id)))

        timed { coop.removePlayer(home, ben.id) }

        val rows = db.getTrackerProgressDao().allRows(home)
        assertEquals("only the roster's rows", setOf(CoopRoster.DOMAIN), rows.map { it.domain }.toSet())
        assertEquals("the only completion is Ben's tombstone", listOf(ben.id), rows.filter { it.completed }.map { it.entityId })
        assertTrue("Ana is still on the roster", rows.any { it.entityId == ana.id && !it.completed })
    }

    /** A switch is not a farm change: the farm's date stays, and a daily check-off is not reset (the day hook's work). */
    @Test
    fun testAPlayerSwitchDoesNotRunTheDayHook() {
        DailyDomains.register(DAILY_DOMAIN)
        timed { store.setCompleted(home, DAILY_DOMAIN, "watered", true) }
        val ben = addBen()
        val before = timed { store.currentFarm().first() }
        show { Bar(CoopScreen.SKILLS) }

        choose(ben.id)
        compose.waitUntil(TIMEOUT) { viewedId() == ben.id }
        compose.waitUntil(TIMEOUT) { chipReads("Ben") }

        assertEquals("the farm row (date included) is unchanged", before, timed { store.currentFarm().first() })
        assertTrue("the daily check-off stays", timed { store.slots(home, DAILY_DOMAIN, "watered").completed })
    }

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun select(tab: ShellTab) {
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key)).performClick()
        compose.waitForIdle()
    }

    private fun push(route: String) {
        compose.runOnUiThread { ShellNavigator(nav).push(route) }
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val DAILY_DOMAIN = "asv407.daily"
    }
}
