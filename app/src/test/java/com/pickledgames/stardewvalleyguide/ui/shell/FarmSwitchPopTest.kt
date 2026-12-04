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
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.repositories.FarmRepository
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.farm.FarmRoutes
import com.pickledgames.stardewvalleyguide.ui.farm.FarmsStrings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-402 (BACKLOG 11.1.2, iOS `farmDidSwitch` → `popOtherTabsToRoot`, `AppShellCoordinator.swift:2039-2046`): a farm
 * switch sends every tab but the one it was made on back to its root, and a day change or a rename sends none. Farms
 * "Home" (current) and "Beach"; the shell starts on Today, so Today (the start tab, whose root stays at the bottom of the
 * back stack) is covered as well as a saved tab (Villagers). Routes are asserted with [ShellNavigator.currentRoute].
 *
 * On the shell before ASV-402 [aSwitchOnTheFarmTab_sendsTheOtherTabsToTheirRoots] fails: Villagers comes back on
 * Abigail's schedule (`tab/Villagers/villager/Abigail/schedule`).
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

    @After
    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun showShell() {
        preferences.edit().putLong(FarmRepository.SELECTED_FARM_ID, home).commit()
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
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

    private companion object {
        const val TIMEOUT = 30_000L
    }
}
