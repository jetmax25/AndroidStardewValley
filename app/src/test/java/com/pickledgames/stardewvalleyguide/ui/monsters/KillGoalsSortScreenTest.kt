package com.pickledgames.stardewvalleyguide.ui.monsters

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
import com.pickledgames.stardewvalleyguide.monsters.KillGoalsModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsMenu
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.ListSort
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewFilterSheetMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** ASV-702: the Kill goals list's A–Z choice, tapped in its sheet (its other criteria: [KillGoalsScreenTest]). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class KillGoalsSortScreenTest {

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
        context.getSharedPreferences("kill-goals-sort-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab, the hub's "Monsters" row tapped, the root's rows drawn. */
    private fun openTheRoot() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides remember { liveShellEnvironment(guideData, store, composer, room.scope()) }) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(MonstersStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(GOALS_ROW)
    }

    /** The root, then its "Kill goals" row tapped and the Slimes card drawn. */
    private fun openTheGoals() {
        openTheRoot()
        compose.onNodeWithTag(GOALS_ROW).performClick()
        waitForRoute("tab/Checklists/monsters/goals")
        waitForTag(KillGoalsTags.goal(SLIMES))
    }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) =
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { ShellNavigator(nav).currentRoute() } == expected }

    /** The goal cards' monster names, top to bottom. */
    private fun cards(): List<String> = compose.onAllNodes(
        SemanticsMatcher("a goal card") {
            it.config.getOrNull(SemanticsProperties.TestTag)?.matches(Regex("monsters\\.goal\\.[^.]+")) == true
        },
    ).fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }
        .map { it.config[SemanticsProperties.ContentDescription].joinToString().substringBefore(", ") }

    @Test
    fun choosingAToZ_inTheSheet_reordersTheCards_andIsSaved() {
        openTheGoals()
        val byName = cards().sortedBy { it.lowercase() }
        assertTrue("$byName", byName.size > 1)
        assertNotEquals(byName, cards())

        compose.onNode(hasContentDescription(StardewComponentStrings.SORT_AND_FILTER)).performClick()
        waitForTag(StardewFilterSheetMetric.TEST_TAG)
        compose.onNode(
            hasContentDescription(ListDisplayOptionsMenu.ALPHABETICAL_TITLE) and
                hasAnyAncestor(hasTestTag(StardewFilterSheetMetric.TEST_TAG)),
        ).performScrollTo().performClick()

        compose.waitUntil(TIMEOUT) { cards() == byName }
        val saved = context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
        assertEquals(ListSort.ALPHABETICAL, ListDisplayOptionsStore(saved).options(KillGoalsModel.LIST_ID).sort)
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val GOALS_ROW = "monsters.root.goals"
        const val SLIMES = "slimes"
    }
}
