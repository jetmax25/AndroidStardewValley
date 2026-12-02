package com.pickledgames.stardewvalleyguide.ui.checklists

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingListMetric
import com.pickledgames.stardewvalleyguide.ui.crafting.CraftingRoutes
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.quests.QuestsRoutes
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesListMetric
import com.pickledgames.stardewvalleyguide.ui.secretnotes.SecretNotesRoutes
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-330 (backlog 9.1.1): the three pushes an every-tab page's fallback list makes (the Quests list's board row, the
 * recipe list's "Ingredients I have", Secret Notes' "Museum" row) land on the opener's tab, on their own destination,
 * as iOS pushes on the opener's stack (`AppShellCoordinator.swift` `questsDeps`, `craftingDeps`, `secretNotesDeps`).
 * Each list is reached the way another tab reaches it: an id the table does not hold falls back to the list.
 * [pattern] says which registration matched: `crafting/materials` also fits `crafting/{id}`, and
 * [ShellNavigator.currentRoute] reads the same either way.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h2000dp")
class EveryTabPushesTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val guideData = GuideDataTestFiles.guideData()

    @get:Rule(order = RoomTestDb.ORDER)
    val room = RoomTestDb()
    private val db = room.db
    private val store = FarmStore(
        db.getFarmDao(),
        db.getTrackerProgressDao(),
        context.getSharedPreferences("every-tab-pushes-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val environment = ShellEnvironment(guideData, store, composer)
    private lateinit var nav: NavHostController

    @Before
    fun setUp() {
        // The shell's lists read the app's own options file (ListDisplayOptionsStore.create).
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        // The recipe list shows its rows (and "Ingredients I have") only with a farm.
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    private fun showShell() {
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

    /** The pattern of the destination on top (`tab/Explore/quests/orders/{board}`): which registration matched. */
    private fun pattern(): String? = compose.runOnIdle { nav.currentBackStackEntry?.destination?.route }

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun push(route: String) = compose.runOnUiThread { ShellNavigator(nav).push(route) }

    /** Waits for the row [tag] of a list that is still loading, then taps it. */
    private fun tapRow(tag: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.waitForIdle()
    }

    /** One case: the fallback page pushed, the row tapped, and the route and pattern it must land on. */
    private class Case(val fallback: String, val rowTag: String, val route: String, val pattern: String)

    private fun cases(shellTab: ShellTab): List<Case> {
        val t = shellTab.route
        return listOf(
            Case("$t/quest/no-such-quest", "quests.board.town", "$t/quests/orders/town", "$t/quests/orders/{board}"),
            Case("$t/crafting/no-such-recipe", CraftingListMetric.MATERIALS_TAG, "$t/crafting/materials", "$t/crafting/materials"),
            Case("$t/secretNote/no-such-note", SecretNotesListMetric.MUSEUM_TAG, "$t/museum", "$t/museum"),
        )
    }

    private fun assertEachRowPushesOn(shellTab: ShellTab) {
        showShell()
        tab(shellTab).performClick()
        for (case in cases(shellTab)) {
            push(case.fallback)
            tapRow(case.rowTag)
            assertEquals(case.rowTag, case.route, route())
            assertEquals(case.rowTag, case.pattern, pattern())
            tab(shellTab).assertIsSelected()
            // Back to the tab's hub for the next case.
            tab(shellTab).performClick()
            compose.waitForIdle()
        }
    }

    @Test
    fun onExplore_theFallbackListsRows_pushOnExplore_onTheirOwnDestinations() {
        assertEachRowPushesOn(ShellTab.Explore)
    }

    @Test
    fun onChecklists_theSameRows_stillOpenTheChecklistsRoutes() {
        assertEachRowPushesOn(ShellTab.Checklists)
    }

    @Test
    fun theRouteBuilders_putEachPageOnTheOpenersTab_andKeepTheChecklistsForms() {
        assertEquals("tab/Explore/quests/orders/qi", QuestsRoutes.orders(ShellTab.Explore, "qi"))
        assertEquals("tab/Today/crafting/materials", CraftingRoutes.materials(ShellTab.Today))
        assertEquals("tab/Farm/museum", SecretNotesRoutes.museum(ShellTab.Farm))
        assertEquals(QuestsRoutes.orders("qi"), QuestsRoutes.orders(ShellTab.Checklists, "qi"))
        assertEquals(CraftingRoutes.materials, CraftingRoutes.materials(ShellTab.Checklists))
        assertEquals(SecretNotesRoutes.museum, SecretNotesRoutes.museum(ShellTab.Checklists))
    }
}
