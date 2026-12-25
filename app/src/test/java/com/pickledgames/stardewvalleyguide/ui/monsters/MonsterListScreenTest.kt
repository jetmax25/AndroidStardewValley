package com.pickledgames.stardewvalleyguide.ui.monsters

import com.pickledgames.stardewvalleyguide.ui.design.StardewSpace
import androidx.compose.ui.semantics.SemanticsNode
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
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
import com.pickledgames.stardewvalleyguide.monsters.MonsterText
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-304: the monster list ([MonsterListScreen]) in the shell, opened from the Checklists hub's "Monsters" row and the
 * root's "Monster list" row, over the real `Monsters.json` and an in-memory Room ([RoomTestDb], A15) holding one fresh
 * farm (no `mines` row: nothing in the Mines reached, iOS's fresh-farm state). Routes are asserted with
 * [ShellNavigator.currentRoute]; a row by what TalkBack reads.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class MonsterListScreenTest {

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
        context.getSharedPreferences("monster-list-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private lateinit var nav: NavHostController

    @Before
    fun setUp() {
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab, "Monsters" then "Monster list" tapped, Green Slime's row drawn. */
    private fun openTheList() {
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
        waitForTag(LIST_ROW)
        compose.onNodeWithTag(LIST_ROW).performClick()
        waitForRoute("tab/Checklists/monsters/list")
        waitForTag(GREEN_SLIME)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /** What TalkBack reads for the row tagged [tag]. */
    private fun spoken(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString().orEmpty()

    private fun searchText(): String? =
        compose.onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text

    // Criteria

    @Test
    fun theMinesPlankComesFirst() {
        openTheList()
        val planks = compose.onAllNodes(
            SemanticsMatcher("a plank") { it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith(PLANK) == true },
        ).fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
        assertTrue("no plank drawn", planks.isNotEmpty())
        assertEquals("${PLANK}mines", planks.first().config[SemanticsProperties.TestTag])
        assertTrue(spoken("${PLANK}mines"), spoken("${PLANK}mines").contains("The Mines"))
    }

    @Test
    fun greenSlimesRow_pushesItsPageOnTheChecklistsTab() {
        openTheList()
        compose.onNodeWithTag(GREEN_SLIME).performClick()
        waitForRoute("tab/Checklists/monster/green-slime")
        waitForTag(MonsterDetailTags.SCREEN)
    }

    @Test
    fun searchSlime_thenBackFromThePage_keepsTheText() {
        openTheList()
        compose.onNode(hasSetTextAction()).performTextInput("slime")
        compose.waitUntil(TIMEOUT) { hasTag(GREEN_SLIME) && !hasTag(BUG) }
        compose.onNodeWithTag(GREEN_SLIME).performClick()
        waitForRoute("tab/Checklists/monster/green-slime")
        back()
        waitForRoute("tab/Checklists/monsters/list")
        waitForTag(GREEN_SLIME)
        assertEquals("slime", searchText())
        assertFalse("the search still filters", hasTag(BUG))
    }

    /** iOS's fresh-farm state: no `deepestFloor`, so a monster living only in the Mines is "Not reached yet". */
    @Test
    fun aFreshFarm_saysNotReachedYet_onMinesOnlyMonsters() {
        openTheList()
        waitForTag(BUG)
        assertTrue(spoken(BUG), spoken(BUG).contains(MonsterText.NOT_REACHED))
        // Green Slime also lives elsewhere (the farm at night), which counts as reached.
        assertFalse(spoken(GREEN_SLIME), spoken(GREEN_SLIME).contains(MonsterText.NOT_REACHED))
    }

    /** BACKLOG 11.2.4: `space.m` between the sections, none above the first. */
    @Test
    fun aGapSeparatesTheSections() {
        openTheList()
        val rows = compose.onAllNodes(SemanticsMatcher("a row or a plank") { it.tag()?.startsWith("monsters.all.") == true })
            .fetchSemanticsNodes().sortedBy { it.boundsInRoot.top }
        val second = rows.filter { it.tag()!!.startsWith("monsters.all.plank.") }[1]
        val above = rows[rows.indexOfFirst { it.id == second.id } - 1]
        val gap = with(compose.density) { StardewSpace.m.toPx() }
        val inset = second.boundsInRoot.top - above.boundsInRoot.bottom
        assertTrue("$inset, at least $gap", inset >= gap)
    }

    private fun SemanticsNode.tag(): String? = config.getOrNull(SemanticsProperties.TestTag)

    private companion object {
        const val TIMEOUT = 10_000L
        const val LIST_ROW = "monsters.root.all"
        const val PLANK = "monsters.all.plank."
        const val GREEN_SLIME = "monsters.all.mines.green-slime"
        const val BUG = "monsters.all.mines.bug"
    }
}
