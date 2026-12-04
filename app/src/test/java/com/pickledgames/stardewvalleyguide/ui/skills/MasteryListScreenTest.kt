package com.pickledgames.stardewvalleyguide.ui.skills

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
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
import com.pickledgames.stardewvalleyguide.skills.MasteryListModel
import com.pickledgames.stardewvalleyguide.skills.SkillsData
import com.pickledgames.stardewvalleyguide.skills.SkillsProgress
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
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
 * ASV-308: the Mastery checklist ([MasteryListScreen]) in the shell, opened from the Skills root's Mastery row on the
 * Checklists tab, over the bundled tables and an in-memory Room. Ports iOS `SkillsScreenTests.swift` (the Mastery list
 * is a tracker with its placeholder and its "Claimed" plank) and the cave gate of `SkillsViewModels.swift:178-236`
 * (`034ccf35`). Routes are asserted with [ShellNavigator.currentRoute]; a box by what TalkBack reads ("Done" /
 * "Not done"; a row with no box reads neither).
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class MasteryListScreenTest {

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
        context.getSharedPreferences("mastery-list-screen-test", Context.MODE_PRIVATE),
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

    /** The shell on the Checklists tab, then the hub's "Skills" row: the root, its Mastery row drawn. */
    private fun openTheSkillsRoot() {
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
            hasContentDescription("Skills") and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(SkillsRootTags.MASTERY)
    }

    /** [openTheSkillsRoot], then the root's Mastery row, the list's plank drawn. */
    private fun openFromTheSkillsRoot() {
        openTheSkillsRoot()
        compose.onNodeWithTag(SkillsRootTags.MASTERY).performClick()
        waitForRoute("tab/Checklists/skills/mastery")
        compose.waitUntil(TIMEOUT) { shows("Claimed, ", substring = true) }
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String, substring: Boolean = false): Boolean =
        compose.onAllNodes(hasContentDescription(label, substring = substring)).fetchSemanticsNodes().isNotEmpty()

    private fun showsText(text: String): Boolean = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun rowTag(id: String) = StardewTrackerListMetric.rowTag(MasteryListModel.LIST_ID, id)

    /** A row's box as TalkBack reads it: "Done", "Not done", or null when the row has no box. */
    private fun box(id: String): String? =
        compose.onNodeWithTag(rowTag(id)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    /**
     * What TalkBack reads for the node tagged [tag]; null while no such node is drawn (ASV-446: polled inside
     * `waitUntil`, so a missing node must not throw: `fetchSemanticsNode` throws, and compose-ui-test 1.12.1 does not
     * catch it, so a fresh root that had drawn nothing yet failed the test instead of being waited for).
     */
    private fun label(tag: String): String? =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().singleOrNull()
            ?.config?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    private fun progress() = SkillsProgress(store, farmId, runBlocking { SkillsData.load(guideData) }.professions)

    private fun everySkillAt10() = runBlocking {
        val progress = progress()
        SKILLS.forEach { progress.setLevel(it, SkillsProgress.MAX_LEVEL) }
    }

    // Criteria

    /**
     * A fresh farm: the cave is shut, so "Relevant now" (on by default) hides every perk and the list says nothing
     * matches; "Show all" (the empty state's tap) shows the five perks, none with a box, and writes nothing.
     */
    @Test
    fun aFreshFarm_showsNothingMatches_andNoRowHasABox() {
        openFromTheSkillsRoot()
        assertTrue(shows("Claimed, 0 of 5"))
        compose.waitUntil(TIMEOUT) { showsText(StardewComponentStrings.NO_MATCHES) }
        MASTERIES.forEach { assertFalse(it, hasTag(rowTag(it))) }

        compose.onNode(hasText(StardewComponentStrings.NO_MATCHES)).performClick()
        MASTERIES.forEach { waitForTag(rowTag(it)) }
        MASTERIES.forEach { assertNull(it, box(it)) }
        // The effect under the name, then the tool it gives.
        val effects = runBlocking { SkillsData.load(guideData) }.masteries.associate { it.id to it.effect }
        assertEquals("Combat Mastery, ${effects["combat"]}", label(rowTag("combat")))
        assertEquals("Farming Mastery, ${effects["farming"]} Gives the Iridium Scythe.", label(rowTag("farming")))
        assertEquals(emptySet<String>(), runBlocking { progress().masteredIds().first() })
    }

    /** Every skill at 10 opens the cave: every perk is relevant now and has a box, none ticked. */
    @Test
    fun everySkillAt10_givesEveryRowABox() {
        everySkillAt10()
        openFromTheSkillsRoot()
        MASTERIES.forEach { waitForTag(rowTag(it)) }
        MASTERIES.forEach { assertEquals(it, StardewComponentStrings.NOT_DONE, box(it)) }
        assertFalse(showsText(StardewComponentStrings.NO_MATCHES))
    }

    /**
     * Ticking Combat Mastery is a check-off that stays on the list ("Claimed, 1 of 5"); after Back the root's Mastery
     * row, which reads the group's same source, says "1 of 5 claimed".
     */
    @Test
    fun tickingCombatMastery_claimsOne_andTheRootSaysSoAfterBack() {
        everySkillAt10()
        openFromTheSkillsRoot()
        waitForTag(rowTag("combat"))
        compose.onNodeWithTag(rowTag("combat")).performCustomAccessibilityActionWithLabel(StardewComponentStrings.MARK_DONE)
        compose.waitUntil(TIMEOUT) { box("combat") == StardewComponentStrings.DONE }
        compose.waitUntil(TIMEOUT) { shows("Claimed, 1 of 5") }
        assertEquals(setOf("combat"), runBlocking { progress().masteredIds().first() })
        assertEquals("tab/Checklists/skills/mastery", route())

        back()
        waitForRoute("tab/Checklists/skills")
        waitForTag(SkillsRootTags.MASTERY)
        compose.waitUntil(TIMEOUT) { label(SkillsRootTags.MASTERY) == "Mastery, 1 of 5 claimed" }
    }

    /**
     * ASV-446 (BACKLOG 11.9.2): the Mastery list on the Checklists tab reads the group's one holder (DECISIONS A14), the
     * root's: the holder lives in the nested graph's entry, and neither the root's nor the list's own entry holds one.
     */
    @Test
    fun theRootAndTheMasteryList_shareTheGroupsOneHolder() {
        openTheSkillsRoot()
        val rootHolder = compose.runOnIdle { holderIn(nav.getBackStackEntry(SkillsRoutes.group)) }
        assertNotNull(rootHolder)
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })

        compose.onNodeWithTag(SkillsRootTags.MASTERY).performClick()
        waitForRoute("tab/Checklists/skills/mastery")
        compose.waitUntil(TIMEOUT) { shows("Claimed, ", substring = true) }
        assertSame(rootHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(SkillsRoutes.group)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /** The skills holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): SkillsSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[SkillsSourceHolder.KEY, SkillsSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no skills holder in this store")
    }

    /** The bar is "Mastery" with the farm line; the search field reads the frozen placeholder. */
    @Test
    fun theBarAndSearch_readMasteryAndItsPlaceholder() {
        openFromTheSkillsRoot()
        assertTrue(shows("Mastery, ", substring = true))
        assertTrue(showsText(MasteryListModel.PLACEHOLDER))
    }

    private companion object {
        const val TIMEOUT = 10_000L
        val SKILLS = listOf("combat", "farming", "fishing", "foraging", "mining")
        val MASTERIES = SKILLS
    }
}
