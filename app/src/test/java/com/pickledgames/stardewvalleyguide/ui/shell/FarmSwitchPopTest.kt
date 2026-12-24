package com.pickledgames.stardewvalleyguide.ui.shell

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.ActivePlayerPreference
import com.pickledgames.stardewvalleyguide.farm.CoopPlayers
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
import com.pickledgames.stardewvalleyguide.ui.pro.FakeProPurchases
import com.pickledgames.stardewvalleyguide.ui.pro.LocalProServices
import com.pickledgames.stardewvalleyguide.ui.pro.ProServices
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmRoutes
import com.pickledgames.stardewvalleyguide.ui.farm.FarmsStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

/**
 * ASV-402 (BACKLOG 11.1.2, iOS `farmDidSwitch` → `popOtherTabsToRoot`, `AppShellCoordinator.swift:2039-2046`): a farm
 * switch sends every tab but the one it was made on back to its root, and a day change or a rename sends none. Farms
 * "Home" (current) and "Beach"; the shell starts on Today, so Today (the start tab, whose root stays at the bottom of the
 * back stack) is covered as well as a saved tab (Villagers). Routes are asserted with [ShellNavigator.currentRoute].
 *
 * On the shell before ASV-402 [aSwitchOnTheFarmTab_sendsTheOtherTabsToTheirRoots] fails: Villagers comes back on
 * Abigail's schedule (`tab/Villagers/villager/Abigail/schedule`).
 *
 * ASV-547 (BACKLOG 13.1.7, DECISIONS A20): the watch keys on the farm's own viewed player
 * (`CoopPlayers.viewedPlayer(farmId)`), never the shell's [ShellEnvironment.viewedPlayer] flow; what it reads is seen
 * through [ShellProgressKeys].
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1400dp")
class FarmSwitchPopTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val preferences = context.getSharedPreferences("farm-switch-pop-test", Context.MODE_PRIVATE)
    private val store = FarmStore(db.getFarmDao(), db.getTrackerProgressDao(), preferences, room.io)
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(GuideDataTestFiles.guideData(), store, composer)
    private lateinit var nav: NavHostController

    private val home = db.getFarmDao().insertFarm(Farm("Home", FarmType.Standard))
    private val beach = db.getFarmDao().insertFarm(Farm("Beach", FarmType.Beach))

    /** Every pair the shell's switch watch read, in order (ASV-547). */
    private val keys: MutableList<ShellProgressKey> = Collections.synchronizedList(mutableListOf())

    @After
    fun clear() {
        ShellProgressKeys.onRead = null
        preferences.edit().clear().commit()
    }

    private fun showShell(shellEnvironment: ShellEnvironment = environment) {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(
                    LocalShellEnvironment provides shellEnvironment,
                    LocalProServices provides ProServices(FakeProPurchases(), MutableStateFlow(false)),
                ) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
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

    private fun currentId(): Long? = runBlocking { store.currentFarm().first()?.id }

    /** Today on Abigail's page, and Villagers on Abigail's schedule; then the Farms list on the Farm tab. */
    private fun openScreensOnThreeTabs() {
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))
        assertEquals("tab/Today/villager/Abigail", route())
        select(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        push(ShellRoutes.villagerSchedule(ShellTab.Villagers, "Abigail"))
        assertEquals("tab/Villagers/villager/Abigail/schedule", route())
        select(ShellTab.Farm)
        push(FarmRoutes.farms(ShellTab.Farm))
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("Beach Farm, Beach Farm")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("tab/Farm/farms", route())
    }

    @Test
    fun aSwitchOnTheFarmTab_sendsTheOtherTabsToTheirRoots() {
        showShell()
        openScreensOnThreeTabs()

        compose.onNodeWithContentDescription("Beach Farm, Beach Farm").performClick()
        compose.onNodeWithText(FarmsStrings.SWITCH_TO_THIS_FARM).performClick()
        compose.waitUntil(TIMEOUT) { currentId() == beach }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("Beach Farm, Beach Farm · Current")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("the Farm tab's stack is unchanged", "tab/Farm/farms", route())

        select(ShellTab.Villagers)
        assertEquals(ShellTab.Villagers.rootRoute, route())
        select(ShellTab.Today)
        assertEquals(ShellTab.Today.rootRoute, route())
        select(ShellTab.Farm)
        assertEquals("the tab the switch was made on keeps its screen", "tab/Farm/farms", route())
    }

    /** ASV-602: `openPro()` reaches Explore without the strip, so the shell drops Explore's mark itself. */
    @Test
    fun openProOntoATabASwitchMarked_staysThroughTheNextReturnByTheStrip() {
        ShellProgressKeys.onRead = { keys += it }
        showShell()
        select(ShellTab.Explore)
        push(ShellRoutes.comingSoon(ShellTab.Explore, "Old farm's screen"))
        select(ShellTab.Farm)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, beach).commit()
        idleUntil { keys.lastOrNull()?.farmId == beach }

        compose.runOnUiThread { ShellNavigator(nav).openPro() }
        compose.waitForIdle()
        assertEquals("tab/Explore/pro", route())
        select(ShellTab.Farm)
        select(ShellTab.Explore)
        assertEquals("tab/Explore/pro", route())
    }

    /** Today holds Abigail's page, saved on leaving the tab; the farm switches on the Farm tab; Back reaches Today. */
    private fun backToAMarkedTodayRoot() {
        ShellProgressKeys.onRead = { keys += it }
        showShell()
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))
        select(ShellTab.Farm)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, beach).commit()
        idleUntil { keys.lastOrNull()?.farmId == beach }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    /** ASV-625: the page opened since the switch is the one that stays; the old farm's is gone for good. */
    @Test
    fun aPageOpenedOnABackReachedTodayRoot_staysAndTheOldFarmsPageIsGone() {
        backToAMarkedTodayRoot()
        push(ShellRoutes.villager(ShellTab.Today, "Leah"))
        select(ShellTab.Explore)
        select(ShellTab.Today)
        assertEquals("tab/Today/villager/Leah", route())
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    /** ASV-625: the same with no switch at all, the earlier page does not take the newer one's place. */
    @Test
    fun aPageOpenedOnABackReachedTodayRoot_isTheOneThatComesBack() {
        showShell()
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))
        select(ShellTab.Farm)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        push(ShellRoutes.villager(ShellTab.Today, "Leah"))
        select(ShellTab.Explore)
        select(ShellTab.Today)
        assertEquals("tab/Today/villager/Leah", route())
    }

    /** ASV-625: a switch made on a Today root reached by Back drops the page held from before it. */
    @Test
    fun aSwitchOnABackReachedTodayRoot_doesNotBringTheOldFarmsPageBack() {
        ShellProgressKeys.onRead = { keys += it }
        showShell()
        push(ShellRoutes.villager(ShellTab.Today, "Abigail"))
        select(ShellTab.Farm)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, beach).commit()
        idleUntil { keys.lastOrNull()?.farmId == beach }
        select(ShellTab.Farm)
        select(ShellTab.Today)
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    @Test
    fun reselectingABackReachedTodayRoot_doesNotBringTheOldFarmsPageBack() {
        backToAMarkedTodayRoot()
        select(ShellTab.Today)
        select(ShellTab.Farm)
        select(ShellTab.Today)
        assertEquals(ShellTab.Today.rootRoute, route())
    }

    /** ASV-602: a root reached without the strip keeps its mark, as the tab's old screens are still held. */
    @Test
    fun aMarkedTabsRootReachedWithoutTheStrip_keepsItsMark() {
        ShellProgressKeys.onRead = { keys += it }
        showShell()
        select(ShellTab.Explore)
        push(ShellRoutes.comingSoon(ShellTab.Explore, "Old farm's screen"))
        select(ShellTab.Farm)
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, beach).commit()
        idleUntil { keys.lastOrNull()?.farmId == beach }

        // As a deep link that selects the tab without restoring its screens.
        compose.runOnUiThread {
            nav.navigate(ShellTab.Explore.route) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
            }
        }
        compose.waitForIdle()
        assertEquals(ShellTab.Explore.rootRoute, route())
        select(ShellTab.Farm)
        select(ShellTab.Explore)
        assertEquals(ShellTab.Explore.rootRoute, route())
    }

    @Test
    fun aDayChangeOrARename_popsNothing() {
        showShell()
        openScreensOnThreeTabs()

        runBlocking {
            store.advanceDay(home)
            store.updateFarm(home, "Homestead", FarmType.Standard)
        }
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasContentDescription("Homestead Farm, Standard Farm · Current"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(home, currentId())

        select(ShellTab.Villagers)
        assertEquals("tab/Villagers/villager/Abigail/schedule", route())
        select(ShellTab.Today)
        assertEquals("tab/Today/villager/Abigail", route())
        select(ShellTab.Farm)
        assertEquals("tab/Farm/farms", route())
    }

    /**
     * Idles the main looper until [condition] holds (at most [TIMEOUT]): a farm switch made off the UI reaches the watch
     * through the store's preference listener on the main looper, which `waitUntil` alone did not drain here.
     */
    private fun idleUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            compose.waitForIdle()
            if (condition()) return
            check(System.currentTimeMillis() < end) { "Condition still not satisfied after $TIMEOUT ms; read ${keys.toList()}" }
            Thread.sleep(POLL)
        }
    }

    /** A co-op service on this test's farms, with Sam added to Home and viewed there; returns Sam's progress id. */
    private fun samViewedOnHome(coop: CoopPlayers): String = runBlocking {
        withTimeout(TIMEOUT) {
            val sam = coop.addPlayer(home, "Sam")
            coop.setViewedPlayer(home, sam.id)
            PlayerRecord.progressPlayerId(sam.id, home)
        }
    }

    /**
     * The scope a test's [CoopPlayers] keeps its shell-wide `viewedPlayer()` hot in, on a held dispatcher: that flow
     * moves only when the test advances it ([advanceHeldUntil]). `viewedPlayer(farmId)`, which the watch reads, never
     * uses it.
     */
    private val held = StandardTestDispatcher()
    private val heldScope = CoroutineScope(SupervisorJob() + held)

    @After
    fun cancelHeld() {
        heldScope.cancel()
    }

    /** Runs the held dispatcher (and idles the UI) until [condition] holds, at most [TIMEOUT]. */
    private fun advanceHeldUntil(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + TIMEOUT
        while (true) {
            held.scheduler.advanceUntilIdle()
            compose.waitForIdle()
            if (condition()) return
            check(System.currentTimeMillis() < end) { "Held flow still not there after $TIMEOUT ms; read ${keys.toList()}" }
            Thread.sleep(POLL)
        }
    }

    /**
     * ASV-547 (BACKLOG 13.1.7): with Sam viewed on Home and the host on Beach, a switch from Home to Beach reads one
     * new pair, Beach's with its host, and nothing after it. The shell's own flow is the real `coop.viewedPlayer()`
     * (as `ShellActivity` passes it) on a held dispatcher: it holds Sam when the farm switches and moves to the host only
     * when the test advances it, so a watch over `combine(currentFarmId, shell flow)` reads `(Beach, Sam)` first,
     * every run (recorded in the ticket's close-out).
     */
    @Test
    fun aFarmSwitch_readsOnePairPerSwitch() {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), heldScope)
        val sam = samViewedOnHome(coop)
        val shellFlow = coop.viewedPlayer()
        advanceHeldUntil { shellFlow.value == sam }
        ShellProgressKeys.onRead = { keys += it }
        showShell(ShellEnvironment(GuideDataTestFiles.guideData(), store, composer, coop = coop, viewedPlayer = shellFlow))
        idleUntil { keys.lastOrNull() == ShellProgressKey(home, sam) }
        val before = keys.size

        runBlocking { withTimeout(TIMEOUT) { store.selectFarm(beach) } }
        idleUntil { keys.size > before }
        assertEquals(listOf(ShellProgressKey(beach, ProgressScope.HOST)), keys.toList().drop(before))

        advanceHeldUntil { shellFlow.value == ProgressScope.HOST }
        assertEquals(
            "no pair after the shell's flow catches up",
            listOf(ShellProgressKey(beach, ProgressScope.HOST)),
            keys.toList().drop(before),
        )
    }

    /**
     * ASV-547 (BACKLOG 13.1.7): the shell's own flow is the unseeded `coop.viewedPlayer()` on a held dispatcher (a shell
     * whose seed was missed: it reads the host) while Home's stored viewed player is Sam. Today is shown and Villagers
     * holds Abigail's page; the dispatcher is then advanced, so the shell flow's late read of Sam lands. Nobody switched,
     * so Villagers keeps Abigail's page. The watch on the shell flow read host then Sam and popped it (recorded in the
     * ticket's close-out).
     */
    @Test
    fun aStoredFarmhandWithNoSeed_popsNothing() {
        val coop = CoopPlayers(store, ActivePlayerPreference(preferences), heldScope)
        val sam = samViewedOnHome(coop)
        val unseeded = coop.viewedPlayer()
        assertEquals("the missed seed reads the host", ProgressScope.HOST, unseeded.value)
        ShellProgressKeys.onRead = { keys += it }
        showShell(ShellEnvironment(GuideDataTestFiles.guideData(), store, composer, coop = coop, viewedPlayer = unseeded))
        select(ShellTab.Villagers)
        push(ShellRoutes.villager(ShellTab.Villagers, "Abigail"))
        assertEquals("tab/Villagers/villager/Abigail", route())
        select(ShellTab.Today)
        assertEquals(ShellTab.Today.rootRoute, route())
        idleUntil { keys.isNotEmpty() }
        assertEquals("the shell's flow still holds the host", ProgressScope.HOST, unseeded.value)

        advanceHeldUntil { unseeded.value == sam }
        idleUntil { ShellProgressKey(home, sam) in keys.toList() }

        select(ShellTab.Villagers)
        assertEquals("Villagers keeps its pushed page", "tab/Villagers/villager/Abigail", route())
    }

    private companion object {
        const val TIMEOUT = 30_000L
        const val POLL = 10L
    }
}
