package com.pickledgames.stardewvalleyguide.ui.extras

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.extras.ExtrasProgress
import com.pickledgames.stardewvalleyguide.extras.FishPondDetailModel
import com.pickledgames.stardewvalleyguide.extras.PondListModel
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.checklists.ChecklistsDependencies
import com.pickledgames.stardewvalleyguide.ui.checklists.WithTestShell
import com.pickledgames.stardewvalleyguide.ui.checklists.rememberTestShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewStepperCard
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import com.pickledgames.stardewvalleyguide.ui.sprites.SpriteResolver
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
import kotlin.reflect.KClass

/**
 * ASV-261: the Fish Ponds root ([FishPondsRootScreen]), its two lists ([PondListScreen]) and a fish's pond page
 * ([FishPondScreen]) in the shell, opened from the Farm hub, over the real `FishPonds.json` and an in-memory Room.
 * Routes are asserted with [ShellNavigator.currentRoute]; rows by their TalkBack label; the capacity card by its value.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class FishPondsScreenTest {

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
        context.getSharedPreferences("fish-ponds-screen-test", Context.MODE_PRIVATE),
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

    /** The shell on the Farm tab, the hub's "Fish Ponds" row tapped, the root's rows drawn. */
    private fun openFromTheFarmHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides rememberTestShellEnvironment(store, guideData, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Farm.key)).performClick()
        compose.onNode(
            hasContentDescription(FishPondsStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Farm))),
        ).performScrollTo().performClick()
        waitForTag(MY_PONDS_ROW)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    /**
     * What TalkBack reads for the node tagged [tag] (a row: "title, subtitle"); null while the node is missing, so a
     * read inside `waitUntil` returns false instead of throwing (ASV-530, as ASV-413 did for `SkillsScreenTest`).
     */
    private fun label(tag: String): String? =
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().firstOrNull()?.config
            ?.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()

    /** The capacity card's value as TalkBack reads it ("3"); null while the card is missing (ASV-530). */
    private fun capacityValue(): String? =
        compose.onAllNodes(hasTestTag(FishPondTags.CAPACITY)).fetchSemanticsNodes().firstOrNull()?.config
            ?.getOrNull(SemanticsProperties.StateDescription)

    private fun capacityOf(pond: String): Int? = runBlocking { ExtrasProgress(store, farmId).capacity(pond).first() }

    private fun fishRow(id: String) = StardewTrackerListMetric.rowTag(PondListModel.FISH_LIST_ID, id)

    private fun pondRow(id: String) = StardewTrackerListMetric.rowTag(PondListModel.MY_PONDS_LIST_ID, id)

    /** The Fish list's row of [id], scrolled into view, tapped. */
    private fun openFish(id: String) {
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasScrollToNodeAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(fishRow(id)))
        compose.onNodeWithTag(fishRow(id)).performClick()
    }

    // Criteria

    @Test
    fun theCriteriaWalk_rootThenGobyAddedAndStepped_thenMyPondsListsIt() {
        openFromTheFarmHub()
        assertEquals("tab/Farm/fishPonds", route())
        // The row's tag can be drawn before its count loads: wait for the label itself (ASV-530).
        compose.waitUntil(TIMEOUT) { label(MY_PONDS_ROW) == "My ponds, No ponds yet" }
        compose.waitUntil(TIMEOUT) { label(FISH_ROW) == "Fish, 73 fish" }

        compose.onNodeWithTag(FISH_ROW).performClick()
        waitForRoute("tab/Farm/fishPonds/list/fish")
        openFish("goby")
        waitForRoute("tab/Farm/fishPonds/pond/goby")
        waitForTag(FishPondTags.ADD)
        assertFalse(hasTag(FishPondTags.CAPACITY))

        compose.onNodeWithTag(FishPondTags.ADD).performClick()
        waitForTag(FishPondTags.CAPACITY)
        compose.waitUntil(TIMEOUT) { capacityValue() == "3" }
        assertEquals(3, capacityOf("goby"))
        compose.waitUntil(TIMEOUT) { label(FishPondTags.CAPACITY) == FishPondDetailModel.CAPACITY_NAME }
        // The population-3 quest is the open one; iOS stays on the page after Add.
        assertTrue(hasTag("${FishPondTags.OPEN_PREFIX}.gate.3.(O)$GOBY_GATE_3_FIRST"))
        assertFalse(hasTag(FishPondTags.ADD))
        assertTrue(hasTag(FishPondTags.REMOVE))
        assertEquals("tab/Farm/fishPonds/pond/goby", route())

        compose.onNodeWithTag(FishPondTags.CAPACITY).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
        compose.waitUntil(TIMEOUT) { capacityValue() == "5" }
        assertEquals(5, capacityOf("goby"))
        assertTrue(hasTag("${FishPondTags.OPEN_PREFIX}.gate.5.(O)$GOBY_GATE_5_FIRST"))

        back()
        waitForRoute("tab/Farm/fishPonds/list/fish")
        back()
        waitForRoute("tab/Farm/fishPonds")
        compose.waitUntil(TIMEOUT) { label(MY_PONDS_ROW) == "My ponds, 1 pond" }
        compose.onNodeWithTag(MY_PONDS_ROW).performClick()
        waitForRoute("tab/Farm/fishPonds/list/myPonds")
        compose.waitUntil(TIMEOUT) { label(pondRow("goby")).orEmpty().startsWith("Goby, Capacity 5 · ") }
        assertFalse(hasTag(PondListTags.EMPTY_NOTE))
    }

    @Test
    fun anEmptyMyPonds_pinsTheNoPondsCard() {
        openFromTheFarmHub()
        compose.onNodeWithTag(MY_PONDS_ROW).performClick()
        waitForRoute("tab/Farm/fishPonds/list/myPonds")
        waitForTag(PondListTags.EMPTY_NOTE)
    }

    @Test
    fun theCapacityStopsAtItsEnds_andRemoveStaysOnThePage() {
        openFromTheFarmHub()
        compose.runOnUiThread { ShellNavigator(nav).push(FishPondsRoutes.pond(ShellTab.Farm, "goby")) }
        waitForTag(FishPondTags.ADD)
        compose.onNodeWithTag(FishPondTags.ADD).performClick()
        compose.waitUntil(TIMEOUT) { hasTag(FishPondTags.CAPACITY) && capacityValue() == "3" }
        compose.onNodeWithTag(FishPondTags.CAPACITY).performCustomAccessibilityActionWithLabel(StardewStepperCard.DECREASE)
        compose.waitUntil(TIMEOUT) { capacityValue() == "1" }
        // 1 is the − end: no quest is open below the first gate, and a further step down writes nothing.
        waitForTag(FishPondTags.NO_QUEST)
        compose.onNodeWithTag(FishPondTags.CAPACITY).performCustomAccessibilityActionWithLabel(StardewStepperCard.DECREASE)
        compose.waitForIdle()
        assertEquals(1, capacityOf("goby"))

        compose.onNodeWithTag(FishPondTags.REMOVE).performClick()
        waitForTag(FishPondTags.ADD)
        assertNull(capacityOf("goby"))
        assertEquals("tab/Farm/fishPonds/pond/goby", route())
    }

    /** The + end (backlog 9.2.4): at the fish's max the + button is dimmed and a further step up writes nothing. */
    @Test
    fun theCapacityStopsAtItsPlusEnd() {
        openFromTheFarmHub()
        compose.runOnUiThread { ShellNavigator(nav).push(FishPondsRoutes.pond(ShellTab.Farm, "goby")) }
        waitForTag(FishPondTags.ADD)
        compose.onNodeWithTag(FishPondTags.ADD).performClick()
        compose.waitUntil(TIMEOUT) { hasTag(FishPondTags.CAPACITY) && capacityValue() == "3" }
        // Goby: 1, 3, 5, 7 and its max 10.
        for (next in listOf("5", "7", "10")) {
            plus().assertIsEnabled()
            compose.onNodeWithTag(FishPondTags.CAPACITY).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
            compose.waitUntil(TIMEOUT) { capacityValue() == next }
        }
        assertEquals(10, capacityOf("goby"))
        // No quest is open at the max.
        waitForTag(FishPondTags.NO_QUEST)
        plus().assertIsNotEnabled()

        compose.onNodeWithTag(FishPondTags.CAPACITY).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
        plus().performClick()
        compose.waitForIdle()
        assertEquals("10", capacityValue())
        assertEquals(10, capacityOf("goby"))
    }

    /** The card's + button (hidden from TalkBack, so found in the unmerged tree). */
    private fun plus() = compose.onNodeWithTag(StardewStepperCard.PLUS_TAG, useUnmergedTree = true)

    @Test
    fun theRootAListAndAPondPage_shareTheGroupsOneHolder() {
        openFromTheFarmHub()
        val group = FishPondsRoutes.group(ShellTab.Farm)
        val rootHolder = compose.runOnIdle { holderIn(nav.getBackStackEntry(group)) }
        assertNotNull(rootHolder)
        compose.onNodeWithTag(FISH_ROW).performClick()
        waitForRoute("tab/Farm/fishPonds/list/fish")
        openFish("goby")
        waitForTag(FishPondTags.ADD)
        assertSame(rootHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(group)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /**
     * The fix itself, pinned without Navigation's timing (as `BooksScreenTest`, `RaccoonScreenTest`): the page reads its
     * group's ViewModel store once, on first composition, and never again however often it redraws, so a group entry
     * destroyed under a fading page (whose store Navigation then refuses with a throw) is never touched.
     */
    @Test
    fun aPageRedrawn_afterItsGroupEntryIsDestroyed_neverReadsThatEntryAgain() {
        val group = DestroyableOwner()
        val deps = ChecklistsDependencies(
            farmStore = store,
            guideData = guideData,
            listDisplayOptions = ListDisplayOptionsStore.create(context),
            sprite = { SpriteResolver.resolve(context, it) },
            openItem = {},
            push = {},
            backStackEntry = { route -> if (route == FishPondsRoutes.group(ShellTab.Farm)) group else null },
        )
        compose.setContent {
            StardewTheme(darkTheme = false, language = "en") { WithTestShell(deps.farmStore, deps.guideData) { FishPondScreen(deps, ShellTab.Farm, "goby") } }
        }
        waitForTag(FishPondTags.ADD)
        assertEquals(1, group.reads)
        group.destroyed = true

        compose.onNodeWithTag(FishPondTags.ADD).performClick()
        compose.waitUntil(TIMEOUT) { hasTag(FishPondTags.CAPACITY) && capacityValue() == "3" }
        compose.onNodeWithTag(FishPondTags.CAPACITY).performCustomAccessibilityActionWithLabel(StardewStepperCard.INCREASE)
        compose.waitUntil(TIMEOUT) { capacityValue() == "5" }
        compose.onNodeWithTag(FishPondTags.REMOVE).performClick()
        waitForTag(FishPondTags.ADD)

        assertEquals(1, group.reads)
    }

    @Test
    fun anUnknownKindOrPond_showsTheBarAlone() {
        openFromTheFarmHub()
        compose.runOnUiThread { ShellNavigator(nav).push(FishPondsRoutes.list(ShellTab.Farm, "all")) }
        waitForRoute("tab/Farm/fishPonds/list/all")
        compose.waitForIdle()
        // The bar ("Fish Ponds") alone: no list of either kind, so no search field, no row and no empty note.
        assertTrue(shows(FishPondsStrings.TITLE))
        assertFalse(hasTag(PondListTags.EMPTY_NOTE))
        assertFalse(compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty())
        assertFalse(compose.onAllNodes(isTrackerRow).fetchSemanticsNodes().isNotEmpty())
        compose.runOnUiThread { ShellNavigator(nav).push(FishPondsRoutes.pond(ShellTab.Farm, "not-a-fish")) }
        waitForRoute("tab/Farm/fishPonds/pond/not-a-fish")
        compose.waitForIdle()
        assertTrue(shows(FishPondsStrings.TITLE))
        assertFalse(hasTag(FishPondTags.SCREEN))
        assertFalse(hasTag(FishPondTags.ADD))
    }

    /** Any tracker list row (`tracker.<listId>.<rowId>`). */
    private val isTrackerRow = SemanticsMatcher("a tracker row") { node ->
        node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("tracker.") == true
    }

    /** Some node on screen reads [text], as text or as its TalkBack label. */
    private fun shows(text: String): Boolean =
        compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() ||
            compose.onAllNodes(hasContentDescription(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    /** A group entry stand-in: counts reads of its store and, once [destroyed], throws as Navigation does. */
    private class DestroyableOwner : ViewModelStoreOwner {
        private val store = ViewModelStore()
        var reads = 0
        var destroyed = false
        override val viewModelStore: ViewModelStore
            get() {
                check(!destroyed) { "You cannot access the NavBackStackEntry's ViewModels after it is destroyed" }
                reads += 1
                return store
            }
    }

    /** The Fish Ponds holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): FishPondSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[FishPondSourceHolder.KEY, FishPondSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no Fish Ponds holder in this store")
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val MY_PONDS_ROW = "extras.ponds.root.My ponds"
        const val FISH_ROW = "extras.ponds.root.Fish"
        const val GOBY_GATE_3_FIRST = "309"
        const val GOBY_GATE_5_FIRST = "384"
    }
}
