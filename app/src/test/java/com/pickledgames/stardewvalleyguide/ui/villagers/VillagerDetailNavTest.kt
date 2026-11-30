package com.pickledgames.stardewvalleyguide.ui.villagers

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.database.StardewDatabase
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.COMING_SOON_TAG
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.ShellStrings
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-169: `villager/{name}` renders the real detail on every tab ([villagerDestinations]), never a placeholder (in
 * Navigation 2.10.2 the last registration of a route wins, so a second one would take it over silently), and its
 * Schedule and Events buttons and gift tiles push on the opener's tab.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h1500dp")
class VillagerDetailNavTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()
    private val db = Room.inMemoryDatabaseBuilder(context, StardewDatabase::class.java).allowMainThreadQueries().build()
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("villager-detail-nav-test", Context.MODE_PRIVATE),
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(guideData, store, composer)
    private lateinit var nav: NavHostController

    /** Whether the screen is composed; [closeDatabase] takes it away first. */
    private var composed by mutableStateOf(true)

    /** Hosts [content] while [composed], so teardown can dispose it (and its store collectors) before the database closes. */
    private fun setScreen(content: @Composable () -> Unit) = compose.setContent { if (composed) content() }

    /**
     * Disposes the screen, which cancels its `FriendshipProgress` / `FarmStore` collectors, waits for the UI to settle,
     * then closes the database: closing it under a live collector failed a run with "connection pool has been closed"
     * (the ASV-169 flake, fixed in ASV-170).
     */
    @After
    fun closeDatabase() {
        compose.runOnIdle { composed = false }
        compose.waitForIdle()
        db.close()
    }

    private fun showShell() {
        setScreen {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides environment) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun current(): Pair<String?, String?> = compose.runOnIdle {
        val entry = nav.currentBackStackEntry!!
        entry.destination.route to entry.destination.parent?.route
    }

    private fun argument(key: String): String? = compose.runOnIdle { nav.currentBackStackEntry?.arguments?.getString(key) }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun noPlaceholder() =
        assertTrue(compose.onAllNodesWithTag(COMING_SOON_TAG).fetchSemanticsNodes().isEmpty())

    @Test
    fun abigail_fromTodayAndExplore_showsTheRealDetail_notComingSoon() {
        showShell()
        for (shellTab in listOf(ShellTab.Today, ShellTab.Explore)) {
            tab(shellTab).performClick()
            compose.runOnUiThread { nav.navigate(ShellRoutes.villager(shellTab, "Abigail")) }
            waitForText("Fall 13")
            noPlaceholder()
            assertTrue(compose.onAllNodesWithText(ShellStrings.comingSoon(ShellStrings.VILLAGERS)).fetchSemanticsNodes().isEmpty())
            assertEquals(ShellRoutes.villagerPattern(shellTab) to shellTab.route, current())
            assertEquals("Abigail", argument(ShellRoutes.NAME))
            tab(shellTab).assertIsSelected()
            tab(shellTab).performClick()
        }
    }

    @Test
    fun scheduleEventsAndAGiftTile_pushOnTheOpenersTab() {
        showShell()
        val shellTab = ShellTab.Explore
        tab(shellTab).performClick()
        compose.runOnUiThread { ShellNavigator(nav).openVillager(shellTab, "Abigail") }
        waitForText("Fall 13")

        compose.onNodeWithContentDescription(VillagerDetailStrings.SCHEDULE).performClick()
        assertEquals(ShellRoutes.villagerSchedulePattern(shellTab) to shellTab.route, current())
        assertEquals("Abigail", argument(ShellRoutes.NAME))
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForText("Fall 13")

        compose.onNodeWithText(VillagerDetailStrings.events(6)).performClick()
        assertEquals(ShellRoutes.villagerEventsPattern(shellTab) to shellTab.route, current())
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitForText("Fall 13")

        compose.onNode(hasContentDescription("Pufferfish") and hasClickAction()).performClick()
        assertEquals(ShellRoutes.itemPattern(shellTab) to shellTab.route, current())
        assertEquals("(O)128", argument(ShellRoutes.ID))
    }
}
