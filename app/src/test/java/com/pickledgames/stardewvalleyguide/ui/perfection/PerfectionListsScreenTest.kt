package com.pickledgames.stardewvalleyguide.ui.perfection

import androidx.compose.ui.geometry.Offset
import com.pickledgames.stardewvalleyguide.ui.design.StardewRowMetric
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.checklists.museum.MuseumCategory
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.farm.TrackerDomains
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.perfection.PerfectionCategoryKind
import com.pickledgames.stardewvalleyguide.perfection.PerfectionListModels
import com.pickledgames.stardewvalleyguide.perfection.PerfectionTrackers
import com.pickledgames.stardewvalleyguide.perfection.ShippingListModel
import com.pickledgames.stardewvalleyguide.perfection.StardropsListModel
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewComponentStrings
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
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
 * ASV-321: the Stardrops ([StardropsListScreen]) and Shipping ([ShippingListScreen]) lists in the shell, opened from
 * the Perfection screen's rows on the Checklists tab, over the bundled tables and an in-memory Room ([RoomTestDb], A15).
 * Ports iOS `PerfectionScreenTests`' rendered-list cases (the lists toggle and open items). Routes are asserted with
 * [ShellNavigator.currentRoute]; a box by what TalkBack reads (a row's state is "Done" / "Not done" only with a box).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class PerfectionListsScreenTest {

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
        context.getSharedPreferences("perfection-lists-screen-test", Context.MODE_PRIVATE),
        room.io,
    )
    private val composer = FeedbackComposer(
        object : FeedbackEnvironment {
            override fun startActivity(intent: Intent) = Unit
            override fun copyToClipboard(text: String) = Unit
        },
    ) { FeedbackDiagnostics("6.1.2 (63)", "15", "Google Pixel") }
    private val optionsPreferences =
        context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE)
    private lateinit var nav: NavHostController
    private var farmId: Long = 0

    @Before
    fun setUp() {
        optionsPreferences.edit().clear().commit()
        farmId = db.getFarmDao().insertFarm(Farm("Test", FarmType.Standard))
    }

    // Hosts

    /** The shell on the Checklists tab, the hub's "Perfection" row tapped, the categories drawn. */
    private fun openPerfection() {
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
            hasContentDescription(PerfectionStrings.TITLE) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitForTag(PerfectionTags.category(PerfectionCategoryKind.STARDROPS))
    }

    /** The Perfection screen's [kind] row tapped, its list's plank ([plank]) drawn. */
    private fun openList(kind: PerfectionCategoryKind, route: String, plank: String) {
        openPerfection()
        compose.onNodeWithTag(PerfectionTags.category(kind)).performScrollTo().performClick()
        waitForRoute(route)
        waitFor(plank)
    }

    private fun openStardrops() = openList(PerfectionCategoryKind.STARDROPS, STARDROPS_ROUTE, "Stardrops, 0 of 7")

    private fun openShipping() = openList(PerfectionCategoryKind.PRODUCE_SHIPPED, SHIPPING_ROUTE, "Shipped, 0 of 154")

    private fun relevantNowOff(listId: String) =
        ListDisplayOptionsStore(optionsPreferences).save(
            ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
            listId,
        )

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun hasTag(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(TIMEOUT) { hasTag(tag) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun stardrop(id: String) = StardewTrackerListMetric.rowTag(StardropsListModel.LIST_ID, id)

    private fun shipped(id: String) = StardewTrackerListMetric.rowTag(ShippingListModel.LIST_ID, id)

    /** A row's box as TalkBack reads it: "Done", "Not done", or null with no box. */
    private fun box(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun spoken(tag: String): String =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
            ?.joinToString().orEmpty()

    private fun isTicked(domain: String, id: String): Boolean =
        db.getTrackerProgressDao().allRows(farmId).any { it.domain == domain && it.entityId == id && it.completed }

    /** The first [count] museum rows Perfection counts, donated. */
    private fun donate(count: Int) = runBlocking {
        guideData.museum().rows
            .filter { row -> MuseumCategory.fromRaw(row.kind).let { it != null && it != MuseumCategory.LOST_BOOK } }
            .take(count).forEach { store.setCompleted(farmId, TrackerDomains.MUSEUM, it.id, true) }
    }

    // Stardrops

    @Test
    fun tickingOldMasterCannoli_countsOneOfSeven_andBackShowsItOnThePerfectionScreen() {
        openStardrops()
        assertEquals(STARDROPS_ROUTE, route())
        assertEquals(StardewComponentStrings.NOT_DONE, box(stardrop(CANNOLI)))

        compose.onNodeWithTag(stardrop(CANNOLI)).performScrollTo().performClick()
        waitFor("Stardrops, 1 of 7")
        compose.waitUntil(TIMEOUT) { box(stardrop(CANNOLI)) == StardewComponentStrings.DONE }
        assertTrue(isTicked(PerfectionTrackers.STARDROP, CANNOLI))
        assertEquals("the tick stays on the list", STARDROPS_ROUTE, route())

        back()
        waitForRoute(PerfectionRoutes.hub)
        val row = PerfectionTags.category(PerfectionCategoryKind.STARDROPS)
        compose.waitUntil(TIMEOUT) { hasTag(row) && spoken(row).contains("1 / 7") }
    }

    @Test
    fun aComputedStardrop_readsComputedAndDone_withNoBox() {
        donate(95)
        openList(PerfectionCategoryKind.STARDROPS, STARDROPS_ROUTE, "Stardrops, 1 of 7")
        val museum = stardrop("museum-collection")
        assertNull("a computed stardrop has no box", box(museum))
        assertTrue(spoken(museum), spoken(museum).contains("· ${PerfectionListModels.COMPUTED_BADGE}"))
        assertTrue(spoken(museum), spoken(museum).endsWith(", ${PerfectionListModels.DONE_TEXT}"))
    }

    @Test
    fun withRelevantNowOff_krobusHasNoBoxBelowSixtyDonations() {
        relevantNowOff(StardropsListModel.LIST_ID)
        donate(59)
        openStardrops()
        assertNull("Krobus at 59 donations", box(stardrop(KROBUS)))

        donate(60)
        compose.waitUntil(TIMEOUT) { box(stardrop(KROBUS)) == StardewComponentStrings.NOT_DONE }
    }

    // Shipping

    @Test
    fun parsnipsRow_opensItsItemOnTheChecklistsTab() {
        openShipping()
        compose.onNodeWithTag(shipped(PARSNIP)).performScrollTo().performClick()
        waitForRoute("tab/Checklists/item/(O)24")
        assertFalse("opening the item writes nothing", isTicked(PerfectionTrackers.SHIPPED, PARSNIP))
    }

    @Test
    fun anIslandOnlyRow_hasNoBox_onAFarmWithoutTheIsland() {
        relevantNowOff(ShippingListModel.LIST_ID)
        openShipping()
        // Row 136 of 154: the lazy list composes it once scrolled to.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(shipped(GINGER)))
        assertNull("Ginger without Ginger Island", box(shipped(GINGER)))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(shipped(PARSNIP)))
        assertEquals("a mainland row keeps its box", StardewComponentStrings.NOT_DONE, box(shipped(PARSNIP)))
    }

    @Test
    fun theSearchText_survivesBackFromAnItemPage() {
        openShipping()
        assertTrue(hasTag(shipped("daffodil")))
        compose.onNode(hasSetTextAction()).performTextInput("Parsnip")
        compose.waitUntil(TIMEOUT) { !hasTag(shipped("daffodil")) }
        compose.onNodeWithTag(shipped(PARSNIP)).performClick()
        waitForRoute("tab/Checklists/item/(O)24")

        back()
        waitForRoute(SHIPPING_ROUTE)
        waitForTag(shipped(PARSNIP))
        val field = compose.onNode(hasSetTextAction()).fetchSemanticsNode().config
        assertEquals("Parsnip", field.getOrNull(SemanticsProperties.EditableText)?.text)
        assertFalse("the search still filters", hasTag(shipped("daffodil")))
    }

    // The group's holder (review of #191, note 2)

    @Test
    fun thePerfectionScreenAndBothLists_shareTheGroupsOneHolder() {
        openPerfection()
        val holder = compose.runOnIdle { holderIn(nav.getBackStackEntry(PerfectionRoutes.group)) }
        assertNotNull(holder)
        assertNull(compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })

        listOf(
            PerfectionCategoryKind.STARDROPS to STARDROPS_ROUTE,
            PerfectionCategoryKind.PRODUCE_SHIPPED to SHIPPING_ROUTE,
        ).forEach { (kind, listRoute) ->
            compose.onNodeWithTag(PerfectionTags.category(kind)).performScrollTo().performClick()
            waitForRoute(listRoute)
            compose.waitUntil(TIMEOUT) { compose.runOnIdle { holder!!.listTrackers.value != null } }
            assertSame(listRoute, holder, compose.runOnIdle { holderIn(nav.getBackStackEntry(PerfectionRoutes.group)) })
            assertNull("$listRoute made a holder of its own", compose.runOnIdle { holderIn(nav.currentBackStackEntry!!) })
            back()
            waitForRoute(PerfectionRoutes.hub)
            waitForTag(PerfectionTags.category(kind))
        }
    }

    /** The Perfection holder already in [owner]'s ViewModel store, or null: never creates one. */
    private fun holderIn(owner: ViewModelStoreOwner): PerfectionSourceHolder? =
        runCatching {
            ViewModelProvider.create(owner.viewModelStore, NoNewHolder)[PerfectionSourceHolder.KEY, PerfectionSourceHolder::class]
        }.getOrNull()

    /** A factory that refuses to create: reading through it finds only a holder already stored. */
    private object NoNewHolder : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T =
            throw IllegalStateException("no Perfection holder in this store")
    }

    /** ASV-702: a shipping row's box ticks that item as shipped, in place. */
    @Test
    fun parsnipsBox_onTheShippingList_marksItShipped() {
        openShipping()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(shipped(PARSNIP)))

        tapRowBox(shipped(PARSNIP))

        compose.waitUntil(TIMEOUT) { isTicked(PerfectionTrackers.SHIPPED, PARSNIP) }
        waitFor("Shipped, 1 of 154")
        assertEquals(SHIPPING_ROUTE, route())
    }

    /** Taps a row's box, at its leading end (the row's inset, its padding, then the 44 dp box). */
    private fun tapRowBox(tag: String) {
        compose.onNodeWithTag(tag).performScrollTo().performTouchInput {
            val x = (StardewRowMetric.glassInset + StardewRowMetric.paddingHorizontal + StardewRowMetric.minimumSide / 2).toPx()
            click(Offset(x, centerY))
        }
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val STARDROPS_ROUTE = "tab/Checklists/perfection/stardrops"
        const val SHIPPING_ROUTE = "tab/Checklists/perfection/shipping"
        const val CANNOLI = "old-master-cannoli"
        const val KROBUS = "krobus"
        const val PARSNIP = "parsnip"
        const val GINGER = "ginger"
    }
}
