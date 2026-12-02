package com.pickledgames.stardewvalleyguide.ui.extras

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.pickledgames.stardewvalleyguide.extras.BookDetailModel
import com.pickledgames.stardewvalleyguide.extras.BooksCatalog
import com.pickledgames.stardewvalleyguide.extras.BooksListModel
import com.pickledgames.stardewvalleyguide.extras.ExtrasProgress
import com.pickledgames.stardewvalleyguide.farm.FarmStore
import com.pickledgames.stardewvalleyguide.feedback.FeedbackComposer
import com.pickledgames.stardewvalleyguide.feedback.FeedbackDiagnostics
import com.pickledgames.stardewvalleyguide.feedback.FeedbackEnvironment
import com.pickledgames.stardewvalleyguide.guidedata.GuideDataTestFiles
import com.pickledgames.stardewvalleyguide.models.Farm
import com.pickledgames.stardewvalleyguide.testing.RoomTestDb
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptions
import com.pickledgames.stardewvalleyguide.ui.design.ListDisplayOptionsStore
import com.pickledgames.stardewvalleyguide.ui.design.StardewTheme
import com.pickledgames.stardewvalleyguide.ui.design.StardewTrackerListMetric
import com.pickledgames.stardewvalleyguide.ui.design.StardewWoodTabStripMetric
import com.pickledgames.stardewvalleyguide.ui.design.TrackerListState
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellNavigator
import com.pickledgames.stardewvalleyguide.ui.shell.ShellTab
import com.pickledgames.stardewvalleyguide.ui.shell.StardewShell
import com.pickledgames.stardewvalleyguide.ui.shell.hubTestTag
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ASV-259: the Books list ([BooksListScreen]) and a book's page ([BookDetailScreen]) in the shell, opened from the
 * Checklists hub, over the real `Books.json` and an in-memory Room. Routes are asserted with
 * [ShellNavigator.currentRoute]; planks by what TalkBack reads; a box's state by the row's `selected`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35], qualifiers = "w411dp-h4000dp")
class BooksScreenTest {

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
        context.getSharedPreferences("books-screen-test", Context.MODE_PRIVATE),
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

    /** The shell on the Checklists tab, the hub's "Books" row tapped, the plank drawn. */
    private fun openFromTheHub() {
        compose.setContent {
            nav = rememberNavController()
            StardewTheme(darkTheme = false, language = "en") {
                CompositionLocalProvider(LocalShellEnvironment provides ShellEnvironment(guideData, store, composer)) {
                    StardewShell(farmName = null, navController = nav)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Checklists.key)).performClick()
        compose.onNode(
            hasContentDescription(ExtrasScreenStrings.BOOKS) and hasClickAction() and
                hasAnyAncestor(hasTestTag(hubTestTag(ShellTab.Checklists))),
        ).performScrollTo().performClick()
        waitFor(ALL_PLANK)
    }

    // Reading the screen

    private fun route(): String? = compose.runOnIdle { ShellNavigator(nav).currentRoute() }

    private fun back() = compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

    private fun shows(label: String): Boolean =
        compose.onAllNodes(hasContentDescription(label)).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(label: String) = compose.waitUntil(TIMEOUT) { shows(label) }

    private fun waitForRoute(expected: String) = compose.waitUntil(TIMEOUT) { route() == expected }

    private fun bookRow(id: String) = compose.onNodeWithTag(StardewTrackerListMetric.rowTag(BooksListModel.LIST_ID, id))

    private fun top(label: String): Float =
        compose.onNode(hasContentDescription(label)).fetchSemanticsNode().boundsInRoot.top

    /** A box's state as TalkBack reads it: "Done" or "Not done" (a row is `selected` only when ticked). */
    private fun state(tag: String): String? =
        compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)

    private fun assertState(tag: String, expected: String) = assertEquals(tag, expected, state(tag))

    private fun isRead(id: String): Boolean = runBlocking { id in ExtrasProgress(store, farmId).readIds().first() }

    // Criteria

