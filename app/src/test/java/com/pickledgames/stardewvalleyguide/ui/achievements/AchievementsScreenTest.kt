package com.pickledgames.stardewvalleyguide.ui.achievements

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.achievements.AchievementsListModel
import com.pickledgames.stardewvalleyguide.achievements.AchievementsProgress
import com.pickledgames.stardewvalleyguide.achievements.AchievementsSource
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCounting
import com.pickledgames.stardewvalleyguide.search.SearchEntity
import com.pickledgames.stardewvalleyguide.search.SearchKind
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.search.SearchRouting
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
 * ASV-311: the Achievements list ([AchievementsListScreen]) and an achievement's page ([AchievementDetailScreen]) in the
 * shell, opened from the Checklists hub or by search, over the real `Achievements.json` and an in-memory Room (iOS
 * `AchievementsScreenTests.swift` at `034ccf35`: labels, toggles, hat taps). Routes are asserted with
 * [ShellNavigator.currentRoute]; planks and rows by what TalkBack reads; a box's state by its state description.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class AchievementsScreenTest {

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
        context.getSharedPreferences("achievements-screen-test", Context.MODE_PRIVATE),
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

    private fun showShell() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides ShellEnvironment(guideData, store, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
    }

    /** The shell on the Checklists tab, the hub's "Achievements" row tapped, the plank drawn. */
    private fun openFromTheHub(plank: String = ZERO_PLANK) {
        showShell()
        tab(ShellTab.Checklists).performClick()
        compose.onNode(
            hasContentDescription(AchievementsScreenStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(plank)
        assertEquals("tab/Checklists/achievements", route())
    }

    // Reading the screen

    private fun tab(tab: ShellTab) = compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(tab.key))

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun rowTag(id: String) = StardewTrackerListMetric.rowTag(AchievementsListModel.LIST_ID, id)

    private fun row(id: String) = compose.onNodeWithTag(rowTag(id))

    /** What TalkBack reads for the node tagged [tag]. */
    private fun spoken(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            .orEmpty().joinToString()

    /** A box's state as TalkBack reads it: "Done" or "Not done". */
    private fun state(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapBox(id: String) {
        row(id).performScrollTo().performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private fun ticked(): Set<String> = runBlocking { AchievementsProgress(store, farmId).manualIds().first() }

    /** Catches the first 24 fish Perfection (and so the fish species count) counts. */
    private fun catch24Fish() = runBlocking {
        val counted = guideData.fish().rows.filter { it.name !in PerfectionCounting.FISH_EXCLUDED_FROM_PERFECTION }
        counted.take(24).forEach { store.toggleCompleted(farmId, TrackerDomains.FISH, it.id) }
    }

    // Criteria

    @Test
    fun thePlankCountsEveryAchievement_andTickingGreenhornsBoxCountsItAndKeepsTheList() {
        openFromTheHub()
        assertEquals(NOT_DONE, state(rowTag(GREENHORN)))

        tapBox(GREENHORN)
        compose.waitUntil(TIMEOUT) { GREENHORN in ticked() }
        waitFor("Achievements, 1 of 39")
        assertEquals(DONE, state(rowTag(GREENHORN)))
        assertEquals("tab/Checklists/achievements", route())
    }

    @Test
    fun greenhornsRow_opensItsPage_whereDoneStays_andBackShowsTheListsBoxTicked() {
        openFromTheHub()
        row(GREENHORN).performScrollTo().performClick()
        waitForRoute("tab/Checklists/achievement/greenhorn")
        waitForTag(AchievementDetailTags.DONE)
        assertEquals(NOT_DONE, state(AchievementDetailTags.DONE))
        assertTrue(spoken(AchievementDetailTags.REQUIREMENT).contains("15,000g"))

        compose.onNodeWithTag(AchievementDetailTags.DONE).performClick()
        compose.waitUntil(TIMEOUT) { GREENHORN in ticked() }
        compose.waitUntil(TIMEOUT) { state(AchievementDetailTags.DONE) == DONE }
        assertEquals("the page stays after Done", "tab/Checklists/achievement/greenhorn", route())

        back()
        waitForRoute("tab/Checklists/achievements")
        waitFor("Achievements, 1 of 39")
        assertEquals(DONE, state(rowTag(GREENHORN)))
    }

    @Test
    fun with24FishCaught_olMarinerIsComputed_andMasterAnglerShows24Of72() {
        catch24Fish()
        // Fisherman (10) and Ol' Mariner (24) compute.
        openFromTheHub(plank = "Achievements, 2 of 39")
        val mariner = spoken(rowTag(OL_MARINER))
        assertTrue(mariner, mariner.contains(AchievementsListModel.COMPUTED_BADGE))
        assertTrue(mariner, mariner.contains("24 / 24"))
        val angler = spoken(rowTag(MASTER_ANGLER))
        assertTrue(angler, angler.contains("24 / 72"))
        assertTrue(angler, !angler.contains(AchievementsListModel.COMPUTED_BADGE))

        row(OL_MARINER).performScrollTo().performClick()
        waitForRoute("tab/Checklists/achievement/ol-mariner")
        waitForTag(AchievementDetailTags.DONE)
        assertEquals(DONE, state(AchievementDetailTags.DONE))
        assertTrue(spoken(AchievementDetailTags.DONE).contains("24 / 24 · Computed"))
        assertEquals("Progress: 24 / 24. Computed from your checklists.", spoken(AchievementDetailTags.PROGRESS))
        // A computed completion writes nothing.
        assertEquals(emptySet<String>(), ticked())
    }

    @Test
    fun aRewardHat_opensItsItem() {
        openFromTheHub()
        row(GREENHORN).performScrollTo().performClick()
        waitForTag(AchievementDetailTags.hat(GREENHORN_HAT))
        compose.onNodeWithTag(AchievementDetailTags.hat(GREENHORN_HAT)).performScrollTo().performClick()
        waitForRoute("tab/Checklists/item/$GREENHORN_HAT")
    }

    @Test
    fun searchingGreenhornOnExplore_opensItsPageThere() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(entity("achievement:greenhorn"), ShellTab.Explore, ShellNavigator(nav)) }
        waitForRoute("tab/Explore/achievement/greenhorn")
        waitForTag(AchievementDetailTags.DONE)
        compose.onNodeWithTag(AchievementDetailTags.DONE).performClick()
        compose.waitUntil(TIMEOUT) { GREENHORN in ticked() }
        assertEquals("tab/Explore/achievement/greenhorn", route())
    }

    /**
     * Amendment (ASV-300/310 reviews): search with an id the table does not hold shows the Achievements list on the
     * searched tab (iOS `AppShellCoordinator.swift:2217-2222`), through the every-tab route; that list's rows push the
     * every-tab page there, never a Checklists-only route.
     */
    @Test
    fun searchingAnUnknownAchievement_showsTheListOnTheSearchedTab_whoseRowsOpenPagesThere() {
        showShell()
        tab(ShellTab.Explore).performClick()
        compose.runOnUiThread { SearchRouting.open(entity("achievement:nope"), ShellTab.Explore, ShellNavigator(nav)) }
        waitForRoute("tab/Explore/achievement/nope")
        waitFor(ZERO_PLANK)

        row(GREENHORN).performScrollTo().performClick()
        waitForRoute("tab/Explore/achievement/greenhorn")
        waitForTag(AchievementDetailTags.DONE)
        tab(ShellTab.Explore).assertIsSelected()
    }

    /**
     * Amendment (ASV-300/310 reviews): the list's row and Equipment's "Reward for" push nothing for an id the table
     * does not hold (iOS `AchievementsFeature.swift:63-66`, `AppShellCoordinator.swift:1005-1009`).
     */
    @Test
    fun anUnknownIdFromTheListOrEquipment_pushesNothing() = runBlocking {
        val scope = room.scope()
        val source = AchievementsSource.load(guideData, store, scope)
        assertNull(AchievementsRoutes.page(ShellTab.Checklists, "nope", source))
        assertNull(AchievementsRoutes.page(ShellTab.Explore, "nope", source))
        assertEquals("tab/Explore/achievement/greenhorn", AchievementsRoutes.page(ShellTab.Explore, GREENHORN, source))
    }

    @Test
    fun theListAndAPageAboveIt_shareTheGroupsOneHolder() {
        openFromTheHub()
        val group = compose.runOnIdle { nav.getBackStackEntry(AchievementsRoutes.group) }
        val listHolder = compose.runOnIdle { holderIn(group) }
        assertNotNull(listHolder)
        row(GREENHORN).performScrollTo().performClick()
        waitForRoute("tab/Checklists/achievement/greenhorn")
        waitForTag(AchievementDetailTags.DONE)
        assertSame(listHolder, compose.runOnIdle { holderIn(nav.getBackStackEntry(AchievementsRoutes.group)) })
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
    }

    /** The achievements holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): AchievementsSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[
                AchievementsSourceHolder.KEY,
                AchievementsSourceHolder::class,
            ]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no achievements holder in this store")
    }

    private fun entity(id: String) = SearchEntity(id, SearchKind.ACHIEVEMENT, "Greenhorn", null, emptyList(), null)

    private companion object {
        const val TIMEOUT = 10_000L
        const val GREENHORN = "greenhorn"
        const val GREENHORN_HAT = "(H)18"
        const val OL_MARINER = "ol-mariner"
        const val MASTER_ANGLER = "master-angler"
        const val ZERO_PLANK = "Achievements, 0 of 39"
        const val DONE = "Done"
        const val NOT_DONE = "Not done"
    }
}
