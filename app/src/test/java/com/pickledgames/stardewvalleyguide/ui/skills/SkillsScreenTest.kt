package com.pickledgames.stardewvalleyguide.ui.skills

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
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
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.shell.liveShellEnvironment
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-307: the Skills root ([SkillsRootScreen]) and a skill's page ([SkillPageScreen]) in the shell, opened from the
 * Checklists hub, over the real skills tables and an in-memory Room. Routes are asserted with
 * [ShellNavigator.currentRoute]; rows and cards by their TalkBack label; the level card by its value.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class SkillsScreenTest {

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
        context.getSharedPreferences("skills-screen-test", Context.MODE_PRIVATE),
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
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides remember { liveShellEnvironment(guideData, store, composer, room.scope()) }) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The shell on the Checklists tab, the hub's "Skills" row tapped, the root's rows drawn. */
    private fun openFromTheChecklistsHub() {
        showShell()
        tab(ShellTab.Checklists).performClick()
        compose.onNode(
            hasContentDescription("Skills") and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(SkillsRootTags.row("farming"))
    }

    // Reading the screen

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /**
     * What TalkBack reads for the node tagged [tag] (a row: "title, subtitle"); null while no such node is drawn.
     * Polled inside `waitUntil`, so a missing node must not throw (ASV-413, the Mastery fix of ASV-446):
     * `fetchSemanticsNode` throws, and compose-ui-test does not catch it, so a root still recomposing after Back failed
     * the test instead of being waited for.
     */
    private fun label(tag: String): String? =
        node(tag)?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    /** The level card's value as TalkBack reads it ("5"); null while the card is not drawn. */
    private fun levelValue(): String? = stateOf(SkillPageTags.LEVEL)

    /** The state TalkBack reads for the node tagged [tag]; null while no such node is drawn (polled in waits). */
    private fun stateOf(tag: String): String? = node(tag)?.config?.getOrNull(SemanticsProperties.StateDescription)

    /** The one node tagged [tag], or null while none is drawn: never throws, so it can be polled inside `waitUntil`. */
    private fun node(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().singleOrNull()

    private fun isSelected(tag: String): Boolean? =
        node(tag)?.config?.getOrNull(SemanticsProperties.Selected)

    /** The cards drawn under the tier tagged [tierTag], by profession id. */
    private fun cardsIn(tierTag: String): Set<String> =
        compose.onAllNodes(hasAnyAncestor(hasTestTag(tierTag))).fetchSemanticsNodes()
            .mapNotNull { it.config.getOrNull(SemanticsProperties.TestTag) }
            .filter { it.startsWith(ProfessionCardMetric.tag("")) }
            .mapTo(HashSet()) { it.removePrefix(ProfessionCardMetric.tag("")) }

    /** Steps the level card up once through TalkBack's Increase action and waits for [expected]. */
    private fun stepUpTo(expected: Int) {
        while (levelValue()!!.toInt() < expected) {
            val next = levelValue()!!.toInt() + 1
            compose.onNodeWithTag(SkillPageTags.LEVEL).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
            compose.waitUntil(TIMEOUT) { levelValue() == next.toString() }
        }
    }

    private fun progress() = SkillsProgress(store, farmId, runBlocking { SkillsData.load(guideData) }.professions)

    // Criteria

    @Test
    fun theCriteriaWalk_farmingToLevel10_tillerThenArtisan_thenTheRootReadsThem() {
        openFromTheChecklistsHub()
        assertEquals("tab/Checklists/skills", route())
        assertEquals("Farmer level 0", label(SkillsRootTags.FARMER_LEVEL))
        assertEquals("Farming, Level 0 · No profession yet", label(SkillsRootTags.row("farming")))

        compose.onNodeWithTag(SkillsRootTags.row("farming")).performClick()
        waitForRoute("tab/Checklists/skill/farming")
        waitForTag(SkillPageTags.LEVEL)
        assertEquals("Farming level", label(SkillPageTags.LEVEL))
        assertEquals("0", levelValue())
        assertFalse(hasTag(SkillPageTags.LEVEL5))
        waitForTag(SkillPageTags.LOCKED)

        stepUpTo(5)
        waitForTag(SkillPageTags.LEVEL5)
        assertTrue(compose.onAllNodes(hasContentDescription("Level 5 profession")).fetchSemanticsNodes().isNotEmpty())
        assertEquals(setOf("tiller", "rancher"), cardsIn(SkillPageTags.LEVEL5))
        assertEquals("Choose", stateOf(ProfessionCardMetric.tag("tiller")))
        assertEquals(false, isSelected(ProfessionCardMetric.tag("tiller")))

        compose.onNodeWithTag(ProfessionCardMetric.tag("tiller")).performClick()
        compose.waitUntil(TIMEOUT) { stateOf(ProfessionCardMetric.tag("tiller")) == "Chosen" }
        assertEquals(true, isSelected(ProfessionCardMetric.tag("tiller")))
        assertEquals("Choose Rancher", clickLabel(ProfessionCardMetric.tag("rancher")))
        assertEquals("Remove Tiller", clickLabel(ProfessionCardMetric.tag("tiller")))
        // A choice is an edit that stays on the page (iOS reloads in place).
        assertEquals("tab/Checklists/skill/farming", route())

        stepUpTo(10)
        waitForTag(SkillPageTags.LEVEL10)
        assertEquals(setOf("artisan", "agriculturist"), cardsIn(SkillPageTags.LEVEL10))
        assertFalse(hasTag(SkillPageTags.LOCKED))
        compose.onNodeWithTag(ProfessionCardMetric.tag("artisan")).performClick()
        compose.waitUntil(TIMEOUT) { stateOf(ProfessionCardMetric.tag("artisan")) == "Chosen" }
        assertEquals(setOf("tiller", "artisan"), runBlocking { progress().chosenIds().first() })
        assertEquals(10, runBlocking { progress().level("farming").first() })

        back()
        waitForRoute("tab/Checklists/skills")
        waitForTag(SkillsRootTags.row("farming"))
        compose.waitUntil(TIMEOUT) { label(SkillsRootTags.row("farming")) == "Farming, Level 10 · Tiller, Artisan" }
        assertEquals("Farmer level 5", label(SkillsRootTags.FARMER_LEVEL))
    }

    @Test
    fun aProfessionSearchResultOnExplore_opensItsSkillsPage() {
        showShell()
        tab(ShellTab.Explore).performClick()
        val tiller = SearchEntity("skill:profession.tiller", SearchKind.SKILL, "Tiller", null, emptyList(), null)
        compose.runOnUiThread { SearchRouting.open(tiller, ShellTab.Explore, ShellNavigator(nav)) }
        waitForRoute("tab/Explore/skill/profession.tiller")
        waitForTag(SkillPageTags.LEVEL)
        assertEquals("Farming level", label(SkillPageTags.LEVEL))
        assertTrue(hasBar("Farming"))
        tab(ShellTab.Explore).assertExists()
    }

    @Test
    fun aCardTapUnchoosesAChosenProfession_throughTheModel() {
        runBlocking {
            progress().setLevel("farming", 5)
            progress().choose("tiller")
        }
        openFromTheChecklistsHub()
        compose.onNodeWithTag(SkillsRootTags.row("farming")).performClick()
        waitForTag(ProfessionCardMetric.tag("tiller"))
        compose.waitUntil(TIMEOUT) { stateOf(ProfessionCardMetric.tag("tiller")) == "Chosen" }
        compose.onNodeWithTag(ProfessionCardMetric.tag("tiller")).performClick()
        compose.waitUntil(TIMEOUT) { stateOf(ProfessionCardMetric.tag("tiller")) == "Choose" }
        assertEquals(emptySet<String>(), runBlocking { progress().chosenIds().first() })
    }

    @Test
    fun theMasteryRow_pushesTheMasteryRouteOnTheChecklistsTab() {
        openFromTheChecklistsHub()
        assertEquals("Mastery, 0 of 5 claimed", label(SkillsRootTags.MASTERY))
        compose.onNodeWithTag(SkillsRootTags.MASTERY).performClick()
        waitForRoute("tab/Checklists/skills/mastery")
    }

    /**
     * An id the tables do not name shows the bar "Skills" alone, and stays on its own route (ASV-446: never the root,
     * a Checklists-only route). The test first waits for the page's own source (no group on Explore) to have read the
     * tables, so the missing level card means "no page", not "still loading"; the same wait on `farming` draws the card
     * (the other tests).
     */
    @Test
    fun anUnknownSkillId_showsTheBarAlone() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(SkillsRoutes.skill(ShellTab.Explore, "not-a-skill")) }
        waitForRoute("tab/Explore/skill/not-a-skill")
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { holderIn(nav.currentBackStackEntry!!)?.source?.value } != null }
        compose.waitForIdle()
        assertFalse(hasTag(SkillPageTags.LEVEL))
        assertFalse(hasTag(SkillPageTags.SCREEN))
        assertFalse(hasTag(SkillPageTags.LOCKED))
        assertTrue(hasBar("Skills"))
        // A second of the screen's clock later (an effect that would go back after the load has run by then).
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals("the page's own route after the load, never the root", "tab/Explore/skill/not-a-skill", route())
    }

    /**
     * Review of #180: two stepper taps before the page redraws move two levels. Both Increase actions run in one main
     * thread turn, so no recomposition falls between them: a step computed from the drawn level would write 5 twice.
     * [com.pickledgames.stardewvalleyguide.skills.SkillsProgress.step] reads the level under the farm's and player's
     * lock (`SkillsProgress.lockFor`, ASV-446) and ends at 6.
     */
    @Test
    fun twoQuickStepsFrom4_endAt6() {
        runBlocking { progress().setLevel("farming", 4) }
        openFromTheChecklistsHub()
        compose.onNodeWithTag(SkillsRootTags.row("farming")).performClick()
        waitForTag(SkillPageTags.LEVEL)
        compose.waitUntil(TIMEOUT) { levelValue() == "4" }
        val increase = compose.onNodeWithTag(SkillPageTags.LEVEL).fetchSemanticsNode()
            .config[SemanticsActions.CustomActions].single { it.label == StardewStepperCard.INCREASE }
        compose.runOnUiThread {
            increase.action()
            increase.action()
        }
        compose.waitUntil(TIMEOUT) { levelValue() == "6" }
        assertEquals(6, runBlocking { progress().level("farming").first() })
    }

    @Test
    fun theRootAndASkillPage_shareTheGroupsOneHolder() {
        openFromTheChecklistsHub()
        val rootHolder = compose.runOnIdle { holderIn(nav.getBackStackEntry(SkillsRoutes.group)) }
        assertNotNull(rootHolder)
        compose.onNodeWithTag(SkillsRootTags.row("farming")).performClick()
        waitForTag(SkillPageTags.LEVEL)
        assertSame(rootHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(SkillsRoutes.group)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    @Test
    fun theCardsStack_atFourOrAtLargeText() {
        assertFalse(ProfessionCardMetric.isStacked(2, 1f))
        // BACKLOG 11.3.2: from 1.65 (iOS: the accessibility text sizes), so 1.3 and 1.6 stay side by side.
        assertFalse(ProfessionCardMetric.isStacked(2, 1.6f))
        assertTrue(ProfessionCardMetric.isStacked(2, 1.65f))
        assertTrue(ProfessionCardMetric.isStacked(4, 1f))
    }

    /** The bar title reads [screen] then the farm line ("Farming, Test"). */
    private fun hasBar(screen: String): Boolean =
        compose.onAllNodes(isHeading() and hasContentDescription("$screen, ", substring = true)).fetchSemanticsNodes()
            .isNotEmpty()

    private fun clickLabel(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick)?.label

    /** The Skills holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): SkillsSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[SkillsSourceHolder.KEY, SkillsSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no Skills holder in this store")
    }

    /** ASV-702: a skill's page draws the Statue of Uncertainty line with the cost and place from the tables. */
    @Test
    fun aSkillsPage_drawsTheStatueLine() {
        openFromTheChecklistsHub()
        compose.onNodeWithTag(SkillsRootTags.row("farming")).performClick()
        waitForTag(SkillPageTags.RESPEC)

        compose.onNodeWithTag(SkillPageTags.RESPEC).performScrollTo()
        val line = label(SkillPageTags.RESPEC).orEmpty()
        assertTrue(line, line.startsWith("The Statue of Uncertainty (The Sewers) changes this skill's professions for "))
        assertTrue(line, line.contains("10,000"))
    }

    private companion object {
        const val TIMEOUT = 10_000L
    }
}