    @Test
    fun thePlankCountsEveryBook_andThePowerSectionComesBeforeTheSkillSection() {
        openFromTheHub()
        assertEquals("tab/Checklists/books", route())
        assertTrue(shows(ALL_PLANK))
        assertTrue(top(BooksCatalog.POWER_SECTION) < top(BooksCatalog.SKILL_SECTION))
        assertTrue(top(BooksCatalog.POWER_SECTION) < compose.onNodeWithTag(rowTag(PRICE_CATALOGUE)).fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun aRow_opensItsItem_whoseBooksDetailsOpensThePage_andReadThereTicksTheListsBoxAfterBack() {
        // "Relevant now" (on by default) hides a read book; off, the list keeps it and shows its box ticked.
        ListDisplayOptionsStore(context.getSharedPreferences(ListDisplayOptionsStore.PREFERENCES_NAME, Context.MODE_PRIVATE))
            .save(
                ListDisplayOptions().withExtra(TrackerListState.RELEVANT_NOW_EXTRA, TrackerListState.RELEVANT_NOW_OFF),
                BooksListModel.LIST_ID,
            )
        openFromTheHub()
        assertState(rowTag(PRICE_CATALOGUE), NOT_DONE)

        bookRow(PRICE_CATALOGUE).performScrollTo().performClick()
        waitForRoute("tab/Checklists/item/(UNSOURCED)PriceCatalogue")

        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithText(BOOKS_DETAILS).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(BOOKS_DETAILS).performScrollTo().performClick()
        waitForRoute("tab/Checklists/book/price-catalogue")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty()
        }
        assertState(BookDetailTags.READ, NOT_DONE)
        assertTrue(shows("${BookDetailModel.READ_TITLE}, ${BookDetailModel.POWER_BOOK}"))

        compose.onNodeWithTag(BookDetailTags.READ).performClick()
        compose.waitUntil(TIMEOUT) { isRead(PRICE_CATALOGUE) }
        compose.waitUntil(TIMEOUT) { state(BookDetailTags.READ) == DONE }
        assertEquals("tab/Checklists/book/price-catalogue", route())

        back()
        waitForRoute("tab/Checklists/item/(UNSOURCED)PriceCatalogue")
        back()
        waitForRoute("tab/Checklists/books")
        waitFor("Books, 1 of 26")
        assertState(rowTag(PRICE_CATALOGUE), DONE)
    }

    @Test
    fun theListAndAPageAboveIt_shareTheGroupsOneSource() {
        openFromTheHub()
        val group = compose.runOnIdle { nav.getBackStackEntry(ExtrasRoutes.booksGroup) }
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.book(ShellTab.Checklists, PRICE_CATALOGUE)) }
        waitForRoute("tab/Checklists/book/price-catalogue")
        assertEquals(group, compose.runOnIdle { nav.getBackStackEntry(ExtrasRoutes.booksGroup) })
    }

    @Test
    fun theSkillPill_countsTheSkillBooksAlone() {
        openFromTheHub()
        compose.onNode(
            hasContentDescription(BooksListModel.SKILL_TITLE) and hasClickAction() and
                hasAnyAncestor(hasContentDescription(BooksListModel.KIND_TITLE)),
        ).performClick()
        waitFor("Books, 0 of 7")
        assertTrue(!shows(BooksCatalog.POWER_SECTION))
        assertTrue(shows(BooksCatalog.SKILL_SECTION))
    }

    @Test
    fun aBookPage_onAnotherTab_readsAndWritesWithoutTheList() {
        openFromTheHub()
        compose.onNodeWithTag(StardewWoodTabStripMetric.testTag(ShellTab.Explore.key)).performClick()
        compose.runOnUiThread { ShellNavigator(nav).push(ExtrasRoutes.book(ShellTab.Explore, PRICE_CATALOGUE)) }
        waitForRoute("tab/Explore/book/price-catalogue")
        compose.waitUntil(TIMEOUT) {
            compose.onAllNodes(hasTestTag(BookDetailTags.READ)).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.onAllNodes(hasTestTag(BookDetailTags.BOOKSELLER)).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag(BookDetailTags.READ).performClick()
        compose.waitUntil(TIMEOUT) { isRead(PRICE_CATALOGUE) }
    }

    private fun rowTag(id: String) = StardewTrackerListMetric.rowTag(BooksListModel.LIST_ID, id)

    private companion object {
        const val TIMEOUT = 10_000L
        const val PRICE_CATALOGUE = "price-catalogue"
        const val ALL_PLANK = "Books, 0 of 26"
        const val BOOKS_DETAILS = "Books details"
        const val DONE = "Done"
        const val NOT_DONE = "Not done"
    }
}
