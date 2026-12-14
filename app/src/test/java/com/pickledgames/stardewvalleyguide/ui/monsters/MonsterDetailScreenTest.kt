package com.pickledgames.stardewvalleyguide.ui.monsters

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
import androidx.compose.ui.test.SemanticsMatcher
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
import com.pickledgames.stardewvalleyguide.monsters.EradicationProgress
import com.pickledgames.stardewvalleyguide.monsters.MonsterDetailModel
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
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
 * ASV-304: a monster's page ([MonsterDetailScreen]) in the shell, opened from search on the Explore tab (iOS
 * `openSearchResult`'s monster case), over the real `Monsters.json` and an in-memory Room ([RoomTestDb], A15). Routes
 * are asserted with [ShellNavigator.currentRoute]. The drawn drop chips are tapped by touch (hidden from TalkBack, not
 * absent); the drops' row is one TalkBack stop with an "Open <item>" action per chip.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class MonsterDetailScreenTest {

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
        context.getSharedPreferences("monster-detail-screen-test", Context.MODE_PRIVATE),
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
        runBlocking { EradicationProgress(store, farmId).setKills("slimes", 120) }
    }

    // Hosts

    /** The shell, on its first tab. */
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

    /** The shell on the Explore tab, then the search result for [id] opened there, as the search screen does. */
    private fun openFromSearch(id: String) {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        val entity = SearchEntity("monster:$id", SearchKind.MONSTER, id, null, emptyList(), null)
        compose.runOnUiThread { SearchRouting.open(entity, ShellTab.Explore, ShellNavigator(nav)) }
        waitForRoute("tab/Explore/monster/$id")
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /** A node that shows or reads [words] (a plank reads its title; a card's text is text). */
    private fun shows(words: String, substring: Boolean = false): Boolean =
        compose.onAllNodes(hasText(words, substring = substring) or hasContentDescription(words, substring = substring))
            .fetchSemanticsNodes().isNotEmpty()

    /** The bar reads [screen], then the farm line ("Green Slime, Test Farm"). */
    private fun barReads(screen: String): Boolean = compose.onAllNodes(
        SemanticsMatcher("the bar $screen") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()?.startsWith("$screen, ") == true
        },
    ).fetchSemanticsNodes().isNotEmpty()

    private fun spoken(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString().orEmpty()

    // Criteria

    @Test
    fun openedFromSearchOnExplore_showsTheFactsSpawnsAndDrops() {
        openFromSearch(GREEN_SLIME)
        waitForTag(MonsterDetailTags.GOAL)
        assertTrue("the bar is the monster's name", barReads("Green Slime"))
        assertTrue("HP", shows("HP", substring = true))
        assertTrue(shows(MonsterDetailModel.SPAWNS_TITLE))
        assertTrue(shows(MonsterDetailModel.DROPS_TITLE))
        assertTrue("the goal line reads the farm", shows("Slimes: 120 / 1000 kills", substring = true))
        assertFalse("Green Slime also lives elsewhere: reached", hasTag(MonsterDetailTags.NOT_REACHED))
    }

    @Test
    fun aDropChip_opensItsItemOnExplore() {
        openFromSearch(GREEN_SLIME)
        waitForTag(MonsterDetailTags.DROPS)
        compose.onNodeWithTag("monsters.detail.drop.(O)66").performClick()
        waitForRoute("tab/Explore/item/(O)66")
    }

    @Test
    fun theDropsRow_isOneStop_whoseActionsOpenEachItem() {
        openFromSearch(GREEN_SLIME)
        waitForTag(MonsterDetailTags.DROPS)
        val label = spoken(MonsterDetailTags.DROPS)
        assertTrue(label, label.startsWith("Drops: Amethyst 1.5%"))
        assertTrue(label, label.contains("(Only in the Secret Woods)"))
        compose.onNodeWithTag(MonsterDetailTags.DROPS).performCustomAccessibilityActionWithLabel("Open Slime")
        waitForRoute("tab/Explore/item/(O)766")
    }

    /**
     * ASV-570 (iOS `MonsterSpawnRowView`, `MonstersViews.swift:377-390`): in the shell a Mines row has a click action
     * and the named action "Open floor 1"; the "Elsewhere" row has neither a click nor an action. Green slime's three
     * rows are The Mines, Elsewhere and The Mines (Dangerous).
     */
    @Test
    fun onlyAMinesSpawnRowHasAClickAction() {
        openFromSearch(GREEN_SLIME)
        waitForTag(MonsterDetailTags.spawn(0))
        val spawns = (0..2).map { compose.onNodeWithTag(MonsterDetailTags.spawn(it)).fetchSemanticsNode().config }
        assertEquals(
            listOf("The Mines · Floors 1–120", "Elsewhere", "The Mines · Floors 1–120 · Dangerous"),
            (0..2).map { spoken(MonsterDetailTags.spawn(it)) },
        )
        assertEquals(listOf(true, false, true), spawns.map { SemanticsActions.OnClick in it })
        fun actionNames(config: androidx.compose.ui.semantics.SemanticsConfiguration) =
            config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        assertEquals(listOf("Open floor 1"), actionNames(spawns[0]))
        assertEquals(emptyList<String>(), actionNames(spawns[1]))
        assertEquals(listOf("Open floor 1"), actionNames(spawns[2]))
    }

    /**
     * Amendment (d): an id the table lacks shows the page's own empty state (the bar "Monsters" over the backdrop) and
     * never pushes the Checklists-only root: the route stays the page's on Explore.
     */
    @Test
    fun anUnknownId_showsTheEmptyPage_andNeverTheRoot() {
        openFromSearch("no-such-monster")
        // The bar "Monsters" also shows while the page's own source loads: wait for the source first (ASV-445), so the
        // missing page means "no such monster", not "still loading".
        compose.waitUntil(TIMEOUT) { compose.runOnIdle { holderIn(nav.currentBackStackEntry!!)?.source?.value } != null }
        compose.waitForIdle()
        assertTrue(barReads(MonstersStrings.TITLE))
        assertEquals("tab/Explore/monster/no-such-monster", route())
        assertFalse(hasTag(MonsterDetailTags.SCREEN))
        assertFalse("the root's rows are not shown", hasTag("monsters.root.goals"))
    }

    /**
     * ASV-445 (DECISIONS A14): `monster/{id}` pushed on the Checklists tab above the monster list reads the Monsters
     * group's source: the group entry's holder is the one the list beneath read, and the page's own entry holds none.
     * Fails when the page always builds its own source (its entry then holds a second holder).
     */
    @Test
    fun onTheChecklistsTab_thePageReadsTheGroupsSource() {
        showShell()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(MonstersStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(LIST_ROW)
        compose.onNodeWithTag(LIST_ROW).performClick()
        waitForRoute("tab/Checklists/monsters/list")
        compose.waitUntil(TIMEOUT) {
            compose.runOnIdle { holderIn(nav.getBackStackEntry(MonstersRoutes.group))?.source?.value } != null
        }
        val listHolder = compose.runOnIdle { holderIn(nav.getBackStackEntry(MonstersRoutes.group)) }
        assertNotNull(listHolder)

        compose.runOnUiThread { ShellNavigator(nav).push(MonstersRoutes.monster(ShellTab.Checklists, GREEN_SLIME)) }
        waitForRoute("tab/Checklists/monster/$GREEN_SLIME")
        waitForTag(MonsterDetailTags.GOAL)
        assertTrue("the goal line reads the farm", shows("Slimes: 120 / 1000 kills", substring = true))
        assertSame(listHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(MonstersRoutes.group)) })
        assertNull("the page built its own source", compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /** The Monsters holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): MonstersSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[MonstersSourceHolder.KEY, MonstersSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no Monsters holder in this store")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val GREEN_SLIME = "green-slime"
        const val LIST_ROW = "monsters.root.all"
    }
}
